package com.mea.todoapp.ui.journey

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mea.todoapp.R
import com.mea.todoapp.domain.Stop
import com.mea.todoapp.ui.components.DateFormats
import com.mea.todoapp.ui.components.FitText
import com.mea.todoapp.ui.components.keepIn
import com.mea.todoapp.ui.components.share
import com.mea.todoapp.ui.mascot.LocalOutfits
import com.mea.todoapp.ui.mascot.SlothPainter
import java.time.LocalDate
import kotlinx.coroutines.launch

@get:StringRes
val Stop.title: Int
    get() = when (this) {
        Stop.GATE -> R.string.stop_gate
        Stop.BUS_STOP -> R.string.stop_bus
        Stop.PARK -> R.string.stop_park
        Stop.POND -> R.string.stop_pond
        Stop.COAST -> R.string.stop_coast
        Stop.BRIDGE -> R.string.stop_bridge
        Stop.BALLOONS -> R.string.stop_balloons
        Stop.MOUNTAIN -> R.string.stop_mountain
        Stop.CAMP -> R.string.stop_camp
        Stop.ISLAND -> R.string.stop_island
    }

@get:StringRes
private val Stop.message: Int
    get() = when (this) {
        Stop.GATE -> R.string.card_gate
        Stop.BUS_STOP -> R.string.card_bus
        Stop.PARK -> R.string.card_park
        Stop.POND -> R.string.card_pond
        Stop.COAST -> R.string.card_coast
        Stop.BRIDGE -> R.string.card_bridge
        Stop.BALLOONS -> R.string.card_balloons
        Stop.MOUNTAIN -> R.string.card_mountain
        Stop.CAMP -> R.string.card_camp
        Stop.ISLAND -> R.string.card_island
    }

private val Paper = Color(0xFFFFFBF0)
private val Ink = Color(0xFF3B3A52)
private val FaintInk = Color(0xFF6B6A80)
private const val RATIO = 1.5f

/** Laid out as if it were always 360 wide, so that it is the same card in every size. */
@Composable
private fun Card(modifier: Modifier, content: @Composable () -> Unit) = BoxWithConstraints(modifier.aspectRatio(RATIO)) {
    CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / 360f, 1f)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(Paper)) { content() }
    }
}

/** The side with the picture. */
@Composable
fun PostcardFront(stop: Stop, modifier: Modifier = Modifier) = Card(modifier) {
    val outfits = LocalOutfits.current
    val painter = remember { SlothPainter() }
    Box(Modifier.fillMaxSize().padding(10.dp).clip(RoundedCornerShape(6.dp))) {
        Spacer(Modifier.fillMaxSize().drawBehind { scenery(stop, outfits, painter) })
        FitText(
            stringResource(stop.title),
            MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black, shadow = Shadow(Color(0xB3000000), Offset(0f, 3f), 10f)),
            Modifier.align(Alignment.TopStart).padding(horizontal = 14.dp, vertical = 8.dp), Color.White,
        )
    }
}

/** The side with the writing. */
@Composable
private fun PostcardBack(stop: Stop, arrived: LocalDate?) = Card(Modifier.fillMaxWidth()) {
    val context = LocalContext.current
    Row(Modifier.fillMaxSize().padding(18.dp)) {
        Column(Modifier.weight(1.25f).fillMaxHeight()) {
            Text(stringResource(stop.message), Modifier.weight(1f), color = Ink, fontSize = 16.sp, lineHeight = 22.sp, fontStyle = FontStyle.Italic, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.card_signature), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        }
        Spacer(Modifier.padding(horizontal = 14.dp).width(1.5.dp).fillMaxHeight().background(Color(0x333B3A52)))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.fillMaxWidth().height(92.dp)) {
                Stamp(stop, Modifier.align(Alignment.TopEnd))
                if (arrived != null) Postmark(DateFormats.date(context, arrived, LocalDate.MIN), Modifier.align(Alignment.BottomStart))
            }
            Spacer(Modifier.weight(1f))
            listOf(stringResource(R.string.card_to), stringResource(R.string.card_address), stringResource(R.string.distance_from_home, distance(stop.meters))).forEach {
                Text(it, Modifier.padding(top = 9.dp), color = FaintInk, fontSize = 13.sp, maxLines = 1)
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color(0x333B3A52)))
            }
        }
    }
}

