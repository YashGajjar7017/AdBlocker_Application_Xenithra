# PrismShield — Glassy Prism Background Adblocker & Brave-Grade Browser

PrismShield is a multi-chromatic, frosted-glass **Android** (and **iOS** source) privacy shield that blocks ads, trackers, telemetry, malware, and **YouTube Shorts** in the background without root, paired with a Brave-style privacy browser, a full **Domain List & Bulk Edit Studio**, and a **10-digit Focus PIN** lock for YouTube videos.

---

## Key Features

### 1. Background System-Wide DNS VPN Shield (No Root)
- Uses Android `VpnService` with **DNS-only TUN routing** (`10.111.222.2` / `fd00:1:fd00:1:fd00:1:fd00:2`) so normal HTTP/HTTPS/gaming/streaming packets run at full native speed while DNS lookups are filtered in `<1 ms`.
- Returns `0.0.0.0` (`A`), `::` (`AAAA`), or `NXDOMAIN` locally for blocked domains.
- Includes **Encrypted DNS-over-HTTPS (DoH)** (`Cloudflare 1.1.1.1`, `AdGuard DNS`, `Quad9`, `Mullvad Adblock`, `Google`) or custom IPv4 DNS.
- Persistent notification with live blocked counter, **Pause/Resume**, and **Stop** actions, plus **Boot Auto-Start** and an Android **Quick Settings Tile**.

### 2. Brave-Style Built-In Prism Browser
- Intercepts ad/tracker subresources via `shouldInterceptRequest`.
- Injects **cosmetic CSS** to collapse ad slots (`adsbygoogle`, Taboola, Outbrain, promoted cards).
- Strips tracking query parameters (`utm_*`, `fbclid`, `gclid`, `igshid`, `si`).
- Auto-upgrades `http://` navigations to `https://`, blocks popup redirects / tracking beacons, and applies anti-fingerprinting canvas protection.
- Per-site **Shield Panel** showing live blocked items on the current page.

### 3. YouTube Focus Guard (Permanent Shorts + 10-Digit PIN Video Blocker)
- **YouTube Shorts Blocker (`PERMANENT ON`)**: Permanently blocks `/shorts/` pages, SPA history transitions, `/youtubei/v1/reel/` API calls, Shorts navigation tabs, and Shorts shelves in the Prism Browser.
- **YouTube Video Blocker (Toggle + 10-Digit PIN Lock)**:
  - Turning **Block YouTube Videos ON** blocks YouTube video/playback domains (`youtube.com`, `m.youtube.com`, `youtu.be`, `googlevideo.com`, `youtubei.googleapis.com`, `ytimg.com`, etc.) across both the **Prism Browser** and the **background VPN**, and automatically flushes the VPN DNS cache.
  - The first time you enable it, you set a **10-digit numeric Focus PIN** (`0–9`).
  - Turning the blocker **OFF** to watch YouTube videos again requires entering that exact **10-digit PIN**. You can also update your PIN anytime in **Toolbox → YouTube 10-Digit Focus PIN**.

> **Tip for System-Wide YouTube App Blocking:** Ensure Android's system **Private DNS** (`Settings → Network & Internet → Private DNS`) is set to **Off** (or Automatic without bypassing local VPN DNS) and Chrome's **Use Secure DNS** is turned **Off** if you want the local VPN shield to intercept every app's DNS queries cleanly.

### 4. Domain List Studio & Bulk Edit Session
- Add/Edit single rules (`domain.com`, `*.wildcard.com`, `@@||whitelist.com^`) with category tags and notes.
- **Bulk Edit Session**: Load your entire custom list or paste hundreds/thousands of entries (`0.0.0.0 hosts`, `||adblock^`, `@@||allow^`, URLs, comma-separated) with live validation counts and **Replace** or **Merge** modes.
- Import from `.txt`/hosts files or URLs (including presets for StevenBlack, OISD Small, AdGuard DNS, and HaGeZi Light) and copy/share exports.

