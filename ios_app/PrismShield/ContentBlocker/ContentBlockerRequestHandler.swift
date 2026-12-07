import Foundation

class ContentBlockerRequestHandler: NSObject, NSExtensionRequestHandling {
    func beginRequest(with context: NSExtensionContext) {
        var rules: [[String: Any]] = [
            // Permanent Safari YouTube Shorts hiding & URL blocking
            [
                "trigger": ["url-filter": ".*youtube\\.com/shorts.*"],
                "action": ["type": "block"]
            ],
            [
                "trigger": ["url-filter": ".*youtube\\.com.*"],
                "action": [
                    "type": "css-display-none",
                    "selector": "ytd-reel-shelf-renderer, ytm-reel-shelf-renderer, ytd-rich-shelf-renderer[is-shorts], a[href^='/shorts/']"
                ]
            ]
        ]

        if SharedStore.shared.blockYtVideos {
            rules.append([
                "trigger": ["url-filter": ".*(youtube\\.com/watch|googlevideo\\.com).*"],
                "action": ["type": "block"]
            ])
        }

        for domain in SharedStore.builtInBlockedDomains {
            let escaped = NSRegularExpression.escapedPattern(for: domain)
            rules.append([
                "trigger": ["url-filter": "^https?://([^/]+\\.)?\(escaped)/.*"],
                "action": ["type": "block"]
            ])
        }

        for rule in SharedStore.shared.customRules where rule.enabled && rule.action == .block {
            let clean = rule.domain.replacingOccurrences(of: "*.", with: "")
            let escaped = NSRegularExpression.escapedPattern(for: clean)
            rules.append([
                "trigger": ["url-filter": "^https?://([^/]+\\.)?\(escaped)/.*"],
                "action": ["type": "block"]
            ])
        }

        let jsonData = (try? JSONSerialization.data(withJSONObject: rules)) ?? Data("[]".utf8)
        let tempUrl = FileManager.default.temporaryDirectory.appendingPathComponent("blockerList.json")
        try? jsonData.write(to: tempUrl)

        let attachment = NSItemProvider(contentsOf: tempUrl)!
        let item = NSExtensionItem()
        item.attachments = [attachment]
        context.completeRequest(returningItems: [item], completionHandler: nil)
    }
}
