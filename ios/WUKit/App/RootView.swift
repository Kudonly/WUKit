import SwiftUI

/// 原生壳：全屏壁纸 + 三个各自独立的 NavigationStack。
/// 不用系统 TabView：底栏在根页面内绘制，进入二级页时随首页一起滑走，
/// 任何二级页面都不会再露出底栏。
struct RootView: View {
    @State private var settings = AppSettings.shared
    @State private var tab: AppTab = .home
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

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
