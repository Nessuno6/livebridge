# LiveBridge (Samsung One UI 9 Edition)

LiveBridge is a pure native Android (**Kotlin + Jetpack Compose**) app styled to the **Samsung One UI 9** design system that converts regular notifications into **Android 16+ Live Updates** (Now Bar / Live Activity-style ongoing chips and cards).

> Based on the original [LiveBridge](https://appsfolder.github.io/livebridge/) project, rewritten from Flutter to native Jetpack Compose with Samsung One UI 9 UI/UX and notification engine improvements in this fork ([`Nessuno6/livebridge`](https://github.com/Nessuno6/livebridge)).

---

## Download

Get the latest signed APK directly from GitHub Releases (or use the built-in updater inside **Settings → Updates**):

- **Releases:** https://github.com/Nessuno6/livebridge/releases

Before installing:
- Requires **Android 16 (API 36)** or newer (tested on Galaxy S25 Ultra / One UI 9 and Galaxy Tab S12 Ultra / Android 17).
- Grant **Notification Access** and **Post Notifications** inside **Home → Permissions**.

---

## Screenshots

### Phone — Light Mode (Galaxy S25 Ultra)

| Home | Rules | Settings |
| :---: | :---: | :---: |
| ![Home Light](assets/screenshots/oneui-phone-home-light.png) | ![Rules Light](assets/screenshots/oneui-phone-rules-light.png) | ![Settings Light](assets/screenshots/oneui-phone-settings-light.png) |

### Phone — True-Black Dark Mode (Galaxy S25 Ultra)

| Home | Rules | Settings |
| :---: | :---: | :---: |
| ![Home Dark](assets/screenshots/oneui-phone-home-dark.png) | ![Rules Dark](assets/screenshots/oneui-phone-rules-dark.png) | ![Settings Dark](assets/screenshots/oneui-phone-settings-dark.png) |

### Tablet — Adaptive Navigation Rail (Galaxy Tab S12 Ultra)

| Home (Light) | Rules (Dark) |
| :---: | :---: |
| ![Tablet Home Light](assets/screenshots/oneui-tablet-home-light.png) | ![Tablet Rules Dark](assets/screenshots/oneui-tablet-rules-dark.png) |

---

## What's New in This Build

- **Pure Native Jetpack Compose + Samsung One UI 9 UI** — Rewritten from Flutter to native Android Compose with One UI 9 tokens (`#F3F3F5` light / `#010102` true-black dark), 26dp flat cards, collapsible hero headers, frosted floating glass bottom capsule, and an adaptive left navigation rail on `>= 600dp` tablets/foldables.
- **Upload (`↑`) vs Download (`↓`) Transfer Arrows** — Progress Live Updates automatically distinguish uploads/backups (`↑45%`) from downloads/updates (`↓62%`) and auto-clear completed `100%` transfers.
- **Smart Accessory Battery Filtering** — Connected-device battery notifications (Galaxy Buds, Galaxy Watch, Bluetooth accessories reporting `%`) are no longer mistaken for download progress bars, while wearable software/firmware updates are preserved.
- **Original Notifications Hidden by Default** — Converted Live Updates (progress, Play Store downloads, OTPs, smart statuses, Wireless ADB, Link to Windows) automatically dismiss or snooze the duplicate source notification by default, with per-app overrides in **Rules → Per-App Behavior**.
- **Notification Engine Refinements** — Inherits `source.color` accent colors, hides non-media/non-call action buttons on live cards, enables Wireless ADB detection by default, and includes the Korean parser dictionary fix.
- **In-App GitHub Releases Updater** — Checks [`Nessuno6/livebridge`](https://github.com/Nessuno6/livebridge/releases) directly from **Home** and **Settings**.

---

## Core Features

- **Progress & Transfers** — Native and text-based progress conversion with upload/download arrows and automatic completion cleanup.
- **Smart Conversion** — Taxi, food/package delivery, calls, navigation, weather, VPN, and external devices (Link to Windows, USB/Wireless ADB).
- **OTP Extraction** — Detects verification codes with optional one-tap copy / auto-copy.
- **Network Speed Capsule** — Optional live download/upload speed chip with lock-screen visibility controls.
- **Per-App Behavior & Bypass** — Customize icon/title/content sources, source channel exclusions, text filters, and per-app original-notification hiding.
- **Custom Dictionaries & Backup** — Editable multi-language parsing dictionaries (`EN`, `RU`, `ES`, `DE`, `KO`, etc.) and `.lbst` settings backup & restore.
- **Xiaomi Hyper Island Support** — Native Hyper Island integration powered by [HyperIsland-ToolKit](https://github.com/D4vidDf/HyperIsland-ToolKit).

---

## Requirements & Building from Source

This project is now a pure Android Gradle project (no Flutter SDK required):

- **JDK 21**
- **Android SDK** with `compileSdk = 36` (`minSdk = 36`, `targetSdk = 36`)

### Unit Tests

```bash
cd android
./gradlew testDebugUnitTest
```

### Debug APK

```bash
cd android
./gradlew assembleDebug
```

### Release APK

Create `android/key.properties` pointing to your signing keystore, then run:

```bash
cd android
./gradlew assembleRelease
```

The output APK is written to `android/app/build/outputs/apk/release/app-release.apk`.

---

## Permissions & Device Setup

For reliable operation:
- **Notification Listener access** (required to mirror notifications and hide originals)
- **Post Notifications** permission for LiveBridge
- **Live Updates / Promoted Ongoing** permission (on supported Android 16+ / One UI / OEM builds)
- **Unrestricted battery / background activity** to prevent the OS from stopping the listener

---

## Known Issues

- On AOSP, app icon and label behavior may differ from OEM firmware.
- AoD and `isOngoing` behavior vary across OEM vendors.
- Not supported on Chinese OriginOS or CMF devices; limited support on Nothing devices without Progress Glyph indicators.

---

## Discussion

- LiveBridge community & dev topics: https://t.me/livebridge_dev

---

## License

LiveBridge is licensed under **GPL-3.0-or-later**. See [LICENSE](LICENSE).

Redistributed builds, forks, and modified versions must preserve attribution to the original LiveBridge project and provide corresponding source code when distributing APK builds or other binaries.

---

## Credits

- Original **LiveBridge** project ([appsfolder/livebridge](https://appsfolder.github.io/livebridge/))
- [D4vidDf](https://github.com/D4vidDf/HyperIsland-ToolKit) for the Hyper Island toolkit
- [RossSihovsk](https://github.com/RossSihovsk/LiveMedia) for Live Media
- [realMoai](https://github.com/realMoai/NowbarMeter) & [Mystery00](https://github.com/Mystery00/PixelMeter) for Network stats
