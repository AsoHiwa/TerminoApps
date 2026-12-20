package com.example.domain.calculator

import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.CategoryProgress
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseAttempt
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.DashboardSummary
import com.example.domain.model.ExamCountdownItem
import com.example.domain.model.ExamInfo
import com.example.domain.model.GoalStatus
import com.example.domain.model.GpaGoalResult
import com.example.domain.model.GpaLevel
import com.example.domain.model.ReminderSettings
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.ScheduleConflict
import com.example.domain.model.SimulationRow
import com.example.domain.model.StudentProfile
import com.example.domain.model.TermCatalog
import com.example.domain.model.TermInfo
import com.example.domain.model.TermStats
import com.example.domain.model.WeekParity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

data class ReminderTrigger(
    val requestCodeOffset: Int,
    val title: String,
    val message: String,
    val triggerAtMillis: Long,
    val channelType: ReminderChannelType
)

enum class ReminderChannelType {
    EXAM,
    CLASS,
    GRADE
}

object AcademicCalculator {

    const val TOTAL_CURRICULUM_CREDITS = 71
    const val MIN_CREDIT_LIMIT = 12
    const val DEFAULT_MAX_CREDIT_LIMIT = 20
    const val HONOR_MAX_CREDIT_LIMIT = 24
    const val PASSING_GRADE = 10.0

    fun isValidGrade(grade: Double?): Boolean {
        if (grade == null) return true
        return !grade.isNaN() && !grade.isInfinite() && grade in 0.0..20.0
    }

    fun deriveStatusFromGrade(grade: Double?, currentStatus: CourseStatus): CourseStatus {
        if (grade == null) {
            return if (currentStatus == CourseStatus.PASSED || currentStatus == CourseStatus.FAILED) {
                CourseStatus.IN_PROGRESS
            } else {
                currentStatus
            }
        }
        require(isValidGrade(grade)) { "نمره باید بین ۰ تا ۲۰ باشد" }
        return if (grade >= PASSING_GRADE) CourseStatus.PASSED else CourseStatus.FAILED
    }

    fun getGpaLevel(gpa: Double?): GpaLevel {
        if (gpa == null || gpa.isNaN()) return GpaLevel.NONE
        return when {
            gpa >= 17.0 -> GpaLevel.A
            gpa >= 15.0 -> GpaLevel.B
            gpa >= 12.0 -> GpaLevel.C
            else -> GpaLevel.D
        }
    }

    fun calculateWeightedGpa(items: List<Pair<Double, Int>>): Double? {
        val valid = items.filter { it.second > 0 && isValidGrade(it.first) }
        val totalCredits = valid.sumOf { it.second }
        if (totalCredits <= 0) return null
        val totalPoints = valid.sumOf { it.first * it.second }
        return totalPoints / totalCredits
    }

    fun calculateTermStats(
        termNumber: Int,
        courses: List<Course>
    ): TermStats {
        val termCourses = courses.filter { it.actualTerm == termNumber }
        val totalCredits = termCourses.sumOf { it.credits }
        val gradedPairs = termCourses.mapNotNull { c ->
            val g = c.grade
            if (g != null && isValidGrade(g)) g to c.credits else null
        }
        val gradedCredits = gradedPairs.sumOf { it.second }
        val gpa = calculateWeightedGpa(gradedPairs)
        val passedCredits = termCourses.filter { it.status == CourseStatus.PASSED }.sumOf { it.credits }
        val failedCredits = termCourses.filter { it.status == CourseStatus.FAILED }.sumOf { it.credits }
        val inProgressCredits = termCourses.filter { it.status == CourseStatus.IN_PROGRESS }.sumOf { it.credits }
        val isProbation = gpa != null && gpa < 12.0
        return TermStats(
            termNumber = termNumber,
            totalCredits = totalCredits,
            gradedCredits = gradedCredits,
            passedCredits = passedCredits,
            failedCredits = failedCredits,
            inProgressCredits = inProgressCredits,
            gpa = gpa,
            isProbation = isProbation,
            level = getGpaLevel(gpa)
        )
    }

