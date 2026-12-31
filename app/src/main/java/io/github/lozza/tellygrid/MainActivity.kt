package io.github.lozza.tellygrid

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import android.app.role.RoleManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.lozza.tellygrid.update.AppUpdater
import io.github.lozza.tellygrid.data.GUIDE_UP_TO_DATE
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.SkyGuideRepository
import io.github.lozza.tellygrid.data.isGuideRefreshDue
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.GuideViewModel
import io.github.lozza.tellygrid.data.TvPublishedRecommendations
import io.github.lozza.tellygrid.data.BbcIplayerCatalogueRepository
import io.github.lozza.tellygrid.data.BbcIplayerEpisode
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.TvPublishedRecommendationsRepository
import io.github.lozza.tellygrid.data.withLocalWatchNext
import io.github.lozza.tellygrid.playback.AppHandoffLauncher
import io.github.lozza.tellygrid.playback.ButtonDestination
import io.github.lozza.tellygrid.ui.RemoteNavigation
import io.github.lozza.tellygrid.playback.HomeButton
import io.github.lozza.tellygrid.playback.HomeOverrideAccessibilityService
import io.github.lozza.tellygrid.playback.NativeTvChannelLauncher
import io.github.lozza.tellygrid.playback.ReminderScheduler
import io.github.lozza.tellygrid.playback.TvAppDiscovery
import io.github.lozza.tellygrid.playback.Tuner
import io.github.lozza.tellygrid.playback.TvApps
import io.github.lozza.tellygrid.ui.AppIcons
import io.github.lozza.tellygrid.ui.WatchingSetupScreen
import io.github.lozza.tellygrid.ui.WelcomeScreen
import io.github.lozza.tellygrid.ui.UnifiedGuideApp
import io.github.lozza.tellygrid.ui.HomeOverrideSetupScreen
import io.github.lozza.tellygrid.ui.HomeStyleSetupScreen
import io.github.lozza.tellygrid.ui.RemoteSetup
import io.github.lozza.tellygrid.ui.TopPage
import io.github.lozza.tellygrid.data.Airing
import io.github.lozza.tellygrid.data.filmsOnNow
import io.github.lozza.tellygrid.data.isOnAt

private const val TV_LISTINGS_PERMISSION = "android.permission.READ_TV_LISTINGS"

class MainActivity : ComponentActivity() {
    private val recommendationsRefresh = mutableStateOf(0)
    private val homePresses = mutableStateOf(0)
    private val remoteNavigation = mutableStateOf<RemoteNavigation?>(null)
    private val homeOverrideEnabled = mutableStateOf(true)
    private val homeOpensTellyGrid = mutableStateOf(true)
    /** Asked for in Settings, to use other buttons on the remote. */
    private val settingUpButtons = mutableStateOf(false)
    private val welcomed = mutableStateOf(true)
    private val installedAppsRefresh = mutableStateOf(0)
    private var lastGuideAttemptMillis: Long? = null
    private var lastGuideAttemptSucceeded = false
    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            intent.data?.schemeSpecificPart?.let(AppIcons::forget)
            installedAppsRefresh.value++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcher = AppHandoffLauncher(this)
        val tiviMateRecents = io.github.lozza.tellygrid.data.TiviMateRecents(this)
        val nativeTv = NativeTvChannelLauncher(this)
        val discovery = TvAppDiscovery(this)

        homeOverrideEnabled.value = HomeOverrideAccessibilityService.isEnabled(this)
        // Someone who skipped this before it was a choice of its own wanted Home left alone.
        if (!homeOverrideEnabled.value && setupPrefs().getBoolean(KEY_SETUP_SKIPPED, false)) HomeButton.setOpensTellyGrid(this, false)
        homeOpensTellyGrid.value = HomeButton.opensTellyGrid(this)
        welcomed.value = setupPrefs().getBoolean(KEY_WELCOMED, false) || !isFirstInstall()
        handleRemoteButton(intent)

