import SwiftUI

@main
struct WUKitApp: App {
    @Environment(\.scenePhase) private var scenePhase

    init() {
        // 必须早于 AuthStore / LxtStore 读取 Keychain，卸载重装后才不会带出旧密码。
        WKFirstLaunchCleanup.run()
    }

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