@Composable
private fun Stamp(stop: Stop, modifier: Modifier) {
    val outfits = LocalOutfits.current
    val painter = remember { SlothPainter() }
    Box(modifier.size(62.dp, 74.dp).shadow(2.dp, RoundedCornerShape(2.dp)).background(Color.White).padding(5.dp).border(1.dp, Color(0x333B3A52))) {
        Spacer(Modifier.fillMaxSize().clip(RoundedCornerShape(1.dp)).drawBehind { scenery(stop, outfits, painter) })
        Text(
            stringResource(R.string.card_stamp), Modifier.align(Alignment.BottomEnd).background(Color(0xB3FFFFFF)).padding(horizontal = 3.dp),
            color = Ink, fontSize = 7.sp, lineHeight = 9.sp, maxLines = 1, fontWeight = FontWeight.Black,
        )
    }
}

@Composable
private fun Postmark(date: String, modifier: Modifier) = Box(
    modifier.size(74.dp).graphicsLayer { rotationZ = -14f }.drawBehind {
        val ink = Color(0x99455A9C)
        drawCircle(ink, size.minDimension / 2 - 2.dp.toPx(), style = Stroke(2.dp.toPx()))
        drawCircle(ink, size.minDimension / 2 - 7.dp.toPx(), style = Stroke(1.dp.toPx()))
        for (i in 0..2) {
            val y = size.height * (0.34f + i * 0.16f)
            drawLine(ink, Offset(size.width * 0.98f, y), Offset(size.width * 1.3f, y), 1.6.dp.toPx())
        }
    },
    Alignment.Center,
) {
    Text(date, Modifier.padding(horizontal = 9.dp), color = Color(0xCC455A9C), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
}

/** A card in the hand. A tap turns it over. */
@Composable
internal fun PostcardDialog(stop: Stop, arrived: LocalDate?, onDismiss: () -> Unit) = Dialog(
    onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var isTurned by remember { mutableStateOf(false) }
    val turn = remember { Animatable(0f) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 190f)) }
    LaunchedEffect(isTurned) { turn.animateTo(if (isTurned) 180f else 0f, spring(dampingRatio = 0.72f, stiffness = 120f)) }
    Box(Modifier.fillMaxSize().background(Color(0xE6101512)).clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()).systemBarsPadding().padding(horizontal = 16.dp, vertical = 24.dp),
            Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally,
        ) {
            val title = stringResource(stop.title)
            val message = stringResource(stop.message)
            Box(
                Modifier
                    .graphicsLayer {
                        translationY = (1f - enter.value) * 260.dp.toPx()
                        rotationZ = (1f - enter.value) * -22f - 2f
                        alpha = (enter.value * 2f).coerceIn(0f, 1f)
                        rotationY = turn.value
                        cameraDistance = 16f * density
                    }
                    .shadow(18.dp, RoundedCornerShape(12.dp))
                    .clickable(remember { MutableInteractionSource() }, null, onClickLabel = stringResource(R.string.card_turn)) { isTurned = !isTurned }
                    .semantics {
                        contentDescription = if (isTurned) message else title
                        liveRegion = LiveRegionMode.Polite
                    },
            ) {
                val isBack by remember { derivedStateOf { turn.value > 90f } }
                // Seen from behind, the writing would be the wrong way round. That is put right outside of the picture that is sent.
                Box(Modifier.graphicsLayer { rotationY = if (isBack) 180f else 0f }.keepIn(layer).clearAndSetSemantics {}) {
                    if (isBack) PostcardBack(stop, arrived) else PostcardFront(stop, Modifier.fillMaxWidth())
                }
            }
            Text(stringResource(R.string.card_hint), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.76f), textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) { Text(stringResource(R.string.close)) }
                Button(
                    { scope.launch { context.share(layer.toImageBitmap(), "postcard") } },
                    colors = ButtonDefaults.buttonColors(Color(0xFFFFC93C), Color(0xFF2B2110)),
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(20.dp))
                    Text(stringResource(R.string.share), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
