# ranjan's blocker

A simple, fully‑offline Android app & focus blocker. Block distracting apps, run a focus mode that blocks everything except what you allow, schedule blocks for set hours, and see your daily screen time — all on‑device. No internet, no accounts, no data collection.

## ⬇️ Download

### **[Download APK for Android](https://github.com/oranjan/app-blocker/raw/main/app-blocker.apk)**

> Requires **Android 8.0+**. It's a sideloaded app, so when you open the file your phone will ask you to allow installs from your browser/files app — that's expected.

## Features

- **Block selected apps** — pick apps to block; opening one shows a full‑screen block screen.
- **Focus mode** — block *everything* except the apps you allow.
- **Schedules** — block apps during set hours on chosen days. Each schedule can **block selected** apps or **block all except** the ones you pick.
- **Screen time** — per‑app usage for today, with a quick link to manage or uninstall an app.
- **PIN lock** — protect your blocks so they can't be switched off on a whim.
- **Always on** — set it up once; it keeps running and comes back after a reboot.
- **Private by design** — no internet permission, no analytics, nothing leaves your phone.

## Setup

On first launch, grant two one‑time permissions from the home screen:

1. **Usage access** — to detect which app is in the foreground.
2. **Display over other apps** — to show the block screen.

That's it — protection then stays on automatically.

### ⚠️ Permission toggle greyed out? ("Restricted setting")

Because the app is **sideloaded** (installed from an APK, not the Play Store), Android 13+ blocks these permissions by default — the toggle appears greyed out and reads *"Controlled by restricted setting"*:

<img src="docs/restricted-setting.png" alt="Greyed-out permission toggle: Controlled by restricted setting" width="300" />

To unlock it:

1. Open **Settings → Apps → ranjan's blocker** (or long‑press the app icon → **App info**).
2. Tap the **⋮ three‑dot menu** in the top‑right → **Allow restricted settings**.
3. Confirm with your PIN / fingerprint if asked.

Now go back and the **Usage access** and **Display over other apps** toggles can be switched on normally. (Doing this once unlocks both.)

## Install (sideload)

1. Open the **[download link](https://github.com/oranjan/app-blocker/raw/main/app-blocker.apk)** on your Android phone.
2. Tap the downloaded file. If prompted, allow your browser/files app to install unknown apps.
3. Install → open → grant the two permissions above.

## Build from source

```bash
git clone https://github.com/oranjan/app-blocker.git
cd app-blocker
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

Requires JDK 17 (e.g. the one bundled with Android Studio) and the Android SDK.

## Tech

Kotlin · Jetpack Compose (Material 3) · DataStore · a foreground service + Usage Stats + a screen overlay for enforcement (no accessibility service). `minSdk 26`, `targetSdk 36`.

## How it works

A lightweight foreground service watches the current foreground app via Usage Access and, when a blocked app comes to the front, covers it with a full‑screen overlay until you leave. No accessibility service is used.

## License

Personal project — use at your own discretion.
