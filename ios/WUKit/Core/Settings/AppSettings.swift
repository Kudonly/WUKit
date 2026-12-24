import SwiftUI
import UIKit
import Observation

/// 深浅色模式，与 Android 的 WyuThemeMode 一一对应。
enum WKThemeMode: String, CaseIterable, Identifiable {
    case dark
    case light
    case system

    var id: String { rawValue }

    var label: String {
        switch self {
        case .dark: return "深色"
        case .light: return "浅色"
        case .system: return "跟随系统"
        }
    }

    var colorScheme: ColorScheme? {
        switch self {
        case .dark: return .dark
        case .light: return .light
        case .system: return nil
        }
    }
}

/// 壁纸：晨雾（默认）、性能（中性纯色）与自定义照片，对齐 Android 的 WyuWallpaper。
enum WKWallpaperKind: String, CaseIterable, Identifiable {
    case mist
    case performance
    case custom

    var id: String { rawValue }

    var label: String {
        switch self {
        case .mist: return "晨雾"
        case .performance: return "性能"
        case .custom: return "自定义"
        }
    }

    var isCustom: Bool { self == .custom }

    /// 预设壁纸的渐变节点；自定义壁纸返回 nil，由图片自己铺。
    func gradientStops(dark: Bool) -> [Gradient.Stop]? {
        switch self {
        case .custom:
            return nil
        case .performance:
            let color = dark ? Color(hex: 0x000000) : Color(hex: 0xF2F2F6)
            return [
                .init(color: color, location: 0),
                .init(color: color, location: 1)
            ]
        case .mist:
            let first = dark ? Color(hex: 0x24324A) : Color(hex: 0xC9DDF4)
            let second = dark ? Color(hex: 0x1D2737) : Color(hex: 0xE2EDF9)
            let third = dark ? Color(hex: 0x181E2A) : Color(hex: 0xF4F7FC)
            let surface = Color(uiColor: .systemBackground)
            return [
                .init(color: first, location: 0),
                .init(color: second, location: 0.38),
                .init(color: third, location: 0.72),
                .init(color: surface, location: 1)
            ]
        }
    }
}

/// 卡片材质：默认（纯色玻璃）、通透（旧液态玻璃）、着色（叠加强调色的玻璃）。
enum WKCardStyle: String, CaseIterable, Identifiable {
    case plain
    case clear
    case tinted

    var id: String { rawValue }

    var label: String {
        switch self {
        case .plain: return "默认"
        case .clear: return "通透"
        case .tinted: return "着色"
        }
    }

    var summary: String {
        switch self {
        case .plain: return "卡片用纯色玻璃，其余玻璃不受影响"
        case .clear: return "卡片与其它玻璃都回到通透的液态玻璃"
        case .tinted: return "卡片与其它玻璃都使用着色玻璃"
        }
    }
}

/// 全局外观与偏好。和 Android 的 WyuAppearance + WyuToolLayoutStore 对齐，
/// 只是这里用 @Observable + UserDefaults，SwiftUI 直接读。
@Observable
final class AppSettings {
    static let shared = AppSettings()

    /// 字号：0 表示跟随系统，其余是绝对缩放（1.0 = 标准）。
    static let textScaleFollowSystem = 0.0
    static let textScaleMin = 0.85
    static let textScaleMax = 1.40
    static let brightnessDefaultDark = 0.6

    private enum Key {
        static let themeMode = "wk.appearance.themeMode"
        static let wallpaper = "wk.appearance.wallpaper"
        static let cardStyle = "wk.appearance.cardStyle"
        static let legacyBrightness = "wk.appearance.wallpaperBrightness"
        static let brightnessLight = "wk.appearance.wallpaperBrightnessLight"
        static let brightnessDark = "wk.appearance.wallpaperBrightnessDark"
        static let textScale = "wk.appearance.textScale"
        static let paletteScheme = "wk.appearance.paletteScheme"
        static let monetSeed = "wk.appearance.monetSeed"
        static let common = "wk.layout.common"
        static let more = "wk.layout.more"
        static let smartWeekend = "wk.schedule.smartWeekend"
        static let weekendHintSeen = "wk.schedule.weekendHintSeen"
        static let demoMode = "wk.profile.demoMode"
        static let autoUpdateCheck = "wk.update.autoUpdateCheck"
    }

