package com.mea.todoapp.ui.achievements

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mea.todoapp.R
import com.mea.todoapp.domain.Achievement
import com.mea.todoapp.domain.Leaves
import com.mea.todoapp.ui.LocalSettings
import com.mea.todoapp.ui.mascot.Confetti
import com.mea.todoapp.ui.mascot.LeafColor
import com.mea.todoapp.ui.mascot.Mood
import com.mea.todoapp.ui.mascot.Sloth
import kotlinx.coroutines.launch

/** Fills the screen when something was unlocked. Several at once share one party. */
@Composable
fun Celebration(unlocked: List<Achievement>, onDone: () -> Unit, onShowAll: () -> Unit) = Dialog(
    onDone, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
) {
    // The one that took the most.
    val main = unlocked.maxBy { it.target }
    val look = main.look
    val enter = remember { Animatable(0f) }
    val settle = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { settle.animateTo(1f, tween(900, 250, FastOutSlowInEasing)) }
        enter.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 170f))
    }
    Box(Modifier.fillMaxSize().background(Color(0xE6101512)).clickable(remember { MutableInteractionSource() }, null, onClick = onDone), Alignment.Center) {
        // Large text needs the room as much as a small screen does.
        val compact = LocalConfiguration.current.let { it.screenHeightDp < 640 * it.fontScale }
        val follow = Modifier.graphicsLayer { alpha = settle.value; translationY = (1f - settle.value) * 24.dp.toPx() }
        Column(Modifier.widthIn(max = 420.dp).systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // The buttons stay in sight when the rest has to scroll.
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.badge_unlocked), Modifier.graphicsLayer { alpha = settle.value },
                    style = MaterialTheme.typography.titleMedium, color = Color(0xFFFFD66B),
                )
                Box(Modifier.size(if (compact) 190.dp else 260.dp), Alignment.Center) {
                    Rays(Color(look.color))
                    Badge(
                        look, true, if (compact) 112.dp else 148.dp,
                        Modifier.graphicsLayer {
                            scaleX = enter.value
                            scaleY = enter.value
                            rotationZ = (1f - enter.value) * -160f
                        },
                    )
                }
                Column(follow, Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    Text(
                        stringResource(look.title), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center,
                    )
                    Text(stringResource(look.goal), style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.76f), textAlign = TextAlign.Center)
                    if (LocalSettings.current.mascot) {
                        val leaves = unlocked.size * Leaves.BADGE
                        Text(
                            stringResource(R.string.leaves_won, pluralStringResource(R.plurals.leaves, leaves, leaves)),
                            Modifier.clip(CircleShape).background(LeafColor).padding(horizontal = 14.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge, color = Color.White,
                        )
                        Sloth(Mood.CHEER, Modifier.padding(top = 4.dp).size(if (compact) 100.dp else 125.dp, if (compact) 120.dp else 150.dp)) {}
                        Text(
                            stringResource(look.remark), Modifier.clip(MaterialTheme.shapes.medium).background(Color.White).padding(horizontal = 18.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge, color = Color(0xFF24201B), textAlign = TextAlign.Center,
                        )
                    }
                    val others = unlocked - main
                    if (others.isNotEmpty()) {
                        Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            others.take(MAX_OTHERS).forEach { other ->
                                val title = stringResource(other.look.title)
                                Badge(other.look, true, 44.dp, Modifier.semantics { contentDescription = title })
                            }
                            if (others.size > MAX_OTHERS) {
                                Text("+${others.size - MAX_OTHERS}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            }
                        }
                    }
                }
            }
            Row(follow.padding(top = 24.dp), Arrangement.spacedBy(10.dp)) {
                TextButton(onShowAll, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text(stringResource(R.string.all_badges)) }
                Button(onDone, colors = ButtonDefaults.buttonColors(Color(0xFFFFC93C), Color(0xFF2B2110))) { Text(stringResource(R.string.badge_great)) }
            }
        }
        Confetti(1)
    }
}

/** Beams that turn slowly behind the badge. They stop after a while. */
@Composable
private fun Rays(color: Color) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { turn.animateTo(1f, tween(14_000, easing = LinearOutSlowInEasing)) }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val radius = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), center, radius))
            val beam = Path().apply {
                moveTo(center.x, center.y)
                lineTo(center.x - radius * 0.13f, center.y - radius)
                lineTo(center.x + radius * 0.13f, center.y - radius)
                close()
            }
            val brush = Brush.radialGradient(listOf(Color(0x66FFE9A8), Color(0x00FFE9A8)), center, radius)
            repeat(BEAMS) { index -> rotate(turn.value * 140f + index * 360f / BEAMS, center) { drawPath(beam, brush) } }
        },
    )
}

private const val BEAMS = 12
private const val MAX_OTHERS = 4
