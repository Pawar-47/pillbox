# Reminder reliability in Pillbox

Pillbox treats alarms as a best-effort Android system service, not as an ordinary background timer. This document describes what the app does, what it checks, and what Android does not let any app guarantee.

## Scheduling architecture

- **Reminder timer:** `AlarmManager` with one `PendingIntent` per dose occurrence. The request code is derived from the stable `occurrenceKey`, so scheduling the same occurrence again replaces the existing alarm instead of adding another one.
- **Exactness:** if `AlarmManager.canScheduleExactAlarms()` is true (Android 12+ special access) Pillbox calls `setExactAndAllowWhileIdle(RTC_WAKEUP, …)`. Otherwise it calls `setAndAllowWhileIdle(…)` and reports **"Inexact fallback"** in Reminder health and in the last-reconciliation summary.
- **Notification:** high-importance channel `medication_reminders` with Taken, Snooze N min and Skip actions. Lock-screen visibility is private. Tapping opens the dark in-app reminder screen for that exact occurrence.
- **Actions:** handled by `ReminderActionReceiver`, which resolves the dose through the central repository transaction, cancels the notification, and reconciles alarms immediately.
- **WorkManager:** a unique 6-hourly periodic `ReconcileWorker` extends the occurrence horizon and checks overdue doses. It is deferrable maintenance only; it does not time reminders.
- **Full-screen intents:** intentionally not used. They are restricted by Play policy and are not reliable as the sole reminder mechanism.

## Reconciliation triggers

Reconciliation is idempotent and runs:

1. On application start (if onboarding is complete).
2. After every dose action, snooze, skip, undo or correction.
3. After adding, editing, pausing, resuming, archiving or restoring a medicine or schedule.
4. After `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.
5. Periodically through WorkManager.
6. Manually from **Reminder health → Re-check and reschedule now**.
7. After permission grants / returns from system settings.

Each pass:

- Marks unresolved occurrences as **Missed** once the configured overdue window has elapsed (snoozed occurrences count from their snooze time).
- Extends future occurrences for active profiles without duplicating existing rows.
- Schedules every unresolved occurrence in the next 7 days: future ones at their due/snooze time, overdue ones within the overdue window with a 15-minute notification cooldown to avoid repeated alerts on every app open.
- Records last reconciliation time, alarm mode and scheduled count in `reminder_config` for Reminder health.
- In the optional **Demo** environment no real alarms are scheduled; reconciliation cancels stale alarms and records "Demo · in-app only".

## Reminder health diagnostics

Reminder health displays, with plain-language explanations and deep links where Android allows:

- Notification permission (`POST_NOTIFICATIONS` on Android 13+) and app-level notification toggle.
- Medication reminder channel existence and block state; link to channel settings.
- Exact alarm special access; link to the exact-alarm permission screen.
- Battery optimization exemption; link to battery optimization settings.
- Reboot / clock-change recovery mechanism and the last reconciliation timestamp.
- Next scheduled reminder and the number of alarms scheduled by the last pass.

## What Android does not guarantee

- **Doze and battery saver:** even exact alarms have quota limits in deep idle; inexact alarms can be deferred substantially.
- **Manufacturer battery managers:** Samsung, Xiaomi, OPPO, vivo, Huawei and others may freeze or limit background apps unless battery use is set to unrestricted. Pillbox links to battery settings but cannot change OEM policy.
- **Force-stop:** when the user force-stops Pillbox from Android settings, Android cancels its alarms until the app is opened again.
- **Revoked permissions or blocked channel:** no notification can appear; Reminder health shows the issue.
- **Clock changes / travel:** reconciliation runs on `TIME_SET`/`TIMEZONE_CHANGED`; future occurrences are rebuilt, past event timestamps remain fixed epoch values.
- **App update:** `MY_PACKAGE_REPLACED` triggers reconciliation.
- **Snooze repeats:** repeated snoozes reuse the same occurrence and alarm rather than creating new ones, but each snooze still records an event for audit.

## Manual device checks recommended

Because no emulator or physical device was available in the authoring environment, verify on a real phone:

1. Notification permission prompt appears only when relevant; denying it shows an actionable Reminder health issue.
2. With exact-alarm access granted, a reminder scheduled 2 minutes ahead fires within a few seconds with screen off.
3. With exact-alarm access revoked, Reminder health shows "Working with inexact timing" and reminders still schedule via fallback.
4. Notification actions Taken, Snooze and Skip update Today/History and stock correctly; tapping the notification opens the reminder screen.
5. Reboot the device; alarms are restored (check Reminder health's last reconciliation after unlock).
6. Change device time zone; future occurrences and alarms follow the new local time.
7. Force-stop and reopen; alarms are rescheduled on app start.
8. Add stock / correct / discard; verify inventory transactions and low-stock cues.
