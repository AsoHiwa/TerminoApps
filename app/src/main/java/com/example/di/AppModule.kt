package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.dao.AcademicDao
import com.example.data.local.database.AcademicDatabase
import com.example.data.repository.AcademicRepository
import com.example.domain.repository.AcademicDataRepository
import com.example.domain.repository.PreferencesRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAcademicDatabase(
        @ApplicationContext context: Context
    ): AcademicDatabase {
        return Room.databaseBuilder(
            context,
            AcademicDatabase::class.java,
            "chart_tahsili.db"
        )
            .addMigrations(
                AcademicDatabase.MIGRATION_1_2,
                AcademicDatabase.MIGRATION_2_3,
                AcademicDatabase.MIGRATION_3_4
            )
            .build()
    }

    @Provides
    @Singleton
    fun provideAcademicDao(db: AcademicDatabase): AcademicDao = db.academicDao()

    @Provides
    @Singleton
    fun provideAcademicDataRepository(impl: AcademicRepository): AcademicDataRepository = impl

    @Provides
    @Singleton
    fun providePreferencesRepository(impl: AcademicRepository): PreferencesRepository = impl
}
