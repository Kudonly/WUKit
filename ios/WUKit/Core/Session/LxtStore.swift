import Foundation
import Observation

/// 冷水表绑定（钱包 key 是设备 id）。
struct LxtBindInfo: Codable, Equatable {
    var roomName: String
    var buildingName: String
    var machineId: String
    var deviceMac: String
    var siteId: String
    var siteFlag: Int

    var displayRoom: String {
        let text = buildingName + roomName
        return text.isEmpty ? "未绑定宿舍" : text
    }
}

/// 热水机绑定（远程开阀用，保存 deviceVer 等完整信息）。
struct LxtValveDevice: Codable, Equatable {
    var machineId: String
    var deviceMac: String
    var deviceVer: String
    var siteId: String
    var siteFlag: Int
    var roomName: String
    var buildingName: String

    var displayRoom: String {
        let text = buildingName + roomName
        return text.isEmpty ? "未绑定宿舍" : text
    }
}

struct LxtValveUsing: Codable, Equatable {
    var machineId: String
    var deviceVer: String
    var communicationVal: String
    var siteId: String
    var siteFlag: Int
    var roomName: String
    var openTime: Double
}

/// 热水（浴室）账号与会话。token 存在 UserDefaults，密码可选存 Keychain。
@Observable
final class LxtStore {
    static let shared = LxtStore()

    private enum Key {
        static let account = "wk.lxt.account"
        static let token = "wk.lxt.token"
        static let password = "wk.lxt.password"
        static let remember = "wk.lxt.remember"
        static let bind = "wk.lxt.bind"
        static let valveDevice = "wk.lxt.valveDevice"
        static let valveUsing = "wk.lxt.valveUsing"
    }

    private static let maxValveUsingAge: Double = 60 * 60 * 1000
    private static let retryValveUsingAge: Double = 10 * 60 * 1000

    private let defaults = UserDefaults.standard

    var account: String {
        didSet { defaults.set(account, forKey: Key.account) }
    }
    var rememberPassword: Bool {
        didSet {
            defaults.set(rememberPassword, forKey: Key.remember)
            if !rememberPassword { Keychain.delete(Key.password) }
        }
    }

    var password: String
    private(set) var token: String

    var captchaCode = ""
    var captchaImage: Data?
    var captchaLoading = false
    var loginBusy = false
    var loginError: String?

    var hotCent: Int?
    var coldCent: Int?
    var balanceBusy = false
    var hotError: String?
    var coldError: String?

    /// 冷水表绑定与热水机绑定分开保存（钱包 key 用冷水设备 id）。
    var coldBind: LxtBindInfo?
    var valveDevice: LxtValveDevice?
    var valveUsing: LxtValveUsing?
    var valveUsingActive = false

    var valveOpening = false
    var valveChecking = false
    var message: String?

    // MARK: 绑定流程状态（四级：校区 → 楼栋 → 楼层 → 宿舍）

    var bindForValve = false
    var bindLevel = 0
    var bindPath: [LxtAreaNode] = []
    var bindItems: [LxtAreaNode] = []
    var bindLoading = false
    var bindRoom: LxtAreaNode?
    var bindMachine: LxtMachine?
    var bindMachineChecked = false
    var bindError: String?

    private var bindCache: [Int: [LxtAreaNode]] = [:]

    var loggedIn: Bool { !token.isEmpty }

    var coldWalletKey: String { coldBind?.machineId ?? "" }
    var hasColdWallet: Bool { !coldWalletKey.isEmpty }

    init() {
        account = defaults.string(forKey: Key.account) ?? ""
        token = defaults.string(forKey: Key.token) ?? ""
        rememberPassword = defaults.bool(forKey: Key.remember)
        password = defaults.bool(forKey: Key.remember) ? (Keychain.load(Key.password) ?? "") : ""
        if let data = defaults.data(forKey: Key.bind) {
            coldBind = try? JSONDecoder().decode(LxtBindInfo.self, from: data)
        }
        if let data = defaults.data(forKey: Key.valveDevice) {
            valveDevice = try? JSONDecoder().decode(LxtValveDevice.self, from: data)
        }
        if let data = defaults.data(forKey: Key.valveUsing) {
            valveUsing = try? JSONDecoder().decode(LxtValveUsing.self, from: data)
        }
    }