    private static let defaultCommon: [WKTool] = [.schedule, .today, .lxt, .elec, .gym]
    private static let defaultMore: [WKTool] = [.exam, .grades, .eval, .physical]

    private let defaults = UserDefaults.standard

    var themeMode: WKThemeMode {
        didSet { defaults.set(themeMode.rawValue, forKey: Key.themeMode) }
    }

    var wallpaper: WKWallpaperKind {
        didSet { defaults.set(wallpaper.rawValue, forKey: Key.wallpaper) }
    }

    var cardStyle: WKCardStyle {
        didSet { defaults.set(cardStyle.rawValue, forKey: Key.cardStyle) }
    }

    /// 自定义壁纸亮度：浅色深色各存一份（0.5…1）。
    var wallpaperBrightnessLight: Double {
        didSet { defaults.set(wallpaperBrightnessLight, forKey: Key.brightnessLight) }
    }

    var wallpaperBrightnessDark: Double {
        didSet { defaults.set(wallpaperBrightnessDark, forKey: Key.brightnessDark) }
    }

    /// 应用内字号。0 = 跟随系统；其余是绝对缩放。
    var textScale: Double {
        didSet { defaults.set(textScale, forKey: Key.textScale) }
    }

    var paletteScheme: WKPaletteScheme {
        didSet { defaults.set(paletteScheme.rawValue, forKey: Key.paletteScheme) }
    }

    /// 从自定义壁纸量化出的取色种子（ARGB）。
    private(set) var monetSeed: UInt32?

    /// 智能周末：默认开启，关闭时固定显示七天。
    var smartWeekend: Bool {
        didSet { defaults.set(smartWeekend, forKey: Key.smartWeekend) }
    }

    private(set) var weekendHintSeen: Bool

    var demoMode: Bool {
        didSet { defaults.set(demoMode, forKey: Key.demoMode) }
    }

    /// 启动时自动检查 GitHub Releases 更新；默认开启，可在设置里关闭。
    var autoUpdateCheck: Bool {
        didSet { defaults.set(autoUpdateCheck, forKey: Key.autoUpdateCheck) }
    }

    /// 常用页卡片，顺序就是显示顺序。
    var commonTools: [WKTool] {
        didSet { persistLayout() }
    }

    /// 更多页图标，顺序就是网格顺序。
    var moreTools: [WKTool] {
        didSet { persistLayout() }
    }

    /// 自定义壁纸（已缩放到长边 2560 以内）。
    private(set) var customWallpaper: UIImage?

    var hasCustomWallpaper: Bool { customWallpaper != nil }

    init() {
        let d = UserDefaults.standard
        themeMode = WKThemeMode(rawValue: d.string(forKey: Key.themeMode) ?? "") ?? .system
        let storedWallpaper = d.string(forKey: Key.wallpaper) ?? ""
        if let kind = WKWallpaperKind(rawValue: storedWallpaper) {
            wallpaper = kind
        } else if ["jade", "dusk", "aurora"].contains(storedWallpaper) {
            wallpaper = .performance
        } else {
            wallpaper = .mist
        }
        switch (d.string(forKey: Key.cardStyle) ?? "") {
        case "clear":
            cardStyle = .clear
        case "tinted":
            cardStyle = .tinted
        case "plain":
            cardStyle = .plain
        case "liquid":
            cardStyle = .clear
        case "frosted":
            cardStyle = .tinted
        default:
            cardStyle = .plain
        }
        let legacyBrightness = d.object(forKey: Key.legacyBrightness) as? Double
        wallpaperBrightnessLight = ((d.object(forKey: Key.brightnessLight) as? Double) ?? legacyBrightness ?? 1.0)
            .clamped(to: 0.5...1)
        wallpaperBrightnessDark = ((d.object(forKey: Key.brightnessDark) as? Double) ?? Self.brightnessDefaultDark)
            .clamped(to: 0.5...1)
        if d.object(forKey: Key.textScale) != nil {
            textScale = Self.quantizeTextScale(d.object(forKey: Key.textScale) as? Double ?? 0)
        } else {
            textScale = Self.textScaleFollowSystem
        }
        paletteScheme = WKPaletteScheme(rawValue: d.string(forKey: Key.paletteScheme) ?? "") ?? .expressive
        if let storedSeed = d.object(forKey: Key.monetSeed) as? NSNumber, storedSeed.uint32Value != 0 {
            monetSeed = storedSeed.uint32Value
        } else {
            monetSeed = nil
        }
        smartWeekend = d.object(forKey: Key.smartWeekend) as? Bool ?? true
        weekendHintSeen = d.bool(forKey: Key.weekendHintSeen)
        demoMode = d.object(forKey: Key.demoMode) as? Bool ?? true
        autoUpdateCheck = d.object(forKey: Key.autoUpdateCheck) as? Bool ?? true

        let storedCommon = (d.array(forKey: Key.common) as? [String])?.compactMap(WKTool.init(rawValue:))
        let storedMore = (d.array(forKey: Key.more) as? [String])?.compactMap(WKTool.init(rawValue:))
        if let storedCommon, let storedMore, (storedCommon + storedMore).count == WKTool.allCases.count {
            commonTools = storedCommon
            moreTools = storedMore
        } else {
            commonTools = Self.defaultCommon
            moreTools = Self.defaultMore
        }

        if let data = try? Data(contentsOf: Self.customWallpaperURL) {
            customWallpaper = UIImage(data: data)
        }
        if wallpaper == .custom && customWallpaper == nil {
            wallpaper = .mist
        }
        if monetSeed == nil, let image = customWallpaper {
            let seed = WKThemePalette.seed(from: image)
            monetSeed = seed
            if let seed {
                defaults.set(NSNumber(value: seed), forKey: Key.monetSeed)
            }
        }
    }

