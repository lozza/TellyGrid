package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import io.github.lozza.tellygrid.data.Airing
import io.github.lozza.tellygrid.data.BbcIplayerEpisode
import io.github.lozza.tellygrid.data.FavouriteShow
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideFilter
import io.github.lozza.tellygrid.data.HomeStyle
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.TvPublishedProgramme
import io.github.lozza.tellygrid.data.TvPublishedRecommendations
import io.github.lozza.tellygrid.data.asFavourite
import io.github.lozza.tellygrid.data.channelsForHome
import io.github.lozza.tellygrid.data.filmsOnNow
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.data.laterTonight
import io.github.lozza.tellygrid.data.onNow
import io.github.lozza.tellygrid.data.progressAt
import io.github.lozza.tellygrid.data.tonightTitle
import io.github.lozza.tellygrid.playback.InstalledTvApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Where the heading of a row sits once Home has moved down to it, just under the menu. */
internal val RowTop = 71.dp
/** The first row on the page, under the picture. */
private val FirstRowTop = 349.dp

/** What the big picture is of, and the writing over it. */
internal data class Feature(
    val key: String,
    val title: String,
    val about: String,
    val imageUri: String?,
    val logoUri: String?,
    /** Beside the logo, such as "21:00 to 00:05", or the app it's from. */
    val line: String,
    val progress: Float?,
    val left: String?,
    val open: Show?,
    /** Such as "You'll get a reminder". */
    val note: String? = null,
)

/** How this visit to Home began. */
private class HomeStart(val fresh: Boolean) {
    var touched = false
    var appsFirst = false
}

