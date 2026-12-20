package com.example.widget

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.example.data.local.dao.AcademicDao
import com.example.data.local.database.AcademicDatabase
import com.example.data.local.entity.toDomain
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calculator.UpcomingClassWidgetItem
import com.example.domain.calculator.UpcomingExamWidgetItem
import com.example.domain.calculator.WidgetScheduleCalculator
import com.example.domain.model.AppFont
import com.example.domain.model.GpaLevel
import com.example.domain.model.TermCatalog
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

data class ExamWidgetPayload(
    val profileName: String,
    val exams: List<UpcomingExamWidgetItem>,
    val hasAnyProfile: Boolean,
    val usePersianDigits: Boolean,
    val selectedFont: AppFont = AppFont.VAZIRMATN,
    val examRemindersEnabled: Boolean = true
)

data class ClassWidgetPayload(
    val profileName: String,
    val classes: List<UpcomingClassWidgetItem>,
    val timelineClasses: List<UpcomingClassWidgetItem> = classes,
    val hasAnyProfile: Boolean,
    val usePersianDigits: Boolean,
    val selectedFont: AppFont = AppFont.VAZIRMATN
) {
    val upcomingClass: UpcomingClassWidgetItem?
        get() = classes.firstOrNull()
}

data class ProgressWidgetPayload(
    val profileName: String,
    val majorTitle: String,
    val hasAnyProfile: Boolean,
    val usePersianDigits: Boolean,
    val selectedFont: AppFont = AppFont.VAZIRMATN,
    val currentTermNumber: Int = 1,
    val currentTermLabel: String = "ترم ۱",
    val currentTermGpa: Double? = null,
    val previousTermDelta: Double? = null,
    val cumulativeGpa: Double? = null,
    val cumulativeLevel: GpaLevel = GpaLevel.NONE,
    val progressPercent: Double = 0.0,
    val passedCredits: Int = 0,
    val totalCurriculumCredits: Int = AcademicCalculator.TOTAL_CURRICULUM_CREDITS
)

object WidgetDataLoader {

    suspend fun loadExamWidgetPayload(context: Context, maxCount: Int = 30): ExamWidgetPayload {
        return withDaoAndStore(context) { dao, settingsStore ->
            val settings = settingsStore.settingsFlow.first()
            val usePersian = settings?.usePersianDigits ?: true
            val font = settings?.selectedFont ?: AppFont.VAZIRMATN
            val remindersEnabled = settings?.reminderSettings?.examRemindersEnabled ?: true
            val profiles = dao.getAllProfiles()
            if (profiles.isEmpty()) {
                return@withDaoAndStore ExamWidgetPayload(
                    profileName = "ترمینو",
                    exams = emptyList(),
                    hasAnyProfile = false,
                    usePersianDigits = usePersian,
                    selectedFont = font,
                    examRemindersEnabled = remindersEnabled
                )
            }
            val activeId = settings?.activeProfileId
            val profile = (profiles.firstOrNull { it.id == activeId } ?: profiles.first()).toDomain()
            val coursesById = dao.getCourses(profile.id).map { it.toDomain() }.associateBy { it.id }
            val exams = dao.getExams(profile.id).map { it.toDomain() }
            val items = WidgetScheduleCalculator.findUpcomingExams(
                exams = exams,
                coursesById = coursesById,
                today = LocalDate.now(),
                maxCount = maxCount,
                usePersianDigits = usePersian
            )
            ExamWidgetPayload(
                profileName = profile.fullName,
                exams = items,
                hasAnyProfile = true,
                usePersianDigits = usePersian,
                selectedFont = font,
                examRemindersEnabled = remindersEnabled
            )
        }
    }

    suspend fun loadClassWidgetPayload(context: Context, maxCount: Int = 5): ClassWidgetPayload {
        return withDaoAndStore(context) { dao, settingsStore ->
            val settings = settingsStore.settingsFlow.first()
            val usePersian = settings?.usePersianDigits ?: true
            val font = settings?.selectedFont ?: AppFont.VAZIRMATN
            val profiles = dao.getAllProfiles()
            if (profiles.isEmpty()) {
                return@withDaoAndStore ClassWidgetPayload(
                    profileName = "ترمینو",
                    classes = emptyList(),
                    timelineClasses = emptyList(),
                    hasAnyProfile = false,
                    usePersianDigits = usePersian,
                    selectedFont = font
                )
            }
            val activeId = settings?.activeProfileId
            val profile = (profiles.firstOrNull { it.id == activeId } ?: profiles.first()).toDomain()
            val coursesById = dao.getCourses(profile.id).map { it.toDomain() }.associateBy { it.id }
            val schedules = dao.getSchedules(profile.id).map { it.toDomain() }
            val today = LocalDate.now()
            val nowTime = LocalTime.now()
            val upcomingClasses = WidgetScheduleCalculator.findUpcomingClasses(
                schedules = schedules,
                coursesById = coursesById,
                today = today,
                nowTime = nowTime,
                maxCount = maxCount,
                usePersianDigits = usePersian
            )
            val timelineClasses = WidgetScheduleCalculator.buildClassTimeline(
                schedules = schedules,
                coursesById = coursesById,
                today = today,
                nowTime = nowTime,
                maxUpcomingCount = maxCount,
                usePersianDigits = usePersian
            )
            ClassWidgetPayload(
                profileName = profile.fullName,
                classes = upcomingClasses,
                timelineClasses = timelineClasses,
                hasAnyProfile = true,
                usePersianDigits = usePersian,
                selectedFont = font
            )
        }
    }

