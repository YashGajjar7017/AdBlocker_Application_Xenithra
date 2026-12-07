# PrismShield iOS — Build & 3uTools Installation Guide

## Important Platform Note (Linux vs macOS / Apple Signing)
- This repository was built on **Linux**. Compiling an iOS `.ipa` binary requires **macOS + Xcode**, and Apple requires an **Apple-issued signing certificate** (`.p12` + `.mobileprovision`, or an Apple ID signature) before iOS will install an app on a non-jailbroken iPhone.
- We cannot compile a Mach-O `.ipa` on Linux or generate an Apple-trusted `.p12` certificate without an Apple account.
- Therefore, `ios_app/` includes the complete **SwiftUI + NEPacketTunnelProvider + Safari Content Blocker** Xcode project and a free **GitHub Actions macOS workflow** (`.github/workflows/build-ios-ipa.yml`) that builds `PrismShield-unsigned.ipa` for you.

---

## Step 1: Generate `PrismShield-unsigned.ipa`
Option A (**Free on GitHub, no Mac needed**):
1. Push this repo to GitHub.
2. Open **Actions → Build iOS Unsigned IPA (3uTools Ready) → Run workflow**.
3. Download the `PrismShield-unsigned-ipa` artifact (`PrismShield-unsigned.ipa`).

Option B (**On macOS with Xcode**):
```bash
cd ios_app
brew install xcodegen
xcodegen generate
xcodebuild -project PrismShield.xcodeproj -scheme PrismShield -configuration Release -sdk iphoneos CODE_SIGNING_ALLOWED=NO build
```

---

## Step 2: Sign & Install Directly with 3uTools
1. Connect your iPhone to Windows/macOS via USB and open **3uTools**.
2. Go to **Toolbox → IPA Signature**.
3. Click **Add IPA** and select `PrismShield-unsigned.ipa`.
4. Choose your signing method:
   - **Sign with Apple ID (Free)**: Enter any Apple ID & password (3uTools generates a 7-day personal certificate automatically), **or**
   - **Import Certificate**: Load your Apple Developer `.p12` + `.mobileprovision` if you have a paid developer/distribution cert.
5. Click **Start Signing**.
6. Once signed, go to **iDevice → Apps → Install** (or click **Install** directly from the IPA Signature output) to install PrismShield onto your iPhone.
7. On your iPhone, go to **Settings → General → VPN & Device Management**, tap your Apple ID profile, and tap **Trust**.
8. Note: Free Apple ID signatures do not support `com.apple.developer.networking.networkextension` unless signed with a paid Apple Developer account; with a free Apple ID, the in-app **Prism Browser** and **Permanent YouTube Shorts / Video Shield** still work, while system-wide `PacketTunnel` + Safari Content Blocker require a paid Apple Developer provisioning profile (or TrollStore / jailbreak on compatible iOS versions).
