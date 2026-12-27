# Pillbox

**Your daily medication companion.** A native Android app (Kotlin + Jetpack Compose) for medication reminders and shared-device family medication management. It is free, ad-free, account-free and strictly offline.

The visual language follows the ten-panel Pillbox mock-up (emerald + mint calm palette, rounded cards, dark full-screen reminder, custom capsule artwork), extended with the accessibility, reliability and family features from the product blueprint.

---

## What is implemented

### Daily dashboard (Today)
- Profile selector chip in the reference position. In the demo environment the Today screen mirrors the mock-up: no week strip or extra header icons, two schedule rows, and a compact Hadi sample profile. In real data the chip is joined by a reminder-health indicator dot, weekly date strip and grouped timeline; an amber **Reminders need attention** card appears whenever notifications, the reminder channel, the global reminder switch or exact-alarm access needs action, and opens Reminder health.
- Selected-date heading, weekly date strip (previous/next week, today shortcut, dose dots, TalkBack descriptions).
- Progress ring with **taken / remaining / overdue** counts derived from real scheduled occurrences.
- Next-dose card (or "all doses taken" state) that opens the dark reminder / confirmation screen.
- Overdue section that stays visible until overdue doses are resolved or acknowledged.
- Chronological timeline grouped into **Morning, Afternoon, Evening, Night**, each dose showing medicine, strength, prescribed dose, time, instruction and status.
- One-tap **Take** with haptic feedback, a confirmation snackbar and **Undo** inside the configurable undo window. Overflow menu offers confirmation view, **Snooze…** (5 / 10 / 15 / 30 / custom minutes) and **Skip…** (optional reason). Skipped and missed doses never reduce stock.
- **As-needed (PRN)** medicines appear in a separate section with **Log dose** and no fabricated recurring alarms.
- Calm amber low-stock cue linking to Inventory when a tracked medicine reaches its threshold.

### Medicines
- Search (name/brand), sorting (name, lowest stock first, newest), profile pill and filters **All / Active / Paused / Archived** with live counts.
- Each card shows medicine illustration, strength, prescribed dose, schedule summary, status and remaining stock (low stock in amber).
- Prominent **+** action opens the six-step add flow.

### Add / Edit medication — progressive six-step wizard
1. **Medicine** — name, optional brand, all 12 forms (tablet, capsule, half tablet, syrup, suspension, oral/eye/ear drops, injection, inhaler, topical, other) in a horizontally scrollable chip row matching the mock-up style, optional strength + unit dropdown.
2. **Dose** — prescribed dose clearly separated from strength (supports 0.5 tablet and ml quantities) with an explanation of how stock is deducted.
3. **Food** — optional user-entered instruction: no preference, before food, with food, after food or custom. Never inferred.
4. **Schedule** — every day, selected weekdays (with weekday chips), every X hours, every X days, treatment cycles (days on/off), user-entered tapering schedules, as-needed, start date, end date or ongoing, and individual times with a Material 3 time picker. Overlapping/duplicate times are de-duplicated and ambiguous input gets plain-language validation.
5. **Inventory (optional)** — starting quantity, low-stock threshold, refill tracking. Existing stock is preserved on edit; quantity changes go through inventory transactions.
6. **Review** — human-readable summary before saving.

Saving a change rebuilds only unresolved **future** occurrences. Past and resolved records keep their historical snapshots and are never rewritten.

### Medicine details & schedule management
- Mock-up hero + status pill + summary card (Schedule, Instruction, Stock with days remaining).
- Pause/Resume, Edit, More menu, Archive/Restore, Edit schedule.
- Prescribed dose, form, strength, next dose, start/end dates.
- Inventory card with Add stock / Correct / Discard (each writes a transaction) and a **Recent stock movements** refill history.
- As-needed medicines have **Log an as-needed dose now**.
- Recent history with corrected/taken/missed/skipped tags and link to full History.
- Standalone **Schedule** screen (radio list, time rows with − / +, date pickers, Save) matching the mock-up panel.

