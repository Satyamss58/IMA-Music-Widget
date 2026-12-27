package com.music.spotui.ui.immersive.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import app.myspoti.engine.R
import com.music.spotui.data.api.Features
import com.music.spotui.data.api.ProfileCache
import com.music.spotui.data.api.Response
import com.music.spotui.data.entity.HomeItem
import com.music.spotui.data.entity.HomeSection
import com.music.spotui.data.entity.homeShortcuts
import com.music.spotui.data.entity.providerUri
import com.music.spotui.data.entity.withoutDj
import com.music.spotui.data.entity.withoutPodcastShows
import com.music.spotui.di.Graph
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.components.arrivingRow
import com.music.spotui.ui.components.onHomeItemClick
import com.music.spotui.ui.components.prefetchHomeItem
import com.music.spotui.ui.components.prefetchHomeShortcuts
import com.music.spotui.ui.components.pressHint
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.components.ImmersiveCover
import com.music.spotui.ui.immersive.components.ImmersiveMessageState
import com.music.spotui.ui.immersive.components.ImmersiveShelf
import com.music.spotui.ui.immersive.components.ImmersiveShelfCard
import com.music.spotui.ui.immersive.components.ImmersiveShelfCardWidth
import com.music.spotui.ui.immersive.components.immersiveClickable
import com.music.spotui.ui.immersive.components.immersiveHomeCardSkeleton
import com.music.spotui.ui.immersive.shell.immersiveChromeScroll
import com.music.spotui.ui.immersive.shell.immersiveHazeSource
import com.music.spotui.ui.navigation.Routes
import com.music.spotui.ui.navigation.TabReselect
import com.music.spotui.ui.viewmodel.HomeViewModel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ImmersiveHomeScreen(navController: NavController) {
    val homeViewModel: HomeViewModel = viewModel()
    val home by homeViewModel.home.collectAsState()
    val refreshing by homeViewModel.refreshing.collectAsState()
    val loadingMore by homeViewModel.loadingMore.collectAsState()
    val moreError by homeViewModel.moreError.collectAsState()
    var menu by remember { mutableStateOf<HomeItem?>(null) }
    val onMenu = remember { { item: HomeItem -> menu = item } }
    menu?.let { item ->
        com.music.spotui.ui.components.HomeItemMenu(item, navController, onDismiss = { menu = null }, onOpen = { onHomeItemClick(navController, item) })
    }
    val feed = (home as? Response.Success)?.data
    val spotifyAccount = com.music.spotui.data.preferences.AccountProviderPref.id == app.myspoti.api.account.AccountProviders.SPOTIFY
    val bridgeReady by app.myspoti.host.android.MyspotiRuntime.api.ready.collectAsState()
    val online: Boolean? by com.music.spotui.data.NetworkStatus.available.collectAsState(initial = true)
    var startupGateTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(spotifyAccount, bridgeReady, online) {
        if (spotifyAccount && !bridgeReady && online != false && !startupGateTimedOut) {
            kotlinx.coroutines.delay(4_500); startupGateTimedOut = true
        }
    }
    val coldBootLoading = spotifyAccount && !bridgeReady && online != false && !startupGateTimedOut
    val facet = homeViewModel.facet.value
    val context = LocalContext.current
    LaunchedEffect(Unit) { ProfileCache.ensure(context) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { homeViewModel.refreshIfStale() }

    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        TabReselect.home.collect {
            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) listState.animateScrollToItem(0)
        }
    }

    var showProfile by remember { mutableStateOf(false) }
    if (showProfile) {
        ImmersiveProfileSheet(onOpen = { route -> showProfile = false; navController.navigate(route) }, onDismiss = { showProfile = false })
    }

    val playingContext = remember {
        derivedStateOf { if (Graph.currentSongState.playingState.value) SongPlayer.nowPlaying.value.contextUri else "" }
    }
    val hideDj = com.music.spotui.data.preferences.HideDjPref.hidden
    val audiobooksShown = !com.music.spotui.data.preferences.HideAudiobooksPref.on
    val podcastsShown = Features.PODCASTS
    LaunchedEffect(podcastsShown, audiobooksShown, facet) {
        val parent = com.music.spotui.data.entity.HomeSubChips.parentOf(facet) ?: facet
        if ((!podcastsShown && parent == "podcasts-chip") || (!audiobooksShown && parent == "audiobooks-chip")) homeViewModel.selectFacet("")
    }
    val sections = remember(feed, hideDj, podcastsShown, audiobooksShown) {
        val all = feed?.sections.orEmpty().withoutPodcastShows()
        if (hideDj && feed?.provider == "spotify") all.withoutDj() else all
    }
    val speedDial = sections.firstOrNull { it.speedDial }
    val gridSection = sections.firstOrNull()?.takeIf { it.title.isBlank() && !it.speedDial }
    val carousels = sections.filter { it !== gridSection && it !== speedDial }
    fun seeAll(section: HomeSection): (() -> Unit)? = section.browseId?.let { id ->
        { navController.navigate(com.music.spotui.ui.navigation.ytmBrowseRoute(id, section.browseParams, section.title)) }
    }
    val likedName = stringResource(R.string.collection_liked_songs_title)
    val shortcuts = remember(gridSection, sections, facet, likedName, feed?.provider) {
        homeShortcuts(gridSection?.items, sections.isEmpty(), facet, likedName, includeLiked = feed?.provider == "spotify")
    }
    LaunchedEffect(shortcuts) { prefetchHomeShortcuts(shortcuts) }
    LaunchedEffect(listState, feed?.continuation, loadingMore, moreError, refreshing) {
        if (feed?.provider != "ytmusic" || loadingMore || moreError || refreshing) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index to listState.layoutInfo.totalItemsCount }
            .collect { (last, count) -> if (last != null && count > 0 && last >= count - 3) homeViewModel.loadMore() }
    }

    val heroMood = remember(feed?.greeting) { currentHeroMood() }
    val firstPlayable = shortcuts?.firstOrNull() ?: carousels.firstOrNull()?.items?.firstOrNull()
    val featuredIdx = remember(carousels, feed?.provider) {
        if (feed?.provider == "ytmusic") -1 else carousels.indexOfFirst { sec -> sec.items.isNotEmpty() && sec.items.first() !is HomeItem.Artist }
    }

    Box(Modifier.fillMaxSize().background(Immersive.PageFill)) {
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(isRefreshing = refreshing, onRefresh = homeViewModel::refresh) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = Immersive.BottomChrome),
                modifier = Modifier.fillMaxSize().immersiveHazeSource().immersiveChromeScroll(),
            ) {
                item(key = "home:brand-header") {
                    ImaTopBar(
                        onSearch = { navController.navigate(Routes.Search.route) },
                        onNotifications = { navController.navigate(Routes.WhatsNew.route) },
                        onSettings = { navController.navigate(Routes.Settings.route) },
                        onProfile = { if (feed?.provider == "ytmusic") navController.navigate(Routes.Settings.route) else showProfile = true },
                        ytmAvatar = if (feed?.provider == "ytmusic") feed.accountImage else null,
                        ytmInitial = if (feed?.provider == "ytmusic") (feed.accountName.firstOrNull()?.uppercase() ?: "Y") else null,
                    )
                }
                item(key = "home:hero-banner") { ImaHeroBanner(heroMood, firstPlayable, navController) }
                item(key = "home:facets") {
                    if (feed?.provider == "ytmusic") ImmersiveYtmFacets(feed.facets, facet, homeViewModel::selectFacet)
                    else ImmersiveHomeFacets(
                        facet,
                        labels = mapOf(
                            "" to stringResource(R.string.filter_chip_all_label),
                            "music-chip" to stringResource(R.string.recents_content_filter_music),
                            "podcasts-chip" to stringResource(R.string.ad_category_title_podcasts),
                            "audiobooks-chip" to stringResource(R.string.audiobooks_title),
                        ),
                        podcasts = Features.PODCASTS && !com.music.spotui.di.YtmRuntime.chosen,
                        audiobooks = audiobooksShown,
                        select = homeViewModel::selectFacet,
                    )
                }
                when {
                    coldBootLoading -> immersiveHomeCardSkeleton(shelves = 3)
                    feed != null && feed.sections.isNotEmpty() -> {
                        speedDial?.let { section ->
                            item(key = "home:ytm-shortcuts") { Box(arrivingRow()) { ImmersiveYtmShortcuts(navController, section, playingContext, onMenu, seeAll(section)) } }
                        }
                        shortcuts?.takeIf { it.isNotEmpty() }?.let { tiles ->
                            item(key = "home:recently-played") {
                                Box(arrivingRow()) { JumpBackShelf(navController, stringResource(R.string.recents_title), tiles, playingContext, onMenu) { navController.navigate(Routes.Recent.route) } }
                            }
                        }
                        carousels.forEachIndexed { index, section ->
                            item(key = "home:section:$index:${section.title}") {
                                val songHeavy = section.items.size >= 3 && section.items.count { it is HomeItem.Song } * 2 >= section.items.size
                                Box(arrivingRow()) {
                                    when {
                                        feed.provider == "ytmusic" -> ImmersiveYtmListSection(navController, section, playingContext, onMenu, seeAll(section))
                                        index == featuredIdx -> FeaturedMixSection(navController, section, playingContext, onMenu, seeAll(section))
                                        songHeavy -> TrackListSection(navController, section, playingContext, onMenu, seeAll(section))
                                        else -> ShelfSection(navController, section, playingContext, onMenu, seeAll(section))
                                    }
                                }
                            }
                        }
                        if (loadingMore) item(key = "home:more-loading") {
                            Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                                androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp), color = Immersive.Accent)
                            }
                        }
                        if (moreError) item(key = "home:more-error") {
                            ImmersiveMessageState(stringResource(R.string.ytm_load_more_error), actionLabel = stringResource(R.string.home_retry), onAction = { homeViewModel.loadMore(retry = true) })
                        }
                        item(key = "home:extensions") {
                            com.music.spotui.extensions.ExtensionBlocks(app.myspoti.extensions.Hook.HOME, app.myspoti.extensions.Surface.HOME, "{}")
                        }
                    }
                    home is Response.Loading -> immersiveHomeCardSkeleton(shelves = 3)
                    else -> item(key = "home:message") {
                        ImmersiveMessageState(
                            message = stringResource(if (home is Response.Error) R.string.home_error else R.string.home_empty),
                            actionLabel = if (home is Response.Error) stringResource(R.string.home_retry) else null,
                            onAction = if (home is Response.Error) ({ homeViewModel.retry() }) else null,
                        )
                    }
                }
            }
        }
    }
}