    // MARK: - 登录

    func loadCaptcha() async {
        let user = account.trimmingCharacters(in: .whitespaces)
        guard user.count >= 6 else {
            message = "请先输入学号或手机号"
            return
        }
        guard !captchaLoading else { return }
        captchaLoading = true
        captchaCode = ""
        do {
            captchaImage = try await LxtAPI.captchaImage(account: user)
        } catch {
            message = error.localizedDescription
        }
        captchaLoading = false
    }

    func login() async {
        let user = account.trimmingCharacters(in: .whitespaces)
        guard user.count >= 6 else { message = "请输入学号或手机号"; return }
        guard !password.isEmpty else { message = "请输入密码"; return }
        guard captchaCode.count == 5 else { message = "请输入 5 位验证码"; return }
        guard !loginBusy else { return }
        loginBusy = true
        loginError = nil
        do {
            let result = try await LxtAPI.login(account: user, password: password, code: captchaCode)
            token = result.token
            defaults.set(result.token, forKey: Key.token)
            if rememberPassword {
                Keychain.save(password, for: Key.password)
            } else {
                Keychain.delete(Key.password)
            }
            password = rememberPassword ? password : ""
            captchaCode = ""
            captchaImage = nil
            message = "登录成功"
            loginBusy = false
            await refreshBalances()
            if valveUsing != nil {
                await validateValve(showResult: false)
            }
        } catch {
            loginError = error.localizedDescription
            loginBusy = false
            await loadCaptcha()
        }
    }

    func logout() {
        token = ""
        defaults.removeObject(forKey: Key.token)
        defaults.removeObject(forKey: Key.valveUsing)
        hotCent = nil
        hotError = nil
        coldCent = nil
        coldError = nil
        captchaCode = ""
        captchaImage = nil
        loginError = nil
        valveUsing = nil
        valveUsingActive = false
        valveChecking = false
        valveOpening = false
        message = nil
    }

    // MARK: - 余额

    func refreshBalances() async {
        guard loggedIn, !balanceBusy else { return }
        balanceBusy = true
        hotError = nil
        coldError = nil
        var expired = false
        do {
            if let hot = try await LxtAPI.queryHot(token: token) {
                hotCent = Self.cents(hot["money"]) ?? 0
            }
        } catch {
            if (error as? LxtError)?.code == -44 {
                expired = true
            } else {
                hotError = friendly(error)
            }
        }
        // 冷水钱包的 walletKey 是设备 id，不是站点 id。
        if let bind = coldBind, !expired {
            do {
                if let cold = try await LxtAPI.queryCold(token: token, walletKey: bind.machineId) {
                    coldCent = Self.cents(cold["canUseMoney"]) ?? 0
                }
            } catch {
                if (error as? LxtError)?.code == -44 {
                    expired = true
                } else {
                    coldError = friendly(error)
                }
            }
        }
        balanceBusy = false
        if expired { sessionExpired() }
    }

    private func sessionExpired(message: String = "登录已失效，请重新登录") {
        token = ""
        defaults.removeObject(forKey: Key.token)
        let remembered = rememberPassword ? (Keychain.load(Key.password) ?? "") : ""
        password = remembered
        rememberPassword = !remembered.isEmpty
        hotCent = nil
        coldCent = nil
        valveUsingActive = false
        valveChecking = false
        valveOpening = false
        loginError = message
        self.message = message
        if captchaImage == nil && !captchaLoading && account.trimmingCharacters(in: .whitespaces).count >= 6 {
            Task { await loadCaptcha() }
        }
    }

    private func friendly(_ error: Error) -> String {
        if let lxt = error as? LxtError { return lxt.message }
        return "网络异常，请稍后重试"
    }

