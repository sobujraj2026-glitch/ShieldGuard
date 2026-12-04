# ShieldGuard (v0.1.0)

On-device Android DNS tracker, ad, and scam/phishing blocker built with Kotlin & Jetpack Compose.

## Features in v0.1.0
- Local on-device DNS filtering (`VpnService`, no remote servers, routes only DNS traffic).
- AMOLED dark Material 3 UI (`Overview`, `Apps`, `Settings`).
- Pre-paused Bangladeshi MFS apps (`bKash`, `Nagad`, `Rocket`) + **Pause 10 min** auto-resume button.
- Built-in starter blocklist (Google Firebase/Analytics, Meta Pixel, AppsFlyer, Unity Ads, Microsoft telemetry, fake bKash/Nagad phishing heuristics).
- Friendly pre-permission explanation dialog ("On-Device Privacy Shield" instead of scary VPN wording).
- Automatic cloud APK build via GitHub Actions (`.github/workflows/build.yml`).

## How to Build APK on GitHub (No Android Studio Needed)
1. Create a new repository on GitHub (e.g. `ShieldGuard`).
2. Extract this ZIP and upload all files (including `.github/workflows/build.yml`) to the repository root.
3. Open the **Actions** tab on GitHub — the workflow **Build ShieldGuard APK** will run automatically.
4. Once green, open the workflow run and download **`shieldguard-v0.1.0-debug-apk`** under **Artifacts**.
5. Unzip and install `app-debug.apk` on your Android 10+ phone.
