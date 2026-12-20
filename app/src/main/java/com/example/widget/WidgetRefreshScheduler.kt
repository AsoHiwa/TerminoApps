package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.room.Room
import com.example.data.local.database.AcademicDatabase
import com.example.data.local.entity.toDomain
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.calendar.JalaliCalendar
import com.example.domain.model.ClassSchedule
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object WidgetRefreshScheduler {

    const val ACTION_WIDGET_BOUNDARY_REFRESH = "com.example.action.WIDGET_BOUNDARY_REFRESH"
    private const val REQUEST_CODE_BOUNDARY_REFRESH = 780_001

    /**
     * Computes the next midnight or class start/end boundary strictly after [nowMillis] + 2 seconds,
     * so countdowns and ongoing class statuses update reliably without battery drain.
     */
    fun computeNextRefreshMillis(
        schedules: List<ClassSchedule>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val nowDt = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDateTime()
        val nextMidnightMillis = nowDt.toLocalDate().plusDays(1)
            .atTime(0, 0, 5)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()

        var earliest = nextMidnightMillis
        val minAllowed = nowMillis + 2_000L

        if (schedules.isNotEmpty()) {
            val today = nowDt.toLocalDate()
            val todayIr = JalaliCalendar.toIranianDayIndex(today.dayOfWeek)
            for (sched in schedules) {
                val offset = (sched.dayOfWeek - todayIr + 7) % 7
                val targetDate = today.plusDays(offset.toLong())
                val candidateTimes = listOf(sched.startMinutes, sched.endMinutes)
                for (mins in candidateTimes) {
                    val h = (mins / 60).coerceIn(0, 23)
                    val m = (mins % 60).coerceIn(0, 59)
                    var dt = LocalDateTime.of(targetDate, LocalTime.of(h, m))
                    var candidateMillis = dt.atZone(zoneId).toInstant().toEpochMilli()
                    if (candidateMillis <= minAllowed && offset == 0) {
                        dt = dt.plusWeeks(1)
                        candidateMillis = dt.atZone(zoneId).toInstant().toEpochMilli()
                    }
                    if (candidateMillis in minAllowed until earliest) {
                        earliest = candidateMillis
                    }
                }
            }
        }
        return earliest
    }

    suspend fun scheduleNextBoundaryRefresh(context: Context) {
        val appContext = context.applicationContext
        val schedules = try {
            loadActiveProfileSchedules(appContext)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e("WidgetRefreshScheduler", "Could not load schedules for boundary refresh", error)
            emptyList()
        }
        val triggerAt = computeNextRefreshMillis(schedules)
        scheduleAlarmAt(appContext, triggerAt)
    }

    fun scheduleAlarmAt(context: Context, triggerAtMillis: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: throw IllegalStateException("AlarmManager is unavailable")
        val intent = Intent(context, WidgetBoundaryRefreshReceiver::class.java).apply {
            action = ACTION_WIDGET_BOUNDARY_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BOUNDARY_REFRESH,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canExact) {
                try {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC, triggerAtMillis, pi)
                } catch (error: SecurityException) {
                    Log.w(
                        "WidgetRefreshScheduler",
                        "Exact boundary alarm was denied; retrying with an inexact alarm",
                        error
                    )
                    manager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAtMillis, pi)
                }
            } else {
                Log.w(
                    "WidgetRefreshScheduler",
                    "Exact alarm permission is unavailable; scheduling an inexact boundary refresh"
                )
                manager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAtMillis, pi)
            }
        } catch (error: RuntimeException) {
            Log.e("WidgetRefreshScheduler", "Could not schedule widget boundary alarm", error)
            throw error
        }
    }

    private suspend fun loadActiveProfileSchedules(context: Context): List<ClassSchedule> {
        val entryPoint = try {
            EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        } catch (error: Exception) {
            Log.w(
                "WidgetRefreshScheduler",
                "Hilt widget entry point unavailable; using Room fallback for boundary scheduling",
                error
            )
            null
        }
        if (entryPoint != null) {
            val settings = entryPoint.settingsDataStore().settingsFlow.first()
            val profiles = entryPoint.academicDao().getAllProfiles()
            if (profiles.isEmpty()) return emptyList()
            val activeId = settings?.activeProfileId ?: profiles.first().id
            val pid = if (profiles.any { it.id == activeId }) activeId else profiles.first().id
            return entryPoint.academicDao().getSchedules(pid).map { it.toDomain() }
        }
        val db = Room.databaseBuilder(context, AcademicDatabase::class.java, "chart_tahsili.db")
            .addMigrations(
                AcademicDatabase.MIGRATION_1_2,
                AcademicDatabase.MIGRATION_2_3,
                AcademicDatabase.MIGRATION_3_4
            )
            .build()
        return try {
            val settings = SettingsDataStore(context).settingsFlow.first()
            val profiles = db.academicDao().getAllProfiles()
            if (profiles.isEmpty()) emptyList() else {
                val activeId = settings?.activeProfileId ?: profiles.first().id
                val pid = if (profiles.any { it.id == activeId }) activeId else profiles.first().id
                db.academicDao().getSchedules(pid).map { it.toDomain() }
            }
        } finally {
            db.close()
        }
    }
}

class WidgetBoundaryRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WidgetRefreshScheduler.ACTION_WIDGET_BOUNDARY_REFRESH) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetUpdater.updateAllWidgets(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