    private static func cents(_ value: Any?) -> Int? {
        if let number = value as? NSNumber { return number.intValue }
        if let text = JSON.text(value), let double = Double(text) { return Int(double.rounded()) }
        return nil
    }

    // MARK: - 绑定流程

    func areas(areaId: String) async throws -> [LxtAreaNode] {
        try await LxtAPI.lowerAreas(token: token, areaId: areaId)
    }

    func rooms(areaId: String) async throws -> [LxtAreaNode] {
        try await LxtAPI.rooms(token: token, areaId: areaId)
    }

    func machines(siteId: String, siteFlag: Int) async throws -> [LxtMachine] {
        try await LxtAPI.machines(token: token, siteId: siteId, siteFlag: siteFlag)
    }

    func statuses(siteId: String, siteFlag: Int) async throws -> [LxtMachineStatus] {
        try await LxtAPI.machineStatus(token: token, siteId: siteId, siteFlag: siteFlag)
    }

    func startBind(forValve: Bool) async {
        bindCache.removeAll()
        bindForValve = forValve
        bindLevel = 0
        bindPath = []
        bindRoom = nil
        bindMachine = nil
        bindMachineChecked = false
        bindError = nil
        bindItems = []
        bindLoading = false
        await loadBindLevel(0)
    }

    func ensureBindLevel(level: Int, forValve: Bool) async {
        if bindForValve != forValve {
            await startBind(forValve: forValve)
            return
        }
        if bindLevel == level && bindPath.count == level {
            if !bindLoading && bindItems.isEmpty && bindError == nil {
                if let cached = bindCache[level] {
                    bindItems = cached
                } else {
                    await loadBindLevel(level)
                }
            }
            return
        }
        if level == 0 {
            await startBind(forValve: forValve)
        } else if bindPath.count >= level {
            await goBindLevel(level)
        } else {
            await startBind(forValve: forValve)
        }
    }

    private func loadBindLevel(_ level: Int) async {
        guard !token.isEmpty else { return }
        bindLevel = level
        bindLoading = true
        bindError = nil
        bindItems = []
        bindRoom = nil
        bindMachine = nil
        bindMachineChecked = false
        do {
            let raw: [LxtAreaNode]
            switch level {
            case 0:
                raw = try await LxtAPI.lowerAreas(token: token, areaId: LxtAPI.schoolId)
            case 1:
                raw = try await LxtAPI.lowerAreas(
                    token: token,
                    areaId: bindPath.indices.contains(0) ? bindPath[0].id : ""
                )
            case 2:
                raw = try await LxtAPI.lowerAreas(
                    token: token,
                    areaId: bindPath.indices.contains(1) ? bindPath[1].id : ""
                )
            default:
                raw = try await LxtAPI.rooms(
                    token: token,
                    areaId: bindPath.indices.contains(2) ? bindPath[2].id : ""
                )
            }
            var visible = raw
            if level == 0 {
                visible = raw.filter { Self.matchesBindType($0.name, forValve: bindForValve) }
            }
            let sorted = visible.sorted {
                $0.name.localizedStandardCompare($1.name) == .orderedAscending
            }
            guard bindLevel == level else { return }
            bindCache[level] = sorted
            bindItems = sorted
            bindLoading = false
        } catch {
            guard bindLevel == level else { return }
            bindLoading = false
            bindError = friendly(error)
            if (error as? LxtError)?.code == -44 {
                sessionExpired()
            }
        }
    }

