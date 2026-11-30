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
import com.example.domain.excel.ExcelImportParser
import com.example.domain.model.CourseStatus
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

    // Courses
    @Query("SELECT * FROM courses WHERE profileId = :profileId ORDER BY actualTerm ASC, id ASC")
    fun observeCourses(profileId: Long): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE profileId = :profileId ORDER BY actualTerm ASC, id ASC")
    suspend fun getCourses(profileId: Long): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE id = :courseId LIMIT 1")
    suspend fun getCourseById(courseId: Long): CourseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Update
    suspend fun updateCourse(course: CourseEntity)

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

    @Transaction
    suspend fun applySmartCoursePlan(
        profileId: Long,
        offerings: List<SmartCourseOffering>,
        targetTermNumber: Int,
        replaceActiveTermInProgress: Boolean
    ): Int {
        val termNum = targetTermNumber.coerceIn(1, 4)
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
                        recommendedTerm = offer.recommendedTerm.coerceIn(1, 4),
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
