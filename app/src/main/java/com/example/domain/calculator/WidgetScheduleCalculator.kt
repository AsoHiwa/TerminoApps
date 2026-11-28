package com.example.domain.calculator

import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.ExamInfo
import com.example.domain.model.StudentProfile
import java.time.LocalDate
import java.time.LocalTime

enum class ExamUrgency {
    TODAY,
    TOMORROW,
    SOON,
    NORMAL
}

data class UpcomingExamWidgetItem(
    val courseName: String,
    val jalaliDateText: String,
    val dayName: String,
    val timeText: String,
    val location: String,
    val seatNumber: String,
    val daysRemaining: Long,
    val countdownBadge: String,
    val urgency: ExamUrgency
)

data class UpcomingClassWidgetItem(
    val courseName: String,
    val dayName: String,
    val isToday: Boolean,
    val isTomorrow: Boolean,
    val startTimeText: String,
    val endTimeText: String,
    val timeRangeText: String,
    val remainingText: String,
    val shortRemainingBadge: String,
    val minutesUntilStart: Int,
    val location: String,
    val instructor: String
)

object WidgetScheduleCalculator {

    fun findUpcomingExams(
        exams: List<ExamInfo>,
        coursesById: Map<Long, Course>,
        today: LocalDate = LocalDate.now(),
        maxCount: Int = 2,
        usePersianDigits: Boolean = true
    ): List<UpcomingExamWidgetItem> {
        val (dated, _) = AcademicCalculator.buildExamCountdownList(
            exams = exams,
            coursesById = coursesById,
            todayEpochDay = today.toEpochDay()
        )
        return dated
            .filter { !it.isPast && it.daysRemaining != null }
            .take(maxCount.coerceIn(1, 2))
            .map { item ->
                val days = item.daysRemaining ?: 0L
                val jDate = JalaliDate(
                    item.exam.jalaliYear!!,
                    item.exam.jalaliMonth!!,
                    item.exam.jalaliDay!!
                )
                val dayName = JalaliCalendar.dayName(
                    JalaliCalendar.toIranianDayIndex(JalaliCalendar.toGregorian(jDate).dayOfWeek)
                )
                val urgency = when {
                    days == 0L -> ExamUrgency.TODAY
                    days == 1L -> ExamUrgency.TOMORROW
                    days <= 3L -> ExamUrgency.SOON
                    else -> ExamUrgency.NORMAL
                }
                val badge = when (days) {
                    0L -> "امروز"
                    1L -> "فردا"
                    else -> "${DigitFormatter.formatNumber(days.toInt(), usePersianDigits)} روز مانده"
                }
                UpcomingExamWidgetItem(
                    courseName = item.course.name,
                    jalaliDateText = JalaliCalendar.formatJalaliWithMonthName(jDate, usePersianDigits),
                    dayName = dayName,
                    timeText = item.exam.timeMinutes?.let {
                        DigitFormatter.formatTime(it, usePersianDigits)
                    } ?: "نامشخص",
                    location = item.exam.location,
                    seatNumber = if (item.exam.seatNumber.isNotBlank()) {
                        DigitFormatter.formatDigits(item.exam.seatNumber, usePersianDigits)
                    } else "",
                    daysRemaining = days,
                    countdownBadge = badge,
                    urgency = urgency
                )
            }
    }

