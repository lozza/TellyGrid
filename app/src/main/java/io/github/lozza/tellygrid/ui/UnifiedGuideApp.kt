package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import io.github.lozza.tellygrid.data.BbcIplayerEpisode
import io.github.lozza.tellygrid.data.FavouriteShow
import io.github.lozza.tellygrid.data.FavouriteSource
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.TvPublishedProgramme
import io.github.lozza.tellygrid.data.asFavourite
import io.github.lozza.tellygrid.data.favouriteKeyForBbc
import io.github.lozza.tellygrid.data.nextAiring
import io.github.lozza.tellygrid.data.GuideFilter
import io.github.lozza.tellygrid.data.HomeStyle
import io.github.lozza.tellygrid.data.GuideDensity
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.GuideReminder
import io.github.lozza.tellygrid.data.GuidePosition
import io.github.lozza.tellygrid.data.canWatch
import io.github.lozza.tellygrid.data.halfHourOf
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.ProviderApp
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.forGuideSettings
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.data.opensDetailsAt
import io.github.lozza.tellygrid.data.freeviewNumber
import io.github.lozza.tellygrid.data.sameProgramme
import io.github.lozza.tellygrid.data.TvRegion
import io.github.lozza.tellygrid.data.tunerChannelsFrom
import io.github.lozza.tellygrid.data.searchResultTimelineStart
import io.github.lozza.tellygrid.playback.ButtonDestination
import io.github.lozza.tellygrid.playback.InstalledTvApp
import io.github.lozza.tellygrid.playback.LaunchResult
import io.github.lozza.tellygrid.playback.OverAppsGuide
import io.github.lozza.tellygrid.playback.NativeTvChannel
import io.github.lozza.tellygrid.playback.Tuner
import io.github.lozza.tellygrid.playback.TvApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One press of a mapped remote button; [sequence] makes repeat presses of the same button count. */
data class RemoteNavigation(
    val sequence: Int,
    /** The page to go to, or null for a channel. */
    val destination: ButtonDestination?,
    val channelId: String? = null,
    val programmeId: String? = null,
)

private fun InstalledTvApp.isFreeviewWrapper(): Boolean {
    val searchable = "$label $packageName".lowercase()
    return searchable.contains("freeview") || packageName == "uk.co.freeview.uktv"
}

/** The app that opens each service on this TV, for the ones it has. */
internal fun linkedProviderApps(apps: TvApps, selections: Map<ProviderId, String>): Map<ProviderId, InstalledTvApp> =
    ProviderRegistry.all.mapNotNull { provider ->
        val selectedApp = selections[provider.id]?.let { packageName -> apps.installed.firstOrNull { it.packageName == packageName } }
        // A stale selection can point NOW at the Freeview Play wrapper.
        // Keep provider identity and artwork aligned with the actual app.
        val app = selectedApp
            ?.takeUnless { provider.id == ProviderId.NOW && it.isFreeviewWrapper() }
            ?: apps.suggested[provider.id].orEmpty()
                .firstOrNull { provider.id != ProviderId.NOW || !it.isFreeviewWrapper() }
        app?.let { provider.id to it }
    }.toMap()

