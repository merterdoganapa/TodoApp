package com.mea.todoapp.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import com.mea.todoapp.data.settings.Settings
import com.mea.todoapp.di.AppScope
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The current minute, kept up to date so that "today" and "overdue" change while the app is open. */
@Singleton
class TimeSource @Inject constructor(private val clock: Clock, @AppScope scope: CoroutineScope) {
    val now: StateFlow<LocalDateTime> = flow {
        while (true) {
            emit(current())
            delay(60_000 - clock.millis() % 60_000)
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(), current())

    val today: Flow<LocalDate> = now.map { it.toLocalDate() }.distinctUntilChanged()

    fun current(): LocalDateTime = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES)
}

val LocalNow = compositionLocalOf<LocalDateTime> { error("LocalNow is not provided") }
val LocalSettings = compositionLocalOf { Settings() }
val LocalTaskActions = staticCompositionLocalOf<TaskActions> { error("LocalTaskActions is not provided") }
