package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideDensity
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.HomeStyle
import io.github.lozza.tellygrid.data.ProviderApp
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.TvRegion
import io.github.lozza.tellygrid.playback.InstalledTvApp
import io.github.lozza.tellygrid.playback.RemoteButtonStore
import io.github.lozza.tellygrid.update.AppUpdater

private enum class SettingsPage { HOME_SCREEN, UPDATES, REMOTE_BUTTONS, WATCHING, CHANNELS, HELP }

/** Settings, two columns of what can be changed, each saying what it's set to now. */
@Composable
fun SettingsScreen(
    providers: List<ProviderApp>,
    installedApps: List<InstalledTvApp>,
    suggestedApps: Map<ProviderId, List<InstalledTvApp>>,
    selections: Map<ProviderId, String>,
    channels: List<GuideChannel>,
    openableChannels: Set<String>,
    guideSettings: GuideSettings,
    /** How many apps are ticked under "What you watch on". */
    appsInUse: Int,
    onSelect: (ProviderId, String?) -> Unit,
    onProviderEnabledChanged: (ProviderId) -> Unit,
    onHomeStyleChanged: (HomeStyle) -> Unit,
    onGuideDensityChanged: (GuideDensity) -> Unit,
    onShowAllChannelsChanged: (Boolean) -> Unit,
    onToggleHidden: (String) -> Unit,
    onOrderChanged: (List<String>) -> Unit,
    onResetOrder: () -> Unit,
    onRestoreHiddenChannels: () -> Unit,
    onRegionChanged: (TvRegion) -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    /** Straight to "What you watch on", for someone with nothing to watch. */
    startWithWatching: Boolean,
    watchingSetup: @Composable (onBack: () -> Unit) -> Unit,
    /** Whether TellyGrid is switched on in Android's Accessibility settings, for the remote. */
    remoteAllowed: Boolean,
    homeOpensTellyGrid: Boolean,
    onHomeOpensTellyGrid: (Boolean) -> Unit,
    onAllowRemote: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onOpenPage: (TopPage) -> Unit,
) {
    // Saved, as switching TellyGrid on for the remote takes over the whole screen for a while.
    var page by rememberSaveable { mutableStateOf(if (startWithWatching) SettingsPage.WATCHING else null) }
    var editing by remember { mutableStateOf<ProviderApp?>(null) }
    var choosingHome by remember { mutableStateOf(false) }
    var choosingRegion by remember { mutableStateOf(false) }
    // Kept while a page inside is open, so Back returns to the row that opened it.
    val scroll = rememberScrollState()
    val rowFocus = remember { RowFocus("Android TV settings") }
    val context = LocalContext.current
    // A page opened to fix something goes back to Get help, on the same problem.
    var fromHelp by rememberSaveable { mutableStateOf(false) }
    // The last problem they tried to fix, which a report starts with.
    var helpTried by rememberSaveable { mutableStateOf<String?>(null) }
    fun backToHelp() {
        fromHelp = false
        page = SettingsPage.HELP
    }
    val helpFocus = remember { RowFocus("The TV guide is empty") }
    fun back() {
        page = if (fromHelp) SettingsPage.HELP else null
        fromHelp = false
    }

    when (page) {
        SettingsPage.HOME_SCREEN -> return HomeStyleSettings(guideSettings.homeStyle, onHomeStyleChanged, onOpenPage, ::back)
        SettingsPage.UPDATES -> return AppUpdateScreen(onOpenPage, ::back)
        SettingsPage.REMOTE_BUTTONS -> return RemoteButtonsScreen(remoteAllowed, onAllowRemote, onOpenPage, ::back)
        SettingsPage.WATCHING -> return watchingSetup(::back)
        SettingsPage.CHANNELS -> return ChannelSettings(
            channels = channels,
            openable = openableChannels,
            settings = guideSettings,
            onDensityChanged = onGuideDensityChanged,
            onShowAllChannelsChanged = onShowAllChannelsChanged,
            onToggleHidden = onToggleHidden,
            onOrderChanged = onOrderChanged,
            onResetOrder = onResetOrder,
            onRestoreHiddenChannels = onRestoreHiddenChannels,
            onOpenPage = onOpenPage,
            onBack = ::back,
        )
        SettingsPage.HELP -> return HelpScreen(
            helpFocus, refreshing, helpTried,
            onFix = { fix, problem ->
                helpTried = problem
                fun show(next: SettingsPage) { fromHelp = true; page = next }
                fun showRow(row: String) { rowFocus.returnTo(row); fromHelp = true; page = null }
                when (fix) {
                    HelpFix.UPDATE_GUIDE -> onRefresh()
                    HelpFix.CHANNELS -> show(SettingsPage.CHANNELS)
                    HelpFix.WATCHING -> show(SettingsPage.WATCHING)
                    HelpFix.OPENS_WITH -> showRow(providers.first().channelsName)
                    HelpFix.HOME_BUTTON -> showRow("Home button")
                }
            },
            onOpenPage, ::back,
        )
        null -> Unit
    }
    editing?.let { provider ->
        return OpensWith(
            provider = provider,
            installedApps = installedApps,
            automatic = suggestedApps[provider.id]?.firstOrNull(),
            chosen = selections[provider.id],
            hidden = provider.id in guideSettings.disabledProviderIds,
            onSelect = { onSelect(provider.id, it); editing = null },
            onToggleHidden = { onProviderEnabledChanged(provider.id) },
            onOpenPage = onOpenPage,
            onBack = { editing = null },
        )
    }

    // Sent to one of the rows here from Get help.
    BackHandler(enabled = fromHelp, onBack = ::backToHelp)
    if (choosingHome) OptionsPanel("What should Home open?", { choosingHome = false }) {
        val here = remoteAllowed && homeOpensTellyGrid
        OptionRow("TellyGrid", { choosingHome = false; onHomeOpensTellyGrid(true) }, ticked = here, initialFocus = here)
        OptionRow("Your TV's own home screen", { choosingHome = false; onHomeOpensTellyGrid(false) }, ticked = !here, initialFocus = !here)
    }
    if (choosingRegion) OptionsPanel("Where do you live?", { choosingRegion = false }, detail = "BBC One and ITV1 still show London listings.") {
        TvRegion.entries.forEach { region ->
            val current = region == guideSettings.region
            OptionRow(region.label, { choosingRegion = false; onRegionChanged(region) }, ticked = current, initialFocus = current)
        }
    }

    fun open(row: String, next: SettingsPage) {
        fromHelp = false
        rowFocus.returnTo(row)
        page = next
    }
    Box(Modifier.fillMaxSize().background(PageBackground)) {
        Box(Modifier.fillMaxSize().padding(top = 62.dp)) {
            ScrollingPage(scroll) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    SettingsColumn {
                        SettingsSection("Your TV")
                        SettingsRow("Android TV settings", "Wi-Fi, picture, sound and the rest", onClick = onOpenAndroidSettings, rowFocus = rowFocus)
                        SettingsRow("Get help", "Fix a problem, or ask someone", onClick = { open("Get help", SettingsPage.HELP) }, rowFocus = rowFocus)
                        SettingsRow("App updates", appUpdateRowDetail(), AppUpdater.installedVersion.substringBefore("-"), { open("App updates", SettingsPage.UPDATES) }, rowFocus = rowFocus)
                        SettingsRow("Home screen", "How it looks", guideSettings.homeStyle.label, { open("Home screen", SettingsPage.HOME_SCREEN) }, rowFocus = rowFocus)
                        SettingsSection("Your remote")
                        SettingsRow("Home button", "What it opens", if (remoteAllowed && homeOpensTellyGrid) "TellyGrid" else "Your TV's home screen", { choosingHome = true }, rowFocus = rowFocus)
                        val set = RemoteButtonStore.all(context).size
                        SettingsRow("Remote buttons", "Pick what other buttons open", if (set > 0) "$set set" else null, { open("Remote buttons", SettingsPage.REMOTE_BUTTONS) }, rowFocus = rowFocus)
                        SettingsRow("TV's home app", "If your TV lets you choose one", onClick = onOpenHomeSettings)
                    }
                    SettingsColumn {
                        SettingsSection("TV guide")
                        SettingsRow("What you watch on", "Your apps and Freeview", if (appsInUse == 1) "1 app" else "$appsInUse apps", { open("What you watch on", SettingsPage.WATCHING) }, rowFocus = rowFocus)
                        SettingsRow("Channels", "Which ones show, and how many at once", onClick = { open("Channels", SettingsPage.CHANNELS) }, rowFocus = rowFocus)
                        SettingsRow("Where you live", "Changes the channel numbers", guideSettings.region.short, { choosingRegion = true })
                        SettingsRow("Update the TV guide", "It does this by itself too", if (refreshing) "Updating…" else null, onRefresh)
                        SettingsSection("Opens with")
                        providers.forEach { provider ->
                            val chosen = installedApps.firstOrNull { it.packageName == selections[provider.id] } ?: suggestedApps[provider.id]?.firstOrNull()
                            SettingsRow(
                                provider.channelsName, null,
                                if (provider.id in guideSettings.disabledProviderIds) "Hidden" else chosen?.label ?: "No app yet",
                                { rowFocus.returnTo(provider.channelsName); editing = provider }, rowFocus = rowFocus,
                            )
                        }
                    }
                }
            }
        }
        TopMenu(TopPage.SETTINGS, onOpenPage)
    }
}

