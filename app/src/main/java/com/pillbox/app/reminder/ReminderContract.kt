package com.pillbox.app.reminder

object ReminderContract {
    const val CHANNEL_ID = "medication_reminders"

    const val ACTION_ALERT = "com.pillbox.app.action.REMINDER_ALERT"
    const val ACTION_TAKEN = "com.pillbox.app.action.REMINDER_TAKEN"
    const val ACTION_SNOOZE = "com.pillbox.app.action.REMINDER_SNOOZE"
    const val ACTION_SKIP = "com.pillbox.app.action.REMINDER_SKIP"

    const val EXTRA_OCCURRENCE_KEY = "extra_occurrence_key"
    const val EXTRA_OPEN_REMINDER_KEY = "extra_open_reminder_key"
}
