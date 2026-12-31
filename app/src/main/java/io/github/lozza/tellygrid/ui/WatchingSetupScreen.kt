package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.AppToGet
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.bundledTvPackages
import io.github.lozza.tellygrid.data.appsToGet
import io.github.lozza.tellygrid.playback.InstalledTvApp
import io.github.lozza.tellygrid.playback.Tuner
import io.github.lozza.tellygrid.playback.TvApps

/**
 * What TellyGrid found on this TV, ticked, for the owner to untick what they don't use. Part of
 * setting up a new install, and "What you watch on" in Settings.
 */
@Composable
fun WatchingSetupScreen(
    apps: TvApps,
    tuner: Tuner,
    settings: GuideSettings,
    onAppUsed: (packageName: String, used: Boolean) -> Unit,
    onUsesAerial: (Boolean) -> Unit,
    /** Asks to see the TV's channels, or opens its settings to tune them in. */
    onFindChannels: () -> Unit,
    onGetApp: (AppToGet) -> Unit,
    /** While setting up. In Settings there's nothing to continue to. */
    onContinue: (() -> Unit)?,
    onOpenPage: (TopPage) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val linked = remember(apps, settings.providerSelections) { linkedProviderApps(apps, settings.providerSelections) }
    val found = remember(apps, linked) { watchingApps(apps, linked) }
    val (free, others) = remember(apps, linked) {
        appsToGet(
            have = linked.keys,
            packages = apps.installed.map { it.packageName }.toSet(),
            labels = apps.installed.map { it.label }.toSet(),
        ).partition { it.free }
    }
    val nothingYet = found.isEmpty() && tuner.channels.isEmpty() && apps.loaded
    val tiles: @Composable ColumnScope.() -> Unit = {
        TileRows(
            buildList {
                if (tuner.exists) add { modifier -> FreeviewTile(tuner, settings.usesAerial, onUsesAerial, onFindChannels, modifier) }
                found.forEach { app ->
                    add { modifier ->
                        val used = app.packageName !in settings.unusedPackages
                        WatchingTile(app.label, null, used, { onAppUsed(app.packageName, !used) }, modifier, first = !tuner.exists && app == found.first())
                    }
                }
            },
        )
        // Not until the TV has said what it has, or it would offer them all for a moment.
        if (apps.loaded) {
            AppsToGet("Free apps you could add", free, onGetApp, first = nothingYet && !tuner.exists)
            AppsToGet("More apps", others, onGetApp, first = false)
        }
    }
    if (onContinue == null) SubPage("What you watch on", if (free.isEmpty() && others.isEmpty()) "Untick anything you don't use." else "Untick anything you don't use, or add something new.", onOpenPage) { ScrollingPage(content = tiles) }
    else SetupPage(
        "What do you watch?",
        if (nothingYet) "You haven't got any TV apps yet. Any of these will get you started." else "These are already on your TV. Untick anything you don't use.",
    ) {
        Box(Modifier.weight(1f)) { ScrollingPage(behind = Color(0xFF271A34), content = tiles) }
        LookButton("Continue", onContinue, Modifier.padding(start = Edge, top = 12.dp, bottom = 24.dp))
    }
}

/** Every app here that has something to watch. */
internal fun watchingApps(apps: TvApps, linked: Map<ProviderId, InstalledTvApp>): List<InstalledTvApp> =
    (apps.installed.filter { isHomeStreamingApp(it) || it.packageName in bundledTvPackages } + linked.values).distinctBy { it.packageName }.sortedBy { it.label.lowercase() }

@Composable
private fun AppsToGet(title: String, apps: List<AppToGet>, onGetApp: (AppToGet) -> Unit, first: Boolean) {
    if (apps.isEmpty()) return
    SettingsSection(title, Modifier.padding(top = 6.dp, bottom = 5.dp))
    TileRows(apps.map { app -> { modifier -> WatchingTile(app.name, app.about, null, { onGetApp(app) }, modifier, first = first && app == apps.first()) } })
}

private const val TILES_ACROSS = 3

@Composable
private fun TileRows(tiles: List<@Composable (Modifier) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        tiles.chunked(TILES_ACROSS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { tile -> tile(Modifier.weight(1f)) }
                repeat(TILES_ACROSS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FreeviewTile(tuner: Tuner, uses: Boolean, onUsesAerial: (Boolean) -> Unit, onFindChannels: () -> Unit, modifier: Modifier) {
    val hasChannels = tuner.channels.isNotEmpty()
    WatchingTile(
        title = "Freeview",
        detail = when {
            hasChannels -> "From your aerial"
            tuner.checked -> "Got an aerial? Find channels"
            else -> "Looking for channels…"
        },
        ticked = hasChannels && uses,
        onClick = { if (hasChannels) onUsesAerial(!uses) else onFindChannels() },
        modifier = modifier,
        first = true,
    )
}

/** [ticked] is null for an app that isn't on the TV yet. */
@Composable
private fun WatchingTile(title: String, detail: String?, ticked: Boolean?, onClick: () -> Unit, modifier: Modifier, first: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    if (first) LaunchedEffect(Unit) { requester.requestWhenReady() }
    Row(
        modifier.height(52.dp)
            .highlight { focused }
            .optionFill(focused)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .semantics { if (ticked != null) stateDescription = if (ticked) "Ticked" else "Not ticked" }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                title, color = if (ticked == false && !focused) PaperMuted else Paper, fontSize = 14.sp, lineHeight = 17.sp,
                fontWeight = FontWeight.Medium, maxLines = if (detail == null) 2 else 1, overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) Text(detail, color = if (focused) VioletSoft else PaperMuted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        if (ticked == null) Text("Get", color = if (focused) Paper else VioletSoft, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        else TickBox(ticked, focused)
    }
}

@Composable
private fun TickBox(ticked: Boolean, focused: Boolean) {
    Box(
        Modifier.size(20.dp).drawBehind {
            val corner = CornerRadius(3.dp.toPx())
            if (ticked) drawRoundRect(if (focused) Paper else Color(0xFF7B52F0), cornerRadius = corner)
            else drawRoundRect(Color(0x99FFFFFF), cornerRadius = corner, style = Stroke(1.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) { if (ticked) Tick(colour = if (focused) Color(0xFF6A3FE0) else Paper, size = 11.dp) }
}
