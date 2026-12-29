# Zarb-AI for Windows (Companion PC App)

**Zarb-AI — The Better Version Of Lunar** is a standalone Kotlin + Compose Multiplatform desktop app designed to be built straight from GitHub Actions or locally on Windows 10/11.

## Highlights
- **Runs side-by-side with Lunar**: Uses its own unique Windows package identity (`Zarb-AI`), installer UUID, window title, and isolated preferences storage (`com/muffinbytes/zarbai/*`), so you can keep **both Lunar and Zarb-AI open at the same time**.
- **macOS-style Window Controls**: Undecorated draggable title bar with **Red (Exit)**, **Dark Orange (Minimize)**, and **Green (Close/Toggle)** buttons in the top-left corner.
- **Dark-white Frosted Winter Theme**: Matching falling snowfall & ice aesthetic, MAKI V2 flagship mode, and optional Windows device controls (volume, media, brightness, lock, app launcher).

## Build on GitHub (Recommended)
1. Push this repository to GitHub.
2. Open the **Actions** tab and run **Build Zarb-AI (APK & Windows EXE)**.
3. Download **`ZarbAI-Windows-Setup.exe`** (or grab it from the auto-published GitHub Release).

## Build Locally on Windows
Requires JDK 21 and WiX Toolset v3.11+ (for `.exe`/`.msi` installers).
```powershell
cd desktop-windows
gradle run         # run immediately in dev mode
gradle packageExe  # build standalone Zarb-AI installer (.exe)
gradle packageMsi  # build MSI installer
```

## Side-by-Side With Lunar on Android
If you want to install **Zarb-AI** alongside an older **Lunar** APK on the same Android phone:
1. In your GitHub fork, register a second Android app package (e.g., `com.muffinbytes.zarbai`) in Firebase Console.
2. Put that `google-services.json` in your `GOOGLE_SERVICES_JSON` GitHub secret and set `applicationId = "com.muffinbytes.zarbai"` in `app/build.gradle.kts`.
3. Push to GitHub to build a separate APK that installs right next to Lunar.
