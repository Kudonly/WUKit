import SwiftUI
import PhotosUI
import UIKit

/// 设置：个性化、实验性功能与关于，结构对齐 Android 最新版设置页。
struct SettingsView: View {
    @State private var checkingUpdate = false
    @State private var outcome: UpdateOutcome?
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
                navCard(
                    title: "实验性功能",
                    summary: "HDR 效果等仍在验证中的能力",
                    destination: ExperimentalView()
                )

                WKSectionTitle(text: "关于")
                    .padding(.top, 8)

                updateCard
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
            if case let .available(_, _, url)? = outcome {
                Button("前往下载") {
                    if let url { openURL(url) }
                    outcome = nil
                }
                Button("稍后", role: .cancel) { outcome = nil }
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
                        .font(.system(size: 14, weight: .semibold))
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
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(.secondary)
                    }
                }
            }
        }
        .buttonStyle(WKPressStyle())
        .disabled(checkingUpdate)
    }

    private var gitHubCard: some View {
        Link(destination: URL(string: "https://github.com/Kudonly/WYUTools")!) {
            GlassCard(padding: 0) {
                rowContent(
                    title: "GitHub 项目",
                    summary: "Kudonly/WYUTools · 查看源码与发布版本"
                ) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 14, weight: .semibold))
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
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(.primary)
                Text(summary)
                    .font(.system(size: 13))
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
            var next: UpdateOutcome
            do {
                var request = URLRequest(
                    url: URL(string: "https://api.github.com/repos/Kudonly/WYUTools/releases/latest")!
                )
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
                let link = root["html_url"] as? String
                    ?? "https://github.com/Kudonly/WYUTools/releases"
                let current = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.0"
                if UpdateOutcome.isNewer(latest, than: current) {
                    next = .available(latest: latest, notes: notes, url: URL(string: link))
                } else {
                    next = .latest
                }
            } catch {
                next = .failed(message: "无法连接 GitHub Releases，请检查网络后重试。")
            }
            await MainActor.run {
                checkingUpdate = false
                outcome = next
            }
        }
    }
}

private enum UpdateOutcome {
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

// MARK: - 实验性功能

struct ExperimentalView: View {
    @Environment(AppSettings.self) private var settings

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                WKSectionTitle(text: "显示")
                    .padding(.top, 8)

                GlassCard {
                    Toggle(isOn: .constant(false)) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text("HDR 效果")
                                .font(.system(size: 16, weight: .semibold))
                            Text("当前设备或系统不支持运行时着色器，无法开启 HDR 效果")
                                .font(.system(size: 13))
                                .foregroundStyle(.secondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    .tint(settings.accentColor)
                    .disabled(true)
                }

                Text("实验性功能可能因设备或系统支持情况调整，后续会继续补充。")
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 4)
                    .padding(.vertical, 4)

                Color.clear.frame(height: 32)
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
        }
        .background(WKWallpaperBackground())
        .scrollIndicators(.hidden)
        .navigationTitle("实验性功能")
        .toolbarTitleDisplayMode(.inlineLarge)
    }
}

// MARK: - 个性化

struct PersonalizationView: View {
    @Bindable private var settings = AppSettings.shared
    @Environment(\.colorScheme) private var scheme

    @State private var photoItem: PhotosPickerItem?

    private var photoKey: String { photoItem?.itemIdentifier ?? "" }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                WKSectionTitle(text: "壁纸")
                    .padding(.top, 8)
                wallpaperPicker
                if settings.wallpaper == .custom && settings.hasCustomWallpaper {
                    brightnessCard
                    Spacer().frame(height: 12)
                }

                WKSectionTitle(text: "外观")
                    .padding(.top, 4)
                appearanceCard

                if settings.wallpaper == .custom {
                    themeCard
                        .padding(.top, 12)
                }