### Inventory & refills
- Dedicated view with current quantity, unit, low-stock threshold, estimated days remaining based on **future scheduled doses** (supports fractional doses and multiple daily doses), low-stock banner, and Add stock / Correct / Discard.
- Only confirmed intake deducts stock. Undo and corrections restore stock through matching transactions.

### Family profiles
- Separate medicines, schedules, occurrences, history, inventory, reports and settings per profile.
- Add member, edit member, archive profile (records retained; at least one profile must remain), switch profile, optional 4-digit PIN (PBKDF2 hash; required when switching and on app restart). While a protected profile is locked, the PIN screen replaces the app content entirely so medication details are not shown before unlocking.
- Active profile is shown on Today, Medicines, History and profile pages.

### History
- **Calendar** — real month grid with taken / missed-or-skipped / today cues (with legend and TalkBack labels), daily summary for the selected date and monthly adherence card.
- **Timeline** — audit trail of every recorded event (taken, skipped, missed, snoozed, corrected) with timestamps, notes and an explicit **Correct** action that adjusts stock and leaves a correction entry.
- **Summary** — 7 / 30 / 90-day adherence with separate **taken on time, taken late, skipped, missed** counts and a plain explanation of the formula. Pending, snoozed and as-needed doses are excluded from the denominator.

### Doctor-ready PDF report
- Native preview of patient/profile, period, adherence summary, medicines, schedule, instructions, stock and full event list.
- Local PDF generation with Android `PdfDocument` (multi-page, text wrapping, page numbers) and saving through the Storage Access Framework. No library, no network, no storage permission.
- Includes taken/late/skipped/missed counts, adherence calculation and optional inventory summary.

### Reminder engine & Reminder health
- `AlarmManager` reminders with one deterministic `PendingIntent` per occurrence (stable occurrence key), so repeated reconciliation replaces the same alarm and never duplicates it.
- Uses `setExactAndAllowWhileIdle` when exact-alarm access is granted; otherwise falls back to `setAndAllowWhileIdle` and says so in Reminder health.
- Notifications with **Taken / Snooze N min / Skip** actions, private lock-screen visibility, the profile name for cross-profile reminders and a high-importance channel. Tapping opens the dark reminder screen for that dose; if it belongs to another family member the screen shows a **For <name>** tag.
- Idempotent reconciliation after reboot, app update, time / time-zone change, exact-alarm permission change, app start, schedule edits, pause/resume, and every 6 hours through WorkManager. WorkManager is only deferrable maintenance, never the reminder timer.
- Missed doses are derived after the configurable overdue window; doses confirmed after the 60-minute on-time grace period are recorded as taken late; snoozing extends the same occurrence.
- **Reminder health** screen shows notification permission, channel, exact-alarm access, battery optimization, reboot/clock-change recovery, next scheduled reminder, last reconciliation time, alarm mode, scheduled alarm count and honest Android limitations, with direct routes to the matching system settings. Notification permission is requested in context, never on first launch.

### Settings, privacy, backup and demo
- **Settings**: Family profiles, Reminders (global switch, default snooze, undo window, missed-after window, sound, vibration, channel settings), Reminder health, Appearance (System / Light / Dark, simplified layout), Text size (Small / Default / Large / XL), Privacy & data, Backup & restore, About.
- Light and dark themes, font scaling that multiplies with Android's system font scale, simplified layout (larger buttons and type), 48 dp touch targets, TalkBack descriptions, explicit action labels, RTL-ready layout.
- **Privacy**: strict local-first; **no `INTERNET` permission**; no analytics, ads or tracking SDKs; backup/restore uses passphrase-encrypted files (AES-256-GCM, PBKDF2-HMAC-SHA256) handled through Android's document picker; Erase all data resets the app.
- **Demo environment**: optional, chosen on first-time setup via **Explore demo** and labelled as demo in setup, About, Inventory, Reminder health, the Reminder preview menu and exit confirmations. It uses a fixed demo clock (29 December 2026, 12:30 PM) and sample profiles Hadi, Ammi and Ahmed so the reference state is deterministic: 3 of 4 doses taken today (75%), two visible schedule rows (Amlodipine 8:00 taken, Metformin 1:00 PM Take), next dose Metformin 1:00 PM, Vitamin D3 1000 IU reminder screen, December adherence 27 taken / 2 missed (93%), and sample stock totals of 24 / 18 / 30 units. Demo panels mirror the ten reference panels as a ditto copy; blueprint extras (week strip, health icon, grouped timeline, three-tab History, grouped Settings, edit pencil, etc.) are used for real profiles. Real alarms run only in real data. Demo can be loaded from About and exited from Settings → About → Exit demo & start fresh.

