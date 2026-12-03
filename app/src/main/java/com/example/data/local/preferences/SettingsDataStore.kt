package com.example.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppFont
import com.example.domain.model.AppSettings
import com.example.domain.model.ReminderSettings
import com.example.domain.model.ThemeMode
import com.example.security.PinSecurityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "chart_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_FONT = stringPreferencesKey("selected_font")
        val USE_PERSIAN_DIGITS = booleanPreferencesKey("use_persian_digits")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SECTION_GUIDES_SEEN = stringSetPreferencesKey("section_guides_seen")
        val LEGACY_APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LOCK_PIN_SALT = stringPreferencesKey("app_lock_pin_salt")
        val APP_LOCK_PIN_ITERATIONS = intPreferencesKey("app_lock_pin_iterations")
        val APP_LOCK_PIN_LENGTH = intPreferencesKey("app_lock_pin_length")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val OCR_IMPORT_TIP_SEEN = booleanPreferencesKey("ocr_import_tip_seen")
        val EXAM_REMINDERS_ENABLED = booleanPreferencesKey("exam_reminders_enabled")
        val CLASS_REMINDERS_ENABLED = booleanPreferencesKey("class_reminders_enabled")
        val CLASS_REMINDER_MINUTES = intPreferencesKey("class_reminder_minutes")
        val GRADE_REMINDERS_ENABLED = booleanPreferencesKey("grade_reminders_enabled")
        val GRADE_REMINDER_DAYS = intPreferencesKey("grade_reminder_days")
        val ALARM_SOUND_ENABLED = booleanPreferencesKey("alarm_sound_enabled")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_MINUTES = intPreferencesKey("quiet_start_minutes")
        val QUIET_END_MINUTES = intPreferencesKey("quiet_end_minutes")
        val CURRICULUM_PATCH_V3_APPLIED = booleanPreferencesKey("curriculum_patch_v3_applied")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = ThemeMode.fromStoredName(prefs[Keys.THEME_MODE])
        val font = AppFont.fromStoredName(prefs[Keys.SELECTED_FONT])
        val hasHashedPin = !prefs[Keys.APP_LOCK_PIN_HASH].isNullOrBlank() &&
            !prefs[Keys.APP_LOCK_PIN_SALT].isNullOrBlank()
        val legacyPin = prefs[Keys.LEGACY_APP_LOCK_PIN]?.takeIf { it.isNotEmpty() }
        val hasPin = hasHashedPin || legacyPin != null
        val pinLength = when {
            hasHashedPin -> (prefs[Keys.APP_LOCK_PIN_LENGTH] ?: 4).coerceIn(4, 8)
            legacyPin != null -> legacyPin.length.coerceIn(4, 8)
            else -> 4
        }
        AppSettings(
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L,
            themeMode = theme,
            selectedFont = font,
            usePersianDigits = prefs[Keys.USE_PERSIAN_DIGITS] ?: true,
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.3f),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            sectionGuideSeenIds = prefs[Keys.SECTION_GUIDES_SEEN] ?: emptySet(),
            hasAppLockPin = hasPin,
            appLockPinLength = pinLength,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            ocrImportTipSeen = prefs[Keys.OCR_IMPORT_TIP_SEEN] ?: false,
            reminderSettings = ReminderSettings(
                examRemindersEnabled = prefs[Keys.EXAM_REMINDERS_ENABLED] ?: true,
                classRemindersEnabled = prefs[Keys.CLASS_REMINDERS_ENABLED] ?: true,
                classReminderMinutesBefore = (prefs[Keys.CLASS_REMINDER_MINUTES] ?: 30).coerceIn(5, 240),
                gradeRemindersEnabled = prefs[Keys.GRADE_REMINDERS_ENABLED] ?: true,
                gradeReminderDaysAfter = prefs[Keys.GRADE_REMINDER_DAYS] ?: 3,
                alarmSoundEnabled = prefs[Keys.ALARM_SOUND_ENABLED] ?: true,
                quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
                quietStartMinutes = prefs[Keys.QUIET_START_MINUTES] ?: 23 * 60,
                quietEndMinutes = prefs[Keys.QUIET_END_MINUTES] ?: 7 * 60
            )
        )
    }

    suspend fun setActiveProfileId(profileId: Long) {
        context.settingsDataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = profileId }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSelectedFont(font: AppFont) {
        context.settingsDataStore.edit { it[Keys.SELECTED_FONT] = font.name }
    }

    suspend fun setUsePersianDigits(usePersian: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_PERSIAN_DIGITS] = usePersian }
    }

    suspend fun setFontScale(scale: Float) {
        context.settingsDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.3f) }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun markSectionGuideSeen(id: String) {
        require(id.isNotBlank()) { "Section guide ID must not be blank" }
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SECTION_GUIDES_SEEN] = prefs[Keys.SECTION_GUIDES_SEEN].orEmpty() + id
        }
    }

    suspend fun setAppLockPin(pin: String?) {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(Keys.LEGACY_APP_LOCK_PIN)
            if (pin.isNullOrBlank()) {
                prefs.remove(Keys.APP_LOCK_PIN_HASH)
                prefs.remove(Keys.APP_LOCK_PIN_SALT)
                prefs.remove(Keys.APP_LOCK_PIN_ITERATIONS)
                prefs.remove(Keys.APP_LOCK_PIN_LENGTH)
                prefs[Keys.BIOMETRIC_LOCK_ENABLED] = false
            } else {
                val cleanPin = pin.trim()
                val record = PinSecurityManager.hashPin(cleanPin)
                prefs[Keys.APP_LOCK_PIN_HASH] = record.hashBase64
                prefs[Keys.APP_LOCK_PIN_SALT] = record.saltBase64
                prefs[Keys.APP_LOCK_PIN_ITERATIONS] = record.iterations
                prefs[Keys.APP_LOCK_PIN_LENGTH] = cleanPin.length.coerceIn(4, 8)
            }
        }
    }

    /**
     * Verifies user-supplied PIN against PBKDF2-HMAC-SHA256 hash+salt.
     * If upgrading from a legacy plaintext PIN (`app_lock_pin`), verifies in constant time
     * and atomically migrates to salted PBKDF2 hash while removing the legacy plaintext key.
     */
    suspend fun verifyAndMigrateAppLockPin(candidatePin: String): Boolean {
        val prefs = context.settingsDataStore.data.first()
        val storedHash = prefs[Keys.APP_LOCK_PIN_HASH]
        val storedSalt = prefs[Keys.APP_LOCK_PIN_SALT]
        val iterations = prefs[Keys.APP_LOCK_PIN_ITERATIONS] ?: PinSecurityManager.DEFAULT_ITERATIONS
        if (!storedHash.isNullOrBlank() && !storedSalt.isNullOrBlank()) {
            return PinSecurityManager.verifyPin(candidatePin, storedHash, storedSalt, iterations)
        }
        val legacyPin = prefs[Keys.LEGACY_APP_LOCK_PIN]?.takeIf { it.isNotEmpty() } ?: return false
        if (!PinSecurityManager.constantTimeEquals(candidatePin, legacyPin)) {
            return false
        }
        val migrated = PinSecurityManager.hashPin(candidatePin)
        context.settingsDataStore.edit { mutable ->
            mutable.remove(Keys.LEGACY_APP_LOCK_PIN)
            mutable[Keys.APP_LOCK_PIN_HASH] = migrated.hashBase64
            mutable[Keys.APP_LOCK_PIN_SALT] = migrated.saltBase64
            mutable[Keys.APP_LOCK_PIN_ITERATIONS] = migrated.iterations
            mutable[Keys.APP_LOCK_PIN_LENGTH] = candidatePin.length.coerceIn(4, 8)
        }
        return true
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun setOcrImportTipSeen(seen: Boolean) {
        context.settingsDataStore.edit { it[Keys.OCR_IMPORT_TIP_SEEN] = seen }
    }

    suspend fun updateReminderSettings(settings: ReminderSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.EXAM_REMINDERS_ENABLED] = settings.examRemindersEnabled
            prefs[Keys.CLASS_REMINDERS_ENABLED] = settings.classRemindersEnabled
            prefs[Keys.CLASS_REMINDER_MINUTES] = settings.classReminderMinutesBefore.coerceIn(5, 240)
            prefs[Keys.GRADE_REMINDERS_ENABLED] = settings.gradeRemindersEnabled
            prefs[Keys.GRADE_REMINDER_DAYS] = settings.gradeReminderDaysAfter
            prefs[Keys.ALARM_SOUND_ENABLED] = settings.alarmSoundEnabled
            prefs[Keys.QUIET_HOURS_ENABLED] = settings.quietHoursEnabled
            prefs[Keys.QUIET_START_MINUTES] = settings.quietStartMinutes
            prefs[Keys.QUIET_END_MINUTES] = settings.quietEndMinutes
        }
    }

    val curriculumPatchV3AppliedFlow: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.CURRICULUM_PATCH_V3_APPLIED] ?: false
    }

    suspend fun setCurriculumPatchV3Applied(applied: Boolean) {
        context.settingsDataStore.edit { it[Keys.CURRICULUM_PATCH_V3_APPLIED] = applied }
    }

    @androidx.annotation.VisibleForTesting
    internal suspend fun seedLegacyPlaintextPinForTest(pin: String) {
        context.settingsDataStore.edit { mutable ->
            mutable.remove(Keys.APP_LOCK_PIN_HASH)
            mutable.remove(Keys.APP_LOCK_PIN_SALT)
            mutable.remove(Keys.APP_LOCK_PIN_ITERATIONS)
            mutable.remove(Keys.APP_LOCK_PIN_LENGTH)
            mutable[Keys.LEGACY_APP_LOCK_PIN] = pin
        }
    }

    @androidx.annotation.VisibleForTesting
    internal suspend fun inspectPinStorageForTest(): Triple<String?, String?, String?> {
        val prefs = context.settingsDataStore.data.first()
        return Triple(
            prefs[Keys.LEGACY_APP_LOCK_PIN],
            prefs[Keys.APP_LOCK_PIN_HASH],
            prefs[Keys.APP_LOCK_PIN_SALT]
        )
    }
}
