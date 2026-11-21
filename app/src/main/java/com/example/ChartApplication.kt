package com.example

import android.app.Application
import com.example.alarm.NotificationHelper
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ChartApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }
}
