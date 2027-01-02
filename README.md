# VKV's Priya Residency — Room Register Android App

A simple, offline-first **Kotlin + Jetpack Compose + Room SQLite** Android app for managing room registrations across all **4 × 2BHK apartments** (`1A1`, `1A2`, `2A1`, `2A2`, max 5 guests each / 20 total), with **guest ID proof photos** and **simple zero-setup complete `.zip` backups** (entries + all ID photos together).

Website: [vkvspriyaresidency.in](https://vkvspriyaresidency.in/)

## Download & Install APK

Download the ready-to-install Android APK directly from this repository:

- **[Download VKV-Register-v1.6.0-debug.apk](https://github.com/ebeyjohn/priya-residency-register/raw/main/releases/VKV-Register-v1.6.0-debug.apk)** (Android 8.0 / API 26+)
- Browse file: [releases/VKV-Register-v1.6.0-debug.apk](./releases/VKV-Register-v1.6.0-debug.apk)

**How to install / upgrade on your phone:**
1. Open the download link above on your Android phone.
2. Tap the downloaded `.apk` file.
3. If prompted, enable **Install unknown apps** for your browser/file manager.
4. Tap **Install** (or **Update** — upgrading from v1.0.0–v1.5.0 keeps all existing room entries and ID photos).

> **Note:** Because this APK is debug-signed, if you later install a release-signed APK, share a `.zip` backup first or uninstall the debug build before installing the new one.

## Features
- **Local Room SQLite Database** — works 100% offline with instant search, status chips, **Month filter** (`All Months` or any recorded month), and **Sort** (`Newest Date`, `Oldest Date`, `Recently Added`, `Name A–Z`, `Amount High–Low`).
- **Apartment-Wise Bookings (2nd Tab: `Rooms`)** — tap any apartment card (`1A1`, `1A2`, `2A1`, `2A2`) to view **all bookings for that apartment**, complete with unit KPIs, sort & month filter, unit PDF export, and every guest action.
- **Quick Guest Registration Form** — unit selector, 1–5 guest stepper, native Material 3 date pickers, stay type (`Daily`, `Weekly`, `Monthly`), booking source (`WhatsApp / Direct`, `Airbnb`, `MakeMyTrip`, `Goibibo`, `Agoda`, `Walk-in`), ID proof (masked on list cards for privacy), **ID proof photo** (camera or gallery, stored privately, EXIF-rotated & compressed), vehicle number, total/advance/balance in `₹`, payment mode, and notes.
- **Customer Invoice Matching Your Template (`Print Bill`)** — tap **`Print Bill`** on any guest card (on either **Register** or **Rooms**) to optionally add a company/note subtitle or PO number, then **Print** or **Share PDF**. Generates an A4 invoice matching your **`#INVxxxx`** template with `#F1F1F1` table header, `RsX,XXX.XX` currency, **`Total in words`** (Indian Rupees), HDFC bank **`Payment Info`**, **`Terms & Conditions`**, and your circular **VKV's Priya Residency Kizhakkambalam** stamp watermark.
- **Printable PDF Exports (Fast for Large Registers)** —
  - **Full Register PDF** (from the **Register** header, **Apartment** view, or **Backup** tab): branded A4 report with summary KPIs, paginated table (repeats headers on every page), totals strip, and an optional **2×2 Guest ID Proof Photo Appendix** (toggle **Include ID photos in PDF** off for instant table-only exports on large datasets).
  - **Single-Guest Registration Slip PDF** (tap **`PDF Slip`** on any guest card): 1-page printable A4 check-in slip with full details, payment summary, embedded **ID proof photo**, and Guest/Host signature lines.
- **One-Tap Guest Actions** — **Print Bill**, View **ID Photo** (pinch-to-zoom fullscreen viewer), Export **PDF Slip**, Check Out, Mark Paid, Call, and WhatsApp message right from each card.
- **Safe Data Protection** — no **Clear All** wipe button on the Backup screen, preventing accidental loss of guest records.

## Simple Backup (Entries + All ID Proof Photos — Zero Setup!)

No Google Cloud Console, no API keys, and no OAuth setup required. Every backup is a **single `.zip` file** containing:
- `register_data.json` (all guest registration entries)
- `register_table.csv` (Excel / Google Sheets summary)
- `priya_residency_register.db` (raw SQLite database snapshot)
- `id_proofs/*.jpg` (**every attached guest ID proof photo**)

**3 easy ways to back up & restore:**
1. **Share Backup to Any Cloud / App** — one tap creates the `.zip` and opens Android's Share Sheet so you can send it straight to **Telegram Saved Messages, WhatsApp (self-chat), OneDrive, Dropbox, Nextcloud, Email, or Google Drive**.
2. **Automatic Weekly Backup Folder** — pick any folder once (**OneDrive, Dropbox, Nextcloud, pCloud, SD card, or phone storage**). Every **7 days**, the app automatically saves a fresh `.zip` with all entries and ID proof photos into that folder.
3. **One-Tap Restore (`.zip` or `.json`)** — pick any saved `.zip` backup to restore **both all room entries and every ID proof photo** back into the app. (Legacy `.json` backups also still work.)

Android Auto Backup (including the database and `id_proofs/`) is also enabled automatically.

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
