package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.example.domain.calculator.ReminderChannelType
import com.example.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 1001)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "یادآور ترمینو"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: ""
        val channelName = intent.getStringExtra(EXTRA_CHANNEL_TYPE) ?: ReminderChannelType.EXAM.name
        val soundEnabled = intent.getBooleanExtra(EXTRA_SOUND_ENABLED, true)
        val channelType = runCatching { ReminderChannelType.valueOf(channelName) }
            .getOrDefault(ReminderChannelType.EXAM)

        NotificationHelper.showReminderNotification(
            context = context,
            notificationId = notificationId,
            title = title,
            message = message,
            channelType = channelType,
            soundEnabled = soundEnabled
        )
    }

    companion object {
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_CHANNEL_TYPE = "extra_channel_type"
        const val EXTRA_SOUND_ENABLED = "extra_sound_enabled"
    }
}

@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {

    @Inject lateinit var alarmScheduler: AlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(ReminderAlarmReceiver.EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
        if (intent.action == ACTION_SNOOZE) {
            val title = intent.getStringExtra(ReminderAlarmReceiver.EXTRA_TITLE) ?: "یادآور"
            val message = intent.getStringExtra(ReminderAlarmReceiver.EXTRA_MESSAGE) ?: ""
            val channelName = intent.getStringExtra(ReminderAlarmReceiver.EXTRA_CHANNEL_TYPE)
                ?: ReminderChannelType.EXAM.name
            val soundEnabled = intent.getBooleanExtra(ReminderAlarmReceiver.EXTRA_SOUND_ENABLED, true)
            val channelType = runCatching { ReminderChannelType.valueOf(channelName) }
                .getOrDefault(ReminderChannelType.EXAM)

            alarmScheduler.scheduleSnoozeAlarm(
                notificationId = if (notificationId == -1) 1001 else notificationId,
                title = title,
                message = message,
                channelType = channelType,
                soundEnabled = soundEnabled
            )
        }
    }

    companion object {
        const val ACTION_SNOOZE = "com.example.action.SNOOZE"
        const val ACTION_DONE = "com.example.action.DONE"
    }
}

@AndroidEntryPoint
class BootRescheduleReceiver : BroadcastReceiver() {

    @Inject lateinit var alarmScheduler: AlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    try {
                        alarmScheduler.rescheduleAllReminders()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.e("BootRescheduleReceiver", "Failed to restore reminder alarms", error)
                    }

                    try {
                        WidgetUpdater.updateAllWidgets(context.applicationContext)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.e("BootRescheduleReceiver", "Failed to refresh widgets after $action", error)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
