package com.music.spotui.ui.immersive.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.myspoti.engine.R
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.integration.compose.placeholder
import com.music.spotui.di.Haptics
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.components.titleMarquee
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.shell.LocalImmersiveBackdrop
import com.music.spotui.ui.immersive.shell.immersiveLiquidGlass
import com.music.spotui.ui.navigation.PlayerSheet
import com.music.spotui.ui.viewmodel.PlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private val GLYPH_SLOT = 36.dp
private val ART_CORNER = 10.dp
private val MINI_HEIGHT = 60.dp
private val TRACK_SWIPE_THRESHOLD = 84.dp

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun ImmersiveMiniPlayer(modifier: Modifier = Modifier) {
    val vm: PlayerViewModel = viewModel()
    val blend = com.music.spotui.ui.components.rememberSongBlend()
    val outgoing = blend?.takeIf { it.outgoingWords }?.song
    val title = outgoing?.title ?: vm.currentSongTitle.value
    if (title.isBlank()) return
    val singer = outgoing?.artist ?: vm.currentSongSinger.value
    val cover = vm.currentSongCoverUri.value
    val playing = vm.currentSongPlayingState.value
    val liked = vm.likeState.value
    val adPlaying = SongPlayer.adPlaying
    val buffering = SongPlayer.isBuffering
    val shape = RoundedCornerShape(16.dp)
    val capsuleSource = remember { MutableInteractionSource() }
    val swipeScope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val nextKickX = remember { Animatable(0f) }
    val nextKickPop = remember { Animatable(1f) }
    val slideOutPx = with(LocalDensity.current) { 120.dp.toPx() }
    val miniPalette = com.music.spotui.ui.look.rememberArtworkColors(cover.takeIf { it.isNotBlank() })
    val artTint by animateColorAsState(
        targetValue = (miniPalette.colors.firstOrNull() ?: Immersive.Accent).copy(alpha = if (cover.isNotBlank()) 0.16f else 0.04f),
        animationSpec = tween(550),
        label = "miniArtTint",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(MINI_HEIGHT)
            .onGloballyPositioned { PlayerSheet.miniTop = it.boundsInWindow().top }
            .miniPlayerGestures(dragX, swipeScope)
            .let { base ->
                val backdrop = LocalImmersiveBackdrop.current
                if (backdrop != null) {
                    base.immersiveLiquidGlass(shape = shape, page = backdrop)
                        .clip(shape)
                        .background(Color(0xFF0E0E12).copy(alpha = 0.42f))
                        .background(Brush.horizontalGradient(listOf(artTint, Color.Transparent)))
                } else {
                    base.clip(shape)
                        .background(Immersive.GlassFill)
                        .background(Brush.horizontalGradient(listOf(artTint, Color.Transparent)))
                        .border(1.dp, Immersive.GlassEdge, shape)
                }
            }
            .clickable(interactionSource = capsuleSource, indication = null) { PlayerSheet.show() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).graphicsLayer {
                val dx = dragX.value
                translationX = dx
                alpha = (1f - (abs(dx) / 140.dp.toPx()).coerceIn(0f, 0.7f))
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(ART_CORNER)).background(Color.Black.copy(alpha = 0.22f))) {
                GlideImage(
                    model = cover.takeIf { it.isNotBlank() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    loading = placeholder(R.drawable.placeholder),
                    failure = placeholder(R.drawable.placeholder),
                    modifier = Modifier.size(44.dp),
                )
                com.music.spotui.ui.components.SongBlendCover(blend, Modifier.size(44.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).graphicsLayer { alpha = blend?.wordsAlpha() ?: 1f }) {
                Text(
                    text = if (adPlaying) stringResource(R.string.immersive_player_ad) else title,
                    style = Immersive.BodyStrong.copy(fontSize = 14.sp, lineHeight = 18.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.titleMarquee(iterations = 1),
                )
                if (!adPlaying) {
                    Text(
                        text = singer,
                        style = Immersive.Subhead.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.titleMarquee(iterations = 1),
                    )
                }
            }
        }
        Box(
            Modifier.size(GLYPH_SLOT).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                Haptics.click()
                animateMiniTrackStep(1, dragX, slideOutPx, swipeScope)
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = Icons.Rounded.SkipPrevious, contentDescription = null, tint = Immersive.Text, modifier = Modifier.size(26.dp))
        }
        com.music.spotui.ui.components.LoadedFade(buffering) { loading ->
            if (loading) {
                Box(Modifier.size(GLYPH_SLOT), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Immersive.Text, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            } else {
                val playSource = remember { MutableInteractionSource() }
                val playPressed by playSource.collectIsPressedAsState()
                val playScale by animateFloatAsState(if (playPressed) 0.85f else 1f, spring(dampingRatio = 0.60f, stiffness = 700f), label = "miniPlayScale")
                Box(
                    Modifier.size(GLYPH_SLOT).clickable(interactionSource = playSource, indication = null) {
                        Haptics.click()
                        if (playing) SongPlayer.pause() else SongPlayer.play()
                        vm.updateSongState(cover, vm.currentSongTitle.value, vm.currentSongSinger.value, !playing, vm.currentSongId.value, vm.currentSongIndex.value, vm.currentSongAlbum.value)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    com.music.spotui.ui.components.GlyphSwap(playing) { on ->
                        Icon(
                            imageVector = if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (on) R.string.immersive_player_pause else R.string.immersive_player_play),
                            tint = Immersive.Text,
                            modifier = Modifier.size(28.dp).graphicsLayer { scaleX = playScale; scaleY = playScale },
                        )
                    }
                }
            }
        }
        val nextSource = remember { MutableInteractionSource() }
        val nextPressed by nextSource.collectIsPressedAsState()
        val nextPressScale by animateFloatAsState(if (nextPressed) 0.85f else 1f, spring(dampingRatio = 0.60f, stiffness = 700f), label = "miniNextScale")
        Box(
            Modifier.size(GLYPH_SLOT).clickable(interactionSource = nextSource, indication = null) {
                Haptics.click()
                swipeScope.launch {
                    launch {
                        nextKickPop.snapTo(1f)
                        nextKickPop.animateTo(1.10f, tween(80, easing = FastOutSlowInEasing))
                        nextKickPop.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 520f))
                    }
                    nextKickX.snapTo(0f)
                    nextKickX.animateTo(6.5f, tween(85, easing = FastOutSlowInEasing))
                    nextKickX.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 540f))
                }
                animateMiniTrackStep(-1, dragX, slideOutPx, swipeScope)
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.immersive_player_next),
                tint = Immersive.Text,
                modifier = Modifier.size(26.dp).graphicsLayer {
                    val s = nextPressScale * nextKickPop.value
                    translationX = nextKickX.value.dp.toPx()
                    scaleX = s; scaleY = s
                },
            )
        }
        Box(
            Modifier.size(GLYPH_SLOT).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                Haptics.click()
                vm.updateLikeState(!liked)
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = if (liked) Immersive.Accent else Immersive.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun animateMiniTrackStep(dir: Int, dragX: Animatable<Float, *>, slideOut: Float, scope: CoroutineScope) {
    if (dir < 0) SongPlayer.swipeNext() else SongPlayer.swipePrevious()
    scope.launch {
        dragX.animateTo(dir * slideOut, tween(durationMillis = 155, easing = FastOutSlowInEasing))
        dragX.snapTo(-dir * slideOut * 0.6f)
        dragX.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 480f))
    }
}

