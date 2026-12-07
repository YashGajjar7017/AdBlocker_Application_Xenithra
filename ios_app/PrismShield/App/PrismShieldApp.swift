import SwiftUI
import NetworkExtension
import WebKit

@main
struct PrismShieldiOSApp: App {
    var body: some Scene {
        WindowGroup {
            PrismRootView()
                .preferredColorScheme(.dark)
        }
    }
}

struct PrismRootView: View {
    @State private var selectedTab = 0
    @State private var vpnActive = false
    @State private var blockYtVideos = SharedStore.shared.blockYtVideos
    @State private var rules = SharedStore.shared.customRules
    @State private var bulkText = ""
    @State private var showBulkSheet = false
    @State private var browserUrl = "https://duckduckgo.com"

    var body: some View {
        ZStack {
            // Multi-chromatic Glassy Prism Aurora backdrop
            LinearGradient(
                colors: [Color(red: 0.02, green: 0.03, blue: 0.07), Color(red: 0.06, green: 0.05, blue: 0.16)],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            ).ignoresSafeArea()

            Circle()
                .fill(Color(red: 0, green: 0.96, blue: 0.83).opacity(0.22))
                .frame(width: 280, height: 280)
                .blur(radius: 75)
                .offset(x: -110, y: -250)

            Circle()
                .fill(Color(red: 0.61, green: 0.36, blue: 0.90).opacity(0.25))
                .frame(width: 300, height: 300)
                .blur(radius: 85)
                .offset(x: 120, y: 120)

            TabView(selection: $selectedTab) {
                ShieldDashboardView(
                    vpnActive: $vpnActive,
                    blockYtVideos: $blockYtVideos,
                    onToggleVpn: toggleTunnel
                )
                .tabItem { Label("Shield", systemImage: "shield.lefthalf.filled") }
                .tag(0)

                PrismBrowserView(
                    urlString: $browserUrl,
                    blockYtVideos: blockYtVideos
                )
                .tabItem { Label("Browser", systemImage: "globe") }
                .tag(1)

                DomainEditorView(
                    rules: $rules,
                    bulkText: $bulkText,
                    showBulkSheet: $showBulkSheet
                )
                .tabItem { Label("Domains", systemImage: "list.bullet.rectangle") }
                .tag(2)
            }
            .tint(Color(red: 0, green: 0.96, blue: 0.83))
        }
        .onChange(of: blockYtVideos) { newValue in
            SharedStore.shared.blockYtVideos = newValue
        }
    }

    private func toggleTunnel() {
        NETunnelProviderManager.loadAllFromPreferences { managers, _ in
            let manager = managers?.first ?? NETunnelProviderManager()
            let proto = NETunnelProviderProtocol()
            proto.providerBundleIdentifier = "com.prismshield.PrismShield.PrismShieldTunnel"
            proto.serverAddress = "PrismShield Local DNS"
            manager.protocolConfiguration = proto
            manager.localizedDescription = "PrismShield DNS Shield"
            manager.isEnabled = true
            manager.saveToPreferences { _ in
                manager.loadFromPreferences { _ in
                    if manager.connection.status == .connected {
                        manager.connection.stopVPNTunnel()
                        vpnActive = false
                    } else {
                        try? manager.connection.startVPNTunnel()
                        vpnActive = true
                    }
                }
            }
        }
    }
}

struct ShieldDashboardView: View {
    @Binding var vpnActive: Bool
    @Binding var blockYtVideos: Bool
    let onToggleVpn: () -> Void
    @State private var showPinPrompt = false
    @State private var pinInput = ""
    @State private var pinError = ""
    @State private var settingNewPin = false

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Text("PrismShield iOS")
                    .font(.largeTitle.bold())
                    .frame(maxWidth: .infinity, alignment: .leading)

