package com.example.widget

import android.annotation.SuppressLint
import android.content.Context
import android.appwidget.AppWidgetManager
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

abstract class SerializedWidgetReceiver : GlanceAppWidgetReceiver() {
    protected abstract suspend fun updateWidgets(context: Context, appWidgetIds: IntArray)

    // This receiver owns the async lifecycle to avoid a duplicate superclass update.
    @SuppressLint("MissingSuperCall")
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
    private val updateLocks = KeyedMutex<WidgetInstanceKey>()
    private val updateConcurrency = Semaphore(4)
    private val updateRequests = Channel<Context>(Channel.CONFLATED)

    init {
        backgroundScope.launch {
            for (context in updateRequests) {
                updateBestEffort("queued all-widget refresh") {
                    updateAllWidgets(context)
                }
            }
        }
    }

    suspend fun updateExamWidgets(context: Context, appWidgetIds: IntArray) {
        updateWidgetInstances(
            context.applicationContext,
            WidgetProvider.EXAM,
            ExamCountdownWidget(),
            appWidgetIds,
            fromProviderUpdate = true
        )
    }

    suspend fun updateClassWidgets(context: Context, appWidgetIds: IntArray) {
        val appContext = context.applicationContext
        updateWidgetInstances(
            appContext,
            WidgetProvider.CLASS,
            UpcomingClassWidget(),
            appWidgetIds,
            fromProviderUpdate = true
        )
        updateBestEffort("class boundary schedule") {
            WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
        }
    }

    suspend fun updateProgressWidgets(context: Context, appWidgetIds: IntArray) {
        updateWidgetInstances(
            context.applicationContext,
            WidgetProvider.PROGRESS,
            AcademicProgressWidget(),
            appWidgetIds,
            fromProviderUpdate = true
        )
    }

    suspend fun updateSingleExamWidget(
        context: Context,
        glanceId: GlanceId,
        expectedGeneration: Long? = null
    ) {
        updateSingleWidget(
            context.applicationContext,
            WidgetProvider.EXAM,
            ExamCountdownWidget(),
            glanceId,
            expectedGeneration
        )
    }

    suspend fun updateSingleClassWidget(
        context: Context,
        glanceId: GlanceId,
        expectedGeneration: Long? = null
    ) {
        val appContext = context.applicationContext
        updateSingleWidget(
            appContext,
            WidgetProvider.CLASS,
            UpcomingClassWidget(),
            glanceId,
            expectedGeneration
        )
        updateBestEffort("class boundary schedule") {
            WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
        }
    }

    suspend fun updateSingleProgressWidget(
        context: Context,
        glanceId: GlanceId,
        expectedGeneration: Long? = null
    ) {
        updateSingleWidget(
            context.applicationContext,
            WidgetProvider.PROGRESS,
            AcademicProgressWidget(),
            glanceId,
            expectedGeneration
        )
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        coroutineScope {
            listOf(
                async {
                    updateBestEffort("exam widget refresh") {
                        updateWidgetInstances(appContext, WidgetProvider.EXAM, ExamCountdownWidget())
                    }
                },
                async {
                    updateBestEffort("class widget refresh") {
                        updateWidgetInstances(appContext, WidgetProvider.CLASS, UpcomingClassWidget())
                    }
                },
                async {
                    updateBestEffort("progress widget refresh") {
                        updateWidgetInstances(appContext, WidgetProvider.PROGRESS, AcademicProgressWidget())
                    }
                }
            ).awaitAll()
        }
        updateBestEffort("class boundary schedule") {
            WidgetRefreshScheduler.scheduleNextBoundaryRefresh(appContext)
        }
    }

