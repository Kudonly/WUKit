import SwiftUI
import UIKit

/// 自定义壁纸裁切：固定屏幕比例视口，可拖动、双指缩放，确认后按视口裁剪。
struct WallpaperCropView: View {
    let onConfirm: (UIImage) -> Void
    let onCancel: () -> Void
    private let normalized: UIImage

    @State private var zoom: CGFloat = 1
    @State private var offset: CGSize = .zero
    @State private var baseZoom: CGFloat = 1
    @State private var baseOffset: CGSize = .zero

    private let sidePadding: CGFloat = 18
    private let toolbarHeight: CGFloat = 56
    private let maxZoom: CGFloat = 6

    init(source: UIImage, onConfirm: @escaping (UIImage) -> Void, onCancel: @escaping () -> Void) {
        self.normalized = source.wkWKNormalized()
        self.onConfirm = onConfirm
        self.onCancel = onCancel
    }

    var body: some View {
        GeometryReader { proxy in
            let topInset = proxy.safeAreaInsets.top
            let bottomInset = proxy.safeAreaInsets.bottom
            let aspect = UIScreen.main.bounds.width / max(1, UIScreen.main.bounds.height)
            let areaWidth = max(1, proxy.size.width - sidePadding * 2)
            let areaHeight = max(1, proxy.size.height - topInset - toolbarHeight - bottomInset)
            let vpWidth = min(areaWidth, areaHeight * aspect)
            let vpHeight = vpWidth / aspect
            let vpCenter = CGPoint(
                x: proxy.size.width / 2,
                y: topInset + toolbarHeight + areaHeight / 2
            )
            let vpRect = CGRect(
                x: vpCenter.x - vpWidth / 2,
                y: vpCenter.y - vpHeight / 2,
                width: vpWidth,
                height: vpHeight
            )
            let imageSize = pixelSize(of: normalized)
            let coverScale = max(vpWidth / max(1, imageSize.width), vpHeight / max(1, imageSize.height))
            let drawScale = coverScale * zoom
            let drawWidth = imageSize.width * drawScale
            let drawHeight = imageSize.height * drawScale

            ZStack(alignment: .topLeading) {
                Color.black.ignoresSafeArea()

                Image(uiImage: normalized)
                    .resizable()
                    .interpolation(.medium)
                    .frame(width: drawWidth, height: drawHeight)
                    .position(x: vpCenter.x + offset.width, y: vpCenter.y + offset.height)

                CropDimShape(viewport: vpRect)
                    .fill(Color.black.opacity(0.55), style: FillStyle(eoFill: true))
                    .ignoresSafeArea()

                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(Color.white.opacity(0.9), lineWidth: 1.5)
                    .frame(width: vpWidth, height: vpHeight)
                    .position(x: vpCenter.x, y: vpCenter.y)

                cropGrid(viewport: vpRect)

                VStack(spacing: 0) {
                    HStack {
                        Button("取消") { onCancel() }
                            .wkFont(size: 16)
                            .foregroundStyle(.white)
                        Spacer()
                        Text("裁切壁纸")
                            .wkFont(size: 16, weight: .medium)
                            .foregroundStyle(.white.opacity(0.9))
                        Spacer()
                        Button("完成") {
                            if let cropped = renderCrop(
                                normalized: normalized,
                                coverScale: coverScale,
                                vpWidth: vpWidth,
                                vpHeight: vpHeight
                            ) {
                                onConfirm(cropped)
                            }
                        }
                        .wkFont(size: 16, weight: .semibold)
                        .foregroundStyle(Color(hex: 0x8AB4FF))
                    }
                    .padding(.horizontal, 10)
                    .frame(height: toolbarHeight)

                    Spacer()

                    Text("双指缩放 · 拖动调整位置")
                        .wkFont(size: 13)
                        .foregroundStyle(.white.opacity(0.55))
                        .padding(.bottom, 18)
                }
                .padding(.horizontal, 8)
                .padding(.top, topInset)
                .padding(.bottom, bottomInset)
            }
            .contentShape(Rectangle())
            .gesture(
                MagnificationGesture()
                    .onChanged { value in
                        let newZoom = min(maxZoom, max(1, baseZoom * value))
                        let ratio = newZoom / max(0.001, zoom)
                        zoom = newZoom
                        offset = clampOffset(
                            CGSize(width: offset.width * ratio, height: offset.height * ratio),
                            zoom: newZoom,
                            coverScale: coverScale,
                            imageSize: imageSize,
                            vpWidth: vpWidth,
                            vpHeight: vpHeight
                        )
                    }
                    .onEnded { _ in
                        baseZoom = zoom
                        baseOffset = offset
                    }
            )
            .simultaneousGesture(
                DragGesture()
                    .onChanged { value in
                        offset = clampOffset(
                            CGSize(
                                width: baseOffset.width + value.translation.width,
                                height: baseOffset.height + value.translation.height
                            ),
                            zoom: zoom,
                            coverScale: coverScale,
                            imageSize: imageSize,
                            vpWidth: vpWidth,
                            vpHeight: vpHeight
                        )
                    }
                    .onEnded { _ in
                        baseOffset = offset
                    }
            )
        }
        .background(Color.black.ignoresSafeArea())
    }

