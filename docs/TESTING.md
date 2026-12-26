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

1. **First launch:** Welcome screen shows logo, tagline, privacy line and Get started.
2. **Setup:** Choose **Explore demo** → Continue. Today opens with a visible **Demo** tag.
3. **Demo Today:** Header "Today, Tue, Dec 29", 75%, 3 taken / 1 remaining, Next dose Metformin 1:00 PM, Morning timeline (3 taken), Afternoon Metformin 1:00 PM with Take.
4. **Take dose:** Tap Take on Metformin → snackbar "recorded" with Undo; progress becomes 100%, stock 17 tablets. Tap Undo within the undo window → restored.
5. **Reminder screen:** Today menu → Preview Vitamin D3 reminder → dark screen with white capsule, Vitamin D3, 1000 IU, After food, Take, Snooze 15 min, Skip. Snooze opens duration chooser; Skip opens optional reason; Take on the already-taken preview reports already recorded and returns.
6. **Medicines:** List shows Metformin, Amlodipine, Vitamin D3, Eye Drops with counts All (4), Active (4), Paused (0), Archived (0). Search, sort, pause from detail, archive, restore.
7. **Medicine detail:** Metformin shows Schedule, Instruction, Stock (18 tablets, ~9 days), Pause/Edit/More, dose & treatment, Inventory (Add/Correct/Discard), Recent history. More offers Edit schedule.
8. **Add medication wizard:** All six steps validate; test every form, 0.5 tablet dose, custom instruction, weekdays, every X hours, every X days, cycles, taper, as needed, start/end dates, time picker, inventory, review and save. New medicine appears in Medicines and Today's future dates.
9. **Schedule screen:** Change times/schedule from detail → Save; future doses update, past History unchanged.
10. **Pause/Resume/Archive:** Pause removes future reminders and shows Paused badge; resume regenerates; archive hides from active list and keeps history.
11. **Inventory:** Add stock, correct stock, discard; transactions recorded; estimated days update; low-stock banner appears at threshold.
12. **Family profiles:** Switch to Ammi (different medicines), add member, edit, PIN protect a profile, switch to it (PIN prompt), restart app (lock screen appears), archive a non-last profile.
13. **History:** Calendar month navigation, select day overview, legend; Timeline events with Correct processing stock and audit; Summary 7/30/90-day counts, formula text, PDF preview.
14. **PDF:** Preview report, Save PDF through document picker, open PDF and check all sections and page numbers. Verify the app has no INTERNET permission in Android settings.
15. **Backup & restore:** Create encrypted backup with passphrase; erase all data; re-run setup; restore backup; verify profiles, medicines, history, stock and settings return. Try wrong passphrase (data untouched, clear error).
16. **Settings:** Reminders options persist and reschedule; appearance Light/Dark/System; text size and simplified layout apply; Reminder health diagnostics and deep links; About; Privacy & data; erase all data.
17. **Real-mode reminder:** Exit demo → Start fresh → add a medicine due in 2 minutes → grant notifications → verify Reminder health → lock screen and confirm notification + Taken/Snooze/Skip actions.
18. **Offline:** Turn on airplane mode; every feature still works.
19. **Accessibility:** Increase system font size, enable TalkBack, check focus labels and 48 dp targets, verify key flows in dark theme and RTL layout direction.

## Not verified in this environment

No Android emulator, physical device or local JDK/Android SDK was available while authoring. Compilation, unit tests and APK assembly are verified in GitHub Actions; runtime behaviour on device (alarms, notifications, SAF pickers, PDF rendering, TalkBack) remains to be manually verified using the checklist above.