internal fun HomeItem.contextUri(): String = when (this) {
    is HomeItem.Song -> song.url.removePrefix("catalog:")
    is HomeItem.Album -> if (id.isNotBlank()) if (id.contains(':')) id else "spotify:album:$id" else ""
    is HomeItem.Playlist -> if (id.isNotBlank()) if (id.contains(':')) id else "spotify:playlist:$id" else ""
    is HomeItem.Artist -> if (id.isNotBlank()) if (id.contains(':')) id else "spotify:artist:$id" else ""
    is HomeItem.Show -> if (id.isNotBlank() && !isEpisode) "spotify:show:$id" else ""
}

internal fun HomeItem.isPlayingIn(playingContext: String): Boolean {
    val uri = contextUri()
    return uri.isNotEmpty() && playingContext == uri
}

internal fun homeItemKeys(items: List<HomeItem>): List<String> {
    val seen = HashMap<String, Int>()
    return items.map { item ->
        val base = item.contextUri().ifEmpty { "${item::class.simpleName}:${item.name}:${item.imageUrl}" }
        val count = seen.merge(base, 1, Int::plus) ?: 1
        if (count == 1) base else "$base#$count"
    }
}

@Composable
internal fun HomeItem.cardSubtitle(): String = when (this) {
    is HomeItem.Song -> song.singer
    is HomeItem.Album -> subtitle
    is HomeItem.Playlist -> subtitle
    is HomeItem.Artist -> stringResource(R.string.artist_subtitle)
    is HomeItem.Show -> subtitle
}

