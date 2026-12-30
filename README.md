# Reel Narcotics for Android

Choose the feeds and apps to put on hold while you focus. The app evaluates rules on your device. The direct APK checks for signed updates on the web.

**[Download the stable APK](https://reel-narcotics.vercel.app/reel-narcotics-latest.apk)** · [Website](https://reel-narcotics.vercel.app/) · [GitHub releases](https://github.com/Sachindrapandeyyy/REEL-NARCOTICS-APPLICATION/releases/latest) · [Hinglish guide](PROJECT_GUIDE_HINGLISH.md) · [Privacy](PRIVACY.md)

## Version 3.1.0 · Build 42

| Home | Focus Lock | Shields | App Lock | Settings |
| :---: | :---: | :---: | :---: | :---: |
| <img width="180" src="docs/assets/screenshot_home.png" alt="Start a session"> | <img width="180" src="docs/assets/screenshot_focus.png" alt="Countdown in dark mode"> | <img width="180" src="docs/assets/screenshot_shields.png" alt="Feed selection"> | <img width="180" src="docs/assets/screenshot_applock.png" alt="App rules"> | <img width="180" src="docs/assets/screenshot_settings.png" alt="Battery and Freezer settings"> |

Screens rendered with sample data in Android 15 UI tests.

- The new home screen puts the timer, focus score and app rules together. Search keeps earlier selections.
- **Settings → Battery optimization** shows the Android Doze exemption and opens the system list. Only change this if sessions stop early. An exemption can increase power use. OEM auto-start is a separate control.
- The direct build checks on opening, at most once every six hours after success. For an immediate check, use **Settings → About & updates → Update**. Android asks you to confirm installation.
- If you use the separate Preview, install stable alongside it, disable the Preview Shield and enable the stable Shield. The preview uses separate data and has no updater.

### Blocking rules

| Rule | Outside a session | Focus Lock | Nuclear Mode |
| --- | --- | --- | --- |
| Focus | Open | Block | Block |
| Nuclear | Open | Open | Block |
| 24/7 | Block | Block | Block |

Accessibility must be connected. Neither session requires Device Administrator. Turning off App Lock pauses rules outside Nuclear Mode. End the session to edit app rules, feed choices, the PIN, pledge or physical key. Use the timer or the center button to manage an existing session.

**Freezer protection** is optional and applies only during a Focus or Nuclear session. When Android exposes a supported freeze menu with this app's label, the service can request Back. It cannot undo a system suspension, intercept a silent freeze, or act after Android stops the service. Normal desktop icons and generic app pickers alone do not qualify. Use Settings to turn off the Freezer check independently.

## 🚀 Why Reel Narcotics?

Modern social platforms intentionally deploy variable reward loops and infinite vertical swipe mechanics to hijack human attention. When you use traditional blockers that ban entire apps (like YouTube or Instagram), you lose important work tutorials, university lectures, and family messages. Users inevitably disable those blunt blockers and relapse.

**Reel Narcotics takes a surgical approach**:
- **YouTube**: Blocks Shorts viewer, shelves, and tabs while preserving full access to long tutorials, documentaries, searches, and playlists.
- **Instagram**: Blocks Reels viewer, audio pages, and bottom tabs while preserving direct messages (DMs), user profiles, and feed photos.
- **Snapchat**: Blocks Spotlight vertical video feeds and infinite stories while keeping camera capture and chats accessible.
- **Facebook**: Blocks Facebook Reels while keeping groups, marketplace, and feeds accessible.
- **Adult & Explicit Web Shield**: Local domain blocklist (500+ domains) with real-time address bar analysis across 14 major Android browsers (Chrome, Firefox, Brave, Edge, Opera, Samsung Internet, DuckDuckGo, etc.).

---

## 🛡️ Manufacturer-specific setup guidance

The following setup paths vary by device and OS version. Test on your target firmware.

| Manufacturer | Custom OS | Engineering Solution Applied |
| :--- | :--- | :--- |
| **Xiaomi / POCO / Redmi** | MIUI / HyperOS | Direct `openMIUIAutostart()` intent, 10s countdown walkthrough, whitelisted MIUI calculator and contacts |
| **Samsung** | One UI | Deep link to `InstalledAccessibilityServicesSettings`, One UI battery unrestrict flow, whitelisted clock & popup calculator |
| **Vivo / iQOO** | Funtouch / OriginOS | Intent triggers for `PurviewTabActivity` & `ExcessivePowerManagerActivity`, whitelisted BBKClock |
| **Oppo / Realme / OnePlus** | ColorOS / OxygenOS | Direct link to Startup Manager, whitelisted OnePlus/ColorOS dialers and alarm clocks |
| **Infinix / Tecno / itel** | XOS / HiOS | Custom XOS flow (no phantom 3-dots), Phone Master autostart trigger, whitelisted Transsion dialer & tools |
| **Google Pixel / Motorola** | Stock AOSP | Standard AOSP permission flows, native 3-dots unfreeze guide, battery optimization exemption |

### App eligibility

The picker lists launchable apps visible to the current Android profile. Explicit App Lock selections are separate from feed detection. Home launchers, default dialer and SMS packages, emergency and critical system functions are excluded. Some manufacturer-specific or managed apps may be unavailable.

### Local data

The blocking engine works on the device. The GitHub distribution can check for updates over the network. See [PRIVACY.md](PRIVACY.md) for stored data and the difference between builds.

---

## 🔔 Daily Habit Loop & Bedtime Sleep Shield

- **🌅 Morning Focus Pledge (8:00 AM)**: Daily morning intention alert before scrolling starts.
- **🔥 Evening Victory Digest (9:00 PM)**: Summary celebrating total distractions blocked, minutes saved, and active focus streak.
- **🌙 Bedtime Sleep Shield (11:00 PM – 6:30 AM)**: Automatic overnight feed barrier.
- On Android 13 and later, allow notifications if you want these reminders. Android may delay them.

---

## Build and test

Use JDK 17 and Android SDK 35. Use `gradlew.bat` on Windows.

```sh
./gradlew testGithubDirectReleaseUnitTest testPlayStoreDebugUnitTest
./gradlew testGithubDirectDebugUnitTest -PuiChecks
./gradlew assembleGithubDirectDebug -PpreviewInstall
```

The screen tests write to `app/build/reports/ui`. The last command builds a separate debug package for testing. See [release instructions](RELEASE.md) for public builds.

Reel Narcotics is designed for personal digital wellbeing. All platform names and trademarks belong to their respective owners.
