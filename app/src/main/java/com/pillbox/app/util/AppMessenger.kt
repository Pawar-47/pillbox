package com.pillbox.app.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class AppMessageDuration { SHORT, LONG }

data class AppMessage(
    val text: String,
    val actionLabel: String? = null,
    val duration: AppMessageDuration = AppMessageDuration.SHORT,
    val onAction: (() -> Unit)? = null
)

/** App-wide, transient confirmation messages rendered by a single snackbar host. */
@Singleton
class AppMessenger @Inject constructor() {
    private val _messages = MutableSharedFlow<AppMessage>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    fun show(
        text: String,
        actionLabel: String? = null,
        duration: AppMessageDuration = AppMessageDuration.SHORT,
        onAction: (() -> Unit)? = null
    ) {
        _messages.tryEmit(AppMessage(text, actionLabel, duration, onAction))
    }
}