    suspend fun loadProgressWidgetPayload(context: Context): ProgressWidgetPayload {
        return withDaoAndStore(context) { dao, settingsStore ->
            val settings = settingsStore.settingsFlow.first()
            val usePersian = settings?.usePersianDigits ?: true
            val font = settings?.selectedFont ?: AppFont.VAZIRMATN
            val profiles = dao.getAllProfiles()
            if (profiles.isEmpty()) {
                return@withDaoAndStore ProgressWidgetPayload(
                    profileName = "ترمینو",
                    majorTitle = "",
                    hasAnyProfile = false,
                    usePersianDigits = usePersian,
                    selectedFont = font
                )
            }
            val activeId = settings?.activeProfileId
            val profile = (profiles.firstOrNull { it.id == activeId } ?: profiles.first()).toDomain()
            val courses = dao.getCourses(profile.id).map { it.toDomain() }
            val attempts = dao.getAttempts(profile.id).map { it.toDomain() }
            val exams = dao.getExams(profile.id).map { it.toDomain() }
            val terms = dao.getTerms(profile.id).map { it.toDomain() }
            val summary = AcademicCalculator.buildDashboardSummary(
                profile = profile,
                courses = courses,
                attempts = attempts,
                exams = exams,
                todayEpochDay = LocalDate.now().toEpochDay(),
                terms = terms
            )

            val termsByNumber = terms.associateBy { it.termNumber }
            val currentTermLabel = TermCatalog.shortLabel(
                term = termsByNumber[profile.currentTermNumber],
                termNumber = profile.currentTermNumber,
                usePersianDigits = usePersian
            )
            val currentGpa = summary.currentTermStats.gpa
            val currentIdx = summary.allTermStats.indexOfFirst { it.termNumber == profile.currentTermNumber }
            val prevGradedGpa = if (currentGpa != null && currentIdx > 0) {
                summary.allTermStats
                    .subList(0, currentIdx)
                    .lastOrNull { it.gpa != null }
                    ?.gpa
            } else {
                null
            }
            val delta = if (currentGpa != null && prevGradedGpa != null) {
                currentGpa - prevGradedGpa
            } else {
                null
            }

            ProgressWidgetPayload(
                profileName = profile.fullName,
                majorTitle = profile.major,
                hasAnyProfile = true,
                usePersianDigits = usePersian,
                selectedFont = font,
                currentTermNumber = profile.currentTermNumber,
                currentTermLabel = currentTermLabel,
                currentTermGpa = currentGpa,
                previousTermDelta = delta,
                cumulativeGpa = summary.cumulativeGpa,
                cumulativeLevel = summary.cumulativeLevel,
                progressPercent = summary.progressPercent,
                passedCredits = summary.passedCredits,
                totalCurriculumCredits = summary.totalCurriculumCredits
            )
        }
    }

    private suspend inline fun <T> withDaoAndStore(
        context: Context,
        crossinline block: suspend (AcademicDao, SettingsDataStore) -> T
    ): T {
        val appContext = context.applicationContext
        val entryPoint = try {
            EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
        } catch (error: Exception) {
            Log.w("WidgetDataLoader", "Hilt widget entry point unavailable; using Room fallback", error)
            null
        }

        if (entryPoint != null) {
            return block(entryPoint.academicDao(), entryPoint.settingsDataStore())
        }

        val fallbackDb = Room.databaseBuilder(
            appContext,
            AcademicDatabase::class.java,
            "chart_tahsili.db"
        )
            .addMigrations(
                AcademicDatabase.MIGRATION_1_2,
                AcademicDatabase.MIGRATION_2_3,
                AcademicDatabase.MIGRATION_3_4
            )
            .build()
        return try {
            block(fallbackDb.academicDao(), SettingsDataStore(appContext))
        } finally {
            fallbackDb.close()
        }
    }
}
