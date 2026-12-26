package com.pillbox.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

internal val Context.pillboxDataStore: DataStore<Preferences> by preferencesDataStore(name = "pillbox_prefs")

data class AppPreferences(
    val onboardingComplete: Boolean = false,
    val activeProfileId: Long? = null,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val textSize: TextSizeSetting = TextSizeSetting.DEFAULT,
    val simplifiedLayout: Boolean = false,
    val language: String = "en",
    val demoMode: Boolean = false,
    val lastBackupAt: Long? = null
)

@Singleton
class AppPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val store = context.pillboxDataStore

    val preferences: Flow<AppPreferences> = store.data
        .map { prefs ->
            AppPreferences(
                onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
                activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID],
                themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                    ThemeMode.entries.firstOrNull { it.name == raw }
                } ?: ThemeMode.LIGHT,
                textSize = prefs[Keys.TEXT_SIZE]?.let { raw ->
                    TextSizeSetting.entries.firstOrNull { it.name == raw }
                } ?: TextSizeSetting.DEFAULT,
                simplifiedLayout = prefs[Keys.SIMPLIFIED_LAYOUT] ?: false,
                language = prefs[Keys.LANGUAGE] ?: "en",
                demoMode = prefs[Keys.DEMO_MODE] ?: false,
                lastBackupAt = prefs[Keys.LAST_BACKUP_AT]
            )
        }
        .distinctUntilChanged()

    suspend fun snapshot(): AppPreferences = preferences.first()

    suspend fun completeOnboarding(activeProfileId: Long, demoMode: Boolean) {
        store.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETE] = true
            prefs[Keys.ACTIVE_PROFILE_ID] = activeProfileId
            prefs[Keys.DEMO_MODE] = demoMode
            prefs.remove(Keys.LAST_BACKUP_AT)
        }
    }

    suspend fun setActiveProfileId(profileId: Long) {
        store.edit { it[Keys.ACTIVE_PROFILE_ID] = profileId }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setTextSize(setting: TextSizeSetting) {
        store.edit { it[Keys.TEXT_SIZE] = setting.name }
    }

    suspend fun setSimplifiedLayout(enabled: Boolean) {
        store.edit { it[Keys.SIMPLIFIED_LAYOUT] = enabled }
    }

    suspend fun setLanguage(code: String) {
        store.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        store.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setLastBackupAt(millis: Long) {
        store.edit { it[Keys.LAST_BACKUP_AT] = millis }
    }

    suspend fun restore(preferences: AppPreferences) {
        store.edit { prefs ->
            prefs.clear()
            prefs[Keys.ONBOARDING_COMPLETE] = preferences.onboardingComplete
            preferences.activeProfileId?.let { prefs[Keys.ACTIVE_PROFILE_ID] = it }
            prefs[Keys.THEME_MODE] = preferences.themeMode.name
            prefs[Keys.TEXT_SIZE] = preferences.textSize.name
            prefs[Keys.SIMPLIFIED_LAYOUT] = preferences.simplifiedLayout
            prefs[Keys.LANGUAGE] = preferences.language
            prefs[Keys.DEMO_MODE] = preferences.demoMode
            preferences.lastBackupAt?.let { prefs[Keys.LAST_BACKUP_AT] = it }
        }
    }

    suspend fun reset() {
        store.edit { it.clear() }
    }

    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val SIMPLIFIED_LAYOUT = booleanPreferencesKey("simplified_layout")
        val LANGUAGE = stringPreferencesKey("language")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
    }
}
