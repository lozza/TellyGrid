package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.ProviderApp
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideDensity
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.TvRegion
import io.github.lozza.tellygrid.playback.InstalledTvApp

@Composable
fun ProviderSetupScreen(
    providers: List<ProviderApp>,
    installedApps: List<InstalledTvApp>,
    suggestedApps: Map<ProviderId, List<InstalledTvApp>>,
    selections: Map<ProviderId, String>,
    channels: List<GuideChannel>,
    guideSettings: GuideSettings,
    onSelect: (ProviderId, String?) -> Unit,
    onProviderEnabledChanged: (ProviderId) -> Unit,
    onGuideDensityChanged: (GuideDensity) -> Unit,
    onShowAllChannelsChanged: (Boolean) -> Unit,
    onToggleHidden: (String) -> Unit,
    onOrderChanged: (List<String>) -> Unit,
    onResetOrder: () -> Unit,
    onRestoreHiddenChannels: () -> Unit,
    onRegionChanged: (TvRegion) -> Unit,
    /** Straight to "What you watch on", for someone with nothing to watch. */
    startWithWatching: Boolean,
    watchingSetup: @Composable (onBack: () -> Unit) -> Unit,
    homeOverrideEnabled: Boolean,
    onEnableHomeOverride: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenAndroidSettings: () -> Boolean,
    onOpenPage: (TopPage) -> Unit,
) {
    var editing by remember { mutableStateOf<ProviderApp?>(null) }
    var showingGuidePreferences by remember { mutableStateOf(false) }
    // Kept while a sub-page is open, so Back returns to the row that opened it.
    val listState = rememberLazyListState()
    val rowFocus = remember { RowFocus("Android TV settings") }
    var androidSettingsError by remember { mutableStateOf(false) }
    BackHandler(enabled = editing != null) { editing = null }

    if (showingGuidePreferences) {
        GuidePreferencesScreen(
            channels = channels,
            settings = guideSettings,
            onDensityChanged = onGuideDensityChanged,
            onShowAllChannelsChanged = onShowAllChannelsChanged,
            onToggleHidden = onToggleHidden,
            onOrderChanged = onOrderChanged,
            onResetOrder = onResetOrder,
            onRestoreHiddenChannels = onRestoreHiddenChannels,
            onBack = { showingGuidePreferences = false },
        )
        return
    }
    var showingAppUpdates by remember { mutableStateOf(false) }
    if (showingAppUpdates) {
        AppUpdateScreen(onBack = { showingAppUpdates = false })
        return
    }
    var showingRemoteButtons by remember { mutableStateOf(false) }
    if (showingRemoteButtons) {
        RemoteButtonsScreen(homeOverrideEnabled, onEnableHomeOverride, onBack = { showingRemoteButtons = false })
        return
    }

    var showingWatching by remember { mutableStateOf(startWithWatching) }
    if (showingWatching) {
        watchingSetup { showingWatching = false }
        return
    }

    Column(Modifier.fillMaxSize().background(ScreenBackground)) {
        val provider = editing
        if (provider == null) {
            TopMenu(TopPage.SETTINGS, onOpenPage)
        } else Column(Modifier.padding(start = 50.dp, end = 50.dp, top = 28.dp, bottom = 18.dp)) {
            ScreenTitle(
                "${provider.displayName.uppercase()} APP",
                "Automatic is usually right. If it opens the wrong app, pick the one you want.",
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 50.dp)) {

        if (androidSettingsError) {
            Text(
                "Your TV wouldn't open its settings from here. Try the Settings button on your remote.",
                color = Color(0xFFFFB4B4),
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(12.dp))
        }

        if (provider == null) {
            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp)) {
                item {
                    SetupRow(
                        title = "Android TV settings",
                        detail = "Wi-Fi, picture, sound and everything else on your TV",
                        onClick = { androidSettingsError = !onOpenAndroidSettings() },
                        rowFocus = rowFocus,
                    )
                }
                item {
                    SetupRow(
                        title = "App updates",
                        detail = appUpdateRowDetail(),
                        onClick = { rowFocus.returnTo("App updates"); showingAppUpdates = true },
                        rowFocus = rowFocus,
                    )
                }
                item { SettingsSection("Your remote") }
                item {
                    SetupRow(
                        title = "Home button",
                        detail = if (homeOverrideEnabled) "Opens TellyGrid"
                        else "Opens your TV's own home screen. Select to change it",
                        onClick = onEnableHomeOverride,
                    )
                }
                item {
                    SetupRow(
                        title = "Remote buttons",
                        detail = remoteButtonsRowDetail(),
                        onClick = { rowFocus.returnTo("Remote buttons"); showingRemoteButtons = true },
                        rowFocus = rowFocus,
                    )
                }
                item {
                    SetupRow(
                        title = "TV's home app",
                        detail = "If your TV lets you choose one, you can pick TellyGrid here",
                        onClick = onOpenHomeSettings,
                    )
                }
                item { SettingsSection("The Guide") }
                item {
                    SetupRow(
                        title = "What you watch on",
                        detail = "Your apps and Freeview. Untick what you don't use, or add something new",
                        onClick = { rowFocus.returnTo("What you watch on"); showingWatching = true },
                        rowFocus = rowFocus,
                    )
                }
                item {
                    SettingsRow(
                        title = "Where you live",
                        detail = "${guideSettings.region.label}. Changes the channel numbers, but BBC One and ITV1 still show London listings",
                        action = "CHANGE",
                        onClick = { onRegionChanged(guideSettings.region.next) },
                    )
                }
                item {
                    SetupRow(
                        title = "Guide preferences",
                        detail = "Which channels show, their order and how many fit on screen",
                        onClick = { rowFocus.returnTo("Guide preferences"); showingGuidePreferences = true },
                        rowFocus = rowFocus,
                    )
                }
                item { SettingsSection("Which app opens each service") }
                itemsIndexed(providers, key = { _, provider -> provider.id }) { _, provider ->
                    val selectedPackage = selections[provider.id]
                    val selectedLabel = installedApps.firstOrNull { it.packageName == selectedPackage }?.label
                    val automatic = suggestedApps[provider.id]?.firstOrNull()?.label
                    SetupRow(
                        title = provider.displayName,
                        detail = selectedLabel?.let { "$it (chosen)" }
                            ?: automatic?.let { "$it (automatic)" }
                            ?: "No app found. Select to pick one",
                        onClick = { rowFocus.returnTo(provider.displayName); editing = provider },
                        rowFocus = rowFocus,
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp)) {
                item {
                    val disabled = provider.id in guideSettings.disabledProviderIds
                    SetupRow(
                        title = if (disabled) "Show ${provider.displayName} in the Guide" else "Hide ${provider.displayName} from the Guide",
                        detail = if (disabled) "Its channels are hidden at the moment" else "You can bring its channels back here any time",
                        onClick = {
                            onProviderEnabledChanged(provider.id)
                            editing = null
                        },
                        requestInitialFocus = true,
                    )
                }
                item {
                    SetupRow(
                        title = "Automatic",
                        detail = suggestedApps[provider.id]?.joinToString { it.label } ?: "No app found",
                        onClick = {
                            onSelect(provider.id, null)
                            editing = null
                        },
                        requestInitialFocus = false,
                    )
                }
                items(installedApps, key = { it.packageName }) { app ->
                    SetupRow(
                        title = app.label,
                        detail = if (selections[provider.id] == app.packageName) "The one you chose" else "",
                        onClick = {
                            onSelect(provider.id, app.packageName)
                            editing = null
                        },
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun SetupRow(
    title: String,
    detail: String,
    onClick: () -> Unit,
    requestInitialFocus: Boolean = false,
    rowFocus: RowFocus? = null,
) = SettingsRow(title, detail, "SELECT", onClick, requestInitialFocus = requestInitialFocus, rowFocus = rowFocus)