    fun calculateCumulativeGpa(
        courses: List<Course>,
        attempts: List<CourseAttempt>,
        repeatPolicy: RepeatCoursePolicy
    ): Double? {
        if (repeatPolicy == RepeatCoursePolicy.LATEST_ONLY) {
            val gradedPairs = courses.mapNotNull { c ->
                val g = c.grade
                if (g != null && isValidGrade(g)) g to c.credits else null
            }
            return calculateWeightedGpa(gradedPairs)
        }

        // ALL_ATTEMPTS: combine historical attempts per course + current course grade if not duplicated
        val courseMap = courses.associateBy { it.id }
        val attemptsByCourse = attempts.groupBy { it.courseId }
        val pairs = mutableListOf<Pair<Double, Int>>()

        for (course in courses) {
            val courseAttempts = attemptsByCourse[course.id].orEmpty()
                .filter { it.grade != null && isValidGrade(it.grade) }
            if (courseAttempts.isNotEmpty()) {
                courseAttempts.forEach { attempt ->
                    pairs += attempt.grade!! to course.credits
                }
                val currentGrade = course.grade
                val alreadyInAttempts = currentGrade != null &&
                    courseAttempts.any { it.attemptNumber == course.attemptCount && it.grade == currentGrade }
                if (currentGrade != null && isValidGrade(currentGrade) && !alreadyInAttempts && course.attemptCount > courseAttempts.maxOf { it.attemptNumber }) {
                    pairs += currentGrade to course.credits
                }
            } else if (course.grade != null && isValidGrade(course.grade)) {
                pairs += course.grade to course.credits
            }
        }
        // In case an attempt references a course in map
        attempts.filter { it.courseId !in courseMap && it.grade != null }.forEach {
            // Ignored orphaned attempts
        }
        return calculateWeightedGpa(pairs)
    }

    fun calculateRemainingCredits(
        courses: List<Course>,
        countFailedInRemaining: Boolean
    ): Int {
        return courses.sumOf { course ->
            when (course.status) {
                CourseStatus.PASSED -> 0
                CourseStatus.FAILED -> if (countFailedInRemaining) course.credits else 0
                CourseStatus.NOT_TAKEN, CourseStatus.IN_PROGRESS -> course.credits
            }
        }
    }

    fun calculateProgressPercent(
        passedCredits: Int,
        totalCurriculumCredits: Int = TOTAL_CURRICULUM_CREDITS
    ): Double {
        if (totalCurriculumCredits <= 0) return 0.0
        return ((passedCredits.toDouble() / totalCurriculumCredits.toDouble()) * 100.0)
            .coerceIn(0.0, 100.0)
    }

    fun calculateMaxAllowedCredits(
        previousTermGpa: Double?,
        configuredLimit: Int
    ): Pair<Int, Boolean> {
        val canExpand = previousTermGpa != null && previousTermGpa >= 17.0
        val upperBound = if (canExpand) HONOR_MAX_CREDIT_LIMIT else DEFAULT_MAX_CREDIT_LIMIT
        val clamped = configuredLimit.coerceIn(MIN_CREDIT_LIMIT, upperBound)
        return clamped to canExpand
    }

    /**
     * Goal GPA calculator based on total curriculum credits (default 71).
     * Uses graded courses for currentTotalPoints & currentGradedCredits.
     */
    fun calculateGpaGoal(
        title: String,
        targetGpa: Double,
        courses: List<Course>,
        totalCurriculumCredits: Int = TOTAL_CURRICULUM_CREDITS
    ): GpaGoalResult {
        val gradedCourses = courses.filter { it.grade != null && isValidGrade(it.grade) }
        val gradedCredits = gradedCourses.sumOf { it.credits }
        val currentTotalPoints = gradedCourses.sumOf { (it.grade ?: 0.0) * it.credits }
        val effectiveTotalCredits = max(totalCurriculumCredits, gradedCredits)
        val requiredTotalPoints = targetGpa * effectiveTotalCredits
        val remainingPointsNeeded = requiredTotalPoints - currentTotalPoints
        val remainingUngradedCredits = (effectiveTotalCredits - gradedCredits).coerceAtLeast(0)

        val requiredAverage: Double?
        val status: GoalStatus

        when {
            remainingUngradedCredits == 0 -> {
                requiredAverage = null
                status = if (remainingPointsNeeded <= 1e-6) {
                    GoalStatus.REACHED
                } else {
                    GoalStatus.IMPOSSIBLE
                }
            }
            remainingPointsNeeded <= 0.0 -> {
                requiredAverage = 0.0
                status = GoalStatus.REACHED
            }
            else -> {
                val avg = remainingPointsNeeded / remainingUngradedCredits.toDouble()
                requiredAverage = avg
                status = if (avg > 20.0) GoalStatus.IMPOSSIBLE else GoalStatus.POSSIBLE
            }
        }

        return GpaGoalResult(
            title = title,
            targetGpa = targetGpa,
            requiredTotalPoints = requiredTotalPoints,
            currentTotalPoints = currentTotalPoints,
            remainingPointsNeeded = remainingPointsNeeded,
            remainingUngradedCredits = remainingUngradedCredits,
            requiredAverageGrade = requiredAverage,
            status = status
        )
    }

