package com.example.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetUpdater {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun updateExamWidgets(context: Context) {
        val appContext = context.applicationContext
        updateBestEffort("exam") { ExamCountdownWidget().updateAll(appContext) }
    }

    suspend fun updateClassWidgets(context: Context) {
        val appContext = context.applicationContext
        updateBestEffort("class") { UpcomingClassWidget().updateAll(appContext) }
        updateBestEffort("class boundary schedule") {
            WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
        }
    }

    suspend fun updateProgressWidgets(context: Context) {
        val appContext = context.applicationContext
        updateBestEffort("progress") { AcademicProgressWidget().updateAll(appContext) }
    }

    suspend fun updateSingleExamWidget(context: Context, glanceId: GlanceId) {
        ExamCountdownWidget().update(context.applicationContext, glanceId)
    }

    suspend fun updateSingleClassWidget(context: Context, glanceId: GlanceId) {
        val appContext = context.applicationContext
        UpcomingClassWidget().update(appContext, glanceId)
        updateBestEffort("class boundary schedule") {
            WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
        }
    }

    suspend fun updateSingleProgressWidget(context: Context, glanceId: GlanceId) {
        AcademicProgressWidget().update(context.applicationContext, glanceId)
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        updateBestEffort("exam") { ExamCountdownWidget().updateAll(appContext) }
        updateBestEffort("class") { UpcomingClassWidget().updateAll(appContext) }
        updateBestEffort("progress") { AcademicProgressWidget().updateAll(appContext) }
        updateBestEffort("class boundary schedule") {
            WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
        }
    }

    fun triggerAsync(context: Context) {
        val appContext = context.applicationContext
        backgroundScope.launch {
            updateAllWidgets(appContext)
        }
    }

    private suspend fun updateBestEffort(
        widget: String,
        update: suspend () -> Unit
    ) {
        try {
            update()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e("WidgetUpdater", "Failed to update $widget widget", error)
        }
    }
}