private val TvRegion.short: String get() = if (this == TvRegion.ENGLAND_NI) "England or NI" else label

private val ProviderApp.channelsName: String
    get() = when (id) {
        ProviderId.BBC_IPLAYER -> "BBC channels"
        ProviderId.ITVX -> "ITV channels"
        else -> "$displayName channels"
    }

/** Which app a broadcaster's channels open in, and whether they're in the Guide at all. */
@Composable
private fun OpensWith(
    provider: ProviderApp,
    installedApps: List<InstalledTvApp>,
    automatic: InstalledTvApp?,
    chosen: String?,
    hidden: Boolean,
    onSelect: (String?) -> Unit,
    onToggleHidden: () -> Unit,
    onOpenPage: (TopPage) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    SubPage(provider.channelsName, "Automatic is usually right. If it opens the wrong app, pick the one you want.", onOpenPage) {
        TwoColumns(
            left = {
                SettingsRow("Automatic", automatic?.label ?: "No app found on this TV", onClick = { onSelect(null) }, selected = chosen == null, requestInitialFocus = true)
                SettingsRow("In the TV guide", if (hidden) "Its channels are hidden" else "Its channels are there with the rest", if (hidden) "Hidden" else "Showing", onToggleHidden)
            },
            right = {
                installedApps.forEach { app ->
                    SettingsRow(app.label, null, onClick = { onSelect(app.packageName) }, selected = chosen == app.packageName, height = 42.dp)
                }
            },
        )
    }
}