                WKSectionTitle(text: "课表")
                    .padding(.top, 4)
                scheduleCard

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
            guard let item = photoItem else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self),
                   let image = UIImage(data: data) {
                    await MainActor.run {
                        settings.setCustomWallpaper(image)
                    }
                }
                await MainActor.run { photoItem = nil }
            }
        }
        .onChange(of: settings.reminderOn) { _, enabled in
            if enabled {
                Task {
                    let granted = await CourseReminder.requestAuthorization()
                    await MainActor.run {
                        if granted {
                            CourseReminder.sync()
                        } else {
                            settings.reminderOn = false
                        }
                    }
                }
            } else {
                CourseReminder.sync()
            }
        }
        .onChange(of: settings.reminderLead) { _, _ in
            CourseReminder.sync()
        }
    }

    // MARK: 壁纸

    private var wallpaperPicker: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 12) {
                ForEach(WKWallpaperKind.allCases) { kind in
                    if kind.isCustom {
                        PhotosPicker(selection: $photoItem, matching: .images, photoLibrary: .shared()) {
                            swatch(kind)
                        }
                        .buttonStyle(.plain)
                    } else {
                        Button {
                            withAnimation(.snappy(duration: 0.2)) {
                                settings.wallpaper = kind
                            }
                        } label: {
                            swatch(kind)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(.horizontal, 4)
            .padding(.vertical, 4)
        }
        .scrollIndicators(.hidden)
    }

    private func swatch(_ kind: WKWallpaperKind) -> some View {
        let selected = settings.wallpaper == kind
        return VStack(spacing: 6) {
            ZStack {
                if kind.isCustom, let image = settings.customWallpaper {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                } else if kind.isCustom {
                    Color.primary.opacity(0.06)
                    Image(systemName: "photo.badge.plus")
                        .font(.system(size: 18, weight: .medium))
                        .foregroundStyle(.secondary)
                } else {
                    LinearGradient(
                        stops: kind.gradientStops(dark: scheme == .dark) ?? [],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                }
            }
            .frame(width: 62, height: 86)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(
                        selected ? settings.accentColor : Color.white.opacity(0.22),
                        lineWidth: selected ? 2.5 : 0.8
                    )
            }

            Text(kind.label)
                .font(.system(size: 11.5, weight: selected ? .semibold : .regular))
                .foregroundStyle(selected ? .primary : .secondary)
        }
        .contentShape(Rectangle())
    }

    private var brightnessCard: some View {
        GlassCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text("壁纸亮度")
                        .font(.system(size: 16, weight: .semibold))
                    Spacer()
                    Text("\(Int(settings.wallpaperBrightness * 100))%")
                        .font(.system(size: 13))
                        .foregroundStyle(.secondary)
                }
                Slider(value: $settings.wallpaperBrightness, in: 0.5...1)
                    .tint(settings.accentColor)
                Text("调暗后玻璃更透，深色模式尤其明显。")
                    .font(.system(size: 12))
                    .foregroundStyle(.secondary)
            }
        }
    }

    // MARK: 外观

    private var appearanceCard: some View {
        GlassCard(padding: 0) {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("深浅色模式")
                        .font(.system(size: 16, weight: .semibold))
                    Text("选择应用的显示模式")
                        .font(.system(size: 13))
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
                            .font(.system(size: 14, weight: .medium))
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.system(size: 10, weight: .semibold))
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
                        .font(.system(size: 16, weight: .semibold))
                    Text(settings.cardStyle.summary)
                        .font(.system(size: 13))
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
                            .font(.system(size: 14, weight: .medium))
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.system(size: 10, weight: .semibold))
                    }
                    .foregroundStyle(settings.accentColor)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
    }

    // MARK: 课表

    private var scheduleCard: some View {
        GlassCard {
            VStack(spacing: 14) {
                Toggle(isOn: $settings.showWeekend) {
                    rowLabel("显示周六日", "课表网格是否带周末两列")
                }
                .tint(settings.accentColor)

                WKDivider()

                Toggle(isOn: $settings.doublePeriod) {
                    rowLabel("连堂课合并显示", "两节连上时按加长的一格画")
                }
                .tint(settings.accentColor)

                WKDivider()

                Toggle(isOn: $settings.reminderOn) {
                    rowLabel("上课提醒", "按课程开始时间发本地通知")
                }
                .tint(settings.accentColor)

                if settings.reminderOn {
                    HStack {
                        Text("提前")
                            .font(.system(size: 14))
                        Spacer()
                        Picker("提前", selection: $settings.reminderLead) {
                            ForEach(CourseReminder.leadOptions, id: \.self) { value in
                                Text("\(value) 分钟").tag(value)
                            }
                        }
                        .pickerStyle(.menu)
                        .tint(settings.accentColor)
                    }
                }
            }
        }
    }

    private func rowLabel(_ title: String, _ summary: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.system(size: 16, weight: .medium))
            Text(summary)
                .font(.system(size: 12))
                .foregroundStyle(.secondary)
        }
    }

    // MARK: 其他

    private var otherCard: some View {
        GlassCard {
            VStack(spacing: 14) {
                Toggle(isOn: $settings.demoMode) {
                    rowLabel("演示模式", "用预设资料替换「我」页面的个人信息")
                }
                .tint(settings.accentColor)

                WKDivider()

                NavigationLink {
                    NetworkCheckView()
                } label: {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("接口连通性检测")
                                .font(.system(size: 16, weight: .medium))
                                .foregroundStyle(.primary)
                            Text("逐个探测后端域，确认校园网与 UA 伪装")
                                .font(.system(size: 12))
                                .foregroundStyle(.secondary)
                        }
                        Spacer(minLength: 8)
                        Image(systemName: "chevron.right")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(.tertiary)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
    }
}

#Preview {
    NavigationStack {
        SettingsView()
    }
    .environment(AppSettings.shared)
}
