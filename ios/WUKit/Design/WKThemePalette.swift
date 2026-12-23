import SwiftUI
import UIKit

/// 取色方案：和 Android 的 WyuPaletteScheme 一一对应，决定壁纸种子如何映射成主色。
enum WKPaletteScheme: String, CaseIterable, Identifiable {
    case expressive
    case balanced
    case vivid
    case soft
    case mono

    var id: String { rawValue }

    var label: String {
        switch self {
        case .expressive: return "表达"
        case .balanced: return "均衡"
        case .vivid: return "鲜艳"
        case .soft: return "柔和"
        case .mono: return "单色"
        }
    }

    var summary: String {
        switch self {
        case .expressive: return "主色会偏离壁纸色，色相跳跃、更有设计感"
        case .balanced: return "Material You 经典配色，色调平衡、耐看"
        case .vivid: return "彩度最高，主色和按钮最醒目"
        case .soft: return "低彩度、接近灰调，界面安静克制"
        case .mono: return "完全去色，只保留明暗层次"
        }
    }
}

/// 从壁纸种子生成主题色。iOS 没有 Material Color Utilities，
/// 这里用 OKLCH 复刻 Material 3 各取色方案的色相旋转与彩度档位。
enum WKThemePalette {
    struct Scheme {
        let primary: UInt32
        let secondaryContainer: UInt32
        let tertiary: UInt32
    }

    /// 预设壁纸（晨雾/性能）的取色种子，与 Android 的 seedColor 一致。
    static func presetSeed(dark: Bool) -> UInt32 {
        if !dark { return 0xFFC9DDF4 }
        // 深色取卡片玻璃态代表色：0xFF1D2737 经过 RegularMedium 的亮度滚降。
        return glassFaceColor(source: 0xFF1D2737, dark: true)
    }

    /// 把来源色按玻璃 face 响应压成静态代表色，仅用于深色预设种子。
    private static func glassFaceColor(source: UInt32, dark: Bool) -> UInt32 {
        var r = Double((source >> 16) & 0xFF) / 255
        var g = Double((source >> 8) & 0xFF) / 255
        var b = Double(source & 0xFF) / 255
        var lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        if dark {
            let gain = max(0, min(1, 1 - lum * 0.55))
            let mix = 1 + 0.3 * (1 - gain)
            let lumGain = lum * gain
            r = lumGain + (r * gain - lumGain) * mix
            g = lumGain + (g * gain - lumGain) * mix
            b = lumGain + (b * gain - lumGain) * mix
            lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
        }
        let saturation = dark ? 1.3 : 1.2
        let black = dark ? 0.125 : 0.4
        let white = dark ? 1.125 : 1.03
        let base = lum * (white - black) + black
        r = min(1, max(0, base + (r - lum) * saturation))
        g = min(1, max(0, base + (g - lum) * saturation))
        b = min(1, max(0, base + (b - lum) * saturation))
        return rgb(r, g, b)
    }

