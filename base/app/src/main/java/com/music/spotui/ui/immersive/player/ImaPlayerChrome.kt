package com.music.spotui.ui.immersive.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.myspoti.engine.R
import com.music.spotui.di.Haptics
import com.music.spotui.ui.components.GlyphSwap
import com.music.spotui.ui.components.LoadedFade
import com.music.spotui.ui.components.RepeatIcons
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.shell.LocalImmersiveBackdrop
import com.music.spotui.ui.immersive.shell.immersiveLiquidGlass
import kotlinx.coroutines.launch

internal val IMA_TOP_BAR_HEIGHT = 56.dp

@Composable
internal fun ImaPlayerTopBar(
    subtitle: String,
    showTitle: Boolean = true,
    onClose: () -> Unit,
    onMore: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IMA_TOP_BAR_HEIGHT)
            .dragToClose()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val topBackdrop = LocalImmersiveBackdrop.current
        Box(
            modifier = Modifier
                .size(40.dp)
                .let { if (topBackdrop != null) it.immersiveLiquidGlass(shape = CircleShape, page = topBackdrop) else it.clip(CircleShape) }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                    Haptics.click()
                    onClose()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(28.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showTitle) {
                Text(
                    text = "Now Playing",
                    style = Immersive.Caption.copy(fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.54f)),
                    maxLines = 1,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = Immersive.BodyStrong.copy(fontSize = 14.sp, lineHeight = 18.sp, color = Color.White),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (onMore != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .let { if (topBackdrop != null) it.immersiveLiquidGlass(shape = CircleShape, page = topBackdrop) else it.clip(CircleShape) }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                        Haptics.click()
                        onMore()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.immersive_player_more),
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            Spacer(Modifier.size(40.dp))
        }
    }
}

@Composable
internal fun ImaTransportRow(
    isPlaying: Boolean,
    isLoading: Boolean,
    shuffleEnabled: Boolean,
    smartEnabled: Boolean,
    repeatMode: Int,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    compact: Boolean = false,
) {
    val circleSize = if (compact) 56.dp else 66.dp
    val playIconSize = if (compact) 30.dp else 34.dp
    val skipSize = if (compact) 30.dp else 34.dp
    val sideSize = if (compact) 20.dp else 22.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeGlyph(
            icon = if (smartEnabled) Icons.Rounded.AutoAwesome else BitChordPlayerIcons.Shuffle,
            contentDescription = stringResource(
                when {
                    smartEnabled -> R.string.smart_shuffle_title
                    shuffleEnabled -> R.string.immersive_player_shuffle_on
                    else -> R.string.immersive_player_shuffle_off
                },
            ),
            active = shuffleEnabled,
            size = sideSize,
            onClick = onToggleShuffle,
        )
        SkipGlyph(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = stringResource(R.string.immersive_player_previous),
            size = skipSize,
            kickDirection = -1,
            onClick = onPrevious,
        )
        PlayCircleButton(
            isPlaying = isPlaying,
            isLoading = isLoading,
            circleSize = circleSize,
            iconSize = playIconSize,
            onClick = onPlayPause,
        )
        SkipGlyph(
            icon = Icons.Rounded.SkipNext,
            contentDescription = stringResource(R.string.immersive_player_next),
            size = skipSize,
            kickDirection = 1,
            onClick = onNext,
        )
        ModeGlyph(
            icon = when (repeatMode) {
                ImmersiveRepeat.ONE -> Icons.Rounded.RepeatOne
                ImmersiveRepeat.ONCE -> RepeatIcons.once
                else -> BitChordPlayerIcons.Repeat
            },
            contentDescription = when (repeatMode) {
                ImmersiveRepeat.ONE -> stringResource(R.string.immersive_player_repeat_one)
                ImmersiveRepeat.ONCE -> stringResource(R.string.immersive_player_repeat_once)
                ImmersiveRepeat.ALL -> stringResource(R.string.immersive_player_repeat_all)
                else -> stringResource(R.string.immersive_player_repeat_off)
            },
            active = repeatMode != ImmersiveRepeat.OFF,
            size = sideSize,
            onClick = onCycleRepeat,
        )
    }
}

