package com.mea.todoapp.ui.achievements

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.graphics.shapes.RoundedPolygon
import com.mea.todoapp.R
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.Palette

class BadgeLook(
    @param:StringRes val title: Int,
    /** How to get it. */
    @param:StringRes val goal: Int,
    /** What the mascot has to say about it. */
    @param:StringRes val remark: Int,
    val icon: ImageVector,
    val color: Int,
    val shape: RoundedPolygon,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val Achievement.look: BadgeLook
    get() {
        fun look(title: Int, goal: Int, remark: Int, icon: ImageVector, color: Int, shape: RoundedPolygon) =
            BadgeLook(title, goal, remark, icon, Palette.colors[color], shape)
        return when (this) {
            Achievement.FIRST_TASK ->
                look(R.string.badge_first_task, R.string.badge_first_task_goal, R.string.badge_first_task_remark, Icons.Rounded.Eco, 7, MaterialShapes.Clover4Leaf)
            Achievement.TASKS_10 ->
                look(R.string.badge_tasks_10, R.string.badge_tasks_10_goal, R.string.badge_tasks_10_remark, Icons.Rounded.Park, 0, MaterialShapes.Cookie6Sided)
            Achievement.TASKS_50 ->
                look(R.string.badge_tasks_50, R.string.badge_tasks_50_goal, R.string.badge_tasks_50_remark, Icons.Rounded.WaterDrop, 8, MaterialShapes.Cookie7Sided)
            Achievement.TASKS_100 ->
                look(R.string.badge_tasks_100, R.string.badge_tasks_100_goal, R.string.badge_tasks_100_remark, Icons.Rounded.EmojiEvents, 6, MaterialShapes.Cookie9Sided)
            Achievement.TASKS_500 ->
                look(R.string.badge_tasks_500, R.string.badge_tasks_500_goal, R.string.badge_tasks_500_remark, Icons.Rounded.Diamond, 2, MaterialShapes.Cookie12Sided)
            Achievement.STREAK_3 ->
                look(R.string.badge_streak_3, R.string.badge_streak_3_goal, R.string.badge_streak_3_remark, Icons.Rounded.Coffee, 5, MaterialShapes.Pentagon)
            Achievement.STREAK_7 ->
                look(R.string.badge_streak_7, R.string.badge_streak_7_goal, R.string.badge_streak_7_remark, Icons.Rounded.LocalFireDepartment, 4, MaterialShapes.Sunny)
            Achievement.STREAK_30 ->
                look(R.string.badge_streak_30, R.string.badge_streak_30_goal, R.string.badge_streak_30_remark, Icons.Rounded.RocketLaunch, 3, MaterialShapes.VerySunny)
            Achievement.BUSY_DAY ->
                look(R.string.badge_busy_day, R.string.badge_busy_day_goal, R.string.badge_busy_day_remark, Icons.Rounded.Bolt, 6, MaterialShapes.SoftBurst)
            Achievement.GOAL_DAYS_10 ->
                look(R.string.badge_goal_days_10, R.string.badge_goal_days_10_goal, R.string.badge_goal_days_10_remark, Icons.Rounded.Flag, 1, MaterialShapes.Clover8Leaf)
            Achievement.EARLY_5 ->
                look(R.string.badge_early_5, R.string.badge_early_5_goal, R.string.badge_early_5_remark, Icons.Rounded.WbTwilight, 5, MaterialShapes.Sunny)
            Achievement.LATE_5 ->
                look(R.string.badge_late_5, R.string.badge_late_5_goal, R.string.badge_late_5_remark, Icons.Rounded.Bedtime, 2, MaterialShapes.Cookie4Sided)
            Achievement.OVERDUE_10 ->
                look(R.string.badge_overdue_10, R.string.badge_overdue_10_goal, R.string.badge_overdue_10_remark, Icons.Rounded.HourglassBottom, 9, MaterialShapes.Gem)
            Achievement.FOCUS_1 ->
                look(R.string.badge_focus_1, R.string.badge_focus_1_goal, R.string.badge_focus_1_remark, Icons.Rounded.Visibility, 1, MaterialShapes.Cookie7Sided)
            Achievement.FOCUS_10_HOURS ->
                look(R.string.badge_focus_10_hours, R.string.badge_focus_10_hours_goal, R.string.badge_focus_10_hours_remark, Icons.Rounded.Timer, 8, MaterialShapes.Cookie12Sided)
            Achievement.HABIT_7 ->
                look(R.string.badge_habit_7, R.string.badge_habit_7_goal, R.string.badge_habit_7_remark, Icons.Rounded.Spa, 0, MaterialShapes.Flower)
            Achievement.HABIT_30 ->
                look(R.string.badge_habit_30, R.string.badge_habit_30_goal, R.string.badge_habit_30_remark, Icons.Rounded.Forest, 7, MaterialShapes.Cookie9Sided)
            Achievement.POKES_20 ->
                look(R.string.badge_pokes_20, R.string.badge_pokes_20_goal, R.string.badge_pokes_20_remark, Icons.Rounded.TouchApp, 3, MaterialShapes.Clover4Leaf)
            Achievement.PLANS_5 ->
                look(R.string.badge_plans_5, R.string.badge_plans_5_goal, R.string.badge_plans_5_remark, Icons.Rounded.EditCalendar, 1, MaterialShapes.Cookie6Sided)
            Achievement.MEALS_10 ->
                look(R.string.badge_meals_10, R.string.badge_meals_10_goal, R.string.badge_meals_10_remark, Icons.Rounded.Restaurant, 7, MaterialShapes.Flower)
            Achievement.OUTFITS_5 ->
                look(R.string.badge_outfits_5, R.string.badge_outfits_5_goal, R.string.badge_outfits_5_remark, Icons.Rounded.Checkroom, 2, MaterialShapes.Cookie9Sided)
            Achievement.DECOR_5 ->
                look(R.string.badge_decor_5, R.string.badge_decor_5_goal, R.string.badge_decor_5_remark, Icons.Rounded.Chair, 5, MaterialShapes.Cookie4Sided)
            Achievement.FAVORS_10 ->
                look(R.string.badge_favors_10, R.string.badge_favors_10_goal, R.string.badge_favors_10_remark, Icons.Rounded.VolunteerActivism, 3, MaterialShapes.Clover8Leaf)
            Achievement.FAVOR_DAYS_7 ->
                look(R.string.badge_favor_days_7, R.string.badge_favor_days_7_goal, R.string.badge_favor_days_7_remark, Icons.Rounded.Handshake, 4, MaterialShapes.Cookie12Sided)
            Achievement.REST_1 ->
                look(R.string.badge_rest_1, R.string.badge_rest_1_goal, R.string.badge_rest_1_remark, Icons.Rounded.BeachAccess, 8, MaterialShapes.Sunny)
            Achievement.STOPS_5 ->
                look(R.string.badge_stops_5, R.string.badge_stops_5_goal, R.string.badge_stops_5_remark, Icons.Rounded.MailOutline, 1, MaterialShapes.Cookie4Sided)
            Achievement.STOPS_ALL ->
                look(R.string.badge_stops_all, R.string.badge_stops_all_goal, R.string.badge_stops_all_remark, Icons.Rounded.Flag, 5, MaterialShapes.SoftBurst)
        }
    }

/** The picture of an achievement: bright when unlocked, a pale outline of itself until then. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Badge(look: BadgeLook, isUnlocked: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val color = Color(look.color)
    val shape = look.shape.toShape()
    Box(
        modifier.size(size).then(
            if (isUnlocked) Modifier.background(Brush.linearGradient(listOf(lerp(color, Color.White, 0.22f), color, lerp(color, Color.Black, 0.16f))), shape)
            else Modifier.background(colors.surfaceContainerHighest, shape),
        ),
        Alignment.Center,
    ) {
        Icon(look.icon, null, Modifier.size(size * 0.46f), tint = if (isUnlocked) Color.White else colors.onSurfaceVariant.copy(alpha = 0.45f))
    }
}