    fun findNearestUpcomingClass(
        schedules: List<ClassSchedule>,
        coursesById: Map<Long, Course>,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now(),
        usePersianDigits: Boolean = true
    ): UpcomingClassWidgetItem? {
        if (schedules.isEmpty()) return null
        val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
        val nowMinutes = nowTime.hour * 60 + nowTime.minute

        data class Candidate(val schedule: ClassSchedule, val dayOffset: Int, val minutesUntil: Int)

        val candidates = mutableListOf<Candidate>()
        for (sched in schedules) {
            val baseOffset = (sched.dayOfWeek - todayIr + 7) % 7
            val effectiveOffset = if (baseOffset == 0 && sched.startMinutes <= nowMinutes) {
                7
            } else {
                baseOffset
            }
            val minutesUntil = effectiveOffset * 1440 - nowMinutes + sched.startMinutes
            if (minutesUntil > 0) {
                candidates += Candidate(sched, effectiveOffset, minutesUntil)
            }
        }

        val best = candidates.minWithOrNull(compareBy({ it.minutesUntil }, { it.schedule.startMinutes }))
            ?: return null
        val sched = best.schedule
        val courseName = coursesById[sched.courseId]?.name ?: "کلاس درسی"
        val startStr = DigitFormatter.formatTime(sched.startMinutes, usePersianDigits)
        val endStr = DigitFormatter.formatTime(sched.endMinutes, usePersianDigits)

        return UpcomingClassWidgetItem(
            courseName = courseName,
            dayName = JalaliCalendar.dayName(sched.dayOfWeek),
            isToday = best.dayOffset == 0,
            isTomorrow = best.dayOffset == 1,
            startTimeText = startStr,
            endTimeText = endStr,
            timeRangeText = "$startStr تا $endStr",
            remainingText = formatRemainingDuration(best.minutesUntil, best.dayOffset, usePersianDigits),
            shortRemainingBadge = formatShortRemainingBadge(best.minutesUntil, best.dayOffset, usePersianDigits),
            minutesUntilStart = best.minutesUntil,
            location = sched.location,
            instructor = sched.instructor
        )
    }

    fun formatRemainingDuration(
        minutesUntil: Int,
        dayOffset: Int,
        usePersianDigits: Boolean
    ): String {
        val totalMins = minutesUntil.coerceAtLeast(1)
        val days = totalMins / 1440
        val remAfterDays = totalMins % 1440
        val hours = remAfterDays / 60
        val mins = remAfterDays % 60

        return when {
            totalMins < 60 -> {
                "${DigitFormatter.formatNumber(totalMins, usePersianDigits)} دقیقه تا شروع"
            }
            days == 0 -> {
                if (mins > 0) {
                    "${DigitFormatter.formatNumber(hours, usePersianDigits)} ساعت و ${DigitFormatter.formatNumber(mins, usePersianDigits)} دقیقه مانده"
                } else {
                    "${DigitFormatter.formatNumber(hours, usePersianDigits)} ساعت مانده"
                }
            }
            dayOffset == 1 && hours < 24 -> {
                if (hours > 0) {
                    "فردا • ${DigitFormatter.formatNumber(hours, usePersianDigits)} ساعت مانده"
                } else {
                    "فردا • کمتر از ۱ ساعت"
                }
            }
            else -> {
                if (hours > 0) {
                    "${DigitFormatter.formatNumber(days, usePersianDigits)} روز و ${DigitFormatter.formatNumber(hours, usePersianDigits)} ساعت مانده"
                } else {
                    "${DigitFormatter.formatNumber(days, usePersianDigits)} روز مانده"
                }
            }
        }
    }

    fun formatShortRemainingBadge(
        minutesUntil: Int,
        dayOffset: Int,
        usePersianDigits: Boolean
    ): String {
        val totalMins = minutesUntil.coerceAtLeast(1)
        val days = totalMins / 1440
        val hours = (totalMins % 1440) / 60
        val mins = totalMins % 60
        return when {
            totalMins < 60 -> "${DigitFormatter.formatNumber(totalMins, usePersianDigits)} دقیقه"
            days == 0 -> {
                if (mins > 0) {
                    "${DigitFormatter.formatNumber(hours, usePersianDigits)}س ${DigitFormatter.formatNumber(mins, usePersianDigits)}د"
                } else {
                    "${DigitFormatter.formatNumber(hours, usePersianDigits)} ساعت"
                }
            }
            dayOffset == 1 -> "فردا"
            else -> "${DigitFormatter.formatNumber(days, usePersianDigits)} روز"
        }
    }
}
