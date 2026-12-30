package io.github.lozza.tellygrid.ui

import io.github.lozza.tellygrid.R
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.ui.graphics.Shadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideCategory
import io.github.lozza.tellygrid.data.GuideFilter
import io.github.lozza.tellygrid.data.GuideReminder
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.TvPublishedProgramme
import io.github.lozza.tellygrid.data.BbcIplayerEpisode
import io.github.lozza.tellygrid.data.FavouriteShow
import io.github.lozza.tellygrid.data.FavouriteSource
import io.github.lozza.tellygrid.data.asFavourite
import io.github.lozza.tellygrid.data.knownTvPackages
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.data.listingsUnavailable
import io.github.lozza.tellygrid.data.nextAiring
import io.github.lozza.tellygrid.data.TvPublishedRecommendations
import io.github.lozza.tellygrid.playback.InstalledTvApp
import java.time.Instant
import java.time.format.DateTimeFormatter

private val LauncherInk = Color(0xFF0D0B18)
private val LauncherPanel = Color(0xFF1B172C)
private val LauncherQuiet = Color(0xFF28213F)
private val LauncherPaper = Color(0xFFF7F3FF)
private val LauncherMuted = Color(0xFFB4A9CC)
private val LauncherSignal = Color(0xFFA88CFF)
private val LauncherPink = Color(0xFFFF4FB3)
private val LauncherFocus = Color(0xFFFF365B)
/** Sky/Virgin-style record dot that marks a show saved to Favourites. */
private val RecordRed = Color(0xFFE8173A)

/** A show the viewer held OK on: what to save, and how to play it straight away. */
private data class FavouriteAction(val show: FavouriteShow, val onWatch: () -> Unit)

private data class LauncherShelfItem(
    val channel: GuideChannel,
    val programme: Programme,
    val app: InstalledTvApp?,
)

/** Soft dark shadow so text stays readable where banner artwork runs behind it. */
private val TextOverArtwork = Shadow(color = Color.Black.copy(alpha = 0.9f), offset = Offset(0f, 2f), blurRadius = 12f)