---

## Permissions

| Permission | Why | When |
|---|---|---|
| `POST_NOTIFICATIONS` | Show reminder notifications | Requested in context from Reminder health / health cue (Android 13+) |
| `SCHEDULE_EXACT_ALARM` | Optional exact timing for reminders | User-granted special access, deep-linked from Reminder health; inexact fallback if not granted |
| `RECEIVE_BOOT_COMPLETED` | Restore the alarm schedule after restart | Normal permission, no prompt |
| `VIBRATE` | Optional reminder vibration | Normal permission, no prompt |

There is deliberately **no `INTERNET` permission**. `allowBackup=false` avoids unencrypted cloud backup; manual encrypted backups are explicit.

---

## Architecture

```
app/src/main/java/com/pillbox/app/
├── PillboxApplication.kt        Hilt app, channel creation, startup reconcile, periodic work
├── MainActivity.kt              Single Activity, edge-to-edge, notification-intent hand-off
├── di/AppModule.kt              Room database + DAO providers
├── data/
│   ├── local/                   Room entities (8 tables) + DAOs + database
│   ├── preferences/             DataStore preferences
│   ├── PillboxRepository.kt     Source of truth: profiles, medicines, schedules, dose state machine, inventory, reports
│   ├── DemoDataSeeder.kt        Optional clearly-labelled demo environment
│   ├── BackupService.kt         Versioned JSON export/restore of every table + preferences
│   └── report/PdfReportGenerator.kt  Local multi-page PDF writer
├── domain/
│   ├── model/Models.kt          Domain enums and data classes
│   ├── ScheduleEngine.kt        Pure occurrence generator for every schedule type
│   ├── DoseRules.kt             Dose transitions + adherence calculations
│   ├── InventoryEstimator.kt    Days remaining from future scheduled doses
│   ├── PinHasher.kt             PBKDF2 profile PIN hashing
│   └── BackupCrypto.kt          Passphrase AES-256-GCM backup encryption
├── reminder/
│   ├── ReminderReconciler.kt    Idempotent AlarmManager reconciliation
│   ├── ReminderNotifier.kt      Channel + actionable notification
│   ├── Receivers.kt             Alarm receiver, notification-action receiver, system broadcast receiver
│   ├── ReconcileWorker.kt       WorkManager periodic maintenance
│   └── ReminderEntryPoint.kt    Hilt entry point for receivers/workers
├── ui/
│   ├── theme/                   Color tokens (light/dark), Inter typography, shapes, theme
│   ├── components/              Cards, buttons, dialogs, schedule form, stock dialogs, Canvas artwork
│   ├── viewmodel/               App, Setup, Today, Medicines, Detail, Editor, Schedule, Inventory, History, Report, Family, Reminder, Reminder health, Backup
│   ├── screens/                 All screens
│   └── PillboxApp.kt            NavHost, bottom bar, snackbar/undo host, profile lock overlay
└── util/                        AppClock, date/time helpers, app messenger, session manager, system-settings links
```

### Data model (Room, local source of truth)
`profiles`, `medications`, `schedules`, `scheduled_doses`, `dose_events`, `inventory_balances`, `inventory_transactions`, `reminder_config`. General preferences live in DataStore.

Key invariants:
- Unique `occurrenceKey` (`<medicationId>:<scheduledAtMillis>` or `prn:…`) makes dose confirmation idempotent — a dose can never be deducted twice.
- Every dose transition, stock deduction/restoration, correction and inventory movement runs in a Room transaction and appends an immutable `dose_events` / `inventory_transactions` row.
- Occurrences snapshot medication name, strength, dose and instruction so later edits never rewrite history.
- Historical outcomes drive adherence and reports; pending and as-needed doses are excluded.

