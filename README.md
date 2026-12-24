# JARVIS AI — Native Android Voice Assistant (All Android Phones)

Real native Android application written in **Kotlin + Jetpack Compose** targeting **Android 8.0–15 (`minSdk = 26`, `targetSdk = 35`)** for **all Android smartphones** (Samsung, Xiaomi/Redmi/POCO, Oppo, Realme, Vivo/iQOO, OnePlus, Huawei/Honor, Infinix/Tecno, Google Pixel, Motorola, and more).

## Key Features
1. **Hands-Free Always-On Wake Word (`WakeWordService.kt`)**: Once you grant permissions and enable the background service, you do **not** need to reopen the app each time. Say `"Hey Jarvis"` and JARVIS greets you by name, listens for your follow-up, answers questions, launches apps, and controls music directly in the background. Access stops only when you toggle the service off or uninstall the app.
2. **Floating Holographic Ring Overlay (`JarvisOverlayService.kt`)**: After granting `SYSTEM_ALERT_WINDOW` ("Display over other apps"), a translucent counter-rotating cyan/blue circular ring floats automatically over any screen whenever you say `"Hey Jarvis"`. Tap to dismiss or wait for it to auto-hide after speaking.
3. **Personalized Name, Prompt & Voice Language Switching (`JarvisConversationEngine.kt`)**: Enter your name (e.g., `Kaleem` / `کلیم`, `Ahmed` / `احمد`) and customize JARVIS's speaking prompt in Settings. Say `"جاروس ہم سے اردو میں بات کرو"`, `"जार्विस हमसे हिंदी में बात करो"`, or `"Jarvis speak in English"` to switch active language (`ur-PK`, `hi-IN`, `en-GB`) dynamically by voice and persist it.
4. **Installed App Launching (`AppLauncherManager.kt`)**: Queries Android `PackageManager` (`ACTION_MAIN` / `CATEGORY_LAUNCHER`) to discover every launchable app installed on the device. Matches English, Urdu, Hindi, and Roman Urdu commands such as `"WhatsApp kholo"`, `"Facebook open karo"`, `"Instagram chalao"`, and `"Settings kholo"`.
5. **Real Contacts Provider Search (`ContactSearchManager.kt`)**: Reads the real `ContactsContract.CommonDataKinds.Phone` database after `READ_CONTACTS` permission is granted. Supports multiple phone numbers per contact, nicknames, duplicate names, and fuzzy Urdu / Roman Urdu matching.
6. **Smart Confirmed Calling (`SmartCallManager.kt`)**: Never auto-dials an ambiguous contact. Opens `MainActivity` safely for disambiguation and explicit confirmation, guards against accidental repeated calls within 5 seconds, and falls back to `ACTION_DIAL` if `CALL_PHONE` is not granted.
7. **Holographic UI (`JarvisOrbVisualizer.kt`)**: Multi-ring counter-rotating blue and cyan circular interface with orbital particles, pulsing core, live speaking audio waveform, and exact state indicators (`LISTENING...`, `PROCESSING...`, `SPEAKING...`, `SLEEPING...`).
8. **Music & Playlist Voice Control (`MusicControlManager.kt`)**: Supports YouTube Music, Spotify, and YouTube via `MEDIA_PLAY_FROM_SEARCH` and standard media key transport controls (`play`, `pause`, `resume`, `next`, `previous`) in English, Urdu, and Roman Urdu.
9. **Neural & Local Multi-Language Voice (`TextToSpeechManager.kt`)**: Supports authentic **Pakistani Urdu (`ur-PK`)**, **Hindi (`hi-IN`)**, and **British English (`en-GB`)**. Can stream deep male AI voices (`Charon`, `Fenrir`, `Puck`) from your hosted `/api/jarvis-tts` endpoint (no API keys stored in the APK) with instant fallback to on-device Android TTS. Does not clone copyrighted movie actor voices.
10. **Universal OEM Autostart Helper (`DeviceCompatibilityHelper.kt`)**: Detects your phone brand automatically and opens the exact OEM Autostart / Battery settings guidance inside the app.

## How to Build & Install on Any Android Phone (Android 8.0–15)

### 1. Open in Android Studio
- Download and extract this project zip.
- Open **Android Studio Ladybug (2024.2+)** or newer.
- Choose **Open** and select the extracted folder containing `settings.gradle.kts`.
- Wait for Gradle Sync to complete (requires JDK 17).

### 2. Enable USB Debugging on Your Phone
- Open **Settings → About phone → tap Build number 7 times** (on Xiaomi/Redmi tap **MIUI/HyperOS version**).
- Go to **Developer options → enable USB debugging**.
- Connect via USB and accept the RSA debugging prompt.

### 3. Build & Run
- Select your Android phone in the Android Studio device dropdown.
- Click **Run (Shift+F10)** to install the debug APK.
- Or build via terminal:
  ```bash
  ./gradlew assembleDebug
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```

### 4. One-Time Setup on Your Phone
1. Open **JARVIS AI → Settings**.
2. Enter **Your Name** (e.g., `Kaleem` or `کلیم`) and optionally adjust the **JARVIS Speaking Prompt**.
3. Tap **Grant Core Permissions** (Microphone, Contacts, Notifications).
4. Optional: Grant **CALL_PHONE** for direct calling, and paste your hosted `/api/jarvis-chat` URL for full online AI dialogue.
5. Tap **Set Battery to Unrestricted** and follow the **Background Setup** steps for your phone brand (Samsung, Xiaomi/Redmi/POCO, Oppo, Realme, Vivo, OnePlus, Huawei, Infinix/Tecno, Pixel).
6. Toggle **Hey Jarvis background service** and **Hands-free background replies** ON. After this one-time setup, you do not need to reopen the app.

## OEM Background / Autostart Settings
- **Xiaomi / Redmi / POCO**: Security → Autostart → Enable JARVIS AI; Battery saver → **No restrictions**; lock JARVIS in Recents.
- **Samsung**: Settings → Apps → JARVIS AI → Battery → **Unrestricted**; remove from Sleeping / Deep sleeping apps.
- **Oppo / Realme / OnePlus**: App Management → JARVIS AI → Battery usage → Enable **Allow background activity** & **Auto-launch**.
- **Vivo / iQOO**: Settings → Apps → JARVIS AI → Battery → **High background power consumption** + enable **Autostart**.
- **Huawei / Honor**: Settings → Battery → App launch → disable **Manage automatically**, enable **Auto-launch** & **Run in background**.
- **Infinix / Tecno / itel**: Phone Master → Auto-start Management → Enable JARVIS AI; exclude from Power Marathon.
- **Google Pixel / Motorola / Stock Android**: App Info → Battery → **Unrestricted**.

## Android Platform Limits (Be Honest)
- **Privacy indicator**: Android 12+ always displays a green microphone dot and persistent notification while background listening is active.
- **Access lifecycle**: Continuous listening stays active until you turn off the switch, revoke Microphone permission, force-stop, or uninstall the app.
- **Reboot recovery**: Android 14+ blocks auto-launching microphone foreground services directly from `BOOT_COMPLETED`. `BootCompletedReceiver.kt` posts a one-tap notification to resume listening safely.
- **Offline vs Live AI**: Offline bilingual conversation works immediately without internet or API keys. For unrestricted open-ended Gemini answers from the phone, deploy this web app and enter its `/api/jarvis-chat` URL in Android Settings.
