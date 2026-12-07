import Foundation

enum RuleAction: String, Codable {
    case block
    case allow
}

struct DomainRule: Identifiable, Codable, Equatable {
    var id: UUID = UUID()
    var domain: String
    var action: RuleAction = .block
    var enabled: Bool = true
    var note: String = ""
}

final class SharedStore {
    static let shared = SharedStore()
    static let appGroupId = "group.com.prismshield.adblocker"

    private let defaults: UserDefaults

    init() {
        defaults = UserDefaults(suiteName: Self.appGroupId) ?? .standard
    }

    var customRules: [DomainRule] {
        get {
            guard let data = defaults.data(forKey: "custom_rules"),
                  let decoded = try? JSONDecoder().decode([DomainRule].self, from: data) else {
                return [
                    DomainRule(domain: "*.doubleclick.net", action: .block, note: "Google Ads"),
                    DomainRule(domain: "ads.youtube.com", action: .block, note: "YouTube Ads"),
                    DomainRule(domain: "pixel.facebook.com", action: .block, note: "Meta Pixel")
                ]
            }
            return decoded
        }
        set {
            if let encoded = try? JSONEncoder().encode(newValue) {
                defaults.set(encoded, forKey: "custom_rules")
            }
        }
    }

    /// Permanently enabled on iOS as well — cannot be disabled.
    var blockYtShortsPermanently: Bool { true }

    var blockYtVideos: Bool {
        get { defaults.bool(forKey: "block_yt_videos") }
        set { defaults.set(newValue, forKey: "block_yt_videos") }
    }

    var ytPin: String? {
        get { defaults.string(forKey: "yt_focus_pin") }
        set { defaults.set(newValue, forKey: "yt_focus_pin") }
    }

    static func isValidTenDigitPin(_ pin: String) -> Bool {
        return pin.count == 10 && pin.allSatisfy { $0.isNumber }
    }

    var blockedCount: Int {
        get { defaults.integer(forKey: "blocked_count") }
        set { defaults.set(newValue, forKey: "blocked_count") }
    }

    static let builtInBlockedDomains: Set<String> = [
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "admob.com", "applovin.com", "unityads.unity3d.com",
        "taboola.com", "outbrain.com", "criteo.com", "amazon-adsystem.com",
        "google-analytics.com", "googletagmanager.com", "app-measurement.com",
        "adjust.com", "appsflyer.com", "branch.io", "mixpanel.com", "amplitude.com",
        "scorecardresearch.com", "quantserve.com", "pixel.facebook.com",
        "analytics.tiktok.com", "coinhive.com", "adsterra.com", "popads.net"
    ]

    static let youtubeVideoDomains: Set<String> = [
        "youtube.com", "www.youtube.com", "m.youtube.com",
        "youtu.be", "googlevideo.com", "youtubei.googleapis.com",
        "ytimg.com", "i.ytimg.com", "s.ytimg.com", "yt3.ggpht.com",
        "youtube-nocookie.com", "music.youtube.com"
    ]

    func shouldBlockDomain(_ rawDomain: String) -> Bool {
        let domain = rawDomain.trimmingCharacters(in: .whitespacesAndNewlines)
            .trimmingCharacters(in: CharacterSet(charactersIn: "."))
            .lowercased()
        guard !domain.isEmpty else { return false }

        let rules = customRules.filter { $0.enabled }
        // 1. Whitelist check
        for rule in rules where rule.action == .allow {
            let pattern = rule.domain.lowercased().replacingOccurrences(of: "*.", with: "")
            if domain == pattern || domain.hasSuffix("." + pattern) {
                return false
            }
        }
        // 2. Custom block check
        for rule in rules where rule.action == .block {
            let pattern = rule.domain.lowercased().replacingOccurrences(of: "*.", with: "")
            if domain == pattern || domain.hasSuffix("." + pattern) {
                return true
            }
        }
        // 3. YouTube Video Toggle check
        if blockYtVideos {
            if matchesSuffix(domain, in: Self.youtubeVideoDomains) {
                return true
            }
        }
        // 4. Built-in blocklist
        return matchesSuffix(domain, in: Self.builtInBlockedDomains)
    }

    func isYouTubeShortsUrl(_ urlString: String) -> Bool {
        let lower = urlString.lowercased()
        return lower.contains("youtube.com/shorts") ||
               lower.contains("youtu.be/shorts") ||
               lower.contains("/shorts/") ||
               lower.contains("/youtubei/v1/reel/")
    }

    private func matchesSuffix(_ domain: String, in set: Set<String>) -> Bool {
        if set.contains(domain) { return true }
        var parts = domain.split(separator: ".")
        while parts.count > 1 {
            parts.removeFirst()
            if set.contains(parts.joined(separator: ".")) {
                return true
            }
        }
        return false
    }
}
