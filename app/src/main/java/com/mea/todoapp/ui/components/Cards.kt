package com.mea.todoapp.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.ResidentSloth
import com.mea.todoapp.ui.theme.card
import com.mea.todoapp.ui.theme.isDark
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay

private val OuterCorner = 24.dp
private val InnerCorner = 6.dp
val GroupGap = 3.dp

/** Rows of one group lie close together and are round only on the outside of the group. */
@Composable
fun groupShape(first: Boolean, last: Boolean): Shape {
    val top by animateDpAsState(if (first) OuterCorner else InnerCorner, label = "top")
    val bottom by animateDpAsState(if (last) OuterCorner else InnerCorner, label = "bottom")
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** Places a row of a lazy list as part of a group. */
@Composable
fun Modifier.groupRow(first: Boolean, last: Boolean): Modifier = this
    .padding(horizontal = 16.dp)
    .padding(bottom = if (last) 0.dp else GroupGap)
    .clip(groupShape(first, last))
    .background(MaterialTheme.colorScheme.card)

/** A group that is not part of a lazy list. Each child should be a [GroupItem] or paint its own background. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(OuterCorner)),
    Arrangement.spacedBy(GroupGap),
    content = content,
)

@Composable
fun GroupItem(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) = Box(
    modifier.fillMaxWidth().clip(RoundedCornerShape(InnerCorner)).background(MaterialTheme.colorScheme.card),
    content = content,
)

/** One card on its own. */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.card),
    content = content,
)

/** The large title at the top of a tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(TopAppBarDefaults.windowInsets)
        .heightIn(min = 72.dp)
        .padding(start = 24.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(
            title, Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    actions()
}

/** A round button that lies on the page like a small card. */
@Composable
fun RoundAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) = FilledIconButton(
    onClick, modifier.size(48.dp).padding(2.dp),
    colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.card, MaterialTheme.colorScheme.onSurface),
) { Icon(icon, label, Modifier.size(22.dp)) }

/** An icon on a tint of [color]. */
@Composable
fun IconBadge(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) = Box(
    modifier.size(size).background(color.copy(alpha = 0.16f), RoundedCornerShape(size * 0.36f)), Alignment.Center,
) { Icon(icon, null, Modifier.size(size * 0.55f), tint = readable(color)) }

@Composable
fun CountPill(count: Int, modifier: Modifier = Modifier) {
    if (count == 0) return
    Text(
        count.toString(),
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
            .defaultMinSize(minWidth = 26.dp)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** A short value on a tint, such as a date or a list. */
@Composable
fun ValuePill(text: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) = Row(
    modifier.background(color.copy(alpha = 0.14f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
    Arrangement.spacedBy(6.dp),
    Alignment.CenterVertically,
) {
    if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = color)
    Text(text, style = MaterialTheme.typography.labelLarge, color = readable(color), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun AppChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected, onClick, label, modifier.heightIn(min = 38.dp),
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = CircleShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.card,
            labelColor = colors.onSurface,
            iconColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.primary,
            selectedLabelColor = colors.onPrimary,
            selectedLeadingIconColor = colors.onPrimary,
            selectedTrailingIconColor = colors.onPrimary,
        ),
    )
}

@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = DropdownMenu(
    expanded, onDismiss,
    shape = MaterialTheme.shapes.medium,
    containerColor = if (MaterialTheme.colorScheme.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.card,
    content = content,
)

private const val REPLY_MILLIS = 4_500L

/** The colorful card that opens a screen and says how far along things are. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeroCard(
    title: String,
    text: String,
    progress: Float,
    modifier: Modifier = Modifier,
    margin: Dp = 16.dp,
    /** Who hangs from the top edge of the card, if the mascot is around. */
    mascot: (() -> Mood)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (scheme.isDark) scheme.primaryContainer else scheme.primary
    val onContainer = if (scheme.isDark) scheme.onPrimaryContainer else scheme.onPrimary
    Box(
        modifier
            .padding(horizontal = margin)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(container, scheme.tertiary.copy(alpha = 0.45f).compositeOver(container)))),
    ) {
        val decoration = onContainer.copy(alpha = 0.08f)
        Box(Modifier.matchParentSize()) {
            Box(Modifier.align(Alignment.TopEnd).offset(56.dp, (-64).dp).size(200.dp).background(decoration, MaterialShapes.Cookie9Sided.toShape()))
            Box(Modifier.align(Alignment.BottomStart).offset((-40).dp, 48.dp).size(110.dp).background(decoration, MaterialShapes.Clover4Leaf.toShape()))
        }
        if (mascot != null && LocalSettings.current.mascot) {
            val mood = mascot()
            var poked by remember { mutableStateOf<Int?>(null) }
            LaunchedEffect(poked) {
                if (poked == null) return@LaunchedEffect
                delay(REPLY_MILLIS)
                poked = null
            }
            val replies = stringArrayResource(R.array.mascot_poked)
            val said = poked?.let { replies[it % replies.size] } ?: text
            Column(
                Modifier.heightIn(min = 142.dp).padding(start = 24.dp, end = 134.dp, top = 16.dp, bottom = 16.dp).animateContentSize(),
                Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = onContainer)
                AnimatedContent(said, transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(90)) }, label = "reply") {
                    Text(it, style = MaterialTheme.typography.bodyLarge, color = onContainer.copy(alpha = 0.86f))
                }
                ProgressLine(progress, onContainer, Modifier.padding(top = 8.dp))
            }
            ResidentSloth(mood, Modifier.align(Alignment.TopEnd).padding(end = 18.dp).size(108.dp, 130.dp)) {
                poked = Random.nextInt(1_000)
            }
        } else {
            Row(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineMedium, color = onContainer)
                    Text(text, style = MaterialTheme.typography.bodyLarge, color = onContainer.copy(alpha = 0.86f))
                }
                ProgressRing(progress, onContainer, onContainer.copy(alpha = 0.24f))
            }
        }
    }
}