/** One row on Home. */
private class HomeRow(val title: String, val shows: List<Show>)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherHomeScreen(
    style: HomeStyle,
    focus: HomeFocus,
    onBrowse: (GuideFilter) -> Unit,
    /** Only when something needs saying. */
    status: String?,
    guideChannels: List<GuideChannel>,
    /** The guide hasn't been read yet, so there may be channels to come. */
    channelsLoading: Boolean,
    favouriteChannelIds: Set<String>,
    linkedProviderApps: Map<ProviderId, InstalledTvApp>,
    installedApps: List<InstalledTvApp>,
    publishedRecommendations: TvPublishedRecommendations,
    tvListingsAllowed: Boolean,
    onRequestTvListingsPermission: () -> Unit,
    onOpenPage: (TopPage) -> Unit,
    /** Back from the top of Home. Does nothing when TellyGrid is the TV's home screen. */
    onLeave: () -> Unit,
    onWatchProgramme: (GuideChannel, Programme) -> Unit,
    onLaunchApp: (InstalledTvApp) -> Unit,
    onOpenPublishedProgramme: (TvPublishedProgramme) -> Unit,
    bbcIplayerEpisodes: List<BbcIplayerEpisode>,
    onOpenBbcIplayerEpisode: (BbcIplayerEpisode) -> Unit,
    launcherAppOrder: List<String>,
    hiddenWatchNextPackages: Set<String>,
    /** No channels this TV can open and no apps to put here. */
    nothingToWatch: Boolean,
    onSetUpWatching: () -> Unit,
    favouriteKeys: Set<String>,
    onToggleFavourite: (FavouriteShow) -> Unit,
    onAppOptions: (InstalledTvApp) -> Unit,
) {
    val now by rememberCurrentMinute()
    var options by remember { mutableStateOf<ShowOptions?>(null) }
    options?.let { shown ->
        ShowOptionsPanel(shown, saved = shown.show.key in favouriteKeys, onToggle = { onToggleFavourite(shown.show) }, onDismiss = { options = null })
    }

    fun show(key: String, favourite: FavouriteShow, caption: String?, artworkUri: String?, logoUri: String? = null, number: Int? = null, progress: Float? = null, open: () -> Unit) = Show(
        key = key, title = favourite.title, caption = caption, artworkUri = artworkUri, logoUri = logoUri, number = number, progress = progress,
        onOpen = open, onOptions = { options = ShowOptions(favourite, caption, artworkUri, onNow = !key.startsWith("later:"), onWatch = open) }, onRecord = { onToggleFavourite(favourite) },
        saved = favourite.key in favouriteKeys,
    )
    fun Airing.toShow(row: String, caption: String, progress: Boolean) = show(
        key = "$row:${channel.id}", favourite = programme.asFavourite(channel),
        caption = if (channel.logoUri == null) channel.name else caption, artworkUri = programme.imageUri, logoUri = channel.logoUri,
        number = channel.number.takeIf { channel.logoUri == null }, progress = if (progress) programme.progressAt(now) else null,
    ) { onWatchProgramme(channel, programme) }

    val zone = ZoneId.systemDefault()
    val homeChannels = remember(guideChannels, favouriteChannelIds) { channelsForHome(guideChannels, favouriteChannelIds) }
    val airings = remember(homeChannels, now) { onNow(homeChannels, now) }
    val installedByPackage = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val apps = remember(installedApps, launcherAppOrder) { homeAppsFor(installedApps, launcherAppOrder) }

    val onNowShows = remember(airings, favouriteKeys) { airings.map { it.toShow("now", "Channel ${it.channel.number}", progress = true) } }
    val watchNext = remember(publishedRecommendations, installedByPackage, hiddenWatchNextPackages, favouriteKeys) {
        publishedRecommendations.watchNext
            .filter { it.packageName in installedByPackage && it.packageName !in hiddenWatchNextPackages }.take(12)
            .map { item ->
                val app = installedByPackage.getValue(item.packageName).label
                show(
                    "next:${item.packageName}:${item.intentUri}", item.asFavourite(app),
                    item.minutesLeft?.let { "$app, $it min left" } ?: app, item.artworkUri, progress = item.progress,
                ) { onOpenPublishedProgramme(item) }
            }
    }
    val rowsAfterApps = remember(homeChannels, now, watchNext, bbcIplayerEpisodes, publishedRecommendations, installedByPackage, apps, linkedProviderApps, favouriteKeys) {
        buildList {
            add(HomeRow("Watch next", watchNext))
            add(HomeRow(tonightTitle(now, zone).orEmpty(), laterTonight(homeChannels, now, zone).map { it.toShow("later", timeOfDay(it.programme.startsAt), progress = false) }))
            add(HomeRow("Films on now", filmsOnNow(homeChannels, now).map { it.toShow("film", "Until ${timeOfDay(it.programme.endsAt)}", progress = true) }))
            // BBC publishes nothing for the TV's home screen, so its row comes from BBC's own catalogue.
            if (ProviderRegistry.bbc.packageCandidates.any(installedByPackage::containsKey)) add(
                HomeRow("BBC iPlayer", bbcIplayerEpisodes.map { episode ->
                    show("bbc:${episode.id}", episode.asFavourite(), episode.subtitle?.let(::plainDates), episode.artworkUri) { onOpenBbcIplayerEpisode(episode) }
                }),
            )
            apps.forEach { app ->
                add(HomeRow(app.label, publishedRecommendations.preview.filter { it.packageName == app.packageName }.take(12).mapIndexed { index, item ->
                    show("${app.packageName}:$index", item.asFavourite(app.label), item.description, item.artworkUri) { onOpenPublishedProgramme(item) }
                }))
            }
            // Channels that only an app has, such as Sky's on NOW. Freeview ones are already above.
            linkedProviderApps.keys.forEach { providerId ->
                val channels = homeChannels.filter { channel ->
                    (channel.playback as? PlaybackTarget.ProviderHandoff)?.let { it.provider.id == providerId && it.terrestrialLcn == null } == true
                }
                val name = ProviderRegistry.all.firstOrNull { it.id == providerId }?.displayName ?: return@forEach
                add(HomeRow("On $name now", onNow(channels, now).map { it.toShow("on-${providerId.name}", "Channel ${it.channel.number}", progress = true) }))
            }
        }.filter { it.shows.isNotEmpty() }
    }

    val start = remember { HomeStart(fresh = focus.key == HomeFocus.FIRST) }
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(3_000); waited = true }
    val channelsReady = style.channelsFirst && (onNowShows.isNotEmpty() || channelsLoading && !waited) || apps.isEmpty()
    // Channels that turn up late don't rearrange the page under someone already using it.
    val channelsFirst = remember(channelsReady, style) { (channelsReady && !(start.touched && start.appsFirst)).also { start.appsFirst = !it } }

    fun feature(airing: Airing, show: Show, onNowWords: Boolean) = Feature(
        key = show.key, title = airing.programme.title, about = airing.programme.synopsis, imageUri = airing.programme.imageUri,
        logoUri = airing.channel.logoUri,
        line = listOfNotNull(
            airing.channel.name.takeIf { airing.channel.logoUri == null },
            (if (onNowWords) "On now, " else "") + "${timeOfDay(airing.programme.startsAt)} to ${timeOfDay(airing.programme.endsAt)}",
        ).joinToString("   "),
        progress = airing.programme.progressAt(now), left = timeLeft(airing.programme, now), open = show,
    )

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    remember(focus) { focus.beginRestore() }
    // Until a button is pressed the highlight stays on the first thing, even if that changes as the page fills in.
    remember(channelsFirst, onNowShows.firstOrNull()?.key, apps.firstOrNull()?.packageName) {
        if (start.fresh && !start.touched) { focus.reset(); focus.beginRestore() }
    }
    val menu = remember { FocusRequester() }
    val first = remember { FocusRequester() }
    val banner = remember { FocusRequester() }
    fun toFirst() = runCatching { first.requestFocus() }.isSuccess
    fun toBanner() = runCatching { banner.requestFocus() }.isSuccess
    fun focusFirst() = runCatching { first.requestFocus() }.isSuccess || runCatching { menu.requestFocus() }.isSuccess
    val atTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 60 } }
    var onFirst by remember { mutableStateOf(false) }
    // Left from the start of any row opens the menu, and leaving it goes back to that row.
    var menuOpen by remember { mutableStateOf(false) }
    var openedFrom by remember { mutableStateOf<FocusRequester?>(null) }
    fun closeMenu(): Boolean {
        menuOpen = false
        return openedFrom?.let { runCatching { it.requestFocus() }.isSuccess } == true || toFirst()
    }
    LaunchedEffect(menuOpen) { if (menuOpen) menu.requestWhenReady() }
    // Back goes to the first thing on Home, however far down the page it is pressed.
    BackHandler {
        if (menuOpen) closeMenu() else if (atTop && onFirst) onLeave() else scope.launch {
            focus.stopRestoring()
            listState.scrollToItem(0)
            withFrameNanos { }
            focusFirst()
        }
    }
    LaunchedEffect(focus) {
        // Something is highlighted straight away, even if the rows take a moment.
        if (focus.key == HomeFocus.FIRST) for (attempt in 1..30) {
            withFrameNanos { }
            // Not once the first card is there and has it.
            if (!focus.restoring || runCatching { menu.requestFocus() }.isSuccess) break
        }
        delay(1_000)
        // The old spot has gone, a programme that has finished say, so start from the top.
        if (focus.restoring && focus.key != HomeFocus.FIRST) {
            focus.stopRestoring()
            listState.scrollToItem(0)
            delay(50)
            focusFirst()
        }
    }

    val appRow: @Composable (Modifier) -> Unit = { modifier ->
        CardRow(apps, key = { it.packageName }, glowHeight = PictureHeight, modifier = modifier) { index, app, card ->
            val isFirst = index == 0 && !channelsFirst
            AppTile(
                app, onOpen = { onLaunchApp(app) }, onOptions = { onAppOptions(app) },
                modifier = card.firstOnHome(isFirst, first) { onFirst = it }.homeFocusKey("app:${app.packageName}", first = isFirst),
            )
        }
    }

    // How far from the top, from 0 to 1. Everything that changes on the way down follows the page
    // itself, where changing by the clock left the background a beat behind it.
    val travel = with(LocalDensity.current) { 420.dp.toPx() }
    val down = remember(listState, travel) { { if (listState.firstVisibleItemIndex > 0) 1f else (listState.firstVisibleItemScrollOffset / travel).coerceAtMost(1f) } }
    val menuShown = animateFloatAsState(if (menuOpen) 1f else 0f, tween(180), label = "menu")

    // The first few rows below have their pictures ready, rather than filling in as they slide up.
    val context = LocalContext.current.applicationContext
    val density = LocalDensity.current.density
    LaunchedEffect(rowsAfterApps, apps) {
        delay(1_500)
        apps.take(6).forEach { AppIcons.prepare(context, it.packageName) }
        rowsAfterApps.take(4).flatMap { it.shows.take(5) }.forEach { show ->
            RemoteImages.load(context, cardArtworkUri(show.artworkUri), pictureWidth(360, density))
            RemoteImages.load(context, show.logoUri, pictureWidth(160, density))
        }
    }

    CompositionLocalProvider(LocalHomeFocus provides focus, LocalRowColumn provides remember { RowColumn() }) {
    Box(
        Modifier.fillMaxSize()
            .background(when (style) { HomeStyle.CHANNELS_AND_APPS -> PageBackground; HomeStyle.APPS_BASICS -> BasicsBackground; else -> PageBackground })
            .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown) { start.touched = true; focus.stopRestoring() }; false },
    ) {
        when {
            nothingToWatch -> {
                NothingToWatch(onSetUpWatching)
                TopMenu(TopPage.HOME, onOpenPage, selectedRequester = menu)
            }
            style == HomeStyle.APPS_BASICS && apps.isNotEmpty() -> {
                BasicsHome(now, airings.firstOrNull(), appRow)
                TopMenu(TopPage.HOME, onOpenPage, selectedRequester = menu, modifier = Modifier.onDown { toFirst() }, clock = false)
            }
            style == HomeStyle.CHANNELS_AND_APPS && onNowShows.isNotEmpty() -> {
                ChannelsAndAppsHome(
                    channels = homeChannels.take(10), now = now, first = first, onFirst = { onFirst = it },
                    onWatch = { channel, programme -> onWatchProgramme(channel, programme) },
                    onOptions = { channel, programme ->
                        options = ShowOptions(programme.asFavourite(channel), channel.name, programme.imageUri) { onWatchProgramme(channel, programme) }
                    },
                    apps = if (apps.isEmpty()) null else appRow,
                )
                TopMenu(TopPage.HOME, onOpenPage, selectedRequester = menu, modifier = Modifier.onDown { toFirst() })
            }
            else -> {
                Box(Modifier.fillMaxSize().fades { 1f - down() }.drawBehind { drawRect(HomeBackground) })
                val spec = with(LocalDensity.current) { remember(this) { UnderTheMenu(RowTop.toPx()) } }
                val side = style.menuOnTheSide
                CompositionLocalProvider(LocalBringIntoViewSpec provides spec, LocalOpenMenu provides { from -> openedFrom = from; menuOpen = true }) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
                        item(key = "top") {
                            Box(Modifier.fillMaxWidth().height(540.dp).scrollsAsOne()) {
                                val slides = remember(airings, onNowShows, watchNext, rowsAfterApps, channelsFirst) {
                                    if (channelsFirst) emptyList() else {
                                        val live = airings.zip(onNowShows).filter { it.first.programme.imageUri != null }.map { (airing, show) -> feature(airing, show, onNowWords = true) }
                                        // Without channels, or with only a couple, the apps' own suggestions fill in.
                                        val picks = (rowsAfterApps.flatMap { it.shows.take(3) }).filter { it.artworkUri != null && it.progress == null && !it.key.startsWith("later:") }
                                            .map { Feature(it.key, it.title, "", it.artworkUri, null, it.caption.orEmpty(), null, null, it) }
                                        (live.take(6) + picks).distinctBy { it.title }.take(6)
                                    }
                                }
                                if (channelsFirst) {
                                    var highlighted by rememberSaveable { mutableStateOf<String?>(null) }
                                    var shown by remember { mutableStateOf(highlighted) }
                                    // Waits for the highlight to rest, so running along the row doesn't fetch every picture.
                                    LaunchedEffect(highlighted) { if (shown != null) delay(220); shown = highlighted }
                                    val index = onNowShows.indexOfFirst { it.key == shown }.coerceAtLeast(0)
                                    val feature = if (airings.isEmpty()) null else feature(airings[index], onNowShows[index], onNowWords = false)
                                    FeaturePicture(feature, side)
                                    if (feature != null) FeatureText(feature, side)
                                    if (onNowShows.isNotEmpty()) {
                                        RowHeading("On now", Modifier.offset(Edge, FirstRowTop))
                                        CardRow(
                                            onNowShows, key = { it.key }, glowHeight = PictureHeight, modifier = Modifier.offset(y = FirstRowTop + 30.dp),
                                            onFocused = { highlighted = it.key },
                                        ) { i, show, card ->
                                            ShowCard(show, card.firstOnHome(i == 0, first) { onFirst = it }.homeFocusKey(show.key, first = i == 0))
                                        }
                                    }
                                } else {
                                    Carousel(slides, side, banner, onDown = ::toFirst)
                                    RowHeading("Apps", Modifier.offset(Edge, FirstRowTop))
                                    appRow(Modifier.offset(y = FirstRowTop + 30.dp))
                                }
                                if (side) MenuDivider(Modifier.offset(250.dp, 98.dp).height(216.dp))
                            }
                        }
                        if (channelsFirst && apps.isNotEmpty()) homeRow("apps", "Apps") { appRow(Modifier) }
                        if (!tvListingsAllowed) homeRow("suggestions", "What your apps suggest") {
                            LookButton("Show it on Home", onRequestTvListingsPermission, Modifier.padding(start = Edge).leftOpensMenu().homeFocusKey("suggestions"))
                        }
                        rowsAfterApps.forEach { row ->
                            homeRow(row.shows.first().key.substringBefore(':') + row.title, row.title) {
                                CardRow(row.shows, key = { it.key }, glowHeight = PictureHeight) { _, show, card -> ShowCard(show, card.homeFocusKey(show.key)) }
                            }
                        }
                        homeRow("browse", "Browse") {
                            Row(Modifier.fillMaxWidth().padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(CardGap)) {
                                listOf("Live TV" to GuideFilter.ALL, "Films" to GuideFilter.MOVIES, "Sport" to GuideFilter.SPORT, "Kids" to GuideFilter.KIDS).forEachIndexed { index, (label, filter) ->
                                    BrowseTile(label, { onBrowse(filter) }, Modifier.weight(1f).then(if (index == 0) Modifier.leftOpensMenu() else Modifier).homeFocusKey("browse:$label"))
                                }
                            }
                        }
                        if (!status.isNullOrBlank()) item(key = "status") {
                            Text(status, color = PaperMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = Edge))
                        }
                    }
                }
                // Rows pass under the menu, so it needs something behind it.
                Box(Modifier.fillMaxWidth().height(MenuBackingHeight).fades { down() }.drawBehind { drawRect(MenuBacking) })
                if (side) {
                    // Over the page once that has moved on, and part of it at the top.
                    Box(Modifier.width(470.dp).fillMaxHeight().fades { menuShown.value * down() }.drawBehind { drawRect(OpenMenuBacking) })
                    SideMenu(
                        onOpenPage, menu, usable = atTop || menuOpen, opened = menuOpen,
                        toContent = { fromBelow -> if (menuOpen) closeMenu() else !channelsFirst && !fromBelow && toBanner() || toFirst() },
                        modifier = Modifier.offset(Edge, 91.dp).graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = maxOf(1f - 2.5f * down(), menuShown.value).coerceAtLeast(0f)
                            translationX = -16.dp.toPx() * (1f - menuShown.value) * down()
                        },
                    )
                }
                TopMenu(
                    TopPage.HOME, onOpenPage, selectedRequester = if (side) null else menu,
                    modifier = Modifier.onDown { if (menuOpen) closeMenu() else !channelsFirst && toBanner() || toFirst() },
                    // Up goes to the row above first.
                    menuUsable = !side && (atTop || menuOpen),
                    instead = if (!side) null else ({
                        Text(
                            "Press Left for the menu", color = PaperMuted, fontSize = 12.sp, lineHeight = 16.sp,
                            modifier = Modifier.padding(start = 12.dp, top = 6.5.dp).fades { ((down() - 0.75f) * 4f).coerceAtLeast(0f) * (1f - menuShown.value) },
                        )
                    }),
                )
            }
        }
    }
    }
}

