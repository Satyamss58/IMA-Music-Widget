package com.music.spotui.ui.immersive.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.music.spotui.ui.immersive.Immersive

private val ChipShape = RoundedCornerShape(20.dp)
private val ActiveChipFill = Color(0xFFF3EFE6)
private val ActiveChipInk = Color(0xFF0E1117)

@Composable
internal fun ImmersiveChipRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(PaddingValues(horizontal = Immersive.Gutter, vertical = 6.dp)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun ImmersiveChip(
    label: String,
    selected: Boolean,
    shape: androidx.compose.ui.graphics.Shape = ChipShape,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val ink = if (selected) ActiveChipInk else Immersive.Text
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) ActiveChipFill else Immersive.Raised)
            .then(if (selected) Modifier else Modifier.border(1.dp, Immersive.Separator, shape))
            .clickable(role = Role.Button) {
                if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = ink, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = Immersive.Subhead.copy(
                color = ink,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

private val JoinedStart = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
private val JoinedEnd = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)

private fun facetIcon(id: String): ImageVector = when (id) {
    "" -> Icons.Rounded.LibraryMusic
    "music-chip" -> Icons.Rounded.Album
    "podcasts-chip" -> Icons.Rounded.PlayArrow
    else -> Icons.Rounded.Bookmark
}

@Composable
internal fun ImmersiveHomeFacets(
    facet: String,
    labels: Map<String, String>,
    podcasts: Boolean,
    audiobooks: Boolean,
    select: (String) -> Unit,
) {
    val parent = com.music.spotui.data.entity.HomeSubChips.parentOf(facet) ?: facet
    val subs = com.music.spotui.data.entity.HomeSubChips.byParent[parent].orEmpty()
    ImmersiveChipRow {
        if (facet.isEmpty()) {
            ImmersiveChip(labels[""].orEmpty(), selected = true, leadingIcon = facetIcon("")) {}
            for (id in listOfNotNull("music-chip", "podcasts-chip".takeIf { podcasts }, "audiobooks-chip".takeIf { audiobooks })) {
                ImmersiveChip(labels[id].orEmpty(), selected = false, leadingIcon = facetIcon(id)) { select(id) }
            }
            return@ImmersiveChipRow
        }
        Box(
            Modifier.clip(ChipShape).background(Immersive.Raised).border(1.dp, Immersive.Separator, ChipShape)
                .clickable(role = Role.Button) { select("") }.padding(horizontal = 9.dp, vertical = 7.dp),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = labels[""], tint = Immersive.Text, modifier = Modifier.size(18.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            ImmersiveChip(
                labels[parent] ?: subs.firstOrNull { it.first == parent }?.second.orEmpty(),
                selected = true,
                shape = if (subs.isEmpty()) ChipShape else JoinedStart,
                leadingIcon = facetIcon(parent),
            ) { select(parent) }
            subs.forEachIndexed { i, (id, label) ->
                val shown = androidx.compose.runtime.remember(id) {
                    androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visibleState = shown,
                    enter = androidx.compose.animation.expandHorizontally(expandFrom = Alignment.Start) + androidx.compose.animation.fadeIn(),
                ) {
                    ImmersiveChip(
                        label,
                        selected = facet == id,
                        shape = if (i == subs.lastIndex) JoinedEnd else RoundedCornerShape(6.dp),
                    ) { select(id) }
                }
            }
        }
    }
}
