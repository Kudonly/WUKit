import SwiftUI
import UIKit

/// 课表。版式对齐 Android 最新版 ScheduleScreen：
/// 顶部固定日期轴（无玻璃，文字按壁纸明暗自适应）、页内时间轴随周横向滑动、
/// 智能周末按周展开列数并平滑过渡、底部原生周次滑条 + 玻璃「本周/返回本周」胶囊。
struct ScheduleView: View {
    @Environment(AppSettings.self) private var settings
    @Environment(\.colorScheme) private var scheme
    @State private var store = ScheduleStore.shared
    @State private var auth = AuthStore.shared

    @State private var showAdd = false
    @State private var showLogin = false
    @State private var showImportConfirm = false
    @State private var importing = false
    @State private var importMessage: String?
    @State private var detail: SelectedCourse?
    @State private var showSettings = false
    @State private var showWeekendHint = false

    @State private var selectedWeek: Int
    @State private var saturdayWeight: CGFloat
    @State private var sundayWeight: CGFloat
    @State private var pagerProgress: CGFloat = 0

    // 尺寸对齐 Android ScheduleScreen。
    private let axisLeftInset: CGFloat = 2
    private let pageGutter: CGFloat = 8
    private let axisWidth: CGFloat = 32
    private let rowHeight: CGFloat = 64
    private let dateCapsuleTop: CGFloat = 8
    private let dateCapsuleHeight: CGFloat = 40
    private let dateCapsuleGap: CGFloat = 10
    private let bottomControlHeight: CGFloat = 30
    private let bottomControlGap: CGFloat = 3
    private let bottomBarInset: CGFloat = 56
    private let bottomPillGap: CGFloat = 12
    private let pillWidth: CGFloat = 86
    private let bottomSpacer: CGFloat = 40

    init() {
        let store = ScheduleStore.shared
        let week = min(max(store.currentWeek, 1), store.maxWeek)
        let days = AppSettings.shared.smartWeekend ? store.weekendColumnCount(week: week) : 7
        _selectedWeek = State(initialValue: week)
        _saturdayWeight = State(initialValue: days >= 6 ? 1 : 0)
        _sundayWeight = State(initialValue: days >= 7 ? 1 : 0)
    }

    private var dark: Bool { scheme == .dark }
    private var sectionCount: Int { max(1, store.sections.count) }
    private var maxWeek: Int { max(1, store.maxWeek) }
    private var targetDays: Int {
        settings.smartWeekend ? store.weekendColumnCount(week: selectedWeek) : 7
    }

