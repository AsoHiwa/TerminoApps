package com.example.domain.repository

import com.example.domain.excel.OcrWordBox
import com.example.domain.model.AppFont
import com.example.domain.model.AppSettings
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseAttempt
import com.example.domain.model.CourseStatus
import com.example.domain.model.ExamInfo
import com.example.domain.model.ReminderSettings
import com.example.domain.model.StudentProfile
import com.example.domain.model.StudySession
import com.example.domain.model.TermInfo
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/**
 * Pure Kotlin domain repository contracts.
 * Android implements these with Room + DataStore + AlarmManager;
 * a future Web target can implement the exact same contracts with IndexedDB / LocalStorage / Web APIs.
 */
interface AcademicDataRepository {
    val allProfilesFlow: Flow<List<StudentProfile>>

    fun observeProfile(profileId: Long): Flow<StudentProfile?>
    fun observeTerms(profileId: Long): Flow<List<TermInfo>>
    fun observeCourses(profileId: Long): Flow<List<Course>>
    fun observeAttempts(profileId: Long): Flow<List<CourseAttempt>>
    fun observeAttemptsForCourse(courseId: Long): Flow<List<CourseAttempt>>
    fun observeSchedules(profileId: Long): Flow<List<ClassSchedule>>
    fun observeExams(profileId: Long): Flow<List<ExamInfo>>
    fun observeStudySessions(profileId: Long): Flow<List<StudySession>>

    suspend fun ensureSeeded(): Long
    suspend fun createNewProfile(profile: StudentProfile, seedCurriculum: Boolean = true): Long
    suspend fun switchProfile(profileId: Long)
    suspend fun updateProfile(profile: StudentProfile)
    suspend fun deleteProfile(profile: StudentProfile)
    suspend fun deleteCurrentProfileCurriculum(profileId: Long)
    suspend fun addTerm(term: TermInfo): Long
    suspend fun deleteTerm(term: TermInfo)

    suspend fun saveCourse(course: Course): Long
    suspend fun recordGrade(courseId: Long, grade: Double?, newTermNumber: Int? = null, asRetake: Boolean = false)
    suspend fun updateCourseStatus(courseId: Long, status: CourseStatus)
    suspend fun moveCourseToTerm(courseId: Long, termNumber: Int)
    suspend fun deleteCourse(course: Course)

    suspend fun saveSchedule(schedule: ClassSchedule): Long
    suspend fun deleteSchedule(schedule: ClassSchedule)

    suspend fun saveExam(exam: ExamInfo): Long
    suspend fun deleteExam(exam: ExamInfo)

    suspend fun addStudySession(session: StudySession)

    suspend fun applySmartCoursePlan(
        profileId: Long,
        offerings: List<com.example.domain.planner.SmartCourseOffering>,
        targetTermNumber: Int,
        replaceActiveTermInProgress: Boolean
    ): Int
}

interface PreferencesRepository {
    val settingsFlow: Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setSelectedFont(font: AppFont)
    suspend fun setUsePersianDigits(usePersian: Boolean)
    suspend fun setFontScale(scale: Float)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun markSectionGuideSeen(id: String)
    suspend fun setAppLockPin(pin: String?)
    suspend fun verifyAppLockPin(candidatePin: String): Boolean
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun setOcrImportTipSeen(seen: Boolean)
    suspend fun updateReminderSettings(settings: ReminderSettings)
}

data class DocumentExtractionOutput(
    val pagesWordBoxes: List<List<OcrWordBox>> = emptyList(),
    val fallbackLines: List<String> = emptyList(),
    val usedOcr: Boolean = false
)