    fun buildSimulationTable(
        courses: List<Course>,
        personalTargetGpa: Double,
        totalCurriculumCredits: Int = TOTAL_CURRICULUM_CREDITS
    ): List<SimulationRow> {
        val gradedCourses = courses.filter { it.grade != null && isValidGrade(it.grade) }
        val gradedCredits = gradedCourses.sumOf { it.credits }
        val currentPoints = gradedCourses.sumOf { (it.grade ?: 0.0) * it.credits }
        val effectiveTotalCredits = max(totalCurriculumCredits, gradedCredits)
        val remainingUngraded = (effectiveTotalCredits - gradedCredits).coerceAtLeast(0)

        return (12..20).map { assumed ->
            val projectedGpa = if (effectiveTotalCredits > 0) {
                (currentPoints + assumed * remainingUngraded) / effectiveTotalCredits.toDouble()
            } else {
                null
            }
            val level = getGpaLevel(projectedGpa)
            val delta = projectedGpa?.let { it - personalTargetGpa }
            SimulationRow(
                assumedGrade = assumed,
                projectedGpa = projectedGpa,
                level = level,
                deltaFromPersonalTarget = delta
            )
        }
    }

    fun detectScheduleConflicts(
        schedules: List<ClassSchedule>,
        courseNamesById: Map<Long, String>
    ): List<ScheduleConflict> {
        val conflicts = mutableListOf<ScheduleConflict>()
        for (i in schedules.indices) {
            for (j in i + 1 until schedules.size) {
                val a = schedules[i]
                val b = schedules[j]
                val sameOccurrenceDay = when {
                    a.specificEpochDay != null && b.specificEpochDay != null ->
                        a.specificEpochDay == b.specificEpochDay
                    a.specificEpochDay != null ->
                        JalaliCalendar.toIranianDayIndex(
                            LocalDate.ofEpochDay(a.specificEpochDay).dayOfWeek
                        ) == b.dayOfWeek
                    b.specificEpochDay != null ->
                        JalaliCalendar.toIranianDayIndex(
                            LocalDate.ofEpochDay(b.specificEpochDay).dayOfWeek
                        ) == a.dayOfWeek
                    else -> a.dayOfWeek == b.dayOfWeek
                }
                if (!sameOccurrenceDay) continue
                val parityOverlaps = a.weekParity == WeekParity.ALL ||
                    a.specificEpochDay != null ||
                    b.specificEpochDay != null ||
                    b.weekParity == WeekParity.ALL ||
                    a.weekParity == b.weekParity
                if (!parityOverlaps) continue
                // Standard half-open interval overlap: [start, end)
                if (a.startMinutes < b.endMinutes && b.startMinutes < a.endMinutes) {
                    conflicts += ScheduleConflict(
                        first = a,
                        second = b,
                        firstCourseName = courseNamesById[a.courseId] ?: "درس نامشخص",
                        secondCourseName = courseNamesById[b.courseId] ?: "درس نامشخص",
                        dayOfWeek = a.dayOfWeek
                    )
                }
            }
        }
        return conflicts
    }

    fun buildExamCountdownList(
        exams: List<ExamInfo>,
        coursesById: Map<Long, Course>,
        todayEpochDay: Long
    ): Pair<List<ExamCountdownItem>, List<ExamCountdownItem>> {
        val items = exams.mapNotNull { exam ->
            val course = coursesById[exam.courseId] ?: return@mapNotNull null
            val epoch = exam.gregorianEpochDay
            val daysRemaining = epoch?.minus(todayEpochDay)
            val isPast = daysRemaining != null && daysRemaining < 0
            ExamCountdownItem(
                exam = exam,
                course = course,
                daysRemaining = daysRemaining,
                isPast = isPast,
                daysGapFromPrevious = null
            )
        }

        val dated = items.filter { it.exam.hasDate }
            .sortedWith(
                compareBy<ExamCountdownItem> { it.exam.gregorianEpochDay ?: Long.MAX_VALUE }
                    .thenBy { it.exam.timeMinutes ?: Int.MAX_VALUE }
            )
            .let { sorted ->
                sorted.mapIndexed { index, item ->
                    val gap = if (index == 0) {
                        null
                    } else {
                        val prevEpoch = sorted[index - 1].exam.gregorianEpochDay
                        val curEpoch = item.exam.gregorianEpochDay
                        if (prevEpoch != null && curEpoch != null) curEpoch - prevEpoch else null
                    }
                    item.copy(daysGapFromPrevious = gap)
                }
            }

        val undated = items.filter { !it.exam.hasDate }
            .sortedBy { it.course.name }

        return dated to undated
    }