    var body: some View {
        GeometryReader { proxy in
            let width = max(1, proxy.size.width)
            let gridHeight = rowHeight * CGFloat(sectionCount)
            let axisTone = canvasTone(isAxis: true)
            let gridTone = canvasTone(isAxis: false)
            let primaryHex = settings.resolvedPrimary(dark: dark)
            let axisAccent = scheduleAccent(tone: axisTone, primaryHex: primaryHex)
            let gridAccent = scheduleAccent(tone: gridTone, primaryHex: primaryHex)

            ScrollView(.vertical) {
                VStack(spacing: 0) {
                    Color.clear.frame(height: dateCapsuleTop + dateCapsuleHeight + dateCapsuleGap)
                    weekPager(
                        width: width,
                        gridHeight: gridHeight,
                        axisTone: axisTone,
                        gridTone: gridTone,
                        gridAccent: gridAccent
                    )
                    Color.clear.frame(height: bottomSpacer)
                }
            }
            .scrollIndicators(.hidden)
            .overlay(alignment: .top) {
                dateCapsule(width: width, tone: axisTone, accent: axisAccent)
                    .padding(.top, dateCapsuleTop)
            }
            .overlay(alignment: .bottom) {
                bottomControls
            }
        }
        .background(WKWallpaperBackground())
        .navigationTitle("课表")
        .navigationBarTitleDisplayMode(.inline)
        .wkFullScreenDetail()
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) { toolbarMenu }
        }
        .overlay(alignment: .top) { noticeBar }
        .onAppear {
            let week = min(max(store.currentWeek, 1), maxWeek)
            selectedWeek = week
            showWeekendHint = !settings.weekendHintSeen
        }
        .onChange(of: targetDays) { _, days in
            withAnimation(.timingCurve(0.4, 0, 0.2, 1, duration: 0.26)) {
                saturdayWeight = days >= 6 ? 1 : 0
                sundayWeight = days >= 7 ? 1 : 0
            }
        }
        .onChange(of: store.courses) { _, _ in
            let week = min(max(selectedWeek, 1), maxWeek)
            if week != selectedWeek {
                selectedWeek = week
            }
        }
        .onChange(of: store.anchor) { _, _ in
            let week = min(max(store.currentWeek, 1), maxWeek)
            selectedWeek = week
        }
        .sheet(isPresented: $showAdd) {
            AddCourseView(store: store)
        }
        .sheet(item: $detail) { selection in
            CourseDetailSheet(
                course: selection.course,
                week: selection.week,
                date: selection.date,
                store: store,
                termName: TermCode.displayName(TermCode.current())
            )
        }
        .sheet(isPresented: $showSettings) {
            ScheduleSettingsSheet(store: store)
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showLogin) {
            LoginView()
        }
        .confirmationDialog(
            "刷新会替换当前 \(store.courses.count) 门课",
            isPresented: $showImportConfirm,
            titleVisibility: .visible
        ) {
            Button("替换并导入") { importSchedule() }
            Button("取消", role: .cancel) {}
        } message: {
            Text("导入的是本学期教务课表，手动添加的课程会被清掉。")
        }
        .alert("周末课表", isPresented: $showWeekendHint) {
            Button("知道了") {
                settings.markWeekendHintSeen()
            }
        } message: {
            Text("智能显示默认开启：周六有课就显示周六，周日也有课才显示到周日；整周都没有周末课时只显示周一到周五。关闭后固定显示七天。")
        }
    }

    // MARK: - 顶栏

    private var toolbarMenu: some View {
        Menu {
            Button {
                if auth.loggedIn {
                    if store.hasCourses { showImportConfirm = true } else { importSchedule() }
                } else {
                    showLogin = true
                }
            } label: {
                Label(importing ? "正在刷新…" : "刷新课表", systemImage: "arrow.clockwise")
            }
            .disabled(importing)

            Button {
                showAdd = true
            } label: {
                Label("手动添加课程", systemImage: "plus")
            }

            if store.hasCourses {
                Button(role: .destructive) {
                    store.replaceAll([])
                    importMessage = "已清空本课表。"
                } label: {
                    Label("清空课表", systemImage: "trash")
                }
            }

            Divider()

            Button {
                showSettings = true
            } label: {
                Label("课表设置", systemImage: "gearshape")
            }
        } label: {
            if importing {
                ProgressView().controlSize(.small)
            } else {
                Image(systemName: "ellipsis.circle")
                    .wkFont(size: 16, weight: .semibold)
            }
        }
        .accessibilityLabel("课表操作")
    }

    @ViewBuilder
    private var noticeBar: some View {
        if let importMessage {
            Text(importMessage)
                .wkFont(size: 12, weight: .medium)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(.regularMaterial, in: Capsule())
                .padding(.top, 56)
                .transition(.move(edge: .top).combined(with: .opacity))
                .task {
                    try? await Task.sleep(nanoseconds: 2_600_000_000)
                    withAnimation { self.importMessage = nil }
                }
        }
    }

    // MARK: - 取色

    private func canvasTone(isAxis: Bool) -> ScheduleTone {
        var light = !dark
        if settings.wallpaper == .custom, let image = settings.customWallpaper {
            let left: CGFloat = isAxis ? 0 : 0.03
            let right: CGFloat = isAxis ? 0.13 : 0.97
            if let luminance = image.wkMeanLuminance(
                left: left,
                top: 0.2,
                right: right,
                bottom: 0.94,
                dim: settings.wallpaperDim(dark: dark)
            ) {
                light = luminance >= 0.56
            }
        }
        return light ? .lightTone : .darkTone
    }

    private func scheduleAccent(tone: ScheduleTone, primaryHex: UInt32) -> Color {
        if tone.light {
            return Color(hex: primaryHex)
        }
        return Color(hex: mixHex(primaryHex, toward: 0xFFFFFF, amount: 0.5))
    }

    private func mixHex(_ value: UInt32, toward other: UInt32, amount: Double) -> UInt32 {
        var result: UInt32 = 0
        for shift in stride(from: 16, through: 0, by: -8) {
            let a = Double((value >> UInt32(shift)) & 0xFF)
            let b = Double((other >> UInt32(shift)) & 0xFF)
            let mixed = (a + (b - a) * amount).rounded()
            result |= UInt32(min(255, max(0, mixed))) << UInt32(shift)
        }
        return result
    }

    // MARK: - 日期胶囊

    private func dateCapsule(width: CGFloat, tone: ScheduleTone, accent: Color) -> some View {
        let columnsWidth = max(1, width - axisLeftInset - axisWidth - pageGutter)
        let denominator = 5 + saturdayWeight + sundayWeight
        let weekdayWidth = columnsWidth / max(1, denominator)
        let saturdayWidth = columnsWidth * max(0, saturdayWeight) / max(1, denominator)
        let sundayWidth = columnsWidth * max(0, sundayWeight) / max(1, denominator)

        return HStack(spacing: 0) {
            Color.clear.frame(width: axisLeftInset, height: dateCapsuleHeight)

            Text("\(selectedWeek)周")
                .wkFont(size: 12, weight: .semibold)
                .foregroundStyle(selectedWeek == store.currentWeek ? accent : tone.primary)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .scaleEffect(1, anchor: .center)
                .frame(width: axisWidth, height: dateCapsuleHeight)
                .shadow(color: tone.halo, radius: 1.2)

            ForEach(1...5, id: \.self) { day in
                weekdayHeaderCell(day, width: weekdayWidth, tone: tone, accent: accent)
            }
            weekdayHeaderCell(6, width: saturdayWidth, tone: tone, accent: accent)
                .opacity(Double(saturdayWeight))
                .clipped()
            weekdayHeaderCell(7, width: sundayWidth, tone: tone, accent: accent)
                .opacity(Double(sundayWeight))
                .clipped()

            Color.clear.frame(width: pageGutter, height: dateCapsuleHeight)
        }
        .frame(width: width, height: dateCapsuleHeight, alignment: .leading)
        .clipped()
        .accessibilityElement(children: .combine)
        .accessibilityLabel("第 \(selectedWeek) 周")
    }

    private func weekdayHeaderCell(_ day: Int, width: CGFloat, tone: ScheduleTone, accent: Color) -> some View {
        let date = store.date(week: selectedWeek, day: day)
        let isToday = Calendar.wk.isDateInToday(date)
        let parts = Calendar.wk.dateComponents([.month, .day], from: date)
        return VStack(spacing: 0) {
            Text(WKDate.weekdayTitle(day))
                .wkFont(size: 11, weight: isToday ? .semibold : .medium)
                .foregroundStyle(isToday ? accent : tone.secondary)
                .lineLimit(1)
                .shadow(color: tone.halo, radius: 1.2)
            Text("\(parts.month ?? 1)/\(parts.day ?? 1)")
                .wkFont(size: 9)
                .foregroundStyle(isToday ? accent : tone.tertiary)
                .lineLimit(1)
                .shadow(color: tone.halo, radius: 1.2)
        }
        .frame(width: max(0, width), height: dateCapsuleHeight)
    }

    // MARK: - 每周分页

    private func weekPager(
        width: CGFloat,
        gridHeight: CGFloat,
        axisTone: ScheduleTone,
        gridTone: ScheduleTone,
        gridAccent: Color
    ) -> some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal) {
                // 不用 LazyHStack：懒加载在初始非第 1 周时算不准页宽和滚动偏移，
                // 滑到后面的周次也会出现整页错位；周数最多 30，全部铺开更稳。
                HStack(spacing: 0) {
                    ForEach(1...maxWeek, id: \.self) { week in
                        weekPage(
                            week,
                            width: width,
                            gridHeight: gridHeight,
                            axisTone: axisTone,
                            gridTone: gridTone,
                            gridAccent: gridAccent
                        )
                        .frame(width: width, height: gridHeight, alignment: .topLeading)
                        .id(week)
                    }
                }
            }
            .scrollTargetBehavior(.paging)
            .scrollIndicators(.hidden)
            .frame(width: width, height: gridHeight)
            .onScrollGeometryChange(for: CGFloat.self) { geometry in
                let pageWidth = max(1, geometry.containerSize.width)
                return geometry.contentOffset.x / pageWidth
            } action: { _, page in
                pagerProgress = page
            }
            .onScrollPhaseChange { oldPhase, phase in
                guard phase == .idle else { return }
                switch oldPhase {
                case .idle:
                    return
                default:
                    syncSelectedWeekFromPager()
                }
            }
            .onAppear {
                scrollPager(proxy, to: selectedWeek)
            }
            .onChange(of: width) { _, _ in
                scrollPager(proxy, to: selectedWeek)
            }
            .onChange(of: maxWeek) { _, _ in
                scrollPager(proxy, to: selectedWeek)
            }
            .onChange(of: selectedWeek) { _, week in
                let current = Int(pagerProgress.rounded()) + 1
                guard current != week else { return }
                scrollPager(proxy, to: week)
            }
        }
    }

    /// 先等布局完成再滚到目标周，首帧进入当前周（非第 1 周）也能一次对齐。
    private func scrollPager(_ proxy: ScrollViewProxy, to week: Int) {
        let target = min(max(week, 1), maxWeek)
        DispatchQueue.main.async {
            var transaction = Transaction()
            transaction.animation = nil
            withTransaction(transaction) {
                proxy.scrollTo(target, anchor: .leading)
            }
        }
    }

    private func weekPage(
        _ week: Int,
        width: CGFloat,
        gridHeight: CGFloat,
        axisTone: ScheduleTone,
        gridTone: ScheduleTone,
        gridAccent: Color
    ) -> some View {
        let columnsWidth = max(1, width - axisLeftInset - axisWidth - pageGutter)
        let dayCount = settings.smartWeekend ? store.weekendColumnCount(week: week) : 7
        let columnWidth = columnsWidth / CGFloat(dayCount)

        return HStack(spacing: 0) {
            Color.clear.frame(width: axisLeftInset, height: gridHeight)
            timeAxis(height: gridHeight, tone: axisTone)
            HStack(spacing: 0) {
                ForEach(1...dayCount, id: \.self) { day in
                    dayColumn(
                        day: day,
                        week: week,
                        columnWidth: columnWidth,
                        gridHeight: gridHeight,
                        isLast: day == dayCount,
                        tone: gridTone,
                        accent: gridAccent
                    )
                }
            }
            .frame(width: columnsWidth, height: gridHeight, alignment: .topLeading)
            .clipped()
            Color.clear.frame(width: pageGutter, height: gridHeight)
        }
        .frame(width: width, height: gridHeight, alignment: .topLeading)
    }

    private func timeAxis(height: CGFloat, tone: ScheduleTone) -> some View {
        VStack(spacing: 0) {
            ForEach(store.sections) { section in
                VStack(spacing: 1) {
                    Text("\(section.number)")
                        .wkFont(size: 10, weight: .medium)
                        .foregroundStyle(tone.secondary)
                        .lineLimit(1)
                        .shadow(color: tone.halo, radius: 1.2)
                    Text(section.start)
                        .wkFont(size: 8)
                        .foregroundStyle(tone.tertiary)
                        .lineLimit(1)
                        .shadow(color: tone.halo, radius: 1.2)
                    Text(section.end)
                        .wkFont(size: 8)
                        .foregroundStyle(tone.tertiary)
                        .lineLimit(1)
                        .shadow(color: tone.halo, radius: 1.2)
                }
                .frame(width: axisWidth, height: rowHeight)
            }
        }
        .frame(width: axisWidth, height: height, alignment: .top)
    }

    private func dayColumn(
        day: Int,
        week: Int,
        columnWidth: CGFloat,
        gridHeight: CGFloat,
        isLast: Bool,
        tone: ScheduleTone,
        accent: Color
    ) -> some View {
        let isToday = week == store.currentWeek && day == WKDate.todayWeekday
        let todayTint = tone.light ? Color.black.opacity(0.05) : Color.white.opacity(0.07)

        return ZStack(alignment: .topLeading) {
            if isToday {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(todayTint)
                    .overlay {
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .strokeBorder(accent.opacity(0.5), lineWidth: 1)
                    }
                    .frame(width: columnWidth, height: gridHeight)
            }

            Path { path in
                if sectionCount > 1 {
                    for index in 1..<sectionCount {
                        let y = rowHeight * CGFloat(index)
                        path.move(to: CGPoint(x: 0, y: y))
                        path.addLine(to: CGPoint(x: columnWidth, y: y))
                    }
                }
                if !isLast {
                    let x = columnWidth - 0.25
                    path.move(to: CGPoint(x: x, y: 0))
                    path.addLine(to: CGPoint(x: x, y: gridHeight))
                }
            }
            .stroke(tone.grid, lineWidth: 0.5)

            ForEach(store.courses(on: day, week: week)) { course in
                courseCell(
                    course,
                    week: week,
                    day: day,
                    columnWidth: columnWidth,
                    gridHeight: gridHeight
                )
            }
        }
        .frame(width: columnWidth, height: gridHeight, alignment: .topLeading)
    }

    private func courseCell(
        _ course: Course,
        week: Int,
        day: Int,
        columnWidth: CGFloat,
        gridHeight: CGFloat
    ) -> some View {
        let start = min(max(course.startSection, 1), sectionCount)
        let end = min(max(course.endSection, start), sectionCount)
        let span = max(1, end - start + 1)
        return Button {
            detail = SelectedCourse(
                course: course,
                week: week,
                date: store.date(week: week, day: day)
            )
        } label: {
            courseBlock(course, week: week, span: span)
                .frame(
                    width: max(1, columnWidth - 4),
                    height: max(1, rowHeight * CGFloat(span) - 4)
                )
        }
        .buttonStyle(.plain)
        .offset(x: 2, y: rowHeight * CGFloat(start - 1) + 2)
    }

    private func courseBlock(_ course: Course, week: Int, span: Int) -> some View {
        let pair = CoursePalette.pair(CoursePalette.index(for: course.name), dark: dark)
        let rim = Color.white.opacity(dark ? 0.10 : 0.32)
        let shape = RoundedRectangle(cornerRadius: 11, style: .continuous)
        let room = course.roomForWeek(week)

        return VStack(alignment: .leading, spacing: 1) {
            Text(course.name)
                .wkFont(size: 10, weight: .semibold)
                .lineLimit(span >= 2 ? 4 : 2)
            if !room.isEmpty {
                Text(room)
                    .wkFont(size: 8)
                    .opacity(0.82)
                    .lineLimit(1)
                    .minimumScaleFactor(0.625)
            }
        }
        .foregroundStyle(pair.content)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .padding(.horizontal, 4)
        .padding(.vertical, 3)
        .background(pair.background.opacity(dark ? 0.70 : 0.68), in: shape)
        .clipShape(shape)
        .overlay {
            shape.strokeBorder(
                LinearGradient(
                    colors: [rim, rim.opacity(0.2)],
                    startPoint: .top,
                    endPoint: .bottom
                ),
                lineWidth: 0.7
            )
        }
        .contentShape(shape)
    }

    // MARK: - 底部控件

    private var bottomControls: some View {
        let isCurrent = selectedWeek == store.currentWeek
        return HStack(alignment: .center, spacing: bottomPillGap) {
            Slider(
                value: weekSliderBinding,
                in: 1...Double(maxWeek),
                step: 1
            )
            .tint(settings.accentColor)
            .frame(height: bottomControlHeight)

            Button {
                select(store.currentWeek)
            } label: {
                Text(isCurrent ? "本周" : "返回本周")
                    .wkFont(size: 11, weight: .medium)
            }
            .wkNativeButtonStyle(prominent: false)
            .controlSize(.small)
            .tint(settings.accentColor)
            .disabled(isCurrent)
            .accessibilityLabel(isCurrent ? "当前是本周" : "返回本周")
        }
        .padding(.horizontal, bottomBarInset)
        .padding(.bottom, bottomControlGap)
    }

    private var weekSliderBinding: Binding<Double> {
        Binding(
            get: { Double(selectedWeek) },
            set: { value in
                let week = Int(value.rounded())
                if week != selectedWeek {
                    select(week)
                }
            }
        )
    }

    /// 选周：滑条、返回本周统一走这里；pager 瞬间对齐，避免滚动动画干扰拖动。
    private func select(_ week: Int) {
        let clamped = min(max(week, 1), maxWeek)
        guard clamped != selectedWeek else { return }
        selectedWeek = clamped
        WKHaptics.selection()
    }

    private func syncSelectedWeekFromPager() {
        let target = min(max(Int(pagerProgress.rounded()) + 1, 1), maxWeek)
        guard target != selectedWeek else { return }
        selectedWeek = target
        WKHaptics.selection()
    }

    // MARK: - 导入

    private func importSchedule() {
        guard !importing else { return }
        importing = true
        importMessage = nil
        Task {
            do {
                let term = TermCode.current()
                let imported = try await ScheduleImporter.fetch(term: term)
                let courses = imported.map { item in
                    Course(
                        name: item.name,
                        teacher: item.teacher,
                        room: item.room,
                        className: item.className,
                        weekday: item.weekday,
                        startSection: max(1, min(item.startSection, store.sections.count)),
                        endSection: max(1, min(item.endSection, store.sections.count)),
                        colorIndex: CoursePalette.index(for: item.name),
                        weeks: item.weeks,
                        roomWeeks: item.roomWeeks
                    )
                }
                await MainActor.run {
                    store.replaceAll(courses)
                    let week = min(max(store.currentWeek, 1), maxWeek)
                    selectedWeek = week
                    importMessage = imported.isEmpty
                        ? "教务没有返回本学期课程。"
                        : "已导入 \(courses.count) 门课。"
                    WKHaptics.notify(.success)
                }
            } catch {
                await MainActor.run {
                    importMessage = auth.friendly(error)
                    if (error as? SsoError)?.sessionExpired == true {
                        auth.noteSessionExpired()
                    }
                    WKHaptics.notify(.error)
                }
            }
            await MainActor.run { importing = false }
        }
    }
}