    static func scheme(seed: UInt32?, dark: Bool, palette: WKPaletteScheme) -> Scheme {
        guard let seed else {
            let primary: UInt32 = dark ? 0xFF0A84FF : 0xFF0088FF
            let container: UInt32 = dark ? 0xFF2C2C2E : 0xFFE8E8ED
            return Scheme(primary: primary, secondaryContainer: container, tertiary: container)
        }
        let hct = oklch(from: seed)
        let hue = hct.h
        let blueHue = hue >= 250 && hue <= 270
        let primaryTone: Double
        let tertiaryTone: Double
        let primaryChroma: Double
        let secondaryChroma: Double
        let secondaryHue: Double
        let tertiaryHue: Double
        let tertiaryChroma: Double
        switch palette {
        case .expressive:
            primaryChroma = dark ? 36 : 48
            secondaryHue = rotatedHue(hue, breakpoints: [0, 105, 140, 204, 253, 278, 300, 333, 360], offsets: [-160, 155, -100, 96, -96, -156, -165, -160])
            secondaryChroma = dark ? 16 : 24
            tertiaryHue = rotatedHue(hue, breakpoints: [0, 105, 140, 204, 253, 278, 300, 333, 360], offsets: [-165, 160, -105, 101, -101, -160, -170, -165])
            tertiaryChroma = 48
            primaryTone = dark ? 80 : 40
            tertiaryTone = dark ? 80 : 40
        case .balanced:
            primaryChroma = dark ? 26 : 32
            secondaryHue = hue
            secondaryChroma = 16
            tertiaryHue = rotatedHue(hue, breakpoints: [0, 20, 71, 161, 333, 360], offsets: [-40, 48, -32, 40, -32])
            tertiaryChroma = 28
            primaryTone = dark ? 80 : 40
            tertiaryTone = dark ? 80 : 40
        case .vivid:
            primaryChroma = 74
            secondaryHue = rotatedHue(hue, breakpoints: [0, 38, 105, 140, 333, 360], offsets: [-14, 10, -14, 10, -14])
            secondaryChroma = 56
            tertiaryHue = rotatedHue(hue, breakpoints: [0, 38, 71, 105, 140, 161, 253, 333, 360], offsets: [-72, 35, 24, -24, 62, 50, 62, -72])
            tertiaryChroma = 56
            primaryTone = dark ? 80 : 40
            tertiaryTone = dark ? 80 : 40
        case .soft:
            primaryChroma = blueHue ? 12 : 8
            secondaryHue = hue
            secondaryChroma = blueHue ? 6 : 4
            tertiaryHue = rotatedHue(hue, breakpoints: [0, 38, 105, 161, 204, 278, 333, 360], offsets: [-32, 26, 10, -39, 24, -15, -32])
            tertiaryChroma = 20
            primaryTone = dark ? 80 : 40
            tertiaryTone = dark ? 80 : 40
        case .mono:
            primaryChroma = 0
            secondaryHue = hue
            secondaryChroma = 0
            tertiaryHue = hue
            tertiaryChroma = 0
            primaryTone = dark ? 100 : 0
            tertiaryTone = dark ? 90 : 25
        }
        let secondaryTone = dark ? 30 : 90
        return Scheme(
            primary: tonalColor(hue: hue, chroma: primaryChroma, tone: primaryTone),
            secondaryContainer: tonalColor(hue: secondaryHue, chroma: secondaryChroma, tone: secondaryTone),
            tertiary: tonalColor(hue: tertiaryHue, chroma: tertiaryChroma, tone: tertiaryTone)
        )
    }

    /// 取色方案卡与选择弹窗里的三段预览色。
    static func preview(seed: UInt32?, dark: Bool, palette: WKPaletteScheme) -> [Color] {
        let s = scheme(seed: seed, dark: dark, palette: palette)
        return [Color(hex: s.primary), Color(hex: s.secondaryContainer), Color(hex: s.tertiary)]
    }

    /// 从自定义壁纸提取主题种子：缩到 64px 以内量化，按占比与彩度挑主色。
    static func seed(from image: UIImage) -> UInt32? {
        let side = 64
        let w = max(1, min(side, Int(image.size.width.rounded())))
        let h = max(1, min(side, Int(image.size.height.rounded())))
        guard let cgImage = image.cgImage else { return nil }
        var pixels = [UInt8](repeating: 0, count: w * h * 4)
        let drawn = pixels.withUnsafeMutableBytes { raw -> Bool in
            guard let base = raw.baseAddress, let context = CGContext(
                data: base,
                width: w,
                height: h,
                bitsPerComponent: 8,
                bytesPerRow: w * 4,
                space: CGColorSpaceCreateDeviceRGB(),
                bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            ) else { return false }
            context.interpolationQuality = .medium
            context.draw(cgImage, in: CGRect(x: 0, y: 0, width: w, height: h))
            return true
        }
        guard drawn else { return nil }

        struct Bucket {
            var count = 0
            var r = 0.0
            var g = 0.0
            var b = 0.0
        }
        var buckets: [Int: Bucket] = [:]
        for index in stride(from: 0, to: pixels.count, by: 4) {
            let r = Double(pixels[index]) / 255
            let g = Double(pixels[index + 1]) / 255
            let b = Double(pixels[index + 2]) / 255
            let lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
            if lum > 0.94 || lum < 0.03 { continue }
            let key = (Int(pixels[index]) >> 5) << 6 | (Int(pixels[index + 1]) >> 5) << 3 | (Int(pixels[index + 2]) >> 5)
            var bucket = buckets[key] ?? Bucket()
            bucket.count += 1
            bucket.r += r
            bucket.g += g
            bucket.b += b
            buckets[key] = bucket
        }
        var bestScore = -1.0
        var best: UInt32?
        for bucket in buckets.values where bucket.count > 0 {
            let r = bucket.r / Double(bucket.count)
            let g = bucket.g / Double(bucket.count)
            let b = bucket.b / Double(bucket.count)
            let maxC = max(r, max(g, b))
            let minC = min(r, min(g, b))
            let sat = maxC > 0 ? (maxC - minC) / maxC : 0
            let score = Double(bucket.count) * (0.35 + sat)
            if score > bestScore {
                bestScore = score
                best = rgb(r, g, b)
            }
        }
        return best
    }

