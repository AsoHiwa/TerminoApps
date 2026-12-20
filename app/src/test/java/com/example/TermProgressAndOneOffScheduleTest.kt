package com.example

import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calculator.WidgetScheduleCalculator
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.CourseStatus
import com.example.domain.model.CourseType
import com.example.domain.model.TermProgressPolicy
import com.example.domain.model.WeekParity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TermProgressAndOneOffScheduleTest {

    @Test
    fun `term five and six require every preceding term to be complete`() {
        val passedTerms = (1..4).associateWith { listOf(CourseStatus.PASSED) }
        assertTrue(TermProgressPolicy.canAddExtendedTerm(5, passedTerms))
        assertFalse(TermProgressPolicy.canAddExtendedTerm(6, passedTerms))

        val termFivePassed = passedTerms + (5 to listOf(CourseStatus.FAILED))
        assertTrue(TermProgressPolicy.canAddExtendedTerm(6, termFivePassed))
        assertFalse(
            TermProgressPolicy.canAddExtendedTerm(
                5,
                passedTerms + (3 to listOf(CourseStatus.IN_PROGRESS))
            )
        )
        assertFalse(
            TermProgressPolicy.canAddExtendedTerm(
                5,
                passedTerms + (2 to emptyList())
            )
        )
    }

    @Test
    fun `one-off class appears only on its date and carries its exact date to widget`() {
        val today = LocalDate.of(2026, 6, 4)
        val eventDate = today.plusDays(2)
        val course = course()
        val oneOff = schedule(
            courseId = course.id,
            dayOfWeek = 0,
            startMinutes = 600,
            endMinutes = 660,
            specificEpochDay = eventDate.toEpochDay()
        )

        val beforeDate = WidgetScheduleCalculator.findUpcomingClasses(
            schedules = listOf(oneOff),
            coursesById = mapOf(course.id to course),
            today = today,
            nowTime = LocalTime.of(9, 0),
            usePersianDigits = false
        ).single()
        assertEquals(2, beforeDate.minutesUntilStart / 1440)
        assertTrue(beforeDate.dayName.contains("1405"))
        assertFalse(beforeDate.isToday)

        val dayOfEvent = WidgetScheduleCalculator.findUpcomingClasses(
            schedules = listOf(oneOff),
            coursesById = mapOf(course.id to course),
            today = eventDate,
            nowTime = LocalTime.of(10, 30),
            usePersianDigits = false
        ).single()
        assertTrue(dayOfEvent.isOngoing)
        assertEquals(30, dayOfEvent.minutesRemainingInClass)

        val afterDate = WidgetScheduleCalculator.findUpcomingClasses(
            schedules = listOf(oneOff),
            coursesById = mapOf(course.id to course),
            today = eventDate.plusDays(1),
            nowTime = LocalTime.NOON
        )
        assertTrue(afterDate.isEmpty())
    }

    @Test
    fun `one-off schedule conflicts only on the exact date against another one-off`() {
        val date = LocalDate.of(2026, 6, 4)
        val course1 = course(id = 1)
        val course2 = course(id = 2)
        val first = schedule(1, dayOfWeek = 5, startMinutes = 600, endMinutes = 660, specificEpochDay = date.toEpochDay())
        val sameDate = schedule(2, dayOfWeek = 5, startMinutes = 630, endMinutes = 690, specificEpochDay = date.toEpochDay())
        val nextDate = sameDate.copy(specificEpochDay = date.plusDays(7).toEpochDay())

        assertEquals(
            1,
            AcademicCalculator.detectScheduleConflicts(
                listOf(first, sameDate),
                mapOf(course1.id to course1.name, course2.id to course2.name)
            ).size
        )
        assertTrue(
            AcademicCalculator.detectScheduleConflicts(
                listOf(first, nextDate),
                mapOf(course1.id to course1.name, course2.id to course2.name)
            ).isEmpty()
        )
    }

    @Test
    fun `one-off schedule conflicts with weekly class on that weekday`() {
        val date = LocalDate.of(2026, 6, 4)
        val dayOfWeek = com.example.domain.calendar.JalaliCalendar.toIranianDayIndex(date.dayOfWeek)
        val first = schedule(1, dayOfWeek, 600, 660, date.toEpochDay())
        val weekly = schedule(2, dayOfWeek, 630, 690, null, WeekParity.ODD)

        assertEquals(
            1,
            AcademicCalculator.detectScheduleConflicts(listOf(first, weekly), emptyMap()).size
        )
    }

    private fun course(id: Long = 1) = Course(
        id = id,
        profileId = 1,
        name = "ریاضی",
        type = CourseType.GENERAL,
        credits = 3,
        recommendedTerm = 1,
        actualTerm = 1,
        status = CourseStatus.PASSED
    )

    private fun schedule(
        courseId: Long,
        dayOfWeek: Int,
        startMinutes: Int,
        endMinutes: Int,
        specificEpochDay: Long?,
        parity: WeekParity = WeekParity.ALL
    ) = ClassSchedule(
        profileId = 1,
        courseId = courseId,
        dayOfWeek = dayOfWeek,
        startMinutes = startMinutes,
        endMinutes = endMinutes,
        weekParity = parity,
        specificEpochDay = specificEpochDay
    )
}