    /// 返回 true 表示点击被接受；加载中则忽略。
    @discardableResult
    func chooseBindItem(_ node: LxtAreaNode) async -> Bool {
        if bindLoading { return false }
        if bindLevel < 3 {
            bindPath = Array(bindPath.prefix(bindLevel)) + [node]
            bindCache = bindCache.filter { $0.key <= bindLevel }
            await loadBindLevel(bindLevel + 1)
            return true
        }
        bindRoom = node
        bindMachine = nil
        bindMachineChecked = false
        bindError = nil
        guard !token.isEmpty else {
            bindMachineChecked = true
            return true
        }
        let roomId = node.id
        let typeId = bindForValve ? 1 : 18
        do {
            let list = try await LxtAPI.machines(
                token: token,
                siteId: node.id,
                siteFlag: node.siteFlag,
                typeId: typeId
            )
            if bindRoom?.id == roomId {
                bindMachine = list.first
                bindMachineChecked = true
            }
        } catch {
            if (error as? LxtError)?.code == -44 {
                sessionExpired()
            } else if bindRoom?.id == roomId {
                bindMachineChecked = true
                bindError = friendly(error)
            }
        }
        return true
    }

    func goBindLevel(_ level: Int) async {
        let path = Array(bindPath.prefix(level))
        let cached: [LxtAreaNode]?
        if level == bindLevel {
            cached = bindItems.isEmpty ? nil : bindItems
        } else {
            cached = bindCache[level]
        }
        if let cached {
            bindLevel = level
            bindPath = path
            bindLoading = false
            bindError = nil
            bindItems = cached
            bindRoom = nil
            bindMachine = nil
            bindMachineChecked = false
            return
        }
        bindPath = path
        await loadBindLevel(level)
    }

    /// 确认绑定；成功返回 true，可以关闭 sheet。
    @discardableResult
    func confirmBind() -> Bool {
        guard let room = bindRoom, let machine = bindMachine, bindPath.count >= 3 else {
            return false
        }
        let path = bindPath
        if bindForValve {
            guard !machine.deviceVer.isEmpty else {
                message = "设备信息不完整，请重新选择"
                return false
            }
            guard LxtAPI.channelWay(deviceVer: machine.deviceVer) != 0 else {
                message = "该设备不支持远程开阀，请现场操作"
                return false
            }
            let device = LxtValveDevice(
                machineId: machine.machineId,
                deviceMac: machine.deviceMac,
                deviceVer: machine.deviceVer,
                siteId: room.id,
                siteFlag: room.siteFlag,
                roomName: room.name,
                buildingName: path[1].name
            )
            valveDevice = device
            if let data = try? JSONEncoder().encode(device) {
                defaults.set(data, forKey: Key.valveDevice)
            }
            message = "热水设备绑定成功"
            return true
        }
        let info = LxtBindInfo(
            roomName: room.name,
            buildingName: path[1].name,
            machineId: machine.machineId,
            deviceMac: machine.deviceMac,
            siteId: room.id,
            siteFlag: room.siteFlag
        )
        coldBind = info
        if let data = try? JSONEncoder().encode(info) {
            defaults.set(data, forKey: Key.bind)
        }
        coldCent = nil
        coldError = nil
        message = "绑定成功"
        Task { await self.refreshBalances() }
        return true
    }

    private static func matchesBindType(_ name: String, forValve: Bool) -> Bool {
        let hot = name.contains("热水")
        let cold = name.contains("冷水")
        return forValve ? (hot || !cold) : (cold || !hot)
    }

    // MARK: - 开阀

