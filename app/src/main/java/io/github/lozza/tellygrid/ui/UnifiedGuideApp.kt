package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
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
import io.github.lozza.tellygrid.data.GuideDensity
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.GuideReminder
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.ProviderApp
import io.github.lozza.tellygrid.data.ProviderId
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
import io.github.lozza.tellygrid.playback.NativeTvChannel

/** One press of a mapped remote button; [sequence] makes repeat presses of the same button count. */
data class RemoteNavigation(val sequence: Int, val destination: ButtonDestination)

private fun InstalledTvApp.isFreeviewWrapper(): Boolean {
    val searchable = "$label $packageName".lowercase()
    return searchable.contains("freeview") || packageName == "uk.co.freeview.uktv"
}

@Composable
fun UnifiedGuideApp(
    allChannels: List<GuideChannel>,
    guideStatus: String,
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
    onOpenHomeSettings: () -> Unit,
    homeOverrideEnabled: Boolean,
    onEnableHomeOverride: () -> Unit,
    onOpenAndroidSettings: () -> Boolean,
    launcherAppOrder: List<String>,
    onLauncherAppOrderChanged: (List<String>) -> Unit,
    hiddenWatchNextPackages: Set<String>,
    onToggleWatchNextApp: (String) -> Unit,
    onResolveNativeChannel: (Int) -> NativeTvChannel?,
    onNativeChannelFallback: (NativeTvChannel) -> LaunchResult,
    providers: List<ProviderApp>,
    installedApps: List<InstalledTvApp>,
    suggestedApps: Map<ProviderId, List<InstalledTvApp>>,
    selections: Map<ProviderId, String>,
    guideSettings: GuideSettings,
    onProviderSelected: (ProviderId, String?) -> Unit,
    onProviderEnabledChanged: (ProviderId) -> Unit,
    onGuideFilterChanged: (GuideFilter) -> Unit,
    onGuideProviderFilterChanged: (ProviderId?) -> Unit,
    onClearGuideFilters: () -> Unit,
    onGuideSearchResult: (String, String, Long) -> Unit,
    onGuideTimelineChanged: (Long) -> Unit,
    onGuideSelectionChanged: (String?, String?) -> Unit,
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
    var playerTarget by remember { mutableStateOf<PlaybackTarget.LicensedStream?>(null) }
    var nativeChannel by remember { mutableStateOf<NativeTvChannel?>(null) }
    var nativeGuideChannelId by remember { mutableStateOf<String?>(null) }
    // From Home's Movies, Sport and Kids tiles. Only lasts for that visit to the guide.
    var browseFilter by remember { mutableStateOf<GuideFilter?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var showingSetup by remember { mutableStateOf(false) }
    var setupOpenedFromHome by remember { mutableStateOf(false) }
    var showingFilter by remember { mutableStateOf(false) }
    var showingSearch by remember { mutableStateOf(false) }
    var showingHome by rememberSaveable { mutableStateOf(true) }
    var showingApps by rememberSaveable { mutableStateOf(false) }
    var showingFavourites by rememberSaveable { mutableStateOf(false) }
    // Details opened from Home or Favourites (a show that isn't on yet) go back there, not to the guide.
    var detailsFromHome by remember { mutableStateOf(false) }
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
            is LaunchResult.Opened -> status = "Opening ${result.destination}"
            is LaunchResult.Failed -> showProblem(result.message)
        }
    }
    // The remote's Home button while TellyGrid is already open returns to the Home tab,
    // closing whatever screen is on top, like a normal TV launcher.
    // Bumped to start Settings afresh (its own sub-pages closed) when a remote button opens it.
    var settingsSession by remember { mutableStateOf(0) }
    fun closeEverything() {
        playerTarget = null
        nativeChannel = null
        details = null
        detailsFromHome = false
        showingSetup = false
        setupOpenedFromHome = false
        showingFilter = false
        showingSearch = false
        showingApps = false
        showingFavourites = false
        showingHome = true
        status = null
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
        when (destination) {
            ButtonDestination.HOME -> Unit
            ButtonDestination.APPS -> showingApps = true
            ButtonDestination.FAVOURITES -> showingFavourites = true
            ButtonDestination.GUIDE -> showingHome = false
            ButtonDestination.SETTINGS -> {
                settingsSession++
                setupOpenedFromHome = true
                showingHome = false
                showingSetup = true
            }
        }
    }
    LaunchedEffect(showingHome) { if (showingHome) browseFilter = null }
    val visibleSettings = remember(guideSettings, browseFilter) {
        browseFilter?.let { guideSettings.copy(filter = it, providerFilter = null) } ?: guideSettings
    }
    fun clearFilters() {
        browseFilter = null
        onClearGuideFilters()
    }
    val channels = remember(allChannels, guideSettings.region) { guideSettings.region.applyTo(allChannels) }
    // TiviMate's published channels join the Guide (not Home's live shelves).
    val guideChannels = remember(channels, publishedRecommendations, installedApps) {
        // Wait for the main channels, or the guide would open on TiviMate and forget its place.
        if (channels.isEmpty()) return@remember emptyList()
        val tiviMateInstalled = installedApps.any { it.packageName in io.github.lozza.tellygrid.data.TiviMate.packageNames }
        channels + io.github.lozza.tellygrid.data.TiviMate.guideChannels(publishedRecommendations, tiviMateInstalled)
    }
    val now by rememberCurrentMinute()
    val featured = remember(channels, now) {
        channels.firstNotNullOfOrNull { channel ->
            channel.programmes.firstOrNull { it.isListed && it.isOnAt(now) }?.let { channel to it }
        }
    }
    val linkedProviderApps = remember(installedApps, suggestedApps, selections, providers) {
        providers.mapNotNull { provider ->
            val selected = selections[provider.id]
            val selectedApp = selected?.let { packageName ->
                installedApps.firstOrNull { it.packageName == packageName }
            }
            // A stale selection can point NOW at the Freeview Play wrapper.
            // Keep provider identity and artwork aligned with the actual app.
            val app = selectedApp
                ?.takeUnless { provider.id == ProviderId.NOW && it.isFreeviewWrapper() }
                ?: suggestedApps[provider.id].orEmpty()
                    .firstOrNull { provider.id != ProviderId.NOW || !it.isFreeviewWrapper() }
            app?.let { provider.id to it }
        }.toMap()
    }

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
            is PlaybackTarget.LicensedStream -> playerTarget = target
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
                val prefersRetailBroadcasterApp = freeviewWrapperPackage != null && !usesFreeviewWrapper

                if (prefersRetailBroadcasterApp && programme.contentUri == null) {
                    report(launchProviderTarget(programmeTarget))
                    return
                }
                val resolved = if (programme.contentUri == null) {
                    target.terrestrialLcn?.let(onResolveNativeChannel)
                } else {
                    null
                }
                if (resolved != null) {
                    nativeChannel = resolved
                    nativeGuideChannelId = channel.id
                    return
                }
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
            val resolved = next.freeviewNumber?.let(onResolveNativeChannel) ?: continue
            nativeChannel = resolved
            nativeGuideChannelId = next.id
            return
        }
    }

    fun showDetailsFromHome(channel: GuideChannel, programme: Programme) {
        details = channel to programme
        detailsFromHome = true
        showingHome = false
    }

    fun closeDetails() {
        details = null
        if (detailsFromHome) showingHome = true
        detailsFromHome = false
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
                        showDetailsFromHome(airing.channel, airing.programme)
                    }
                }
            }
        }
    }

    // Home live cards open the channel exactly as the guide does (TV tuner for Freeview
    // channels, the app's channel link otherwise), not just the provider app's home screen.
    fun launchFromHome(channel: GuideChannel, programme: Programme) {
        if (programme.opensDetailsAt(java.time.Instant.now())) showDetailsFromHome(channel, programme)
        else launch(channel, programme)
    }

    MaterialTheme(
        typography = TellyGridTypography,
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = Color(0xFF70C8FF),
            background = Color(0xFF090D16),
            surface = Color(0xFF151B28),
            onBackground = Color.White,
            onSurface = Color.White,
        ),
    ) { ClearHighlights {
        val playing = playerTarget
        // Back from the guide returns to TellyGrid's Home rather than leaving the launcher.
        // Screens opened on top of the guide register their own handlers later, so they win.
        BackHandler(enabled = !showingHome) { showingHome = true }
        // The players come first: they cover whichever page started them, and Back returns to it.
        if (nativeChannel != null) {
            val channel = nativeChannel!!
            BackHandler { nativeChannel = null }
            NativeTvPlayerScreen(
                channel = channel,
                guideChannel = channels.firstOrNull { it.id == nativeGuideChannelId },
                onChangeChannel = ::changeNativeChannel,
                onTuneFailed = {
                    nativeChannel = null
                    report(onNativeChannelFallback(channel))
                },
            )
        } else if (playing != null) {
            BackHandler { playerTarget = null }
            PlayerScreen(target = playing, onBack = { playerTarget = null })
        } else if (showingHome) {
            if (showingApps) {
                LauncherAppsScreen(
                    installedApps = installedApps,
                    appOrder = launcherAppOrder,
                    onAppOrderChanged = onLauncherAppOrderChanged,
                    watchNextPublishers = publishedRecommendations.watchNext.map { it.packageName }.toSet(),
                    hiddenWatchNextPackages = hiddenWatchNextPackages,
                    onToggleWatchNextApp = onToggleWatchNextApp,
                    onLaunchApp = { app ->
                        report(onLaunchInstalledApp(app))
                    },
                    onOpenGuide = {
                        showingApps = false
                        showingHome = false
                    },
                    onOpenFavourites = {
                        showingApps = false
                        showingFavourites = true
                        status = null
                    },
                    onOpenSettings = {
                        showingApps = false
                        setupOpenedFromHome = true
                        showingHome = false
                        showingSetup = true
                    },
                    onBack = { showingApps = false },
                )
            } else if (showingFavourites) {
                LauncherFavouritesScreen(
                    favourites = guideSettings.favouriteShows,
                    guideChannels = channels,
                    installedApps = installedApps,
                    status = status,
                    onOpenFavourite = ::openFavourite,
                    onRemoveFavourite = onFavouriteShowChanged,
                    onOpenHome = { showingFavourites = false },
                    onOpenApps = {
                        showingFavourites = false
                        showingApps = true
                    },
                    onOpenGuide = {
                        showingFavourites = false
                        showingHome = false
                    },
                    onOpenSettings = {
                        showingFavourites = false
                        setupOpenedFromHome = true
                        showingHome = false
                        showingSetup = true
                    },
                )
            } else key(homeVisit) { saveableStateHolder.SaveableStateProvider("home$homeVisit") {
                LauncherHomeScreen(
                    focus = homeFocus,
                    onBrowse = { filter ->
                        browseFilter = filter
                        showingHome = false
                    },
                    guideStatus = status ?: guideStatus,
                    featuredChannel = featured?.first,
                    featuredProgramme = featured?.second,
                    guideChannels = channels,
                    linkedProviderApps = linkedProviderApps,
                    installedApps = installedApps,
                    publishedRecommendations = publishedRecommendations,
                    tvListingsAllowed = tvListingsAllowed,
                    onRequestTvListingsPermission = onRequestTvListingsPermission,
                    onOpenGuide = { showingHome = false },
                    onWatchProgramme = { channel, programme -> launchFromHome(channel, programme) },
                    onLaunchApp = { app ->
                        report(onLaunchInstalledApp(app))
                    },
                    onOpenPublishedProgramme = { programme ->
                        report(onLaunchPublishedProgramme(programme))
                    },
                    bbcIplayerEpisodes = bbcIplayerEpisodes,
                    onOpenBbcIplayerEpisode = { episode ->
                        report(onLaunchBbcIplayerEpisode(episode))
                    },
                    onOpenApps = { showingApps = true },
                    onOpenSettings = {
                        setupOpenedFromHome = true
                        showingHome = false
                        showingSetup = true
                    },
                    onSetDefaultLauncher = onOpenHomeSettings,
                    onEnableHomeOverride = onEnableHomeOverride,
                    launcherAppOrder = launcherAppOrder,
                    hiddenWatchNextPackages = hiddenWatchNextPackages,
                    favouriteKeys = favouriteKeys,
                    onToggleFavourite = onFavouriteShowChanged,
                    onOpenFavourites = {
                        status = null
                        showingFavourites = true
                    },
                )
            } }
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
        } else if (showingFilter) {
            GuideFilterScreen(
                settings = visibleSettings,
                providers = providers,
                onFilterSelected = { browseFilter = null; onGuideFilterChanged(it) },
                onProviderSelected = { browseFilter = null; onGuideProviderFilterChanged(it) },
                onClearFilters = ::clearFilters,
                onBack = { showingFilter = false },
            )
        } else if (showingSearch) {
            GuideSearchScreen(
                channels = guideChannels.forGuideSettings(guideSettings.copy(filter = GuideFilter.ALL, providerFilter = null)),
                onResultSelected = { channel, programme ->
                    browseFilter = null
                    onGuideSearchResult(channel.id, programme.id, searchResultTimelineStart(programme))
                    showingSearch = false
                },
                onBack = { showingSearch = false },
            )
        } else if (showingSetup) {
            key(settingsSession) { ProviderSetupScreen(
                providers = providers,
                installedApps = installedApps,
                suggestedApps = suggestedApps,
                selections = selections,
                channels = guideChannels,
                guideSettings = guideSettings,
                onSelect = onProviderSelected,
                onProviderEnabledChanged = onProviderEnabledChanged,
                onGuideDensityChanged = onGuideDensityChanged,
                onToggleHidden = onChannelVisibilityChanged,
                onOrderChanged = onChannelOrderChanged,
                onResetOrder = onResetChannelOrder,
                onRestoreHiddenChannels = onRestoreHiddenChannels,
                onRegionChanged = onRegionChanged,
                homeOverrideEnabled = homeOverrideEnabled,
                onEnableHomeOverride = onEnableHomeOverride,
                onOpenAndroidSettings = onOpenAndroidSettings,
                onBack = {
                    showingSetup = false
                    if (setupOpenedFromHome) showingHome = true
                    setupOpenedFromHome = false
                },
            ) }
        } else {
            val visibleChannels = remember(guideChannels, visibleSettings) { guideChannels.forGuideSettings(visibleSettings) }
            saveableStateHolder.SaveableStateProvider("guide") {
                GuideScreen(
                    channels = visibleChannels,
                    loading = channels.isEmpty(),
                    status = status ?: guideStatus,
                    settings = visibleSettings,
                    onOpenHome = {
                        details = null
                        showingFilter = false
                        showingSearch = false
                        showingSetup = false
                        showingFavourites = false
                        showingHome = true
                    },
                    onOpenFavourites = {
                        details = null
                        showingFilter = false
                        showingSearch = false
                        showingSetup = false
                        showingApps = false
                        showingFavourites = true
                        status = null
                        showingHome = true
                    },
                    favouriteShowKeys = favouriteKeys,
                    onToggleFavouriteShow = { channel, programme -> onFavouriteShowChanged(programme.asFavourite(channel)) },
                    onOpenSetup = {
                        setupOpenedFromHome = false
                        showingSetup = true
                    },
                    onOpenSearch = { showingSearch = true },
                    refreshing = guideRefreshing,
                    onRefresh = onRefreshGuide,
                    onOpenFilter = { showingFilter = true },
                    onClearFilters = ::clearFilters,
                    onTimelineChanged = onGuideTimelineChanged,
                    // A look at Sport or Movies shouldn't move the guide's own remembered place.
                    onSelectionChanged = { channelId, programmeId ->
                        if (browseFilter == null) onGuideSelectionChanged(channelId, programmeId)
                    },
                    onProgrammeSelected = { channel, programme ->
                        if (programme.opensDetailsAt(java.time.Instant.now())) details = channel to programme
                        else launch(channel, programme)
                    },
                    onProgrammeDetails = { channel, programme -> details = channel to programme },
                )
            }
        }
    } }
}
