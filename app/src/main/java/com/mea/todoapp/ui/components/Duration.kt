package com.mea.todoapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.domain.QuickAddParser
import com.mea.todoapp.domain.USUAL_MINUTES

private val COMMON = listOf(10, 15, 30, 45, 60, 90, 120, 180)
private const val STEP = 5

/** How long a task will take. Null means that nobody knows. */
@Composable
fun DurationSheet(initial: Int?, onConfirm: (Int?) -> Unit, onDismiss: () -> Unit) = AppSheet(onDismiss) {
    val context = LocalContext.current
    var minutes by remember { mutableIntStateOf(initial ?: USUAL_MINUTES) }
    fun done(value: Int?) {
        onConfirm(value)
        onDismiss()
    }
    Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
        SheetTitle(stringResource(R.string.duration))
        FlowRow(Modifier.padding(horizontal = 24.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
            COMMON.forEach { AppChip(it == initial, { done(it) }, { Text(DateFormats.duration(context, it)) }) }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            FilledTonalIconButton({ minutes = ((minutes - 1) / STEP * STEP).coerceAtLeast(STEP) }) {
                Icon(Icons.Rounded.Remove, stringResource(R.string.duration_less))
            }
            Text(
                DateFormats.duration(context, minutes), Modifier.widthIn(min = 132.dp),
                style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
            )
            FilledTonalIconButton({ minutes = (minutes / STEP * STEP + STEP).coerceAtMost(QuickAddParser.MAX_DURATION) }) {
                Icon(Icons.Rounded.Add, stringResource(R.string.duration_more))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp, Alignment.End)) {
            if (initial != null) TextButton({ done(null) }) { Text(stringResource(R.string.clear)) }
            Button({ done(minutes) }, Modifier.height(52.dp)) { Text(stringResource(R.string.apply)) }
        }
    }
}
