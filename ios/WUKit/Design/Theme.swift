import SwiftUI
import UIKit

/// 全局尺寸。数值对齐 Android 端（16dp 页边距、12dp 卡片间距、28dp 圆角）。
enum WK {
    static let cardRadius: CGFloat = 28
    static let cardPadding: CGFloat = 18
    static let pagePadding: CGFloat = 16
    static let sectionSpacing: CGFloat = 12
    static let sectionTitlePadding: CGFloat = 20
    static let minTapHeight: CGFloat = 44

    /// 更多页：4 列图标网格，尺寸与行距照搬 Android。
    static let moreColumns = 4
    static let morePagePadding: CGFloat = 22
    static let moreIconSize: CGFloat = 66
    /// 工具图标方块圆角比例。安卓里是 0.2237 * 0.8，更多页单独放大 25%，
    /// 两者相乘正好回到 0.2237 —— 和 iOS 主屏图标同一套连续圆角。
    static let iconCornerRatio: CGFloat = 0.2237
    static let moreIconLabelSpacing: CGFloat = 5
    static let moreRowSpacing: CGFloat = 17
}

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: alpha
        )
    }
}

extension UInt32 {
    /// 往白色方向抬 [amount]（0...1），算出图标底色的高光端。
    func lightened(_ amount: Double) -> UInt32 {
        var result: UInt32 = 0
        for shift in stride(from: 16, through: 0, by: -8) {
            let channel = Double((self >> UInt32(shift)) & 0xFF)
            let mixed = (channel + (255 - channel) * amount).rounded()
            result |= UInt32(mixed) << UInt32(shift)
        }
        return result
    }
}

/// 壁纸层：渐变或自定义照片，铺满整屏，所有页面共用。
struct WKWallpaperBackground: View {
    @Environment(AppSettings.self) private var settings
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        GeometryReader { proxy in
            ZStack {
                if settings.wallpaper == .custom, let image = settings.customWallpaper {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                        .frame(width: proxy.size.width, height: proxy.size.height)
                        .clipped()
                        .overlay(Color.black.opacity(dim))
                } else {
                    LinearGradient(
                        stops: settings.wallpaper.gradientStops(dark: scheme == .dark) ?? [],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                }
            }
        }
        .ignoresSafeArea()
    }

    private var dim: Double {
        settings.wallpaperDim(dark: scheme == .dark)
    }
}

/// 应用内字号缩放：RootView 按设置或系统字号注入，`.wkFont` 统一读取。
private struct WKFontScaleKey: EnvironmentKey {
    static let defaultValue: CGFloat = 1
}

extension EnvironmentValues {
    var wkFontScale: CGFloat {
        get { self[WKFontScaleKey.self] }
        set { self[WKFontScaleKey.self] = newValue }
    }
}

/// 替代 `.wkFont(size: ...)`：所有固定字号都按应用内字号缩放。
struct WKFontModifier: ViewModifier {
    @Environment(\.wkFontScale) private var scale
    let size: CGFloat
    let weight: Font.Weight
    let design: Font.Design

    func body(content: Content) -> some View {
        content.font(.system(size: max(1, size * scale), weight: weight, design: design))
    }
}

extension View {
    func wkFont(size: CGFloat, weight: Font.Weight = .regular, design: Font.Design = .default) -> some View {
        modifier(WKFontModifier(size: size, weight: weight, design: design))
    }
}

/// 跟随系统字号时按 Dynamic Type 档位估算绝对缩放，根视图与设置预览共用。
enum WKFontSystem {
    static func scale(_ size: DynamicTypeSize) -> CGFloat {
        switch size {
        case .xSmall: return 0.82
        case .small: return 0.88
        case .medium: return 0.94
        case .large: return 1.0
        case .xLarge: return 1.12
        case .xxLarge: return 1.23
        case .xxxLarge: return 1.35
        case .accessibility1: return 1.62
        case .accessibility2: return 1.92
        case .accessibility3: return 2.22
        case .accessibility4: return 2.52
        case .accessibility5: return 2.82
        @unknown default: return 1.0
        }
    }
}

extension Comparable {
    func clamped(to range: ClosedRange<Self>) -> Self {
        min(max(self, range.lowerBound), range.upperBound)
    }
}

/// 页面内容统一用的前景/次要色，避免深色浅色各写一套。
enum WKInk {
    static let primary = Color.primary
    static let secondary = Color.secondary
    static let tertiary = Color.primary.opacity(0.35)
}

/// 默认卡片（纯色玻璃）动态底色：浅色纯白，深色 #1C1C1E，和 Android demo 卡片一致。
enum WKPalette {
    static let plainCard = Color(uiColor: UIColor { traits in
        if traits.userInterfaceStyle == .dark {
            return UIColor(red: 28 / 255, green: 28 / 255, blue: 30 / 255, alpha: 1)
        }
        return .white
    })
}