    internal fun enqueueSingleUpdate(
        context: Context,
        provider: WidgetProvider,
        glanceId: GlanceId,
        expectedGeneration: Long? = null
    ) {
        val appContext = context.applicationContext
        backgroundScope.launch {
            try {
                when (provider) {
                    WidgetProvider.EXAM ->
                        updateSingleExamWidget(appContext, glanceId, expectedGeneration)
                    WidgetProvider.CLASS ->
                        updateSingleClassWidget(appContext, glanceId, expectedGeneration)
                    WidgetProvider.PROGRESS ->
                        updateSingleProgressWidget(appContext, glanceId, expectedGeneration)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("WidgetUpdater", "Failed queued ${provider.logName} widget update", error)
            }
        }
    }

    private suspend fun updateSingleWidget(
        context: Context,
        provider: WidgetProvider,
        widget: GlanceAppWidget,
        glanceId: GlanceId,
        expectedGeneration: Long? = null
    ) {
        updateBestEffort("${provider.logName} widget update") {
            updateWidgetIfStillBound(context, provider, widget, glanceId, expectedGeneration)
        }
    }

    private suspend fun updateWidgetInstances(
        context: Context,
        provider: WidgetProvider,
        widget: GlanceAppWidget,
        appWidgetIds: IntArray? = null,
        fromProviderUpdate: Boolean = false
    ) {
        val manager = GlanceAppWidgetManager(context)
        val glanceIds = if (appWidgetIds != null) {
            if (fromProviderUpdate) {
                WidgetStateCoordinator.activateFromProviderUpdate(context, provider, appWidgetIds)
            }
            appWidgetIds.distinct().mapNotNull { appWidgetId ->
                resolveGlanceId(context, provider, manager, appWidgetId)
            }
        } else {
            manager.getGlanceIds(widget.javaClass).filter { glanceId ->
                val appWidgetId = manager.getAppWidgetId(glanceId)
                isWidgetIdStillBound(context, appWidgetId, provider)
            }
        }

        coroutineScope {
            glanceIds.map { glanceId ->
                async {
                    updateBestEffort("${provider.logName} widget update GlanceId=$glanceId") {
                        updateWidgetIfStillBound(context, provider, widget, glanceId)
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun resolveGlanceId(
        context: Context,
        provider: WidgetProvider,
        manager: GlanceAppWidgetManager,
        appWidgetId: Int
    ): GlanceId? {
        if (!isWidgetIdStillBound(context, appWidgetId, provider)) {
            Log.w(
                "WidgetUpdater",
                "Skipping ${provider.logName} update for unbound or mismatched AppWidgetId=$appWidgetId"
            )
            return null
        }
        return try {
            manager.getGlanceIdBy(appWidgetId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (!isWidgetIdStillBound(context, appWidgetId, provider)) {
                Log.w(
                    "WidgetUpdater",
                    "AppWidgetId=$appWidgetId became stale during ${provider.logName} GlanceId lookup",
                    error
                )
            } else {
                Log.e(
                    "WidgetUpdater",
                    "Failed to resolve ${provider.logName} GlanceId for AppWidgetId=$appWidgetId",
                    error
                )
            }
            null
        }
    }

    private suspend fun updateWidgetIfStillBound(
        context: Context,
        provider: WidgetProvider,
        widget: GlanceAppWidget,
        glanceId: GlanceId,
        expectedGeneration: Long? = null
    ) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val key = WidgetInstanceKey(provider, appWidgetId)
        updateLocks.withLock(key) {
            if (
                !WidgetStateCoordinator.acceptsUpdates(
                    context,
                    provider,
                    appWidgetId,
                    expectedGeneration
                )
            ) {
                Log.w(
                    "WidgetUpdater",
                    "Skipping ${provider.logName} update for unbound, mismatched, or deleting AppWidgetId=$appWidgetId"
                )
                return@withLock
            }
            updateConcurrency.withPermit {
                if (
                    !WidgetStateCoordinator.acceptsUpdates(
                        context,
                        provider,
                        appWidgetId,
                        expectedGeneration
                    )
                ) {
                    Log.w(
                        "WidgetUpdater",
                        "Skipping ${provider.logName} update after queueing for AppWidgetId=$appWidgetId"
                    )
                    return@withPermit
                }
                try {
                    widget.update(context, glanceId)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (
                        !WidgetStateCoordinator.acceptsUpdates(
                            context,
                            provider,
                            appWidgetId,
                            expectedGeneration
                        )
                    ) {
                        Log.w(
                            "WidgetUpdater",
                            "AppWidgetId=$appWidgetId became stale during ${provider.logName} update",
                            error
                        )
                    } else {
                        Log.e(
                            "WidgetUpdater",
                            "Failed updating ${provider.logName} AppWidgetId=$appWidgetId GlanceId=$glanceId",
                            error
                        )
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
