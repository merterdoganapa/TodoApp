package com.mea.todoapp.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.mea.todoapp.data.backup.BackupFolders
import com.mea.todoapp.data.backup.BackupSchedule
import com.mea.todoapp.data.backup.DailyBackupSchedule
import com.mea.todoapp.data.backup.DocumentFolders
import com.mea.todoapp.data.db.AppDatabase
import com.mea.todoapp.data.db.FocusDao
import com.mea.todoapp.data.db.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Lives as long as the process. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides
    fun taskDao(db: AppDatabase): TaskDao = db.taskDao()

    @Provides
    fun focusDao(db: AppDatabase): FocusDao = db.focusDao()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides
    fun backupFolders(folders: DocumentFolders): BackupFolders = folders

    @Provides
    fun backupSchedule(schedule: DailyBackupSchedule): BackupSchedule = schedule

    @Provides
    @Singleton
    fun clock(): Clock = DeviceClock

    @Provides
    @Singleton
    @AppScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

/** Unlike [Clock.systemDefaultZone], follows time zone changes while the app is running. */
private object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
    override fun millis(): Long = System.currentTimeMillis()
}
