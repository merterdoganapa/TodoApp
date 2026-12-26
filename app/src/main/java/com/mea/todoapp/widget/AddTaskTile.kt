package com.mea.todoapp.widget

import android.app.PendingIntent
import android.service.quicksettings.TileService
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import androidx.core.service.quicksettings.TileServiceCompat
import com.mea.todoapp.ui.MainActivity

/** Adds a task from the quick settings panel. */
class AddTaskTile : TileService() {
    override fun onClick() {
        super.onClick()
        val intent = MainActivity.intent(this, MainActivity.ACTION_ADD_TASK)
        TileServiceCompat.startActivityAndCollapse(
            this, PendingIntentActivityWrapper(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT, false),
        )
    }
}
