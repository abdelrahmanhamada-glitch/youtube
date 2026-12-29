# TubeLite — Lightweight YouTube Player for Android 4.2.2 (SM-T111)

This archive contains the **complete Android source project** for **TubeLite**, built specifically for older ARMv7 / 1 GB RAM tablets such as the **Samsung Galaxy Tab 3 Lite (SM-T111)** running **Android 4.2.2 (API 17)**.

> **Important:** This zip contains the **full source code and automated build workflow** — not a pre-compiled `.apk`. Use Option A (no Android Studio or fast PC needed) or Option B below to produce `app-debug.apk`.

---

## Key Features & Android 4.2.2 Fixes

- **TLS 1.2 enabled** via `Tls12SocketFactory` + `OkHttp 3.12.13` (Android 4.2.2 disables TLS 1.2 by default).
- **Built-in localhost HTTP relay (`LocalStreamProxy`)**: streams HTTPS MP4 videos through `127.0.0.1` so Android 4.2.2's native `VideoView` / Stagefright player can play modern HTTPS streams with seeking (`Range` header forwarding).
- **Supports both Invidious and Piped APIs**, with an in-app **Settings** dialog to switch servers anytime if a public instance goes offline or rate-limits.
- **360p MP4 (`itag=18`) preferred** for smooth playback on 1 GB RAM.
- **Zero Google Play Services dependency** and **no heavy thumbnail image loading** to avoid out-of-memory crashes.
- **Optional Legacy SSL compatibility toggle** (OFF by default) in case Android 4.2.2's outdated system certificate store rejects modern root CAs such as Let's Encrypt ISRG Root X1.

---

## Option A: Build the `.apk` Online for Free (No Android Studio Needed)

1. Extract this zip folder (`TubeLite/`).
2. Create a new repository on **GitHub** (e.g., `tubelite-android422`).
3. Upload the **contents** of the `TubeLite/` folder to the root of the repository (make sure `.github/workflows/build-apk.yml` is included).
4. Open the **Actions** tab on GitHub.
5. Select **Build TubeLite APK** and wait ~2–3 minutes (or click **Run workflow**).
6. When the build turns green, click the finished run and download **`TubeLite-Android422-APK`** from **Artifacts**. Unzip it to get `app-debug.apk`.

## Option B: Build Locally in Android Studio

1. Extract `TubeLite/` and open it in Android Studio (**File → Open**).
2. Make sure **JDK 8 or 11**, **Android SDK Platform 28**, and **Build-Tools 30.0.3** are installed in **SDK Manager**.
3. Run **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Installing on Samsung Galaxy Tab 3 Lite (SM-T111)

1. Copy `app-debug.apk` to your tablet (USB cable or SD card).
2. On the tablet, open **Settings → Security** and enable **Unknown sources**.
3. Open **My Files**, tap `app-debug.apk`, and tap **Install**.

---

## First-Time Setup & Troubleshooting

- **Server goes offline or returns HTTP 403/502/503:**
  Tap **Settings** in the top bar and enter a currently active public **Invidious** or **Piped** server URL (check `https://docs.invidious.io/instances/` or `https://piped.video/` for active instances).
- **`SSLHandshakeException` on Android 4.2.2:**
  Android 4.2.2 lacks newer root CA certificates (like ISRG Root X1). Open **Settings** and enable **Legacy SSL compatibility**. Only use this for public video browsing (not logins or sensitive data).
- **Video fetches but fails to play:**
  Tap **Use Local Relay** / **Play Direct** on the error screen, or make sure **Proxy stream via Invidious (`local=true`)** is checked in **Settings**.