### Schedule types supported
Daily · Selected weekdays · Every X hours (crosses midnight correctly) · Every X days · Treatment cycles (days on/off) · Tapering (start dose, reduction, interval, lowest dose, end date) · As needed (no recurring alarms).

---

## Build, test and CI

Requirements: JDK 17, Android SDK 35 (compileSdk/targetSdk 35, minSdk 26).

```bash
./gradlew assembleDebug          # debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # pure-JVM unit tests
```

GitHub Actions (`.github/workflows/android.yml`) runs `assembleDebug testDebugUnitTest` on every push and uploads the debug APK and unit-test report as workflow artifacts. Every successful `main` build is also attached as **`pillbox-1.0.0-ditto-debug.apk`** (versionCode 2, reference-parity build) to the rolling prerelease:

**Download the installable APK:** https://github.com/Pawar-47/pillbox/releases/download/v1.0.0-ditto-debug/pillbox-1.0.0-ditto-debug.apk

The debug APK is debug-signed and installs directly on Android 8.0+ (API 26+). For everyday use, notifications must be allowed and, optionally, exact-alarm access granted from Reminder health.

### Unit tests
- `ScheduleEngineTest` — daily, selected weekdays, every X days, cycles, every X hours across midnight, taper step-down, as-needed, window/start/end dates, duplicate-time de-duplication, human-readable summaries.
- `DoseRulesTest` — on-time vs late with snooze-aware grace, missed deadline, overdue vs future pending, adherence counts and formula (including demo month 27 taken / 2 missed / 1 pending = 93%).
- `InventoryEstimatorTest` — twice-daily 18-tablet example gives ~9 days, fractional half-tablet stock, as-needed, out-of-stock.
- `SecurityTest` — PIN hash verification, unique salts, AES-GCM backup round trip, wrong passphrase, tampered data, short passphrase.

---

## Known Android limitations (documented honestly)

- **No app can guarantee alarm delivery.** Doze, battery saver, aggressive manufacturer battery managers, force-stopping the app, revoked permissions, or turning reminders off can delay or silence notifications.
- Without exact-alarm access, Android uses inexact alarms which may be delayed by minutes or more while idle. Pillbox shows this in Reminder health and never claims full reliability simply because an alarm was scheduled.
- After a force-stop, Android cancels the app's alarms until it is opened again; reboot recovery (`BOOT_COMPLETED`) works normally after a device restart.
- WorkManager periodic reconciliation is deferrable maintenance (6-hour interval, subject to OS scheduling) and is not used as the reminder timer.
- Full-screen alarm intents were intentionally not used: they are restricted by Play policy and unreliable as a sole mechanism. Pillbox uses high-importance notifications with actions plus the in-app dark reminder screen.
- A profile PIN deters casual switching on a shared device; it does not encrypt the Room database. Local encryption relies on Android's app sandbox and device lock; exported backups are passphrase-encrypted.
- Reminder sounds/vibration are affected by Android notification-channel controls and battery settings.
- Time-zone changes: future occurrences are regenerated; past records retain the epoch timestamp at which they were recorded.
- The app currently ships in English; the language preference is stored for future localization.
- Tapering schedules are generated from user-entered start dose, step, interval and end date; Pillbox does not suggest or validate clinical tapering plans.

More detail: [docs/REMINDER_RELIABILITY.md](docs/REMINDER_RELIABILITY.md). Privacy statement: [PRIVACY.md](PRIVACY.md).

---

## Verification status

- Compilation and JVM unit tests are verified by GitHub Actions on every push; the debug APK is attached to the workflow run.
- The full UI flow was not executed on a physical Android device or emulator from this environment. Items to verify manually on device are listed in [docs/TESTING.md](docs/TESTING.md).

---

## Credits

- Typeface: **Inter** by Rasmus Andersson, SIL Open Font License 1.1 (`licenses/Inter-OFL.txt`).
- Demo profile photos: randomuser.me portrait placeholders (demo environment only).
- Illustrations (capsule, tablet, drop, app mark, form icons, onboarding waves) are original Compose Canvas drawings in `MedicineVisuals.kt` / `WelcomeScreen.kt`.
