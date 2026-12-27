# Testing Pillbox

## Automated checks (run in CI)

```bash
./gradlew assembleDebug testDebugUnitTest
```

GitHub Actions runs this on every push to `main` and uploads:

- `pillbox-debug-apk` — installable debug APK (`app/build/outputs/apk/debug/app-debug.apk`)
- `unit-test-report` — HTML/XML unit test results

Unit tests cover the pure domain layer:

| Test | What it proves |
|---|---|
| `ScheduleEngineTest` | Every schedule type generates the right dates/times, including cross-midnight every-X-hours, weekday masks, cycles, taper step-down, date windows and duplicate-time removal |
| `DoseRulesTest` | On-time vs late transitions (snooze-aware), missed deadline, overdue detection, adherence math, pending exclusion and the demo-month 93% case |
| `InventoryEstimatorTest` | Days remaining from future scheduled doses, fractional doses, twice-daily stock, as-needed and out-of-stock |
| `SecurityTest` | PIN hashing/verification and AES-256-GCM backup encryption round-trip, wrong passphrase, tampered file |

## Manual acceptance walkthrough (device or emulator)

1. **First launch:** Welcome screen shows logo, "Pillbox", tagline and Get started (reference parity).
2. **Setup:** Choose **Explore demo** → Explore demo. Today opens in the reference layout.
3. **Demo Today:** Header "Today, Mon, Dec 29", 75%, 3 taken / 1 remaining, Next dose Metformin 500 mg / 1:00 PM · With food, Today's schedule with exactly two rows: Amlodipine 5 mg / 8:00 AM with green check and Metformin 500 mg / 1:00 PM with Take. Bottom navigation shows Today / Medicines / History / More.
4. **Take dose:** Tap Take on Metformin → snackbar "recorded" with Undo; progress becomes 100% and stock drops to 17 tablets. Tap Undo → restored.
5. **Reminder screen:** Tap the Next dose card (or Today menu → Preview Vitamin D3 reminder) → dark screen with white capsule, Vitamin D3, 1000 IU, After food, Take, Snooze 15 min, Skip. Snooze opens the duration chooser; Skip opens optional reason; Take on the already-taken preview reports already recorded and returns.
6. **Medicines:** List shows Metformin, Amlodipine, Vitamin D3, Eye Drops with chips All (4), Active (4), Paused (0) and two-line cards ("500 mg · 1 tablet · Daily" etc.). Search, sort, open detail, pause/resume/archive from detail.
7. **Medicine detail:** Metformin shows white capsule, Active pill, Schedule, Instruction, Stock (18 tablets, ~9 days), Pause/Edit/More, dose & treatment, Inventory (Add/Correct/Discard with recent stock movements), Recent history. More offers Edit schedule.
8. **Add medication wizard:** Demo opens prefilled with Metformin / 500 and the three-stage stepper (Medicine · Schedule · Review). All six internal steps validate; test every form, 0.5 tablet dose, custom instruction, weekdays, every X hours, every X days, cycles via More schedule options, taper, as needed, start/end dates, time picker, inventory, review and save. New medicine appears in Medicines and Today's future dates.
9. **Schedule screen:** From detail More → Edit schedule or during Add Medication: primary five options match the reference, More schedule options reveals cycles/taper/as-needed; time rows with − / +; Save updates future doses only.
10. **Pause/Resume/Archive:** Pause removes future reminders and shows Paused badge; resume regenerates; archive hides from active list and keeps history.
11. **Inventory:** Add stock, correct stock, discard; transactions recorded in recent stock movements; estimated days update; low-stock cue appears at threshold.
12. **Family profiles:** Demo shows the reference three rows (Hadi 4 medicines · 24 left, Ammi 2 · 18 left, Ahmed 1 · 30 left), "+ Add Member", and switching profiles updates Today immediately. Real data: add/edit member, PIN protect, switch (PIN prompt), restart (lock screen), archive a non-last profile.
13. **History:** Demo shows Calendar | Summary and the reference calendar/summary (93%, 27 taken · 2 missed); tapping a date opens its daily overview dialog. Real data adds the Timeline tab, legend, inline selected-day summary and pending note.
14. **PDF:** Preview report, Save PDF through document picker, open PDF and check all sections and page numbers. Verify the app has no INTERNET permission in Android settings.
15. **Backup & restore:** Create encrypted backup with passphrase; erase all data; re-run setup; restore backup; verify profiles, medicines, history, stock and settings return. Try wrong passphrase (data untouched, clear error).
16. **Settings:** Demo shows the reference single card of six rows (Reminders, Appearance, Text size, Privacy & data, Backup & restore, About 1.0.0). About includes Exit demo & start fresh. Real data shows grouped sections with Family profiles and Reminder health. All dialogs persist and apply changes; appearance Light/Dark/System, text size, simplified layout; diagnostics deep links.
17. **Real-mode reminder:** Exit demo → Start fresh → add a medicine due in 2 minutes → grant notifications → verify Reminder health → lock screen and confirm notification + Taken/Snooze/Skip actions.
18. **Offline:** Turn on airplane mode; every feature still works.
19. **Accessibility:** Increase system font size, enable TalkBack, check focus labels and 48 dp targets, verify key flows in dark theme and RTL layout direction.

## Not verified in this environment

No Android emulator, physical device or local JDK/Android SDK was available while authoring. Compilation, unit tests and APK assembly are verified in GitHub Actions; runtime behaviour on device (alarms, notifications, SAF pickers, PDF rendering, TalkBack) remains to be manually verified using the checklist above.
