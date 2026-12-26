import SwiftUI

/// 原生壳：系统 TabView（iOS 26 起底栏就是液态玻璃）+ 全屏壁纸。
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

            TabView(selection: $tab) {
                Tab(AppTab.home.title, systemImage: AppTab.home.symbol, value: AppTab.home) {
                    NavigationStack {
                        HomeView()
                    }
                }

                Tab(AppTab.more.title, systemImage: AppTab.more.symbol, value: AppTab.more) {
                    NavigationStack {
                        MoreView()
                    }
                }

                Tab(AppTab.me.title, systemImage: AppTab.me.symbol, value: AppTab.me) {
                    NavigationStack {
                        MeView()
                    }
                }
            }
            .tint(settings.accentColor)
            .wkTabBarMinimizeOnScroll()
        }
        .environment(settings)
        .environment(\.wkFontScale, scale)
        .preferredColorScheme(settings.themeMode.colorScheme)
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
}

#Preview {
    RootView()
}
