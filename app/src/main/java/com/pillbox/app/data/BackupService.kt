package com.pillbox.app.data

import androidx.room.withTransaction
import com.pillbox.app.data.local.DoseEventDao
import com.pillbox.app.data.local.DoseEventEntity
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.local.InventoryBalanceEntity
import com.pillbox.app.data.local.InventoryDao
import com.pillbox.app.data.local.InventoryTransactionEntity
import com.pillbox.app.data.local.MedicationDao
import com.pillbox.app.data.local.MedicationEntity
import com.pillbox.app.data.local.MedicationScheduleEntity
import com.pillbox.app.data.local.PillboxDatabase
import com.pillbox.app.data.local.ProfileDao
import com.pillbox.app.data.local.ReminderConfigDao
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.data.local.ScheduleDao
import com.pillbox.app.data.local.ScheduledDoseDao
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.data.preferences.AppPreferences
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.model.DoseEventType
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.InventoryTxType
import com.pillbox.app.domain.model.MedForm
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode
import com.pillbox.app.util.AppClock
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

class BackupFormatException(message: String) : Exception(message)

/**
 * Exports and restores every local table and preference as a versioned JSON document.
 * The document is encrypted with [com.pillbox.app.domain.BackupCrypto] before it is written to
 * the user-chosen Storage Access Framework document, so no plaintext leaves the app.
 */
