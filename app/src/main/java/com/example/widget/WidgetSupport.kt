package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.data.local.dao.AcademicDao
import com.example.data.local.preferences.SettingsDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

private fun newWidgetGeneration(): Long =
    (UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE).takeIf { it != 0L } ?: 1L

internal enum class WidgetProvider(
    val updateReceiverName: String,
    val logName: String
) {
    EXAM("com.example.widget.ExamCountdownWidgetReceiver", "exam"),
    CLASS("com.example.widget.UpcomingClassWidgetReceiver", "class"),
    PROGRESS("com.example.widget.AcademicProgressWidgetReceiver", "progress")
}

internal data class WidgetInstanceKey(
    val provider: WidgetProvider,
    val appWidgetId: Int
)

internal data class WidgetConfigurationSnapshot(
    val glanceId: GlanceId,
    val generation: Long,
    val preferences: Preferences,
    val committedRevision: Long
)

internal const val EXTRA_WIDGET_GENERATION = "com.example.widget.EXTRA_WIDGET_GENERATION"

internal fun isWidgetRollbackCurrent(
    currentRevision: Long,
    expectedRevision: Long
): Boolean = currentRevision == expectedRevision

internal class KeyedMutex<K : Any> {
    private class Entry {
        val mutex = Mutex()
        var users = 0
    }

    private val registryLock = Any()
    private val entries = mutableMapOf<K, Entry>()

    suspend fun <T> withLock(key: K, block: suspend () -> T): T {
        val entry = synchronized(registryLock) {
            entries.getOrPut(key) { Entry() }.also { it.users++ }
        }
        try {
            return entry.mutex.withLock { block() }
        } finally {
            synchronized(registryLock) {
                entry.users--
                if (entry.users == 0 && entries[key] === entry) {
                    entries.remove(key)
                }
            }
        }
    }
}

internal class WidgetStateGate {
    private class Entry {
        val mutex = Mutex()
        val generation = AtomicLong(newWidgetGeneration())
        val closing = AtomicBoolean(false)
        @Volatile var deleteDrained = false
        @Volatile var deletionComplete: CompletableDeferred<Unit>? = null
    }

    private val entries = ConcurrentHashMap<WidgetInstanceKey, Entry>()

    suspend fun <T> withActiveState(
        key: WidgetInstanceKey,
        isBound: () -> Boolean,
        expectedGeneration: Long? = null,
        block: suspend (generation: Long) -> T
    ): T? {
        val entry = entries.computeIfAbsent(key) { Entry() }
        val observedGeneration = entry.generation.get()

        return entry.mutex.withLock {
            if (
                entry.closing.get() ||
                entry.generation.get() != observedGeneration ||
                (expectedGeneration != null && observedGeneration != expectedGeneration) ||
                !isBound()
            ) {
                return@withLock null
            }
            block(observedGeneration)
        }
    }

    suspend fun markDeleting(key: WidgetInstanceKey) {
        val entry = entries.computeIfAbsent(key) { Entry() }
        synchronized(entry) {
            if (!entry.closing.get()) {
                entry.deletionComplete = CompletableDeferred()
                entry.deleteDrained = false
                entry.generation.updateAndGet { current ->
                    if (current == Long.MAX_VALUE) newWidgetGeneration() else current + 1L
                }
                entry.closing.set(true)
            }
        }

        withContext(NonCancellable) {
            entry.mutex.withLock {
                entry.deleteDrained = true
            }
        }
    }

    suspend fun activateFromProviderUpdate(
        key: WidgetInstanceKey,
        isBound: () -> Boolean
    ) {
        val entry = entries.computeIfAbsent(key) { Entry() }
        while (true) {
            val deletionComplete = if (entry.closing.get()) entry.deletionComplete else null
            deletionComplete?.await()
            val pendingDeletion = entry.mutex.withLock {
                if (!isBound()) return@withLock null
                if (entry.closing.get()) {
                    val completion = entry.deletionComplete
                    if (!entry.deleteDrained || completion?.isCompleted == false) {
                        return@withLock completion
                    }
                    entry.generation.updateAndGet { current ->
                        if (current == Long.MAX_VALUE) newWidgetGeneration() else current + 1L
                    }
                    entry.deleteDrained = false
                    entry.closing.set(false)
                    entry.deletionComplete = null
                }
                null
            }
            if (pendingDeletion == null) return
            pendingDeletion.await()
        }
    }

    fun finishDeleting(key: WidgetInstanceKey) {
        entries[key]?.deletionComplete?.complete(Unit)
    }

    fun isClosing(key: WidgetInstanceKey): Boolean =
        entries[key]?.closing?.get() == true

    fun activeGeneration(key: WidgetInstanceKey, isBound: () -> Boolean): Long? {
        val entry = entries.computeIfAbsent(key) { Entry() }
        val generation = entry.generation.get()
        return generation.takeIf { !entry.closing.get() && isBound() && entry.generation.get() == it }
    }
}

internal object WidgetStateCoordinator {
    private val gate = WidgetStateGate()

    suspend fun <T> withWidgetState(
        context: Context,
        provider: WidgetProvider,
        appWidgetId: Int,
        expectedGeneration: Long? = null,
        block: suspend (GlanceId, Long) -> T
    ): T? {
        val appContext = context.applicationContext
        val key = WidgetInstanceKey(provider, appWidgetId)
        return gate.withActiveState(
            key = key,
            isBound = { isWidgetIdStillBound(appContext, appWidgetId, provider) },
            expectedGeneration = expectedGeneration
        ) { generation ->
            val glanceId = GlanceAppWidgetManager(appContext).getGlanceIdBy(appWidgetId)
            block(glanceId, generation)
        }
    }

