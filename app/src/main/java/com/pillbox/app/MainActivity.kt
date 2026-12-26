package com.pillbox.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.pillbox.app.reminder.ReminderContract
import com.pillbox.app.ui.PillboxApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val openReminderKey = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            PillboxApp(
                openReminderKey = openReminderKey.value,
                onConsumeOpenReminder = { openReminderKey.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val key = intent?.getStringExtra(ReminderContract.EXTRA_OPEN_REMINDER_KEY)
        if (!key.isNullOrBlank()) {
            openReminderKey.value = key
            intent.removeExtra(ReminderContract.EXTRA_OPEN_REMINDER_KEY)
        }
    }
}
