import SwiftUI

/// 体育馆预约：按体育项目聚合 → 场馆 sheet → 时段选择 → 提交，附按学期统计的「我的预约」。
struct GymView: View {
    @Environment(AppSettings.self) private var settings
    @State private var store = GymStore.shared
    @State private var auth = AuthStore.shared
    @State private var showLogin = false
    @State private var tab = 0
    @State private var projectSheet: GymSportGroup?
    @State private var detailTarget: GymDetailTarget?
    @State private var showLogout = false

    private let calendar = Calendar.current
    private static let tabTitles = ["场地预约", "我的预约"]

    var body: some View {
        Group {
            if auth.loggedIn {
                loggedInContent
            } else {
                WKPageScroll {
                    WKLoginRequiredCard(message: "体育馆走一站式服务大厅，要先登录统一身份认证。") {
                        showLogin = true
                    }
                }
            }
        }
        .navigationTitle("体育馆预约")
        .navigationBarTitleDisplayMode(.inline)
        .wkFullScreenDetail()
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                if auth.loggedIn {
                    Menu {
                        Button(store.loading || store.recordsLoading ? "正在刷新…" : "刷新") {
                            Task { await store.refreshAll() }
                        }
                        .disabled(store.loading || store.recordsLoading || store.booking || store.cancellingId != nil)
                        Button("退出登录", role: .destructive) {
                            showLogout = true
                        }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                    }
                    .accessibilityLabel("更多")
                }
            }
        }
        .sheet(isPresented: $showLogin) {
            LoginView()
        }
        .sheet(item: $projectSheet) { project in
            GymBookingFlowSheet(project: project, date: store.date)
        }
        .sheet(item: $detailTarget) { target in
            GymRecordDetailsSheet(label: target.label)
        }
        .confirmationDialog(
            "退出登录",
            isPresented: $showLogout,
            titleVisibility: .visible
        ) {
            Button("退出", role: .destructive) {
                store.logout()
                Task { await auth.logout() }
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("将退出校园统一身份认证并清除本机登录会话（“我”页也会退出），已提交的预约不受影响。")
        }
        .task {
            guard auth.loggedIn else { return }
            if store.venues.isEmpty { await store.loadVenues() }
            if !store.didLoadRecords { await store.loadRecords() }
        }
        .onChange(of: auth.loggedIn) { _, loggedIn in
            if loggedIn {
                Task {
                    if store.venues.isEmpty { await store.loadVenues() }
                    if !store.didLoadRecords { await store.loadRecords() }
                }
            } else {
                store.logout()
            }
        }
    }

    // MARK: - 页面

    private var loggedInContent: some View {
        ZStack {
            WKWallpaperBackground()
            VStack(spacing: 0) {
                tabSwitcher
                    .padding(.horizontal, 16)
                    .padding(.top, 4)
                    .padding(.bottom, 10)

                ScrollView {
                    VStack(alignment: .leading, spacing: WK.sectionSpacing) {
                        if tab == 0 {
                            venueTab
                        } else {
                            recordsTab
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 2)
                    .padding(.bottom, 32)
                }
                .scrollIndicators(.hidden)
            }
        }
    }

    private var tabSwitcher: some View {
        HStack(spacing: 0) {
            ForEach(Array(Self.tabTitles.indices), id: \.self) { index in
                let title = Self.tabTitles[index]
                Button {
                    withAnimation(.snappy(duration: 0.22)) { tab = index }
                    WKHaptics.selection()
                } label: {
                    Text(title)
                        .font(.system(size: 14, weight: tab == index ? .semibold : .medium))
                        .foregroundStyle(tab == index ? Color.primary : Color.secondary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 36)
                        .background {
                            if tab == index {
                                Capsule()
                                    .fill(WKPalette.plainCard)
                                    .shadow(color: Color.black.opacity(0.08), radius: 6, x: 0, y: 2)
                            }
                        }
                }
                .buttonStyle(.plain)
            }
        }
        .padding(4)
        .background(Color.primary.opacity(0.06), in: Capsule())
    }

    // MARK: - 场地预约

    @ViewBuilder
    private var venueTab: some View {
        dayPicker

        if store.loading && store.venues.isEmpty && store.error == nil {
            WKStatusCard(kind: .loading, message: "正在查询 \(dayLabel(store.date)) 的场地…")
        }
        if let error = store.error {
            WKStatusCard(kind: .error, message: error) {
                Task { await store.refreshAll() }
            }
        }

        let groups = GymGrouping.sportGroups(store.venues)
        if !store.loading && store.error == nil && groups.isEmpty {
            emptyHint
        }
        if !groups.isEmpty {
            GlassCard(padding: 0, interactive: false) {
                VStack(spacing: 0) {
                    ForEach(Array(groups.indices), id: \.self) { index in
                        if index > 0 {
                            WKDivider()
                                .padding(.horizontal, 16)
                        }
                        projectRow(groups[index])
                    }
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
            }
        }

        if let notice = store.notice {
            Text(notice)
                .font(.system(size: 12))
                .foregroundStyle(.green)
                .padding(.horizontal, 4)
        }
        if let error = store.bookingError {
            Text(error)
                .font(.system(size: 12))
                .foregroundStyle(.red)
                .padding(.horizontal, 4)
        }
    }

    /// 只给未来 5 天，和安卓一样一格占一份宽度、整行铺满。
    private var dayPicker: some View {
        HStack(spacing: 8) {
            ForEach(0..<5, id: \.self) { offset in
                let date = calendar.date(byAdding: .day, value: offset, to: calendar.startOfDay(for: Date())) ?? Date()
                let selected = calendar.isDate(date, inSameDayAs: store.date)
                Button {
                    store.notice = nil
                    store.bookingError = nil
                    Task { await store.loadVenues(date: date) }
                } label: {
                    VStack(spacing: 2) {
                        Text(datePrimaryLabel(date))
                            .font(.system(size: 12, weight: .medium))
                        Text("\(calendar.component(.month, from: date))/\(calendar.component(.day, from: date))")
                            .font(.system(size: 13))
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    .frame(maxWidth: .infinity)
                    .frame(height: 54)
                    .background(
                        selected
                            ? AnyShapeStyle(settings.accentColor)
                            : AnyShapeStyle(Color.primary.opacity(0.06)),
                        in: RoundedRectangle(cornerRadius: 16, style: .continuous)
                    )
                    .foregroundStyle(selected ? Color.white : Color.primary)
                }
                .buttonStyle(WKPressStyle())
            }
        }
        .padding(.vertical, 2)
    }

    private var emptyHint: some View {
        GlassCard(interactive: false) {
            VStack(spacing: 8) {
                Image(systemName: "basketball")
                    .font(.system(size: 28))
                    .foregroundStyle(.secondary)
                Text("当天暂无可预约的体育项目，试试其他日期。")
                    .font(.system(size: 14))
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                Button("刷新") {
                    Task { await store.refreshAll() }
                }
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(settings.accentColor)
                .disabled(store.loading)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
        }
    }

    private func projectRow(_ group: GymSportGroup) -> some View {
        Button {
            WKHaptics.selection()
            projectSheet = group
        } label: {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 13, style: .continuous)
                        .fill(settings.accentColor.opacity(0.14))
                    Image(systemName: "basketball")
                        .font(.system(size: 19, weight: .medium))
                        .foregroundStyle(settings.accentColor)
                }
                .frame(width: 44, height: 44)

                VStack(alignment: .leading, spacing: 2) {
                    Text(group.title)
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(.primary)
                    Text("\(group.venues.count) 个场馆 · \(group.slotCount) 个可约时段")
                        .font(.system(size: 13))
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 8)
                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(.secondary)
            }
            .padding(.horizontal, 8)
            .padding(.vertical, 12)
            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(WKPressStyle())
    }

    // MARK: - 我的预约

    @ViewBuilder
    private var recordsTab: some View {
        HStack(alignment: .center, spacing: 10) {
            Text("按学期统计已使用预约时长，每 20 分钟折算 1 公里。")
                .font(.system(size: 13))
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
            if store.recordsLoading {
                ProgressView()
                    .controlSize(.small)
            }
        }
        .padding(.horizontal, 4)
        .padding(.vertical, 2)

        if let error = store.recordsError {
            WKStatusCard(kind: .error, message: error) {
                Task { await store.loadRecords() }
            }
        }

        if store.recordsLoading && store.records.isEmpty {
            WKStatusCard(kind: .loading, message: "正在读取预约记录…")
        } else if store.records.isEmpty && store.recordsError == nil {
            GlassCard(interactive: false) {
                Text("还没有预约记录。")
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
            }
        }

        let groups = GymGrouping.semesterGroups(store.records)
        ForEach(groups) { group in
            semesterCard(group)
        }
    }

    private func semesterCard(_ group: GymSemesterGroup) -> some View {
        Button {
            detailTarget = GymDetailTarget(label: group.label)
        } label: {
            GlassCard(interactive: false) {
                HStack(alignment: .center, spacing: 10) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(group.label)
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundStyle(settings.accentColor)
                        Text("已使用时长 \(group.totalMinutes) 分钟 · 抵消 \(GymGrouping.offsetKm(group.totalMinutes)) 公里")
                            .font(.system(size: 12))
                            .foregroundStyle(.secondary)
                    }
                    Spacer(minLength: 8)
                    Text("\(group.records.count) 场")
                        .font(.system(size: 12))
                        .foregroundStyle(.secondary)
                    Image(systemName: "chevron.right")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(.secondary)
                }
            }
        }
        .buttonStyle(WKPressStyle())
    }

    // MARK: - 日期文案

    private func weekday(_ date: Date) -> String {
        let names = ["周日", "周一", "周二", "周三", "周四", "周五", "周六"]
        return names[calendar.component(.weekday, from: date) - 1]
    }

    private func datePrimaryLabel(_ date: Date) -> String {
        let today = calendar.startOfDay(for: Date())
        if calendar.isDate(date, inSameDayAs: today) { return "今天" }
        if let tomorrow = calendar.date(byAdding: .day, value: 1, to: today),
           calendar.isDate(date, inSameDayAs: tomorrow) {
            return "明天"
        }
        return weekday(date)
    }

    private func dayLabel(_ date: Date) -> String {
        let parts = calendar.dateComponents([.month, .day], from: date)
        return "\(parts.month ?? 0) 月 \(parts.day ?? 0) 日"
    }
}