    func openValve() async {
        guard loggedIn else { message = "请先登录"; return }
        guard let device = valveDevice else {
            message = "请先绑定热水设备"
            return
        }
        guard !device.deviceVer.isEmpty else {
            message = "设备信息不完整，请重新绑定"
            return
        }
        guard LxtAPI.channelWay(deviceVer: device.deviceVer) != 0 else {
            message = "该设备不支持远程开阀，请现场操作"
            return
        }
        guard !valveOpening else { return }
        if valveChecking {
            message = "正在确认热水阀状态，请稍候"
            return
        }
        valveOpening = true
        do {
            let data = try await LxtAPI.openValve(
                token: token,
                machineId: device.machineId,
                deviceVer: device.deviceVer
            )
            let communicationVal = JSON.text(data?["communicationVal"]) ?? ""
            let using = LxtValveUsing(
                machineId: device.machineId,
                deviceVer: device.deviceVer,
                communicationVal: communicationVal,
                siteId: device.siteId,
                siteFlag: device.siteFlag,
                roomName: device.buildingName + device.roomName,
                openTime: Date().timeIntervalSince1970 * 1000
            )
            valveUsing = using
            valveUsingActive = false
            persistValveUsing(using)
            try? await Task.sleep(nanoseconds: 2_000_000_000)
            var expired = false
            var status: Int?
            do {
                status = try await LxtAPI.valveStatus(
                    token: token,
                    machineId: device.machineId,
                    communicationVal: communicationVal
                )
            } catch {
                if (error as? LxtError)?.code == -44 { expired = true }
            }
            var opened = status == 0
            if !opened && !expired {
                try? await Task.sleep(nanoseconds: 2_000_000_000)
                do {
                    let list = try await statuses(siteId: device.siteId, siteFlag: device.siteFlag)
                    opened = list.contains {
                        $0.machineId == device.machineId && LxtAPI.isRunning($0.status)
                    }
                } catch {
                    if (error as? LxtError)?.code == -44 { expired = true }
                }
            }
            valveOpening = false
            valveUsingActive = opened
            message = opened
                ? "开阀成功，开始计费"
                : "开阀结果未确认，如已出水请到洗澡机上结束用水"
            if expired {
                sessionExpired(message: "登录已失效，请重新登录后确认热水阀状态")
            }
        } catch {
            valveOpening = false
            if (error as? LxtError)?.code == -44 {
                sessionExpired(message: "登录已失效，请重新登录后再开阀")
            } else {
                message = friendly(error)
            }
        }
    }

    func validateValve(showResult: Bool = false) async {
        guard loggedIn, let using = valveUsing, !valveChecking else { return }
        let now = Date().timeIntervalSince1970 * 1000
        if now - using.openTime > Self.maxValveUsingAge {
            clearValveUsing()
            valveUsingActive = false
            valveChecking = false
            if showResult { message = "已结束用水" }
            return
        }
        valveChecking = true
        var expired = false
        var reachable = false
        var running = false
        if !using.siteId.isEmpty {
            do {
                let list = try await statuses(siteId: using.siteId, siteFlag: using.siteFlag)
                reachable = true
                running = list.contains {
                    $0.machineId == using.machineId && LxtAPI.isRunning($0.status)
                }
            } catch {
                if (error as? LxtError)?.code == -44 { expired = true }
            }
        }
        if !reachable && !expired {
            do {
                if let status = try await LxtAPI.valveStatus(
                    token: token,
                    machineId: using.machineId,
                    communicationVal: using.communicationVal
                ) {
                    reachable = true
                    running = status == 0
                }
            } catch {
                if (error as? LxtError)?.code == -44 { expired = true }
            }
        }
        if expired {
            sessionExpired()
            return
        }
        guard valveUsing?.openTime == using.openTime else {
            valveChecking = false
            return
        }
        if running {
            valveUsingActive = true
            valveChecking = false
            if showResult { message = "热水阀仍在使用中" }
        } else if reachable {
            let current = Date().timeIntervalSince1970 * 1000
            if current - using.openTime > Self.retryValveUsingAge {
                clearValveUsing()
                valveUsingActive = false
                valveChecking = false
                if showResult { message = "已结束用水" }
            } else {
                valveUsingActive = false
                valveChecking = false
                if showResult { message = "已结束用水" }
            }
        } else {
            valveChecking = false
            if showResult { message = "暂未获取到阀状态" }
        }
    }

    func refreshAll() async {
        guard !valveOpening else { return }
        await refreshBalances()
        if valveUsing != nil {
            await validateValve(showResult: true)
        }
    }

    private func persistValveUsing(_ using: LxtValveUsing) {
        if let data = try? JSONEncoder().encode(using) {
            defaults.set(data, forKey: Key.valveUsing)
        }
    }

    private func clearValveUsing() {
        valveUsing = nil
        defaults.removeObject(forKey: Key.valveUsing)
    }
}