    // MARK: - 色相与色调

    private static func rotatedHue(_ hue: Double, breakpoints: [Double], offsets: [Double]) -> Double {
        for index in 0..<offsets.count where hue >= breakpoints[index] && hue < breakpoints[index + 1] {
            return normalizeHue(hue + offsets[index])
        }
        return normalizeHue(hue + (offsets.last ?? 0))
    }

    private static func normalizeHue(_ value: Double) -> Double {
        let v = value.truncatingRemainder(dividingBy: 360)
        return v < 0 ? v + 360 : v
    }

    private static func tonalColor(hue: Double, chroma: Double, tone: Double) -> UInt32 {
        let lightness = toneToOKLabL(tone)
        let maxChroma = min(0.26, max(0, chroma) * 0.0042)
        if maxChroma <= 0.0001 {
            let s = oklchToSRGB(L: lightness, C: 0, h: 0)
            return rgb(s.r, s.g, s.b)
        }
        var low = 0.0
        var high = maxChroma
        var result = (r: 0.5, g: 0.5, b: 0.5)
        for _ in 0..<12 {
            let mid = (low + high) / 2
            let candidate = oklchToSRGB(L: lightness, C: mid, h: hue)
            if candidate.inGamut {
                low = mid
                result = candidate
            } else {
                high = mid
            }
        }
        let fallback = oklchToSRGB(L: lightness, C: low, h: hue)
        return rgb(fallback.r, fallback.g, fallback.b)
    }

    /// CIE L*（Material 的 tone）换算到 OKLab 的 L。
    private static func toneToOKLabL(_ tone: Double) -> Double {
        let lstar = min(100, max(0, tone))
        let y = lstar > 8 ? pow((lstar + 16) / 116, 3) : lstar / 903.2963
        return cbrt(y)
    }

    // MARK: - 色彩空间

    private static func oklch(from argb: UInt32) -> (L: Double, C: Double, h: Double) {
        let r = linearize(Double((argb >> 16) & 0xFF) / 255)
        let g = linearize(Double((argb >> 8) & 0xFF) / 255)
        let b = linearize(Double(argb & 0xFF) / 255)
        let l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
        let m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
        let s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b
        let l_ = cbrt(l)
        let m_ = cbrt(m)
        let s_ = cbrt(s)
        let L = 0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_
        let a = 1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_
        let b2 = 0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_
        let C = sqrt(a * a + b2 * b2)
        var h = atan2(b2, a) * 180 / .pi
        if h < 0 { h += 360 }
        return (L, C, h)
    }

    private static func oklchToSRGB(L: Double, C: Double, h: Double) -> (r: Double, g: Double, b: Double, inGamut: Bool) {
        let rad = h * .pi / 180
        let a = C * cos(rad)
        let b = C * sin(rad)
        let l_ = L + 0.3963377774 * a + 0.2158037573 * b
        let m_ = L - 0.1055613458 * a - 0.0638541728 * b
        let s_ = L - 0.0894841775 * a - 1.2914855480 * b
        let l = l_ * l_ * l_
        let m = m_ * m_ * m_
        let s = s_ * s_ * s_
        let lr = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        let lg = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        let lb = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        let inGamut = lr >= -0.0005 && lr <= 1.0005 && lg >= -0.0005 && lg <= 1.0005 && lb >= -0.0005 && lb <= 1.0005
        return (
            min(1, max(0, gammaEncode(lr))),
            min(1, max(0, gammaEncode(lg))),
            min(1, max(0, gammaEncode(lb))),
            inGamut
        )
    }

    private static func linearize(_ channel: Double) -> Double {
        channel <= 0.04045 ? channel / 12.92 : pow((channel + 0.055) / 1.055, 2.4)
    }

    private static func gammaEncode(_ channel: Double) -> Double {
        channel <= 0.0031308 ? 12.92 * channel : 1.055 * pow(max(0, channel), 1 / 2.4) - 0.055
    }

    private static func rgb(_ r: Double, _ g: Double, _ b: Double) -> UInt32 {
        UInt32(min(255, max(0, (r * 255).rounded()))) << 16
            | UInt32(min(255, max(0, (g * 255).rounded()))) << 8
            | UInt32(min(255, max(0, (b * 255).rounded())))
    }
}

extension UIColor {
    convenience init(hex: UInt32, alpha: CGFloat = 1) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: alpha
        )
    }
}
