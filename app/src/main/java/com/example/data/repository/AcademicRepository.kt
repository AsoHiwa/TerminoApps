package com.example.data.repository

import com.example.alarm.AlarmScheduler
import com.example.data.local.dao.AcademicDao
import com.example.data.local.entity.CourseAttemptEntity
import com.example.data.local.entity.TermEntity
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.data.local.preferences.SettingsDataStore
import com.example.data.local.seed.SeedData
import com.example.domain.calculator.AcademicCalculator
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
import com.example.domain.repository.AcademicDataRepository
import com.example.domain.repository.PreferencesRepository
import com.example.widget.WidgetRefreshManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AcademicRepository @Inject constructor(
    private val dao: AcademicDao,
    private val settingsDataStore: SettingsDataStore,
    private val alarmScheduler: AlarmScheduler,
    private val widgetRefreshManager: WidgetRefreshManager
) : AcademicDataRepository, PreferencesRepository {
    private val initMutex = Mutex()

    override val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    override val allProfilesFlow: Flow<List<StudentProfile>> =
        dao.observeAllProfiles().map { list -> list.map { it.toDomain() } }

    override fun observeProfile(profileId: Long): Flow<StudentProfile?> =
        dao.observeProfile(profileId).map { it?.toDomain() }

    override fun observeTerms(profileId: Long): Flow<List<TermInfo>> =
        dao.observeTerms(profileId).map { list -> list.map { it.toDomain() } }

    override fun observeCourses(profileId: Long): Flow<List<Course>> =
        dao.observeCourses(profileId).map { list -> list.map { it.toDomain() } }

    override fun observeAttempts(profileId: Long): Flow<List<CourseAttempt>> =
        dao.observeAttempts(profileId).map { list -> list.map { it.toDomain() } }

    override fun observeAttemptsForCourse(courseId: Long): Flow<List<CourseAttempt>> =
        dao.observeAttemptsForCourse(courseId).map { list -> list.map { it.toDomain() } }

    override fun observeSchedules(profileId: Long): Flow<List<ClassSchedule>> =
        dao.observeSchedules(profileId).map { list -> list.map { it.toDomain() } }

    override fun observeExams(profileId: Long): Flow<List<ExamInfo>> =
        dao.observeExams(profileId).map { list -> list.map { it.toDomain() } }

    override fun observeStudySessions(profileId: Long): Flow<List<StudySession>> =
        dao.observeStudySessions(profileId).map { list -> list.map { it.toDomain() } }

    override suspend fun ensureSeeded(): Long = initMutex.withLock {
        val existing = dao.getAllProfiles()
        if (existing.isNotEmpty()) {
            val activeId = settingsDataStore.settingsFlow.first().activeProfileId
            val validId = if (existing.any { it.id == activeId }) activeId else existing.first().id
            if (validId != activeId) settingsDataStore.setActiveProfileId(validId)

            if (!settingsDataStore.curriculumPatchV3AppliedFlow.first()) {
                val changed = SeedData.applyCurriculumCorrectionsToExistingProfiles(dao)
                settingsDataStore.setCurriculumPatchV3Applied(true)
                if (changed) {
                    alarmScheduler.rescheduleAllReminders()
                    widgetRefreshManager.refreshAllWidgets()
                }
            }
            return@withLock validId
        }

        val profileId = createSeededProfileInternal(SeedData.defaultProfile().toDomain())
        settingsDataStore.setActiveProfileId(profileId)
        settingsDataStore.setCurriculumPatchV3Applied(true)
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
        return@withLock profileId
    }

    override suspend fun createNewProfile(profile: StudentProfile, seedCurriculum: Boolean): Long {
        val profileId = if (seedCurriculum) {
            createSeededProfileInternal(profile)
        } else {
            val id = dao.insertProfile(profile.copy(id = 0).toEntity())
            dao.insertTerms(SeedData.defaultTerms(id))
            id
        }
        settingsDataStore.setActiveProfileId(profileId)
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
        return profileId
    }

    private suspend fun createSeededProfileInternal(profile: StudentProfile): Long {
        val profileId = dao.insertProfile(profile.copy(id = 0).toEntity())
        dao.insertTerms(SeedData.defaultTerms(profileId))
        for (spec in SeedData.curriculumSpecs) {
            val courseId = dao.insertCourse(SeedData.toCourseEntity(spec, profileId))
            SeedData.toScheduleEntity(spec, profileId, courseId)?.let { dao.insertSchedule(it) }
            SeedData.toExamEntity(spec, profileId, courseId)?.let { dao.insertExam(it) }
        }
        return profileId
    }

    override suspend fun switchProfile(profileId: Long) {
        settingsDataStore.setActiveProfileId(profileId)
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun updateProfile(profile: StudentProfile) {
        dao.updateProfile(profile.toEntity())
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun deleteProfile(profile: StudentProfile) {
        val all = dao.getAllProfiles()
        if (all.size <= 1) return
        dao.deleteProfile(profile.toEntity())
        val remaining = dao.getAllProfiles()
        if (remaining.isNotEmpty()) {
            settingsDataStore.setActiveProfileId(remaining.first().id)
        }
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun deleteCurrentProfileCurriculum(profileId: Long) {
        dao.getExams(profileId).forEach { alarmScheduler.cancelExamReminders(it.id) }
        dao.getSchedules(profileId).forEach { alarmScheduler.cancelClassReminder(it.id) }
        dao.deleteProfileCurriculum(profileId)
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun addTerm(term: TermInfo): Long {
        val existing = dao.getTerms(term.profileId)
        val duplicate = existing.firstOrNull { it.termNumber == term.termNumber }
        val id = if (duplicate != null) {
            dao.insertTerm(duplicate.copy(code = term.code, title = term.title, termType = term.termType))
            duplicate.id
        } else {
            dao.insertTerm(term.copy(id = 0).toEntity())
        }
        widgetRefreshManager.refreshAllWidgets()
        return id
    }

    override suspend fun deleteTerm(term: TermInfo) {
        if (term.termNumber <= 4) return
        val coursesInTerm = dao.getCourses(term.profileId).filter { it.actualTerm == term.termNumber }
        if (coursesInTerm.isNotEmpty()) return
        dao.deleteTerm(term.toEntity())
        val profile = dao.getProfileById(term.profileId)
        if (profile != null && profile.currentTermNumber == term.termNumber) {
            dao.updateProfile(profile.copy(currentTermNumber = 1))
        }
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun saveCourse(course: Course): Long {
        val id = if (course.id == 0L) {
            dao.insertCourse(course.toEntity())
        } else {
            dao.updateCourse(course.toEntity())
            course.id
        }
        widgetRefreshManager.refreshAllWidgets()
        return id
    }

    override suspend fun recordGrade(courseId: Long, grade: Double?, newTermNumber: Int?, asRetake: Boolean) {
        require(AcademicCalculator.isValidGrade(grade)) { "نمره باید بین ۰ تا ۲۰ باشد" }
        val entity = dao.getCourseById(courseId) ?: return
        val domain = entity.toDomain()
        val targetTerm = newTermNumber ?: domain.actualTerm
        val newStatus = AcademicCalculator.deriveStatusFromGrade(grade, domain.status)

        val newAttemptCount = when {
            grade == null -> domain.attemptCount
            domain.attemptCount == 0 -> 1
            asRetake -> domain.attemptCount + 1
            else -> domain.attemptCount
        }

        if (grade != null) {
            dao.insertAttempt(
                CourseAttemptEntity(
                    courseId = courseId,
                    profileId = domain.profileId,
                    termNumber = targetTerm,
                    attemptNumber = newAttemptCount,
                    grade = grade,
                    status = newStatus,
                    recordedAtMillis = System.currentTimeMillis()
                )
            )
        }

        dao.updateCourse(
            domain.copy(
                actualTerm = targetTerm,
                grade = grade,
                status = newStatus,
                attemptCount = newAttemptCount
            ).toEntity()
        )
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun updateCourseStatus(courseId: Long, status: CourseStatus) {
        val entity = dao.getCourseById(courseId) ?: return
        val updatedGrade = when (status) {
            CourseStatus.NOT_TAKEN, CourseStatus.IN_PROGRESS -> null
            else -> entity.grade
        }
        val attempts = if (status == CourseStatus.IN_PROGRESS && entity.attemptCount == 0) {
            1
        } else {
            entity.attemptCount
        }
        dao.updateCourse(
            entity.copy(
                status = status,
                grade = updatedGrade,
                attemptCount = attempts
            )
        )
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun moveCourseToTerm(courseId: Long, termNumber: Int) {
        val entity = dao.getCourseById(courseId) ?: return
        val targetTerm = termNumber.coerceAtLeast(1)
        val existingTerms = dao.getTerms(entity.profileId)
        if (existingTerms.none { it.termNumber == targetTerm }) {
            val (code, title, type) = when (targetTerm) {
                5 -> Triple("071", "۰۷۱ – سنوات اضافه ۱", com.example.domain.model.TermType.EXTENDED)
                6 -> Triple("072", "۰۷۲ – سنوات اضافه ۲", com.example.domain.model.TermType.EXTENDED)
                else -> Triple("063", "۰۶۳ – ترم تابستان", com.example.domain.model.TermType.SUMMER)
            }
            dao.insertTerm(
                TermEntity(
                    profileId = entity.profileId,
                    termNumber = targetTerm,
                    code = code,
                    title = title,
                    termType = type
                )
            )
        }
        dao.updateCourse(entity.copy(actualTerm = targetTerm))
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun deleteCourse(course: Course) {
        dao.getExams(course.profileId)
            .filter { it.courseId == course.id }
            .forEach { alarmScheduler.cancelExamReminders(it.id) }
        dao.getSchedules(course.profileId)
            .filter { it.courseId == course.id }
            .forEach { alarmScheduler.cancelClassReminder(it.id) }
        dao.deleteCourse(course.toEntity())
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun saveSchedule(schedule: ClassSchedule): Long {
        val id = if (schedule.id == 0L) {
            dao.insertSchedule(schedule.toEntity())
        } else {
            dao.updateSchedule(schedule.toEntity())
            schedule.id
        }
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
        return id
    }

    override suspend fun deleteSchedule(schedule: ClassSchedule) {
        alarmScheduler.cancelClassReminder(schedule.id)
        dao.deleteSchedule(schedule.toEntity())
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun saveExam(exam: ExamInfo): Long {
        val id = if (exam.id == 0L) {
            dao.insertExam(exam.toEntity())
        } else {
            alarmScheduler.cancelExamReminders(exam.id)
            dao.updateExam(exam.toEntity())
            exam.id
        }
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
        return id
    }

    override suspend fun deleteExam(exam: ExamInfo) {
        alarmScheduler.cancelExamReminders(exam.id)
        dao.deleteExam(exam.toEntity())
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun addStudySession(session: StudySession) {
        dao.insertStudySession(session.toEntity())
    }

    override suspend fun applySmartCoursePlan(
        profileId: Long,
        offerings: List<com.example.domain.planner.SmartCourseOffering>,
        targetTermNumber: Int,
        replaceActiveTermInProgress: Boolean
    ): Int {
        val applied = dao.applySmartCoursePlan(
            profileId = profileId,
            offerings = offerings,
            targetTermNumber = targetTermNumber,
            replaceActiveTermInProgress = replaceActiveTermInProgress
        )
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
        return applied
    }

    // Settings updates
    override suspend fun setThemeMode(mode: ThemeMode) {
        settingsDataStore.setThemeMode(mode)
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun setSelectedFont(font: AppFont) {
        settingsDataStore.setSelectedFont(font)
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun setUsePersianDigits(usePersian: Boolean) {
        settingsDataStore.setUsePersianDigits(usePersian)
        widgetRefreshManager.refreshAllWidgets()
    }

    override suspend fun setFontScale(scale: Float) = settingsDataStore.setFontScale(scale)
    override suspend fun setOnboardingCompleted(completed: Boolean) = settingsDataStore.setOnboardingCompleted(completed)
    override suspend fun markSectionGuideSeen(id: String) = settingsDataStore.markSectionGuideSeen(id)
    override suspend fun setAppLockPin(pin: String?) = settingsDataStore.setAppLockPin(pin)
    override suspend fun verifyAppLockPin(candidatePin: String): Boolean = settingsDataStore.verifyAndMigrateAppLockPin(candidatePin)
    override suspend fun setBiometricLockEnabled(enabled: Boolean) = settingsDataStore.setBiometricLockEnabled(enabled)
    override suspend fun setOcrImportTipSeen(seen: Boolean) = settingsDataStore.setOcrImportTipSeen(seen)

    override suspend fun updateReminderSettings(settings: ReminderSettings) {
        settingsDataStore.updateReminderSettings(settings)
        alarmScheduler.rescheduleAllReminders()
        widgetRefreshManager.refreshAllWidgets()
    }
}
