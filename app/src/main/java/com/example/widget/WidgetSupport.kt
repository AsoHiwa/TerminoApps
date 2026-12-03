package com.example.widget

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.example.data.local.dao.AcademicDao
import com.example.data.local.preferences.SettingsDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

internal fun reportWidgetConfigurationFailure(context: Context, tag: String, error: Exception) {
    Log.e(tag, "Failed to save or refresh widget configuration", error)
    Toast.makeText(context, "ذخیره یا به‌روزرسانی تنظیمات ویجت ناموفق بود", Toast.LENGTH_LONG).show()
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
        WidgetUpdater.updateAllWidgets(context)
    }
}