private fun Modifier.miniPlayerGestures(dragX: Animatable<Float, *>, scope: CoroutineScope): Modifier = pointerInput(dragX) {
    val threshold = TRACK_SWIPE_THRESHOLD.toPx()
    val maxFree = 56.dp.toPx()
    val slideOut = 120.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slopped = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        val moved = slopped.position - down.position
        if (abs(moved.y) > abs(moved.x)) {
            if (moved.y < 0f) PlayerSheet.show()
            drag(slopped.id) { it.consume() }
            return@awaitEachGesture
        }
        var dragged = moved.x
        var armedDir = 0
        fun applyDrag(raw: Float) {
            val damped = if (abs(raw) <= maxFree) raw else sign(raw) * (maxFree + (abs(raw) - maxFree) * 0.32f)
            scope.launch { dragX.snapTo(damped) }
        }
        applyDrag(dragged)
        val finished = drag(slopped.id) { change ->
            dragged += change.positionChange().x
            change.consume()
            applyDrag(dragged)
            val nowDir = when { dragged <= -threshold -> -1; dragged >= threshold -> 1; else -> 0 }
            if (nowDir != armedDir) { armedDir = nowDir; Haptics.tick() }
        }
        if (!finished) {
            scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
            return@awaitEachGesture
        }
        val dir = when { dragged <= -threshold -> -1; dragged >= threshold -> 1; else -> 0 }
        if (dir == 0) scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
        else animateMiniTrackStep(dir, dragX, slideOut, scope)
    }
}