    fun calculateExamReminderTriggers(
        exam: ExamInfo,
        courseName: String,
        settings: ReminderSettings,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ReminderTrigger> {
        if (!exam.hasDate) return emptyList()
        val epochDay = exam.gregorianEpochDay ?: return emptyList()
        val examDate = LocalDate.ofEpochDay(epochDay)
        val timeMins = exam.timeMinutes ?: (9 * 60)
        val examTime = LocalTime.of((timeMins / 60).coerceIn(0, 23), (timeMins % 60).coerceIn(0, 59))
        val examDateTime = LocalDateTime.of(examDate, examTime)
        val examMillis = examDateTime.atZone(zoneId).toInstant().toEpochMilli()

        // Never schedule alarms for past exams
        if (examMillis <= nowMillis) return emptyList()

        val triggers = mutableListOf<ReminderTrigger>()
        val seatSuffix = if (exam.seatNumber.isNotBlank()) " | صندلی ${exam.seatNumber}" else ""

        if (settings.examRemindersEnabled) {
            val candidates = listOf(
                Triple(1, examDateTime.minusDays(7), "۷ روز تا امتحان $courseName"),
                Triple(2, examDateTime.minusDays(3), "۳ روز تا امتحان $courseName"),
                Triple(3, examDateTime.minusDays(1), "فردا امتحان $courseName$seatSuffix"),
                Triple(4, LocalDateTime.of(examDate.minusDays(1), LocalTime.of(20, 0)), "امشب مرور نهایی $courseName$seatSuffix"),
                Triple(5, examDateTime.minusHours(2), "۲ ساعت تا امتحان $courseName$seatSuffix")
            )
            for ((offset, dt, msg) in candidates) {
                val millis = dt.atZone(zoneId).toInstant().toEpochMilli()
                if (millis > nowMillis) {
                    triggers += ReminderTrigger(
                        requestCodeOffset = offset,
                        title = "یادآوری امتحان: $courseName",
                        message = msg,
                        triggerAtMillis = millis,
                        channelType = ReminderChannelType.EXAM
                    )
                }
            }
        }

        if (settings.gradeRemindersEnabled) {
            val gradeDt = examDateTime.plusDays(settings.gradeReminderDaysAfter.toLong()).withHour(18).withMinute(0)
            val gradeMillis = gradeDt.atZone(zoneId).toInstant().toEpochMilli()
            if (gradeMillis > nowMillis) {
                triggers += ReminderTrigger(
                    requestCodeOffset = 6,
                    title = "ثبت نمره: $courseName",
                    message = "اگر نمره درس $courseName اعلام شده است، آن را در چارت ثبت کنید.",
                    triggerAtMillis = gradeMillis,
                    channelType = ReminderChannelType.GRADE
                )
            }
        }

        return triggers
    }

    fun buildDashboardSummary(
        profile: StudentProfile,
        courses: List<Course>,
        attempts: List<CourseAttempt>,
        exams: List<ExamInfo>,
        todayEpochDay: Long,
        terms: List<TermInfo> = emptyList()
    ): DashboardSummary {
        val termsByNumber = terms.associateBy { it.termNumber }
        val allTermNumbers = ((1..4) + terms.map { it.termNumber } + courses.map { it.actualTerm } + profile.currentTermNumber)
            .filter { it >= 1 }
            .distinct()
            .sortedWith(compareBy<Int> { TermCatalog.sortKey(termsByNumber[it], it) }.thenBy { it })
        val termStats = allTermNumbers.map { term -> calculateTermStats(term, courses) }
        val currentIdx = termStats.indexOfFirst { it.termNumber == profile.currentTermNumber }
        val currentTermStats = if (currentIdx >= 0) termStats[currentIdx] else calculateTermStats(profile.currentTermNumber, courses)
        val previousTermStats = if (currentIdx > 0) termStats[currentIdx - 1] else null

        val cumulativeGpa = calculateCumulativeGpa(courses, attempts, profile.repeatCoursePolicy)
        val cumulativeLevel = getGpaLevel(cumulativeGpa)

        val passedCredits = courses.filter { it.status == CourseStatus.PASSED }.sumOf { it.credits }
        val failedCredits = courses.filter { it.status == CourseStatus.FAILED }.sumOf { it.credits }
        val inProgressCredits = courses.filter { it.status == CourseStatus.IN_PROGRESS }.sumOf { it.credits }
        val notTakenCredits = courses.filter { it.status == CourseStatus.NOT_TAKEN }.sumOf { it.credits }
        val remainingCredits = calculateRemainingCredits(courses, profile.countFailedInRemaining)
        val totalCurriculumCredits = courses.sumOf { it.credits }.coerceAtLeast(TOTAL_CURRICULUM_CREDITS)
        val progressPercent = calculateProgressPercent(passedCredits, totalCurriculumCredits)

        val currentTermCourses = courses.filter { it.actualTerm == profile.currentTermNumber }
        val currentTermSelectedCredits = currentTermCourses
            .filter { it.status != CourseStatus.NOT_TAKEN }
            .sumOf { it.credits }
        val ungradedCount = currentTermCourses.count { it.grade == null && it.status == CourseStatus.IN_PROGRESS }

        val gradedCourses = courses.filter { it.grade != null }
        val highestGrade = gradedCourses.maxByOrNull { it.grade!! }?.let { it.name to it.grade!! }
        val lowestGrade = gradedCourses.minByOrNull { it.grade!! }?.let { it.name to it.grade!! }

        val (maxAllowedCredits, canExpandTo24) = calculateMaxAllowedCredits(
            previousTermGpa = previousTermStats?.gpa,
            configuredLimit = profile.maxCreditsLimit
        )

        val coursesById = courses.associateBy { it.id }
        val (datedExams, undatedExams) = buildExamCountdownList(exams, coursesById, todayEpochDay)
        val nextExam = datedExams.firstOrNull { !it.isPast }

        val categoryProgress = CourseType.entries.map { type ->
            val ofType = courses.filter { it.type == type }
            CategoryProgress(
                type = type,
                totalCredits = ofType.sumOf { it.credits },
                passedCredits = ofType.filter { it.status == CourseStatus.PASSED }.sumOf { it.credits },
                inProgressCredits = ofType.filter { it.status == CourseStatus.IN_PROGRESS }.sumOf { it.credits },
                failedCredits = ofType.filter { it.status == CourseStatus.FAILED }.sumOf { it.credits },
                notTakenCredits = ofType.filter { it.status == CourseStatus.NOT_TAKEN }.sumOf { it.credits }
            )
        }

        val goals = listOf(
            calculateGpaGoal("هدف عالی (A)", 17.0, courses, totalCurriculumCredits),
            calculateGpaGoal("هدف خوب (B)", 15.0, courses, totalCurriculumCredits),
            calculateGpaGoal("حداقل قبولی (C)", 12.0, courses, totalCurriculumCredits),
            calculateGpaGoal(
                "هدف شخصی (${((profile.personalTargetGpa * 1000).roundToInt() / 1000.0)})",
                profile.personalTargetGpa,
                courses,
                totalCurriculumCredits
            )
        )

        return DashboardSummary(
            cumulativeGpa = cumulativeGpa,
            cumulativeLevel = cumulativeLevel,
            currentTermStats = currentTermStats,
            allTermStats = termStats,
            passedCredits = passedCredits,
            failedCredits = failedCredits,
            inProgressCredits = inProgressCredits,
            notTakenCredits = notTakenCredits,
            remainingCredits = remainingCredits,
            totalCurriculumCredits = totalCurriculumCredits,
            progressPercent = progressPercent,
            currentTermCourseCount = currentTermCourses.size,
            currentTermSelectedCredits = currentTermSelectedCredits,
            ungradedCoursesCount = ungradedCount,
            highestGrade = highestGrade,
            lowestGrade = lowestGrade,
            maxAllowedCredits = maxAllowedCredits,
            canExpandTo24Credits = canExpandTo24,
            isOverCreditLimit = currentTermSelectedCredits > maxAllowedCredits,
            nextExam = nextExam,
            undatedExamsCount = undatedExams.size,
            categoryProgress = categoryProgress,
            goalResults = goals
        )
    }
}
