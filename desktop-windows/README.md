# Mii AI for Windows (Companion PC App)

**Mii AI — The Next Disgrace to the Earth but Smart Enough to Know Who You Are** is a standalone Kotlin + Compose Multiplatform desktop app built automatically alongside the Android APK in GitHub Actions.

## Highlights
- **Runs side-by-side with LUNAR**: Uses its own unique Windows package identity (`MiiAI`), installer UUID, window title, and isolated preferences storage (`com/muffinbytes/miiai/*`), so you can keep **both LUNAR and Mii AI open at the same time**.
- **macOS-style Window Controls**: Undecorated draggable title bar with **Red (Exit)**, **Dark Orange (Minimize)**, and **Green (Maximize/Restore)** buttons in the top-left corner.
- **MAKI V2 & Windows Controls**: Direct PC controls for volume, media, brightness, lock, settings, and approved apps.

## Build on GitHub (Both Downloads in One Go)
1. Push this repository to GitHub.
2. Open the **Actions** tab and run **Build Mii AI (APK & Windows EXE)**.
3. Download both **`MiiAI-Finished.apk`** (Android) and **`MiiAI-Windows-Setup.exe`** (Windows) from the auto-published GitHub Release or from Actions artifacts.

## Build Locally on Windows
Requires JDK 21 and WiX Toolset v3.11+ (for `.exe`/`.msi` installers).
```powershell
cd desktop-windows
gradle run         # run immediately in dev mode
gradle packageExe  # build standalone Mii AI installer (.exe)
gradle packageMsi  # build MSI installer
```