// MARK: - 配色

private struct ScheduleTone {
    let light: Bool
    let primary: Color
    let secondary: Color
    let tertiary: Color
    let halo: Color
    let grid: Color

    static let lightTone = ScheduleTone(
        light: true,
        primary: Color(hex: 0x0E1015),
        secondary: Color(hex: 0x22262D),
        tertiary: Color(hex: 0x3D424C),
        halo: Color.white.opacity(0.72),
        grid: Color.black.opacity(0.13)
    )

    static let darkTone = ScheduleTone(
        light: false,
        primary: Color(hex: 0xF8F9FB),
        secondary: Color(hex: 0xE4E7ED),
        tertiary: Color(hex: 0xC6CBD6),
        halo: Color.black.opacity(0.62),
        grid: Color.white.opacity(0.16)
    )
}

private extension UIImage {
    /// 取归一化矩形区域内的平均亮度（0…1），再乘压暗系数。
    func wkMeanLuminance(
        left: CGFloat,
        top: CGFloat,
        right: CGFloat,
        bottom: CGFloat,
        dim: Double
    ) -> Double? {
        guard let cg = cgImage, cg.width > 0, cg.height > 0 else { return nil }
        let side = 32
        var pixels = [UInt8](repeating: 0, count: side * side * 4)
        let drawn = pixels.withUnsafeMutableBytes { raw -> Bool in
            guard let base = raw.baseAddress, let context = CGContext(
                data: base,
                width: side,
                height: side,
                bitsPerComponent: 8,
                bytesPerRow: side * 4,
                space: CGColorSpaceCreateDeviceRGB(),
                bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            ) else { return false }
            context.interpolationQuality = .low
            context.draw(cg, in: CGRect(x: 0, y: 0, width: side, height: side))
            return true
        }
        guard drawn else { return nil }
        let x0 = max(0, min(side - 1, Int(CGFloat(side) * left)))
        let x1 = max(x0, min(side - 1, Int(CGFloat(side) * right)))
        let y0 = max(0, min(side - 1, Int(CGFloat(side) * top)))
        let y1 = max(y0, min(side - 1, Int(CGFloat(side) * bottom)))
        var sum = 0.0
        var count = 0
        for y in y0...y1 {
            for x in x0...x1 {
                let index = (y * side + x) * 4
                let r = Double(pixels[index]) / 255
                let g = Double(pixels[index + 1]) / 255
                let b = Double(pixels[index + 2]) / 255
                sum += 0.2126 * r + 0.7152 * g + 0.0722 * b
                count += 1
            }
        }
        guard count > 0 else { return nil }
        let shade = 1 - dim.clamped(to: 0...0.92)
        return (sum / Double(count)) * shade
    }
}

