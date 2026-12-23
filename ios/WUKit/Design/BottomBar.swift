import SwiftUI

/// 三个主页。底栏改为根页面内的悬浮玻璃胶囊：二级页面自然盖住它、
/// 返回时又跟着首页一起滑回来，不会在转场中途消失。
enum AppTab: String, CaseIterable, Identifiable {
    case home
    case more
    case me

    var id: String { rawValue }

    var title: String {
        switch self {
        case .home: return "常用"
        case .more: return "更多"
        case .me: return "我"
        }
    }

    var symbol: String {
        switch self {
        case .home: return "wrench.and.screwdriver"
        case .more: return "square.grid.2x2"
        case .me: return "person"
        }
    }
}

/// 首页悬浮底栏：图标与文字跟随主题黑白，选中项有玻璃胶囊高亮。
struct WKBottomBar: View {
    let selection: AppTab
    let onSelect: (AppTab) -> Void

    var body: some View {
        HStack(spacing: 2) {
            ForEach(AppTab.allCases) { tab in
                let selected = tab == selection
                Button {
                    guard !selected else { return }
                    WKHaptics.selection()
                    onSelect(tab)
                } label: {
                    VStack(spacing: 2) {
                        Image(systemName: tab.symbol)
                            .wkFont(size: 16, weight: .semibold)
                        Text(tab.title)
                            .wkFont(size: 10, weight: selected ? .semibold : .medium)
                    }
                    .foregroundStyle(selected ? Color.primary : Color.primary.opacity(0.55))
                    .frame(maxWidth: .infinity)
                    .frame(height: 46)
                    .background {
                        if selected {
                            Capsule()
                                .fill(Color.primary.opacity(0.10))
                        }
                    }
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(tab.title)
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
        }
        .padding(.horizontal, 6)
        .padding(.vertical, 6)
        .wkSurface(Capsule(), style: .clear, interactive: false)
        .padding(.horizontal, 20)
        .padding(.bottom, 2)
    }
}
