# Google Drive Weekly Backup Setup Guide

The **VKV Register** app works **100% offline immediately** using a local Room SQLite database, and includes:
- **Android Auto Backup** enabled automatically in `AndroidManifest.xml` (backs up the database to the phone's Google account without any setup).
- **Manual Export / Share** (CSV for Google Sheets/Excel, JSON restore bundle, and raw `.db` SQLite snapshot) that works with zero setup.
- **Direct Weekly Google Drive Sync** (`WorkManager` runs every **7 days** and uploads `.json`, `.csv`, and `.db` into a folder called **`VKV Priya Residency Backups`** using the minimal `drive.file` scope).

## One-time setup to enable Direct Google Drive Sign-In
To let the app sign in with Google and upload directly into your Google Drive folder:

1. Open [Google Cloud Console](https://console.cloud.google.com/) and create a free project (e.g., `VKV Priya Residency`).
2. Go to **APIs & Services → Library**, search for **Google Drive API**, and click **Enable**.
3. Go to **APIs & Services → OAuth consent screen**:
   - Choose **External** (or Internal if using Workspace), fill in app name **`VKV Register`** and your email.
   - Under **Scopes**, add `https://www.googleapis.com/auth/drive.file` (non-sensitive scope — app can only access backup files it creates!).
   - Under **Test users**, add the Gmail address you'll use on the phone (e.g., the host's Gmail).
4. Go to **APIs & Services → Credentials → Create Credentials → OAuth client ID**:
   - Application type: **Android**
   - Package name: **`in.vkvspriyaresidency.register`**
   - SHA-1 certificate fingerprint: run this in terminal or Android Studio (`signingReport`):
     ```bash
     # For debug APK signed on your machine:
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
     *(If you create a release keystore later, also add that release SHA-1 as a second Android OAuth client ID.)*
5. Open **VKV Register → Backup tab → Connect Google Account**, select your Gmail, and approve **Google Drive** file access.
6. Done! The app will automatically upload a fresh `.json`, `.csv`, and `.db` snapshot **every 7 days** (and whenever you tap **Back Up Now**).