### 5. Extra Toolbox Features
- **Domain & URL Shield Tester**: Test whether any domain/URL is blocked or allowed and see which rule matched.
- **App Split Tunneling**: Exclude specific installed apps from VPN filtering.
- **Live Traffic & Shield Log**: Real-time query monitor with 1-tap Block/Whitelist.
- **Top Blocked Domains Leaderboard** & **24-Hour Activity Sparkline**.

---

## Project Structure

```text
Adblocker_Application/
├── PrismShield.apk                  # Ready-to-install Android APK (copied to root)
├── app/                             # Android Kotlin + Jetpack Compose app
│   └── src/main/java/com/prismshield/adblocker/
│       ├── data/                    # BlockEngine, BuiltInBlocklists, DomainParser, PreferencesRepository
│       ├── vpn/                     # PrismVpnService, DnsPacket, DnsCache, UpstreamDnsClient, BootReceiver, PrismTileService
│       ├── browser/                 # ShieldWebViewClient, CosmeticFilterScripts
│       └── ui/                      # Glassy Prism Compose theme, components, screens & 10-digit PIN dialog
├── web/                             # Glassy Prism Vercel website for direct APK sharing
│   ├── vercel.json                  # APK MIME headers & Vercel config
│   └── public/                      # index.html, styles.css, app.js, icon.png, PrismShield.apk
├── ios_app/                         # iOS SwiftUI + NEPacketTunnelProvider + Safari Content Blocker
│   ├── project.yml                  # XcodeGen spec
│   ├── 3UTOOLS_INSTALL_GUIDE.md     # 3uTools signing & installation guide
│   └── PrismShield/                 # Swift sources, entitlements & AppIcon assets
└── .github/workflows/
    └── build-ios-ipa.yml            # GitHub Actions macOS runner to build PrismShield-unsigned.ipa
```

---

## How to Use

### Android (Direct APK)
1. Copy [`PrismShield.apk`](./PrismShield.apk) onto your Android phone (or open your Vercel hosted site and tap **Download Android APK**).
2. Open `PrismShield.apk` and allow **Install unknown apps** if prompted.
3. Launch **PrismShield**, tap the glowing **Prism Orb** on the **Shield** tab, and approve the local VPN connection prompt.
4. For uninterrupted 24/7 background protection, open **Toolbox → Unrestricted Background Battery** and tap **ENABLE**.

### Building Android APK from Source
```bash
JAVA_HOME=/home/yash-gajjar/.android-sdk/jdk \
ANDROID_HOME=/home/yash-gajjar/.android-sdk \
./gradlew testDebugUnitTest assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk` (copied to `./PrismShield.apk` and `./web/public/PrismShield.apk`).

### Hosting the APK Download Website on Vercel
1. Install Vercel CLI (`npm i -g vercel`) or connect the repo in the Vercel dashboard.
2. Set **Root Directory** to `web` (or run inside `web/`):
   ```bash
   cd web
   vercel --prod
   ```
3. Share your live Vercel URL — visitors get a glassy prism landing page, interactive shield tester, and a 1-click `/PrismShield.apk` download served with `application/vnd.android.package-archive`.

### iPhone (iOS) `.ipa` Build & 3uTools Installation
Because compiling a real ARM64 iOS `.ipa` requires **macOS + Xcode** (not available on Linux):
1. Push this repository to GitHub and run **Actions → Build iOS Unsigned IPA (3uTools Ready)** (uses GitHub's `macos-14` runner) to download `PrismShield-unsigned.ipa`, **or** run `xcodegen generate && xcodebuild ...` on macOS.
2. Open **3uTools → Toolbox → IPA Signature**, load `PrismShield-unsigned.ipa`, sign with your Apple ID or `.p12` + `.mobileprovision`, and install directly to your iPhone. See [`ios_app/3UTOOLS_INSTALL_GUIDE.md`](./ios_app/3UTOOLS_INSTALL_GUIDE.md) for full details.