/** Scrolls only as far as needed to reveal the focused item; no scrolling if it's already visible. */
@OptIn(ExperimentalFoundationApi::class)
private class MinimalScroll(private val largestMargin: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        // Don't move if the item is already comfortably on screen; otherwise reveal it with a
        // small margin so it doesn't sit hard against the edge.
        val margin = (containerSize * 0.12f).coerceAtMost(largestMargin)
        val trailing = offset + size
        return when {
            size + 2 * margin <= containerSize -> when {
                offset < margin -> offset - margin
                trailing > containerSize - margin -> trailing - containerSize + margin
                else -> 0f
            }
            offset >= 0f && trailing <= containerSize -> 0f
            offset < 0f || size > containerSize -> offset - margin
            else -> trailing - containerSize + margin
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private val MinimalBringIntoView = MinimalScroll(largestMargin = 64f)

/** Room for a section's heading above the first row of its grid. */
@OptIn(ExperimentalFoundationApi::class)
private val GridBringIntoView = MinimalScroll(largestMargin = 100f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherHomeScreen(
    focus: HomeFocus,
    onBrowse: (GuideFilter) -> Unit,
    /** Only when something needs saying. */
    status: String?,
    featuredChannel: GuideChannel?,
    featuredProgramme: Programme?,
    guideChannels: List<GuideChannel>,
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
) {
    val now by rememberCurrentMinute()
    // Holding OK (or Menu/Info) on a show opens its record/favourite options.
    var favouriteAction by remember { mutableStateOf<FavouriteAction?>(null) }
    favouriteAction?.let { action ->
        FavouriteActionsDialog(
            action = action,
            isFavourite = action.show.key in favouriteKeys,
            onToggle = { onToggleFavourite(action.show) },
            onDismiss = { favouriteAction = null },
        )
    }
    val openActions: (FavouriteShow, () -> Unit) -> Unit = { show, watch -> favouriteAction = FavouriteAction(show, watch) }
    val featuredTitle = featuredProgramme?.title ?: "Your guide at a glance"
    val featuredSynopsis = featuredProgramme?.synopsis?.takeIf { it.isNotBlank() }
        ?: "Live channels, apps and everything worth watching in one place."
    // Each channel's current (or next) programme. Channels without one keep a card, so a
    // provider shelf doesn't collapse, but never show a programme that has finished.
    val channelItems = remember(guideChannels, linkedProviderApps, now) {
        guideChannels.map { channel ->
            LauncherShelfItem(
                channel,
                channel.programmes.firstOrNull { it.endsAt > now } ?: listingsUnavailable(channel.id, channel.providerLabel, now),
                channel.providerId()?.let(linkedProviderApps::get),
            )
        }
    }
    val onNowItems = remember(channelItems) {
        spreadAcrossApps(channelItems.filter { it.programme.isListed && it.programme.isOnAt(now) }.sortedBy { it.programme.startsAt })
    }
    // Live channel listings are not on-demand recommendations. Only populate
    // these shelves with programmes that have an exact provider-issued link.
    val allLinkedItems = remember(guideChannels, linkedProviderApps) {
        guideChannels.flatMap { channel ->
            channel.programmes.filter { it.programmeIntent != null || it.contentUri != null }
                .map { LauncherShelfItem(channel, it, channel.providerId()?.let(linkedProviderApps::get)) }
        }
    }
    val (seriesItems, movieItems) = remember(allLinkedItems, now) {
        val (movies, series) = allLinkedItems.filter { it.programme.endsAt > now }.partition { it.channel.category == GuideCategory.MOVIES }
        spreadAcrossApps(series) to spreadAcrossApps(movies)
    }
    val providerShelves = remember(channelItems, linkedProviderApps) {
        linkedProviderApps.entries.mapNotNull { (providerId, app) ->
            val items = channelItems
                // Free-to-air channels (e.g. Sky Mix on Freeview) belong to the TV's tuner, not the app shelf.
                .filter { it.channel.providerId() == providerId && (it.channel.playback as? PlaybackTarget.ProviderHandoff)?.terrestrialLcn == null }
                .take(8)
            if (items.isEmpty()) null else Triple(providerId, app, items)
        }
    }
    val streamingApps = remember(installedApps, launcherAppOrder) {
        homeAppsFor(installedApps, launcherAppOrder)
    }
    val installedByPackage = remember(installedApps) { installedApps.associateBy { it.packageName } }
    // Build nothing until the TV's recommendations have been read, so the banner doesn't
    // flash the live-TV slide and then jump to an app pick once they arrive.
    val heroSlides = remember(publishedRecommendations, bbcIplayerEpisodes, installedByPackage, hiddenWatchNextPackages, featuredProgramme, guideChannels.isEmpty()) {
        if (!publishedRecommendations.loaded) return@remember null
        buildHeroSlides(
            publishedRecommendations = publishedRecommendations,
            bbcIplayerEpisodes = bbcIplayerEpisodes,
            installedByPackage = installedByPackage,
            hiddenWatchNextPackages = hiddenWatchNextPackages,
            live = featuredChannel?.let { channel -> featuredProgramme?.let { channel to it } },
            onOpenPublishedProgramme = onOpenPublishedProgramme,
            onOpenBbcIplayerEpisode = onOpenBbcIplayerEpisode,
            onWatchProgramme = onWatchProgramme,
        ).takeUnless { it.isEmpty() && guideChannels.isEmpty() }
    }

    val publishedWatchNext = remember(publishedRecommendations, installedByPackage, hiddenWatchNextPackages) {
        publishedRecommendations.watchNext
            .filter { it.packageName in installedByPackage && it.packageName !in hiddenWatchNextPackages }
            .take(12)
    }

    // Android TV's default scrolling pins the focused row near the top of the screen, which
    // pushed the banner away as soon as the apps row was focused. Only scroll when needed.
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    remember(focus) { focus.beginRestore() }
    val menu = remember { FocusRequester() }
    // Back goes to the top of Home first, however far down the page it is pressed.
    BackHandler {
        if (focus.key == HomeFocus.TOP && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            onLeave()
        } else scope.launch {
            listState.scrollToItem(0)
            withFrameNanos { }
            runCatching { menu.requestFocus() }
        }
    }
    LaunchedEffect(focus) {
        // Rows can take a moment to come back. If the old spot has gone, highlight the menu.
        delay(1_000)
        if (focus.restoring) {
            focus.giveUp()
            listState.scrollToItem(0)
            delay(50)
            runCatching { menu.requestFocus() }
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoView, LocalHomeFocus provides focus) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(LauncherInk),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 44.dp),
        verticalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        item {
            // Like Virgin Media's home: the banner artwork fills the screen behind the
            // navigation bar, and the first row of apps sits over its lower edge.
            // Coming back up to the banner, the menu or Your apps shows the whole top screen.
            Box((if (heroSlides?.isEmpty() == true) Modifier else Modifier.fillMaxWidth().height(540.dp)).scrollsAsOne()) {
                if (nothingToWatch) {
                    Column(Modifier.padding(start = 50.dp, top = 150.dp)) {
                        Text("There's nothing to watch here yet", color = LauncherPaper, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Add a free app or tune in your aerial, and it'll show up here.",
                            color = ScreenMuted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp),
                        )
                        SetupButton("Choose what you watch on", onSetUpWatching, primary = false)
                    }
                } else if (heroSlides?.isEmpty() == true) {
                    Box(Modifier.padding(top = 84.dp)) {
                        FeaturedHero(featuredChannel, featuredProgramme, featuredTitle, featuredSynopsis) { onOpenPage(TopPage.GUIDE) }
                    }
                } else {
                    RotatingHero(heroSlides.orEmpty(), favouriteKeys, openActions, Modifier.fillMaxSize())
                    if (streamingApps.isNotEmpty()) Column(
                        Modifier.align(Alignment.BottomStart).padding(start = 50.dp, end = 50.dp, bottom = 20.dp),
                    ) {
                        SectionHeading("YOUR APPS")
                        Spacer(Modifier.height(14.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            items(streamingApps) { app -> StreamingAppTile(app, onClick = { onLaunchApp(app) }) }
                        }
                    }
                }
                CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(shadow = TextOverArtwork)) {
                TopMenu(TopPage.HOME, onOpenPage, selectedRequester = menu)
                }
            }
        }
        if (heroSlides?.isEmpty() == true && streamingApps.isNotEmpty()) item {
            HomeSection {
                SectionHeading("YOUR APPS")
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(streamingApps) { app -> StreamingAppTile(app, onClick = { onLaunchApp(app) }) }
                }
            }
        }
        if (!tvListingsAllowed) item {
            HomeSection {
                SectionHeading("APP RECOMMENDATIONS", "See what your apps suggest, right here on Home")
                Spacer(Modifier.height(14.dp))
                LauncherNavItem("TURN ON APP RECOMMENDATIONS", focusKey = "menu:recommendations", onClick = onRequestTvListingsPermission)
            }
        }
        if (publishedWatchNext.isNotEmpty()) item {
            HomeSection {
                SectionHeading("WATCH NEXT")
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    itemsIndexed(publishedWatchNext) { index, recommendation ->
                        PublishedRecommendationCard("next:$index", recommendation, installedByPackage.getValue(recommendation.packageName), onOpenPublishedProgramme, favouriteKeys, onToggleFavourite, openActions)
                    }
                }
            }
        }
        // TiviMate gets its own row from the channels it publishes, whether or not it is pinned to Home.
        val tiviMateApp = io.github.lozza.tellygrid.data.TiviMate.packageNames.firstNotNullOfOrNull(installedByPackage::get)
        val tiviMateRow = io.github.lozza.tellygrid.data.TiviMate.recommendations(publishedRecommendations).take(20)
        if (tiviMateApp != null && tiviMateRow.isNotEmpty()) item {
            HomeSection {
                SectionHeading("TIVIMATE")
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    itemsIndexed(tiviMateRow) { index, recommendation ->
                        PublishedRecommendationCard("tivimate:$index", recommendation, tiviMateApp, onOpenPublishedProgramme, favouriteKeys, onToggleFavourite, openActions)
                    }
                }
            }
        }
        // BBC publishes no Android TV rows, so its shelf comes from BBC's own catalogue.
        val bbcApp = ProviderRegistry.bbc.packageCandidates.firstNotNullOfOrNull(installedByPackage::get)
        if (bbcApp != null && bbcIplayerEpisodes.isNotEmpty()) item {
            HomeSection {
                SectionHeading("BBC IPLAYER")
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(bbcIplayerEpisodes, key = { it.id }) { episode ->
                        val favourite = episode.asFavourite()
                        RecommendationCard(
                            title = episode.title,
                            caption = episode.subtitle,
                            artworkUri = episode.artworkUri,
                            appLabel = "BBC iPlayer",
                            onClick = { onOpenBbcIplayerEpisode(episode) },
                            favourite = favourite.key in favouriteKeys,
                            onOptions = { openActions(favourite) { onOpenBbcIplayerEpisode(episode) } },
                            onRecord = { onToggleFavourite(favourite) },
                            modifier = Modifier.width(220.dp).homeFocusKey("bbc:${episode.id}"),
                        )
                    }
                }
            }
        }
        streamingApps
            .filterNot { it.packageName in io.github.lozza.tellygrid.data.TiviMate.packageNames }
            .sortedBy { if (streamingRecommendationKey(it) == "hbo") 0 else 1 }.forEach { app ->
            val recommendations = publishedRecommendations.preview
                .filter { it.packageName == app.packageName }
                .take(12)
            if (recommendations.isNotEmpty()) item {
                HomeSection {
                    SectionHeading(app.label.uppercase())
                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        itemsIndexed(recommendations) { index, recommendation ->
                            PublishedRecommendationCard("${app.packageName}:$index", recommendation, app, onOpenPublishedProgramme, favouriteKeys, onToggleFavourite, openActions)
                        }
                    }
                }
            }
        }
        if (onNowItems.isNotEmpty()) item {
            HomeSection {
                LauncherShelf("ON NOW", "", onNowItems, onWatchProgramme, favouriteKeys, onToggleFavourite, openActions)
            }
        }
        if (seriesItems.isNotEmpty()) item {
            HomeSection {
                LauncherShelf("RECOMMENDED SERIES", "", seriesItems, onWatchProgramme, favouriteKeys, onToggleFavourite, openActions)
            }
        }
        if (movieItems.isNotEmpty()) item {
            HomeSection {
                LauncherShelf("RECOMMENDED MOVIES", "", movieItems, onWatchProgramme, favouriteKeys, onToggleFavourite, openActions)
            }
        }
        providerShelves.forEach { (providerId, app, items) ->
            item {
                HomeSection {
                    // Keep the shelf identity tied to the catalogue provider. The
                    // installed app label may be a wrapper such as "Freeview Play"
                    // and must not rename NOW/Sky recommendations.
                    val providerName = ProviderRegistry.all
                        .firstOrNull { it.id == providerId }
                        ?.displayName
                        ?: app.label
                    val shelfName = if (providerId == ProviderId.NOW) "NOW TV" else "${providerName.uppercase()} LIVE TV"
                    LauncherShelf(shelfName, "", items, onWatchProgramme, favouriteKeys, onToggleFavourite, openActions)
                }
            }
        }
        item {
            HomeSection {
                SectionHeading("BROWSE")
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    listOf(
                        Triple("LIVE TV", LauncherSignal, GuideFilter.ALL),
                        Triple("MOVIES", Color(0xFF9B73FF), GuideFilter.MOVIES),
                        Triple("SPORT", Color(0xFF3D9DFF), GuideFilter.SPORT),
                        Triple("KIDS", LauncherPink, GuideFilter.KIDS),
                    ).forEach { (label, color, filter) ->
                        BrowseTile(label, color, { onBrowse(filter) }, Modifier.weight(1f).homeFocusKey("browse:$label"))
                    }
                }
            }
        }
        if (!status.isNullOrBlank()) item {
            Text(status, color = LauncherMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 50.dp, end = 50.dp, bottom = 24.dp))
        }
    }
    }
}

