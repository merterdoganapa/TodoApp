package com.mea.todoapp.reminders

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mea.todoapp.R
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.focus.FocusPhase
import com.mea.todoapp.focus.FocusState
import com.mea.todoapp.ui.MainActivity
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Portrait
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notifier @Inject constructor(@ApplicationContext private val appContext: Context) {
    private val manager = NotificationManagerCompat.from(appContext)

    /** Before Android 13 the app context does not follow the language chosen inside the app. */
    private val context: Context get() = ContextCompat.getContextForLanguage(appContext)

    fun createChannels() {
        fun channel(id: String, importance: Int, name: Int) =
            NotificationChannelCompat.Builder(id, importance).setName(context.getString(name)).build()
        manager.createNotificationChannelsCompat(
            listOf(
                channel(TASKS, NotificationManagerCompat.IMPORTANCE_HIGH, R.string.channel_tasks),
                channel(HABITS, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.channel_habits),
                channel(DIGEST, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.channel_digest),
                channel(STREAK, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.streak_alert),
                channel(FOCUS_DONE, NotificationManagerCompat.IMPORTANCE_HIGH, R.string.channel_focus_done),
                channel(BACKUP, NotificationManagerCompat.IMPORTANCE_DEFAULT, R.string.auto_backup),
                channel(FOCUS_RUNNING, NotificationManagerCompat.IMPORTANCE_LOW, R.string.channel_focus_running),
            ),
        )
    }

    fun areEnabled(): Boolean = manager.areNotificationsEnabled()

    /** [mascot] is what the mascot wears, or null if it has no say in this. */
    fun show(alert: Alert, hasPermit: Boolean, mascot: Set<Outfit>?) = when (alert) {
        is Alert.TaskDue -> showTask(alert, mascot)
        is Alert.HabitDue -> showHabit(alert, mascot)
        is Alert.Digest -> showDigest(alert, mascot)
        is Alert.StreakAtRisk -> showStreak(alert, hasPermit, mascot)
    }

    private fun words(lines: Int): String = context.resources.getStringArray(lines).random()

    private fun NotificationCompat.Builder.portrait(mascot: Set<Outfit>?, mood: Mood) =
        if (mascot == null) this else setLargeIcon(Portrait.framed(mood, mascot))

    private fun showTask(alert: Alert.TaskDue, mascot: Set<Outfit>?) {
        val task = alert.task
        val due = task.dueDate?.let { DateFormats.dateTime(context, it, task.dueTime, LocalDate.now()) }
        val text = listOfNotNull(due, task.list?.let { "${it.emoji} ${it.name}" }).joinToString(" · ")
        // The facts come first. The mascot shows when the notification is expanded.
        val remark = mascot?.let { context.getString(R.string.mascot_quote, words(R.array.mascot_due)) }
        val notification = builder(TASKS, open(MainActivity.taskIntent(appContext, task.id), task.id.toInt()))
            .setContentTitle(task.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(text, task.notes, remark).filter { it.isNotBlank() }.joinToString("\n")))
            .portrait(mascot, Mood.THINK)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, context.getString(R.string.action_done), action(AlertReceiver.ACTION_COMPLETE_TASK, task.id))
            .addAction(0, context.getString(R.string.action_snooze_10), action(AlertReceiver.ACTION_SNOOZE_TASK, task.id, 10))
            .addAction(0, context.getString(R.string.action_snooze_60), action(AlertReceiver.ACTION_SNOOZE_TASK, task.id, 60))
            .build()
        post(TAG_TASK, task.id.toInt(), notification)
    }

    private fun showHabit(alert: Alert.HabitDue, mascot: Set<Outfit>?) {
        val habit = alert.habit
        val notification = builder(HABITS, open(MainActivity.intent(appContext, MainActivity.OPEN_HABITS), REQUEST_HABITS))
            .setContentTitle("${habit.emoji} ${habit.name}")
            .setContentText(if (mascot == null) context.getString(R.string.habit_notification) else words(R.array.mascot_habit_due))
            .portrait(mascot, Mood.SIT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, context.getString(R.string.action_done), action(AlertReceiver.ACTION_ADVANCE_HABIT, habit.id))
            .build()
        post(TAG_HABIT, habit.id.toInt(), notification)
    }

    private fun showDigest(alert: Alert.Digest, mascot: Set<Outfit>?) {
        val res = context.resources
        val parts = listOfNotNull(
            alert.today.takeIf { it > 0 }?.let { res.getQuantityString(R.plurals.digest_today, it, it) },
            alert.overdue.takeIf { it > 0 }?.let { res.getQuantityString(R.plurals.digest_overdue, it, it) },
        )
        val text = parts.joinToString(" · ")
        val remark = mascot?.let { context.getString(R.string.mascot_quote, words(R.array.mascot_digest)) }
        val notification = builder(DIGEST, open(MainActivity.intent(appContext, MainActivity.OPEN_TODAY), REQUEST_TODAY))
            .setContentTitle(context.getString(R.string.digest_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(text, remark).joinToString("\n")))
            .portrait(mascot, Mood.ASLEEP)
            .build()
        post(TAG_DIGEST, 0, notification)
    }

    private fun showStreak(alert: Alert.StreakAtRisk, hasPermit: Boolean, mascot: Set<Outfit>?) {
        val text = listOfNotNull(context.getString(R.string.streak_at_risk_text), mascot?.let { words(R.array.mascot_streak) })
        val notification = builder(STREAK, open(MainActivity.intent(appContext, MainActivity.OPEN_TODAY), REQUEST_TODAY))
            .setContentTitle(context.resources.getQuantityString(R.plurals.streak_at_risk, alert.days, alert.days))
            .setContentText(text.last())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .portrait(mascot, Mood.THINK)
            .apply { if (hasPermit) addAction(0, context.getString(R.string.rest_today), action(AlertReceiver.ACTION_REST, 0)) }
            .build()
        post(TAG_STREAK, 0, notification)
    }

    fun cancelStreak() = manager.cancel(TAG_STREAK, 0)

    fun showFocusRunning(state: FocusState) = post(null, FOCUS_ID, focusRunning(state))

    fun focusRunning(state: FocusState): Notification {
        val pause = action(AlertReceiver.ACTION_FOCUS_PAUSE, 0)
        return builder(FOCUS_RUNNING, open(MainActivity.intent(appContext, MainActivity.OPEN_FOCUS), REQUEST_FOCUS))
            .setContentTitle(context.getString(state.phase.label))
            .setContentText(state.taskTitle?.takeIf { state.phase == FocusPhase.FOCUS })
            .setWhen(state.endsAt ?: System.currentTimeMillis())
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .addAction(0, context.getString(R.string.focus_pause), pause)
            .build()
    }

    fun hideFocusRunning() = manager.cancel(FOCUS_ID)

    fun showFocusEnded(finished: FocusPhase, mascot: Set<Outfit>?) {
        val focusOver = finished == FocusPhase.FOCUS
        val notification = builder(FOCUS_DONE, open(MainActivity.intent(appContext, MainActivity.OPEN_FOCUS), REQUEST_FOCUS))
            .setContentTitle(context.getString(if (focusOver) R.string.focus_over_title else R.string.break_over_title))
            .setContentText(
                if (mascot != null) words(if (focusOver) R.array.mascot_focus_over else R.array.mascot_round_ahead)
                else context.getString(if (focusOver) R.string.focus_over_text else R.string.break_over_text),
            )
            .portrait(mascot, if (focusOver) Mood.CHEER else Mood.SIT)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        post(TAG_FOCUS, 1, notification)
    }

    fun showBackupFailed() {
        val notification = builder(BACKUP, open(MainActivity.intent(appContext, MainActivity.OPEN_SETTINGS), REQUEST_SETTINGS))
            .setContentTitle(context.getString(R.string.auto_backup_failed_title))
            .setContentText(context.getString(R.string.auto_backup_failed))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.auto_backup_failed)))
            .build()
        post(TAG_BACKUP, 0, notification)
    }

    fun cancelBackupFailed() = manager.cancel(TAG_BACKUP, 0)

    fun cancelTask(id: Long) = manager.cancel(TAG_TASK, id.toInt())

    fun cancelHabit(id: Long) = manager.cancel(TAG_HABIT, id.toInt())

    private fun builder(channel: String, content: PendingIntent) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ContextCompat.getColor(appContext, R.color.brand))
        .setContentIntent(content)
        .setAutoCancel(true)

    private fun open(intent: Intent, requestCode: Int): PendingIntent = PendingIntent.getActivity(
        appContext, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun action(name: String, id: Long, minutes: Long = 0): PendingIntent {
        val intent = Intent(appContext, AlertReceiver::class.java)
            .setAction(name)
            .putExtra(AlertReceiver.EXTRA_ID, id)
            .putExtra(AlertReceiver.EXTRA_MINUTES, minutes)
        // Extras do not tell PendingIntents apart, so the request code has to.
        val requestCode = 31 * id.toInt() + minutes.toInt()
        return PendingIntent.getBroadcast(
            appContext, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun post(tag: String?, id: Int, notification: Notification) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) manager.notify(tag, id, notification)
    }

    companion object {
        /** The running timer. A service shares it, so it has no tag. */
        const val FOCUS_ID = 1

        private const val TASKS = "tasks"
        private const val HABITS = "habits"
        private const val DIGEST = "digest"
        private const val STREAK = "streak"
        private const val FOCUS_DONE = "focus_done"
        private const val FOCUS_RUNNING = "focus_running"

        private const val BACKUP = "backup"

        private const val TAG_TASK = "task"
        private const val TAG_HABIT = "habit"
        private const val TAG_DIGEST = "digest"
        private const val TAG_STREAK = "streak"
        private const val TAG_FOCUS = "focus"
        private const val TAG_BACKUP = "backup"

        private const val REQUEST_TODAY = -1
        private const val REQUEST_HABITS = -2
        private const val REQUEST_FOCUS = -3
        private const val REQUEST_SETTINGS = -4
    }
}
