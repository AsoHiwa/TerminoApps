package com.example.widget

import android.content.Context
import com.example.data.local.dao.AcademicDao
import com.example.data.local.preferences.SettingsDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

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
