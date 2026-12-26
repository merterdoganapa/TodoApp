package com.mea.todoapp.ui.tasks

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.mea.todoapp.R
import com.mea.todoapp.domain.ListSection
import com.mea.todoapp.ui.components.AppMenu
import com.mea.todoapp.ui.components.ConfirmDialog
import com.mea.todoapp.ui.components.NameDialog

/** What can be done to a section. Its neighbors are beside it on a board and above and below it in a list. */
@Composable
fun SectionMenu(
    section: ListSection,
    isFirst: Boolean,
    isLast: Boolean,
    onBoard: Boolean,
    onRename: (String) -> Unit,
    onMove: (by: Int) -> Unit,
    onDelete: () -> Unit,
) = Box {
    var open by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    IconButton({ open = true }) {
        Icon(Icons.Rounded.MoreVert, stringResource(R.string.more), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    AppMenu(open, { open = false }) {
        @Composable
        fun item(text: Int, icon: ImageVector, action: () -> Unit) = DropdownMenuItem(
            { Text(stringResource(text)) },
            {
                open = false
                action()
            },
            leadingIcon = { Icon(icon, null) },
        )
        item(R.string.rename, Icons.Rounded.Edit) { renaming = true }
        if (!isFirst) {
            if (onBoard) item(R.string.move_left, Icons.AutoMirrored.Rounded.ArrowBack) { onMove(-1) }
            else item(R.string.move_up, Icons.Rounded.ArrowUpward) { onMove(-1) }
        }
        if (!isLast) {
            if (onBoard) item(R.string.move_right, Icons.AutoMirrored.Rounded.ArrowForward) { onMove(1) }
            else item(R.string.move_down, Icons.Rounded.ArrowDownward) { onMove(1) }
        }
        item(R.string.delete, Icons.Rounded.Delete) { deleting = true }
    }
    if (renaming) NameDialog(R.string.rename, section.name, { renaming = false }, onRename)
    if (deleting) {
        ConfirmDialog(
            stringResource(R.string.delete_list_title, section.name), stringResource(R.string.delete_section_text),
            stringResource(R.string.delete), onDelete, { deleting = false },
        )
    }
}
