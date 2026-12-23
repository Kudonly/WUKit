import SwiftUI

@main
struct WUKitApp: App {
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
        }
        .onChange(of: scenePhase) { _, phase in
            // 退到后台存一次 cookie：下次冷启动才能直接恢复登录态。
            if phase == .background {
                AuthStore.shared.persistCookies()
            }
        }
    }
}
