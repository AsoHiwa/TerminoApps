package com.example.widget

import android.content.Context
import android.appwidget.AppWidgetManager
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

abstract class SerializedWidgetReceiver : GlanceAppWidgetReceiver() {
    protected abstract suspend fun updateWidgets(context: Context, appWidgetIds: IntArray)

    final override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgets(context.applicationContext, appWidgetIds)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e(
                    "WidgetUpdater",
                    "Failed during onUpdate for ${this@SerializedWidgetReceiver.javaClass.simpleName}; AppWidgetIds=${appWidgetIds.contentToString()}",
                    error
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object WidgetUpdater {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updateMutex = Mutex()
    private val updateRequests = Channel<Context>(Channel.CONFLATED)

    init {
        backgroundScope.launch {
            for (context in updateRequests) {
                updateAllWidgets(context)
            }
        }
    }

    suspend fun updateExamWidgets(context: Context, appWidgetIds: IntArray) {
        val appContext = context.applicationContext
        updateMutex.withLock {
            updateWidgetInstances(appContext, "exam", ExamCountdownWidget(), appWidgetIds)
        }
    }

    suspend fun updateClassWidgets(context: Context, appWidgetIds: IntArray) {
        val appContext = context.applicationContext
        updateMutex.withLock {
            updateWidgetInstances(appContext, "class", UpcomingClassWidget(), appWidgetIds)
            updateBestEffort("class boundary schedule") {
                WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
            }
        }
    }

    suspend fun updateProgressWidgets(context: Context, appWidgetIds: IntArray) {
        val appContext = context.applicationContext
        updateMutex.withLock {
            updateWidgetInstances(appContext, "progress", AcademicProgressWidget(), appWidgetIds)
        }
    }

    suspend fun updateSingleExamWidget(context: Context, glanceId: GlanceId) {
        updateMutex.withLock {
            ExamCountdownWidget().update(context.applicationContext, glanceId)
        }
    }

    suspend fun updateSingleClassWidget(context: Context, glanceId: GlanceId) {
        val appContext = context.applicationContext
        updateMutex.withLock {
            UpcomingClassWidget().update(appContext, glanceId)
            updateBestEffort("class boundary schedule") {
                WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
            }
        }
    }

    suspend fun updateSingleProgressWidget(context: Context, glanceId: GlanceId) {
        updateMutex.withLock {
            AcademicProgressWidget().update(context.applicationContext, glanceId)
        }
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        updateMutex.withLock {
            updateWidgetInstances(appContext, "exam", ExamCountdownWidget())
            updateWidgetInstances(appContext, "class", UpcomingClassWidget())
            updateWidgetInstances(appContext, "progress", AcademicProgressWidget())
            updateBestEffort("class boundary schedule") {
                WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
            }
        }
    }

    private suspend fun updateWidgetInstances(
        context: Context,
        widgetType: String,
        widget: GlanceAppWidget,
        appWidgetIds: IntArray? = null
    ) {
        updateBestEffort("$widgetType widget instance lookup") {
            val manager = GlanceAppWidgetManager(context)
            if (appWidgetIds != null) {
                for (appWidgetId in appWidgetIds.distinct()) {
                    updateBestEffort("$widgetType widget ID lookup AppWidgetId=$appWidgetId") {
                        val glanceId = manager.getGlanceIdBy(appWidgetId)
                        updateBestEffort(
                            "$widgetType widget update AppWidgetId=$appWidgetId GlanceId=$glanceId"
                        ) {
                            widget.update(context, glanceId)
                        }
                    }
                }
            } else {
                val glanceIds = manager.getGlanceIds(widget.javaClass)
                for (glanceId in glanceIds) {
                    updateBestEffort("$widgetType widget update GlanceId=$glanceId") {
                        widget.update(context, glanceId)
                    }
                }
            }
        }
    }

    fun triggerAsync(context: Context) {
        val result = updateRequests.trySend(context.applicationContext)
        if (result.isFailure) {
            val error = result.exceptionOrNull()
            if (error == null) {
                Log.e("WidgetUpdater", "Could not queue widget refresh")
            } else {
                Log.e("WidgetUpdater", "Could not queue widget refresh", error)
            }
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
            Log.e("WidgetUpdater", "Failed during $widget", error)
        }
    }
}
