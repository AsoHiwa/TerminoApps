package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.dao.AcademicDao
import com.example.data.local.entity.toDomain
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.calculator.AcademicCalculator
import com.example.domain.calculator.ReminderChannelType
import com.example.domain.calendar.DigitFormatter
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.calendar.JalaliDate
import com.example.domain.model.ClassSchedule
import com.example.domain.model.ExamInfo
import com.example.domain.model.ReminderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: AcademicDao,
    private val settingsDataStore: SettingsDataStore
) {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    suspend fun rescheduleAllReminders() {
        NotificationHelper.createChannels(context)
        val settings = settingsDataStore.settingsFlow.first()
        val reminderSettings = settings.reminderSettings
        val activeProfileId = settings.activeProfileId

        val courses = dao.getCourses(activeProfileId).map { it.toDomain() }
        val courseMap = courses.associateBy { it.id }

        // Cancel existing alarms for all exams & schedules across profiles first to avoid duplicates
        dao.getAllExamsAcrossProfiles().forEach { cancelExamReminders(it.id) }
        dao.getAllSchedulesAcrossProfiles().forEach { cancelClassReminder(it.id) }

        val exams = dao.getExams(activeProfileId).map { it.toDomain() }
        val schedules = dao.getSchedules(activeProfileId).map { it.toDomain() }

        val nowMillis = System.currentTimeMillis()
        exams.forEach { exam ->
            val courseName = courseMap[exam.courseId]?.name ?: return@forEach
            scheduleExamReminders(exam, courseName, reminderSettings, settings.usePersianDigits, nowMillis)
        }

        if (reminderSettings.classRemindersEnabled) {
            schedules.forEach { schedule ->
                val courseName = courseMap[schedule.courseId]?.name ?: return@forEach
                scheduleNextClassReminder(schedule, courseName, reminderSettings, settings.usePersianDigits)
            }
        }
    }

    fun cancelExamReminders(examId: Long) {
        val manager = alarmManager ?: return
        for (offset in 1..6) {
            val code = examRequestCode(examId, offset)
            val intent = Intent(context, ReminderAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                manager.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun cancelClassReminder(scheduleId: Long) {
        val manager = alarmManager ?: return
        val code = classRequestCode(scheduleId)
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            manager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleExamReminders(
        exam: ExamInfo,
        courseName: String,
        settings: ReminderSettings,
        usePersianDigits: Boolean,
        nowMillis: Long
    ) {
        val triggers = AcademicCalculator.calculateExamReminderTriggers(
            exam = exam,
            courseName = courseName,
            settings = settings,
            nowMillis = nowMillis
        )
        val dateText = if (exam.jalaliYear != null && exam.jalaliMonth != null && exam.jalaliDay != null) {
            JalaliCalendar.formatJalali(JalaliDate(exam.jalaliYear, exam.jalaliMonth, exam.jalaliDay), usePersianDigits)
        } else ""
        val timeText = exam.timeMinutes?.let { DigitFormatter.formatTime(it, usePersianDigits) } ?: ""

        for (trigger in triggers) {
            if (isInQuietHours(trigger.triggerAtMillis, settings)) continue
            val fullMsg = if (dateText.isNotEmpty() && trigger.channelType == ReminderChannelType.EXAM) {
                "${trigger.message} ($dateText ساعت $timeText)"
            } else {
                trigger.message
            }
            scheduleSingleAlarm(
                requestCode = examRequestCode(exam.id, trigger.requestCodeOffset),
                triggerAtMillis = trigger.triggerAtMillis,
                title = trigger.title,
                message = fullMsg,
                channelType = trigger.channelType,
                soundEnabled = settings.alarmSoundEnabled
            )
        }
    }

    private fun scheduleNextClassReminder(
        schedule: ClassSchedule,
        courseName: String,
        settings: ReminderSettings,
        usePersianDigits: Boolean
    ) {
        val targetDow = when (schedule.dayOfWeek) {
            0 -> DayOfWeek.SATURDAY
            1 -> DayOfWeek.SUNDAY
            2 -> DayOfWeek.MONDAY
            3 -> DayOfWeek.TUESDAY
            4 -> DayOfWeek.WEDNESDAY
            5 -> DayOfWeek.THURSDAY
            else -> DayOfWeek.FRIDAY
        }
        val now = LocalDateTime.now()
        val oneOffDate = schedule.specificEpochDay?.let(LocalDate::ofEpochDay)
        if (oneOffDate != null && oneOffDate.isBefore(now.toLocalDate())) return
        var candidateDate = oneOffDate ?: LocalDate.now()
        if (oneOffDate == null) {
            while (candidateDate.dayOfWeek != targetDow) {
                candidateDate = candidateDate.plusDays(1)
            }
        }
        val classTime = LocalTime.of(
            (schedule.startMinutes / 60).coerceIn(0, 23),
            (schedule.startMinutes % 60).coerceIn(0, 59)
        )
        val leadMinutes = settings.classReminderMinutesBefore.coerceIn(5, 240)
        var triggerDt = LocalDateTime.of(candidateDate, classTime)
            .minusMinutes(leadMinutes.toLong())
        if (!triggerDt.isAfter(now)) {
            if (oneOffDate != null) return
            triggerDt = triggerDt.plusWeeks(1)
        }
        val triggerMillis = triggerDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (isInQuietHours(triggerMillis, settings)) return

        val timeText = DigitFormatter.formatTime(schedule.startMinutes, usePersianDigits)
        val leadText = DigitFormatter.formatNumber(leadMinutes, usePersianDigits)
        val locationPart = if (schedule.location.isNotBlank()) " | مکان: ${schedule.location}" else ""
        scheduleSingleAlarm(
            requestCode = classRequestCode(schedule.id),
            triggerAtMillis = triggerMillis,
            title = "کلاس بعدی: $courseName",
            message = "$leadText دقیقه تا شروع کلاس (ساعت $timeText)$locationPart",
            channelType = ReminderChannelType.CLASS,
            soundEnabled = settings.alarmSoundEnabled
        )
    }

    fun scheduleSnoozeAlarm(
        notificationId: Int,
        title: String,
        message: String,
        channelType: ReminderChannelType,
        soundEnabled: Boolean
    ) {
        val snoozeMillis = System.currentTimeMillis() + 15 * 60 * 1000L
        scheduleSingleAlarm(
            requestCode = 900_000 + (notificationId % 50_000),
            triggerAtMillis = snoozeMillis,
            title = title,
            message = message,
            channelType = channelType,
            soundEnabled = soundEnabled
        )
    }

    private fun scheduleSingleAlarm(
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        message: String,
        channelType: ReminderChannelType,
        soundEnabled: Boolean
    ) {
        val manager = alarmManager ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderAlarmReceiver.EXTRA_NOTIFICATION_ID, requestCode)
            putExtra(ReminderAlarmReceiver.EXTRA_TITLE, title)
            putExtra(ReminderAlarmReceiver.EXTRA_MESSAGE, message)
            putExtra(ReminderAlarmReceiver.EXTRA_CHANNEL_TYPE, channelType.name)
            putExtra(ReminderAlarmReceiver.EXTRA_SOUND_ENABLED, soundEnabled)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun isInQuietHours(triggerMillis: Long, settings: ReminderSettings): Boolean {
        if (!settings.quietHoursEnabled) return false
        val dt = java.time.Instant.ofEpochMilli(triggerMillis).atZone(ZoneId.systemDefault()).toLocalTime()
        val mins = dt.hour * 60 + dt.minute
        val start = settings.quietStartMinutes
        val end = settings.quietEndMinutes
        return if (start <= end) {
            mins in start until end
        } else {
            mins >= start || mins < end
        }
    }

    private fun examRequestCode(examId: Long, offset: Int): Int =
        10_000 + ((examId % 50_000).toInt() * 10) + offset

    private fun classRequestCode(scheduleId: Long): Int =
        600_000 + (scheduleId % 50_000).toInt()
}