@Composable
private fun PlayCircleButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    circleSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 700f),
        label = "imaPlayCircleScale",
    )
    val playDesc = stringResource(if (isPlaying) R.string.immersive_player_pause else R.string.immersive_player_play)
    Box(
        modifier = Modifier
            .size(circleSize)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(Color.White)
            .clickable(interactionSource = src, indication = null, enabled = !isLoading) {
                Haptics.click()
                onClick()
            }
            .semantics { if (!isLoading) this.contentDescription = playDesc },
        contentAlignment = Alignment.Center,
    ) {
        LoadedFade(isLoading) { loading ->
            if (loading) {
                CircularProgressIndicator(color = Color(0xFF111318), strokeWidth = 2.6.dp, modifier = Modifier.size(iconSize * 0.72f))
            } else {
                GlyphSwap(isPlaying) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF111318),
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}

@Composable
private fun SkipGlyph(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    kickDirection: Int,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.62f, stiffness = 700f), label = "imaSkipScale")
    val scope = rememberCoroutineScope()
    val kickX = remember { Animatable(0f) }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(interactionSource = src, indication = null, role = Role.Button) {
                Haptics.click()
                scope.launch {
                    kickX.snapTo(0f)
                    kickX.animateTo(kickDirection * 7f, tween(80, easing = FastOutSlowInEasing))
                    kickX.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 540f))
                }
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size).graphicsLayer {
                translationX = kickX.value.dp.toPx()
                scaleX = pressScale
                scaleY = pressScale
            },
        )
    }
}

@Composable
private fun ModeGlyph(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                Haptics.click()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Immersive.Accent else Color.White.copy(alpha = 0.52f),
                modifier = Modifier.size(size),
            )
            if (active) {
                Spacer(Modifier.height(3.dp))
                Box(Modifier.size(4.dp).clip(CircleShape).background(Immersive.Accent))
            }
        }
    }
}

@Composable
internal fun ImaUpNextBar(
    contextLabel: String,
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    deviceActive: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    val radio = com.music.spotui.radio.RadioPlayer.isActive()
    val queueEnabled = !radio || queueOpen
    val lyricsEnabled = !radio || lyricsOpen
    val shape = RoundedCornerShape(16.dp)
    val subText = when {
        queueOpen -> stringResource(R.string.immersive_player_queue_close)
        contextLabel.isNotBlank() -> contextLabel
        else -> stringResource(R.string.immersive_player_queue)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base ->
                val backdrop = LocalImmersiveBackdrop.current
                if (backdrop != null) {
                    base.immersiveLiquidGlass(shape = shape, page = backdrop)
                } else {
                    base.clip(shape)
                        .background(Color.White.copy(alpha = 0.055f))
                        .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
                }
            }
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (queueEnabled) Modifier else Modifier.alpha(0.35f))
                .clickable(
                    enabled = queueEnabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                ) {
                    Haptics.click()
                    onToggleQueue()
                },
        ) {
            if (queueOpen || contextLabel.isNotBlank()) {
                Text(
                    text = "Up next",
                    style = Immersive.Caption.copy(fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.50f)),
                    maxLines = 1,
                )
            }
            Text(
                text = subText,
                style = Immersive.BodyStrong.copy(fontSize = 13.5.sp, lineHeight = 18.sp, color = Color.White),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        FooterIconBtn(
            icon = BitChordPlayerIcons.LyricsQuote,
            contentDescription = stringResource(if (lyricsOpen) R.string.immersive_player_lyrics_close else R.string.immersive_player_lyrics),
            highlighted = lyricsOpen,
            enabled = lyricsEnabled,
            onClick = onToggleLyrics,
        )
        FooterIconBtn(
            icon = if (deviceActive) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
            contentDescription = stringResource(R.string.immersive_player_devices),
            highlighted = deviceActive,
            enabled = true,
            onClick = onOpenDevices,
        )
        FooterIconBtn(
            icon = if (queueOpen) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
            contentDescription = stringResource(if (queueOpen) R.string.immersive_player_queue_close else R.string.immersive_player_queue),
            highlighted = queueOpen,
            enabled = queueEnabled,
            iconSize = 24.dp,
            onClick = onToggleQueue,
        )
    }
}

@Composable
private fun FooterIconBtn(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    enabled: Boolean,
    iconSize: Dp = 20.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(if (highlighted) Immersive.Accent.copy(alpha = 0.18f) else Color.Transparent)
            .then(if (enabled) Modifier else Modifier.alpha(0.30f))
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                Haptics.click()
                onClick()
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) Immersive.Accent else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(iconSize),
        )
    }
}