// MARK: - 课程详情 & 课表设置

private struct SelectedCourse: Identifiable {
    let course: Course
    let week: Int
    let date: Date

    var id: String { "\(course.id.uuidString)-\(week)" }
}

private struct CourseDetailSheet: View {
    @Environment(AppSettings.self) private var settings
    @Environment(\.dismiss) private var dismiss
    let course: Course
    let week: Int
    let date: Date
    let store: ScheduleStore
    let termName: String

    var body: some View {
        let parts = Calendar.wk.dateComponents([.month, .day], from: date)
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text(course.name)
                    .wkFont(size: 20, weight: .bold)
                    .padding(.top, 18)
                Text(summaryText(month: parts.month ?? 1, day: parts.day ?? 1))
                    .wkFont(size: 13)
                    .foregroundStyle(.secondary)
                    .padding(.top, 4)

                VStack(spacing: 0) {
                    detailRow("时间", timeText)
                    detailDivider
                    detailRow("地点", course.roomSummary().isEmpty ? "未填写" : course.roomSummary())
                    detailDivider
                    detailRow("教师", course.teacher.isEmpty ? "未填写" : course.teacher)
                    if !course.className.isEmpty {
                        detailDivider
                        detailRow("班级", course.className)
                    }
                    detailDivider
                    detailRow("周次", Self.formatCourseWeeks(course.weeks))
                    detailDivider
                    detailRow("学期", termName)
                }
                .padding(.top, 10)

                WKProminentButton(title: "知道了") {
                    dismiss()
                }
                .padding(.top, 20)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 20)
        }
        .background(WKWallpaperBackground())
    }

    private func summaryText(month: Int, day: Int) -> String {
        "周\(WKDate.weekdayTitle(course.weekday)) · \(month)月\(day)日 · 第 \(week) 周"
    }

    private var timeText: String {
        let start = store.sections.first { $0.number == course.startSection }?.start ?? ""
        let end = store.sections.first { $0.number == course.endSection }?.end ?? ""
        let sections = course.startSection == course.endSection
            ? "第 \(course.startSection) 节"
            : "第 \(course.startSection)-\(course.endSection) 节"
        if start.isEmpty && end.isEmpty {
            return sections
        }
        return "\(sections)\n\(start.isEmpty ? "—" : start) – \(end.isEmpty ? "—" : end)"
    }

    private func detailRow(_ label: String, _ value: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Text(label)
                .wkFont(size: 13)
                .foregroundStyle(.secondary)
                .frame(width: 42, alignment: .leading)
                .padding(.top, 2)
            Text(value)
                .wkFont(size: 15)
                .foregroundStyle(.primary)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, 11)
    }

    private var detailDivider: some View {
        Divider()
    }

    /// 与安卓 formatCourseWeeks 一致：支持“1-15单周”与区间列表。
    static func formatCourseWeeks(_ weeks: Set<Int>) -> String {
        let sorted = weeks.sorted()
        guard !sorted.isEmpty else { return "未填写" }
        if sorted.count >= 3 {
            var arithmetic = true
            for index in 1..<sorted.count where sorted[index] != sorted[index - 1] + 2 {
                arithmetic = false
                break
            }
            if arithmetic {
                let parity = sorted[0] % 2 == 1 ? "单周" : "双周"
                return "\(sorted[0])-\(sorted.last ?? 0)\(parity)"
            }
        }
        var ranges: [(Int, Int)] = []
        var start = sorted[0]
        var previous = start
        for weekValue in sorted.dropFirst() {
            if weekValue == previous + 1 {
                previous = weekValue
            } else {
                ranges.append((start, previous))
                start = weekValue
                previous = weekValue
            }
        }
        ranges.append((start, previous))
        let label = ranges.map { $0.0 == $0.1 ? "\($0.0)" : "\($0.0)-\($0.1)" }.joined(separator: "、")
        return "\(label)周"
    }
}

