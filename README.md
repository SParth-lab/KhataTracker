# Khata Tracker – Android App

Embroidery job work & salary tracker. Works fully offline. All records are saved
on the phone (WebView localStorage) and stay after closing the app.

The whole app is `app/src/main/assets/index.html` – the same file also works in any
mobile browser.

## Option A – Build the APK online with GitHub (no software to install)

1. Create a free account at https://github.com and click **New repository**
   (name it `KhataTracker`, keep it Private if you like).
2. On the new repo page click **uploading an existing file** and drag in **all files
   and folders from this zip** (including the hidden `.github` folder – on a PC,
   enable "show hidden files"). Click **Commit changes**.
3. Open the **Actions** tab → "Build Khata Tracker APK" runs automatically
   (about 3–5 minutes). If it doesn't start, click **Run workflow**.
4. When it shows a green ✓, open the run and download **KhataTracker-APK**
   at the bottom. Unzip it → `KhataTracker.apk`.

## Option B – Android Studio (PC / Mac)

1. Install Android Studio, then **File → Open** this folder.
2. Wait for Gradle sync, then open the Gradle panel and run **app → Tasks → build → assembleRelease**.
3. APK is at `app/build/outputs/apk/release/app-release.apk`.

## Installing on the phone

1. Copy the APK to the phone (WhatsApp to yourself, Google Drive, USB…).
2. Tap it → allow **Install unknown apps** for that app when Android asks → Install.
3. Play Protect may say "unknown developer" – tap **More details → Install anyway**.

## Your data

* Saved inside the app on the phone; works without internet.
* PDF, CSV and Backup files are saved to **Downloads/KhataTracker**, with a
  **Share** button to send them on WhatsApp/Gmail.
* Uninstalling the app or "Clear data" deletes records – use **Backup** regularly.
* Moving from the browser version: open it in Chrome → Backup → then in the app
  → Backup tab → Restore and pick that file.
* To update the app later, install the new APK over the old one – data is kept
  (the project includes its own signing key `app/khata-release.jks`, so keep that file).
