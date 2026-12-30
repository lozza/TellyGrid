package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.AppToGet
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.appsToGet
import io.github.lozza.tellygrid.playback.InstalledTvApp
import io.github.lozza.tellygrid.playback.TvApps
import io.github.lozza.tellygrid.playback.Tuner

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
    doneLabel: String,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val linked = remember(apps, settings.providerSelections) { linkedProviderApps(apps, settings.providerSelections) }
    val found = remember(apps, linked) {
        (apps.installed.filter(::isHomeStreamingApp) + linked.values).distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    val (free, others) = remember(apps, linked) { appsToGet(
            have = linked.keys,
            packages = apps.installed.map { it.packageName }.toSet(),
            labels = apps.installed.map { it.label }.toSet(),
        ).partition { it.free } }
    MaterialTheme(typography = TellyGridTypography) { ClearHighlights {
        Column(Modifier.fillMaxSize().background(ScreenBackground).padding(horizontal = 50.dp, vertical = 28.dp)) {
            Text("What do you watch?", color = ScreenPaper, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                if (found.isEmpty() && tuner.numbers.isEmpty() && apps.loaded) "You haven't got any TV apps yet. Any of these will get you started."
                else "These are already on your TV. Untick anything you don't use.",
                color = ScreenMuted, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val tiles = buildList<@Composable (Modifier) -> Unit> {
                    if (tuner.exists) add { modifier -> FreeviewTile(tuner, settings.usesAerial, onUsesAerial, onFindChannels, modifier) }
                    found.forEach { app ->
                        add { modifier ->
                            val used = app.packageName !in settings.unusedPackages
                            WatchingTile(app.label, null, used, { onAppUsed(app.packageName, !used) }, modifier) { AppThumbnail(app) }
                        }
                    }
                }
                TileRows(tiles)
                // Not until the TV has said what it has, or it would offer them all for a moment.
                if (apps.loaded) {
                    AppsToGet("Free apps you could add", free, onGetApp)
                    AppsToGet("More apps", others, onGetApp)
                }
            }
            Spacer(Modifier.height(16.dp))
            SetupButton(doneLabel, onDone, primary = true)
        }
    } }
}

@Composable
private fun AppsToGet(title: String, apps: List<AppToGet>, onGetApp: (AppToGet) -> Unit) {
    if (apps.isEmpty()) return
    Spacer(Modifier.height(18.dp))
    SettingsSection(title)
    Spacer(Modifier.height(8.dp))
    TileRows(apps.map { app -> { modifier -> WatchingTile(app.name, app.about, null, { onGetApp(app) }, modifier) } })
}

private const val TILES_ACROSS = 4

@Composable
private fun TileRows(tiles: List<@Composable (Modifier) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
    val hasChannels = tuner.numbers.isNotEmpty()
    WatchingTile(
        title = "Freeview",
        detail = when {
            hasChannels -> "${tuner.numbers.size} channels found"
            tuner.checked -> "Got an aerial? Find channels"
            else -> "Looking for channels…"
        },
        ticked = hasChannels && uses,
        onClick = { if (hasChannels) onUsesAerial(!uses) else onFindChannels() },
        modifier = modifier,
    )
}

/** [ticked] is null for an app that isn't on the TV yet. */
@Composable
private fun WatchingTile(
    title: String,
    detail: String?,
    ticked: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier,
    picture: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier.height(60.dp)
            .clip(RowShape)
            .background(if (focused) RowFocused else if (ticked == true) RowSelected else RowIdle)
            .then(if (focused) Modifier.border(2.dp, FocusRing, RowShape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .semantics { if (ticked != null) stateDescription = if (ticked) "Ticked" else "Not ticked" }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (picture != null) {
            picture()
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title, color = if (ticked == false && !focused) ScreenMuted else ScreenPaper,
                // A long word such as "discovery+" would otherwise be split in two.
                fontSize = if (title.split(' ').any { it.length > 9 }) 13.sp else 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = if (detail == null) 2 else 1, overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) Text(detail, color = if (focused) ScreenPaper else ScreenMuted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        if (ticked == null) {
            Text("GET", color = if (focused) ScreenPaper else ScreenAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        } else Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(4.dp))
                .background(if (ticked) ScreenAccent else Color.Transparent)
                .border(2.dp, if (ticked) ScreenAccent else ScreenMuted, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) { if (ticked) Text("✓", color = Color(0xFF21162E), fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black) }
    }
}

@Composable
private fun AppThumbnail(app: InstalledTvApp) {
    val picture by AppIcons.remember(app.packageName)
    Box(Modifier.width(62.dp).height(36.dp), contentAlignment = Alignment.Center) {
        picture?.let {
            Image(it.image, null, Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)), contentScale = if (it.isBanner) ContentScale.Crop else ContentScale.Fit)
        }
    }
}
