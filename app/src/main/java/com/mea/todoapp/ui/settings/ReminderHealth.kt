package com.mea.todoapp.ui.settings

import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.AlarmManagerCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mea.todoapp.R

/** What stands between a reminder and the user seeing it on time. */
enum class ReminderHealth { GOOD, NOTIFICATIONS_OFF, INEXACT }

fun reminderHealth(context: Context): ReminderHealth = when {
    !NotificationManagerCompat.from(context).areNotificationsEnabled() -> ReminderHealth.NOTIFICATIONS_OFF
    !AlarmManagerCompat.canScheduleExactAlarms(context.getSystemService<AlarmManager>()!!) -> ReminderHealth.INEXACT
    else -> ReminderHealth.GOOD
}

/** Checked again whenever the user returns, for example from the system settings. */
@Composable
fun rememberReminderHealth(): ReminderHealth {
    val context = LocalContext.current
    var health by remember { mutableStateOf(reminderHealth(context)) }
    LifecycleResumeEffect(Unit) {
        health = reminderHealth(context)
        onPauseOrDispose { }
    }
    return health
}

fun fixReminderHealth(context: Context, health: ReminderHealth) {
    val app = Uri.fromParts("package", context.packageName, null)
    val intent = when (health) {
        ReminderHealth.GOOD -> return
        ReminderHealth.NOTIFICATIONS_OFF ->
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        ReminderHealth.INEXACT ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app) else return
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
    }
}

@Composable
fun ReminderHealthBanner(modifier: Modifier = Modifier) {
    val health = rememberReminderHealth()
    if (health == ReminderHealth.GOOD) return
    val context = LocalContext.current
    Row(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.NotificationsOff, null, tint = MaterialTheme.colorScheme.onErrorContainer)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (health == ReminderHealth.NOTIFICATIONS_OFF) R.string.notifications_off else R.string.reminders_may_be_late),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
        TextButton({ fixReminderHealth(context, health) }) { Text(stringResource(R.string.fix)) }
    }
}