private struct ScheduleSettingsSheet: View {
    @Bindable private var settings = AppSettings.shared
    @Environment(\.dismiss) private var dismiss
    let store: ScheduleStore

    var body: some View {
        let currentWeek = min(max(store.currentWeek, 1), max(1, store.maxWeek))
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("课表设置")
                    .wkFont(size: 20, weight: .bold)
                    .padding(.top, 18)

                HStack(alignment: .center, spacing: 16) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("智能显示周六日")
                            .wkFont(size: 15, weight: .semibold)
                        Text("关闭时始终显示七天；开启后按周判断，只在周末有课时多显示周六、周日")
                            .wkFont(size: 13)
                            .foregroundStyle(.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 8)
                    Toggle("", isOn: $settings.smartWeekend)
                        .labelsHidden()
                        .tint(settings.accentColor)
                }
                .padding(.vertical, 8)

                Divider()
                    .padding(.vertical, 4)

                HStack(alignment: .center, spacing: 10) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("当前周次")
                            .wkFont(size: 15, weight: .semibold)
                        Text("把本周设为第 \(currentWeek) 周")
                            .wkFont(size: 13)
                            .foregroundStyle(.secondary)
                    }
                    Spacer(minLength: 8)
                    stepperButton("−", enabled: currentWeek > 1) {
                        store.calibrateWeek(currentWeek - 1)
                    }
                    Text("\(currentWeek)")
                        .wkFont(size: 15, weight: .semibold)
                        .frame(width: 40)
                    stepperButton("+", enabled: currentWeek < store.maxWeek) {
                        store.calibrateWeek(currentWeek + 1)
                    }
                }
                .padding(.top, 10)

                Text("教务系统不返回当前周次，日期与今日课程会按这里的设置推算。")
                    .wkFont(size: 13)
                    .foregroundStyle(.secondary)
                    .padding(.top, 8)

                Text("学期：\(TermCode.displayName(TermCode.current()))")
                    .wkFont(size: 13)
                    .foregroundStyle(.secondary)
                    .padding(.top, 14)
                Text("更新于 \(stampText)")
                    .wkFont(size: 12)
                    .foregroundStyle(.tertiary)
                    .padding(.top, 2)

                WKProminentButton(title: "完成") {
                    dismiss()
                }
                .padding(.top, 18)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 20)
        }
        .background(WKWallpaperBackground())
    }

    private func stepperButton(_ text: String, enabled: Bool, action: @escaping () -> Void) -> some View {
        Button {
            WKHaptics.selection()
            action()
        } label: {
            Text(text)
                .wkFont(size: 18, weight: .medium)
        }
        .wkNativeButtonStyle(prominent: false)
        .buttonBorderShape(.circle)
        .tint(settings.accentColor)
        .disabled(!enabled)
    }

    private var stampText: String {
        guard store.fetchedAt != .distantPast else { return "—" }
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateFormat = "M月d日 HH:mm"
        return formatter.string(from: store.fetchedAt)
    }
}

