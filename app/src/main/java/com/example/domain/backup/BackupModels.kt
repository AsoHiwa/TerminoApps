package com.example.domain.backup

import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.TermType
import com.example.domain.model.WeekParity
import kotlinx.serialization.Serializable

/**
 * Platform-independent JSON backup schema shared across Android and future Web targets.
 */
@Serializable
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long = 0L,
    val profiles: List<BackupProfile> = emptyList(),
    val settingsSnapshot: BackupSettingsSnapshot? = null
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 3
    }
}

@Serializable
data class BackupSettingsSnapshot(
    val themeMode: String = "DARK",
    val selectedFont: String = "VAZIRMATN",
    val usePersianDigits: Boolean = true,
    val fontScale: Float = 1.0f,
    val examRemindersEnabled: Boolean = true,
    val classRemindersEnabled: Boolean = true,
    val classReminderMinutesBefore: Int = 30,
    val gradeRemindersEnabled: Boolean = true,
    val gradeReminderDaysAfter: Int = 3,
    val alarmSoundEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = 23 * 60,
    val quietEndMinutes: Int = 7 * 60
)

@Serializable
data class BackupProfile(
    val firstName: String = "",
    val lastName: String = "",
    val studentNumber: String = "",
    val university: String = "دانشگاه ملی مهارت",
    val faculty: String = "دانشکده پسران ارومیه",
    val major: String = "کارشناسی ناپیوسته مهندسی حرفه‌ای نرم‌افزار",
    val majorCode: String = "773",
    val degreeLevel: String = "کارشناسی ناپیوسته",
    val admissionType: String = "روزانه",
    val entryTerm: String = "051",
    val currentTermNumber: Int = 1,
    val maxCreditsLimit: Int = 20,
    val personalTargetGpa: Double = 18.507,
    val defaultTargetGpa: Double = 17.0,
    val repeatCoursePolicy: String = RepeatCoursePolicy.LATEST_ONLY.name,
    val countFailedInRemaining: Boolean = true,
    val terms: List<BackupTerm> = emptyList(),
    val courses: List<BackupCourse> = emptyList(),
    val studySessions: List<BackupStudySession> = emptyList()
)

@Serializable
data class BackupTerm(
    val termNumber: Int,
    val code: String,
    val title: String,
    val termType: String = TermType.REGULAR.name
)

@Serializable
data class BackupCourse(
    val courseCode: String = "",
    val name: String,
    val type: String,
    val credits: Int,
    val recommendedTerm: Int,
    val actualTerm: Int,
    val status: String,
    val grade: Double? = null,
    val attemptCount: Int = 0,
    val notes: String = "",
    val professor: String = "",
    val prerequisites: String = "",
    val attempts: List<BackupAttempt> = emptyList(),
    val schedules: List<BackupSchedule> = emptyList(),
    val exams: List<BackupExam> = emptyList()
)

@Serializable
data class BackupAttempt(
    val termNumber: Int,
    val attemptNumber: Int,
    val grade: Double? = null,
    val status: String,
    val recordedAtMillis: Long
)

@Serializable
data class BackupSchedule(
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val location: String = "",
    val instructor: String = "",
    val weekParity: String = WeekParity.ALL.name,
    val specificEpochDay: Long? = null
)

@Serializable
data class BackupExam(
    val jalaliYear: Int? = null,
    val jalaliMonth: Int? = null,
    val jalaliDay: Int? = null,
    val gregorianEpochDay: Long? = null,
    val timeMinutes: Int? = null,
    val seatNumber: String = "",
    val location: String = "",
    val notes: String = ""
)

@Serializable
data class BackupStudySession(
    val durationMinutes: Int,
    val gregorianEpochDay: Long,
    val notes: String = ""
)
