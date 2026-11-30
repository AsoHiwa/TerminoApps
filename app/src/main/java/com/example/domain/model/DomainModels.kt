package com.example.domain.model

data class StudentProfile(
    val id: Long = 0,
    val firstName: String = "",
    val lastName: String = "",
    val studentNumber: String = "",
    val university: String = "دانشگاه ملی مهارت",
    val faculty: String = "دانشکده پسران ارومیه",
    val major: String = "مهندسی حرفه‌ای کامپیوتر – نرم‌افزار",
    val majorCode: String = "773",
    val degreeLevel: String = "کارشناسی ناپیوسته",
    val admissionType: String = "روزانه",
    val entryTerm: String = "051",
    val currentTermNumber: Int = 1,
    val maxCreditsLimit: Int = 20,
    val personalTargetGpa: Double = 18.507,
    val defaultTargetGpa: Double = 17.0,
    val repeatCoursePolicy: RepeatCoursePolicy = RepeatCoursePolicy.LATEST_ONLY,
    val countFailedInRemaining: Boolean = true
) {
    val fullName: String
        get() = listOf(firstName.trim(), lastName.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifEmpty { "دانشجوی مهمان" }
}

data class TermInfo(
    val id: Long = 0,
    val profileId: Long = 0,
    val termNumber: Int,
    val code: String,
    val title: String
)

data class Course(
    val id: Long = 0,
    val profileId: Long = 0,
    val courseCode: String = "",
    val name: String,
    val type: CourseType,
    val credits: Int,
    val recommendedTerm: Int,
    val actualTerm: Int,
    val status: CourseStatus,
    val grade: Double? = null,
    val attemptCount: Int = 0,
    val notes: String = "",
    val professor: String = "",
    val prerequisites: String = ""
)

data class CourseAttempt(
    val id: Long = 0,
    val courseId: Long,
    val profileId: Long,
    val termNumber: Int,
    val attemptNumber: Int,
    val grade: Double?,
    val status: CourseStatus,
    val recordedAtMillis: Long
)

data class ClassSchedule(
    val id: Long = 0,
    val profileId: Long = 0,
    val courseId: Long,
    val dayOfWeek: Int, // 0 = شنبه .. 6 = جمعه
    val startMinutes: Int,
    val endMinutes: Int,
    val location: String = "",
    val instructor: String = "",
    val weekParity: WeekParity = WeekParity.ALL
)

data class ExamInfo(
    val id: Long = 0,
    val profileId: Long = 0,
    val courseId: Long,
    val jalaliYear: Int? = null,
    val jalaliMonth: Int? = null,
    val jalaliDay: Int? = null,
    val gregorianEpochDay: Long? = null,
    val timeMinutes: Int? = null,
    val seatNumber: String = "",
    val location: String = "",
    val notes: String = ""
) {
    val hasDate: Boolean
        get() = gregorianEpochDay != null && jalaliYear != null && jalaliMonth != null && jalaliDay != null
}

data class StudySession(
    val id: Long = 0,
    val profileId: Long = 0,
    val courseId: Long? = null,
    val durationMinutes: Int,
    val gregorianEpochDay: Long,
    val notes: String = ""
)

data class ReminderSettings(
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

data class AppSettings(
    val activeProfileId: Long = 1L,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val selectedFont: AppFont = AppFont.VAZIRMATN,
    val usePersianDigits: Boolean = true,
    val fontScale: Float = 1.0f,
    val onboardingCompleted: Boolean = false,
    val appLockPin: String? = null,
    val biometricLockEnabled: Boolean = false,
    val reminderSettings: ReminderSettings = ReminderSettings()
)
