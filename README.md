# Plus Key

Remap the physical **Plus Key** on your **OnePlus 15 (ColorOS 17 / ColorOS 16)** beyond stock OnePlus options — with **no root**, **no Accessibility Service**, and **zero internet permissions**.

## Features

Out of the box, Plus Key comes pre-configured with three intuitive gestures (all customizable in one tap):

| Gesture | Default Action | Notes |
| --- | --- | --- |
| **Single Press** | **Google Assistant** | Opens Google Assistant / Gemini via `ACTION_VOICE_COMMAND` with automatic fallbacks |
| **Double Press** | **Antigravity** | Launches `com.google.android.apps.antigravity` (or any installed app you pick) |
| **Long Press** | **Toggle Flashlight** | Turns the rear camera torch on/off immediately on hold (even with screen off) |

### Additional Highlights
- **Simple Guided Setup:** Built-in 5-step checklist that opens each Android/ColorOS setting directly and ticks off automatically.
- **No Accessibility Service:** Banking apps and Google Wallet stay completely happy.
- **Zero Network Permissions:** No `INTERNET` permission, no analytics, no accounts — everything stays 100% on your device.
- **Spoofing Protection:** Reads ColorOS hardware key events from system logs (`logcat -v uid`) and verifies `uid 1000` (`system`) so third-party apps cannot forge button presses.
- **Quick Settings Tile:** One-tap tile to pause, resume, or quickly re-arm after a phone reboot.
- **Live Key Detector:** Built-in diagnostic capture tool in **Settings & Diagnostics** in case a future ColorOS update changes the key code or scan code.
- **Extensible Architecture:** Clean separation of gestures, actions, and the key engine makes adding new gestures and actions straightforward.

---

## Download & Install

1. Go to the [**Releases**](../../releases) page (or the latest run in **Actions → Build & Test**) and download `plus-key-vX.Y.Z-release.apk`.
2. Install the APK on your OnePlus 15 (allow your browser or file manager to install unknown apps if prompted).
3. Open **Plus Key** and follow the in-app **Quick Setup** checklist (see detailed walkthrough in [`docs/SETUP_COLOROS17.md`](docs/SETUP_COLOROS17.md)).

---

## Quick One-Time Setup (OnePlus 15 · ColorOS 17)

1. **Disable the stock Plus Key action:** Open **Settings → Plus Key** and set it to **Do nothing** (so stock Mind Space or another action doesn't trigger alongside Plus Key).
2. **Allow Notifications:** Tap **Allow** in Plus Key so the silent foreground listener stays alive.
3. **Allow Display Over Other Apps:** Tap **Enable** so Plus Key can launch Google Assistant and Antigravity from the background.
4. **Set Battery to Unrestricted:** Tap **Allow** (and optionally lock Plus Key in Recents on ColorOS) so the OS does not kill the listener.
5. **Grant `READ_LOGS` once via ADB:**
   ```bash
   adb shell pm grant com.pluskey.app android.permission.READ_LOGS
   ```
   > **ColorOS 16/17 note:** If `pm grant` fails with a security/permission error, enable **Developer options → Disable permission monitoring** (sometimes labeled **Disable system optimisation** in English) before running the command. The grant persists across reboots and same-key updates.
6. Tap **Start** in Plus Key and press **Allow** on Android's one-time log access confirmation dialog.

> **Note about reboots (Android 13–17):** Android requires foreground one-time confirmation whenever an app starts reading system logs. After restarting your phone, simply tap the **"Resume Plus Key"** notification or the **Plus Key** Quick Settings tile.

---

## Configuring Actions

- Tap any gesture card (**Single Press**, **Double Press**, **Long Press**) to choose:
  - **Google Assistant**
  - **Antigravity** (one-tap preset)
  - **Toggle Flashlight**
  - **Launch Another App…** (searchable picker of all installed apps)
  - **Do Nothing**
- Tap the **Play** button on any card to test the action immediately without pressing the hardware key.
- Open **Settings & Diagnostics** (gear icon) to tune the double-press window (`180–600 ms`), long-press duration (`280–1000 ms`), haptic feedback, or run the **Live Key Capture** tool.

---

## Building From Source

### Prerequisites
- JDK 17+
- Android SDK Platform 35 (`ANDROID_HOME` configured)

### Commands
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease
```

---

## GitHub Actions & Release Signing

This repository includes two workflows:
- [`.github/workflows/build.yml`](.github/workflows/build.yml): Runs unit tests and builds a signed, installable release APK artifact on every push and pull request.
- [`.github/workflows/release.yml`](.github/workflows/release.yml): Triggered when pushing a version tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`) or manually via **Actions → Release APK → Run workflow**. Publishes a GitHub Release with `plus-key-vX.Y.Z-release.apk` and `SHA256SUMS.txt`.

### Persistent Release Keystore (Recommended)

By default, if signing secrets are not set, the workflows generate a temporary signing key so you always get a directly installable APK. To upgrade seamlessly across future releases **without uninstalling first** (and without re-running the ADB `READ_LOGS` grant), generate your own keystore once and add four GitHub Actions secrets (**Settings → Secrets and variables → Actions**):

```bash
keytool -genkeypair -v \
  -keystore plus-key-release.jks \
  -storetype PKCS12 \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias pluskey

base64 -w 0 plus-key-release.jks
```

| Secret Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` file content |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias (e.g., `pluskey`) |
| `KEY_PASSWORD` | Key password |

---

## Documentation
- [ColorOS 17 / OnePlus 15 Setup & Troubleshooting](docs/SETUP_COLOROS17.md)
- [Architecture & Adding New Actions](docs/ARCHITECTURE.md)

## License
MIT — see [`LICENSE`](LICENSE).