    // MARK: - 字号

    static func quantizeTextScale(_ scale: Double) -> Double {
        if scale <= textScaleFollowSystem { return textScaleFollowSystem }
        let rounded = (scale * 100).rounded() / 100
        return rounded.clamped(to: textScaleMin...textScaleMax)
    }

    func setTextScale(_ scale: Double) {
        let target = Self.quantizeTextScale(scale)
        if textScale != target {
            textScale = target
        }
    }

    // MARK: - 壁纸

    private static var customWallpaperURL: URL {
        let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        return dir.appendingPathComponent("custom-wallpaper.jpg")
    }

    func setCustomWallpaper(_ image: UIImage) {
        let scaled = image.wkScaled(maxSide: 2560)
        guard let data = scaled.jpegData(compressionQuality: 0.90) else { return }
        try? data.write(to: Self.customWallpaperURL, options: .atomic)
        customWallpaper = scaled
        applyMonetSeed(WKThemePalette.seed(from: scaled))
        wallpaper = .custom
    }

    func clearCustomWallpaper() {
        try? FileManager.default.removeItem(at: Self.customWallpaperURL)
        customWallpaper = nil
        applyMonetSeed(nil)
        if wallpaper == .custom { wallpaper = .mist }
    }

    private func applyMonetSeed(_ seed: UInt32?) {
        monetSeed = seed
        if let seed {
            defaults.set(NSNumber(value: seed), forKey: Key.monetSeed)
        } else {
            defaults.removeObject(forKey: Key.monetSeed)
        }
    }

    func setWallpaper(_ kind: WKWallpaperKind) {
        if kind == .custom && !hasCustomWallpaper { return }
        if wallpaper != kind {
            wallpaper = kind
        }
    }

    func wallpaperBrightness(dark: Bool) -> Double {
        (dark ? wallpaperBrightnessDark : wallpaperBrightnessLight).clamped(to: 0.5...1)
    }

    func setCustomBrightness(_ brightness: Double, dark: Bool) {
        let clamped = brightness.clamped(to: 0.5...1)
        if dark {
            if wallpaperBrightnessDark != clamped { wallpaperBrightnessDark = clamped }
        } else if wallpaperBrightnessLight != clamped {
            wallpaperBrightnessLight = clamped
        }
    }

    /// 自定义壁纸压暗程度，与 Android 的 wyuCustomWallpaperDim 一致。
    func wallpaperDim(dark: Bool) -> Double {
        (1 - wallpaperBrightness(dark: dark)).clamped(to: 0...0.92)
    }

    // MARK: - 主题与取色

    /// 主题只对自定义照片壁纸开放；预设壁纸固定使用默认主题。
    var effectiveCardStyle: WKCardStyle {
        wallpaper == .custom ? cardStyle : .plain
    }