@Composable
private fun ShelfSection(navController: NavController, section: HomeSection, playingContext: State<String>, onMenu: (HomeItem) -> Unit, onSeeAll: (() -> Unit)?) {
    val keys = remember(section.items) { homeItemKeys(section.items) }
    ImmersiveShelf(title = section.title, onSeeAll = onSeeAll, subtitle = section.subtitle) {
        items(section.items.size, key = { keys[it] }) { i ->
            val item = section.items[i]
            val hint = remember(item) { { prefetchHomeItem(item) } }
            ImmersiveShelfCard(
                title = item.name,
                subtitle = item.cardSubtitle(),
                imageUrl = item.imageUrl,
                onClick = { onHomeItemClick(navController, item) },
                onLongClick = { onMenu(item) },
                modifier = Modifier.width(ImmersiveShelfCardWidth).pressHint(hint),
                round = item is HomeItem.Artist,
                playing = item.isPlayingIn(playingContext.value),
                badge = if (item is HomeItem.Show && !item.isEpisode) ({
                    com.music.spotui.ui.components.NewEpisodeDot(item.id, Immersive.Accent, Modifier.align(Alignment.TopEnd).padding(8.dp))
                }) else null,
                showPlayBadge = true,
            )
        }
        // homeStatusScrim: soft top fade under status bar on scroll
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to Immersive.PageFill.copy(alpha = 0.96f),
                        0.72f to Immersive.PageFill.copy(alpha = 0.78f),
                        1.0f to Color.Transparent,
                    )
                )
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
internal fun ShortcutGrid(navController: NavController, items: List<HomeItem>, playingContext: State<String>, pinned: Set<String> = emptySet(), onMenu: ((HomeItem) -> Unit)? = null) {
    Column(modifier = Modifier.padding(horizontal = Immersive.Gutter).padding(bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val cols = com.music.spotui.ui.components.windowSize().columns(2, 280.dp)
        items.chunked(cols).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { item ->
                    val playing = item.isPlayingIn(playingContext.value)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).height(56.dp).pressHint { prefetchHomeItem(item) }
                            .immersiveClickable(onClick = { onHomeItemClick(navController, item) }, onLongClick = onMenu?.let { menu -> { menu(item) } })
                            .clip(Immersive.CoverMedium).background(Immersive.Raised),
                    ) {
                        ImmersiveCover(item.imageUrl, Modifier.size(56.dp), Immersive.CoverMedium, border = false)
                        Text(
                            text = item.name,
                            style = Immersive.Subhead.copy(color = if (playing) Immersive.Accent else Immersive.Text, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp).weight(1f),
                        )
                        if (item.providerUri() in pinned) Icon(Icons.Rounded.PushPin, contentDescription = stringResource(R.string.ytm_pinned), tint = Immersive.Accent, modifier = Modifier.padding(end = 10.dp).size(15.dp))
                    }
                }
                repeat(cols - rowItems.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