/** Fills up when the screen opens. */
@Composable
private fun filling(progress: Float): State<Float> {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    return animateFloatAsState(if (started) progress.coerceIn(0f, 1f) else 0f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "progress")
}

@Composable
private fun ProgressLine(progress: Float, color: Color, modifier: Modifier) = Row(
    modifier.clearAndSetSemantics {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
) {
    val shown by filling(progress)
    val stroke = with(LocalDensity.current) { Stroke(6.dp.toPx(), cap = StrokeCap.Round) }
    LinearWavyProgressIndicator(
        { shown.coerceIn(0f, 1f) }, Modifier.weight(1f), color, color.copy(alpha = 0.24f), stroke, stroke,
        // A wave needs some length to look like one.
        amplitude = { if (it <= 0.2f || it >= 0.97f) 0f else 0.8f }, wavelength = 26.dp, waveSpeed = 0.dp,
    )
    Text(stringResource(R.string.percent, (progress.coerceIn(0f, 1f) * 100).roundToInt()), style = MaterialTheme.typography.titleSmall, color = color)
}

@Composable
private fun ProgressRing(progress: Float, color: Color, track: Color) {
    val shown by filling(progress)
    Box(Modifier.size(88.dp).clearAndSetSemantics {}, Alignment.Center) {
        val stroke = with(LocalDensity.current) { Stroke(7.dp.toPx(), cap = StrokeCap.Round) }
        CircularWavyProgressIndicator(
            { shown.coerceIn(0f, 1f) }, Modifier.fillMaxSize(), color, track, stroke, stroke,
            // Standing still, it does not keep the screen busy.
            amplitude = { if (it <= 0.05f || it >= 0.97f) 0f else 0.8f }, wavelength = 26.dp, waveSpeed = 0.dp,
        )
        if (progress >= 1f) {
            Icon(Icons.Rounded.Check, null, Modifier.size(40.dp), tint = color)
        } else {
            Text(stringResource(R.string.percent, (progress * 100).roundToInt()), style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}

/** A number with what it means under it. */
@Composable
fun StatTile(icon: ImageVector, color: Color, value: String, label: String, modifier: Modifier = Modifier) = Column(
    modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.card).padding(16.dp),
) {
    IconBadge(icon, color, Modifier.padding(bottom = 12.dp), 36.dp)
    // As high as the others, even if the text had to shrink.
    Box(Modifier.heightIn(min = 36.dp), Alignment.CenterStart) { FitText(value, MaterialTheme.typography.headlineSmall) }
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
