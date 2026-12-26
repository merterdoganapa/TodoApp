package com.mea.todoapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mea.todoapp.R
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.domain.TaskList
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.ResidentSloth
import com.mea.todoapp.ui.theme.card

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) = TopAppBar(
    title = { Text(title, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    navigationIcon = { RoundAction(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack, Modifier.padding(start = 8.dp)) },
    actions = {
        actions()
        Spacer(Modifier.width(8.dp))
    },
    colors = pageBarColors(),
)

/** The bar keeps the color of the page, also when content scrolls under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun pageBarColors() = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) = ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
) { content() }

/** The name of a list, tag, filter or habit. Opens the keyboard when there is no name yet. */
@Composable
fun NameField(
    value: String,
    onChange: (String) -> Unit,
    label: Int = R.string.name,
    error: String? = null,
    autoFocus: Boolean = value.isEmpty(),
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) focus.requestFocus() }
    AppTextField(
        value, onChange, stringResource(label), Modifier.focusRequester(focus),
        error = error,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
    )
}

/** A single line on a card of its own. */
@Composable
fun AppTextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val card = MaterialTheme.colorScheme.card
    TextField(
        value, onChange, modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.medium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = card, unfocusedContainerColor = card, errorContainerColor = card,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
fun SheetTitle(text: String) = Text(
    text,
    Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.headlineSmall,
)

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, count: Int = 0, action: @Composable (() -> Unit)? = null) = Row(
    modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 24.dp, end = 12.dp, top = 12.dp),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterVertically,
) {
    Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f, fill = false).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        CountPill(count)
    }
    action?.invoke()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, mascot: Mood = Mood.SIT) = Column(
    modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 40.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val colors = MaterialTheme.colorScheme
    val scale = remember { Animatable(0.6f) }
    val motion = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { scale.animateTo(1f, motion) }
    Box(Modifier.padding(bottom = 12.dp).size(168.dp).scale(scale.value), Alignment.Center) {
        Box(Modifier.align(Alignment.TopEnd).size(44.dp).background(colors.tertiaryContainer, MaterialShapes.Clover4Leaf.toShape()))
        Box(Modifier.align(Alignment.BottomStart).size(30.dp).background(colors.secondaryContainer, CircleShape))
        Box(Modifier.size(132.dp).background(colors.primaryContainer, MaterialShapes.Cookie9Sided.toShape()), Alignment.Center) {
            if (!LocalSettings.current.mascot) Icon(icon, null, Modifier.size(56.dp), tint = colors.onPrimaryContainer)
        }
        if (LocalSettings.current.mascot) ResidentSloth(mascot, Modifier.size(140.dp, 168.dp))
    }
    Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** The same in one row, for a place under something large, where the picture would end up below the fold. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyRow(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().groupRow(first = true, last = true).padding(18.dp),
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(56.dp).background(colors.primaryContainer, MaterialShapes.Cookie9Sided.toShape()), Alignment.Center) {
        Icon(icon, null, Modifier.size(26.dp), tint = colors.onPrimaryContainer)
    }
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

/** One line in a sheet or dialog that picks something. */
@Composable
fun ChoiceRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
) = Row(
    modifier
        .padding(horizontal = 12.dp)
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    leading?.invoke()
    Text(
        text, Modifier.weight(1f),
        style = MaterialTheme.typography.bodyLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Color.Unspecified,
        fontWeight = if (selected) FontWeight.Bold else null,
    )
    if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = {
        TextButton({
            onConfirm()
            onDismiss()
        }) { Text(confirm) }
    },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)

/** Asks for a name and nothing else. */
@Composable
fun NameDialog(title: Int, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val save = {
        if (field.text.isNotBlank()) {
            onSave(field.text.trim())
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                field, { field = it }, Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                shape = MaterialTheme.shapes.medium,
            )
        },
        confirmButton = { TextButton(save, enabled = field.text.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun ColorPicker(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) = FlowRow(
    modifier, horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    Palette.colors.forEachIndexed { index, color ->
        val label = stringResource(R.string.color_number, index + 1)
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .selectable(color == selected, role = Role.RadioButton) { onSelect(color) }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            ColorDot(Color(color), color == selected)
        }
    }
}

/** The chosen color stands out by its shape as well. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColorDot(color: Color, selected: Boolean) = Box(
    Modifier.size(if (selected) 42.dp else 34.dp).background(color, if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape),
    contentAlignment = Alignment.Center,
) { if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = Color.White) }

@Composable
fun EmojiPicker(options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) = FlowRow(
    modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    options.forEach { emoji ->
        Box(
            Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(if (emoji == selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .selectable(emoji == selected, role = Role.RadioButton) { onSelect(emoji) },
            contentAlignment = Alignment.Center,
        ) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
    }
}

/** An emoji on a tint of its list's or habit's color. */
@Composable
fun EmojiBadge(emoji: String, color: Int, modifier: Modifier = Modifier, size: Dp = 44.dp) = Box(
    modifier.size(size).background(Color(color).copy(alpha = 0.18f), RoundedCornerShape(size * 0.36f)),
    contentAlignment = Alignment.Center,
) { Text(emoji, fontSize = (size.value * 0.48f).sp) }

@Composable
fun ListPickerSheet(lists: List<TaskList>, selectedId: Long?, onSelect: (TaskList?) -> Unit, onDismiss: () -> Unit) =
    AppSheet(onDismiss) {
        androidx.compose.foundation.lazy.LazyColumn {
            item { SheetTitle(stringResource(R.string.move_to_list)) }
            item {
                ChoiceRow(stringResource(R.string.inbox), selectedId == null, {
                    onSelect(null)
                    onDismiss()
                }, leading = { IconBadge(Icons.Rounded.Inbox, MaterialTheme.colorScheme.primary) })
            }
            items(lists.size) { index ->
                val list = lists[index]
                ChoiceRow(list.name, selectedId == list.id, {
                    onSelect(list)
                    onDismiss()
                }, leading = { EmojiBadge(list.emoji, list.color, size = 40.dp) })
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }

/** A row of a [Group]. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    icon: ImageVector? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    /** Off next to a wide [trailing], where a narrow column would break words in the middle. */
    wrapValue: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) = GroupItem(modifier) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        if (icon != null) IconBadge(icon, color)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            val lines = if (wrapValue) listOfNotNull(value) else value.orEmpty().lines().filter { it.isNotEmpty() }
            lines.forEach {
                Text(
                    it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (wrapValue) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

/** One line that gets smaller instead of losing its end, for places that cannot grow. */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) = Text(
    text, modifier,
    color = color,
    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
    style = style,
)
