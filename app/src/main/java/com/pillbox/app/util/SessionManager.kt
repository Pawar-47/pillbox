package com.pillbox.app.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-lifetime unlock state for optional per-profile PINs. It is intentionally not persisted:
 * after the app process is restarted, a PIN-protected profile asks for its PIN again.
 */
@Singleton
class SessionManager @Inject constructor() {
    private val _unlockedProfileIds = MutableStateFlow<Set<Long>>(emptySet())
    val unlockedProfileIds = _unlockedProfileIds.asStateFlow()

    fun unlock(profileId: Long) {
        _unlockedProfileIds.update { it + profileId }
    }

    fun lock(profileId: Long) {
        _unlockedProfileIds.update { it - profileId }
    }

    fun lockAll() {
        _unlockedProfileIds.value = emptySet()
    }
}
