package com.example.widget

import android.content.Context
import androidx.room.Room
import com.example.data.local.dao.AcademicDao
import com.example.data.local.database.AcademicDatabase
import com.example.data.local.entity.toDomain
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.calculator.UpcomingClassWidgetItem
import com.example.domain.calculator.UpcomingExamWidgetItem
import com.example.domain.calculator.WidgetScheduleCalculator
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

data class ExamWidgetPayload(
    val profileName: String,
    val exams: List<UpcomingExamWidgetItem>,
    val hasAnyProfile: Boolean,
    val usePersianDigits: Boolean
)

data class ClassWidgetPayload(
    val profileName: String,
    val upcomingClass: UpcomingClassWidgetItem?,
    val hasAnyProfile: Boolean,
    val usePersianDigits: Boolean
)

object WidgetDataLoader {

    suspend fun loadExamWidgetPayload(context: Context, maxCount: Int): ExamWidgetPayload {
        return withDaoAndStore(context) { dao, settingsStore ->
            val settings = runCatching { settingsStore.settingsFlow.first() }.getOrNull()
            val usePersian = settings?.usePersianDigits ?: true
            val profiles = dao.getAllProfiles()
            if (profiles.isEmpty()) {
                return@withDaoAndStore ExamWidgetPayload(
                    profileName = "ترمینو",
                    exams = emptyList(),
                    hasAnyProfile = false,
                    usePersianDigits = usePersian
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
                usePersianDigits = usePersian
            )
        }
    }

    suspend fun loadClassWidgetPayload(context: Context): ClassWidgetPayload {
        return withDaoAndStore(context) { dao, settingsStore ->
            val settings = runCatching { settingsStore.settingsFlow.first() }.getOrNull()
            val usePersian = settings?.usePersianDigits ?: true
            val profiles = dao.getAllProfiles()
            if (profiles.isEmpty()) {
                return@withDaoAndStore ClassWidgetPayload(
                    profileName = "ترمینو",
                    upcomingClass = null,
                    hasAnyProfile = false,
                    usePersianDigits = usePersian
                )
            }
            val activeId = settings?.activeProfileId
            val profile = (profiles.firstOrNull { it.id == activeId } ?: profiles.first()).toDomain()
            val coursesById = dao.getCourses(profile.id).map { it.toDomain() }.associateBy { it.id }
            val schedules = dao.getSchedules(profile.id).map { it.toDomain() }
            val upcoming = WidgetScheduleCalculator.findNearestUpcomingClass(
                schedules = schedules,
                coursesById = coursesById,
                today = LocalDate.now(),
                nowTime = LocalTime.now(),
                usePersianDigits = usePersian
            )
            ClassWidgetPayload(
                profileName = profile.fullName,
                upcomingClass = upcoming,
                hasAnyProfile = true,
                usePersianDigits = usePersian
            )
        }
    }

    private suspend inline fun <T> withDaoAndStore(
        context: Context,
        crossinline block: suspend (AcademicDao, SettingsDataStore) -> T
    ): T {
        val appContext = context.applicationContext
        val entryPoint = runCatching {
            EntryPointAccessors.fromApplication(appContext, WidgetEntryPoint::class.java)
        }.getOrNull()

        if (entryPoint != null) {
            return block(entryPoint.academicDao(), entryPoint.settingsDataStore())
        }

        val fallbackDb = Room.databaseBuilder(
            appContext,
            AcademicDatabase::class.java,
            "chart_tahsili.db"
        ).build()
        return try {
            block(fallbackDb.academicDao(), SettingsDataStore(appContext))
        } finally {
            fallbackDb.close()
        }
    }
}
