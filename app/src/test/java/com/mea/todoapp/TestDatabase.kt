package com.mea.todoapp

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mea.todoapp.data.db.AppDatabase
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

fun inMemoryDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()

/** A clock that stands still until told otherwise. */
class FakeClock(var now: LocalDateTime) : Clock() {
    override fun getZone(): ZoneId = ZoneId.of("Europe/Istanbul")
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = now.atZone(getZone()).toInstant()
}
