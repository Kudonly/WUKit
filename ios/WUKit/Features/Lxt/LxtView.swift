import SwiftUI
import UIKit

/// 洗澡热水：第三方账号登录 → 冷热合并余额 → 四级绑定 sheet → 远程开阀。
struct LxtView: View {
    @Environment(AppSettings.self) private var settings
    @State private var store = LxtStore.shared
    @State private var showBind = false
    @State private var showLogoutDialog = false
    @State private var showValveDialog = false
    @State private var passwordVisible = false

    var body: some View {
        WKPageScroll {
            if store.loggedIn {
                mergedBalanceCard
                Text("账号使用乐校园通，充值请到支付宝")
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 4)
            } else {
                loginCard
            }

            if let message = store.message, !message.isEmpty {
                Text(message)
                    .font(.system(size: 12))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 4)
            }
        }
        .navigationTitle("洗澡")
        .navigationBarTitleDisplayMode(.inline)
        .wkFullScreenDetail()
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                if store.loggedIn {
                    Menu {
                        Button(store.balanceBusy || store.valveChecking ? "正在刷新…" : "刷新") {
                            Task { await store.refreshAll() }
                        }
                        .disabled(store.valveOpening || store.balanceBusy || store.valveChecking)
                        Button("退出登录", role: .destructive) {
                            showLogoutDialog = true
                        }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                    }
                    .accessibilityLabel("更多")
                }
            }
        }
        .sheet(isPresented: $showBind) {
            LxtBindSheet()
        }
        .confirmationDialog("退出登录", isPresented: $showLogoutDialog, titleVisibility: .visible) {
            Button("退出", role: .destructive) {
                store.logout()
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("退出后需要重新登录，确定吗？")
        }
        .confirmationDialog("开启热水阀", isPresented: $showValveDialog, titleVisibility: .visible) {
            Button("开阀") {
                Task { await store.openValve() }
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("将为「\(valveTarget)」开启热水阀，开阀后开始计费，请在洗澡机上结束用水。")
        }
        .task {
            if store.loggedIn {
                await store.refreshBalances()
                if store.valveUsing != nil {
                    await store.validateValve(showResult: false)
                }
            } else if store.captchaImage == nil && store.account.count >= 6 {
                await store.loadCaptcha()
            }
        }
    }

    private var valveTarget: String {
        let name = store.valveDevice?.displayRoom ?? ""
        return name.isEmpty || name == "未绑定宿舍" ? (store.valveDevice?.machineId ?? "热水设备") : name
    }

    // MARK: - 登录

    private var loginCard: some View {
        GlassCard(padding: 20) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(settings.accentColor.opacity(0.16))
                        Image(systemName: "drop.fill")
                            .font(.system(size: 19, weight: .medium))
                            .foregroundStyle(settings.accentColor)
                    }
                    .frame(width: 44, height: 44)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("登录洗澡")
                            .font(.system(size: 20, weight: .semibold))
                        Text("使用乐校通账号登录")
                            .font(.system(size: 13))
                            .foregroundStyle(.secondary)
                    }
                }

                textField("学号 / 手机号", text: Binding(
                    get: { store.account },
                    set: { store.account = $0 }
                ))
                .padding(.top, 20)

                passwordField
                    .padding(.top, 12)

                Button {
                    store.rememberPassword.toggle()
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: store.rememberPassword ? "checkmark.square.fill" : "square")
                            .font(.system(size: 18))
                            .foregroundStyle(store.rememberPassword ? settings.accentColor : .secondary)
                        Text("记住密码")
                            .font(.system(size: 14))
                            .foregroundStyle(.primary)
                        Spacer()
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .padding(.top, 10)
                .disabled(store.loginBusy)

                HStack(spacing: 12) {
                    TextField("验证码", text: Binding(
                        get: { store.captchaCode },
                        set: { store.captchaCode = String($0.filter(\.isNumber).prefix(5)) }
                    ))
                    .keyboardType(.numberPad)
                    .font(.system(size: 16, weight: .medium))
                    .padding(.horizontal, 12)
                    .frame(height: 48)
                    .background(Color.primary.opacity(0.06), in: RoundedRectangle(cornerRadius: 12, style: .continuous))

                    Button {
                        Task { await store.loadCaptcha() }
                    } label: {
                        ZStack {
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(Color.primary.opacity(0.06))
                            if let data = store.captchaImage, let image = UIImage(data: data) {
                                Image(uiImage: image)
                                    .resizable()
                                    .scaledToFit()
                                    .padding(4)
                            } else if store.captchaLoading {
                                ProgressView().controlSize(.small)
                            } else {
                                Text("获取验证码")
                                    .font(.system(size: 12))
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .frame(width: 128, height: 56)
                        .overlay {
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .strokeBorder(Color.primary.opacity(0.16), lineWidth: 1)
                        }
                    }
                    .buttonStyle(.plain)
                }
                .padding(.top, 4)

                Text("看不清？点击图片换一张")
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
                    .padding(.top, 6)

                if let error = store.loginError, !error.isEmpty {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundStyle(.red)
                        .padding(.top, 12)
                }

                Button {
                    Task { await store.login() }
                } label: {
                    HStack(spacing: 8) {
                        if store.loginBusy {
                            ProgressView()
                                .controlSize(.small)
                                .tint(.white)
                        }
                        Text(store.loginBusy ? "登录中…" : "登录")
                            .font(.system(size: 16, weight: .semibold))
                    }
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 50)
                    .background(settings.accentColor.gradient, in: Capsule())
                }
                .buttonStyle(WKPressStyle())
                .disabled(store.loginBusy)
                .opacity(store.loginBusy ? 0.7 : 1)
                .padding(.top, 20)

                Text("密码仅用于向热水平台换取登录凭证；勾选记住密码后使用系统密钥库加密保存在本机。")
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 10)
            }
        }
    }

    private var passwordField: some View {
        HStack(spacing: 8) {
            Group {
                if passwordVisible {
                    TextField("密码", text: Binding(
                        get: { store.password },
                        set: { store.password = $0 }
                    ))
                } else {
                    SecureField("密码", text: Binding(
                        get: { store.password },
                        set: { store.password = $0 }
                    ))
                }
            }
            .font(.system(size: 16, weight: .medium))
            .autocorrectionDisabled()
            .textInputAutocapitalization(.never)

            Button {
                passwordVisible.toggle()
            } label: {
                Image(systemName: passwordVisible ? "eye.slash" : "eye")
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(.secondary)
                    .frame(width: 32, height: 32)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("切换密码可见性")
        }
        .padding(.horizontal, 12)
        .frame(height: 48)
        .background(Color.primary.opacity(0.06), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    // MARK: - 合并余额卡

    private var mergedBalanceCard: some View {
        let device = store.valveDevice
        let remoteSupported = device != nil
            && !(device?.deviceVer ?? "").isEmpty
            && LxtAPI.channelWay(deviceVer: device?.deviceVer ?? "") != 0
        return GlassCard(padding: 0) {
            VStack(alignment: .leading, spacing: 0) {
                BalanceTitle(
                    title: "冷水余额",
                    room: store.coldBind?.displayRoom,
                    onEdit: { openBind(forValve: false) }
                )

                balanceContent(
                    cents: store.coldCent,
                    bound: store.coldBind != nil,
                    error: store.coldError,
                    busy: store.balanceBusy
                )
                .padding(.top, 6)

                WKDivider()
                    .padding(.vertical, 16)

                BalanceTitle(
                    title: "热水余额",
                    room: store.valveDevice?.displayRoom,
                    onEdit: { openBind(forValve: true) }
                )

                if let error = store.hotError {
                    Text(error)
                        .font(.system(size: 15))
                        .foregroundStyle(.red)
                        .padding(.top, 6)
                } else {
                    BalanceAmount(cents: store.hotCent)
                        .padding(.top, 6)
                }

                if let using = store.valveUsing, store.valveUsingActive {
                    ValveUsingCapsule(openTime: using.openTime)
                        .padding(.top, 10)
                }

                Text(valveFootnote(device: device, supported: remoteSupported))
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
                    .padding(.top, 14)

                Button {
                    showValveDialog = true
                } label: {
                    HStack(spacing: 8) {
                        if store.valveOpening {
                            ProgressView()
                                .controlSize(.small)
                                .tint(.white)
                            Text("正在开阀…")
                                .font(.system(size: 16, weight: .semibold))
                        } else {
                            Image(systemName: "drop.fill")
                                .font(.system(size: 15, weight: .semibold))
                            Text("热水开阀")
                                .font(.system(size: 16, weight: .semibold))
                        }
                    }
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
                    .background(settings.accentColor.gradient, in: Capsule())
                }
                .buttonStyle(WKPressStyle())
                .disabled(!remoteSupported || store.valveOpening || store.valveChecking)
                .opacity(remoteSupported && !store.valveOpening && !store.valveChecking ? 1 : 0.5)
                .padding(.top, 12)

                if store.valveChecking {
                    HStack(spacing: 8) {
                        ProgressView().controlSize(.small)
                        Text("正在确认热水阀状态…")
                            .font(.system(size: 13))
                            .foregroundStyle(.secondary)
                    }
                    .padding(.top, 10)
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 18)
        }
    }

    private func valveFootnote(device: LxtValveDevice?, supported: Bool) -> String {
        if device == nil { return "先绑定浴室设备，才能远程开阀。" }
        if !supported { return "该设备不支持远程开阀，请现场操作。" }
        return "结束用水请长按热水表按钮"
    }

    @ViewBuilder
    private func balanceContent(cents: Int?, bound: Bool, error: String?, busy: Bool) -> some View {
        if !bound {
            BalanceAmount(cents: nil)
        } else if let error, !error.isEmpty {
            Text(error)
                .font(.system(size: 15))
                .foregroundStyle(.red)
        } else if busy && cents == nil {
            HStack(spacing: 8) {
                ProgressView().controlSize(.small)
                Text("正在读取余额…")
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
            }
        } else {
            BalanceAmount(cents: cents)
        }
    }

    private func openBind(forValve: Bool) {
        showBind = true
        Task { await store.startBind(forValve: forValve) }
    }

    // MARK: - 输入

    private func textField(_ title: String, text: Binding<String>) -> some View {
        TextField(title, text: text)
            .keyboardType(.numbersAndPunctuation)
            .autocorrectionDisabled()
            .textInputAutocapitalization(.never)
            .font(.system(size: 16, weight: .medium))
            .padding(.horizontal, 12)
            .frame(height: 48)
            .background(Color.primary.opacity(0.06), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

private struct BalanceTitle: View {
    @Environment(AppSettings.self) private var settings
    let title: String
    let room: String?
    let onEdit: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Text(title)
                .font(.system(size: 20, weight: .semibold))
            Text(room ?? "未绑定宿舍")
                .font(.system(size: 14))
                .foregroundStyle(.secondary)
                .lineLimit(1)
                .padding(.horizontal, 8)
                .padding(.vertical, 3)
                .background(Color.primary.opacity(0.07), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                .layoutPriority(-1)
            Spacer(minLength: 0)
            Button(action: onEdit) {
                Text("修改")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(settings.accentColor)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(settings.accentColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
            }
            .buttonStyle(.plain)
        }
    }
}

private struct BalanceAmount: View {
    let cents: Int?

    var body: some View {
        HStack(alignment: .lastTextBaseline, spacing: 4) {
            Text(cents.map { String(format: "%.2f", Double($0) / 100) } ?? "—")
                .font(.system(size: 48, weight: .bold, design: .rounded))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            Text("元")
                .font(.system(size: 13, weight: .medium))
                .foregroundStyle(.secondary)
        }
    }
}

private struct ValveUsingCapsule: View {
    let openTime: Double

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let minutes = max(0, Int((context.date.timeIntervalSince1970 * 1000 - openTime) / 60000))
            HStack(spacing: 6) {
                Circle()
                    .fill(Color.green.opacity(0.85))
                    .frame(width: 6, height: 6)
                Text("使用中 · 已约 \(minutes) 分钟")
                    .font(.system(size: 12, weight: .semibold))
                    .lineLimit(1)
            }
            .foregroundStyle(.primary)
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .background(Color.green.opacity(0.14), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
    }
}

// MARK: - 四级绑定 sheet

struct LxtBindSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppSettings.self) private var settings
    @State private var store = LxtStore.shared

    private let columns = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10)
    ]

    var body: some View {
        VStack(spacing: 0) {
            topBar

            if store.bindLoading {
                Spacer()
                ProgressView()
                Spacer()
            } else if store.bindItems.isEmpty {
                Spacer()
                VStack(spacing: 8) {
                    Text(store.bindError ?? "该层级暂无可选内容")
                        .font(.system(size: 15))
                        .foregroundStyle(store.bindError != nil ? Color.red : Color.secondary)
                        .multilineTextAlignment(.center)
                    Button("重新加载") {
                        Task { await store.goBindLevel(store.bindLevel) }
                    }
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(settings.accentColor)
                }
                .padding(24)
                Spacer()
            } else {
                ScrollView {
                    VStack(alignment: .leading, spacing: 10) {
                        if let caption {
                            Text(caption)
                                .font(.system(size: 13))
                                .foregroundStyle(.secondary)
                                .padding(.horizontal, 4)
                                .padding(.vertical, 2)
                        }

                        if store.bindLevel == 0 {
                            LazyVStack(spacing: 10) {
                                ForEach(store.bindItems) { node in
                                    campusCard(node)
                                }
                            }
                        } else {
                            LazyVGrid(columns: columns, spacing: 10) {
                                ForEach(store.bindItems) { node in
                                    optionCard(node)
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 16)
                    .padding(.bottom, store.bindLevel == 3 && store.bindRoom != nil ? 20 : 28)
                }
                .scrollIndicators(.hidden)

                if store.bindLevel == 3, let room = store.bindRoom {
                    selectedRoomCard(room)
                        .padding(.horizontal, 16)
                        .padding(.bottom, 12)
                }
            }
        }
        .background(WKWallpaperBackground())
        .presentationDetents([.medium, .large])
    }

    private var topBar: some View {
        HStack(spacing: 12) {
            if store.bindLevel > 0 {
                Button {
                    Task { await store.goBindLevel(store.bindLevel - 1) }
                } label: {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 16, weight: .semibold))
                        .frame(width: 36, height: 36)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("上一级")
            } else {
                Color.clear.frame(width: 36, height: 36)
            }

            Spacer()
            Text(sheetTitle)
                .font(.system(size: 17, weight: .semibold))
                .lineLimit(1)
            Spacer()

            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 15, weight: .semibold))
                    .frame(width: 36, height: 36)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("关闭")
        }
        .padding(.horizontal, 12)
        .padding(.top, 12)
        .padding(.bottom, 4)
    }

    private var sheetTitle: String {
        switch store.bindLevel {
        case 0: return "选择校区"
        case 1: return store.bindPath.indices.contains(0) ? store.bindPath[0].name : "选择楼栋"
        case 2: return store.bindPath.indices.contains(1) ? store.bindPath[1].name : "选择楼层"
        default: return store.bindPath.indices.contains(2) ? store.bindPath[2].name : "选择宿舍"
        }
    }

    private var caption: String? {
        switch store.bindLevel {
        case 1: return "选择楼栋"
        case 2: return "选择楼层"
        case 3:
            return store.bindForValve
                ? "选择宿舍后将自动查询房间热水机"
                : "选择宿舍后将自动查询房间冷水表"
        default: return nil
        }
    }

    private func selectedId(for level: Int) -> String? {
        switch level {
        case 0: return store.bindPath.indices.contains(0) ? store.bindPath[0].id : nil
        case 1: return store.bindPath.indices.contains(1) ? store.bindPath[1].id : nil
        case 2: return store.bindPath.indices.contains(2) ? store.bindPath[2].id : nil
        default: return store.bindRoom?.id
        }
    }

    private func campusCard(_ node: LxtAreaNode) -> some View {
        let selected = node.id == selectedId(for: store.bindLevel)
        return Button {
            Task { await store.chooseBindItem(node) }
        } label: {
            HStack(spacing: 8) {
                Text(node.name)
                    .font(.system(size: 17, weight: .medium))
                    .foregroundStyle(.primary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if selected {
                    Image(systemName: "checkmark")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(settings.accentColor)
                }
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(.secondary)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 18)
            .background(WKPalette.plainCard, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(WKPressStyle())
    }

    private func optionCard(_ node: LxtAreaNode) -> some View {
        let selected = node.id == selectedId(for: store.bindLevel)
        return Button {
            Task { await store.chooseBindItem(node) }
        } label: {
            HStack(spacing: 6) {
                Text(node.name)
                    .font(.system(size: 15, weight: .medium))
                    .foregroundStyle(.primary)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if selected {
                    Image(systemName: "checkmark")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(settings.accentColor)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 14)
            .frame(minHeight: 60)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(WKPalette.plainCard, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(WKPressStyle())
    }

    private func selectedRoomCard(_ room: LxtAreaNode) -> some View {
        let machine = store.bindMachine
        let valveUnsupported = store.bindForValve
            && machine != nil
            && LxtAPI.channelWay(deviceVer: machine?.deviceVer ?? "") == 0
        let valveIncomplete = store.bindForValve
            && machine != nil
            && (machine?.deviceVer ?? "").isEmpty
        let canConfirm = store.bindMachineChecked
            && machine != nil
            && !valveUnsupported
            && !valveIncomplete

        return VStack(alignment: .leading, spacing: 0) {
            Text("已选宿舍：\(room.name)")
                .font(.system(size: 17, weight: .semibold))

            Group {
                if !store.bindMachineChecked {
                    HStack(spacing: 8) {
                        ProgressView().controlSize(.small)
                        Text(store.bindForValve ? "正在查询房间热水机…" : "正在查询房间水表…")
                            .font(.system(size: 13))
                    }
                    .padding(.top, 4)
                } else if let machine {
                    Text("\(store.bindForValve ? "热水机：" : "冷水表：")\(machine.machineId)\(machine.deviceMac.isEmpty ? "" : "  ·  \(machine.deviceMac)")")
                        .font(.system(size: 13))
                        .foregroundStyle(.secondary)
                        .padding(.top, 4)
                } else {
                    Text(store.bindError ?? (store.bindForValve ? "该房间未查询到热水机，无法绑定" : "该房间未查询到冷水表，无法绑定"))
                        .font(.system(size: 13))
                        .foregroundStyle(.red)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 4)
                }
            }

            if let error = store.bindError, !error.isEmpty, machine != nil {
                Text(error)
                    .font(.system(size: 13))
                    .foregroundStyle(.red)
                    .padding(.top, 4)
            }

            if valveUnsupported || valveIncomplete {
                Text(valveIncomplete ? "设备信息不完整，无法绑定" : "该设备不支持远程开阀，请现场操作")
                    .font(.system(size: 13))
                    .foregroundStyle(.red)
                    .padding(.top, 4)
            }

            Button {
                if store.confirmBind() {
                    dismiss()
                }
            } label: {
                Text("确认绑定")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 46)
                    .background(settings.accentColor.gradient, in: Capsule())
            }
            .buttonStyle(WKPressStyle())
            .disabled(!canConfirm)
            .opacity(canConfirm ? 1 : 0.45)
            .padding(.top, 12)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(WKPalette.plainCard, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

#Preview {
    NavigationStack {
        LxtView()
    }
    .environment(AppSettings.shared)
}