// MARK: - 分组模型

struct GymSportGroup: Identifiable, Hashable {
    let title: String
    let venues: [GymVenue]

    var id: String { title }
    var slotCount: Int { venues.reduce(0) { $0 + $1.slots.count } }
}

struct GymSemesterGroup: Identifiable {
    let label: String
    let records: [GymRecord]
    let totalMinutes: Int

    var id: String { label }
}

enum GymGrouping {
    /// 有可约时段的场馆按体育项目聚合，标题依次回退到运动项目、场馆类型、场馆名。
    static func sportGroups(_ venues: [GymVenue]) -> [GymSportGroup] {
        var buckets: [String: [GymVenue]] = [:]
        for venue in venues where !venue.slots.isEmpty {
            let sport = venue.sportName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let type = venue.venueType?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let key = !sport.isEmpty ? sport : (!type.isEmpty ? type : venue.name)
            buckets[key, default: []].append(venue)
        }
        return buckets
            .map { GymSportGroup(title: $0.key, venues: $0.value) }
            .sorted { $0.title.localizedStandardCompare($1.title) == .orderedAscending }
    }

    static func semesterGroups(_ records: [GymRecord]) -> [GymSemesterGroup] {
        var order: [String] = []
        var buckets: [String: [GymRecord]] = [:]
        for record in records {
            let label = semesterLabel(record)
            if buckets[label] == nil { order.append(label) }
            buckets[label, default: []].append(record)
        }
        return order.map { label in
            let items = buckets[label] ?? []
            let minutes = items
                .filter { $0.statusCode == "002" }
                .reduce(0) { $0 + ($1.durationMinutes ?? 0) }
            return GymSemesterGroup(label: label, records: items, totalMinutes: minutes)
        }
    }

