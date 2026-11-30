package com.example.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AcademicDao
import com.example.data.local.entity.AcademicConverters
import com.example.data.local.entity.ClassScheduleEntity
import com.example.data.local.entity.CourseAttemptEntity
import com.example.data.local.entity.CourseEntity
import com.example.data.local.entity.ExamEntity
import com.example.data.local.entity.StudentProfileEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.TermEntity

@Database(
    entities = [
        StudentProfileEntity::class,
        TermEntity::class,
        CourseEntity::class,
        CourseAttemptEntity::class,
        ClassScheduleEntity::class,
        ExamEntity::class,
        StudySessionEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(AcademicConverters::class)
abstract class AcademicDatabase : RoomDatabase() {
    abstract fun academicDao(): AcademicDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE courses ADD COLUMN prerequisites TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