@Composable
private fun StreamingAppTile(app: InstalledTvApp, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .homeFocusKey("app:${app.packageName}")
            .width(178.dp)
            .height(100.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(LauncherPanel)
            .border(3.dp, if (focused) LauncherFocus else Color.Transparent, RoundedCornerShape(7.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(app, 100.dp)
    }
}

@Composable
private fun PublishedRecommendationCard(
    focusKey: String,
    recommendation: TvPublishedProgramme,
    app: InstalledTvApp,
    onOpenProgramme: (TvPublishedProgramme) -> Unit,
    favouriteKeys: Set<String>,
    onToggleFavourite: (FavouriteShow) -> Unit,
    onOpenActions: (FavouriteShow, () -> Unit) -> Unit,
) {
    val favourite = recommendation.asFavourite(app.label)
    RecommendationCard(
        title = recommendation.title,
        caption = null,
        artworkUri = recommendation.artworkUri,
        appLabel = app.label,
        onClick = { onOpenProgramme(recommendation) },
        favourite = favourite.key in favouriteKeys,
        onOptions = { onOpenActions(favourite) { onOpenProgramme(recommendation) } },
        onRecord = { onToggleFavourite(favourite) },
        modifier = Modifier.width(220.dp).homeFocusKey(focusKey),
    )
}

@Composable
private fun RecommendationCard(
    title: String,
    caption: String?,
    artworkUri: String?,
    appLabel: String,
    onClick: () -> Unit,
    favourite: Boolean = false,
    onOptions: (() -> Unit)? = null,
    onRecord: (() -> Unit)? = null,
    modifier: Modifier = Modifier.width(220.dp),
    liveBadge: Boolean = false,
    captionColor: Color = LauncherMuted,
) {
    var focused by remember { mutableStateOf(false) }
    val image by rememberRemoteImage(artworkUri, maxWidth = 480)
    Column(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .showCardClicks(onClick, onOptions, onRecord)
            .focusable(),
    ) {
        Box(
            Modifier.fillMaxWidth().height(124.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF59356A), Color(0xFF24203D))))
                .border(3.dp, if (focused) LauncherFocus else Color.Transparent, RoundedCornerShape(6.dp)),
        ) {
            if (image != null) Image(image!!, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
            else Text(title, color = LauncherPaper, fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black, maxLines = 2, modifier = Modifier.align(Alignment.CenterStart).padding(16.dp))
            Row(Modifier.align(Alignment.TopStart)) {
                Text(appLabel, color = LauncherPaper, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(LauncherInk.copy(alpha = 0.72f)).padding(horizontal = 7.dp, vertical = 4.dp))
                if (liveBadge) Text("ON NOW", color = LauncherPaper, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(RecordRed).padding(horizontal = 7.dp, vertical = 4.dp))
            }
            if (favourite) RecordDot(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Text(title, color = LauncherPaper, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        if (caption != null) {
            Text(caption, color = captionColor, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun streamingRecommendationKey(app: InstalledTvApp): String? {
    val searchable = "${app.label} ${app.packageName}".lowercase()
    return when {
        searchable.contains("netflix") -> "netflix"
        searchable.contains("hbo max") || searchable.contains("hbomax") || searchable.contains("com.wbd.stream") -> "hbo"
        searchable.contains("disney") -> "disney"
        searchable.contains("prime video") || searchable.contains("primevideo") || searchable.contains("amazonvideo") -> "prime"
        else -> null
    }
}

private fun spreadAcrossApps(items: List<LauncherShelfItem>, limit: Int = 8): List<LauncherShelfItem> {
    val groups = items.groupBy { it.app?.packageName ?: "guide" }.values.map { it.toMutableList() }
    val result = mutableListOf<LauncherShelfItem>()
    while (result.size < limit && groups.any { it.isNotEmpty() }) {
        groups.forEach { group ->
            if (result.size < limit) group.removeFirstOrNull()?.let(result::add)
        }
    }
    return result
}

private fun GuideChannel.providerId(): ProviderId? = (playback as? PlaybackTarget.ProviderHandoff)?.provider?.id

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherAppsScreen(
    installedApps: List<InstalledTvApp>,
    /** Left off Home, but still listed here. */
    unusedPackages: Set<String>,
    appOrder: List<String>,
    onAppOrderChanged: (List<String>) -> Unit,
    watchNextPublishers: Set<String>,
    hiddenWatchNextPackages: Set<String>,
    onToggleWatchNextApp: (String) -> Unit,
    onLaunchApp: (InstalledTvApp) -> Unit,
    onAppInfo: (InstalledTvApp) -> Unit,
    onOpenPage: (TopPage) -> Unit,
) {
    val watchNextApps = installedApps.filter { it.packageName in watchNextPublishers }.sortedBy { it.label.lowercase() }
    var showHomeSettings by remember { mutableStateOf(false) }
    val orderedHomeApps = homeAppsFor(installedApps.filter { it.packageName !in unusedPackages }, appOrder)
    val orderedApps = orderLauncherApps(installedApps, emptyList())
    val streamingApps = orderedApps.filter(::isHomeStreamingApp)
    val otherApps = orderedApps.filterNot(::isHomeStreamingApp)
    val homePackageNames = orderedHomeApps.map { it.packageName }.toSet()
    val availableHomeApps = orderedApps.filterNot { it.packageName in homePackageNames }
    var optionsFor by remember { mutableStateOf<InstalledTvApp?>(null) }
    optionsFor?.let { app ->
        val onHome = app.packageName in homePackageNames
        ActionsDialog(app.label, onDismiss = { optionsFor = null }) {
            DialogButton("OPEN", initialFocus = true) { optionsFor = null; onLaunchApp(app) }
            DialogButton(if (onHome) "TAKE OFF HOME" else "ADD TO HOME") {
                val shown = orderedHomeApps.map { it.packageName }
                onAppOrderChanged(if (onHome) shown - app.packageName else shown + app.packageName)
                optionsFor = null
            }
            DialogButton("APP INFO") { optionsFor = null; onAppInfo(app) }
            DialogButton("CANCEL") { optionsFor = null }
        }
    }
    Column(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(LauncherInk, Color(0xFF21162E))))) {
        TopMenu(TopPage.APPS, onOpenPage)
        Column(Modifier.weight(1f).padding(horizontal = 50.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LauncherTab("ALL APPS", selected = !showHomeSettings, onClick = { showHomeSettings = false })
            LauncherTab("CHOOSE APPS FOR HOME", selected = showHomeSettings, onClick = { showHomeSettings = true })
        }
        Spacer(Modifier.height(10.dp))
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        // When a row gains focus, scroll its whole section (heading included) to the top,
        // so headings are never left half-hidden under the tabs.
        fun Modifier.snapSection(index: Int) = onFocusChanged {
            if (it.hasFocus) scope.launch { delay(250); listState.animateScrollToItem(index) }
        }
        if (!showHomeSettings) {
            AppGrid(streamingApps, otherApps, onLaunchApp, onOptions = { optionsFor = it }, Modifier.weight(1f))
        } else CompositionLocalProvider(LocalBringIntoViewSpec provides MinimalBringIntoView) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(36.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 8.dp, bottom = 420.dp),
        ) {
            item {
                SectionHeading("HOME ROW ORDER", "These apps show on Home")
                Spacer(Modifier.height(12.dp))
                LazyRow(Modifier.snapSection(0), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(orderedHomeApps) { app ->
                        val index = orderedHomeApps.indexOfFirst { it.packageName == app.packageName }
                        Column(Modifier.width(178.dp)) {
                            AppCard(app, { onLaunchApp(app) }, Modifier.width(178.dp))
                            // The Home row runs left to right, so move controls point left and right.
                            Row(Modifier.width(178.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LauncherIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Move left", enabled = index > 0) {
                                    onAppOrderChanged(orderedHomeApps.map { it.packageName }.move(index, index - 1))
                                }
                                LauncherIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Move right", enabled = index < orderedHomeApps.lastIndex) {
                                    onAppOrderChanged(orderedHomeApps.map { it.packageName }.move(index, index + 1))
                                }
                                Spacer(Modifier.weight(1f))
                                LauncherIconButton(Icons.Filled.Close, "Remove from Home") {
                                    onAppOrderChanged(orderedHomeApps.map { it.packageName }.filterNot { it == app.packageName })
                                }
                            }
                        }
                    }
                }
            }
            item {
                SectionHeading("ADD TO HOME", "Pick any app on your TV")
                Spacer(Modifier.height(12.dp))
                LazyRow(Modifier.snapSection(1), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(availableHomeApps) { app ->
                        Column(Modifier.width(178.dp)) {
                            AppCard(app, { onLaunchApp(app) }, Modifier.width(178.dp))
                            Row(Modifier.padding(top = 8.dp)) {
                                LauncherIconButton(Icons.Filled.Add, "Add to Home") {
                                    onAppOrderChanged(orderedHomeApps.map { it.packageName } + app.packageName)
                                }
                            }
                        }
                    }
                }
            }
            if (watchNextApps.isNotEmpty()) item {
                SectionHeading("WATCH NEXT APPS", "Pick which apps can add to Watch Next on Home")
                Spacer(Modifier.height(12.dp))
                LazyRow(Modifier.snapSection(2), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(watchNextApps, key = { it.packageName }) { app ->
                        val shown = app.packageName !in hiddenWatchNextPackages
                        Column(Modifier.width(178.dp)) {
                            AppCard(app, { onToggleWatchNextApp(app.packageName) }, Modifier.width(178.dp).alpha(if (shown) 1f else 0.4f))
                            Row(Modifier.padding(top = 8.dp)) {
                                LauncherIconButton(
                                    if (shown) Icons.Filled.Check else Icons.Filled.Add,
                                    if (shown) "Shown in Watch Next, select to hide" else "Hidden from Watch Next, select to show",
                                ) { onToggleWatchNextApp(app.packageName) }
                            }
                        }
                    }
                }
            }
        }
        }
    }
    }
}

/** Every app on the TV at once, a screenful at a time, with the streaming apps first. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGrid(
    streamingApps: List<InstalledTvApp>,
    otherApps: List<InstalledTvApp>,
    onLaunchApp: (InstalledTvApp) -> Unit,
    onOptions: (InstalledTvApp) -> Unit,
    modifier: Modifier,
) {
    val first = (streamingApps + otherApps).firstOrNull()?.packageName
    val firstApp = remember { FocusRequester() }
    LaunchedEffect(first != null) {
        if (first != null) firstApp.requestWhenReady()
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides GridBringIntoView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 60.dp),
        ) {
            listOf("STREAMING" to streamingApps, "MORE APPS" to otherApps).filter { it.second.isNotEmpty() }.forEachIndexed { index, (heading, apps) ->
                item(key = heading, span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeading(heading, if (index == 0) "Hold OK on an app for more" else "")
                }
                gridItems(apps, key = { it.packageName }) { app ->
                    AppCard(
                        app,
                        { onLaunchApp(app) },
                        Modifier.then(if (app.packageName == first) Modifier.focusRequester(firstApp) else Modifier),
                        onOptions = { onOptions(app) },
                        height = 88.dp,
                    )
                }
            }
        }
    }
}

/** The apps with channels in the Guide, and YouTube, as opposed to a TV maker's Freeview wrapper around them. */
private val FreePlayerPackages: Set<String> =
    ProviderRegistry.all
        .flatMap { it.packageCandidates }
        .filterNot { it.startsWith("uk.co.freeview.") }
        .toSet() + "com.google.android.youtube.tv"

internal fun isHomeStreamingApp(app: InstalledTvApp): Boolean {
    if (app.isVideo || app.packageName in FreePlayerPackages || app.packageName in knownTvPackages) return true
    val searchable = "${app.label} ${app.packageName}".lowercase()
    return searchable.contains("netflix") ||
        searchable.contains("prime video") || searchable.contains("primevideo") ||
        searchable.contains("now tv") || searchable.contains("nowtv") ||
        searchable.contains("hbo max") || searchable.contains("hbomax") || searchable.contains("com.wbd.stream") ||
        searchable.contains("appletv") || searchable.contains("paramount") || searchable.contains("plexapp") ||
        searchable.contains("disney+") || searchable.contains("disneyplus")
}

private fun homeAppsFor(installedApps: List<InstalledTvApp>, order: List<String>): List<InstalledTvApp> {
    val apps = if (order.isEmpty()) installedApps.filter(::isHomeStreamingApp) else {
        installedApps.filter { it.packageName in order }
    }
    return orderLauncherApps(apps.distinctBy { it.packageName }, order)
}

private fun orderLauncherApps(apps: List<InstalledTvApp>, order: List<String>): List<InstalledTvApp> {
    val indices = order.withIndex().associate { it.value to it.index }
    return apps.sortedWith(compareBy<InstalledTvApp> { indices[it.packageName] ?: Int.MAX_VALUE }.thenBy { it.label.lowercase() })
}

private fun List<String>.move(from: Int, to: Int): List<String> = toMutableList().also {
    val item = it.removeAt(from)
    it.add(to.coerceIn(0, it.size), item)
}

private data class HeroSlide(
    val label: String,
    val title: String,
    val synopsis: String,
    val imageUri: String?,
    val logoUri: String?,
    val action: String,
    val onSelect: () -> Unit,
    val favourite: FavouriteShow? = null,
)

/**
 * Up to 12 banner slides, alternating between sources so no single app or the live
 * guide dominates: app recommendations, BBC iPlayer, recently watched, then live TV.
 */
private fun buildHeroSlides(
    publishedRecommendations: TvPublishedRecommendations,
    bbcIplayerEpisodes: List<BbcIplayerEpisode>,
    installedByPackage: Map<String, InstalledTvApp>,
    hiddenWatchNextPackages: Set<String>,
    live: Pair<GuideChannel, Programme>?,
    onOpenPublishedProgramme: (TvPublishedProgramme) -> Unit,
    onOpenBbcIplayerEpisode: (BbcIplayerEpisode) -> Unit,
    onWatchProgramme: (GuideChannel, Programme) -> Unit,
): List<HeroSlide> {
    fun TvPublishedProgramme.toSlide(app: InstalledTvApp, subtitle: String) = HeroSlide(
        label = app.label.uppercase(),
        title = title,
        synopsis = description ?: subtitle,
        imageUri = artworkUri,
        logoUri = null,
        action = "OPEN IN ${app.label.uppercase()}  ›",
        onSelect = { onOpenPublishedProgramme(this) },
        favourite = asFavourite(app.label),
    )
    val groups = mutableListOf<MutableList<HeroSlide>>()
    publishedRecommendations.preview
        .filter { it.artworkUri?.startsWith("http://") == false && it.packageName in installedByPackage }
        .groupBy { it.packageName }
        .forEach { (packageName, programmes) ->
            val app = installedByPackage.getValue(packageName)
            groups += programmes.take(3).map { it.toSlide(app, "Recommended by ${app.label}") }.toMutableList()
        }
    bbcIplayerEpisodes.filter { it.artworkUri != null }.take(3).map { episode ->
        HeroSlide(
            label = "BBC IPLAYER",
            title = episode.title,
            synopsis = episode.subtitle ?: "Popular on BBC iPlayer",
            imageUri = episode.artworkUri,
            logoUri = null,
            action = "WATCH ON IPLAYER  ›",
            onSelect = { onOpenBbcIplayerEpisode(episode) },
            favourite = episode.asFavourite(),
        )
    }.takeIf { it.isNotEmpty() }?.let { groups += it.toMutableList() }
    publishedRecommendations.watchNext
        .filter { it.artworkUri != null && it.packageName in installedByPackage && it.packageName !in hiddenWatchNextPackages }
        .take(3)
        .map { it.toSlide(installedByPackage.getValue(it.packageName), "Continue watching") }
        .takeIf { it.isNotEmpty() }?.let { groups += it.toMutableList() }
    live?.let { (channel, programme) ->
        groups += mutableListOf(
            HeroSlide(
                label = "LIVE ON ${channel.name.uppercase()}",
                title = programme.title,
                synopsis = programme.synopsis.ifBlank { "On now" },
                imageUri = programme.imageUri,
                logoUri = channel.logoUri,
                action = "WATCH LIVE  ›",
                onSelect = { onWatchProgramme(channel, programme) },
                favourite = programme.asFavourite(channel),
            ),
        )
    }
    val slides = mutableListOf<HeroSlide>()
    while (slides.size < 12 && groups.any { it.isNotEmpty() }) {
        groups.forEach { group -> if (slides.size < 12) group.removeFirstOrNull()?.let(slides::add) }
    }
    return slides
}

@Composable
private fun RotatingHero(
    slides: List<HeroSlide>,
    favouriteKeys: Set<String>,
    onOpenActions: (FavouriteShow, () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Saved, so coming back from a show returns to the slide it was opened from.
    var index by rememberSaveable { mutableIntStateOf(0) }
    var shownTitle by remember { mutableStateOf<String?>(null) }
    // When the list changes (e.g. iPlayer arrives), stay on the title already showing.
    LaunchedEffect(slides) {
        val same = slides.indexOfFirst { it.title == shownTitle }
        if (same >= 0) index = same
    }
    // Stays put while its button is highlighted, or OK could open a show that has just swapped in.
    var highlighted by remember { mutableStateOf(false) }
    LaunchedEffect(slides, index, highlighted) {
        if (slides.size > 1 && !highlighted) {
            delay(8_000)
            index = (index + 1) % slides.size
        }
    }
    // Fetched while the one before is still showing, so each slide arrives with its picture.
    val context = LocalContext.current.applicationContext
    val pictureWidth = (1920 * LocalDensity.current.density / 2f).toInt().coerceAtMost(1920)
    LaunchedEffect(slides, index) {
        val next = slides.getOrNull((index + 1) % slides.size.coerceAtLeast(1))?.imageUri ?: return@LaunchedEffect
        RemoteImages.load(context, largerArtworkUri(next) ?: next, pictureWidth) ?: RemoteImages.load(context, next, pictureWidth)
    }
    val slide = slides.getOrNull(index.coerceIn(0, (slides.size - 1).coerceAtLeast(0)))
    shownTitle = slide?.title
    Box(
        modifier = modifier.background(LauncherInk),
    ) {
        if (slide != null) Crossfade(targetState = slide, animationSpec = tween(700), label = "hero", modifier = Modifier.fillMaxSize()) { current ->
            Box(Modifier.fillMaxSize()) {
                // Try a larger copy first; the app's own (often thumbnail) image is the fallback.
                val artwork by rememberRemoteImage(largerArtworkUri(current.imageUri) ?: current.imageUri, maxWidth = 1920, fallback = current.imageUri)
                val logo by rememberRemoteImage(current.logoUri, maxWidth = 320)
                if (artwork != null) {
                    Image(
                        artwork!!,
                        null,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else if (logo != null) {
                    Image(logo!!, null, Modifier.size(width = 260.dp, height = 130.dp).align(Alignment.CenterEnd).padding(end = 54.dp), contentScale = ContentScale.Fit)
                }
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to LauncherInk.copy(alpha = 0.92f),
                    0.4f to LauncherInk.copy(alpha = 0.72f),
                    0.65f to Color.Transparent,
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to LauncherInk.copy(alpha = 0.92f),
                    0.16f to LauncherInk.copy(alpha = 0.65f),
                    0.34f to Color.Transparent,
                    0.55f to Color.Transparent,
                    0.85f to LauncherInk.copy(alpha = 0.85f),
                    1f to LauncherInk,
                ),
            ),
        )
        if (slide != null) CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(shadow = TextOverArtwork)) { Column(
            modifier = Modifier
                .width(535.dp)
                .padding(start = 56.dp, top = 114.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(slide.label, color = LauncherPaper, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.5.sp, maxLines = 1)
                if (slide.favourite?.let { it.key in favouriteKeys } == true) {
                    Spacer(Modifier.width(12.dp))
                    RecordDot()
                    Text("ON YOUR WATCHLIST", color = LauncherPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(start = 6.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(slide.title, color = LauncherPaper, fontSize = 34.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(9.dp))
            // Two lines max: with a two-line title, a third would push the button out of the banner.
            Text(slide.synopsis, color = LauncherPaper.copy(alpha = 0.88f), fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(17.dp))
            // Left/Right on the button steps through the slides by hand.
            Box(
                Modifier.onFocusChanged { highlighted = it.hasFocus }.onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || slides.size < 2) false else when (event.key) {
                        Key.DirectionRight -> { index = (index + 1) % slides.size; true }
                        Key.DirectionLeft -> { index = (index - 1 + slides.size) % slides.size; true }
                        else -> false
                    }
                },
            ) {
                LauncherAction(
                    slide.action,
                    { slide.onSelect() },
                    focusKey = "banner",
                    onLongClick = slide.favourite?.let { favourite -> { onOpenActions(favourite) { slide.onSelect() } } },
                )
            }
        } }
        if (slides.size > 1) Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 56.dp, bottom = 196.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            slides.indices.forEach { i ->
                Box(
                    Modifier.size(width = if (i == index) 18.dp else 6.dp, height = 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (i == index) LauncherPaper else LauncherPaper.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

@Composable
private fun FeaturedHero(channel: GuideChannel?, programme: Programme?, title: String, synopsis: String, onWatch: () -> Unit) {
    val image by rememberRemoteImage(programme?.imageUri)
    val logo by rememberRemoteImage(channel?.logoUri, maxWidth = 320)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .background(Brush.horizontalGradient(listOf(Color(0xFF21162E), Color(0xFF513266), Color(0xFF8D5D9D)))),
    ) {
        if (image != null) {
            Image(
                image!!,
                null,
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.73f)
                    .align(Alignment.CenterEnd),
                contentScale = ContentScale.Crop,
            )
        } else if (logo != null) {
            Image(logo!!, null, Modifier.size(width = 260.dp, height = 130.dp).align(Alignment.CenterEnd).padding(end = 54.dp), contentScale = ContentScale.Fit)
        } else {
            Text("TELLY\nGRID", color = LauncherSignal.copy(alpha = 0.4f), fontSize = 52.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 110.dp))
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to Color(0xFF21162E),
                    0.24f to Color(0xFF2C1C3B).copy(alpha = 0.99f),
                    0.44f to Color(0xFF392347).copy(alpha = 0.9f),
                    0.66f to Color(0xFF392347).copy(alpha = 0.28f),
                    0.88f to Color.Transparent,
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to LauncherInk.copy(alpha = 0.72f),
                    0.14f to Color.Transparent,
                    0.7f to Color.Transparent,
                    1f to LauncherInk,
                ),
            ),
        )
        Column(
            modifier = Modifier
                .width(535.dp)
                .padding(start = 56.dp, top = 48.dp, bottom = 28.dp),
        ) {
            Text(
                text = channel?.providerLabel?.uppercase() ?: "FEATURED",
                color = LauncherPaper,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.5.sp,
            )
            Spacer(Modifier.height(22.dp))
            Text(title, color = LauncherPaper, fontSize = 34.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(9.dp))
            Text(synopsis, color = LauncherPaper.copy(alpha = 0.88f), fontSize = 13.sp, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(17.dp))
            LauncherAction("OPEN GUIDE  ›", onWatch, focusKey = "banner")
        }
    }
}

/**
 * When something inside is highlighted, the page scrolls once to show all of this, not just the
 * card. It used to scroll for the card and then again for the heading above it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.scrollsAsOne(): Modifier {
    val size = remember { mutableStateOf(IntSize.Zero) }
    val responder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect(Offset.Zero, size.value.toSize())
            override suspend fun bringChildIntoView(localRect: () -> Rect?) = Unit
        }
    }
    return onSizeChanged { size.value = it }.bringIntoViewResponder(responder)
}

/** One Home row (heading plus cards) with the standard side margins. */
@Composable
private fun HomeSection(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().scrollsAsOne().padding(horizontal = 50.dp), content = content)
}

@Composable
private fun LauncherShelf(
    title: String,
    subtitle: String,
    items: List<LauncherShelfItem>,
    onWatch: (GuideChannel, Programme) -> Unit,
    favouriteKeys: Set<String>,
    onToggleFavourite: (FavouriteShow) -> Unit,
    onOpenActions: (FavouriteShow, () -> Unit) -> Unit,
) {
    Column {
        SectionHeading(title, subtitle)
        Spacer(Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            itemsIndexed(items) { index, item ->
                val favourite = item.programme.asFavourite(item.channel)
                val watch = { onWatch(item.channel, item.programme) }
                ShelfCard(
                    "$title:$index",
                    item,
                    onClick = watch,
                    favourite = favourite.key in favouriteKeys,
                    onOptions = { onOpenActions(favourite, watch) },
                    onRecord = { onToggleFavourite(favourite) },
                )
            }
        }
    }
}

@Composable
private fun ShelfCard(focusKey: String, item: LauncherShelfItem, onClick: () -> Unit, favourite: Boolean, onOptions: () -> Unit, onRecord: () -> Unit) {
    val image by rememberRemoteImage(item.programme.imageUri, maxWidth = 480)
    val logo by rememberRemoteImage(item.channel.logoUri, maxWidth = 320)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .homeFocusKey(focusKey)
            .width(220.dp)
            .onFocusChanged { focused = it.isFocused }
            .showCardClicks(onClick, onOptions, onRecord)
            .focusable(),
    ) {
        Box(Modifier.fillMaxWidth().height(124.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF33256D)).border(3.dp, if (focused) LauncherFocus else Color.Transparent, RoundedCornerShape(6.dp))) {
            if (image != null) Image(image!!, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
            else if (logo != null) Image(logo!!, null, Modifier.fillMaxSize().padding(28.dp), contentScale = ContentScale.Fit)
            else Text(item.programme.title, color = LauncherPaper, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, modifier = Modifier.align(Alignment.CenterStart).padding(14.dp))
            item.app?.let { app ->
                Text(app.label, color = LauncherPaper, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart).background(LauncherInk.copy(alpha = 0.75f)).padding(horizontal = 7.dp, vertical = 4.dp))
            }
            if (favourite) RecordDot(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Text(item.programme.title, color = LauncherPaper, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(item.channel.name, color = LauncherMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BrowseTile(label: String, color: Color, onClick: () -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(modifier.height(76.dp).clip(RoundedCornerShape(6.dp)).background(Brush.linearGradient(listOf(color.copy(alpha = 0.75f), LauncherPanel))).border(3.dp, if (focused) LauncherFocus else Color.Transparent, RoundedCornerShape(6.dp)).onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick).focusable().padding(15.dp)) {
        Text(label, color = LauncherPaper, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String = "") {
    Row {
        Text(title, color = LauncherPaper, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.alignByBaseline())
        // Share the title's baseline so the smaller hint text lines up with it.
        if (subtitle.isNotBlank()) Text(subtitle, color = LauncherMuted, fontSize = 11.sp, modifier = Modifier.padding(start = 12.dp).alignByBaseline())
    }
}

/** The pages in the main menu, in the order they appear. */
enum class TopPage(val label: String) {
    HOME("HOME"), APPS("APPS"), GUIDE("GUIDE"), FAVOURITES("WATCHLIST"), SEARCH("SEARCH"), SETTINGS("SETTINGS")
}

/**
 * Logo, main menu and clock, the same on every page so the menu never moves. [extras] sit beside
 * the clock. The Guide needs the room, so there it is [slim].
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun TopMenu(
    page: TopPage,
    onOpen: (TopPage) -> Unit,
    selectedRequester: FocusRequester? = null,
    slim: Boolean = false,
    extras: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    val current = selectedRequester ?: remember { FocusRequester() }
    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(shadow = TextOverArtwork)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .padding(start = 50.dp, end = 50.dp, top = if (slim) 14.dp else 26.dp, bottom = if (slim) 8.dp else 18.dp),
        ) {
            // Fixed-width slot so the menu stays in the same place whatever the logo's size.
            Box(Modifier.width(133.dp)) { LauncherBrand() }
            Spacer(Modifier.width(20.dp))
            // Coming up to the menu lands on the page you're on, not whichever name is nearest.
            Row(Modifier.focusProperties { enter = { if (it == FocusDirection.Up || it == FocusDirection.Down) current else FocusRequester.Default } }.focusGroup()) { TopPage.entries.forEach { item ->
                LauncherNavItem(
                    item.label,
                    selected = item == page,
                    modifier = if (item == page) Modifier.focusRequester(current) else Modifier,
                    badge = item == TopPage.SETTINGS && io.github.lozza.tellygrid.update.AppUpdater.availableUpdate != null,
                    onClick = { if (item != page) onOpen(item) },
                )
            } }
            Spacer(Modifier.weight(1f))
            extras()
            LauncherClock()
        }
    }
}

/** On its own so a new minute redraws the clock, not the whole page. */
@Composable
private fun LauncherClock() {
    val now by rememberCurrentMinute()
    Text(timeOfDay(now), color = LauncherPaper, fontSize = 18.sp)
}

/** Secondary tabs inside a page (e.g. All apps / Home app settings): same style as the main menu, smaller. */
@Composable
private fun LauncherTab(label: String, selected: Boolean, onClick: () -> Unit, requestInitialFocus: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    if (requestInitialFocus) LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Column(modifier = Modifier.padding(end = 28.dp).focusRequester(focusRequester).onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick).focusable()) {
        Text(label, color = if (selected || focused) LauncherPaper else LauncherMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(vertical = 6.dp))
        Box(Modifier.width(32.dp).height(2.dp).background(if (focused) LauncherFocus else if (selected) LauncherSignal else Color.Transparent))
    }
}

@Composable
private fun LauncherNavItem(label: String, selected: Boolean = false, modifier: Modifier = Modifier, focusKey: String = "menu:$label", badge: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.homeFocusKey(focusKey).padding(horizontal = 13.dp).onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick).focusable()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                // Keeps room for the bold name, so the others don't shuffle along as you move.
                Text(label, color = Color.Transparent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 7.dp).clearAndSetSemantics { })
                Text(label, color = if (selected || focused) LauncherPaper else LauncherMuted, fontSize = 12.sp, fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(vertical = 7.dp))
            }
            // A new version is waiting in Settings.
            if (badge) Box(Modifier.padding(start = 5.dp).size(7.dp).clip(CircleShape).background(LauncherPink))
        }
        Box(Modifier.width(48.dp).height(2.dp).background(if (focused) LauncherFocus else if (selected) LauncherSignal else Color.Transparent))
    }
}

@Composable
private fun LauncherBrand() {
    Image(
        painter = painterResource(R.drawable.logo_full),
        contentDescription = "TellyGrid",
        modifier = Modifier.height(20.dp),
    )
}

/** An app's picture with its name underneath, as some are hard to tell apart without it. */
@Composable
private fun AppCard(app: InstalledTvApp, onLaunch: () -> Unit, modifier: Modifier, onOptions: (() -> Unit)? = null, height: androidx.compose.ui.unit.Dp = 100.dp) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .showCardClicks(onLaunch, onOptions, null)
            .focusable(),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(height)
                .clip(RoundedCornerShape(7.dp))
                .background(LauncherPanel)
                .border(3.dp, if (focused) LauncherFocus else Color.Transparent, RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(app, height)
        }
        Text(
            app.label,
            color = if (focused) LauncherPaper else LauncherMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun AppIcon(app: InstalledTvApp, height: androidx.compose.ui.unit.Dp) {
    val picture by AppIcons.remember(app.packageName)
    picture?.let {
        Image(
            it.image,
            app.label,
            Modifier.fillMaxWidth().height(height).then(if (it.isBanner) Modifier else Modifier.padding(12.dp)),
            contentScale = if (it.isBanner) ContentScale.Crop else ContentScale.Fit,
        )
    }
}

@Composable
private fun LauncherIconButton(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.size(40.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (focused) LauncherFocus else LauncherQuiet)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = LauncherPaper.copy(alpha = if (enabled) 1f else 0.3f), modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun LauncherAction(label: String, onClick: () -> Unit, focusKey: String? = null, compact: Boolean = false, onLongClick: (() -> Unit)? = null) {
    var focused by remember { mutableStateOf(false) }
    Text(
        label,
        color = LauncherPaper,
        fontSize = if (compact) 20.sp else 10.sp,
        lineHeight = if (compact) 20.sp else 12.sp,
        fontWeight = FontWeight.Black,
        maxLines = 1,
        softWrap = false,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier
            .homeFocusKey(focusKey)
            .then(if (compact) Modifier.size(38.dp) else Modifier)
            .clip(RoundedCornerShape(4.dp))
            .background(if (focused) LauncherFocus else LauncherQuiet)
            .onFocusChanged { focused = it.isFocused }
            .showCardClicks(onClick, onLongClick, null)
            .focusable()
            .then(if (compact) Modifier.padding(top = 7.dp) else Modifier.padding(horizontal = 15.dp, vertical = 9.dp)),
    )
}

/**
 * OK opens a show; holding OK, or pressing Menu/Info, opens its options; the remote's
 * Record button (where it has one) adds or removes it from Favourites straight away.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.showCardClicks(onClick: () -> Unit, onOptions: (() -> Unit)?, onRecord: (() -> Unit)?): Modifier =
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
        when (event.key) {
            Key.MediaRecord -> (onRecord ?: onOptions)?.let { it(); true } ?: false
            Key.Menu, Key.Info -> onOptions?.let { it(); true } ?: false
            else -> false
        }
    }.dpadOkPress(onClick, onOptions).combinedClickable(onClick = onClick, onLongClick = onOptions)

@Composable
private fun RecordDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(RecordRed)
            .border(2.dp, LauncherPaper.copy(alpha = 0.9f), CircleShape),
    )
}

/** A box of choices over the page, for whatever OK was held on. */
@Composable
internal fun ActionsDialog(
    title: String,
    onDismiss: () -> Unit,
    label: String? = null,
    message: String? = null,
    buttons: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .widthIn(min = 520.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LauncherPanel)
                .border(1.dp, LauncherQuiet, RoundedCornerShape(8.dp))
                .padding(28.dp),
        ) {
            label?.let {
                Text(it.uppercase(), color = LauncherMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, maxLines = 1)
                Spacer(Modifier.height(6.dp))
            }
            Text(title, color = LauncherPaper, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 640.dp))
            message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = LauncherMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), content = buttons)
        }
    }
}

