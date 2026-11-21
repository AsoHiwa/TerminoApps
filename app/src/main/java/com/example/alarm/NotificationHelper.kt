package com.example.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.calculator.ReminderChannelType

object NotificationHelper {

    const val CHANNEL_EXAMS = "exam_reminders"
    const val CHANNEL_CLASSES = "class_reminders"
    const val CHANNEL_GRADES = "grade_reminders"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val examChannel = NotificationChannel(
            CHANNEL_EXAMS,
            "یادآوری امتحانات",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "یادآوری تاریخ، ساعت و شماره صندلی امتحانات"
            enableVibration(true)
        }

        val classChannel = NotificationChannel(
            CHANNEL_CLASSES,
            "یادآوری برنامه کلاسی",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "یادآوری پیش از شروع کلاس‌ها"
            enableVibration(true)
        }

        val gradeChannel = NotificationChannel(
            CHANNEL_GRADES,
            "یادآوری ثبت نمره",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "یادآوری ثبت نمرات پس از برگزاری امتحان"
        }

        manager.createNotificationChannels(listOf(examChannel, classChannel, gradeChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        channelType: ReminderChannelType,
        soundEnabled: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val channelId = when (channelType) {
            ReminderChannelType.EXAM -> CHANNEL_EXAMS
            ReminderChannelType.CLASS -> CHANNEL_CLASSES
            ReminderChannelType.GRADE -> CHANNEL_GRADES
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_SNOOZE
            putExtra(ReminderAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(ReminderAlarmReceiver.EXTRA_TITLE, title)
            putExtra(ReminderAlarmReceiver.EXTRA_MESSAGE, message)
            putExtra(ReminderAlarmReceiver.EXTRA_CHANNEL_TYPE, channelType.name)
            putExtra(ReminderAlarmReceiver.EXTRA_SOUND_ENABLED, soundEnabled)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_DONE
            putExtra(ReminderAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 2,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .setPriority(
                if (channelType == ReminderChannelType.EXAM) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .addAction(0, "تعویق ۱۵ دقیقه", snoozePendingIntent)
            .addAction(0, "انجام شد", donePendingIntent)

        if (soundEnabled) {
            val soundUri = RingtoneManager.getDefaultUri(
                if (channelType == ReminderChannelType.EXAM) {
                    RingtoneManager.TYPE_ALARM
                } else {
                    RingtoneManager.TYPE_NOTIFICATION
                }
            )
            builder.setSound(soundUri)
        } else {
            builder.setSilent(true)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Ignored safely if user revoked permission at runtime
        }
    }
}
