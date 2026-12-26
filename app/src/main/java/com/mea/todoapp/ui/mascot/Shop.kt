package com.mea.todoapp.ui.mascot

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mea.todoapp.R
import com.mea.todoapp.domain.Decor
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Palette
import com.mea.todoapp.ui.components.ValuePill
import com.mea.todoapp.ui.theme.card

val LeafColor = Color(Palette.colors[7])

/** Something to spend leaves on. */
internal class Ware(@param:StringRes val name: Int, @param:StringRes val remark: Int, val price: Int)

internal val Outfit.ware: Ware
    get() = when (this) {
        Outfit.HEADBAND -> Ware(R.string.outfit_headband, R.string.outfit_headband_remark, price)
        Outfit.WHISTLE -> Ware(R.string.outfit_whistle, R.string.outfit_whistle_remark, price)
        Outfit.FLOWER -> Ware(R.string.outfit_flower, R.string.outfit_flower_remark, price)
        Outfit.SCARF -> Ware(R.string.outfit_scarf, R.string.outfit_scarf_remark, price)
        Outfit.GLASSES -> Ware(R.string.outfit_glasses, R.string.outfit_glasses_remark, price)
        Outfit.BOW_TIE -> Ware(R.string.outfit_bow_tie, R.string.outfit_bow_tie_remark, price)
        Outfit.CAP -> Ware(R.string.outfit_cap, R.string.outfit_cap_remark, price)
        Outfit.BEANIE -> Ware(R.string.outfit_beanie, R.string.outfit_beanie_remark, price)
        Outfit.HEART_GLASSES -> Ware(R.string.outfit_heart_glasses, R.string.outfit_heart_glasses_remark, price)
        Outfit.HEADPHONES -> Ware(R.string.outfit_headphones, R.string.outfit_headphones_remark, price)
        Outfit.MEDAL -> Ware(R.string.outfit_medal, R.string.outfit_medal_remark, price)
        Outfit.MONOCLE -> Ware(R.string.outfit_monocle, R.string.outfit_monocle_remark, price)
        Outfit.TOP_HAT -> Ware(R.string.outfit_top_hat, R.string.outfit_top_hat_remark, price)
        Outfit.CROWN -> Ware(R.string.outfit_crown, R.string.outfit_crown_remark, price)
    }

internal val Decor.ware: Ware
    get() = when (this) {
        Decor.CUSHION -> Ware(R.string.decor_cushion, R.string.decor_cushion_remark, price)
        Decor.MUG -> Ware(R.string.decor_mug, R.string.decor_mug_remark, price)
        Decor.PLANT -> Ware(R.string.decor_plant, R.string.decor_plant_remark, price)
        Decor.BUNTING -> Ware(R.string.decor_bunting, R.string.decor_bunting_remark, price)
        Decor.CLOCK -> Ware(R.string.decor_clock, R.string.decor_clock_remark, price)
        Decor.LANTERN -> Ware(R.string.decor_lantern, R.string.decor_lantern_remark, price)
        Decor.KITE -> Ware(R.string.decor_kite, R.string.decor_kite_remark, price)
        Decor.LIGHTS -> Ware(R.string.decor_lights, R.string.decor_lights_remark, price)
        Decor.RADIO -> Ware(R.string.decor_radio, R.string.decor_radio_remark, price)
        Decor.BALLOON -> Ware(R.string.decor_balloon, R.string.decor_balloon_remark, price)
        Decor.SNAIL -> Ware(R.string.decor_snail, R.string.decor_snail_remark, price)
        Decor.STATUE -> Ware(R.string.decor_statue, R.string.decor_statue_remark, price)
    }

@Composable
fun LeafPill(leaves: Int, modifier: Modifier = Modifier) {
    val label = pluralStringResource(R.plurals.leaves, leaves, leaves)
    ValuePill(leaves.toString(), LeafColor, modifier.clearAndSetSemantics { contentDescription = label }, Icons.Rounded.Eco)
}

/** [status] says what has become of it once it is owned. */
@Composable
internal fun WareTile(ware: Ware, status: String?, isUsed: Boolean, isTrying: Boolean, onClick: () -> Unit, picture: @Composable (Modifier) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isTrying) LeafColor else if (isUsed) colors.primary else Color.Transparent, label = "outline")
    val label = status ?: pluralStringResource(R.plurals.leaves, ware.price, ware.price)
    Column(
        Modifier
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .border(2.dp, outline, MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = label }
            .padding(8.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally,
    ) {
        picture(Modifier.fillMaxWidth().aspectRatio(1.05f).clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh).padding(6.dp))
        Text(
            stringResource(ware.name), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.heightIn(min = 34.dp).padding(bottom = 4.dp).clearAndSetSemantics {}, Alignment.Center) {
            if (status != null) Text(status, style = MaterialTheme.typography.labelMedium, color = if (isUsed) colors.primary else colors.onSurfaceVariant)
            else LeafPill(ware.price)
        }
    }
}

@Composable
internal fun Checkout(ware: Ware, leaves: Int, onCancel: () -> Unit, onBuy: () -> Unit) = Surface(
    Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp).widthIn(max = 560.dp),
    shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.card, shadowElevation = 10.dp,
) {
    val missing = ware.price - leaves
    Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(ware.name), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (missing > 0) pluralStringResource(R.plurals.leaves_missing, missing, missing) else pluralStringResource(R.plurals.leaves, ware.price, ware.price),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onCancel) { Text(stringResource(R.string.put_back)) }
        Button(onBuy, enabled = missing <= 0) { Text(stringResource(R.string.buy)) }
    }
}
