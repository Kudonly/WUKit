import SwiftUI
import PhotosUI
import UIKit

/// 我：资料卡 + 教务账号 + 设置，排布和 Android 最新版「我」页一致。
struct MeView: View {
    @Environment(AppSettings.self) private var settings
    @State private var auth = AuthStore.shared

    @State private var showLogin = false
    @State private var showSettings = false
    @State private var confirmLogout = false

    @State private var avatarItem: PhotosPickerItem?
    @State private var avatar: UIImage?
    @State private var importingAvatar = false
    @State private var avatarError: String?

    private var avatarKey: String { avatarItem?.itemIdentifier ?? "" }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if auth.loggedIn {
                    loggedInContent
                } else {
                    loggedOutContent
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 6)
            .padding(.bottom, 24)
        }
        .background(WKWallpaperBackground())
        .scrollIndicators(.hidden)
        .navigationTitle("我")
        .toolbarTitleDisplayMode(.inlineLarge)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showSettings = true
                } label: {
                    Image(systemName: "gearshape")
                        .font(.system(size: 16, weight: .semibold))
                }
                .accessibilityLabel("设置")
            }
        }
        .sheet(isPresented: $showLogin) {
            LoginView()
        }
        .navigationDestination(isPresented: $showSettings) {
            SettingsView()
        }
        .confirmationDialog("退出登录", isPresented: $confirmLogout, titleVisibility: .visible) {
            Button("退出", role: .destructive) {
                Task { await auth.logout() }
            }
            Button("取消", role: .cancel) {}
        } message: {
            Text("退出后将清除本机保存的登录会话，已记住的密码会保留。")
        }
        .onAppear {
            if avatar == nil {
                avatar = WKAvatarStore.load()
            }
        }
        .onChange(of: avatarKey) { _, _ in
            importAvatar()
        }
        .task {
            if auth.loggedIn {
                await auth.refreshStudentCard()
            }
        }
    }

    // MARK: - 未登录

    private var loggedOutContent: some View {
        VStack(alignment: .leading, spacing: 14) {
            GlassCard(padding: 0) {
                VStack(spacing: 0) {
                    ZStack {
                        Circle()
                            .fill(Color.primary.opacity(0.08))
                        Image(systemName: "person.fill")
                            .font(.system(size: 32, weight: .medium))
                            .foregroundStyle(.secondary)
                    }
                    .frame(width: 72, height: 72)

                    Text(loggedOutTitle)
                        .font(.system(size: 20, weight: .semibold))
                        .padding(.top, 16)

                    Text(loggedOutDescription)
                        .font(.system(size: 13))
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 6)

                    if let error = auth.loginError, !error.isEmpty {
                        Text(error)
                            .font(.system(size: 13))
                            .foregroundStyle(.red)
                            .multilineTextAlignment(.center)
                            .padding(.top, 12)
                    }

                    if auth.autoLoggingIn {
                        ProgressView()
                            .padding(.top, 20)
                    } else {
                        WKProminentButton(title: "登录") {
                            showLogin = true
                        }
                        .padding(.top, 20)
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
            }

            GlassCard(padding: 0) {
                VStack(alignment: .leading, spacing: 0) {
                    InfoRow(
                        symbol: "graduationcap",
                        title: "教务系统",
                        description: "登录后自动建立教务系统会话，可一键打开教务系统。"
                    )
                    WKDivider().padding(.vertical, 14)
                    InfoRow(
                        symbol: "lock",
                        title: "隐私说明",
                        description: "勾选记住密码后，密码使用系统密钥库加密保存在本机；不勾选则仅用于本次登录。"
                    )
                    WKDivider().padding(.vertical, 14)
                    InfoRow(
                        symbol: "checkmark.shield",
                        title: "统一身份认证",
                        description: "使用学校统一认证账号，与学校门户、教务系统密码一致。"
                    )
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
            }

            Text("登录状态过期且已记住密码时，会自动重新登录。")
                .font(.system(size: 13))
                .foregroundStyle(.secondary)
                .padding(.horizontal, 4)
        }
    }

    private var loggedOutTitle: String {
        if auth.autoLoggingIn { return "正在自动登录" }
        return "尚未登录"
    }

    private var loggedOutDescription: String {
        if auth.autoLoggingIn {
            return "登录状态已失效，正在使用本机保存的密码重新登录…"
        }
        return "登录统一身份认证后，可连接并打开教务系统"
    }

    // MARK: - 已登录

    @ViewBuilder
    private var loggedInContent: some View {
        if auth.profile != nil {
            profileCard
        }
        jxglCard
        logoutButton
    }

    private var profileFields: (name: String, account: String, college: String, major: String, className: String) {
        if settings.demoMode {
            return ("演示同学", "20230001", "示例学院", "示例专业", "示例班级")
        }
        let card = auth.studentCard
        let profile = auth.profile
        let fallback = Self.collegeAndMajor(profile?.dept)
        let name = Self.nonBlank(card?.name) ?? Self.nonBlank(profile?.name) ?? "同学"
        let account = Self.nonBlank(card?.account) ?? Self.nonBlank(profile?.account) ?? "—"
        let college = Self.nonBlank(card?.college) ?? fallback.college
        let major = Self.nonBlank(card?.major) ?? fallback.major
        let className = Self.nonBlank(card?.className) ?? "—"
        return (name, account, college, major, className)
    }

    private var profileCard: some View {
        let fields = profileFields
        return GlassCard(padding: 0) {
            VStack(spacing: 0) {
                PhotosPicker(selection: $avatarItem, matching: .images, photoLibrary: .shared()) {
                    ZStack {
                        Circle()
                            .fill(settings.accentColor.opacity(0.18))
                        if let avatar {
                            Image(uiImage: avatar)
                                .resizable()
                                .scaledToFill()
                        } else {
                            Text(String(fields.name.prefix(1)))
                                .font(.system(size: 30, weight: .bold))
                                .foregroundStyle(settings.accentColor)
                        }
                        if importingAvatar {
                            Color.black.opacity(0.35)
                                .clipShape(Circle())
                            ProgressView()
                                .tint(.white)
                        }
                    }
                    .frame(width: 84, height: 84)
                    .clipShape(Circle())
                    .contentShape(Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("更换头像")

                Text(fields.name)
                    .font(.system(size: 20, weight: .semibold))
                    .lineLimit(1)
                    .padding(.top, 10)

                if let avatarError {
                    Text(avatarError)
                        .font(.system(size: 12))
                        .foregroundStyle(.red)
                        .padding(.top, 6)
                }

                WKDivider()
                    .padding(.top, 18)

                VStack(spacing: 0) {
                    ProfileDatumRow(label: "学号", value: fields.account)
                    WKDivider()
                    ProfileDatumRow(label: "学院", value: fields.college)
                    WKDivider()
                    ProfileDatumRow(label: "专业", value: fields.major)
                    WKDivider()
                    ProfileDatumRow(label: "班级", value: fields.className)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 20)
        }
    }

    private var jxglCard: some View {
        GlassCard(padding: 0) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .center, spacing: 12) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .fill(settings.accentColor.opacity(0.16))
                        Image(systemName: "graduationcap")
                            .font(.system(size: 19, weight: .medium))
                            .foregroundStyle(settings.accentColor)
                    }
                    .frame(width: 40, height: 40)

                    VStack(alignment: .leading, spacing: 2) {
                        Text("教务系统")
                            .font(.system(size: 16, weight: .semibold))
                        Text(jxglStatusText)
                            .font(.system(size: 13))
                            .foregroundStyle(jxglStatusColor)
                    }

                    Spacer(minLength: 8)

                    if auth.jxglConnecting {
                        ProgressView()
                    } else if auth.jxglReady {
                        WKActionChip(title: "重新连接") {
                            Task { await auth.prepareJxgl() }
                        }
                    } else {
                        WKActionChip(title: "连接") {
                            Task { await auth.prepareJxgl() }
                        }
                    }
                }

                if let error = auth.jxglError, !auth.jxglConnecting {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundStyle(.red)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 8)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
    }

    private var jxglStatusText: String {
        if !auth.loggedIn { return "尚未连接" }
        if auth.jxglConnecting { return "正在建立会话…" }
        if auth.jxglReady { return "会话已建立" }
        if auth.jxglError != nil { return "连接失败" }
        return "尚未连接"
    }

    private var jxglStatusColor: Color {
        if auth.jxglReady && !auth.jxglConnecting { return settings.accentColor }
        if auth.jxglError != nil && !auth.jxglConnecting { return .red }
        return .secondary
    }

    private var logoutButton: some View {
        Button {
            confirmLogout = true
        } label: {
            HStack(spacing: 8) {
                Image(systemName: "rectangle.portrait.and.arrow.right")
                    .font(.system(size: 15, weight: .semibold))
                Text("退出登录")
                    .font(.system(size: 16, weight: .semibold))
            }
            .foregroundStyle(.red)
            .frame(maxWidth: .infinity)
            .frame(height: 48)
            .background(Color.red.opacity(0.14), in: Capsule())
        }
        .buttonStyle(WKPressStyle())
        .disabled(auth.loggingOut)
        .opacity(auth.loggingOut ? 0.5 : 1)
    }

    // MARK: - 头像

    private func importAvatar() {
        guard let item = avatarItem else { return }
        importingAvatar = true
        avatarError = nil
        Task {
            let data = try? await item.loadTransferable(type: Data.self)
            guard let image = data.flatMap({ UIImage(data: $0) }) else {
                await MainActor.run {
                    importingAvatar = false
                    avatarError = "无法读取所选图片"
                    avatarItem = nil
                }
                return
            }
            let cropped = image.wkSquareCropped(maxSide: 512)
            let saved = WKAvatarStore.save(cropped)
            await MainActor.run {
                importingAvatar = false
                if saved {
                    avatar = cropped
                    avatarError = nil
                } else {
                    avatarError = "无法保存所选图片"
                }
                avatarItem = nil
            }
        }
    }

    // MARK: - 学籍资料解析

    private static func nonBlank(_ value: String?) -> String? {
        guard let text = value?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty else {
            return nil
        }
        return text
    }

    private static let deptNoise: Set<String> = [
        "本科", "本科生", "研究生", "硕士", "硕士生", "博士", "博士生", "专科", "专科生", "预科", "预科生"
    ]

    private static func isDeptNoise(_ part: String) -> Bool {
        if deptNoise.contains(part) { return true }
        return part.range(of: #"^\d{4}级?$"#, options: .regularExpression) != nil
    }

    private static func majorName(_ part: String) -> String? {
        var cleaned = part.replacingOccurrences(of: #"^20\d{2}级\s*"#, with: "", options: .regularExpression)
        cleaned = cleaned.replacingOccurrences(of: #"\s*\d+班$"#, with: "", options: .regularExpression)
        cleaned = cleaned.trimmingCharacters(in: .whitespacesAndNewlines)
        if cleaned.hasSuffix("专业") {
            cleaned.removeLast(2)
            cleaned = cleaned.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        guard !cleaned.isEmpty, !isDeptNoise(cleaned) else { return nil }
        return cleaned
    }

    private static func deptParts(_ raw: String?) -> [String] {
        guard let raw else { return [] }
        var parts: [String] = []
        for piece in raw.split(whereSeparator: { "/·、,，|｜".contains($0) }) {
            let text = piece.trimmingCharacters(in: .whitespacesAndNewlines)
            if !text.isEmpty && !parts.contains(text) {
                parts.append(text)
            }
        }
        guard !parts.isEmpty else { return [] }
        return parts.filter { part in
            !parts.contains { other in other.count > part.count && other.contains(part) }
        }
    }

    private static func collegeAndMajor(_ raw: String?) -> (college: String, major: String) {
        let parts = deptParts(raw)
        guard !parts.isEmpty else { return ("—", "—") }
        let college = parts.first { $0.contains("学院") || $0.contains("学部") }
            ?? parts.first { $0.hasSuffix("系") }
        let major = parts
            .filter { $0 != college && !isDeptNoise($0) }
            .compactMap(majorName)
            .first
        return (college ?? "—", major ?? "—")
    }

    static var version: String {
        let short = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.0"
        let build = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "0"
        return "\(short) (\(build))"
    }
}

private struct InfoRow: View {
    @Environment(AppSettings.self) private var settings
    let symbol: String
    let title: String
    let description: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: symbol)
                .font(.system(size: 18, weight: .medium))
                .foregroundStyle(settings.accentColor)
                .frame(width: 22, height: 22)
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.system(size: 16, weight: .semibold))
                Text(description)
                    .font(.system(size: 13))
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
    }
}

/// 我的信息竖排单行：左侧类别、右侧内容，内容过长时右对齐换行完整显示。
private struct ProfileDatumRow: View {
    let label: String
    let value: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Text(label)
                .font(.system(size: 13))
                .foregroundStyle(.secondary)
                .frame(width: 56, alignment: .leading)
            Text(value.isEmpty ? "—" : value)
                .font(.system(size: 15, weight: .medium))
                .multilineTextAlignment(.trailing)
                .frame(maxWidth: .infinity, alignment: .trailing)
        }
        .padding(.vertical, 11)
    }
}

/// 头像存 Documents/avatar.jpg，512px JPEG 质量 0.9。
enum WKAvatarStore {
    static var url: URL {
        let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        return dir.appendingPathComponent("avatar.jpg")
    }

    static func load() -> UIImage? {
        guard let data = try? Data(contentsOf: url) else { return nil }
        return UIImage(data: data)
    }

    static func save(_ image: UIImage) -> Bool {
        guard let data = image.jpegData(compressionQuality: 0.9) else { return false }
        do {
            try data.write(to: url, options: .atomic)
            return true
        } catch {
            return false
        }
    }
}

#Preview {
    NavigationStack {
        MeView()
    }
    .environment(AppSettings.shared)
}
