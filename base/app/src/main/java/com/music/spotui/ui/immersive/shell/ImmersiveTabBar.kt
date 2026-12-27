package com.music.spotui.ui.immersive.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import app.myspoti.engine.R
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.look.ImmersiveSans
import com.music.spotui.ui.navigation.Routes
import com.music.spotui.ui.navigation.TabReselect

internal val ImmersiveBarInsets: WindowInsets
    @Composable get() = WindowInsets.navigationBars.union(WindowInsets(bottom = 12.dp))

val ImmersiveBarMaxWidth = 520.dp

private val TabLabel = TextStyle(fontFamily = ImmersiveSans, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)

internal class TabNavigation(val selectedTab: String, val onTabClick: (Routes) -> Unit, val fullScreen: Boolean)

@Composable
internal fun rememberTabNavigation(navController: NavController): TabNavigation {
    val navStack by navController.currentBackStackEntryAsState()
    val currentRoute = navStack?.destination?.route
    val fullScreen = currentRoute == Routes.Player.route || currentRoute == Routes.Queue.route
    var selectedTab by rememberSaveable { mutableStateOf(Routes.Home.route) }
    if (currentRoute in TabRoutes) selectedTab = currentRoute!!
    val onTabClick: (Routes) -> Unit = { item ->
        if (item.route == selectedTab) {
            if (currentRoute == item.route) TabReselect.emit(item.route)
            else if (!navController.popBackStack(item.route, inclusive = false)) navController.navigate(item.route) { launchSingleTop = true }
        } else {
            selectedTab = item.route
            navController.navigate(item.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = item.route != Routes.Home.route
            }
        }
    }
    return TabNavigation(selectedTab, onTabClick, fullScreen)
}

private val TabRoutes = listOf(Routes.Home.route, Routes.Search.route, Routes.Library.route, Routes.Liked.route)
internal val TabItems = listOf(Routes.Home, Routes.Search, Routes.Library, Routes.Liked)

@Composable
internal fun TabBarContent(selectedTab: String, onTabClick: (Routes) -> Unit, modifier: Modifier, docked: Boolean = true) {
    val currentOnTabClick by androidx.compose.runtime.rememberUpdatedState(onTabClick)
    val pillShape = RoundedCornerShape(18.dp)
    val backdrop = LocalImmersiveBackdrop.current
    val containerMod = if (docked) {
        if (backdrop != null) {
            modifier.fillMaxWidth().immersiveLiquidGlass(
                shape = androidx.compose.ui.graphics.RectangleShape,
                page = backdrop,
                lens = false,
                rim = false,
            )
        } else {
            modifier.fillMaxWidth().background(Immersive.Page.copy(alpha = 0.92f))
        }
    } else {
        if (backdrop != null) {
            modifier.fillMaxWidth().immersiveLiquidGlass(shape = pillShape, page = backdrop)
        } else {
            modifier.fillMaxWidth().clip(pillShape).background(Immersive.GlassFill).border(1.dp, Immersive.GlassEdge, pillShape)
        }
    }
    Column(modifier = containerMod) {
        if (docked) Box(Modifier.fillMaxWidth().height(1.dp).background(Immersive.Separator))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (docked) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItems.forEach { item ->
                val active = selectedTab == item.route
                val tint = if (active) Immersive.Accent else Immersive.TextSecondary
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                    ) { currentOnTabClick(item) }.padding(bottom = 6.dp),
                ) {
                    Box(Modifier.width(34.dp).height(2.5.dp).clip(CircleShape).background(if (active) Immersive.Accent else Color.Transparent))
                    Spacer(Modifier.height(7.dp))
                    TabIcon(item, active, tint)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tabLabel(item),
                        style = TabLabel.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun tabLabel(item: Routes): String = when {
    item == Routes.Liked -> "Liked"
    item.labelRes != 0 -> stringResource(item.labelRes)
    else -> item.label
}

@Composable
private fun TabIcon(item: Routes, active: Boolean, tint: Color) {
    val resId = when {
        item == Routes.Liked -> if (active) R.drawable.ic_favorite_filled else R.drawable.ic_favorite
        item.icon != 0 -> item.icon
        else -> R.drawable.ic_home_filled
    }
    Icon(painterResource(resId), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
}