/** Virgin/Sky-style options for one show: watch it now, or save it to Favourites. */
@Composable
private fun FavouriteActionsDialog(
    action: FavouriteAction,
    isFavourite: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    ActionsDialog(
        title = action.show.title,
        onDismiss = onDismiss,
        label = action.show.subtitle,
        message = if (isFavourite) "It's on your Watchlist." else "Add it to your Watchlist to find it again from the top menu.",
    ) {
        DialogButton(if (isFavourite) "REMOVE FROM WATCHLIST" else "ADD TO WATCHLIST", recordDot = !isFavourite, initialFocus = true) {
            onToggle()
            onDismiss()
        }
        DialogButton("WATCH NOW") {
            onDismiss()
            action.onWatch()
        }
        DialogButton("CANCEL", onClick = onDismiss)
    }
}

@Composable
internal fun DialogButton(label: String, recordDot: Boolean = false, initialFocus: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    if (initialFocus) LaunchedEffect(Unit) { delay(50); runCatching { requester.requestFocus() } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (focused) LauncherFocus else LauncherQuiet)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            // The OK held to open this box keeps repeating; only a fresh press may click.
            .dpadOkPress(onClick, onLongClick = {})
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 15.dp, vertical = 10.dp),
    ) {
        if (recordDot) {
            RecordDot(Modifier.size(12.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = LauncherPaper, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ReminderCard(reminder: GuideReminder, time: String, onClick: () -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier.fillMaxWidth().height(84.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) LauncherFocus else LauncherQuiet)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(reminder.programmeTitle.ifBlank { "Programme" }, color = LauncherPaper, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(listOf(time, reminder.channelName).filter(String::isNotBlank).joinToString("  ·  "), color = if (focused) LauncherPaper else LauncherMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The Favourites tab: reminders that are still to come, then every saved show, newest first. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherFavouritesScreen(
    favourites: List<FavouriteShow>,
    guideChannels: List<GuideChannel>,
    installedApps: List<InstalledTvApp>,
    status: String?,
    onOpenFavourite: (FavouriteShow) -> Unit,
    onRemoveFavourite: (FavouriteShow) -> Unit,
    reminders: Set<GuideReminder>,
    onCancelReminder: (GuideReminder) -> Unit,
    onShowInGuide: (GuideReminder) -> Unit,
    onOpenPage: (TopPage) -> Unit,
) {
    val now by rememberCurrentMinute()
    val upcoming = remember(reminders, now) {
        reminders.filter { it.startsAtEpochMillis > now.toEpochMilli() }.sortedBy { it.startsAtEpochMillis }
    }
    var openReminder by remember { mutableStateOf<GuideReminder?>(null) }
    openReminder?.let { reminder ->
        ActionsDialog(
            title = reminder.programmeTitle.ifBlank { "Reminder" },
            onDismiss = { openReminder = null },
            label = reminder.channelName,
            message = "${dayAndTime(Instant.ofEpochMilli(reminder.startsAtEpochMillis), now)}. You'll get a message on screen just before it starts.",
        ) {
            DialogButton("SHOW IN GUIDE", initialFocus = true) { openReminder = null; onShowInGuide(reminder) }
            DialogButton("CANCEL REMINDER") { openReminder = null; onCancelReminder(reminder) }
            DialogButton("BACK") { openReminder = null }
        }
    }
    val appsByPackage = remember(installedApps) { installedApps.associateBy { it.packageName } }
    var favouriteAction by remember { mutableStateOf<FavouriteAction?>(null) }
    favouriteAction?.let { action ->
        FavouriteActionsDialog(
            action = action,
            isFavourite = favourites.any { it.key == action.show.key },
            onToggle = { onRemoveFavourite(action.show) },
            onDismiss = { favouriteAction = null },
        )
    }
    val firstCard = remember { FocusRequester() }
    val nothingSaved = favourites.isEmpty() && upcoming.isEmpty()
    val menu = remember { FocusRequester() }
    LaunchedEffect(nothingSaved) { (if (nothingSaved) menu else firstCard).requestWhenReady() }
    Column(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(LauncherInk, Color(0xFF21162E))))) {
        TopMenu(TopPage.FAVOURITES, onOpenPage, selectedRequester = menu)
        Column(Modifier.weight(1f).padding(horizontal = 50.dp)) {
            if (nothingSaved) {
                Column(Modifier.padding(top = 40.dp).fillMaxWidth(0.7f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RecordDot()
                        Spacer(Modifier.width(10.dp))
                        Text("Nothing saved yet", color = LauncherPaper, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Spotted something you want to watch? Press the red button on it in the Guide, or hold OK on it on Home. " +
                            "You'll find it here, along with any reminders you set.",
                        color = LauncherMuted, fontSize = 14.sp, lineHeight = 20.sp,
                    )
                }
            } else {
                CompositionLocalProvider(LocalBringIntoViewSpec provides GridBringIntoView) { LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 60.dp),
                ) {
                    if (upcoming.isNotEmpty()) {
                        item(key = "reminders", span = { GridItemSpan(maxLineSpan) }) { SectionHeading("REMINDERS") }
                        gridItemsIndexed(upcoming, key = { _, it -> "${it.channelId}|${it.programmeId}|${it.startsAtEpochMillis}" }) { index, reminder ->
                            ReminderCard(
                                reminder,
                                dayAndTime(Instant.ofEpochMilli(reminder.startsAtEpochMillis), now),
                                onClick = { openReminder = reminder },
                                modifier = if (index == 0) Modifier.focusRequester(firstCard) else Modifier,
                            )
                        }
                    }
                    if (favourites.isNotEmpty()) item(key = "favourites", span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeading("SHOWS", "Hold OK on any show on Home or in the Guide to add it here")
                    }
                    gridItemsIndexed(favourites, key = { _, show -> show.key }) { index, show ->
                        val airing = remember(show, guideChannels, now) { show.nextAiring(guideChannels, now) }
                        val app = show.packageName?.let(appsByPackage::get)
                        val badge = when (show.source) {
                            FavouriteSource.APP -> app?.label ?: show.subtitle ?: "APP"
                            FavouriteSource.BBC_IPLAYER -> "BBC iPlayer"
                            FavouriteSource.GUIDE -> airing?.channel?.name ?: show.channelName ?: "TV GUIDE"
                        }
                        val caption = when (show.source) {
                            FavouriteSource.APP -> if (app == null) "App not installed" else "Open in ${app.label}"
                            FavouriteSource.BBC_IPLAYER -> "Watch on BBC iPlayer"
                            FavouriteSource.GUIDE -> when {
                                airing == null -> "Not in the guide right now"
                                airing.onNow -> "On now until ${timeOfDay(airing.programme.endsAt)}"
                                else -> "Next: ${dayAndTime(airing.programme.startsAt, now)}"
                            }
                        }
                        RecommendationCard(
                            title = show.title,
                            caption = caption,
                            artworkUri = show.artworkUri ?: airing?.programme?.imageUri,
                            appLabel = badge,
                            onClick = { onOpenFavourite(show) },
                            favourite = true,
                            onOptions = { favouriteAction = FavouriteAction(show) { onOpenFavourite(show) } },
                            modifier = Modifier.fillMaxWidth().then(if (index == 0 && upcoming.isEmpty()) Modifier.focusRequester(firstCard) else Modifier),
                            liveBadge = airing?.onNow == true,
                            captionColor = if (airing?.onNow == true) LauncherPaper else LauncherMuted,
                        )
                    }
                } }
            }
            if (!status.isNullOrBlank()) {
                Text(status, color = LauncherMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 14.dp))
            }
        }
    }
}

private fun timeOfDay(instant: Instant): String =
    DateTimeFormatter.ofPattern("HH:mm").withZone(java.time.ZoneId.systemDefault()).format(instant)

private fun dayAndTime(instant: Instant, now: Instant): String {
    val zone = java.time.ZoneId.systemDefault()
    val day = instant.atZone(zone).toLocalDate()
    val today = now.atZone(zone).toLocalDate()
    val dayLabel = when (day) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> DateTimeFormatter.ofPattern("EEE d MMM").withZone(zone).format(instant)
    }
    return "$dayLabel ${timeOfDay(instant)}"
}
