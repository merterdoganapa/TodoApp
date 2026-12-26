package com.mea.todoapp.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ListEntity::class, TaskEntity::class, SubtaskEntity::class, TagEntity::class, TaskTagEntity::class,
        ReminderEntity::class, FilterEntity::class, HabitEntity::class, HabitLogEntity::class,
        FocusSessionEntity::class, SectionEntity::class, TemplateEntity::class,
    ],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun organizeDao(): OrganizeDao
    abstract fun habitDao(): HabitDao
    abstract fun focusDao(): FocusDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "todo.db"
    }
}