    func paletteSeed(dark: Bool) -> UInt32? {
        if wallpaper == .custom {
            return monetSeed
        }
        return WKThemePalette.presetSeed(dark: dark)
    }

    func resolvedPrimary(dark: Bool) -> UInt32 {
        WKThemePalette.scheme(seed: paletteSeed(dark: dark), dark: dark, palette: paletteScheme).primary
    }

    func palettePreview(dark: Bool) -> [Color] {
        WKThemePalette.preview(seed: paletteSeed(dark: dark), dark: dark, palette: paletteScheme)
    }

    /// 当前强调色：按深浅色动态解析，供全项目读。
    var accentColor: Color {
        let light = resolvedPrimary(dark: false)
        let dark = resolvedPrimary(dark: true)
        return Color(uiColor: UIColor { traits in
            UIColor(hex: traits.userInterfaceStyle == .dark ? dark : light)
        })
    }

    /// 强调色上的文字色：浅色主题用白，深色主题主色偏亮时用深色。
    var onAccentColor: Color {
        Color(uiColor: UIColor { traits in
            traits.userInterfaceStyle == .dark ? UIColor(hex: 0x1B1B1F) : UIColor.white
        })
    }

    func markWeekendHintSeen() {
        weekendHintSeen = true
        defaults.set(true, forKey: Key.weekendHintSeen)
    }

    // MARK: - 工具布局

    private func persistLayout() {
        defaults.set(commonTools.map(\.rawValue), forKey: Key.common)
        defaults.set(moreTools.map(\.rawValue), forKey: Key.more)
    }

    func setInCommon(_ tool: WKTool, _ inCommon: Bool) {
        if inCommon {
            guard !commonTools.contains(tool) else { return }
            commonTools.append(tool)
            moreTools.removeAll { $0 == tool }
        } else {
            guard !moreTools.contains(tool) else { return }
            moreTools.append(tool)
            commonTools.removeAll { $0 == tool }
        }
    }

    func moveCommon(from source: IndexSet, to destination: Int) {
        commonTools.move(fromOffsets: source, toOffset: destination)
    }

    func moveMore(from source: IndexSet, to destination: Int) {
        moreTools.move(fromOffsets: source, toOffset: destination)
    }

    /// 更多页拖动换位：把 from 挪到 before 的位置。
    func moveInMore(_ from: WKTool, before to: WKTool) {
        guard from != to,
              let fromIndex = moreTools.firstIndex(of: from),
              let toIndex = moreTools.firstIndex(of: to)
        else { return }
        var next = moreTools
        next.remove(at: fromIndex)
        let target = fromIndex < toIndex ? toIndex - 1 : toIndex
        next.insert(from, at: max(0, min(next.count, target)))
        moreTools = next
    }
}

extension UIImage {
    /// 长边压到 maxSide 以内，省内存也省磁盘。
    func wkScaled(maxSide: CGFloat) -> UIImage {
        let longest = max(size.width, size.height)
        guard longest > maxSide, longest > 0 else { return self }
        let scale = maxSide / longest
        let target = CGSize(width: size.width * scale, height: size.height * scale)
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1
        return UIGraphicsImageRenderer(size: target, format: format).image { _ in
            draw(in: CGRect(origin: .zero, size: target))
        }
    }

    /// 居中裁成正方形并缩到 maxSide，头像用。
    func wkSquareCropped(maxSide: CGFloat) -> UIImage {
        let side = min(size.width, size.height)
        guard side > 0 else { return self }
        let origin = CGPoint(
            x: (size.width - side) / 2,
            y: (size.height - side) / 2
        )
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1
        let output = min(maxSide, side)
        return UIGraphicsImageRenderer(size: CGSize(width: output, height: output), format: format)
            .image { _ in
                let rect = CGRect(
                    x: -origin.x * output / side,
                    y: -origin.y * output / side,
                    width: size.width * output / side,
                    height: size.height * output / side
                )
                draw(in: rect)
            }
    }

    /// 把 EXIF 方向烘进像素，裁切前用。
    func wkWKNormalized() -> UIImage {
        if imageOrientation == .up { return self }
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1
        return UIGraphicsImageRenderer(size: size, format: format).image { _ in
            draw(in: CGRect(origin: .zero, size: size))
        }
    }
}
