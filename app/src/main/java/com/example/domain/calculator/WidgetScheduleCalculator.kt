package com.example.domain.calculator

import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.ClassSchedule
import com.example.domain.model.Course
import com.example.domain.model.ExamInfo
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
    val jalaliNumericDateText: String,
    val dayName: String,
    val timeText: String,
    val location: String,
    val seatNumber: String,
    val daysRemaining: Long,
    val countdownBadge: String,
    val urgency: ExamUrgency
)

enum class ClassDisplayMode(val code: Int, val titleFa: String) {
    ALL_UPCOMING(0, "چند کلاس بعدی"),
    CURRENT_OR_NEXT(1, "کلاس فعلی یا بعدی"),
    NEXT_ONLY(2, "فقط کلاس بعدی");

    companion object {
        fun fromCode(code: Int?): ClassDisplayMode =
            entries.firstOrNull { it.code == code } ?: ALL_UPCOMING
    }
}

data class UpcomingClassWidgetItem(
    val courseName: String,
    val dayName: String,
    val isToday: Boolean,
    val isTomorrow: Boolean,
    val isOngoing: Boolean = false,
    val isFinishedToday: Boolean = false,
    val startTimeText: String,
    val endTimeText: String,
    val timeRangeText: String,
    val remainingText: String,
    val shortRemainingBadge: String,
    val minutesUntilStart: Int,
    val minutesRemainingInClass: Int = 0,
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
            .take(maxCount.coerceAtLeast(1))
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
                    jalaliNumericDateText = JalaliCalendar.formatJalali(jDate, usePersianDigits),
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

    fun findUpcomingClasses(
        schedules: List<ClassSchedule>,
        coursesById: Map<Long, Course>,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now(),
        maxCount: Int = 3,
        usePersianDigits: Boolean = true
    ): List<UpcomingClassWidgetItem> {
        if (schedules.isEmpty()) return emptyList()
        val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
        val nowMinutes = nowTime.hour * 60 + nowTime.minute

        data class Candidate(
            val schedule: ClassSchedule,
            val classDate: LocalDate,
            val dayOffset: Int,
            val minutesUntil: Int,
            val isOngoing: Boolean,
            val minutesLeftInClass: Int
        )

        val candidates = mutableListOf<Candidate>()
        for (sched in schedules) {
            val eventDate = sched.specificEpochDay?.let(LocalDate::ofEpochDay)
            if (eventDate != null) {
                if (eventDate.isBefore(today)) continue
                val dayOffset = java.time.temporal.ChronoUnit.DAYS.between(today, eventDate).toInt()
                val isToday = dayOffset == 0
                val isOngoingNow = isToday &&
                    nowMinutes >= sched.startMinutes &&
                    nowMinutes < sched.endMinutes
                if (isOngoingNow) {
                    candidates += Candidate(
                        schedule = sched,
                        classDate = eventDate,
                        dayOffset = 0,
                        minutesUntil = 0,
                        isOngoing = true,
                        minutesLeftInClass = (sched.endMinutes - nowMinutes).coerceAtLeast(1)
                    )
                } else {
                    val minutesUntil = dayOffset * 1440 - nowMinutes + sched.startMinutes
                    if (minutesUntil > 0) {
                        candidates += Candidate(
                            schedule = sched,
                            classDate = eventDate,
                            dayOffset = dayOffset,
                            minutesUntil = minutesUntil,
                            isOngoing = false,
                            minutesLeftInClass = 0
                        )
                    }
                }
                continue
            }
            val isOngoingNow = sched.dayOfWeek == todayIr &&
                nowMinutes >= sched.startMinutes &&
                nowMinutes < sched.endMinutes
            if (isOngoingNow) {
                val left = (sched.endMinutes - nowMinutes).coerceAtLeast(1)
                candidates += Candidate(
                    schedule = sched,
                    classDate = today,
                    dayOffset = 0,
                    minutesUntil = 0,
                    isOngoing = true,
                    minutesLeftInClass = left
                )
            } else {
                val baseOffset = (sched.dayOfWeek - todayIr + 7) % 7
                val effectiveOffset = if (baseOffset == 0 && sched.startMinutes <= nowMinutes) {
                    7
                } else {
                    baseOffset
                }
                val minutesUntil = effectiveOffset * 1440 - nowMinutes + sched.startMinutes
                if (minutesUntil > 0) {
                    candidates += Candidate(
                        schedule = sched,
                        classDate = today.plusDays(effectiveOffset.toLong()),
                        dayOffset = effectiveOffset,
                        minutesUntil = minutesUntil,
                        isOngoing = false,
                        minutesLeftInClass = 0
                    )
                }
            }
        }

        val sorted = candidates.sortedWith(
            compareByDescending<Candidate> { it.isOngoing }
                .thenBy { it.minutesUntil }
                .thenBy { it.schedule.startMinutes }
        )

        return sorted.take(maxCount.coerceAtLeast(1)).map { best ->
            val sched = best.schedule
            val courseName = coursesById[sched.courseId]?.name ?: "کلاس درسی"
            val startStr = DigitFormatter.formatTime(sched.startMinutes, usePersianDigits)
            val endStr = DigitFormatter.formatTime(sched.endMinutes, usePersianDigits)
            val remaining = if (best.isOngoing) {
                formatOngoingRemaining(best.minutesLeftInClass, usePersianDigits)
            } else {
                formatRemainingDuration(best.minutesUntil, best.dayOffset, usePersianDigits)
            }
            val shortBadge = if (best.isOngoing) {
                "در حال برگزاری"
            } else {
                formatShortRemainingBadge(best.minutesUntil, best.dayOffset, usePersianDigits)
            }
            UpcomingClassWidgetItem(
                courseName = courseName,
                dayName = if (sched.specificEpochDay != null) {
                    JalaliCalendar.formatJalaliWithMonthName(
                        JalaliCalendar.toJalali(best.classDate),
                        usePersianDigits
                    )
                } else {
                    JalaliCalendar.dayName(
                        JalaliCalendar.toIranianDayIndex(best.classDate.dayOfWeek)
                    )
                },
                isToday = best.dayOffset == 0,
                isTomorrow = best.dayOffset == 1,
                isOngoing = best.isOngoing,
                isFinishedToday = false,
                startTimeText = startStr,
                endTimeText = endStr,
                timeRangeText = "$startStr تا $endStr",
                remainingText = remaining,
                shortRemainingBadge = shortBadge,
                minutesUntilStart = best.minutesUntil,
                minutesRemainingInClass = best.minutesLeftInClass,
                location = sched.location,
                instructor = sched.instructor
            )
        }
    }

    /**
     * Builds a chronological timeline for the Class Widget:
     * includes today's recently finished classes (marked [isFinishedToday] = true so Expanded widgets
     * can display them dimmed above active/upcoming classes) followed by ongoing + upcoming classes.
     */
    fun buildClassTimeline(
        schedules: List<ClassSchedule>,
        coursesById: Map<Long, Course>,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now(),
        maxUpcomingCount: Int = 5,
        usePersianDigits: Boolean = true
    ): List<UpcomingClassWidgetItem> {
        if (schedules.isEmpty()) return emptyList()
        val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
        val nowMinutes = nowTime.hour * 60 + nowTime.minute

        val finishedToday = schedules
            .filter {
                (it.specificEpochDay == null && it.dayOfWeek == todayIr ||
                    it.specificEpochDay == today.toEpochDay()) &&
                    it.endMinutes <= nowMinutes
            }
            .sortedBy { it.startMinutes }
            .map { sched ->
                val startStr = DigitFormatter.formatTime(sched.startMinutes, usePersianDigits)
                val endStr = DigitFormatter.formatTime(sched.endMinutes, usePersianDigits)
                UpcomingClassWidgetItem(
                    courseName = coursesById[sched.courseId]?.name ?: "کلاس درسی",
                    dayName = JalaliCalendar.dayName(sched.dayOfWeek),
                    isToday = true,
                    isTomorrow = false,
                    isOngoing = false,
                    isFinishedToday = true,
                    startTimeText = startStr,
                    endTimeText = endStr,
                    timeRangeText = "$startStr تا $endStr",
                    remainingText = "پایان یافته",
                    shortRemainingBadge = "برگزار شد",
                    minutesUntilStart = -((nowMinutes - sched.endMinutes).coerceAtLeast(1)),
                    minutesRemainingInClass = 0,
                    location = sched.location,
                    instructor = sched.instructor
                )
            }

        val upcoming = findUpcomingClasses(
            schedules = schedules,
            coursesById = coursesById,
            today = today,
            nowTime = nowTime,
            maxCount = maxUpcomingCount,
            usePersianDigits = usePersianDigits
        )

        return finishedToday + upcoming
    }

    fun selectClassesForDisplay(
        upcoming: List<UpcomingClassWidgetItem>,
        timeline: List<UpcomingClassWidgetItem>,
        mode: ClassDisplayMode,
        maxRows: Int,
        allowFinishedToday: Boolean
    ): List<UpcomingClassWidgetItem> {
        val safeMax = maxRows.coerceAtLeast(1)
        return when (mode) {
            ClassDisplayMode.CURRENT_OR_NEXT -> {
                val activeOrFirst = upcoming.firstOrNull()
                listOfNotNull(activeOrFirst)
            }
            ClassDisplayMode.NEXT_ONLY -> {
                val nextOnly = upcoming.firstOrNull { !it.isOngoing } ?: upcoming.firstOrNull()
                listOfNotNull(nextOnly)
            }
            ClassDisplayMode.ALL_UPCOMING -> {
                if (allowFinishedToday && safeMax >= 3) {
                    val finished = timeline.filter { it.isFinishedToday }.takeLast(1)
                    val restLimit = (safeMax - finished.size).coerceAtLeast(1)
                    val remaining = upcoming.take(restLimit)
                    if (remaining.isEmpty()) finished.take(safeMax) else (finished + remaining).take(safeMax)
                } else {
                    upcoming.take(safeMax)
                }
            }
        }
    }

    fun findNearestUpcomingClass(
        schedules: List<ClassSchedule>,
        coursesById: Map<Long, Course>,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now(),
        usePersianDigits: Boolean = true
    ): UpcomingClassWidgetItem? {
        return findUpcomingClasses(
            schedules = schedules,
            coursesById = coursesById,
            today = today,
            nowTime = nowTime,
            maxCount = 1,
            usePersianDigits = usePersianDigits
        ).firstOrNull()
    }

    fun formatOngoingRemaining(
        minutesLeft: Int,
        usePersianDigits: Boolean
    ): String {
        val total = minutesLeft.coerceAtLeast(1)
        val hours = total / 60
        val mins = total % 60
        return when {
            hours > 0 && mins > 0 ->
                "در حال برگزاری • ${DigitFormatter.formatNumber(hours, usePersianDigits)}س ${DigitFormatter.formatNumber(mins, usePersianDigits)}د تا پایان"
            hours > 0 ->
                "در حال برگزاری • ${DigitFormatter.formatNumber(hours, usePersianDigits)} ساعت تا پایان"
            else ->
                "در حال برگزاری • ${DigitFormatter.formatNumber(mins, usePersianDigits)} دقیقه تا پایان"
        }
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