/**
 * Changes how see-through one flat thing is, without anything being drawn again. Drawing it at a new
 * strength each time had the TV going over the whole page on every frame of a scroll.
 */
internal fun Modifier.fades(alpha: () -> Float): Modifier = graphicsLayer {
    this.alpha = alpha()
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

/**
 * Fades from one thing to the next. Compose's own Crossfade draws each of them on a see-through copy
 * of the whole screen first, twice a frame, which was enough to make a TV drop frames.
 */
@Composable
internal fun <T> FadeBetween(target: T, millis: Int, content: @Composable BoxScope.(T) -> Unit) {
    val transition = updateTransition(target, label = "fade")
    val shown = remember { mutableStateListOf(target) }
    if (target !in shown) shown.add(target)
    if (shown.size > 1 && transition.currentState == target && !transition.isRunning) shown.removeAll { it != target }
    shown.forEach { item ->
        key(item) {
            val strength = transition.animateFloat({ tween(millis) }, label = "strength") { if (it == item) 1f else 0f }
            Box(Modifier.fillMaxSize().fades { strength.value }) { content(item) }
        }
    }
}

private val OpenMenuBacking = Brush.horizontalGradient(0f to Color(0xFA1B1227), 0.56f to Color(0xF01B1227), 1f to Color(0x001B1227))
internal val MenuBackingHeight = 104.dp
internal val MenuBacking = Brush.verticalGradient(0f to Color(0xFF21162E), 0.55f to Color(0xFF23172F), 1f to Color(0x0023172F))

internal val GuideMenuBacking = Brush.verticalGradient(0f to Color(0xFF1B1227), 0.55f to Color(0xFF1E142B), 1f to Color(0x001E142B))
/** Keeps the coloured button names readable when a page runs on underneath them. */
internal val FootBacking = Brush.verticalGradient(0f to Color(0x00472E55), 0.4f to Color(0xFF472E55), 1f to Color(0xFF4B3159))
internal val GuideFootBacking = Brush.verticalGradient(0f to Color(0x00412B50), 0.35f to Color(0xFF412B50), 1f to Color(0xFF432C52))

/** Brings a row to just under the menu, and the whole of the first screen back at the top. */
@OptIn(ExperimentalFoundationApi::class)
internal class UnderTheMenu(private val rowTop: Float) : BringIntoViewSpec {
    // Slower than usual, as this moves most of a screen at once.
    @Deprecated("Only until Compose has another way to set it")
    override val scrollAnimationSpec: AnimationSpec<Float> = spring(stiffness = 190f)

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        if (size >= containerSize * 0.9f) offset else offset - rowTop
}

private fun Modifier.firstOnHome(isFirst: Boolean, requester: FocusRequester, onFocus: (Boolean) -> Unit): Modifier =
    if (!isFirst) this else focusRequester(requester).onFocusChanged { onFocus(it.isFocused) }

/** One row: 5 above the heading and 35 below, which makes the space between rows even. */
internal fun androidx.compose.foundation.lazy.LazyListScope.homeRow(key: String, title: String, content: @Composable () -> Unit) {
    item(key = key, contentType = "row") {
        Column(Modifier.fillMaxWidth().scrollsAsOne().padding(top = 5.dp, bottom = 38.dp)) {
            RowHeading(title, Modifier.padding(start = Edge, bottom = 10.dp))
            content()
        }
    }
}

/**
 * When something inside is highlighted, the page scrolls once to show all of this, not just the
 * card. It used to scroll for the card and then again for the heading above it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.scrollsAsOne(): Modifier {
    val size = remember { mutableStateOf(IntSize.Zero) }
    val responder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect(Offset.Zero, size.value.toSize())
            override suspend fun bringChildIntoView(localRect: () -> Rect?) = Unit
        }
    }
    return onSizeChanged { size.value = it }.bringIntoViewResponder(responder)
}

/** The picture behind the top of a page, [width] by [height], fading out into the background. */
@Composable
internal fun FadedPicture(uri: String?, width: Dp, height: Dp, modifier: Modifier, settleMillis: Long = 0) {
    val picture by rememberFadedImage(uri, width / height, settleMillis)
    picture?.let { Image(it, null, modifier.size(width, height), contentScale = ContentScale.FillBounds) }
}

/** Keeps the menu and clock readable whatever the picture is. */
@Composable
internal fun BoxScope.MenuShade(colour: Color = Night) {
    Box(
        Modifier.align(Alignment.TopStart).fillMaxWidth().height(120.dp).drawWithCache {
            val down = Brush.verticalGradient(listOf(colour.copy(alpha = 0.8f), colour.copy(alpha = 0f)))
            val middle = Offset(size.width * 0.88f, 39.dp.toPx())
            val reach = 310.dp.toPx()
            val clock = Brush.radialGradient(0f to colour.copy(alpha = 0.84f), 0.45f to colour.copy(alpha = 0.62f), 1f to colour.copy(alpha = 0f), center = middle, radius = reach)
            onDrawBehind {
                drawRect(down)
                // A wide, shallow oval behind the clock.
                withTransform({ scale(1f, 0.255f, middle) }) { drawCircle(clock, reach, middle) }
            }
        },
    )
}

@Composable
internal fun BoxScope.FeaturePicture(feature: Feature?, side: Boolean) {
    FadeBetween(feature?.imageUri to feature?.logoUri, 450) { (image, logoUri) ->
        if (image != null) {
            FadedPicture(image, if (side) 720.dp else 800.dp, if (side) 405.dp else 430.dp, Modifier.align(Alignment.TopEnd))
        } else if (logoUri != null) {
            val logo by rememberRemoteImage(logoUri, maxWidth = 480)
            logo?.let { Image(it, null, Modifier.align(Alignment.TopEnd).offset((-96).dp, 150.dp).size(230.dp, 110.dp), alpha = 0.8f, contentScale = ContentScale.Fit) }
        }
    }
    MenuShade()
}

@Composable
internal fun FeatureText(feature: Feature, side: Boolean, highlighted: Boolean = false, large: Float = if (side) 52f else 62f, modifier: Modifier = Modifier) {
    val logo by rememberRemoteImage(feature.logoUri, maxWidth = 200)
    Column(modifier.offset(if (side) 278.dp else Edge, if (side) 103.dp else 98.dp).width(if (side) 320.dp else 370.dp)) {
        Row(Modifier.height(27.dp), verticalAlignment = Alignment.CenterVertically) {
            logo?.let { Image(it, null, Modifier.padding(end = 11.dp).height(26.dp), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart) }
            Text(feature.line, color = Color(0xFFE3DCEE), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BigTitle(feature.title, large, Modifier.padding(top = 8.dp, bottom = 9.dp))
        if (feature.about.isNotBlank()) Text(
            feature.about, color = PaperSoft, fontSize = 13.sp, lineHeight = 19.5.sp, overflow = TextOverflow.Ellipsis,
            maxLines = if (highlighted || feature.title.length > 13) 2 else 3,
        )
        if (feature.progress != null) Row(Modifier.padding(top = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressLine(feature.progress, Modifier.size(170.dp, 3.dp))
            if (feature.left != null) Text(feature.left, color = PaperSoft, fontSize = 11.5.sp, modifier = Modifier.padding(start = 11.dp))
        }
        if (feature.note != null) Row(Modifier.padding(top = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            ButtonMark(ButtonGreen)
            Text(feature.note, color = PaperSoft, fontSize = 12.sp, modifier = Modifier.padding(start = 7.dp))
        }
        if (highlighted) Row(
            Modifier.padding(top = 11.dp).height(30.dp).highlight { true }.optionFill(true).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Text(if (feature.progress != null) "Watch now" else "Open", color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
    }
}

private const val SLIDE_SECONDS = 8

/** What's on now, changing by itself. Highlighted, it stays put, and Left and Right step through. */
@Composable
private fun BoxScope.Carousel(slides: List<Feature>, side: Boolean, banner: FocusRequester, onDown: () -> Boolean) {
    val openMenu = LocalOpenMenu.current
    // Saved, so coming back from a show returns to the slide it was opened from.
    var index by rememberSaveable { mutableIntStateOf(0) }
    var shownTitle by remember { mutableStateOf<String?>(null) }
    // When the list changes, stay on the title already showing.
    LaunchedEffect(slides) {
        val same = slides.indexOfFirst { it.title == shownTitle }
        if (same >= 0) index = same
    }
    val slide = slides.getOrNull(index.coerceIn(0, (slides.size - 1).coerceAtLeast(0)))
    shownTitle = slide?.title
    var highlighted by remember { mutableStateOf(false) }
    val seconds = remember { mutableIntStateOf(0) }
    LaunchedEffect(slide?.key, slides.size, highlighted) {
        seconds.intValue = 0
        while (slides.size > 1 && !highlighted) {
            delay(1_000)
            if (++seconds.intValue >= SLIDE_SECONDS) {
                index = (index + 1) % slides.size
                break
            }
        }
    }
    // Fetched while the one before is still showing, so each slide arrives with its picture.
    val context = LocalContext.current.applicationContext
    val width = (1280 * LocalDensity.current.density / 2f).toInt().coerceAtMost(1920)
    LaunchedEffect(slides, index) {
        val next = slides.getOrNull((index + 1) % slides.size.coerceAtLeast(1))?.imageUri ?: return@LaunchedEffect
        RemoteImages.load(context, largerArtworkUri(next) ?: next, width) ?: RemoteImages.load(context, next, width)
    }
    FeaturePicture(slide, side)
    if (slide == null) return
    val open = slide.open
    FadeBetween(slide.key, 300) { key ->
        slides.firstOrNull { it.key == key }?.let { FeatureText(it, side, highlighted) }
    }
    // What is highlighted is the whole of the writing, so it keeps its place while the words change.
    Box(
        Modifier.offset(if (side) 278.dp else Edge, if (side) 103.dp else 98.dp).size(if (side) 320.dp else 370.dp, 225.dp)
            .focusRequester(banner).homeFocusKey("banner")
            .onFocusChanged { highlighted = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                    Key.DirectionRight -> { if (slides.size > 1) index = (index + 1) % slides.size; true }
                    Key.DirectionLeft -> {
                        if (side) openMenu?.invoke(banner) else if (slides.size > 1) index = (index - 1 + slides.size) % slides.size
                        true
                    }
                    Key.DirectionDown -> onDown()
                    else -> false
                }
            }
            .showCardClicks({ open?.onOpen?.invoke() }, open?.onOptions, open?.onRecord)
            .focusable(),
    )
    if (slides.size > 1) Row(Modifier.align(Alignment.TopEnd).offset(-Edge, FirstRowTop + 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        slides.indices.forEach { i ->
            Box(Modifier.size(28.dp, 2.5.dp).drawBehind {
                val corner = CornerRadius(size.height / 2)
                drawRoundRect(Color(0x52FFFFFF), cornerRadius = corner)
                if (i == index) drawRoundRect(
                    Paper, cornerRadius = corner,
                    size = Size(if (highlighted) size.width else size.width * (seconds.intValue + 1) / (SLIDE_SECONDS + 1), size.height),
                )
            })
        }
    }
}

@Composable
private fun BrowseTile(label: String, onClick: () -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier.height(60.dp).highlight { focused }.optionFill(focused)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick).focusable().padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, color = Paper, fontSize = 15.sp) }
}

/** Stands the writing on a line [down] from the top, however much room the TV leaves above the letters. */
private fun Modifier.baselineAt(down: Dp): Modifier = layout { measurable, constraints ->
    val text = measurable.measure(constraints)
    layout(text.width, text.height) { text.place(0, down.roundToPx() - text[FirstBaseline]) }
}

/** The time, the apps, and one line about what's on. */
@Composable
private fun BasicsHome(now: Instant, onNow: Airing?, appRow: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Text(
            timeOfDay(now), color = Paper, fontSize = 118.sp, lineHeight = 118.sp, letterSpacing = (-5).sp, fontWeight = FontWeight.ExtraLight,
            modifier = Modifier.offset(x = Edge - 5.dp).baselineAt(235.dp),
        )
        Text(longDate(now), color = Color(0xFFD8D0E4), fontSize = 17.sp, fontWeight = FontWeight.Light, modifier = Modifier.offset(x = Edge).baselineAt(270.dp))
        appRow(Modifier.offset(y = 345.dp))
        if (onNow != null) Row(Modifier.offset(Edge, 476.dp)) {
            Text("On now", color = PaperMuted, fontSize = 13.sp)
            Text(onNow.programme.title, color = Paper, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp))
            Text("${onNow.channel.name}, until ${timeOfDay(onNow.programme.endsAt)}", color = PaperMuted, fontSize = 13.sp)
        }
    }
}

/** Ten channels and the apps, all on one screen, with a line about whichever channel is highlighted. */
@Composable
private fun ChannelsAndAppsHome(
    channels: List<GuideChannel>,
    now: Instant,
    first: FocusRequester,
    onFirst: (Boolean) -> Unit,
    onWatch: (GuideChannel, Programme) -> Unit,
    onOptions: (GuideChannel, Programme) -> Unit,
    apps: (@Composable (Modifier) -> Unit)?,
) {
    var highlighted by rememberSaveable { mutableStateOf<String?>(null) }
    fun current(channel: GuideChannel) = channel.programmes.firstOrNull { it.isOnAt(now) }
        ?: io.github.lozza.tellygrid.data.listingsUnavailable(channel.id, channel.providerLabel, now)
    Box(Modifier.fillMaxSize()) {
        RowHeading("Channels", Modifier.offset(Edge, 81.dp))
        Column(Modifier.offset(Edge, 110.dp), verticalArrangement = Arrangement.spacedBy(CardGap)) {
            channels.chunked(5).forEachIndexed { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) {
                    row.forEachIndexed { column, channel ->
                        val isFirst = rowIndex == 0 && column == 0
                        ChannelTile(
                            channel, onOpen = { onWatch(channel, current(channel)) }, onOptions = { onOptions(channel, current(channel)) },
                            modifier = Modifier.firstOnHome(isFirst, first, onFirst).homeFocusKey("channel:${channel.id}", first = isFirst)
                                .onFocusChanged { if (it.isFocused) highlighted = channel.id },
                        )
                    }
                }
            }
        }
        val appsTop = if (channels.size > 5) 326.dp else 227.dp
        if (apps != null) {
            RowHeading("Apps", Modifier.offset(Edge, appsTop))
            apps(Modifier.offset(y = appsTop + 29.dp))
        }
        val channel = channels.firstOrNull { it.id == highlighted } ?: channels.firstOrNull()
        val programme = channel?.programmes?.firstOrNull { it.isOnAt(now) }
        if (channel != null && programme != null) Row(Modifier.offset(Edge, 477.dp)) {
            Text(programme.title, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.alignByBaseline())
            Text(
                "On ${channel.name} until ${timeOfDay(programme.endsAt)}", color = PaperMuted, fontSize = 13.sp,
                modifier = Modifier.padding(start = 12.dp).alignByBaseline(),
            )
        }
    }
}

@Composable
private fun ChannelTile(channel: GuideChannel, onOpen: () -> Unit, onOptions: () -> Unit, modifier: Modifier) {
    val focused = remember { mutableStateOf(false) }
    val logo by rememberRemoteImage(channel.logoUri, maxWidth = 240)
    Box(
        modifier.size(CardWidth, 85.dp)
            .highlight { focused.value }
            .clip(LookShape).background(PlateColour)
            .onFocusChanged { focused.value = it.isFocused }
            .showCardClicks(onOpen, onOptions, null)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        val picture = logo
        if (picture != null) Image(picture, channel.name, Modifier.size(84.dp, 42.dp), contentScale = ContentScale.Fit)
        else Text(channel.name, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

@Composable
private fun NothingToWatch(onSetUp: () -> Unit) {
    Column(Modifier.padding(start = Edge, top = 170.dp).width(560.dp)) {
        BigTitle("Nothing to watch here yet", 40f)
        Text("Add a free app or tune in your aerial, and it'll show up here.", color = PaperSoft, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
        LookButton("Choose what you watch on", onSetUp, initialFocus = true)
    }
}

/** "70 min left", "2 hr 40 min left" or "Just started". */
internal fun timeLeft(programme: Programme, now: Instant): String {
    val left = java.time.Duration.between(now, programme.endsAt).toMinutes()
    val gone = java.time.Duration.between(programme.startsAt, now).toMinutes()
    return when {
        left < 1 -> "Ending now"
        gone < 3 && left > 10 -> "Just started"
        left < 100 -> "$left min left"
        left % 60 == 0L -> "${left / 60} hr left"
        else -> "${left / 60} hr ${left % 60} min left"
    }
}