        ContextCompat.registerReceiver(
            this,
            packageChangeReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            val appsVersion = installedAppsRefresh.value
            val guideViewModel: GuideViewModel = viewModel()
            val guideSettings by guideViewModel.settings.collectAsState()
            var notificationsAllowed by remember {
                mutableStateOf(ReminderScheduler.notificationsAllowed(this@MainActivity))
            }
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) {
                notificationsAllowed = ReminderScheduler.notificationsAllowed(this@MainActivity)
            }
            var channels by remember { mutableStateOf(emptyList<GuideChannel>()) }
            var guideRefreshing by remember { mutableStateOf(false) }
            val guideScope = rememberCoroutineScope()
            var guideStatus by remember { mutableStateOf<String?>(null) }
            var publishedRecommendations by remember { mutableStateOf(TvPublishedRecommendations()) }
            var bbcIplayerEpisodes by remember { mutableStateOf(emptyList<BbcIplayerEpisode>()) }
            var tvListingsAllowed by remember {
                mutableStateOf(checkSelfPermission(TV_LISTINGS_PERMISSION) == PackageManager.PERMISSION_GRANTED)
            }
            val tvListingsPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted ->
                tvListingsAllowed = granted
                recommendationsRefresh.value++
            }
            var apps by remember { mutableStateOf(TvApps()) }
            var tuner by remember { mutableStateOf(Tuner()) }
            // Asked again on every return, as the channels may just have been tuned in.
            LaunchedEffect(recommendationsRefresh.value, tvListingsAllowed) {
                tuner = withContext(Dispatchers.IO) { nativeTv.tuner() }
            }
            // Where first setup has got to: where you live, what you watch, then how Home looks.
            var setupStep by rememberSaveable { mutableStateOf(0) }
            LaunchedEffect(appsVersion) {
                // Updating one app sends a few messages in a row, so wait for the last of them.
                if (apps.loaded) delay(500)
                // Unchanged most of the time, and then nothing on screen has to be redrawn.
                apps = withContext(Dispatchers.IO) { discovery.load(ProviderRegistry.all) }
            }
            val selections = guideSettings.providerSelections

            /** Loads the listings and reports whether the feed was reached. */
            suspend fun refreshGuide(force: Boolean): Boolean {
                guideRefreshing = true
                return try {
                    val result = withContext(Dispatchers.IO) {
                        SkyGuideRepository(this@MainActivity).load(force) { early ->
                            // Something to look at straight away, on the first load only.
                            withContext(Dispatchers.Main) { if (channels.isEmpty()) channels = early }
                        }
                    }
                    channels = result.channels
                    guideStatus = result.status.takeIf { it != GUIDE_UP_TO_DATE }
                    result.refreshed
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    guideStatus = "Couldn't update the TV guide"
                    false
                } finally {
                    guideRefreshing = false
                }.also { refreshed ->
                    lastGuideAttemptMillis = System.currentTimeMillis()
                    lastGuideAttemptSucceeded = refreshed
                }
            }

            // As the TV's launcher this activity can live for weeks, far longer than the
            // two-day feed, so check on every return to the screen and while it stays open.
            LaunchedEffect(Unit) {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) {
                        if (!guideRefreshing && isGuideRefreshDue(
                                lastGuideAttemptMillis,
                                lastGuideAttemptSucceeded,
                                System.currentTimeMillis(),
                            )
                        ) {
                            guideScope.launch { refreshGuide(force = false) }
                        }
                        delay(60_000)
                    }
                }
            }

            LaunchedEffect(Unit) {
                // A launcher can stay open for weeks. checkIfDue only asks GitHub every few hours.
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) {
                        AppUpdater.checkIfDue(this@MainActivity)
                        delay(60 * 60 * 1000L)
                    }
                }
            }

            LaunchedEffect(tvListingsAllowed, recommendationsRefresh.value) {
                publishedRecommendations = if (tvListingsAllowed) {
                    withContext(Dispatchers.IO) {
                        TvPublishedRecommendationsRepository(this@MainActivity).load()
                            .withLocalWatchNext(tiviMateRecents.load())
                    }
                } else TvPublishedRecommendations(loaded = true)
            }

            val bbcInstalled = remember(apps) {
                apps.installed.any { it.packageName in ProviderRegistry.bbc.packageCandidates }
            }
            LaunchedEffect(recommendationsRefresh.value, bbcInstalled) {
                if (bbcInstalled) {
                    val episodes = withContext(Dispatchers.IO) {
                        BbcIplayerCatalogueRepository(this@MainActivity).load()
                    }
                    if (episodes.isNotEmpty()) bbcIplayerEpisodes = episodes
                }
            }

            LaunchedEffect(guideSettings.reminders, notificationsAllowed) {
                guideViewModel.reconcileReminders(notificationsAllowed)
            }

            val watchingSetup: @Composable ((() -> Unit)?, (TopPage) -> Unit, () -> Unit) -> Unit = { onContinue, onOpenPage, onBack ->
                WatchingSetupScreen(
                    apps = apps,
                    tuner = tuner,
                    settings = guideSettings,
                    onAppUsed = { packageName, used -> guideViewModel.setAppUsed(packageName, used) },
                    onUsesAerial = { guideViewModel.setUsesAerial(it) },
                    onFindChannels = {
                        when {
                            !tvListingsAllowed -> tvListingsPermissionLauncher.launch(TV_LISTINGS_PERMISSION)
                            !openAndroidSettings() -> toast("Tune your channels in from your TV's settings, then come back here.")
                        }
                    },
                    onGetApp = { app -> if (!openStorePage(app.packageName)) toast("Your TV wouldn't open its app store. Look for ${app.name} there.") },
                    onContinue = onContinue,
                    onOpenPage = onOpenPage,
                    onBack = onBack,
                )
            }

            val saved = rememberSaveableStateHolder()
            if (!welcomed.value) when (setupStep) {
                0 -> WelcomeScreen(
                    pictureUri = remember(channels) { somethingToShow(channels) },
                    onRegionChosen = { region ->
                        guideViewModel.setRegion(region)
                        setupStep = 1
                    },
                )
                1 -> watchingSetup({ setupStep = 2 }, {}) { setupStep = 0 }
                else -> HomeStyleSetupScreen(
                    current = guideSettings.homeStyle,
                    onPicked = { style ->
                        guideViewModel.setHomeStyle(style)
                        setWelcomed()
                    },
                    onBack = { setupStep = 1 },
                )
            } else if (!homeOverrideEnabled.value && (homeOpensTellyGrid.value || settingUpButtons.value)) {
                // Until it's switched on, the remote's Home button opens the TV's own launcher.
                // Shown on first install and whenever the TV turns it off again, unless Home was
                // left to the TV (Settings > Home button brings it back).
                HomeOverrideSetupScreen(
                    reason = if (homeOpensTellyGrid.value) RemoteSetup.HOME_BUTTON else RemoteSetup.OTHER_BUTTONS,
                    onOpenAccessibilitySettings = ::openHomeOverrideSettings,
                    onOpenAppInfo = { openAppInfo() },
                    onCheckAgain = ::refreshHomeOverrideEnabled,
                    onSkip = {
                        settingUpButtons.value = false
                        setHomeOpensTellyGrid(false)
                    },
                )
            } else saved.SaveableStateProvider("app") {
                UnifiedGuideApp(
                    allChannels = channels,
                    guideStatus = guideStatus,
                    guideRefreshing = guideRefreshing,
                    onRefreshGuide = {
                        if (!guideRefreshing) guideScope.launch {
                            val message = if (refreshGuide(force = true)) {
                                "TV guide updated"
                            } else {
                                "Couldn't update the TV guide. Check the TV's internet connection."
                            }
                            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                        }
                    },
                    onHandoff = { target -> launcher.launch(target, selections[target.provider.id]) },
                    onLaunchInstalledApp = { app ->
                        launcher.launch(app).also { result ->
                            // Opening TiviMate from Apps leaves a "Resume TiviMate" card in Watch Next.
                            if (result is io.github.lozza.tellygrid.playback.LaunchResult.Opened &&
                                app.packageName in io.github.lozza.tellygrid.data.TiviMate.packageNames
                            ) {
                                val watched = tiviMateRecents.record(io.github.lozza.tellygrid.data.TiviMate.resume)
                                publishedRecommendations = publishedRecommendations.withLocalWatchNext(listOf(watched))
                            }
                        }
                    },
                    onLaunchPublishedProgramme = { programme ->
                        launcher.launch(programme).also { result ->
                            // TiviMate channels opened here go to the front of Watch Next.
                            if (result is io.github.lozza.tellygrid.playback.LaunchResult.Opened &&
                                io.github.lozza.tellygrid.data.TiviMate.owns(programme)
                            ) {
                                val watched = tiviMateRecents.record(programme)
                                publishedRecommendations = publishedRecommendations.withLocalWatchNext(listOf(watched))
                            }
                        }
                    },
                    publishedRecommendations = publishedRecommendations,
                    bbcIplayerEpisodes = bbcIplayerEpisodes,
                    onLaunchBbcIplayerEpisode = { episode ->
                        launcher.launch(episode, selections[ProviderId.BBC_IPLAYER])
                    },
                    tvListingsAllowed = tvListingsAllowed,
                    onRequestTvListingsPermission = {
                        tvListingsPermissionLauncher.launch(TV_LISTINGS_PERMISSION)
                    },
                    onOpenHomeSettings = {
                        openHomeRoleSettings()
                    },
                    remoteAllowed = homeOverrideEnabled.value,
                    homeOpensTellyGrid = homeOpensTellyGrid.value,
                    onHomeOpensTellyGrid = ::setHomeOpensTellyGrid,
                    onAllowRemote = { settingUpButtons.value = true },
                    onHomeStyleChanged = guideViewModel::setHomeStyle,
                    onOpenAppInfo = { app -> openAppInfo(app.packageName) },
                    onLeave = { if (!isTvHome()) moveTaskToBack(true) },
                    onOpenAndroidSettings = ::openAndroidSettings,
                    launcherAppOrder = guideSettings.launcherAppOrder,
                    onLauncherAppOrderChanged = guideViewModel::setLauncherAppOrder,
                    hiddenWatchNextPackages = guideSettings.hiddenWatchNextPackages,
                    onToggleWatchNextApp = guideViewModel::toggleWatchNextApp,
                    onResolveNativeChannel = nativeTv::resolve,
                    tuner = tuner,
                    onAppUsed = { packageName, used -> guideViewModel.setAppUsed(packageName, used) },
                    watchingSetup = { onOpenPage, onBack -> watchingSetup(null, onOpenPage, onBack) },
                    onNativeChannelFallback = { channel ->
                        nativeTv.launchExternal(channel)
                            ?: io.github.lozza.tellygrid.playback.LaunchResult.Failed(
                                "The TV tuner could not open Freeview channel ${channel.lcn}",
                            )
                    },
                    providers = ProviderRegistry.all,
                    apps = apps,
                    selections = selections,
                    guideSettings = guideSettings,
                    onProviderSelected = { providerId, packageName ->
                        guideViewModel.selectProvider(providerId, packageName)
                    },
                    onProviderEnabledChanged = guideViewModel::toggleProviderEnabled,
                    onGuideFilterChanged = guideViewModel::setFilter,
                    onGuideProviderFilterChanged = guideViewModel::setProviderFilter,
                    onClearGuideFilters = guideViewModel::clearFilters,
                    onGuideSearchResult = guideViewModel::openSearchResult,
                    guidePosition = guideViewModel.position,
                    onGuideMoved = guideViewModel::moveTo,
                    onShowAllChannelsChanged = guideViewModel::setShowAllChannels,
                    onSearched = guideViewModel::addRecentSearch,
                    onClearSearches = guideViewModel::clearRecentSearches,
                    onFavouriteChanged = guideViewModel::toggleFavourite,
                    onFavouriteShowChanged = guideViewModel::toggleFavouriteShow,
                    notificationsAllowed = notificationsAllowed,
                    onRequestNotificationPermission = {
                        if (android.os.Build.VERSION.SDK_INT >= 33) {
                            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onReminderChanged = { reminder ->
                        guideViewModel.toggleReminder(reminder, notificationsAllowed)
                    },
                    onChannelVisibilityChanged = guideViewModel::toggleHidden,
                    onChannelOrderChanged = guideViewModel::setOrder,
                    onResetChannelOrder = { guideViewModel.setOrder(emptyList()) },
                    onGuideDensityChanged = guideViewModel::setDensity,
                    onRestoreHiddenChannels = guideViewModel::restoreHiddenChannels,
                    onRegionChanged = guideViewModel::setRegion,
                    homePresses = homePresses.value,
                    remoteNavigation = remoteNavigation.value,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homePresses.value++
        handleRemoteButton(intent)
    }

    /** A remote button mapped in Settings sends TellyGrid straight to a page. */
    private fun handleRemoteButton(intent: Intent?) {
        intent?.getStringExtra(EXTRA_CHANNEL)?.let { channel ->
            val programme = intent.getStringExtra(EXTRA_PROGRAMME)
            intent.removeExtra(EXTRA_CHANNEL)
            remoteNavigation.value = RemoteNavigation((remoteNavigation.value?.sequence ?: 0) + 1, null, channel, programme)
            return
        }
        val name = intent?.getStringExtra(EXTRA_DESTINATION) ?: return
        val destination = ButtonDestination.entries.firstOrNull { it.name == name } ?: return
        intent.removeExtra(EXTRA_DESTINATION)
        remoteNavigation.value = RemoteNavigation((remoteNavigation.value?.sequence ?: 0) + 1, destination)
    }

    override fun onStart() {
        super.onStart()
        onScreen = true
    }

    override fun onStop() {
        onScreen = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refreshHomeOverrideEnabled()
        recommendationsRefresh.value++
    }

    override fun onDestroy() {
        unregisterReceiver(packageChangeReceiver)
        super.onDestroy()
    }

    private fun refreshHomeOverrideEnabled(): Boolean =
        HomeOverrideAccessibilityService.isEnabled(this).also {
            homeOverrideEnabled.value = it
            if (it) settingUpButtons.value = false
        }

    private fun setupPrefs() = getSharedPreferences(SETUP_PREFS, Context.MODE_PRIVATE)

    /** Someone updating has been here a while and doesn't need welcoming. */
    private fun isFirstInstall(): Boolean = runCatching {
        packageManager.getPackageInfo(packageName, 0).let { it.firstInstallTime == it.lastUpdateTime }
    }.getOrDefault(false)

    private fun setWelcomed() {
        setupPrefs().edit().putBoolean(KEY_WELCOMED, true).apply()
        welcomed.value = true
    }

    private fun setHomeOpensTellyGrid(opens: Boolean) {
        HomeButton.setOpensTellyGrid(this, opens)
        homeOpensTellyGrid.value = opens
    }

    /** A good picture for the welcome screen, from whatever is on now. */
    private fun somethingToShow(channels: List<GuideChannel>): String? {
        val now = java.time.Instant.now()
        val onNow = channels.take(30).mapNotNull { channel -> channel.programmes.firstOrNull { it.imageUri != null && it.isOnAt(now) }?.let { Airing(channel, it) } }
        return (filmsOnNow(channels, now).firstOrNull { it.programme.imageUri != null } ?: onNow.firstOrNull())?.programme?.imageUri
    }

    /**
     * Opens TellyGrid's own App info page. On Android 13+ a sideloaded app's accessibility
     * service is blocked ("restricted setting") until the user picks Allow restricted settings
     * from the ⋮ menu on this page.
     */
    private fun openAppInfo(app: String = packageName): Boolean =
        runCatching {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", app, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess

    /** Whether the TV's Home button already ends up here, so there is nowhere for Back to go. */
    private fun isTvHome(): Boolean = homeOverrideEnabled.value && homeOpensTellyGrid.value ||
        packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.packageName == packageName

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun openStorePage(app: String): Boolean =
        listOf("market://details?id=$app", "https://play.google.com/store/apps/details?id=$app").any { link ->
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
        }

    private fun openHomeRoleSettings() {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_HOME) == true &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME), 4101)
                return
            }
        }
        runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }

    private fun openAndroidSettings(): Boolean {
        val intents = listOfNotNull(
            Intent(Settings.ACTION_SETTINGS),
            packageManager.getLeanbackLaunchIntentForPackage("com.android.tv.settings"),
            packageManager.getLaunchIntentForPackage("com.android.tv.settings"),
        )
        return intents.any { intent -> runCatching { startActivity(intent) }.isSuccess }
    }

    /**
     * Opens the screen where the Home override is switched on. TV makers wire Settings up
     * differently: the service's own details page needs a system-only permission, and on
     * Google TV builds (e.g. Philips) the standard Accessibility action opens an empty stub
     * while the real page sits behind ACCESSIBILITY_TV_OEM_LINK. So try each route in turn,
     * skip stubs, and stop at the first one that actually starts.
     */
    private fun openHomeOverrideSettings(): Boolean {
        val intents = listOfNotNull(
            Intent("android.settings.ACCESSIBILITY_TV_OEM_LINK"),
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
            packageManager.getLeanbackLaunchIntentForPackage("com.android.tv.settings"),
            packageManager.getLaunchIntentForPackage("com.android.tv.settings"),
        )
        return intents.any { intent ->
            val target = packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName
            target != null && target !in SETTINGS_STUB_PACKAGES &&
                runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
    }

    companion object {
        /** Whether TellyGrid is what's being looked at. */
        @Volatile var onScreen = false
            private set

        /** Name of the [ButtonDestination] a mapped remote button should open. */
        const val EXTRA_DESTINATION = "io.github.lozza.tellygrid.extra.DESTINATION"

        /** A channel, and what's on it, picked from the small guide over another app. */
        const val EXTRA_CHANNEL = "io.github.lozza.tellygrid.extra.CHANNEL"
        const val EXTRA_PROGRAMME = "io.github.lozza.tellygrid.extra.PROGRAMME"

        private const val SETUP_PREFS = "home_override_setup"
        private const val KEY_SETUP_SKIPPED = "skipped"
        private const val KEY_WELCOMED = "welcomed"

        /** Placeholder activities some TV builds register for Settings actions they don't support. */
        private val SETTINGS_STUB_PACKAGES = setOf("com.google.android.tv.frameworkpackagestubs")
    }

}
