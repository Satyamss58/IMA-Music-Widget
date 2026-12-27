package com.music.spotui.ui.immersive.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlin.math.sign

private val FOLD_DISTANCE = 32.dp

@Stable
class ImmersiveChromeState internal constructor(private val foldDistancePx: Float) {
    var minimized by mutableStateOf(false)
        private set
    private var travel = 0f
    fun expand() { travel = 0f; minimized = false }
    fun minimize() { travel = 0f; minimized = true }

    val scrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val dy = consumed.y
            if (dy != 0f) {
                if (travel != 0f && sign(travel) != sign(dy)) travel = 0f
                travel += dy
                if (travel <= -foldDistancePx) minimize()
                else if (travel >= foldDistancePx) expand()
            } else if (available.y > 0f && minimized) expand()
            return Offset.Zero
        }
    }
}

val LocalImmersiveChrome = staticCompositionLocalOf<ImmersiveChromeState?> { null }

@Composable
fun rememberImmersiveChromeState(): ImmersiveChromeState {
    val px = with(LocalDensity.current) { FOLD_DISTANCE.toPx() }
    return remember { ImmersiveChromeState(px) }
}

@Composable
fun Modifier.immersiveChromeScroll(state: ImmersiveChromeState? = LocalImmersiveChrome.current): Modifier =
    if (state == null) this else this.nestedScroll(state.scrollConnection)

@Composable
fun ImmersiveBottomChrome(
    navController: NavController,
    miniPlayer: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = rememberTabNavigation(navController)
    if (tabs.fullScreen) return
    if (WindowInsets.ime.getBottom(LocalDensity.current) > 0) return

    val chrome = LocalImmersiveChrome.current
    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(route) { chrome?.expand() }

    if (com.music.spotui.ui.components.windowSize().chromeInOneRow) {
        Row(
            modifier = modifier.fillMaxWidth().windowInsetsPadding(ImmersiveBarInsets).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.weight(1f).widthIn(max = ImmersiveBarMaxWidth)) {
                TabBarContent(selectedTab = tabs.selectedTab, onTabClick = tabs.onTabClick, modifier = Modifier, docked = false)
            }
            Box(Modifier.weight(1f).widthIn(max = 520.dp)) { miniPlayer(Modifier) }
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
            miniPlayer(Modifier)
        }
        TabBarContent(selectedTab = tabs.selectedTab, onTabClick = tabs.onTabClick, modifier = Modifier.fillMaxWidth(), docked = true)
    }
}
