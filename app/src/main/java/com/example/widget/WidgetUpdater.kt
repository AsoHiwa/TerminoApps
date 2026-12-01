package com.example.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetUpdater {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun updateExamWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { ExamCountdownWidget().updateAll(appContext) }
    }

    suspend fun updateClassWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { UpcomingClassWidget().updateAll(appContext) }
        runCatching { WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext) }
    }

    suspend fun updateProgressWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { AcademicProgressWidget().updateAll(appContext) }
    }

    suspend fun updateSingleExamWidget(context: Context, glanceId: GlanceId) {
        runCatching { ExamCountdownWidget().update(context.applicationContext, glanceId) }
    }

    suspend fun updateSingleClassWidget(context: Context, glanceId: GlanceId) {
        val appContext = context.applicationContext
        runCatching { UpcomingClassWidget().update(appContext, glanceId) }
        runCatching { WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext) }
    }

    suspend fun updateSingleProgressWidget(context: Context, glanceId: GlanceId) {
        runCatching { AcademicProgressWidget().update(context.applicationContext, glanceId) }
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { ExamCountdownWidget().updateAll(appContext) }
        runCatching { UpcomingClassWidget().updateAll(appContext) }
        runCatching { AcademicProgressWidget().updateAll(appContext) }
        runCatching { WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext) }
    }

    fun triggerAsync(context: Context) {
        val appContext = context.applicationContext
        backgroundScope.launch {
            updateAllWidgets(appContext)
        }
    }
}
