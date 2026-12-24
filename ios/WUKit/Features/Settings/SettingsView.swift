import SwiftUI
import PhotosUI
import UIKit

/// 设置：个性化与关于，结构对齐 Android 最新版设置页（HDR 实验页与接口连通性检测已移除）。
struct SettingsView: View {
    @State private var checkingUpdate = false
    @State private var outcome: UpdateOutcome?
    @Environment(AppSettings.self) private var settings
    @Environment(\.openURL) private var openURL

    private var outcomePresented: Binding<Bool> {
        Binding(
            get: { outcome != nil },
            set: { if !$0 { outcome = nil } }
        )
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                navCard(
                    title: "个性化",
                    summary: "壁纸、外观与演示模式",
                    destination: PersonalizationView()
                )

                WKSectionTitle(text: "关于")
                    .padding(.top, 8)

                updateCard
                autoUpdateCard
                gitHubCard

                Color.clear.frame(height: 32)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
        }
        .background(WKWallpaperBackground())
        .scrollIndicators(.hidden)
        .navigationTitle("设置")
        .toolbarTitleDisplayMode(.inlineLarge)
        .alert(outcomeTitle, isPresented: outcomePresented) {
            if case let .available(latest, _, url)? = outcome {
                Button("前往下载") {
                    UpdateCenter.dismiss(version: latest)
                    if let url { openURL(url) }
                    outcome = nil
                }
                Button("稍后", role: .cancel) {
                    UpdateCenter.dismiss(version: latest)
                    outcome = nil
                }
            } else if case .failed? = outcome {
                Button("重试") { checkUpdate() }
                Button("取消", role: .cancel) { outcome = nil }
            } else {
                Button("知道了") { outcome = nil }
            }
        } message: {
            Text(outcomeMessage)
        }
    }

    private func navCard<Destination: View>(
        title: String,
        summary: String,
        destination: Destination
    ) -> some View {
        NavigationLink {
            destination
        } label: {
            GlassCard(padding: 0) {
                rowContent(title: title, summary: summary) {
                    Image(systemName: "chevron.right")
                        .wkFont(size: 14, weight: .semibold)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .buttonStyle(WKPressStyle())
    }

    private var updateCard: some View {
        Button {
            checkUpdate()
        } label: {
            GlassCard(padding: 0) {
                rowContent(
                    title: "检查更新",
                    summary: checkingUpdate
                        ? "正在通过 GitHub Releases 检查…"
                        : "当前版本 \(MeView.version) · 通过 GitHub Releases 检查"
                ) {
                    if checkingUpdate {
                        ProgressView()
                            .controlSize(.small)
                    } else {
                        Image(systemName: "chevron.right")
                            .wkFont(size: 14, weight: .semibold)
                            .foregroundStyle(.secondary)
                    }
                }
            }
        }
        .buttonStyle(WKPressStyle())
        .disabled(checkingUpdate)
    }

    private var autoUpdateCard: some View {
        GlassCard(padding: 0) {
            Toggle(isOn: Binding(
                get: { settings.autoUpdateCheck },
                set: { settings.autoUpdateCheck = $0 }
            )) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("自动检查更新")
                        .wkFont(size: 16, weight: .semibold)
                    Text("启动时在后台检查 GitHub Releases，有新版本时提示")
                        .wkFont(size: 13)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .tint(settings.accentColor)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
    }

    private var gitHubCard: some View {
        Link(destination: UpdateCenter.repoPage) {
            GlassCard(padding: 0) {
                rowContent(
                    title: "GitHub 项目",
                    summary: "Kudonly/WUKit · 查看源码与发布版本"
                ) {
                    Image(systemName: "chevron.right")
                        .wkFont(size: 14, weight: .semibold)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .buttonStyle(WKPressStyle())
    }

    private func rowContent<Trailing: View>(
        title: String,
        summary: String,
        @ViewBuilder trailing: () -> Trailing
    ) -> some View {
        HStack(alignment: .center, spacing: 16) {
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .wkFont(size: 16, weight: .semibold)
                    .foregroundStyle(.primary)
                Text(summary)
                    .wkFont(size: 13)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
            trailing()
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    // MARK: - 检查更新

    private var outcomeTitle: String {
        switch outcome {
        case .available?: return "发现新版本"
        case .latest?: return "已是最新版本"
        case .failed?: return "检查更新失败"
        case nil: return ""
        }
    }

    private var outcomeMessage: String {
        switch outcome {
        case let .available(latest, notes, _)?:
            let base = "当前版本 \(MeView.version) · 最新版本 \(latest)"
            return notes.isEmpty ? base : "\(base)\n\n\(notes)"
        case .latest?:
            return "当前版本 \(MeView.version) 已是最新版本。"
        case let .failed(message)?:
            return message
        case nil:
            return ""
        }
    }

    private func checkUpdate() {
        guard !checkingUpdate else { return }
        checkingUpdate = true
        Task {
            let next = await UpdateCenter.check()
            await MainActor.run {
                checkingUpdate = false
                outcome = next
            }
        }
    }
}

/// 检查更新的统一入口：手动检查（设置页）和启动自动检查（RootView）共用。
enum UpdateCenter {
    static let repo = "Kudonly/WUKit"
    static let repoPage = URL(string: "https://github.com/\(repo)")!
    static let latestAPI = URL(string: "https://api.github.com/repos/\(repo)/releases/latest")!
    static let releasesPage = URL(string: "https://github.com/\(repo)/releases")!
    /// 自动检查的节流间隔：同一台设备最多每 24 小时自动请求一次 GitHub。
    static let autoCheckInterval: TimeInterval = 24 * 60 * 60
    private static let lastAutoCheckKey = "wk.update.lastAutoCheck"
    private static let dismissedVersionKey = "wk.update.dismissedVersion"

    static var currentVersion: String {
        Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.0"
    }

    static func check() async -> UpdateOutcome {
        do {
            var request = URLRequest(url: latestAPI)
            request.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
            request.timeoutInterval = 15
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let http = response as? HTTPURLResponse, http.statusCode == 200 else {
                throw URLError(.badServerResponse)
            }
            guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
                  let tag = root["tag_name"] as? String
            else {
                throw URLError(.cannotParseResponse)
            }
            let latest = tag.trimmingCharacters(in: CharacterSet(charactersIn: "vV "))
            let notes = (root["body"] as? String ?? "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
            let link = root["html_url"] as? String ?? releasesPage.absoluteString
            if UpdateOutcome.isNewer(latest, than: currentVersion) {
                return .available(latest: latest, notes: notes, url: URL(string: link))
            }
            return .latest
        } catch {
            return .failed(message: "无法连接 GitHub Releases，请检查网络后重试。")
        }
    }

    /// 启动时自动检查：开关关闭、24 小时内查过、或该版本已被「稍后」跳过时返回 nil。
    static func autoCheck(settings: AppSettings) async -> UpdateOutcome? {
        guard settings.autoUpdateCheck else { return nil }
        let defaults = UserDefaults.standard
        let now = Date().timeIntervalSince1970
        if now - defaults.double(forKey: lastAutoCheckKey) < autoCheckInterval { return nil }
        defaults.set(now, forKey: lastAutoCheckKey)
        let outcome = await check()
        guard case let .available(latest, _, _) = outcome else { return nil }
        if defaults.string(forKey: dismissedVersionKey) == latest { return nil }
        return outcome
    }

    /// 新版本被「稍后」或点开下载后，自动检查不再为同一版本弹窗。
    static func dismiss(version: String) {
        UserDefaults.standard.set(version, forKey: dismissedVersionKey)
    }
}

enum UpdateOutcome {
    case available(latest: String, notes: String, url: URL?)
    case latest
    case failed(message: String)

    static func isNewer(_ latest: String, than current: String) -> Bool {
        let a = versionParts(latest)
        let b = versionParts(current)
        let count = max(a.count, b.count)
        guard count > 0 else { return false }
        for index in 0..<count {
            let x = index < a.count ? a[index] : 0
            let y = index < b.count ? b[index] : 0
            if x != y { return x > y }
        }
        return false
    }

    private static func versionParts(_ raw: String) -> [Int] {
        let head = raw.split(separator: "-").first.map(String.init) ?? raw
        let numbers = head.split(separator: ".").compactMap { piece -> Int? in
            let digits = piece.prefix { $0.isNumber }
            return Int(digits)
        }
        guard !numbers.isEmpty else { return [] }
        return numbers
    }
}

// MARK: - 个性化

struct PersonalizationView: View {
    @Bindable private var settings = AppSettings.shared
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    @State private var photoItem: PhotosPickerItem?
    @State private var importing = false
    @State private var cropSource: CropSource?
    @State private var palettePickerOpen = false
    @State private var dragScale: Double?

    private var dark: Bool { scheme == .dark }
    private var photoKey: String { photoItem?.itemIdentifier ?? "" }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                WKSectionTitle(text: "壁纸")
                    .padding(.top, 8)
                wallpaperPicker
                if settings.wallpaper == .custom && settings.hasCustomWallpaper {
                    brightnessCard
                }

                WKSectionTitle(text: "外观")
                    .padding(.top, 4)
                appearanceCard

                if settings.wallpaper == .custom {
                    themeCard
                        .padding(.top, 12)
                }

                fontCard
                    .padding(.top, 4)

                paletteCard

                WKSectionTitle(text: "其他")
                    .padding(.top, 4)
                otherCard

                Color.clear.frame(height: 32)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
        }
        .background(WKWallpaperBackground())
        .scrollIndicators(.hidden)
        .navigationTitle("个性化")
        .toolbarTitleDisplayMode(.inlineLarge)
        .onChange(of: photoKey) { _, _ in
            importWallpaper()
        }
        .fullScreenCover(item: $cropSource) { item in
            WallpaperCropView(
                source: item.image,
                onConfirm: { cropped in
                    importing = true
                    settings.setCustomWallpaper(cropped)
                    cropSource = nil
                    importing = false
                },
                onCancel: { cropSource = nil }
            )
        }
        .sheet(isPresented: $palettePickerOpen) {
            PaletteSchemePickerSheet()
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
        }
    }

    // MARK: 壁纸

    private var wallpaperPicker: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 12) {
                PhotosPicker(selection: $photoItem, matching: .images, photoLibrary: .shared()) {
                    wallpaperTileBody(label: "相册", selected: false) {
                        ZStack {
                            Color.primary.opacity(0.08)
                            if importing {
                                ProgressView()
                            } else {
                                Image(systemName: "plus")
                                    .wkFont(size: 26, weight: .medium)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                }
                .buttonStyle(.plain)

                if settings.hasCustomWallpaper {
                    Button {
                        withAnimation(.snappy(duration: 0.2)) {
                            settings.setWallpaper(.custom)
                        }
                    } label: {
                        wallpaperTileBody(
                            label: WKWallpaperKind.custom.label,
                            selected: settings.wallpaper == .custom
                        ) {
                            if let image = settings.customWallpaper {
                                Image(uiImage: image)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: 84, height: 116)
                                    .clipped()
                            } else {
                                Color.primary.opacity(0.08)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }

                ForEach(WKWallpaperKind.allCases.filter { !$0.isCustom }) { kind in
                    Button {
                        withAnimation(.snappy(duration: 0.2)) {
                            settings.setWallpaper(kind)
                        }
                    } label: {
                        wallpaperTileBody(label: kind.label, selected: settings.wallpaper == kind) {
                            LinearGradient(
                                stops: kind.gradientStops(dark: dark) ?? [],
                                startPoint: .top,
                                endPoint: .bottom
                            )
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 4)
            .padding(.vertical, 4)
        }
        .scrollIndicators(.hidden)
    }

    private func wallpaperTileBody<Content: View>(
        label: String,
        selected: Bool,
        @ViewBuilder content: () -> Content
    ) -> some View {
        VStack(spacing: 6) {
            ZStack {
                content()
            }
            .frame(width: 84, height: 116)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(
                        selected ? settings.accentColor : Color.primary.opacity(0.16),
                        lineWidth: selected ? 2 : 1
                    )
            }

            Text(label)
                .wkFont(size: 13, weight: selected ? .medium : .regular)
                .foregroundStyle(selected ? settings.accentColor : Color.secondary)
                .lineLimit(1)
        }
        .frame(width: 84)
        .padding(.vertical, 2)
        .contentShape(Rectangle())
    }

    private var brightnessBinding: Binding<Double> {
        Binding(
            get: { settings.wallpaperBrightness(dark: dark) },
            set: { settings.setCustomBrightness($0, dark: dark) }
        )
    }

    private var brightnessCard: some View {
        let brightness = settings.wallpaperBrightness(dark: dark)
        return GlassCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text("背景亮度")
                        .wkFont(size: 16, weight: .semibold)
                    Spacer()
                    Text("\(Int((brightness * 100).rounded()))%")
                        .wkFont(size: 13)
                        .foregroundStyle(.secondary)
                }
                Slider(value: brightnessBinding, in: 0.5...1)
                    .tint(settings.accentColor)
            }
        }
    }

    // MARK: 外观

    private var appearanceCard: some View {
        GlassCard(padding: 0) {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("深浅色模式")
                        .wkFont(size: 16, weight: .semibold)
                    Text("选择应用的显示模式")
                        .wkFont(size: 13)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 8)
                Menu {
                    ForEach(WKThemeMode.allCases) { mode in
                        Button(mode.label) {
                            withAnimation(.snappy(duration: 0.2)) {
                                settings.themeMode = mode
                            }
                        }
                    }
                } label: {
                    HStack(spacing: 4) {
                        Text(settings.themeMode.label)
                            .wkFont(size: 14, weight: .medium)
                        Image(systemName: "chevron.up.chevron.down")
                            .wkFont(size: 10, weight: .semibold)
                    }
                    .foregroundStyle(settings.accentColor)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
    }

    private var themeCard: some View {
        GlassCard(padding: 0) {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("主题")
                        .wkFont(size: 16, weight: .semibold)
                    Text(settings.cardStyle.summary)
                        .wkFont(size: 13)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 8)
                Menu {
                    ForEach(WKCardStyle.allCases) { style in
                        Button(style.label) {
                            withAnimation(.snappy(duration: 0.22)) {
                                settings.cardStyle = style
                            }
                        }
                    }
                } label: {
                    HStack(spacing: 4) {
                        Text(settings.cardStyle.label)
                            .wkFont(size: 14, weight: .medium)
                        Image(systemName: "chevron.up.chevron.down")
                            .wkFont(size: 10, weight: .semibold)
                    }
                    .foregroundStyle(settings.accentColor)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
    }

    // MARK: 字号

    private var followingSystem: Bool {
        settings.textScale <= AppSettings.textScaleFollowSystem && dragScale == nil
    }

    private var shownTextScale: Double {
        if let dragScale {
            return dragScale
        }
        if settings.textScale <= AppSettings.textScaleFollowSystem {
            return Double(WKFontSystem.scale(dynamicTypeSize)).clamped(to: AppSettings.textScaleMin...AppSettings.textScaleMax)
        }
        return settings.textScale.clamped(to: AppSettings.textScaleMin...AppSettings.textScaleMax)
    }

    private var fontSliderBinding: Binding<Double> {
        Binding(
            get: { shownTextScale },
            set: { dragScale = $0 }
        )
    }

    private var fontCard: some View {
        GlassCard {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .center, spacing: 12) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("字号")
                            .wkFont(size: 16, weight: .semibold)
                        Text("单独调节后只影响本应用")
                            .wkFont(size: 13)
                            .foregroundStyle(.secondary)
                    }
                    Spacer(minLength: 8)
                    Button {
                        dragScale = nil
                        settings.setTextScale(AppSettings.textScaleFollowSystem)
                    } label: {
                        Text("跟随系统")
                            .wkFont(size: 13, weight: followingSystem ? .medium : .regular)
                            .foregroundStyle(followingSystem ? settings.onAccentColor : Color.secondary)
                            .padding(.horizontal, 16)
                            .frame(minHeight: 38)
                            .background(
                                followingSystem ? settings.accentColor : Color.primary.opacity(0.08),
                                in: Capsule()
                            )
                    }
                    .buttonStyle(.plain)
                }

                HStack {
                    Text("大小")
                        .wkFont(size: 13)
                        .foregroundStyle(.secondary)
                    Spacer()
                    Text(followingSystem ? "跟随系统" : "\(Int((shownTextScale * 100).rounded()))%")
                        .wkFont(size: 13)
                        .foregroundStyle(.secondary)
                }

                Slider(
                    value: fontSliderBinding,
                    in: 0.85...1.40,
                    onEditingChanged: { editing in
                        if !editing {
                            if let value = dragScale {
                                settings.setTextScale(value)
                            }
                            dragScale = nil
                        }
                    }
                )
                .tint(settings.accentColor)

                Text("预览：今天有 3 节课，热水余额 16.04 元")
                    .wkFont(size: 14)
                    .foregroundStyle(.secondary)
            }
        }
    }

    // MARK: 取色方案

    private var paletteCard: some View {
        Button {
            palettePickerOpen = true
        } label: {
            GlassCard {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .center, spacing: 12) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text("取色方案")
                                .wkFont(size: 16, weight: .semibold)
                            Text(settings.paletteScheme.summary)
                                .wkFont(size: 13)
                                .foregroundStyle(.secondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 8)
                        Text(settings.paletteScheme.label)
                            .wkFont(size: 14)
                            .foregroundStyle(settings.accentColor)
                        Image(systemName: "chevron.right")
                            .wkFont(size: 13, weight: .semibold)
                            .foregroundStyle(WKInk.tertiary)
                    }
                    PaletteStripe(colors: settings.palettePreview(dark: dark))
                        .frame(height: 10)
                }
            }
        }
        .buttonStyle(WKPressStyle())
    }

    // MARK: 其他

    private var otherCard: some View {
        GlassCard {
            Toggle(isOn: $settings.demoMode) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("演示模式")
                        .wkFont(size: 16, weight: .medium)
                    Text("用预设资料替换“我”页面的个人信息")
                        .wkFont(size: 12)
                        .foregroundStyle(.secondary)
                }
            }
            .tint(settings.accentColor)
        }
    }

    // MARK: 导入

    private func importWallpaper() {
        guard let item = photoItem else { return }
        importing = true
        Task {
            let data = try? await item.loadTransferable(type: Data.self)
            let image = data.flatMap { UIImage(data: $0) }?.wkScaled(maxSide: 2560)
            await MainActor.run {
                importing = false
                photoItem = nil
                if let image {
                    cropSource = CropSource(image: image)
                }
            }
        }
    }
}

private struct CropSource: Identifiable {
    let id = UUID()
    let image: UIImage
}

// MARK: - 取色方案选择

private struct PaletteSchemePickerSheet: View {
    @Environment(AppSettings.self) private var settings
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dismiss) private var dismiss

    private var dark: Bool { scheme == .dark }

    var body: some View {
        let seed = settings.paletteSeed(dark: dark)
        let previews = Dictionary(
            uniqueKeysWithValues: WKPaletteScheme.allCases.map { candidate in
                (candidate, WKThemePalette.preview(seed: seed, dark: dark, palette: candidate))
            }
        )

        VStack(alignment: .leading, spacing: 12) {
            Text("取色方案")
                .wkFont(size: 20, weight: .bold)
                .padding(.top, 8)
            Text("壁纸颜色如何铺开，只影响莫奈主题的配色")
                .wkFont(size: 13)
                .foregroundStyle(.secondary)

            ScrollView {
                VStack(spacing: 6) {
                    ForEach(WKPaletteScheme.allCases) { candidate in
                        paletteRow(candidate, colors: previews[candidate] ?? [])
                    }
                }
                .padding(.vertical, 4)
            }
            .scrollIndicators(.hidden)

            Button {
                dismiss()
            } label: {
                Text("完成")
                    .wkFont(size: 16, weight: .semibold)
                    .foregroundStyle(settings.onAccentColor)
                    .frame(maxWidth: .infinity)
                    .frame(height: 50)
                    .background(settings.accentColor.gradient, in: Capsule())
            }
            .buttonStyle(WKPressStyle())
            .padding(.bottom, 8)
        }
        .padding(.horizontal, 20)
        .background(WKWallpaperBackground())
    }

    private func paletteRow(_ candidate: WKPaletteScheme, colors: [Color]) -> some View {
        let selected = settings.paletteScheme == candidate
        return Button {
            WKHaptics.selection()
            settings.paletteScheme = candidate
            dismiss()
        } label: {
            HStack(spacing: 14) {
                PaletteTile(colors: colors)
                VStack(alignment: .leading, spacing: 2) {
                    Text(candidate.label)
                        .wkFont(size: 16, weight: .semibold)
                        .foregroundStyle(.primary)
                    Text(candidate.summary)
                        .wkFont(size: 13)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 8)
                if selected {
                    Image(systemName: "checkmark")
                        .wkFont(size: 16, weight: .semibold)
                        .foregroundStyle(settings.accentColor)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                selected ? settings.accentColor.opacity(0.10) : Color.clear,
                in: RoundedRectangle(cornerRadius: 18, style: .continuous)
            )
            .contentShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}

/// 三段竖条调色块：primary / secondaryContainer / tertiary。
private struct PaletteTile: View {
    let colors: [Color]

    var body: some View {
        let bands = colors.isEmpty ? [Color.gray, Color.gray.opacity(0.6), Color.gray.opacity(0.3)] : colors
        VStack(spacing: 0) {
            ForEach(Array(bands.enumerated()), id: \.offset) { _, color in
                color.frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .frame(width: 40, height: 40)
        .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 13, style: .continuous)
                .strokeBorder(Color.primary.opacity(0.12), lineWidth: 0.5)
        }
    }
}

/// 设置卡里的横向三段色条。
private struct PaletteStripe: View {
    let colors: [Color]

    var body: some View {
        let bands = colors.isEmpty ? [Color.gray, Color.gray.opacity(0.6), Color.gray.opacity(0.3)] : colors
        HStack(spacing: 0) {
            ForEach(Array(bands.enumerated()), id: \.offset) { _, color in
                color.frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .clipShape(Capsule())
    }
}

#Preview {
    NavigationStack {
        SettingsView()
    }
    .environment(AppSettings.shared)
}
