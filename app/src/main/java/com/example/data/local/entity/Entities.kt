package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseAttempt
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamInfo
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.StudentProfile
import com.example.domain.model.StudySession
import com.example.domain.model.TermInfo
import com.example.domain.model.TermType
import com.example.domain.model.WeekParity

@Entity(tableName = "student_profiles")
data class StudentProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
)

@Entity(
    tableName = "terms",
    foreignKeys = [
        ForeignKey(
            entity = StudentProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class TermEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val termNumber: Int,
    val code: String,
    val title: String,
    val termType: TermType = TermType.REGULAR
)

@Entity(
    tableName = "courses",
    foreignKeys = [
        ForeignKey(
            entity = StudentProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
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

@Entity(
    tableName = "course_attempts",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId"), Index("profileId")]
)
data class CourseAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val profileId: Long,
    val termNumber: Int,
    val attemptNumber: Int,
    val grade: Double?,
    val status: CourseStatus,
    val recordedAtMillis: Long
)

@Entity(
    tableName = "class_schedules",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId"), Index("profileId")]
)
data class ClassScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val courseId: Long,
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val location: String = "",
    val instructor: String = "",
    val weekParity: WeekParity = WeekParity.ALL,
    val specificEpochDay: Long? = null
)

@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId"), Index("profileId")]
)
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val courseId: Long,
    val jalaliYear: Int? = null,
    val jalaliMonth: Int? = null,
    val jalaliDay: Int? = null,
    val gregorianEpochDay: Long? = null,
    val timeMinutes: Int? = null,
    val seatNumber: String = "",
    val location: String = "",
    val notes: String = ""
)

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = StudentProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId"), Index("courseId")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val courseId: Long? = null,
    val durationMinutes: Int,
    val gregorianEpochDay: Long,
    val notes: String = ""
)

class AcademicConverters {
    @TypeConverter fun fromCourseType(v: CourseType): String = v.name
    @TypeConverter fun toCourseType(v: String): CourseType = CourseType.valueOf(v)

    @TypeConverter fun fromCourseStatus(v: CourseStatus): String = v.name
    @TypeConverter fun toCourseStatus(v: String): CourseStatus = CourseStatus.valueOf(v)

    @TypeConverter fun fromRepeatPolicy(v: RepeatCoursePolicy): String = v.name
    @TypeConverter fun toRepeatPolicy(v: String): RepeatCoursePolicy = RepeatCoursePolicy.valueOf(v)

    @TypeConverter fun fromWeekParity(v: WeekParity): String = v.name
    @TypeConverter fun toWeekParity(v: String): WeekParity = WeekParity.valueOf(v)

    @TypeConverter fun fromTermType(v: TermType): String = v.name
    @TypeConverter fun toTermType(v: String): TermType =
        runCatching { TermType.valueOf(v) }.getOrDefault(TermType.REGULAR)
}

fun StudentProfileEntity.toDomain() = StudentProfile(
    id = id,
    firstName = firstName,
    lastName = lastName,
    studentNumber = studentNumber,
    university = university,
    faculty = faculty,
    major = major,
    majorCode = majorCode,
    degreeLevel = degreeLevel,
    admissionType = admissionType,
    entryTerm = entryTerm,
    currentTermNumber = currentTermNumber,
    maxCreditsLimit = maxCreditsLimit,
    personalTargetGpa = personalTargetGpa,
    defaultTargetGpa = defaultTargetGpa,
    repeatCoursePolicy = repeatCoursePolicy,
    countFailedInRemaining = countFailedInRemaining
)

fun StudentProfile.toEntity() = StudentProfileEntity(
    id = id,
    firstName = firstName,
    lastName = lastName,
    studentNumber = studentNumber,
    university = university,
    faculty = faculty,
    major = major,
    majorCode = majorCode,
    degreeLevel = degreeLevel,
    admissionType = admissionType,
    entryTerm = entryTerm,
    currentTermNumber = currentTermNumber,
    maxCreditsLimit = maxCreditsLimit,
    personalTargetGpa = personalTargetGpa,
    defaultTargetGpa = defaultTargetGpa,
    repeatCoursePolicy = repeatCoursePolicy,
    countFailedInRemaining = countFailedInRemaining
)

fun TermEntity.toDomain() = TermInfo(id, profileId, termNumber, code, title, termType)
fun TermInfo.toEntity() = TermEntity(id, profileId, termNumber, code, title, termType)

fun CourseEntity.toDomain() = Course(
    id, profileId, courseCode, name, type, credits, recommendedTerm, actualTerm, status, grade, attemptCount, notes, professor, prerequisites
)
fun Course.toEntity() = CourseEntity(
    id, profileId, courseCode, name, type, credits, recommendedTerm, actualTerm, status, grade, attemptCount, notes, professor, prerequisites
)

fun CourseAttemptEntity.toDomain() = CourseAttempt(
    id, courseId, profileId, termNumber, attemptNumber, grade, status, recordedAtMillis
)
fun CourseAttempt.toEntity() = CourseAttemptEntity(
    id, courseId, profileId, termNumber, attemptNumber, grade, status, recordedAtMillis
)

fun ClassScheduleEntity.toDomain() = ClassSchedule(
    id, profileId, courseId, dayOfWeek, startMinutes, endMinutes, location, instructor, weekParity, specificEpochDay
)
fun ClassSchedule.toEntity() = ClassScheduleEntity(
    id, profileId, courseId, dayOfWeek, startMinutes, endMinutes, location, instructor, weekParity, specificEpochDay
)

fun ExamEntity.toDomain() = ExamInfo(
    id, profileId, courseId, jalaliYear, jalaliMonth, jalaliDay, gregorianEpochDay, timeMinutes, seatNumber, location, notes
)
fun ExamInfo.toEntity() = ExamEntity(
    id, profileId, courseId, jalaliYear, jalaliMonth, jalaliDay, gregorianEpochDay, timeMinutes, seatNumber, location, notes
)

fun StudySessionEntity.toDomain() = StudySession(
    id, profileId, courseId, durationMinutes, gregorianEpochDay, notes
)
fun StudySession.toEntity() = StudySessionEntity(
    id, profileId, courseId, durationMinutes, gregorianEpochDay, notes
)
