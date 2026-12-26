package com.mea.todoapp.ui.nav

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Serializable data object TodayRoute
@Serializable data object CalendarRoute
@Serializable data object BrowseRoute
@Serializable data object HabitsRoute
@Serializable data object FocusRoute

/** Navigation looks this class up by name at run time, so R8 must not rename it. */
@Keep
enum class ListKind { INBOX, ALL, LIST, TAG, FILTER }

@Serializable data class TaskListRoute(val kind: ListKind, val id: Long = 0)
@Serializable data class EditorRoute(val taskId: Long)
@Serializable data object SearchRoute
@Serializable data object PlanRoute
@Serializable data object MatrixRoute
@Serializable data object CompletedRoute
@Serializable data object TrashRoute
@Serializable data object StatsRoute
@Serializable data object AchievementsRoute
@Serializable data object RoomRoute
@Serializable data object JourneyRoute
@Serializable data object StoryRoute
@Serializable data object TemplatesRoute
@Serializable data object SettingsRoute
