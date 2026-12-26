package com.mea.todoapp.data.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.runBlocking

/** A failure is remembered and tried again the next day, so there is nothing to retry here. */
class BackupWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Access {
        fun autoBackups(): AutoBackups
    }

    /** Has a thread of its own to wait on. */
    override fun doWork(): Result {
        val backups = EntryPointAccessors.fromApplication(applicationContext, Access::class.java).autoBackups()
        runBlocking { backups.run() }
        return Result.success()
    }
}

class DailyBackupSchedule @Inject constructor(@ApplicationContext private val context: Context) : BackupSchedule {
    override fun set(isOn: Boolean) {
        val work = WorkManager.getInstance(context)
        if (!isOn) {
            work.cancelUniqueWork(NAME)
            return
        }
        val daily = PeriodicWorkRequest.Builder(BackupWorker::class.java, Duration.ofDays(1))
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, daily)
    }

    private companion object {
        const val NAME = "auto_backup"
    }
}