struct AddCourseView: View {
    @Environment(\.dismiss) private var dismiss
    let store: ScheduleStore

    @State private var name = ""
    @State private var room = ""
    @State private var weekday = 1
    @State private var startSection = 1
    @State private var endSection = 2

    var body: some View {
        NavigationStack {
            Form {
                Section("课程") {
                    TextField("课程名", text: $name)
                    TextField("教室（可选）", text: $room)
                }

                Section("时间") {
                    Picker("星期", selection: $weekday) {
                        ForEach(1...7, id: \.self) { day in
                            Text("周\(WKDate.weekdayTitle(day))").tag(day)
                        }
                    }
                    Picker("开始节次", selection: $startSection) {
                        ForEach(store.sections) { section in
                            Text("第 \(section.number) 节").tag(section.number)
                        }
                    }
                    Picker("结束节次", selection: $endSection) {
                        ForEach(store.sections) { section in
                            Text("第 \(section.number) 节").tag(section.number)
                        }
                    }
                }
            }
            .navigationTitle("添加课程")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") { save() }
                        .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private func save() {
        let start = min(startSection, endSection)
        let end = max(startSection, endSection)
        let trimmedName = name.trimmingCharacters(in: .whitespaces)
        store.add(
            Course(
                name: trimmedName,
                room: room.trimmingCharacters(in: .whitespaces),
                weekday: weekday,
                startSection: start,
                endSection: end,
                colorIndex: CoursePalette.index(for: trimmedName)
            )
        )
        dismiss()
    }
}

#Preview {
    NavigationStack {
        ScheduleView()
    }
    .environment(AppSettings.shared)
}
