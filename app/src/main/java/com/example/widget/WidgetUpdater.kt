package com.example.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetUpdater {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { ExamCountdownWidget().updateAll(appContext) }
        runCatching { UpcomingClassWidget().updateAll(appContext) }
    }

    fun triggerAsync(context: Context) {
        val appContext = context.applicationContext
        backgroundScope.launch {
            updateAllWidgets(appContext)
        }
    }
}