                Button(action: onToggleVpn) {
                    VStack(spacing: 10) {
                        Image(systemName: vpnActive ? "shield.checkered" : "shield")
                            .font(.system(size: 56))
                            .foregroundStyle(
                                LinearGradient(
                                    colors: [.cyan, .purple, .pink],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                )
                            )
                        Text(vpnActive ? "PRISM ACTIVE" : "TAP TO PROTECT")
                            .font(.headline.bold())
                    }
                    .frame(maxWidth: .infinity)
                    .padding(32)
                    .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 28))
                    .overlay(
                        RoundedRectangle(cornerRadius: 28)
                            .stroke(LinearGradient(colors: [.cyan, .purple, .pink], startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: 1.5)
                    )
                }

                VStack(alignment: .leading, spacing: 12) {
                    Text("YouTube Focus Guard").font(.headline)
                    HStack {
                        VStack(alignment: .leading) {
                            Text("YouTube Shorts Blocker").font(.subheadline.bold())
                            Text("Permanently active in Browser & Safari").font(.caption).foregroundStyle(.secondary)
                        }
                        Spacer()
                        Text("PERMANENT ON")
                            .font(.caption2.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(Color.green.opacity(0.2), in: Capsule())
                            .foregroundStyle(.green)
                    }
                    HStack {
                        VStack(alignment: .leading) {
                            Text("Block YouTube Videos").font(.subheadline.bold())
                            Text(blockYtVideos ? "ON • 10-digit PIN required to turn off" : "Tap to lock YouTube videos")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Button(blockYtVideos ? "Locked ON" : "Turn ON") {
                            pinInput = ""
                            pinError = ""
                            if !blockYtVideos {
                                if SharedStore.shared.ytPin == nil {
                                    settingNewPin = true
                                    showPinPrompt = true
                                } else {
                                    blockYtVideos = true
                                }
                            } else {
                                settingNewPin = false
                                showPinPrompt = true
                            }
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(blockYtVideos ? .pink : .cyan)
                    }
                }
                .padding()
                .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 22))
            }
            .padding()
        }
        .alert(settingNewPin ? "Set 10-Digit Focus PIN" : "Enter 10-Digit PIN to Unlock", isPresented: $showPinPrompt) {
            TextField("10-digit PIN", text: $pinInput)
                .keyboardType(.numberPad)
            Button("Confirm") {
                if settingNewPin {
                    if SharedStore.isValidTenDigitPin(pinInput) {
                        SharedStore.shared.ytPin = pinInput
                        blockYtVideos = true
                    }
                } else if pinInput == SharedStore.shared.ytPin {
                    blockYtVideos = false
                }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Requires an exact 10-digit numeric PIN.")
        }
    }
}

struct DomainEditorView: View {
    @Binding var rules: [DomainRule]
    @Binding var bulkText: String
    @Binding var showBulkSheet: Bool
    @State private var singleInput = ""

    var body: some View {
        VStack(spacing: 12) {
            HStack {
                TextField("ads.example.com", text: $singleInput)
                    .textFieldStyle(.roundedBorder)
                Button("Add") {
                    let clean = singleInput.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                    guard !clean.isEmpty else { return }
                    rules.insert(DomainRule(domain: clean), at: 0)
                    SharedStore.shared.customRules = rules
                    singleInput = ""
                }
                .buttonStyle(.borderedProminent)
                Button("Bulk Edit") {
                    bulkText = rules.map { $0.domain }.joined(separator: "\n")
                    showBulkSheet = true
                }
                .buttonStyle(.bordered)
            }
            .padding(.horizontal)

            List {
                ForEach(rules) { rule in
                    HStack {
                        Text(rule.domain).font(.body.monospaced())
                        Spacer()
                        Text(rule.action == .block ? "BLOCK" : "ALLOW")
                            .font(.caption.bold())
                            .foregroundStyle(rule.action == .block ? .red : .green)
                    }
                }
                .onDelete { offsets in
                    rules.remove(atOffsets: offsets)
                    SharedStore.shared.customRules = rules
                }
            }
            .scrollContentBackground(.hidden)
        }
        .sheet(isPresented: $showBulkSheet) {
            NavigationStack {
                TextEditor(text: $bulkText)
                    .font(.system(.body, design: .monospaced))
                    .padding()
                    .navigationTitle("Bulk Domain Edit")
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Apply") {
                                let lines = bulkText.components(separatedBy: .newlines)
                                    .map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }
                                    .filter { !$0.isEmpty && !$0.hasPrefix("#") }
                                rules = Array(Set(lines)).sorted().map { DomainRule(domain: $0) }
                                SharedStore.shared.customRules = rules
                                showBulkSheet = false
                            }
                        }
                    }
            }
        }
    }
}

struct PrismBrowserView: View {
    @Binding var urlString: String
    let blockYtVideos: Bool

    var body: some View {
        VStack(spacing: 8) {
            HStack {
                TextField("Enter URL...", text: $urlString)
                    .textFieldStyle(.roundedBorder)
                    .autocapitalization(.none)
            }
            .padding(.horizontal)
            ShieldedWebView(urlString: urlString, blockYtVideos: blockYtVideos)
        }
    }
}

struct ShieldedWebView: UIViewRepresentable {
    let urlString: String
    let blockYtVideos: Bool

    func makeCoordinator() -> Coordinator { Coordinator(blockYtVideos: blockYtVideos) }

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        let webView = WKWebView(frame: .zero, configuration: config)
        webView.navigationDelegate = context.coordinator
        if let url = URL(string: urlString) {
            webView.load(URLRequest(url: url))
        }
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {
        context.coordinator.blockYtVideos = blockYtVideos
    }

    final class Coordinator: NSObject, WKNavigationDelegate {
        var blockYtVideos: Bool
        init(blockYtVideos: Bool) { self.blockYtVideos = blockYtVideos }

        func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if let url = navigationAction.request.url {
                let s = url.absoluteString.lowercased()
                if SharedStore.shared.isYouTubeShortsUrl(s) {
                    decisionHandler(.cancel)
                    return
                }
                if blockYtVideos && (s.contains("youtube.com/watch") || s.contains("youtu.be/")) {
                    decisionHandler(.cancel)
                    return
                }
                if let host = url.host, SharedStore.shared.shouldBlockDomain(host) {
                    decisionHandler(.cancel)
                    return
                }
            }
            decisionHandler(.allow)
        }
    }
}
