# OnePlus 15 (ColorOS 17) Setup & Troubleshooting Guide

This guide walks through the one-time setup required on OnePlus 15 devices running ColorOS 17 (or ColorOS 16 / OxygenOS 15–17).

## Why Does Plus Key Use `READ_LOGS`?

ColorOS intercepts the physical Plus Key inside `PhoneWindowManagerExtImpl` before standard Android `AccessibilityService` key hooks ever see it. However, the ColorOS system process (`uid 1000`) writes every hardware key transition (`ACTION_DOWN` and `ACTION_UP`, `KEYCODE_ACTION_BUTTON_CLICK`, `scanCode=735`) to the Android system log.

Reading this stream via `READ_LOGS`:
- Requires **no root** and **no always-on Wi-Fi/Shizuku**.
- Avoids Android's `AccessibilityService` API, so banking apps and Google Wallet are never affected.
- Uses minimal battery and zero wake locks.

---

## Step-by-Step Setup

### 1. Disable the Stock Plus Key Action
1. Open **Settings → Plus Key** (or **Settings → Accessibility & convenience → Plus Key**).
2. Set the Plus Key action to **Do nothing** (or **None**).
3. In Plus Key, check off step 1.

### 2. Allow Restricted Settings (if permissions appear greyed out)
Because Plus Key is sideloaded from GitHub Releases rather than installed from Google Play, Android 13+ may initially restrict special permissions:
1. Open **Settings → Apps → App management → Plus Key**.
2. Tap the **⋮** menu in the top-right corner and choose **Allow restricted settings**.

### 3. Enable Notifications, Overlay & Unrestricted Battery
Inside the Plus Key app's **Quick Setup** checklist:
- Tap **Allow** on **Notifications** (keeps the silent foreground service active).
- Tap **Enable** on **Display Over Other Apps** (allows opening Google Assistant and Antigravity when Plus Key is in the background).
- Tap **Allow** on **Unrestricted Battery**.
- *Recommended on ColorOS:* In **App info → Battery usage**, enable **Allow background activity** and **Allow auto-launch**, and lock Plus Key in your Recent Apps view.

### 4. Grant `READ_LOGS` Once via ADB
1. Enable **Developer options**: **Settings → About device → Version → tap Build number 7 times**.
2. Open **Settings → System & updates → Developer options**:
   - Turn on **USB debugging** (or **Wireless debugging**).
   - Scroll to the bottom and turn on **Disable permission monitoring** (on some ColorOS builds this appears only when the system language is English, or is named **Disable system optimisation**).
3. Connect your phone to your computer (or use a local wireless ADB tool) and run:
   ```bash
   adb shell pm grant com.pluskey.app android.permission.READ_LOGS
   ```
4. You may turn USB debugging and Disable permission monitoring back off afterward — the `READ_LOGS` grant remains active across reboots and same-key updates.

### 5. Start Listening
1. Return to **Plus Key** and tap **Check Again** (step 5 turns green).
2. Tap **Start**.
3. When Android shows *"Allow Plus Key to access device logs?"*, tap **Allow**.
4. Test your Plus Key:
   - **1 tap** → Google Assistant
   - **2 taps** → Antigravity
   - **Hold (~0.45 s)** → Toggle Flashlight

---

## Troubleshooting

### `adb shell pm grant` fails with `GRANT_RUNTIME_PERMISSIONS` or `SecurityException`
Enable **Developer options → Disable permission monitoring** on ColorOS, then run the `adb shell pm grant` command again.

### Pressing the Plus Key does nothing
1. Make sure the status card at the top of Plus Key says **Active & Listening** (green dot).
2. Open **Settings & Diagnostics → Live Key Capture**, tap **Capture**, and press your Plus Key 2–3 times.
3. If your ColorOS 17 build uses a different key name or scan code, tap the detected line to apply it immediately.

### Assistant or Antigravity does not open when the app is in the background
Verify **Display Over Other Apps** is turned ON for Plus Key. Android blocks background services from launching activities without this permission.

### Antigravity says "Not installed yet"
By default, Double Press points to `com.google.android.apps.antigravity`. If your Antigravity installation uses a different package name (or you want to launch another app), tap the **Double Press** card → **Launch Another App…** and pick it from the searchable list.

### Listener stops after a phone reboot
Android 13–17 requires foreground user approval to attach to `logcat` after each reboot. Tap the **"Resume Plus Key"** notification or add the **Plus Key** Quick Settings tile for one-tap re-arming.