    private func cropGrid(viewport: CGRect) -> some View {
        ZStack {
            Path { path in
                for index in 1...2 {
                    let x = viewport.minX + viewport.width * CGFloat(index) / 3
                    path.move(to: CGPoint(x: x, y: viewport.minY))
                    path.addLine(to: CGPoint(x: x, y: viewport.maxY))
                    let y = viewport.minY + viewport.height * CGFloat(index) / 3
                    path.move(to: CGPoint(x: viewport.minX, y: y))
                    path.addLine(to: CGPoint(x: viewport.maxX, y: y))
                }
            }
            .stroke(Color.white.opacity(0.22), lineWidth: 1)
        }
        .allowsHitTesting(false)
    }

    private func pixelSize(of image: UIImage) -> CGSize {
        if let cg = image.cgImage {
            return CGSize(width: cg.width, height: cg.height)
        }
        return image.size
    }

    private func clampOffset(
        _ value: CGSize,
        zoom: CGFloat,
        coverScale: CGFloat,
        imageSize: CGSize,
        vpWidth: CGFloat,
        vpHeight: CGFloat
    ) -> CGSize {
        let scale = coverScale * zoom
        let maxX = max(0, (imageSize.width * scale - vpWidth) / 2)
        let maxY = max(0, (imageSize.height * scale - vpHeight) / 2)
        return CGSize(
            width: min(max(value.width, -maxX), maxX),
            height: min(max(value.height, -maxY), maxY)
        )
    }

    private func renderCrop(
        normalized: UIImage,
        coverScale: CGFloat,
        vpWidth: CGFloat,
        vpHeight: CGFloat
    ) -> UIImage? {
        guard let cg = normalized.cgImage else { return nil }
        let cgWidth = CGFloat(cg.width)
        let cgHeight = CGFloat(cg.height)
        let scale = coverScale * zoom
        let left = (cgWidth * scale / 2 - vpWidth / 2 - offset.width) / scale
        let top = (cgHeight * scale / 2 - vpHeight / 2 - offset.height) / scale
        let width = vpWidth / scale
        let height = vpHeight / scale
        let x = min(max(0, left.rounded()), max(0, cgWidth - 1))
        let y = min(max(0, top.rounded()), max(0, cgHeight - 1))
        let rect = CGRect(
            x: x,
            y: y,
            width: min(max(1, width.rounded()), cgWidth - x),
            height: min(max(1, height.rounded()), cgHeight - y)
        )
        guard let cropped = cg.cropping(to: rect) else { return nil }
        return UIImage(cgImage: cropped)
    }
}

private struct CropDimShape: Shape {
    let viewport: CGRect
    var cornerRadius: CGFloat = 14

    func path(in rect: CGRect) -> Path {
        var path = Path(rect)
        path.addRoundedRect(
            in: viewport,
            cornerSize: CGSize(width: cornerRadius, height: cornerRadius),
            style: .continuous
        )
        return path
    }
}
