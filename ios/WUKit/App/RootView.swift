import SwiftUI

/// 原生壳：全屏壁纸 + 三个各自独立的 NavigationStack。
/// 不用系统 TabView：底栏在根页面内绘制，进入二级页时随首页一起滑走，
/// 任何二级页面都不会再露出底栏。
struct RootView: View {
    @State private var settings = AppSettings.shared
    @State private var tab: AppTab = .home
    @State private var autoUpdateOutcome: UpdateOutcome?
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.openURL) private var openURL

    var body: some View {
        let scale = settings.textScale > AppSettings.textScaleFollowSystem
            ? CGFloat(settings.textScale)
            : WKFontSystem.scale(dynamicTypeSize)

        ZStack {
            WKWallpaperBackground()

            ForEach(AppTab.allCases) { item in
                let active = tab == item
                NavigationStack {
                    rootView(item)
                        .safeAreaInset(edge: .bottom, spacing: 0) {
                            WKBottomBar(selection: tab) { next in
                                withAnimation(.easeInOut(duration: 0.18)) {
                                    tab = next
                                }
                            }
                        }
                }
                .opacity(active ? 1 : 0)
                .allowsHitTesting(active)
                .zIndex(active ? 1 : 0)
            }
        }
        .environment(settings)
        .environment(\.wkFontScale, scale)
        .preferredColorScheme(settings.themeMode.colorScheme)
        .tint(Color.primary)
        .task {
            // 启动后自动检查更新：开关关闭 / 24 小时内查过 / 该版本点过「稍后」都静默跳过。
            if autoUpdateOutcome == nil {
                autoUpdateOutcome = await UpdateCenter.autoCheck(settings: settings)
            }
        }
        .alert(autoUpdateTitle, isPresented: autoUpdatePresented) {
            if case let .available(latest, _, url)? = autoUpdateOutcome {
                Button("前往下载") {
                    UpdateCenter.dismiss(version: latest)
                    if let url { openURL(url) }
                    autoUpdateOutcome = nil
                }
                Button("稍后", role: .cancel) {
                    UpdateCenter.dismiss(version: latest)
                    autoUpdateOutcome = nil
                }
            } else {
                Button("知道了") { autoUpdateOutcome = nil }
            }
        } message: {
            Text(autoUpdateMessage)
        }
    }

    private var autoUpdatePresented: Binding<Bool> {
        Binding(
            get: { autoUpdateOutcome != nil },
            set: { if !$0 { autoUpdateOutcome = nil } }
        )
    }

    private var autoUpdateTitle: String {
        if case .available? = autoUpdateOutcome { return "发现新版本" }
        return ""
    }

    private var autoUpdateMessage: String {
        if case let .available(latest, notes, _)? = autoUpdateOutcome {
            let base = "当前版本 \(UpdateCenter.currentVersion) · 最新版本 \(latest)"
            return notes.isEmpty ? base : "\(base)\n\n\(notes)"
        }
        return ""
    }

    @ViewBuilder
    private func rootView(_ item: AppTab) -> some View {
        switch item {
        case .home: HomeView()
        case .more: MoreView()
        case .me: MeView()
        }
    }

}

#Preview {
    RootView()
}
