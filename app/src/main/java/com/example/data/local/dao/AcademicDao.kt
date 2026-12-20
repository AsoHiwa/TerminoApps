package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.ClassScheduleEntity
import com.example.data.local.entity.CourseAttemptEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.ExamEntity
import com.example.data.local.entity.StudentProfileEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.TermEntity
import com.example.domain.backup.BackupPayload
import com.example.domain.excel.ExcelImportParser
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.TermType
import com.example.domain.model.TermProgressPolicy
import com.example.domain.model.WeekParity
import com.example.domain.planner.SmartCourseOffering
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademicDao {

    // Profiles
    @Query("SELECT * FROM student_profiles ORDER BY id ASC")
    fun observeAllProfiles(): Flow<List<StudentProfileEntity>>

    @Query("SELECT * FROM student_profiles ORDER BY id ASC")
    suspend fun getAllProfiles(): List<StudentProfileEntity>

    @Query("SELECT * FROM student_profiles WHERE id = :profileId LIMIT 1")
    fun observeProfile(profileId: Long): Flow<StudentProfileEntity?>

    @Query("SELECT * FROM student_profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: Long): StudentProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: StudentProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: StudentProfileEntity)

    @Delete
    suspend fun deleteProfile(profile: StudentProfileEntity)

    // Terms
    @Query("SELECT * FROM terms WHERE profileId = :profileId ORDER BY termNumber ASC")
    fun observeTerms(profileId: Long): Flow<List<TermEntity>>

    @Query("SELECT * FROM terms WHERE profileId = :profileId ORDER BY termNumber ASC")
    suspend fun getTerms(profileId: Long): List<TermEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTerms(terms: List<TermEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTermUnchecked(term: TermEntity): Long

    @Query("SELECT * FROM terms WHERE profileId = :profileId AND termNumber = :termNumber LIMIT 1")
    suspend fun getTerm(profileId: Long, termNumber: Int): TermEntity?

    @Transaction
    suspend fun insertTerm(term: TermEntity): Long {
        if (getTerm(term.profileId, term.termNumber) == null && term.termNumber in 5..6) {
            requireCanAddExtendedTerm(term.profileId, term.termNumber)
        }
        return insertTermUnchecked(term)
    }

    @Query("SELECT * FROM courses WHERE profileId = :profileId")
    suspend fun getCoursesForTermPolicy(profileId: Long): List<CourseEntity>

    suspend fun requireCanAddExtendedTerm(profileId: Long, termNumber: Int) {
        val statusesByTerm = getCoursesForTermPolicy(profileId)
            .groupBy { it.actualTerm }
            .mapValues { (_, courses) -> courses.map { it.status } }
        check(TermProgressPolicy.canAddExtendedTerm(termNumber, statusesByTerm)) {
            when (termNumber) {
                5 -> "برای افزودن ترم پنجم، همهٔ درس‌های ترم‌های ۱ تا ۴ باید وضعیت نهایی داشته باشند"
                6 -> "برای افزودن ترم ششم، همهٔ درس‌های ترم‌های ۱ تا ۵ باید وضعیت نهایی داشته باشند"
                else -> "شماره ترم سنوات نامعتبر است"
            }
        }
    }

    @Delete
    suspend fun deleteTerm(term: TermEntity)

    // Courses
    @Query("SELECT * FROM courses WHERE profileId = :profileId ORDER BY actualTerm ASC, id ASC")
    fun observeCourses(profileId: Long): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE profileId = :profileId ORDER BY actualTerm ASC, id ASC")
    suspend fun getCourses(profileId: Long): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE id = :courseId LIMIT 1")
    suspend fun getCourseById(courseId: Long): CourseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourseUnchecked(course: CourseEntity): Long

    @Update
    suspend fun updateCourseUnchecked(course: CourseEntity)

    private suspend fun ensureExtendedTermExists(profileId: Long, termNumber: Int) {
        if (termNumber !in 5..6 || getTerm(profileId, termNumber) != null) return
        requireCanAddExtendedTerm(profileId, termNumber)
        val (code, title) = if (termNumber == 5) {
            "071" to "۰۷۱ – سنوات اضافه ۱ (کمیسیون)"
        } else {
            "072" to "۰۷۲ – سنوات اضافه ۲ (کمیسیون)"
        }
        insertTermUnchecked(
            TermEntity(
                profileId = profileId,
                termNumber = termNumber,
                code = code,
                title = title,
                termType = TermType.EXTENDED
            )
        )
    }

    @Transaction
    suspend fun insertCourse(course: CourseEntity): Long {
        ensureExtendedTermExists(course.profileId, course.actualTerm)
        return insertCourseUnchecked(course)
    }

    @Transaction
    suspend fun updateCourse(course: CourseEntity) {
        ensureExtendedTermExists(course.profileId, course.actualTerm)
        updateCourseUnchecked(course)
    }

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    // Course Attempts
    @Query("SELECT * FROM course_attempts WHERE profileId = :profileId ORDER BY attemptNumber ASC")
    fun observeAttempts(profileId: Long): Flow<List<CourseAttemptEntity>>

    @Query("SELECT * FROM course_attempts WHERE profileId = :profileId ORDER BY attemptNumber ASC")
    suspend fun getAttempts(profileId: Long): List<CourseAttemptEntity>

    @Query("SELECT * FROM course_attempts WHERE courseId = :courseId ORDER BY attemptNumber ASC")
    fun observeAttemptsForCourse(courseId: Long): Flow<List<CourseAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: CourseAttemptEntity): Long

    // Schedules
    @Query("SELECT * FROM class_schedules WHERE profileId = :profileId ORDER BY dayOfWeek ASC, startMinutes ASC")
    fun observeSchedules(profileId: Long): Flow<List<ClassScheduleEntity>>

    @Query("SELECT * FROM class_schedules WHERE profileId = :profileId ORDER BY dayOfWeek ASC, startMinutes ASC")
    suspend fun getSchedules(profileId: Long): List<ClassScheduleEntity>

    @Query("SELECT * FROM class_schedules")
    suspend fun getAllSchedulesAcrossProfiles(): List<ClassScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: ClassScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: ClassScheduleEntity)

    @Delete
    suspend fun deleteSchedule(schedule: ClassScheduleEntity)

    @Query("DELETE FROM class_schedules WHERE courseId = :courseId")
    suspend fun deleteSchedulesForCourse(courseId: Long)

    // Exams
    @Query("SELECT * FROM exams WHERE profileId = :profileId")
    fun observeExams(profileId: Long): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE profileId = :profileId")
    suspend fun getExams(profileId: Long): List<ExamEntity>

    @Query("SELECT * FROM exams")
    suspend fun getAllExamsAcrossProfiles(): List<ExamEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: ExamEntity): Long

    @Update
    suspend fun updateExam(exam: ExamEntity)

    @Delete
    suspend fun deleteExam(exam: ExamEntity)

    @Query("DELETE FROM exams WHERE courseId = :courseId")
    suspend fun deleteExamsForCourse(courseId: Long)

    // Study Sessions
    @Query("SELECT * FROM study_sessions WHERE profileId = :profileId ORDER BY gregorianEpochDay DESC, id DESC")
    fun observeStudySessions(profileId: Long): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE profileId = :profileId ORDER BY gregorianEpochDay DESC, id DESC")
    suspend fun getStudySessions(profileId: Long): List<StudySessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySession(session: StudySessionEntity): Long

    // Bulk Wipe for Restore
    @Query("DELETE FROM student_profiles")
    suspend fun deleteAllProfiles()

    @Query("DELETE FROM courses WHERE profileId = :profileId")
    suspend fun deleteCoursesForProfile(profileId: Long)

    @Query("DELETE FROM terms WHERE profileId = :profileId AND termNumber > 4")
    suspend fun deleteExtendedTermsForProfile(profileId: Long)

    @Transaction
    suspend fun deleteProfileCurriculum(profileId: Long) {
        // ForeignKey CASCADE deletes course_attempts, class_schedules, and exams for each course.
        deleteCoursesForProfile(profileId)
        deleteExtendedTermsForProfile(profileId)
        val profile = getProfileById(profileId)
        if (profile != null && profile.currentTermNumber > 4) {
            updateProfile(profile.copy(currentTermNumber = 1))
        }
    }

    @Transaction
    suspend fun replaceAllBackupDataAtomically(payload: BackupPayload): Long {
        payload.profiles.forEach { profile ->
            val statusesByTerm = profile.courses
                .groupBy { it.actualTerm }
                .mapValues { (_, courses) -> courses.map { CourseStatus.valueOf(it.status) } }
            if (profile.terms.any { it.termNumber == 5 }) {
                check(TermProgressPolicy.canAddExtendedTerm(5, statusesByTerm)) {
                    "فایل پشتیبان ترم پنجم را پیش از تکمیل ترم‌های ۱ تا ۴ ثبت کرده است"
                }
            }
            if (profile.terms.any { it.termNumber == 6 }) {
                check(TermProgressPolicy.canAddExtendedTerm(6, statusesByTerm)) {
                    "فایل پشتیبان ترم ششم را پیش از تکمیل ترم‌های ۱ تا ۵ ثبت کرده است"
                }
            }
        }
        deleteAllProfiles()
        var firstProfileId = 1L
        payload.profiles.forEachIndexed { idx, p ->
            val pid = insertProfile(
                StudentProfileEntity(
                    firstName = p.firstName,
                    lastName = p.lastName,
                    studentNumber = p.studentNumber,
                    university = p.university,
                    faculty = p.faculty,
                    major = p.major,
                    majorCode = p.majorCode,
                    degreeLevel = p.degreeLevel,
                    admissionType = p.admissionType,
                    entryTerm = p.entryTerm,
                    currentTermNumber = p.currentTermNumber.coerceAtLeast(1),
                    maxCreditsLimit = p.maxCreditsLimit,
                    personalTargetGpa = p.personalTargetGpa,
                    defaultTargetGpa = p.defaultTargetGpa,
                    repeatCoursePolicy = RepeatCoursePolicy.valueOf(p.repeatCoursePolicy),
                    countFailedInRemaining = p.countFailedInRemaining
                )
            )
            if (idx == 0) firstProfileId = pid
            insertTerms(
                p.terms.map {
                    TermEntity(
                        profileId = pid,
                        termNumber = it.termNumber,
                        code = it.code,
                        title = it.title,
                        termType = runCatching { TermType.valueOf(it.termType) }.getOrDefault(
                            if (it.termNumber in 5..6) TermType.EXTENDED
                            else if (it.termNumber >= 7) TermType.SUMMER
                            else TermType.REGULAR
                        )
                    )
                }
            )
            for (c in p.courses) {
                val cid = insertCourse(
                    CourseEntity(
                        profileId = pid,
                        courseCode = c.courseCode,
                        name = c.name,
                        type = CourseType.valueOf(c.type),
                        credits = c.credits,
                        recommendedTerm = c.recommendedTerm,
                        actualTerm = c.actualTerm,
                        status = CourseStatus.valueOf(c.status),
                        grade = c.grade,
                        attemptCount = c.attemptCount,
                        notes = c.notes,
                        professor = c.professor,
                        prerequisites = c.prerequisites
                    )
                )
                c.attempts.forEach { a ->
                    insertAttempt(
                        CourseAttemptEntity(
                            courseId = cid,
                            profileId = pid,
                            termNumber = a.termNumber,
                            attemptNumber = a.attemptNumber,
                            grade = a.grade,
                            status = CourseStatus.valueOf(a.status),
                            recordedAtMillis = a.recordedAtMillis
                        )
                    )
                }
                c.schedules.forEach { s ->
                    insertSchedule(
                        ClassScheduleEntity(
                            profileId = pid,
                            courseId = cid,
                            dayOfWeek = s.dayOfWeek,
                            startMinutes = s.startMinutes,
                            endMinutes = s.endMinutes,
                            location = s.location,
                            instructor = s.instructor,
                            weekParity = runCatching { WeekParity.valueOf(s.weekParity) }.getOrDefault(WeekParity.ALL),
                            specificEpochDay = s.specificEpochDay
                        )
                    )
                }
                c.exams.forEach { e ->
                    insertExam(
                        ExamEntity(
                            profileId = pid,
                            courseId = cid,
                            jalaliYear = e.jalaliYear,
                            jalaliMonth = e.jalaliMonth,
                            jalaliDay = e.jalaliDay,
                            gregorianEpochDay = e.gregorianEpochDay,
                            timeMinutes = e.timeMinutes,
                            seatNumber = e.seatNumber,
                            location = e.location,
                            notes = e.notes
                        )
                    )
                }
            }
            p.studySessions.forEach { st ->
                insertStudySession(
                    StudySessionEntity(
                        profileId = pid,
                        durationMinutes = st.durationMinutes,
                        gregorianEpochDay = st.gregorianEpochDay,
                        notes = st.notes
                    )
                )
            }
        }
        return firstProfileId
    }

    @Transaction
    suspend fun applySmartCoursePlan(
        profileId: Long,
        offerings: List<SmartCourseOffering>,
        targetTermNumber: Int,
        replaceActiveTermInProgress: Boolean
    ): Int {
        val termNum = targetTermNumber.coerceAtLeast(1)
        ensureExtendedTermExists(profileId, termNum)
        val existingCourses = getCourses(profileId)
        val byId = existingCourses.associateBy { it.id }
        val byCode = existingCourses.filter { it.courseCode.isNotBlank() }
            .associateBy { ExcelImportParser.normalizeText(it.courseCode) }
        val byName = existingCourses.associateBy { ExcelImportParser.normalizeText(it.name) }

        val resolvedCourseIds = mutableSetOf<Long>()
        var appliedCount = 0

        for (offer in offerings) {
            val normCode = ExcelImportParser.normalizeText(offer.courseCode)
            val normName = offer.normalizedCourseKey
            val match = offer.matchedCourseId?.let { byId[it] }
                ?: (normCode.takeIf { it.isNotEmpty() }?.let { byCode[it] })
                ?: byName[normName]

            val prereqStr = offer.prerequisites.joinToString("، ")
            val courseId = if (match != null) {
                val updated = match.copy(
                    courseCode = match.courseCode.ifBlank { offer.courseCode },
                    status = CourseStatus.IN_PROGRESS,
                    actualTerm = termNum,
                    grade = null,
                    attemptCount = if (match.attemptCount == 0) 1 else match.attemptCount,
                    professor = offer.instructor.ifBlank { match.professor },
                    prerequisites = match.prerequisites.ifBlank { prereqStr }
                )
                updateCourse(updated)
                match.id
            } else {
                insertCourse(
                    CourseEntity(
                        profileId = profileId,
                        courseCode = offer.courseCode,
                        name = offer.courseName,
                        type = offer.type,
                        credits = offer.credits.coerceIn(1, 6),
                        recommendedTerm = offer.recommendedTerm.coerceAtLeast(1),
                        actualTerm = termNum,
                        status = CourseStatus.IN_PROGRESS,
                        grade = null,
                        attemptCount = 1,
                        professor = offer.instructor,
                        prerequisites = prereqStr
                    )
                )
            }
            resolvedCourseIds += courseId

            // Replace schedules & exams cleanly for this chosen course without duplicating entries
            deleteSchedulesForCourse(courseId)
            for (sess in offer.sessions.filter { it.isValid }) {
                insertSchedule(
                    ClassScheduleEntity(
                        profileId = profileId,
                        courseId = courseId,
                        dayOfWeek = sess.dayOfWeek,
                        startMinutes = sess.startMinutes,
                        endMinutes = sess.endMinutes,
                        location = sess.location,
                        instructor = sess.instructor.ifBlank { offer.instructor },
                        weekParity = sess.weekParity
                    )
                )
            }

            offer.exam?.let { ex ->
                if (ex.hasDate || ex.timeMinutes != null || ex.location.isNotBlank() || ex.seatNumber.isNotBlank()) {
                    deleteExamsForCourse(courseId)
                    val epochDay = ex.resolvedEpochDay
                    val jalaliDate = if (ex.jalaliYear != null && ex.jalaliMonth != null && ex.jalaliDay != null) {
                        Triple(ex.jalaliYear, ex.jalaliMonth, ex.jalaliDay)
                    } else if (epochDay != null) {
                        val j = com.example.domain.calendar.JalaliCalendar.toJalali(java.time.LocalDate.ofEpochDay(epochDay))
                        Triple(j.year, j.month, j.day)
                    } else null

                    insertExam(
                        ExamEntity(
                            profileId = profileId,
                            courseId = courseId,
                            jalaliYear = jalaliDate?.first,
                            jalaliMonth = jalaliDate?.second,
                            jalaliDay = jalaliDate?.third,
                            gregorianEpochDay = epochDay,
                            timeMinutes = ex.timeMinutes,
                            seatNumber = ex.seatNumber,
                            location = ex.location
                        )
                    )
                }
            }
            appliedCount++
        }

        if (replaceActiveTermInProgress) {
            for (existing in existingCourses) {
                if (existing.status == CourseStatus.IN_PROGRESS &&
                    existing.actualTerm == termNum &&
                    existing.id !in resolvedCourseIds
                ) {
                    deleteSchedulesForCourse(existing.id)
                    deleteExamsForCourse(existing.id)
                    updateCourse(existing.copy(status = CourseStatus.NOT_TAKEN, grade = null))
                }
            }
        }

        return appliedCount
    }
}
