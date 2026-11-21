package com.example

import com.example.data.export.XlsxCodec
import com.example.data.local.seed.SeedData
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseAttempt
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.ExamInfo
import com.example.domain.model.GoalStatus
import com.example.domain.model.GpaLevel
import com.example.domain.model.ReminderSettings
import com.example.domain.model.RepeatCoursePolicy
import com.example.domain.model.WeekParity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class AcademicCalculatorTest {

    private fun sampleCourse(
        id: Long,
        name: String = "درس $id",
        credits: Int = 3,
        term: Int = 1,
        status: CourseStatus = CourseStatus.IN_PROGRESS,
        grade: Double? = null,
        attemptCount: Int = 1
    ) = Course(
        id = id,
        profileId = 1L,
        name = name,
        type = CourseType.SPECIALIZED,
        credits = credits,
        recommendedTerm = term,
        actualTerm = term,
        status = status,
        grade = grade,
        attemptCount = attemptCount
    )

    // ==================== 1. Seed Integrity ====================

    @Test
    fun `seed data has exact course counts and credit sums per term and total 33 courses 71 credits`() {
        val specs = SeedData.curriculumSpecs
        val t1 = specs.filter { it.termNumber == 1 }
        val t2 = specs.filter { it.termNumber == 2 }
        val t3 = specs.filter { it.termNumber == 3 }
        val t4 = specs.filter { it.termNumber == 4 }

        assertEquals(9, t1.size)
        assertEquals(18, t1.sumOf { it.credits })
        assertTrue(t1.all { it.status == CourseStatus.IN_PROGRESS })

        assertEquals(9, t2.size)
        assertEquals(18, t2.sumOf { it.credits })
        assertTrue(t2.all { it.status == CourseStatus.NOT_TAKEN })

        assertEquals(8, t3.size)
        assertEquals(18, t3.sumOf { it.credits })
        assertTrue(t3.all { it.status == CourseStatus.NOT_TAKEN })

        assertEquals(7, t4.size)
        assertEquals(17, t4.sumOf { it.credits })
        assertTrue(t4.all { it.status == CourseStatus.NOT_TAKEN })

        assertEquals(33, specs.size)
        assertEquals(71, specs.sumOf { it.credits })

        // Distinct keys for Term 3 and Term 4 electives
        val elec3 = t3.first { it.type == CourseType.ELECTIVE }
        val elec4 = t4.first { it.type == CourseType.ELECTIVE }
        assertNotEquals(elec3.seedKey, elec4.seedKey)

        // Term 1 schedules have zero conflicts
        val t1Schedules = specs.mapIndexedNotNull { idx, spec ->
            spec.schedule?.let {
                ClassSchedule(
                    id = idx.toLong() + 1,
                    profileId = 1L,
                    courseId = idx.toLong() + 1,
                    dayOfWeek = it.dayOfWeek,
                    startMinutes = it.startMinutes,
                    endMinutes = it.endMinutes,
                    location = it.location,
                    instructor = it.instructor
                )
            }
        }
        val names = specs.mapIndexed { idx, spec -> (idx.toLong() + 1) to spec.name }.toMap()
        assertTrue(AcademicCalculator.detectScheduleConflicts(t1Schedules, names).isEmpty())
    }

    // ==================== 2. Grade Boundaries & Validation ====================

    @Test
    fun `grade boundaries 0, 9_99, 10, 20 and out-of-range validation`() {
        assertTrue(AcademicCalculator.isValidGrade(0.0))
        assertTrue(AcademicCalculator.isValidGrade(9.99))
        assertTrue(AcademicCalculator.isValidGrade(10.0))
        assertTrue(AcademicCalculator.isValidGrade(20.0))
        assertTrue(AcademicCalculator.isValidGrade(null))

        assertFalse(AcademicCalculator.isValidGrade(-0.01))
        assertFalse(AcademicCalculator.isValidGrade(20.01))
        assertFalse(AcademicCalculator.isValidGrade(Double.NaN))

        assertEquals(CourseStatus.FAILED, AcademicCalculator.deriveStatusFromGrade(0.0, CourseStatus.IN_PROGRESS))
        assertEquals(CourseStatus.FAILED, AcademicCalculator.deriveStatusFromGrade(9.99, CourseStatus.IN_PROGRESS))
        assertEquals(CourseStatus.PASSED, AcademicCalculator.deriveStatusFromGrade(10.0, CourseStatus.IN_PROGRESS))
        assertEquals(CourseStatus.PASSED, AcademicCalculator.deriveStatusFromGrade(20.0, CourseStatus.IN_PROGRESS))
        assertEquals(CourseStatus.IN_PROGRESS, AcademicCalculator.deriveStatusFromGrade(null, CourseStatus.PASSED))
    }

    // ==================== 3. Term GPA, Empty Grades, Division by Zero, Probation ====================

    @Test
    fun `term GPA ignores ungraded courses and prevents division by zero`() {
        val ungradedOnly = listOf(
            sampleCourse(1, credits = 3, grade = null),
            sampleCourse(2, credits = 2, grade = null)
        )
        val statsEmpty = AcademicCalculator.calculateTermStats(1, ungradedOnly)
        assertNull(statsEmpty.gpa)
        assertFalse(statsEmpty.isProbation)
        assertEquals(GpaLevel.NONE, statsEmpty.level)
        assertEquals("—", DigitFormatter.formatGpa(statsEmpty.gpa, true))

        val mixed = listOf(
            sampleCourse(1, credits = 3, status = CourseStatus.PASSED, grade = 18.0),
            sampleCourse(2, credits = 1, status = CourseStatus.PASSED, grade = 14.0),
            sampleCourse(3, credits = 2, status = CourseStatus.IN_PROGRESS, grade = null)
        )
        val statsMixed = AcademicCalculator.calculateTermStats(1, mixed)
        // (18*3 + 14*1) / (3+1) = 68 / 4 = 17.0
        assertEquals(17.0, statsMixed.gpa!!, 0.0001)
        assertEquals(GpaLevel.A, statsMixed.level)
        assertFalse(statsMixed.isProbation)
    }

    @Test
    fun `probation triggers when term GPA is strictly below 12`() {
        val courses = listOf(
            sampleCourse(1, credits = 2, status = CourseStatus.PASSED, grade = 11.99)
        )
        val stats = AcademicCalculator.calculateTermStats(1, courses)
        assertTrue(stats.isProbation)
        assertEquals(GpaLevel.D, stats.level)
    }

    @Test
    fun `gpa level classification covers A B C D`() {
        assertEquals(GpaLevel.A, AcademicCalculator.getGpaLevel(17.0))
        assertEquals(GpaLevel.A, AcademicCalculator.getGpaLevel(20.0))
        assertEquals(GpaLevel.B, AcademicCalculator.getGpaLevel(16.99))
        assertEquals(GpaLevel.B, AcademicCalculator.getGpaLevel(15.0))
        assertEquals(GpaLevel.C, AcademicCalculator.getGpaLevel(14.99))
        assertEquals(GpaLevel.C, AcademicCalculator.getGpaLevel(12.0))
        assertEquals(GpaLevel.D, AcademicCalculator.getGpaLevel(11.99))
        assertEquals(GpaLevel.D, AcademicCalculator.getGpaLevel(0.0))
    }

    // ==================== 4. Cumulative GPA & Repeat Course Policy ====================

    @Test
    fun `cumulative GPA respects LATEST_ONLY vs ALL_ATTEMPTS repeat policies`() {
        val c1 = sampleCourse(1, credits = 3, status = CourseStatus.PASSED, grade = 16.0, attemptCount = 2)
        val c2 = sampleCourse(2, credits = 2, status = CourseStatus.PASSED, grade = 19.0, attemptCount = 1)
        val attempts = listOf(
            CourseAttempt(1, 1, 1, 1, 1, 8.0, CourseStatus.FAILED, 100L),
            CourseAttempt(2, 1, 1, 2, 2, 16.0, CourseStatus.PASSED, 200L),
            CourseAttempt(3, 2, 1, 1, 1, 19.0, CourseStatus.PASSED, 300L)
        )

        val latestOnly = AcademicCalculator.calculateCumulativeGpa(listOf(c1, c2), attempts, RepeatCoursePolicy.LATEST_ONLY)
        // (16*3 + 19*2) / 5 = (48 + 38) / 5 = 17.2
        assertEquals(17.2, latestOnly!!, 0.0001)

        val allAttempts = AcademicCalculator.calculateCumulativeGpa(listOf(c1, c2), attempts, RepeatCoursePolicy.ALL_ATTEMPTS)
        // (8*3 + 16*3 + 19*2) / (3 + 3 + 2) = (24 + 48 + 38) / 8 = 110 / 8 = 13.75
        assertEquals(13.75, allAttempts!!, 0.0001)
    }

    // ==================== 5. Remaining Credits, Progress, Credit Limit ====================

    @Test
    fun `remaining credits and progress percent calculations`() {
        val courses = listOf(
            sampleCourse(1, credits = 18, status = CourseStatus.PASSED, grade = 16.0),
            sampleCourse(2, credits = 3, status = CourseStatus.FAILED, grade = 8.0),
            sampleCourse(3, credits = 10, status = CourseStatus.IN_PROGRESS, grade = null),
            sampleCourse(4, credits = 40, status = CourseStatus.NOT_TAKEN, grade = null)
        )

        assertEquals(53, AcademicCalculator.calculateRemainingCredits(courses, countFailedInRemaining = true))
        assertEquals(50, AcademicCalculator.calculateRemainingCredits(courses, countFailedInRemaining = false))

        val progress = AcademicCalculator.calculateProgressPercent(passedCredits = 18, totalCurriculumCredits = 71)
        assertEquals(18.0 / 71.0 * 100.0, progress, 0.001)
    }

    @Test
    fun `credit limit expands to 24 only when previous term GPA is 17 or higher`() {
        val (normalLimit, canExpandLow) = AcademicCalculator.calculateMaxAllowedCredits(16.9, 24)
        assertFalse(canExpandLow)
        assertEquals(20, normalLimit)

        val (honorLimit, canExpandHigh) = AcademicCalculator.calculateMaxAllowedCredits(17.0, 24)
        assertTrue(canExpandHigh)
        assertEquals(24, honorLimit)

        val (minClamped, _) = AcademicCalculator.calculateMaxAllowedCredits(null, 8)
        assertEquals(12, minClamped)
    }

    // ==================== 6. GPA Goal Calculator ====================

    @Test
    fun `goal calculator detects possible, reached, impossible, and zero remaining credits`() {
        // 30 credits graded at 19.0 => points = 570. Total = 71, remaining = 41
        val courses = listOf(
            sampleCourse(1, credits = 30, status = CourseStatus.PASSED, grade = 19.0),
            sampleCourse(2, credits = 41, status = CourseStatus.NOT_TAKEN, grade = null)
        )
        // Goal 12: required = 12 * 71 = 852, needed = 282, avg = 282 / 41 = 6.878 => POSSIBLE
        val g12 = AcademicCalculator.calculateGpaGoal("C", 12.0, courses, 71)
        assertEquals(GoalStatus.POSSIBLE, g12.status)
        assertEquals(282.0 / 41.0, g12.requiredAverageGrade!!, 0.001)

        // Goal REACHED: 40 credits at 20.0 => 800 pts, goal 11 * 71 = 781 => deficit = -19 => REACHED
        val reachedCourses = listOf(
            sampleCourse(1, credits = 40, status = CourseStatus.PASSED, grade = 20.0),
            sampleCourse(2, credits = 31, status = CourseStatus.NOT_TAKEN, grade = null)
        )
        val gReached = AcademicCalculator.calculateGpaGoal("Easy", 11.0, reachedCourses, 71)
        assertEquals(GoalStatus.REACHED, gReached.status)
        assertEquals(0.0, gReached.requiredAverageGrade!!, 0.001)

        // Goal IMPOSSIBLE: 50 credits at 12.0 => 600 pts, target 18.507 * 71 = 1313.997, needed = 713.997 / 21 = 33.99 > 20
        val lowCourses = listOf(
            sampleCourse(1, credits = 50, status = CourseStatus.PASSED, grade = 12.0),
            sampleCourse(2, credits = 21, status = CourseStatus.NOT_TAKEN, grade = null)
        )
        val gImpossible = AcademicCalculator.calculateGpaGoal("Personal", 18.507, lowCourses, 71)
        assertEquals(GoalStatus.IMPOSSIBLE, gImpossible.status)
        assertTrue(gImpossible.requiredAverageGrade!! > 20.0)

        // Zero remaining ungraded credits (all 71 graded) -> no division by zero!
        val allGraded = listOf(sampleCourse(1, credits = 71, status = CourseStatus.PASSED, grade = 17.5))
        val gAllDoneReached = AcademicCalculator.calculateGpaGoal("A", 17.0, allGraded, 71)
        assertEquals(GoalStatus.REACHED, gAllDoneReached.status)
        assertNull(gAllDoneReached.requiredAverageGrade)

        val gAllDoneMissed = AcademicCalculator.calculateGpaGoal("Personal", 18.507, allGraded, 71)
        assertEquals(GoalStatus.IMPOSSIBLE, gAllDoneMissed.status)
        assertNull(gAllDoneMissed.requiredAverageGrade)
    }

    // ==================== 7. Schedule Conflict Detection ====================

    @Test
    fun `schedule conflict detects overlaps and ignores adjacent classes or disjoint parities`() {
        val s1 = ClassSchedule(1, 1, 10, dayOfWeek = 0, startMinutes = 8 * 60, endMinutes = 10 * 60, weekParity = WeekParity.ALL)
        val s2 = ClassSchedule(2, 1, 11, dayOfWeek = 0, startMinutes = 10 * 60, endMinutes = 12 * 60, weekParity = WeekParity.ALL)
        val s3 = ClassSchedule(3, 1, 12, dayOfWeek = 0, startMinutes = 9 * 60 + 30, endMinutes = 11 * 60, weekParity = WeekParity.ALL)
        val s4 = ClassSchedule(4, 1, 13, dayOfWeek = 1, startMinutes = 8 * 60, endMinutes = 10 * 60, weekParity = WeekParity.EVEN)
        val s5 = ClassSchedule(5, 1, 14, dayOfWeek = 1, startMinutes = 8 * 60, endMinutes = 10 * 60, weekParity = WeekParity.ODD)

        val names = mapOf(10L to "A", 11L to "B", 12L to "C", 13L to "D", 14L to "E")

        // Back-to-back s1 & s2 => no conflict
        assertTrue(AcademicCalculator.detectScheduleConflicts(listOf(s1, s2), names).isEmpty())

        // Even vs Odd on same day & time => no conflict
        assertTrue(AcademicCalculator.detectScheduleConflicts(listOf(s4, s5), names).isEmpty())

        // Overlapping s1 & s3 and s2 & s3 => 2 conflicts
        val conflicts = AcademicCalculator.detectScheduleConflicts(listOf(s1, s2, s3), names)
        assertEquals(2, conflicts.size)
    }

    // ==================== 8. Jalali Calendar & Leap Years ====================

    @Test
    fun `jalali to gregorian round trip and leap years`() {
        // 1403 is a Jalali leap year (30 Esfand 1403 = 2025-03-20), 1404 & 1405 are non-leap
        assertTrue(JalaliCalendar.isJalaliLeapYear(1403))
        assertFalse(JalaliCalendar.isJalaliLeapYear(1404))
        assertFalse(JalaliCalendar.isJalaliLeapYear(1405))
        assertEquals(30, JalaliCalendar.daysInJalaliMonth(1403, 12))
        assertEquals(29, JalaliCalendar.daysInJalaliMonth(1404, 12))

        val nowruz1403 = JalaliCalendar.toGregorian(1403, 1, 1)
        assertEquals(LocalDate.of(2024, 3, 20), nowruz1403)
        assertEquals(JalaliDate(1403, 1, 1), JalaliCalendar.toJalali(nowruz1403))

        val esfand30 = JalaliCalendar.toGregorian(1403, 12, 30)
        assertEquals(LocalDate.of(2025, 3, 20), esfand30)
        assertEquals(JalaliDate(1403, 12, 30), JalaliCalendar.toJalali(esfand30))

        // Round-trip over 400 consecutive days
        var d = LocalDate.of(2026, 1, 1)
        repeat(400) {
            val j = JalaliCalendar.toJalali(d)
            val back = JalaliCalendar.toGregorian(j)
            assertEquals(d, back)
            d = d.plusDays(1)
        }
    }

    // ==================== 9. Reminders, Undated & Past Exams ====================

    @Test
    fun `reminder trigger calculation handles future, past, and undated exams`() {
        val zone = ZoneId.of("UTC")
        val now = LocalDateTime.of(2026, 12, 1, 12, 0).atZone(zone).toInstant().toEpochMilli()

        // Undated exam -> 0 triggers
        val undated = ExamInfo(id = 1, profileId = 1, courseId = 1)
        assertTrue(
            AcademicCalculator.calculateExamReminderTriggers(
                undated, "ریاضی", ReminderSettings(), now, zone
            ).isEmpty()
        )

        // Past exam -> 0 triggers
        val pastDate = LocalDate.of(2026, 11, 20)
        val pastJ = JalaliCalendar.toJalali(pastDate)
        val pastExam = ExamInfo(
            id = 2,
            profileId = 1,
            courseId = 1,
            jalaliYear = pastJ.year,
            jalaliMonth = pastJ.month,
            jalaliDay = pastJ.day,
            gregorianEpochDay = pastDate.toEpochDay(),
            timeMinutes = 10 * 60
        )
        assertTrue(
            AcademicCalculator.calculateExamReminderTriggers(
                pastExam, "مدار", ReminderSettings(), now, zone
            ).isEmpty()
        )

        // Future exam (10 days ahead) -> 5 exam triggers + 1 grade trigger = 6 triggers
        val futureDate = LocalDate.of(2026, 12, 15)
        val futureJ = JalaliCalendar.toJalali(futureDate)
        val futureExam = ExamInfo(
            id = 3,
            profileId = 1,
            courseId = 1,
            jalaliYear = futureJ.year,
            jalaliMonth = futureJ.month,
            jalaliDay = futureJ.day,
            gregorianEpochDay = futureDate.toEpochDay(),
            timeMinutes = 10 * 60 + 30
        )
        val triggers = AcademicCalculator.calculateExamReminderTriggers(
            futureExam, "طراحی الگوریتم", ReminderSettings(), now, zone
        )
        assertEquals(6, triggers.size)
    }

    // ==================== 10. Genuine XLSX Round-Trip ====================

    @Test
    fun `xlsx codec encodes and decodes Persian strings cleanly`() {
        val rows = listOf(
            listOf("کد درس", "نام درس", "واحد"),
            listOf("773012", "مهندسی اینترنت", "3"),
            listOf("773009", "طراحی الگوریتم", "3")
        )
        val bytes = XlsxCodec.encodeSheet("Courses", rows)
        val decoded = XlsxCodec.decodeFirstSheet(bytes)
        assertEquals(rows, decoded)
    }
}
