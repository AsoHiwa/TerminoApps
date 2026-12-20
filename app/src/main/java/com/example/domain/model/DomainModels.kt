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
    val title: String,
    val termType: TermType = TermType.REGULAR
)

object TermCatalog {
    fun sortKey(term: TermInfo?, fallbackTermNumber: Int): Long {
        if (term != null) {
            val numericCode = com.example.domain.calendar.DigitFormatter
                .normalizeToEnglishDigits(term.code)
                .trim()
                .toLongOrNull()
            if (numericCode != null && numericCode in 10L..99999L) {
                return numericCode * 100L + term.termNumber
            }
            if (term.termType == TermType.EXTENDED) {
                return 90_000_000L + term.termNumber
            }
            if (term.termType == TermType.SUMMER) {
                return 80_000_000L + term.termNumber
            }
            return term.termNumber.toLong() * 100L
        }
        return when (fallbackTermNumber) {
            1 -> 5100L + 1
            2 -> 5200L + 2
            3 -> 6100L + 3
            4 -> 6200L + 4
            5 -> 7100L + 5
            6 -> 7200L + 6
            else -> 80_000_000L + fallbackTermNumber
        }
    }

    fun sortTerms(terms: List<TermInfo>): List<TermInfo> =
        terms.sortedWith(compareBy<TermInfo> { sortKey(it, it.termNumber) }.thenBy { it.termNumber })

    fun shortLabel(term: TermInfo?, termNumber: Int, usePersianDigits: Boolean): String {
        val fmt = { n: Int -> com.example.domain.calendar.DigitFormatter.formatNumber(n, usePersianDigits) }
        val fmtDigits = { s: String -> com.example.domain.calendar.DigitFormatter.formatDigits(s, usePersianDigits) }
        if (term == null) {
            return when (termNumber) {
                5 -> "ترم ${fmt(5)} (سنوات)"
                6 -> "ترم ${fmt(6)} (سنوات)"
                else -> if (termNumber >= 7) "ترم تابستان" else "ترم ${fmt(termNumber)}"
            }
        }
        return when (term.termType) {
            TermType.SUMMER -> if (term.code.isNotBlank()) "تابستان (${fmtDigits(term.code)})" else "ترم تابستان"
            TermType.EXTENDED -> "ترم ${fmt(term.termNumber)} (سنوات)"
            TermType.REGULAR -> "ترم ${fmt(term.termNumber)}"
        }
    }

    fun fullTitle(term: TermInfo?, termNumber: Int, usePersianDigits: Boolean): String {
        val fmt = { n: Int -> com.example.domain.calendar.DigitFormatter.formatNumber(n, usePersianDigits) }
        val fmtDigits = { s: String -> com.example.domain.calendar.DigitFormatter.formatDigits(s, usePersianDigits) }
        if (term == null) return shortLabel(null, termNumber, usePersianDigits)
        return when (term.termType) {
            TermType.SUMMER -> "${fmtDigits(term.title)} (${TermType.SUMMER.badgeFa})"
            TermType.EXTENDED -> "ترم ${fmt(term.termNumber)}: ${fmtDigits(term.title)} (${TermType.EXTENDED.badgeFa})"
            TermType.REGULAR -> "ترم ${fmt(term.termNumber)}: ${fmtDigits(term.title)}"
        }
    }

    fun nextSummerCodeAndTitle(existingTerms: List<TermInfo>, afterTermNumber: Int?): Triple<Int, String, String> {
        val nextNum = ((existingTerms.maxOfOrNull { it.termNumber } ?: 6).coerceAtLeast(6)) + 1
        val code = when (afterTermNumber) {
            2 -> "053"
            4 -> "063"
            6 -> "073"
            else -> {
                val highestRegularOrExtended = existingTerms.maxByOrNull { sortKey(it, it.termNumber) }
                val baseCode = highestRegularOrExtended?.code?.let {
                    com.example.domain.calendar.DigitFormatter.normalizeToEnglishDigits(it).toIntOrNull()
                }
                when {
                    baseCode != null && baseCode in 50..99 -> String.format(java.util.Locale.US, "%03d", (baseCode / 10) * 10 + 3)
                    baseCode != null && baseCode in 4000..4999 -> "${(baseCode / 10) * 10 + 3}"
                    else -> "063"
                }
            }
        }
        val title = when (code) {
            "053" -> "۰۵۳ – تابستان ۱۴۰۶"
            "063" -> "۰۶۳ – تابستان ۱۴۰۷"
            "073" -> "۰۷۳ – تابستان ۱۴۰۸"
            else -> "${com.example.domain.calendar.DigitFormatter.formatDigits(code, true)} – ترم تابستان"
        }
        return Triple(nextNum, code, title)
    }
}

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
    val weekParity: WeekParity = WeekParity.ALL,
    val specificEpochDay: Long? = null
) {
    val isOneOff: Boolean
        get() = specificEpochDay != null
}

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
    val sectionGuideSeenIds: Set<String> = emptySet(),
    val hasAppLockPin: Boolean = false,
    val appLockPinLength: Int = 4,
    val biometricLockEnabled: Boolean = false,
    val ocrImportTipSeen: Boolean = false,
    val reminderSettings: ReminderSettings = ReminderSettings()
)