    suspend fun <T> withWidgetState(
        context: Context,
        provider: WidgetProvider,
        glanceId: GlanceId,
        expectedGeneration: Long? = null,
        block: suspend (GlanceId, Long) -> T
    ): T? {
        val appContext = context.applicationContext
        val appWidgetId = GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
        return withWidgetState(appContext, provider, appWidgetId, expectedGeneration, block)
    }

    fun currentGeneration(context: Context, provider: WidgetProvider, appWidgetId: Int): Long? {
        val appContext = context.applicationContext
        return gate.activeGeneration(
            WidgetInstanceKey(provider, appWidgetId)
        ) { isWidgetIdStillBound(appContext, appWidgetId, provider) }
    }

    suspend fun markDeleting(provider: WidgetProvider, appWidgetId: Int) {
        gate.markDeleting(WidgetInstanceKey(provider, appWidgetId))
    }

    fun finishDeleting(provider: WidgetProvider, appWidgetId: Int) {
        gate.finishDeleting(WidgetInstanceKey(provider, appWidgetId))
    }

    suspend fun activateFromProviderUpdate(
        context: Context,
        provider: WidgetProvider,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.distinct().forEach { appWidgetId ->
            activateFromProviderUpdate(context, provider, appWidgetId)
        }
    }

    suspend fun activateFromProviderUpdate(
        context: Context,
        provider: WidgetProvider,
        appWidgetId: Int
    ) {
        val appContext = context.applicationContext
        gate.activateFromProviderUpdate(
            key = WidgetInstanceKey(provider, appWidgetId),
            isBound = { isWidgetIdStillBound(appContext, appWidgetId, provider) }
        )
    }

    fun acceptsUpdates(
        context: Context,
        provider: WidgetProvider,
        appWidgetId: Int,
        expectedGeneration: Long? = null
    ): Boolean {
        val key = WidgetInstanceKey(provider, appWidgetId)
        val current = gate.activeGeneration(key) { isWidgetIdStillBound(context, appWidgetId, provider) }
        return current != null && (expectedGeneration == null || current == expectedGeneration)
    }
}

internal fun reportWidgetConfigurationFailure(
    context: Context,
    tag: String,
    appWidgetId: Int,
    stage: String,
    error: Exception
) {
    Log.e(tag, "Failed during $stage for AppWidgetId=$appWidgetId", error)
    Toast.makeText(context, "بارگذاری یا ذخیره تنظیمات ویجت ناموفق بود", Toast.LENGTH_LONG).show()
}

internal fun isWidgetIdStillBound(context: Context, appWidgetId: Int): Boolean =
    AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) != null

internal fun isWidgetIdStillBound(
    context: Context,
    appWidgetId: Int,
    provider: WidgetProvider
): Boolean {
    val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) ?: return false
    return info.provider == ComponentName(context.packageName, provider.updateReceiverName)
}

internal suspend fun readWidgetPreferences(
    context: Context,
    provider: WidgetProvider,
    appWidgetId: Int,
    expectedGeneration: Long? = null
): Preferences? =
    WidgetStateCoordinator.withWidgetState(context, provider, appWidgetId, expectedGeneration) { glanceId, _ ->
        getAppWidgetState<Preferences>(context, PreferencesGlanceStateDefinition, glanceId)
    }

internal suspend fun persistWidgetConfiguration(
    context: Context,
    provider: WidgetProvider,
    appWidgetId: Int,
    expectedGeneration: Long? = null,
    update: (MutablePreferences) -> Unit
): WidgetConfigurationSnapshot? =
    WidgetStateCoordinator.withWidgetState(context, provider, appWidgetId, expectedGeneration) { glanceId, generation ->
        val previous = getAppWidgetState<Preferences>(
            context,
            PreferencesGlanceStateDefinition,
            glanceId
        )
        val nextRevision = (previous[WidgetAppearancePrefs.KEY_STATE_REVISION] ?: 0L) + 1L
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { current ->
            current.toMutablePreferences().apply {
                update(this)
                this[WidgetAppearancePrefs.KEY_STATE_REVISION] = nextRevision
            }
        }
        WidgetConfigurationSnapshot(glanceId, generation, previous, nextRevision)
    }

internal suspend fun rollbackWidgetConfiguration(
    context: Context,
    provider: WidgetProvider,
    appWidgetId: Int,
    snapshot: WidgetConfigurationSnapshot,
    refreshWidget: suspend () -> Unit
): Boolean {
    val rolledBack = withContext(NonCancellable) {
        WidgetStateCoordinator.withWidgetState(
            context,
            provider,
            appWidgetId,
            expectedGeneration = snapshot.generation
        ) { activeGlanceId, _ ->
            check(activeGlanceId == snapshot.glanceId) { "Widget ID was rebound during configuration rollback" }
            var applied = false
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, activeGlanceId) { current ->
                val currentRevision = current[WidgetAppearancePrefs.KEY_STATE_REVISION] ?: 0L
                if (!isWidgetRollbackCurrent(currentRevision, snapshot.committedRevision)) {
                    current
                } else {
                    applied = true
                    snapshot.preferences.toMutablePreferences().apply {
                        this[WidgetAppearancePrefs.KEY_STATE_REVISION] = snapshot.committedRevision + 1L
                    }
                }
            }
            applied
        } ?: false
    }

    if (rolledBack) {
        refreshWidget()
    }
    return rolledBack
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun academicDao(): AcademicDao
    fun settingsDataStore(): SettingsDataStore
}

@Singleton
class WidgetRefreshManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    suspend fun refreshAllWidgets() {
        WidgetUpdater.triggerAsync(context)
    }
}