    static func offsetKm(_ minutes: Int) -> String {
        let km = Double(minutes) / 20.0
        if km == km.rounded() {
            return String(Int(km))
        }
        return String(format: "%.1f", km)
    }

    private static func semesterLabel(_ record: GymRecord) -> String {
        let fromApi = record.semester?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !fromApi.isEmpty { return fromApi }
        guard let date = record.date else { return "未知学期" }
        let parts = Calendar.current.dateComponents([.year, .month], from: date)
        let year = parts.year ?? 0
        let month = parts.month ?? 0
        switch month {
        case 1:
            return "\(year - 1)-\(year) 学年第一学期"
        case 2...8:
            return "\(year - 1)-\(year) 学年第二学期"
        default:
            return "\(year)-\(year + 1) 学年第一学期"
        }
    }
}

private struct GymDetailTarget: Identifiable {
    let label: String
    var id: String { label }
}

// MARK: - 预约流程 sheet

/// 项目场馆 sheet：列表 → 时段选择 → 手机号确认，全在同一个 sheet 里完成。
struct GymBookingFlowSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppSettings.self) private var settings
    @State private var store = GymStore.shared
    @State private var route: Route = .venues
    @State private var phoneError: String?

    let project: GymSportGroup
    let date: Date

    private enum Route {
        case venues
        case slots(GymVenue)
        case confirm(GymVenue, GymSlot)
    }

    private var calendar: Calendar { Calendar.current }

    var body: some View {
        VStack(spacing: 0) {
            topBar

            ScrollView {
                VStack(alignment: .leading, spacing: 10) {
                    switch route {
                    case .venues:
                        venuesContent
                    case .slots(let venue):
                        slotsContent(venue)
                    case .confirm(let venue, let slot):
                        confirmContent(venue: venue, slot: slot)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 10)
                .padding(.bottom, 28)
            }
            .scrollIndicators(.hidden)
        }
        .background(WKWallpaperBackground())
        .presentationDetents([.medium, .large])
        .interactiveDismissDisabled(store.booking)
    }

    private var topBar: some View {
        HStack(spacing: 12) {
            if isAtRoot {
                Color.clear.frame(width: 36, height: 36)
            } else {
                Button {
                    goBackToVenues()
                } label: {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 16, weight: .semibold))
                        .frame(width: 36, height: 36)
                }
                .buttonStyle(.plain)
                .disabled(store.booking)
                .accessibilityLabel("返回场馆列表")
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
            .disabled(store.booking)
            .accessibilityLabel("关闭")
        }
        .padding(.horizontal, 12)
        .padding(.top, 12)
        .padding(.bottom, 4)
    }

    private var isAtRoot: Bool {
        if case .venues = route { return true }
        return false
    }

    private var sheetTitle: String {
        switch route {
        case .venues: return project.title
        case .slots: return "选择时段"
        case .confirm: return "确认预约"
        }
    }

    @ViewBuilder
    private var venuesContent: some View {
        Text("\(monthDay(date)) · \(project.venues.count) 个场馆 · \(project.slotCount) 个可约时段")
            .font(.system(size: 13))
            .foregroundStyle(.secondary)
            .padding(.horizontal, 4)
            .padding(.vertical, 2)

        ForEach(project.venues) { venue in
            GymVenueCard(
                venue: venue,
                enabled: !store.booking && store.cancellingId == nil
            ) {
                WKHaptics.selection()
                withAnimation(.snappy(duration: 0.2)) {
                    route = .slots(venue)
                }
            }
        }
    }

    @ViewBuilder
    private func slotsContent(_ venue: GymVenue) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(venue.name)
                .font(.system(size: 17, weight: .semibold))
            Text("\(monthDay(date)) · 共 \(venue.slots.count) 个可约时段")
                .font(.system(size: 13))
                .foregroundStyle(.secondary)
        }
        .padding(.horizontal, 4)
        .padding(.vertical, 2)

        if venue.slots.isEmpty {
            GlassCard(interactive: false) {
                Text("当天没有可预约时段。")
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
            }
        } else {
            ForEach(venue.slots) { slot in
                Button {
                    WKHaptics.selection()
                    phoneError = nil
                    store.bookingError = nil
                    withAnimation(.snappy(duration: 0.2)) {
                        route = .confirm(venue, slot)
                    }
                } label: {
                    HStack(spacing: 8) {
                        Text(slot.time)
                            .font(.system(size: 15, weight: .medium))
                            .foregroundStyle(.primary)
                        Spacer(minLength: 8)
                        if let duration = slot.durationMinutes {
                            Text("\(duration) 分钟")
                                .font(.system(size: 12))
                                .foregroundStyle(.secondary)
                        }
                        Image(systemName: "chevron.right")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(.secondary)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(WKPalette.plainCard, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(WKPressStyle())
                .disabled(store.booking)
            }
        }
    }

    private func confirmContent(venue: GymVenue, slot: GymSlot) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            GlassCard(style: .plain, interactive: false) {
                VStack(alignment: .leading, spacing: 8) {
                    Text(venue.name)
                        .font(.system(size: 18, weight: .semibold))
                    Text("\(monthDay(date)) \(slot.time)")
                        .font(.system(size: 14))
                        .foregroundStyle(.secondary)
                    if let duration = slot.durationMinutes ?? venue.maxDurationMinutes {
                        Text("预约时长约 \(duration) 分钟")
                            .font(.system(size: 13))
                            .foregroundStyle(.secondary)
                    }
                    WKDivider()
                        .padding(.vertical, 2)
                    WKInfoRow(label: "日期", value: GymAPI.dayString(date))
                    WKInfoRow(label: "时段", value: slot.time)
                    if let sport = venue.sportName {
                        WKInfoRow(label: "项目", value: sport)
                    }
                    if let address = venue.address {
                        WKInfoRow(label: "地点", value: address)
                    }
                }
            }

            GlassCard(style: .plain, interactive: false) {
                VStack(alignment: .leading, spacing: 8) {
                    Text("联系电话")
                        .font(.system(size: 12))
                        .foregroundStyle(.secondary)
                    TextField("手机号", text: Binding(
                        get: { store.phone },
                        set: { raw in
                            store.phone = String(raw.filter(\.isNumber).prefix(11))
                            phoneError = nil
                        }
                    ))
                    .keyboardType(.numberPad)
                    .font(.system(size: 16, weight: .medium))
                    .padding(.horizontal, 12)
                    .frame(height: 44)
                    .background(Color.primary.opacity(0.06), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .disabled(store.booking)

                    if let phoneError {
                        Text(phoneError)
                            .font(.system(size: 13))
                            .foregroundStyle(.red)
                    }
                    if let error = store.bookingError {
                        Text(error)
                            .font(.system(size: 13))
                            .foregroundStyle(.red)
                    }

                    Text("当天只能预约一场；预约成功后请按时到场，违约可能影响后续预约。")
                        .font(.system(size: 12))
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }

            Button {
                confirm(venue: venue, slot: slot)
            } label: {
                HStack(spacing: 8) {
                    if store.booking {
                        ProgressView()
                            .controlSize(.small)
                            .tint(.white)
                    }
                    Text(store.booking ? "提交中…" : "确认预约")
                        .font(.system(size: 16, weight: .semibold))
                }
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 50)
                .background(settings.accentColor.gradient, in: Capsule())
            }
            .buttonStyle(WKPressStyle())
            .disabled(store.booking)
            .opacity(store.booking ? 0.7 : 1)
            .padding(.top, 4)

            Button {
                goBackToVenues()
            } label: {
                Text("取消")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(.primary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
                    .background(Color.primary.opacity(0.06), in: Capsule())
            }
            .buttonStyle(WKPressStyle())
            .disabled(store.booking)
        }
    }

    private func confirm(venue: GymVenue, slot: GymSlot) {
        let value = store.phone.trimmingCharacters(in: .whitespacesAndNewlines)
        let valid = value.range(of: "^1[3-9]\\d{9}$", options: .regularExpression) != nil
        guard valid else {
            phoneError = "请输入正确的 11 位手机号"
            return
        }
        phoneError = nil
        Task {
            await store.book(venue: venue, slot: slot)
            if store.bookingError == nil {
                dismiss()
            }
        }
    }

    private func goBackToVenues() {
        phoneError = nil
        store.bookingError = nil
        withAnimation(.snappy(duration: 0.2)) {
            route = .venues
        }
    }

    private func monthDay(_ date: Date) -> String {
        "\(calendar.component(.month, from: date))月\(calendar.component(.day, from: date))日"
    }
}

// MARK: - 场馆卡

private struct GymVenueCard: View {
    @Environment(AppSettings.self) private var settings

    let venue: GymVenue
    let enabled: Bool
    let onSelectSlots: () -> Void

    var body: some View {
        GlassCard(padding: 16, style: .plain, interactive: false) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .center, spacing: 8) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(venue.name)
                            .font(.system(size: 17, weight: .semibold))
                        let meta = Self.metaText(for: venue)
                        if !meta.isEmpty {
                            Text(meta)
                                .font(.system(size: 13))
                                .foregroundStyle(.secondary)
                        }
                    }
                    Spacer(minLength: 8)
                    if let status = venue.openStatus?.trimmingCharacters(in: .whitespacesAndNewlines),
                       !status.isEmpty {
                        GymStatusPill(text: status, statusCode: nil)
                    }
                }

                HStack(alignment: .center, spacing: 8) {
                    Text("可约时段 · \(venue.slots.count) 个")
                        .font(.system(size: 12))
                        .foregroundStyle(settings.accentColor)
                    Spacer(minLength: 8)
                    if let minutes = venue.maxDurationMinutes {
                        Text("单次最长 \(minutes) 分钟")
                            .font(.system(size: 12))
                            .foregroundStyle(.secondary)
                    }
                }
                .padding(.top, 10)

                Button(action: onSelectSlots) {
                    HStack(spacing: 6) {
                        Image(systemName: "clock")
                            .font(.system(size: 14, weight: .medium))
                        Text("选择时段")
                            .font(.system(size: 14, weight: .medium))
                    }
                    .foregroundStyle(.primary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 40)
                    .background(Color.primary.opacity(0.06), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(WKPressStyle())
                .disabled(!enabled)
                .opacity(enabled ? 1 : 0.5)
                .padding(.top, 8)
            }
        }
    }

    private static func metaText(for venue: GymVenue) -> String {
        let raw = [venue.sportName, venue.venueType, venue.address]
        var seen = Set<String>()
        var parts: [String] = []
        for item in raw {
            let value = item?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !value.isEmpty, seen.insert(value).inserted else { continue }
            parts.append(value)
        }
        return parts.joined(separator: " · ")
    }
}

