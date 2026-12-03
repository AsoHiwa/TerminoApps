package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.data.local.dao.AcademicDao
import com.example.data.local.preferences.SettingsDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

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

internal suspend fun rollbackWidgetConfiguration(
    context: Context,
    glanceId: GlanceId,
    previousPreferences: Preferences,
    refreshWidget: suspend () -> Unit
) {
    withContext(NonCancellable) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { previousPreferences }
        refreshWidget()
    }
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