@Singleton
class BackupService @Inject constructor(
    private val db: PillboxDatabase,
    private val profileDao: ProfileDao,
    private val medicationDao: MedicationDao,
    private val scheduleDao: ScheduleDao,
    private val scheduledDoseDao: ScheduledDoseDao,
    private val doseEventDao: DoseEventDao,
    private val inventoryDao: InventoryDao,
    private val reminderConfigDao: ReminderConfigDao,
    private val prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val clock: AppClock
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }

    suspend fun exportJson(): String {
        val snapshot = prefs.snapshot()
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("preferences", JSONObject().apply {
            put("onboardingComplete", snapshot.onboardingComplete)
            putNullable("activeProfileId", snapshot.activeProfileId)
            put("themeMode", snapshot.themeMode.name)
            put("textSize", snapshot.textSize.name)
            put("simplifiedLayout", snapshot.simplifiedLayout)
            put("language", snapshot.language)
            put("demoMode", snapshot.demoMode)
            putNullable("lastBackupAt", snapshot.lastBackupAt)
        })

        root.put("profiles", JSONArray().apply {
            for (p in profileDao.getAll()) put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("isSelf", p.isSelf)
                putNullable("avatarKey", p.avatarKey); putNullable("pinHash", p.pinHash)
                putNullable("pinSalt", p.pinSalt); put("isArchived", p.isArchived)
                put("createdAt", p.createdAt); put("updatedAt", p.updatedAt)
            })
        })
        root.put("medications", JSONArray().apply {
            for (m in medicationDao.getAll()) put(JSONObject().apply {
                put("id", m.id); put("profileId", m.profileId); put("name", m.name)
                put("brand", m.brand); put("form", m.form.name); put("strength", m.strength)
                put("strengthUnit", m.strengthUnit); put("doseAmount", m.doseAmount)
                put("doseUnit", m.doseUnit); put("instruction", m.instruction)
                put("isActive", m.isActive); put("isArchived", m.isArchived)
                put("createdAt", m.createdAt); put("updatedAt", m.updatedAt)
            })
        })
        root.put("schedules", JSONArray().apply {
            for (s in scheduleDao.getAll()) put(JSONObject().apply {
                put("id", s.id); put("medicationId", s.medicationId); put("type", s.type.name)
                put("timesMinutes", s.timesMinutes); put("weekdaysMask", s.weekdaysMask)
                put("intervalHours", s.intervalHours); put("intervalDays", s.intervalDays)
                put("cycleOnDays", s.cycleOnDays); put("cycleOffDays", s.cycleOffDays)
                put("taperStartDose", s.taperStartDose); put("taperStepDose", s.taperStepDose)
                put("taperEveryDays", s.taperEveryDays); put("taperMinDose", s.taperMinDose)
                put("startEpochDay", s.startEpochDay); putNullable("endEpochDay", s.endEpochDay)
            })
        })
        root.put("scheduledDoses", JSONArray().apply {
            for (d in scheduledDoseDao.getAll()) put(JSONObject().apply {
                put("id", d.id); put("occurrenceKey", d.occurrenceKey)
                put("medicationId", d.medicationId); put("profileId", d.profileId)
                put("scheduledAt", d.scheduledAt); put("scheduledEpochDay", d.scheduledEpochDay)
                put("scheduledMinute", d.scheduledMinute); put("doseAmount", d.doseAmount)
                put("doseUnit", d.doseUnit); put("medicationName", d.medicationName)
                put("strengthLabel", d.strengthLabel); put("instruction", d.instruction)
                put("status", d.status.name); putNullable("snoozeUntil", d.snoozeUntil)
                putNullable("recordedAt", d.recordedAt); putNullable("lastNotifiedAt", d.lastNotifiedAt)
                put("corrected", d.corrected); put("createdAt", d.createdAt)
            })
        })
        root.put("doseEvents", JSONArray().apply {
            for (e in doseEventDao.getAll()) put(JSONObject().apply {
                put("id", e.id); put("occurrenceKey", e.occurrenceKey)
                put("medicationId", e.medicationId); put("profileId", e.profileId)
                put("type", e.type.name); put("timestamp", e.timestamp)
                putNullable("scheduledAt", e.scheduledAt); putNullable("doseAmount", e.doseAmount)
                putNullable("doseUnit", e.doseUnit); put("medicationName", e.medicationName)
                putNullable("note", e.note); put("inventoryDelta", e.inventoryDelta)
            })
        })
        root.put("inventoryBalances", JSONArray().apply {
            for (b in inventoryDao.getAllBalances()) put(JSONObject().apply {
                put("medicationId", b.medicationId); put("profileId", b.profileId)
                put("tracked", b.tracked); put("quantity", b.quantity); put("unit", b.unit)
                put("lowStockThreshold", b.lowStockThreshold); put("refillReminder", b.refillReminder)
                put("updatedAt", b.updatedAt)
            })
        })
        root.put("inventoryTransactions", JSONArray().apply {
            for (t in inventoryDao.getAllTransactions()) put(JSONObject().apply {
                put("id", t.id); put("medicationId", t.medicationId); put("profileId", t.profileId)
                put("type", t.type.name); put("delta", t.delta); put("balanceAfter", t.balanceAfter)
                put("unit", t.unit); put("timestamp", t.timestamp)
                putNullable("note", t.note); putNullable("occurrenceKey", t.occurrenceKey)
            })
        })
        val config = reminderConfigDao.get() ?: ReminderConfigurationEntity()
        root.put("reminderConfig", JSONObject().apply {
            put("remindersEnabled", config.remindersEnabled)
            put("defaultSnoozeMinutes", config.defaultSnoozeMinutes)
            put("undoWindowSeconds", config.undoWindowSeconds)
            put("missedAfterMinutes", config.missedAfterMinutes)
            put("soundEnabled", config.soundEnabled)
            put("vibrationEnabled", config.vibrationEnabled)
        })
        return root.toString()
    }

    suspend fun restoreJson(jsonText: String) {
        val root = try {
            JSONObject(jsonText)
        } catch (_: Exception) {
            throw BackupFormatException("Backup content is damaged")
        }
        if (root.optInt("schemaVersion", 0) != SCHEMA_VERSION) {
            throw BackupFormatException("This backup was created by an unsupported Pillbox version")
        }
        try {
            val prefObj = root.optJSONObject("preferences")
            val profiles = parseProfiles(root.optJSONArray("profiles"))
            val medications = parseMedications(root.optJSONArray("medications"))
            val schedules = parseSchedules(root.optJSONArray("schedules"))
            val doses = parseDoses(root.optJSONArray("scheduledDoses"))
            val events = parseEvents(root.optJSONArray("doseEvents"))
            val balances = parseBalances(root.optJSONArray("inventoryBalances"))
            val transactions = parseTransactions(root.optJSONArray("inventoryTransactions"))
            val config = parseConfig(root.optJSONObject("reminderConfig"))

            var restoredPrefs = AppPreferences()
            if (prefObj != null) {
                val active = prefObj.nullableLong("activeProfileId")
                    ?.takeIf { id -> profiles.any { it.id == id } }
                    ?: profiles.firstOrNull { !it.isArchived }?.id
                restoredPrefs = AppPreferences(
                    onboardingComplete = prefObj.optBoolean("onboardingComplete", profiles.isNotEmpty()),
                    activeProfileId = active,
                    themeMode = ThemeMode.entries.firstOrNull { it.name == prefObj.optString("themeMode") } ?: ThemeMode.LIGHT,
                    textSize = TextSizeSetting.entries.firstOrNull { it.name == prefObj.optString("textSize") } ?: TextSizeSetting.DEFAULT,
                    simplifiedLayout = prefObj.optBoolean("simplifiedLayout", false),
                    language = prefObj.optString("language", "en").ifBlank { "en" },
                    demoMode = prefObj.optBoolean("demoMode", false),
                    lastBackupAt = prefObj.nullableLong("lastBackupAt")
                )
            }

            db.withTransaction {
                doseEventDao.clear()
                inventoryDao.clearTransactions()
                scheduledDoseDao.clear()
                inventoryDao.clearBalances()
                scheduleDao.clear()
                medicationDao.clear()
                profileDao.clear()
                profileDao.insertAll(profiles)
                medicationDao.insertAll(medications)
                scheduleDao.insertAll(schedules)
                scheduledDoseDao.insertAllReplace(doses)
                doseEventDao.insertAll(events)
                inventoryDao.insertAll(balances)
                inventoryDao.insertAllTransactions(transactions)
                reminderConfigDao.upsert(config)
            }
            prefs.restore(restoredPrefs)
            clock.demoMode = restoredPrefs.demoMode
            repository.ensureFutureOccurrences(clock.nowMillis())
        } catch (e: BackupFormatException) {
            throw e
        } catch (_: Exception) {
            throw BackupFormatException("This backup file is incomplete or damaged")
        }
    }

    private fun parseProfiles(array: JSONArray?): List<FamilyProfileEntity> {
        val list = ArrayList<FamilyProfileEntity>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                FamilyProfileEntity(
                    id = o.getLong("id"), name = o.getString("name"),
                    isSelf = o.optBoolean("isSelf", false), avatarKey = o.nullableString("avatarKey"),
                    pinHash = o.nullableString("pinHash"), pinSalt = o.nullableString("pinSalt"),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt"), updatedAt = o.optLong("updatedAt")
                )
            )
        }
        return list
    }

    private fun parseMedications(array: JSONArray?): List<MedicationEntity> {
        val list = ArrayList<MedicationEntity>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                MedicationEntity(
                    id = o.getLong("id"), profileId = o.getLong("profileId"), name = o.getString("name"),
                    brand = o.optString("brand"), form = MedForm.valueOf(o.getString("form")),
                    strength = o.getDouble("strength"), strengthUnit = o.optString("strengthUnit"),
                    doseAmount = o.getDouble("doseAmount"), doseUnit = o.optString("doseUnit"),
                    instruction = o.optString("instruction"), isActive = o.optBoolean("isActive", true),
                    isArchived = o.optBoolean("isArchived", false), createdAt = o.optLong("createdAt"),
                    updatedAt = o.optLong("updatedAt")
                )
            )
        }
        return list
    }

    private fun parseSchedules(array: JSONArray?): List<MedicationScheduleEntity> {
        val list = ArrayList<MedicationScheduleEntity>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                MedicationScheduleEntity(
                    id = o.getLong("id"), medicationId = o.getLong("medicationId"),
                    type = ScheduleType.valueOf(o.getString("type")),
                    timesMinutes = o.optString("timesMinutes", "480"),
                    weekdaysMask = o.optInt("weekdaysMask", 0b0011111),
                    intervalHours = o.optInt("intervalHours", 8), intervalDays = o.optInt("intervalDays", 2),
                    cycleOnDays = o.optInt("cycleOnDays", 5), cycleOffDays = o.optInt("cycleOffDays", 2),
                    taperStartDose = o.optDouble("taperStartDose", 0.0),
                    taperStepDose = o.optDouble("taperStepDose", 0.25),
                    taperEveryDays = o.optInt("taperEveryDays", 7), taperMinDose = o.optDouble("taperMinDose", 0.0),
                    startEpochDay = o.optLong("startEpochDay"), endEpochDay = o.nullableLong("endEpochDay")
                )
            )
        }
        return list
    }

    private fun parseDoses(array: JSONArray?): List<ScheduledDoseEntity> {
        val list = ArrayList<ScheduledDoseEntity>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                ScheduledDoseEntity(
                    id = o.getLong("id"), occurrenceKey = o.getString("occurrenceKey"),
                    medicationId = o.getLong("medicationId"), profileId = o.getLong("profileId"),
                    scheduledAt = o.getLong("scheduledAt"), scheduledEpochDay = o.getLong("scheduledEpochDay"),
                    scheduledMinute = o.optInt("scheduledMinute"), doseAmount = o.optDouble("doseAmount", 0.0),
                    doseUnit = o.optString("doseUnit"), medicationName = o.optString("medicationName"),
                    strengthLabel = o.optString("strengthLabel"), instruction = o.optString("instruction"),
                    status = DoseStatus.valueOf(o.getString("status")), snoozeUntil = o.nullableLong("snoozeUntil"),
                    recordedAt = o.nullableLong("recordedAt"), lastNotifiedAt = o.nullableLong("lastNotifiedAt"),
                    corrected = o.optBoolean("corrected", false), createdAt = o.optLong("createdAt")
                )
            )
        }
        return list
    }

    private fun parseEvents(array: JSONArray?): List<DoseEventEntity> {
        val list = ArrayList<DoseEventEntity>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                DoseEventEntity(
                    id = o.getLong("id"), occurrenceKey = o.getString("occurrenceKey"),
                    medicationId = o.getLong("medicationId"), profileId = o.getLong("profileId"),
                    type = DoseEventType.valueOf(o.getString("type")), timestamp = o.getLong("timestamp"),
                    scheduledAt = o.nullableLong("scheduledAt"), doseAmount = o.nullableDouble("doseAmount"),
                    doseUnit = o.nullableString("doseUnit"), medicationName = o.optString("medicationName"),
                    note = o.nullableString("note"), inventoryDelta = o.optDouble("inventoryDelta", 0.0)
                )
            )
        }
        return list
    }

    private fun parseBalances(array: JSONArray?): List<InventoryBalanceEntity> {
        val list = ArrayList<InventoryBalanceEntity>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                InventoryBalanceEntity(
                    medicationId = o.getLong("medicationId"), profileId = o.getLong("profileId"),
                    tracked = o.optBoolean("tracked", true), quantity = o.optDouble("quantity", 0.0),
                    unit = o.optString("unit"), lowStockThreshold = o.optDouble("lowStockThreshold", 5.0),
                    refillReminder = o.optBoolean("refillReminder", true), updatedAt = o.optLong("updatedAt")
                )
            )
        }
        return list
    }

    private fun parseTransactions(array: JSONArray?): List<InventoryTransactionEntity> {
        val list = ArrayList<InventoryTransactionEntity>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                InventoryTransactionEntity(
                    id = o.getLong("id"), medicationId = o.getLong("medicationId"),
                    profileId = o.getLong("profileId"), type = InventoryTxType.valueOf(o.getString("type")),
                    delta = o.optDouble("delta", 0.0), balanceAfter = o.optDouble("balanceAfter", 0.0),
                    unit = o.optString("unit"), timestamp = o.optLong("timestamp"),
                    note = o.nullableString("note"), occurrenceKey = o.nullableString("occurrenceKey")
                )
            )
        }
        return list
    }

    private fun parseConfig(o: JSONObject?): ReminderConfigurationEntity {
        if (o == null) return ReminderConfigurationEntity()
        return ReminderConfigurationEntity(
            id = 1,
            remindersEnabled = o.optBoolean("remindersEnabled", true),
            defaultSnoozeMinutes = o.optInt("defaultSnoozeMinutes", 15),
            undoWindowSeconds = o.optInt("undoWindowSeconds", 300),
            missedAfterMinutes = o.optInt("missedAfterMinutes", 240),
            soundEnabled = o.optBoolean("soundEnabled", true),
            vibrationEnabled = o.optBoolean("vibrationEnabled", true)
        )
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.nullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) getLong(key) else null

    private fun JSONObject.nullableDouble(key: String): Double? =
        if (has(key) && !isNull(key)) getDouble(key) else null

    private fun JSONObject.nullableString(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null
}