@Composable
fun UnifiedGuideApp(
    allChannels: List<GuideChannel>,
    /** Only when something needs saying. */
    guideStatus: String?,
    guideRefreshing: Boolean,
    onRefreshGuide: () -> Unit,
    onHandoff: (PlaybackTarget.ProviderHandoff) -> LaunchResult,
    onLaunchInstalledApp: (InstalledTvApp) -> LaunchResult,
    onLaunchPublishedProgramme: (io.github.lozza.tellygrid.data.TvPublishedProgramme) -> LaunchResult,
    publishedRecommendations: io.github.lozza.tellygrid.data.TvPublishedRecommendations,
    bbcIplayerEpisodes: List<io.github.lozza.tellygrid.data.BbcIplayerEpisode>,
    onLaunchBbcIplayerEpisode: (io.github.lozza.tellygrid.data.BbcIplayerEpisode) -> LaunchResult,
    tvListingsAllowed: Boolean,
    onRequestTvListingsPermission: () -> Unit,
    onHomeStyleChanged: (HomeStyle) -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenAppInfo: (InstalledTvApp) -> Unit,
    onLeave: () -> Unit,
    /** Whether TellyGrid is switched on in Android's Accessibility settings, for the remote. */
    remoteAllowed: Boolean,
    homeOpensTellyGrid: Boolean,
    onHomeOpensTellyGrid: (Boolean) -> Unit,
    onAllowRemote: () -> Unit,
    onOpenAndroidSettings: () -> Boolean,
    launcherAppOrder: List<String>,
    onLauncherAppOrderChanged: (List<String>) -> Unit,
    hiddenWatchNextPackages: Set<String>,
    onToggleWatchNextApp: (String) -> Unit,
    onResolveNativeChannel: (Int) -> NativeTvChannel?,
    tuner: Tuner,
    onAppUsed: (packageName: String, used: Boolean) -> Unit,
    /** "What you watch on", opened from Settings. */
    watchingSetup: @Composable (onOpenPage: (TopPage) -> Unit, onBack: () -> Unit) -> Unit,
    onNativeChannelFallback: (NativeTvChannel) -> LaunchResult,
    providers: List<ProviderApp>,
    apps: TvApps,
    selections: Map<ProviderId, String>,
    guideSettings: GuideSettings,
    onProviderSelected: (ProviderId, String?) -> Unit,
    onProviderEnabledChanged: (ProviderId) -> Unit,
    onGuideFilterChanged: (GuideFilter) -> Unit,
    onGuideProviderFilterChanged: (ProviderId?) -> Unit,
    onClearGuideFilters: () -> Unit,
    onGuideSearchResult: (String, String, Long) -> Unit,
    guidePosition: GuidePosition,
    onGuideMoved: (String?, String?, Long) -> Unit,
    onShowAllChannelsChanged: (Boolean) -> Unit,
    onSearched: (String) -> Unit,
    onClearSearches: () -> Unit,
    onFavouriteChanged: (String) -> Unit,
    onFavouriteShowChanged: (FavouriteShow) -> Unit,
    notificationsAllowed: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onReminderChanged: (GuideReminder) -> Unit,
    onChannelVisibilityChanged: (String) -> Unit,
    onChannelOrderChanged: (List<String>) -> Unit,
    onResetChannelOrder: () -> Unit,
    onGuideDensityChanged: (GuideDensity) -> Unit,
    onRestoreHiddenChannels: () -> Unit,
    onRegionChanged: (TvRegion) -> Unit,
    homePresses: Int = 0,
    remoteNavigation: RemoteNavigation? = null,
) {
    val installedApps = apps.installed
    val suggestedApps = apps.suggested
    var nativeChannel by remember { mutableStateOf<NativeTvChannel?>(null) }
    var nativeGuideChannelId by remember { mutableStateOf<String?>(null) }
    val now by rememberCurrentMinute()
    var answeredReminders by remember { mutableStateOf(emptySet<GuideReminder>()) }
    // From Home's Movies, Sport and Kids tiles. Only lasts for that visit to the guide.
    var browseFilter by remember { mutableStateOf<GuideFilter?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf(TopPage.HOME) }
    // Search and Settings can be opened from anywhere, and Back returns there.
    var cameFrom by rememberSaveable { mutableStateOf(TopPage.HOME) }
    // Where a show was looked up from, so Back from the guide returns there.
    var guideFrom by rememberSaveable { mutableStateOf<TopPage?>(null) }
    var searchVisit by rememberSaveable { mutableStateOf(0) }
    var showingFilter by remember { mutableStateOf(false) }
    val favouriteKeys = remember(guideSettings.favouriteShows) { guideSettings.favouriteShows.map { it.key }.toSet() }
    var details by remember { mutableStateOf<Pair<GuideChannel, io.github.lozza.tellygrid.data.Programme>?>(null) }
    val saveableStateHolder = rememberSaveableStateHolder()
    val homeFocus = remember { HomeFocus() }
    // A new visit number starts Home afresh at the top, for the remote's Home button.
    var homeVisit by remember { mutableStateOf(0) }
    val context = LocalContext.current
    /** Shown over whichever page is open. Home's own status line is easy to miss. */
    fun showProblem(message: String) {
        status = message
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
    fun report(result: LaunchResult) {
        when (result) {
            is LaunchResult.Opened -> status = null
            is LaunchResult.Failed -> showProblem(result.message)
        }
    }
    // The remote's Home button while TellyGrid is already open returns to the Home tab,
    // closing whatever screen is on top, like a normal TV launcher.
    // Bumped to start Settings afresh (its own sub-pages closed) when a remote button opens it.
    var settingsSession by rememberSaveable { mutableStateOf(0) }
    var startWithWatching by remember { mutableStateOf(false) }
    fun open(next: TopPage) {
        startWithWatching = false
        if (next == TopPage.SETTINGS) settingsSession++
        guideFrom = null
        if (next == TopPage.SEARCH) {
            saveableStateHolder.removeState("search$searchVisit")
            searchVisit++
        }
        if (page != TopPage.SEARCH && page != TopPage.SETTINGS) cameFrom = page
        details = null
        showingFilter = false
        status = null
        page = next
    }
    fun openWatchingSetup() {
        open(TopPage.SETTINGS)
        startWithWatching = true
    }
    fun closeEverything() {
        nativeChannel = null
        open(TopPage.HOME)
        browseFilter = null
        homeFocus.reset()
        saveableStateHolder.removeState("home$homeVisit")
        homeVisit++
    }
    LaunchedEffect(homePresses) {
        if (homePresses == 0) return@LaunchedEffect
        closeEverything()
    }
    // A remote button mapped in Settings > Remote buttons jumps straight to its page.
    LaunchedEffect(remoteNavigation) {
        val destination = remoteNavigation?.destination ?: return@LaunchedEffect
        closeEverything()
        open(
            when (destination) {
                ButtonDestination.HOME -> TopPage.HOME
                ButtonDestination.APPS -> TopPage.APPS
                ButtonDestination.FAVOURITES -> TopPage.FAVOURITES
                ButtonDestination.GUIDE -> TopPage.GUIDE
                ButtonDestination.SEARCH -> TopPage.SEARCH
                ButtonDestination.SETTINGS -> TopPage.SETTINGS
                ButtonDestination.SMALL_GUIDE -> TopPage.GUIDE
            },
        )
    }
    LaunchedEffect(page) { if (page != TopPage.GUIDE) browseFilter = null }
    val visibleSettings = remember(guideSettings, browseFilter) {
        browseFilter?.let { guideSettings.copy(filter = it, providerFilter = null) } ?: guideSettings
    }
    fun clearFilters() {
        browseFilter = null
        onClearGuideFilters()
    }
    val channels = remember(allChannels, guideSettings.region) { guideSettings.region.applyTo(allChannels) }
    val linkedProviderApps = remember(apps, selections) { linkedProviderApps(apps, selections) }
    // What was unticked under "What you watch on" is treated as if it wasn't there, except on Apps.
    val unused = guideSettings.unusedPackages
    val usedProviderApps = remember(linkedProviderApps, unused) { linkedProviderApps.filterValues { it.packageName !in unused } }
    val usedApps = remember(installedApps, unused) { installedApps.filter { it.packageName !in unused } }
    val tunedNumbers = if (guideSettings.usesAerial) tuner.numbers else emptySet()
    fun resolveNativeChannel(number: Int): NativeTvChannel? = if (guideSettings.usesAerial) onResolveNativeChannel(number) else null
    // Choosing a channel only to be told the app isn't installed is no use to anyone, so those are
    // left out unless asked for. Nothing is left out until the TV has said what is installed.
    val watchable = remember(channels, usedProviderApps, tunedNumbers, apps.loaded, tuner.checked, guideSettings.showAllChannels) {
        if (guideSettings.showAllChannels || !apps.loaded || !tuner.checked) channels
        else channels.filter { it.canWatch(usedProviderApps.keys, tunedNumbers) }
    }
    val shownOnHome = remember(watchable, guideSettings) {
        watchable.forGuideSettings(guideSettings.copy(filter = GuideFilter.ALL, providerFilter = null))
    }
    // TiviMate's published channels join the Guide (not Home's live shelves).
    val guideChannels = remember(channels, publishedRecommendations, installedApps) {
        // Wait for the main channels, or the guide would open on TiviMate and forget its place.
        if (channels.isEmpty()) return@remember emptyList()
        val tiviMateInstalled = installedApps.any { it.packageName in io.github.lozza.tellygrid.data.TiviMate.packageNames }
        channels + io.github.lozza.tellygrid.data.TiviMate.guideChannels(publishedRecommendations, tiviMateInstalled)
    }
    val watchableGuideChannels = remember(guideChannels, watchable) {
        if (watchable.size == channels.size) guideChannels else watchable + guideChannels.drop(channels.size)
    }
    LaunchedEffect(shownOnHome) { OverAppsGuide.channels = shownOnHome }
    // An app OK was held on, on Home or Apps, and the one being moved along the row.
    var appOptions by remember { mutableStateOf<InstalledTvApp?>(null) }
    var movingApp by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(page) { if (page != TopPage.APPS) movingApp = null }
    fun changeAppOrder(order: List<String>) {
        // Putting an app on Home means it's in use after all.
        order.filter { it in unused && it !in launcherAppOrder }.forEach { onAppUsed(it, true) }
        onLauncherAppOrderChanged(order)
    }
    fun homeApps() = homeAppsFor(usedApps, launcherAppOrder).map { it.packageName }
    fun launchProviderTarget(target: PlaybackTarget.ProviderHandoff): LaunchResult {
        val handoff = onHandoff(target)
        if (handoff is LaunchResult.Failed) {
            // A provider can expose a guide channel without exposing a deep link
            // on this particular TV build. Keep every launcher shelf actionable by
            // falling back to the mapped installed TV app instead of silently doing
            // nothing (notably U and discovery+).
            linkedProviderApps[target.provider.id]?.let { app ->
                val appResult = onLaunchInstalledApp(app)
                if (appResult is LaunchResult.Opened) return appResult
            }
        }
        return handoff
    }

    fun launch(channel: GuideChannel, programme: io.github.lozza.tellygrid.data.Programme) {
        when (val target = channel.playback) {
            is PlaybackTarget.ProviderHandoff -> {
                val programmeTarget = target.copy(
                    contentUri = programme.contentUri,
                    programmeIntent = programme.programmeIntent,
                )
                val freeviewWrapperPackage = when (target.provider.id) {
                    ProviderId.BBC_IPLAYER -> "uk.co.freeview.bbc"
                    ProviderId.ITVX -> "uk.co.freeview.itv"
                    else -> null
                }
                val selectedPackage = selections[target.provider.id]
                    ?.takeUnless { target.provider.id == ProviderId.NOW &&
                        installedApps.firstOrNull { app -> app.packageName == it }?.isFreeviewWrapper() == true }
                val usesFreeviewWrapper = freeviewWrapperPackage != null &&
                    if (selectedPackage != null) {
                        selectedPackage == freeviewWrapperPackage
                    } else {
                        suggestedApps[target.provider.id].orEmpty()
                            .any { it.packageName == freeviewWrapperPackage }
                    }
                val prefersRetailBroadcasterApp = freeviewWrapperPackage != null && !usesFreeviewWrapper &&
                    (target.provider.id in usedProviderApps || target.provider.id !in linkedProviderApps)

                if (prefersRetailBroadcasterApp && programme.contentUri == null) {
                    OverAppsGuide.opened(channel.id)
                    report(launchProviderTarget(programmeTarget))
                    return
                }
                val resolved = if (programme.contentUri == null) {
                    target.terrestrialLcn?.let(::resolveNativeChannel)
                } else {
                    null
                }
                if (resolved != null) {
                    nativeChannel = resolved
                    nativeGuideChannelId = channel.id
                    return
                }
                if (target.provider.id == ProviderId.FREEVIEW) {
                    showProblem("Your TV couldn't find ${channel.name}. Retuning it might help.")
                    return
                }
                OverAppsGuide.opened(channel.id)
                report(launchProviderTarget(programmeTarget))
            }
            is PlaybackTarget.PublishedChannel -> report(onLaunchPublishedProgramme(target.programme))
            is PlaybackTarget.Unavailable -> showProblem(target.reason)
        }
    }

    /** Channel up or down on the tuner, passing over channels this TV doesn't receive. */
    fun changeNativeChannel(step: Int) {
        val current = channels.firstOrNull { it.id == nativeGuideChannelId } ?: return
        val shown = channels.filter { it.id == current.id || it.id !in guideSettings.hiddenChannelIds }
        for (next in tunerChannelsFrom(shown, current, step)) {
            val resolved = next.freeviewNumber?.let(::resolveNativeChannel) ?: continue
            nativeChannel = resolved
            nativeGuideChannelId = next.id
            return
        }
    }

    // A channel picked from the small guide over another app.
    LaunchedEffect(remoteNavigation) {
        val channel = channels.firstOrNull { it.id == remoteNavigation?.channelId } ?: return@LaunchedEffect
        closeEverything()
        val now = java.time.Instant.now()
        val programme = channel.programmes.firstOrNull { it.id == remoteNavigation?.programmeId } ?: channel.programmes.firstOrNull { it.isOnAt(now) }
            ?: io.github.lozza.tellygrid.data.listingsUnavailable(channel.id, channel.providerLabel, now)
        if (programme.opensDetailsAt(now)) details = channel to programme else launch(channel, programme)
    }

    val tunerChannels = remember(channels, tunedNumbers, guideSettings.hiddenChannelIds) {
        channels.filter { it.id !in guideSettings.hiddenChannelIds && it.freeviewNumber in tunedNumbers }.sortedBy { it.freeviewNumber }
    }

    fun watchNativeChannel(channel: GuideChannel) {
        val resolved = channel.freeviewNumber?.let(::resolveNativeChannel)
            ?: return showProblem("${channel.name} wouldn't open")
        nativeChannel = resolved
        nativeGuideChannelId = channel.id
    }

    fun closeDetails() {
        details = null
    }

    /** Opens a saved favourite the same way as the card it was saved from. */
    fun openFavourite(show: FavouriteShow) {
        when (show.source) {
            FavouriteSource.APP -> {
                // Prefer the app's current row for this show, as its link may have been refreshed.
                val current = (publishedRecommendations.watchNext + publishedRecommendations.preview)
                    .firstOrNull { it.asFavourite("").key == show.key }
                val programme = current ?: TvPublishedProgramme(
                    title = show.title,
                    packageName = show.packageName ?: return,
                    intentUri = show.intentUri ?: return,
                    artworkUri = show.artworkUri,
                )
                report(onLaunchPublishedProgramme(programme))
            }
            FavouriteSource.BBC_IPLAYER -> {
                val episode = bbcIplayerEpisodes.firstOrNull { favouriteKeyForBbc(it.title) == show.key }
                    ?: BbcIplayerEpisode(
                        id = show.bbcEpisodeId ?: return,
                        title = show.title,
                        subtitle = null,
                        artworkUri = show.artworkUri,
                    )
                report(onLaunchBbcIplayerEpisode(episode))
            }
            FavouriteSource.GUIDE -> {
                val airing = show.nextAiring(channels, java.time.Instant.now())
                when {
                    airing == null -> showProblem("${show.title} isn't in the TV guide right now")
                    airing.onNow || airing.programme.contentUri != null || airing.programme.programmeIntent != null ->
                        launch(airing.channel, airing.programme)
                    else -> {
                        // Not on yet: show when it's on, with the option to set a reminder.
                        details = airing.channel to airing.programme
                    }
                }
            }
        }
    }

    // Home live cards open the channel exactly as the guide does (TV tuner for Freeview
    // channels, the app's channel link otherwise), not just the provider app's home screen.
    fun launchFromHome(channel: GuideChannel, programme: Programme) {
        if (programme.opensDetailsAt(java.time.Instant.now())) details = channel to programme
        else launch(channel, programme)
    }

    MaterialTheme(
        typography = TellyGridTypography,
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = Violet,
            background = Color(0xFF21162E),
            surface = Color(0xFF2C1D3A),
            onBackground = Color.White,
            onSurface = Color.White,
        ),
    ) { ClearHighlights {
        // Back from a page returns to where it was opened from, and in the end to Home, rather than
        // leaving the launcher. Screens opened on top register their own handlers later, so they win.
        BackHandler(enabled = page != TopPage.HOME) {
            page = when (page) {
                TopPage.SEARCH, TopPage.SETTINGS -> cameFrom
                TopPage.GUIDE -> guideFrom ?: TopPage.HOME
                else -> TopPage.HOME
            }
            guideFrom = null
            status = null
        }
        // The player comes first: it covers whichever page started it, and Back returns to it.
        if (nativeChannel != null) {
            val channel = nativeChannel!!
            BackHandler {
                nativeChannel = null
                // The Guide comes back on whatever was being watched, if that has changed.
                val watched = nativeGuideChannelId
                if (page == TopPage.GUIDE && browseFilter == null && details == null && watched != null && watched != guidePosition.channelId) {
                    guidePosition.firstRow = null
                    onGuideMoved(watched, null, halfHourOf(java.time.Instant.now()).toEpochMilli())
                }
            }
            NativeTvPlayerScreen(
                channel = channel,
                guideChannel = channels.firstOrNull { it.id == nativeGuideChannelId },
                tunerChannels = tunerChannels,
                reminders = guideSettings.reminders,
                favouriteShowKeys = favouriteKeys,
                onChangeChannel = { changeNativeChannel(it) },
                onWatchChannel = { watchNativeChannel(it) },
                onToggleReminder = { chosen, programme -> onReminderChanged(GuideReminder.forProgramme(chosen, programme)) },
                onToggleFavouriteShow = { chosen, programme -> onFavouriteShowChanged(programme.asFavourite(chosen)) },
                onTuneFailed = {
                    nativeChannel = null
                    report(onNativeChannelFallback(channel))
                },
            )
        } else if (details != null) {
            val (channel, programme) = details!!
            ProgrammeDetailsScreen(
                channel = channel,
                programme = programme,
                isFavourite = channel.id in guideSettings.favouriteChannelIds,
                isFavouriteShow = programme.asFavourite(channel).key in favouriteKeys,
                onToggleFavouriteShow = { onFavouriteShowChanged(programme.asFavourite(channel)) },
                hasReminder = guideSettings.reminders.any {
                    it.sameProgramme(GuideReminder.forProgramme(channel, programme))
                },
                now = now,
                canRemind = programme.startsAt.isAfter(java.time.Instant.now()),
                notificationsAllowed = notificationsAllowed,
                onWatch = {
                    closeDetails()
                    launch(channel, programme)
                },
                onToggleFavourite = { onFavouriteChanged(channel.id) },
                onRequestNotificationPermission = onRequestNotificationPermission,
                onToggleReminder = { onReminderChanged(GuideReminder.forProgramme(channel, programme)) },
                onHideChannel = {
                    closeDetails()
                    onChannelVisibilityChanged(channel.id)
                },
                onBack = ::closeDetails,
            )
        } else when (page) {
            TopPage.HOME -> key(homeVisit) { saveableStateHolder.SaveableStateProvider("home$homeVisit") {
                LauncherHomeScreen(
                    style = guideSettings.homeStyle,
                    focus = homeFocus,
                    onBrowse = { filter ->
                        open(TopPage.GUIDE)
                        browseFilter = filter.takeUnless { it == GuideFilter.ALL }
                    },
                    status = status ?: guideStatus,
                    guideChannels = shownOnHome,
                    channelsLoading = channels.isEmpty(),
                    favouriteChannelIds = guideSettings.favouriteChannelIds,
                    nothingToWatch = channels.isNotEmpty() && watchable.isEmpty() && usedApps.none(::isHomeStreamingApp),
                    onSetUpWatching = ::openWatchingSetup,
                    linkedProviderApps = usedProviderApps,
                    installedApps = usedApps,
                    publishedRecommendations = publishedRecommendations,
                    tvListingsAllowed = tvListingsAllowed,
                    onRequestTvListingsPermission = onRequestTvListingsPermission,
                    onOpenPage = ::open,
                    onLeave = onLeave,
                    onWatchProgramme = { channel, programme -> launchFromHome(channel, programme) },
                    onLaunchApp = { app -> report(onLaunchInstalledApp(app)) },
                    onOpenPublishedProgramme = { programme -> report(onLaunchPublishedProgramme(programme)) },
                    bbcIplayerEpisodes = if (usedApps.any { it.packageName in ProviderRegistry.bbc.packageCandidates }) bbcIplayerEpisodes else emptyList(),
                    onOpenBbcIplayerEpisode = { episode -> report(onLaunchBbcIplayerEpisode(episode)) },
                    launcherAppOrder = launcherAppOrder,
                    hiddenWatchNextPackages = hiddenWatchNextPackages,
                    favouriteKeys = favouriteKeys,
                    onToggleFavourite = onFavouriteShowChanged,
                    onAppOptions = { appOptions = it },
                )
            } }
            TopPage.APPS -> LauncherAppsScreen(
                installedApps = installedApps,
                unusedPackages = unused,
                appOrder = launcherAppOrder,
                onAppOrderChanged = ::changeAppOrder,
                moving = movingApp,
                onMovingChanged = { movingApp = it },
                onLaunchApp = { app -> report(onLaunchInstalledApp(app)) },
                onAppOptions = { appOptions = it },
                onOpenPage = ::open,
            )
            TopPage.FAVOURITES -> LauncherFavouritesScreen(
                favourites = guideSettings.favouriteShows,
                guideChannels = channels,
                installedApps = installedApps,
                status = status,
                onOpenFavourite = { openFavourite(it) },
                onRemoveFavourite = onFavouriteShowChanged,
                reminders = guideSettings.reminders,
                onReminder = onReminderChanged,
                onShowInGuide = { reminder ->
                    onGuideSearchResult(reminder.channelId, reminder.programmeId, halfHourOf(java.time.Instant.ofEpochMilli(reminder.startsAtEpochMillis)).toEpochMilli())
                    open(TopPage.GUIDE)
                    guideFrom = TopPage.FAVOURITES
                },
                onOpenPage = ::open,
            )
            TopPage.SEARCH -> {
                val searchable = remember(watchableGuideChannels, guideSettings) {
                    watchableGuideChannels.forGuideSettings(guideSettings.copy(filter = GuideFilter.ALL, providerFilter = null))
                }
                saveableStateHolder.SaveableStateProvider("search$searchVisit") { GuideSearchScreen(
                    channels = searchable,
                    recentSearches = guideSettings.recentSearches,
                    onSearched = onSearched,
                    onClearSearches = onClearSearches,
                    onResultSelected = { channel, programme ->
                        onGuideSearchResult(channel.id, programme.id, searchResultTimelineStart(programme))
                        open(TopPage.GUIDE)
                        guideFrom = TopPage.SEARCH
                    },
                    onOpenPage = ::open,
                ) }
            }
            TopPage.SETTINGS -> key(settingsSession) { SettingsScreen(
                providers = providers,
                installedApps = installedApps,
                suggestedApps = suggestedApps,
                selections = selections,
                channels = guideChannels,
                openableChannels = remember(watchableGuideChannels) { watchableGuideChannels.map { it.id }.toSet() },
                guideSettings = guideSettings,
                appsInUse = remember(apps, linkedProviderApps, unused) { watchingApps(apps, linkedProviderApps).count { it.packageName !in unused } },
                onSelect = onProviderSelected,
                onProviderEnabledChanged = onProviderEnabledChanged,
                onHomeStyleChanged = {
                    onHomeStyleChanged(it)
                    // A different Home has different things to come back to.
                    homeFocus.reset()
                    saveableStateHolder.removeState("home$homeVisit")
                },
                onGuideDensityChanged = onGuideDensityChanged,
                onShowAllChannelsChanged = onShowAllChannelsChanged,
                onToggleHidden = onChannelVisibilityChanged,
                onOrderChanged = onChannelOrderChanged,
                onResetOrder = onResetChannelOrder,
                onRestoreHiddenChannels = onRestoreHiddenChannels,
                onRegionChanged = onRegionChanged,
                refreshing = guideRefreshing,
                onRefresh = onRefreshGuide,
                startWithWatching = startWithWatching,
                watchingSetup = { onBack -> watchingSetup(::open, onBack) },
                remoteAllowed = remoteAllowed,
                homeOpensTellyGrid = homeOpensTellyGrid,
                onHomeOpensTellyGrid = onHomeOpensTellyGrid,
                onAllowRemote = onAllowRemote,
                onOpenHomeSettings = onOpenHomeSettings,
                onOpenAndroidSettings = {
                    if (!onOpenAndroidSettings()) showProblem("Your TV wouldn't open its settings from here. Try the Settings button on your remote.")
                },
                onOpenPage = ::open,
            ) }
            TopPage.GUIDE -> {
                val visibleChannels = remember(watchableGuideChannels, visibleSettings) { watchableGuideChannels.forGuideSettings(visibleSettings) }
                GuideScreen(
                    channels = visibleChannels,
                    loading = channels.isEmpty(),
                    nothingToWatch = watchableGuideChannels.isEmpty(),
                    status = guideStatus,
                    settings = visibleSettings,
                    onOpenPage = ::open,
                    favouriteShowKeys = favouriteKeys,
                    onToggleFavouriteShow = { channel, programme -> onFavouriteShowChanged(programme.asFavourite(channel)) },
                    onToggleReminder = { channel, programme -> onReminderChanged(GuideReminder.forProgramme(channel, programme)) },
                    onToggleFavouriteChannel = { onFavouriteChanged(it.id) },
                    onHideChannel = { onChannelVisibilityChanged(it.id) },
                    onOpenFilter = { showingFilter = true },
                    onClearFilters = { if (watchableGuideChannels.isEmpty()) openWatchingSetup() else clearFilters() },
                    // A look at Sport or Movies shouldn't move the guide's own remembered place.
                    position = remember(browseFilter) { if (browseFilter == null) guidePosition else GuidePosition() },
                    onMoved = { channelId, programmeId, windowStart ->
                        if (browseFilter == null) onGuideMoved(channelId, programmeId, windowStart)
                    },
                    onProgrammeSelected = { channel, programme ->
                        if (programme.opensDetailsAt(java.time.Instant.now())) details = channel to programme
                        else launch(channel, programme)
                    },
                    onProgrammeDetails = { channel, programme -> details = channel to programme },
                )
                if (showingFilter) {
                    // Only what there is something to see for.
                    val everything = remember(watchableGuideChannels, guideSettings) {
                        watchableGuideChannels.forGuideSettings(guideSettings.copy(filter = GuideFilter.ALL, providerFilter = null))
                    }
                    val filters = remember(everything, visibleSettings) {
                        GuideFilter.entries.filter { filter ->
                            filter == GuideFilter.ALL || filter == visibleSettings.filter || filter !in APP_FILTERS &&
                                everything.forGuideSettings(guideSettings.copy(filter = filter, providerFilter = null)).isNotEmpty()
                        }
                    }
                    val services = remember(everything, visibleSettings) {
                        (listOf(ProviderRegistry.freeview) + providers).filter { provider ->
                            provider.id == visibleSettings.providerFilter ||
                                everything.forGuideSettings(guideSettings.copy(filter = GuideFilter.ALL, providerFilter = provider.id)).isNotEmpty()
                        }.map { it.id to it.displayName }
                    }
                    GuideFilterPanel(
                        settings = visibleSettings,
                        filters = filters,
                        providers = services,
                        onFilterSelected = { browseFilter = null; onGuideFilterChanged(it) },
                        onProviderSelected = {
                            // Keeps the type that was being browsed, so the two can be put together.
                            browseFilter?.let(onGuideFilterChanged)
                            browseFilter = null
                            onGuideProviderFilterChanged(it)
                        },
                        onBack = { showingFilter = false },
                    )
                }
            }
        }
        appOptions?.let { app ->
            val onHome = app.packageName in homeApps()
            AppOptionsPanel(
                app = app,
                onHome = onHome,
                inWatchNext = (app.packageName !in hiddenWatchNextPackages).takeIf { publishedRecommendations.watchNext.any { it.packageName == app.packageName } },
                onOpen = { report(onLaunchInstalledApp(app)) },
                onHomeChanged = { add -> changeAppOrder(if (add) homeApps() + app.packageName else homeApps() - app.packageName) },
                onMove = {
                    if (page != TopPage.APPS) open(TopPage.APPS)
                    movingApp = app.packageName
                },
                onToggleWatchNext = { onToggleWatchNextApp(app.packageName) },
                onInfo = { onOpenAppInfo(app) },
                onDismiss = { appOptions = null },
            )
        }
        val starting = guideSettings.reminders.firstOrNull { reminder ->
            val until = reminder.startsAtEpochMillis - now.toEpochMilli()
            until in -60_000L..60_000L && reminder !in answeredReminders && !(nativeChannel != null && reminder.channelId == nativeGuideChannelId)
        }
        val startingChannel = starting?.let { reminder -> channels.firstOrNull { it.id == reminder.channelId } }
        if (starting != null && startingChannel != null) {
            val programme = startingChannel.programmes.firstOrNull { it.id == starting.programmeId }
                ?: startingChannel.programmes.firstOrNull { it.startsAt.toEpochMilli() == starting.startsAtEpochMillis }
            ReminderCard(
                reminder = starting,
                programme = programme,
                onWatch = {
                    answeredReminders = answeredReminders + starting
                    details = null
                    if (programme != null) launch(startingChannel, programme)
                },
                onDismiss = { answeredReminders = answeredReminders + starting },
            )
        }
    } }
}

/** These are apps, so they're in the other column. */
private val APP_FILTERS = setOf(GuideFilter.FREEVIEW, GuideFilter.FAST)