// MARK: - 状态胶囊

private struct GymStatusPill: View {
    @Environment(AppSettings.self) private var settings

    let text: String
    let statusCode: String?

    var body: some View {
        Text(text)
            .font(.system(size: 12, weight: .medium))
            .foregroundStyle(foreground)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(background, in: Capsule())
    }

    private var foreground: Color {
        switch statusCode {
        case "001": return settings.accentColor
        case "003": return .red
        default: return .secondary
        }
    }

    private var background: Color {
        switch statusCode {
        case "001": return settings.accentColor.opacity(0.14)
        case "003": return Color.red.opacity(0.12)
        default: return Color.primary.opacity(0.07)
        }
    }
}

// MARK: - 预约详情 sheet

struct GymRecordDetailsSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppSettings.self) private var settings
    @State private var store = GymStore.shared
    @State private var cancelTarget: GymRecord?

    let label: String

    var body: some View {
        VStack(spacing: 0) {
            topBar

            let group = GymGrouping.semesterGroups(store.records).first { $0.label == label }
            if let group {
                ScrollView {
                    VStack(alignment: .leading, spacing: 10) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(group.label)
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundStyle(settings.accentColor)
                            Text("已使用时长 \(group.totalMinutes) 分钟 · 抵消 \(GymGrouping.offsetKm(group.totalMinutes)) 公里 · \(group.records.count) 场")
                                .font(.system(size: 13))
                                .foregroundStyle(.secondary)
                        }
                        .padding(.horizontal, 4)
                        .padding(.vertical, 2)

                        ForEach(group.records) { record in
                            GymRecordCard(
                                record: record,
                                cancelling: store.cancellingId == record.id
                            ) {
                                if store.cancellingId == nil {
                                    cancelTarget = record
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 10)
                    .padding(.bottom, 28)
                }
                .scrollIndicators(.hidden)
            }
        }
        .background(WKWallpaperBackground())
        .presentationDetents([.medium, .large])
        .confirmationDialog(
            "取消预约",
            isPresented: Binding(
                get: { cancelTarget != nil },
                set: { if !$0 { cancelTarget = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("确认取消", role: .destructive) {
                guard let record = cancelTarget else { return }
                cancelTarget = nil
                Task { await store.cancel(record) }
            }
            Button("保留预约", role: .cancel) {
                cancelTarget = nil
            }
        } message: {
            if let record = cancelTarget {
                Text("确定取消「\(record.venueName)」\(record.dateRaw) \(record.slot) 吗？取消后名额会释放。")
            }
        }
    }

    private var topBar: some View {
        HStack(spacing: 12) {
            Color.clear.frame(width: 36, height: 36)
            Spacer()
            Text("预约详情")
                .font(.system(size: 17, weight: .semibold))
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
}

private struct GymRecordCard: View {
    @Environment(AppSettings.self) private var settings

    let record: GymRecord
    let cancelling: Bool
    let onCancel: () -> Void

    var body: some View {
        GlassCard(padding: 16, style: .plain, interactive: false) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .center, spacing: 8) {
                    Text(record.venueName)
                        .font(.system(size: 16, weight: .semibold))
                    Spacer(minLength: 8)
                    GymStatusPill(text: record.status, statusCode: record.statusCode)
                }

                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text("\(record.dateRaw) \(record.slot)")
                        .font(.system(size: 14))
                    Spacer(minLength: 8)
                    if let minutes = record.durationMinutes {
                        Text("预约时长 \(minutes) 分钟")
                            .font(.system(size: 12))
                            .foregroundStyle(.secondary)
                    }
                }
                .padding(.top, 6)

                if let submitted = record.submittedAt, !submitted.isEmpty {
                    Text("申请时间 \(submitted)")
                        .font(.system(size: 12))
                        .foregroundStyle(.secondary)
                        .padding(.top, 4)
                }
                if record.violation {
                    Text("存在违约记录")
                        .font(.system(size: 12))
                        .foregroundStyle(.red)
                        .padding(.top, 4)
                }
                if record.canCancel {
                    HStack {
                        Spacer()
                        Button(cancelling ? "取消中…" : "取消预约", action: onCancel)
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(settings.accentColor)
                            .disabled(cancelling)
                            .opacity(cancelling ? 0.5 : 1)
                    }
                    .padding(.top, 8)
                }
            }
        }
    }
}

#Preview {
    NavigationStack {
        GymView()
    }
    .environment(AppSettings.shared)
}
