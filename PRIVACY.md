# Pillbox Privacy Statement

_Last updated: 2026_

Pillbox is a local-first medication reminder and family medication management app. This statement is stored inside the app (Settings → Privacy & data) and works offline.

## Short version

- Pillbox does **not** have the Android `INTERNET` permission.
- There is **no account**, no cloud sync, no analytics, no advertising and no tracking SDK.
- Profiles, medicines, schedules, doses, stock records and history stay in a private database on your phone.
- Files leave the phone only when **you** save or share a backup or PDF report.

## What is stored on the device

- Profile names, optional profile photos (demo profiles), optional hashed PINs.
- Medications, schedules, prescribed doses, instructions, start/end dates.
- Scheduled dose occurrences and dose events (taken on time, taken late, skipped, missed, snoozed, corrected).
- Inventory balances and inventory transactions (starting stock, dose taken, dose returned, stock added, corrected, discarded).
- Reminder settings and app preferences (theme, text size, simplified layout, language, demo mode, last backup time).

## What is not collected

No name, email, phone number, contacts, location, advertising identifier, crash analytics or usage telemetry is collected. Nothing is transmitted to the developer or any third party.

## Permissions

- **Notifications** — to show medication reminders (requested on Android 13+ when reminders are being configured or a health issue is shown).
- **Exact alarms** — optional special access for precise reminder timing. If not granted, Pillbox falls back to Android's inexact alarm API and explains this in Reminder health.
- **Boot completed** — to restore scheduled reminders after a restart.
- **Vibrate** — optional reminder vibration.

Backups and PDF reports are written through Android's Storage Access Framework document picker, so no storage permission is needed.

## Protection

- The database lives in Android's app-private storage, protected by the device lock screen and the OS app sandbox.
- Profile PINs are stored as salted PBKDF2-HMAC-SHA256 hashes. They deter casual profile switching on a shared device; they do **not** encrypt the database. Someone with access to an unlocked phone or a rooted device may be able to read app data.
- Backup files are encrypted with AES-256-GCM using a 256-bit key derived from your passphrase with PBKDF2-HMAC-SHA256 (120,000 iterations, random salt and IV). Pillbox does not store your passphrase and cannot recover it.
- PDF reports are **not** encrypted by Pillbox. Store or share them carefully; they contain medication details.

## Your choices

- Edit or archive profiles and medicines; pause/resume treatments.
- Correct historical dose records (stock is adjusted automatically).
- Create encrypted backups and restore them explicitly.
- Generate doctor-ready PDFs locally and save them wherever you choose.
- Erase all app data from Settings → Privacy & data. This deletes the local database and preferences; files you already exported remain in your Files app.

## Medical disclaimer

Pillbox is a medication reminder tool, not a medical device and not a substitute for professional medical advice. Always follow the instructions from your prescriber or pharmacist. Pillbox does not provide diagnosis, dosage recommendations or drug interaction checks.
