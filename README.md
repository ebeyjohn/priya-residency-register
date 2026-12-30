# VKV's Priya Residency — Room Register Android App

A simple, offline-first **Kotlin + Jetpack Compose + Room SQLite** Android app for managing room registrations across all **4 × 2BHK apartments** (`1A1`, `1A2`, `2A1`, `2A2`, max 5 guests each / 20 total), with **automatic weekly Google Drive backups**.

Website: [vkvspriyaresidency.in](https://vkvspriyaresidency.in/)

## Download & Install APK

Download the ready-to-install Android APK directly from this repository:

- **[Download VKV-Register-v1.1.0-debug.apk](https://github.com/ebeyjohn/priya-residency-register/raw/main/releases/VKV-Register-v1.1.0-debug.apk)** (Android 8.0 / API 26+)
- Browse file: [releases/VKV-Register-v1.1.0-debug.apk](./releases/VKV-Register-v1.1.0-debug.apk)

**How to install / upgrade on your phone:**
1. Open the download link above on your Android phone.
2. Tap the downloaded `.apk` file.
3. If prompted, enable **Install unknown apps** for your browser/file manager.
4. Tap **Install** (or **Update** — upgrading from v1.0.0 keeps all existing room entries via automatic Room migration).

> **Note:** Because this APK is debug-signed, if you later install a release-signed APK, export a JSON backup first or uninstall the debug build before installing the new one.

## Features
- **Local Room SQLite Database** — works 100% offline with instant search & filtering by guest name, phone, room, ID proof, city, vehicle, or booking source.
- **4-Apartment Live Dashboard** — see occupied vs. available status across `1A1`, `1A2`, `2A1`, and `2A2`, plus monthly bookings, guests, amount collected, pending balance, and booking-source breakdown.
- **Quick Guest Registration Form** — unit selector, 1–5 guest stepper, native Material 3 date pickers, stay type (`Daily`, `Weekly`, `Monthly`), booking source (`WhatsApp / Direct`, `Airbnb`, `MakeMyTrip`, `Goibibo`, `Agoda`, `Walk-in`), ID proof (masked on list cards for privacy), **ID proof photo** (camera or gallery, stored privately, EXIF-rotated & compressed), vehicle number, total/advance/balance in `₹`, payment mode, and notes.
- **One-Tap Guest Actions** — View **ID Photo** (pinch-to-zoom fullscreen viewer), Check Out, Mark Paid, Call, and WhatsApp message right from each card.
- **Automatic Weekly Google Drive Backup (`WorkManager`)** — runs every **7 days** automatically (with a Wi-Fi-only toggle), checkpoints the SQLite DB safely (`PRAGMA wal_checkpoint(FULL)`), uploads `.json`, `.csv`, and `.db` snapshots into **`VKV Priya Residency Backups`**, and incrementally backs up new ID proof photos into **`id_proofs/`** (`drive.file` least-privilege scope).
- **Zero-Setup Safety Nets** — Android Auto Backup includes the DB and `id_proofs/` photos by default, local `latest_backup.{json,csv,db}` snapshots are saved on every run, and you can share/export CSV (Google Sheets/Excel), JSON, or raw SQLite `.db` anytime plus restore from a local JSON file.

## Google Drive Weekly Backup Setup

Direct Google Drive upload requires a one-time free OAuth Android client ID in Google Cloud Console:

- **Package name:** `in.vkvspriyaresidency.register`
- **Debug APK SHA-1:** `F5:8A:53:76:F0:C2:EE:F2:84:6A:48:D3:B5:9E:D3:F5:8B:64:FE:BF`

See **[GOOGLE_DRIVE_SETUP.md](./GOOGLE_DRIVE_SETUP.md)** for full step-by-step instructions.

## Build From Source
- Android Studio (or JDK 17/21 + Android SDK 35 + Gradle 8.8)
- Requirements: `minSdk = 26` (Android 8.0), `targetSdk = 35` (Android 15)
- Build debug APK:
  ```bash
  gradle assembleDebug
  # Outputs: app/build/outputs/apk/debug/app-debug.apk
  ```
- Run unit tests:
  ```bash
  gradle testDebugUnitTest
  ```
