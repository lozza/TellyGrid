package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.lozza.tellygrid.data.ProviderRegistry
import io.github.lozza.tellygrid.data.knownTvPackages
import io.github.lozza.tellygrid.playback.InstalledTvApp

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

internal fun homeAppsFor(installedApps: List<InstalledTvApp>, order: List<String>): List<InstalledTvApp> {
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

/** Keeps what is highlighted clear of the menu above it, with room for its row's name, and the foot of the page. */
@OptIn(ExperimentalFoundationApi::class)
internal class KeepInView(private val top: Float, private val bottom: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
        offset < top -> offset - top
        offset + size > containerSize - bottom -> offset + size - containerSize + bottom
        else -> 0f
    }
}

/** What OK held on an app offers, on Home as well as here. */
@Composable
internal fun AppOptionsPanel(
    app: InstalledTvApp,
    onHome: Boolean,
    /** Null for an app that doesn't add anything to Watch next. */
    inWatchNext: Boolean?,
    onOpen: () -> Unit,
    onHomeChanged: (Boolean) -> Unit,
    onMove: () -> Unit,
    onToggleWatchNext: () -> Unit,
    onInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    OptionsPanel(app.label, onDismiss, picture = { AppImage(app) }) {
        OptionRow("Open", { onDismiss(); onOpen() }, initialFocus = true)
        OptionRow(if (onHome) "Take off Home" else "Put on Home", { onDismiss(); onHomeChanged(!onHome) })
        if (onHome) OptionRow("Move", { onDismiss(); onMove() })
        if (inWatchNext != null) OptionRow(if (inWatchNext) "Leave out of Watch next" else "Show in Watch next", { onDismiss(); onToggleWatchNext() })
        OptionRow("App info", { onDismiss(); onInfo() })
    }
}

/** Every app on the TV: the ones on Home first, in the same order, then the rest. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherAppsScreen(
    installedApps: List<InstalledTvApp>,
    /** Left off Home, but still listed here. */
    unusedPackages: Set<String>,
    appOrder: List<String>,
    onAppOrderChanged: (List<String>) -> Unit,
    /** The app being moved along the row, if any. */
    moving: String?,
    onMovingChanged: (String?) -> Unit,
    onLaunchApp: (InstalledTvApp) -> Unit,
    onAppOptions: (InstalledTvApp) -> Unit,
    onOpenPage: (TopPage) -> Unit,
) {
    val onHome = remember(installedApps, unusedPackages, appOrder) { homeAppsFor(installedApps.filter { it.packageName !in unusedPackages }, appOrder) }
    val others = remember(installedApps, onHome) {
        val shown = onHome.map { it.packageName }.toSet()
        // Streaming apps first, as those are what a TV is mostly for.
        orderLauncherApps(installedApps.filterNot { it.packageName in shown }, emptyList()).sortedBy { !isHomeStreamingApp(it) }
    }
    // Kept in step here, as a saved order takes a moment to come back and a held button won't wait.
    var order by remember(onHome) { mutableStateOf(onHome) }
    fun moveBy(step: Int) {
        val from = order.indexOfFirst { it.packageName == moving }
        val to = from + step
        if (from < 0 || to !in order.indices) return
        val moved = order.map { it.packageName }.move(from, to)
        order = orderLauncherApps(order, moved)
        onAppOrderChanged(moved)
    }
    BackHandler(enabled = moving != null) { onMovingChanged(null) }

    val firstApp = remember { FocusRequester() }
    val movingApp = remember { FocusRequester() }
    val first = (order + others).firstOrNull()?.packageName
    LaunchedEffect(first != null) { if (first != null) (if (moving != null) movingApp else firstApp).requestWhenReady() }
    val spec = with(LocalDensity.current) { remember(this) { KeepInView(106.dp.toPx(), 60.dp.toPx()) } }

    Box(Modifier.fillMaxSize().background(PageBackground)) {
        val grid = rememberLazyGridState()
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            LazyVerticalGrid(
                state = grid,
                columns = GridCells.Fixed(5),
                modifier = Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                    if (moving == null) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) when (event.key) {
                        Key.DirectionLeft -> moveBy(-1)
                        Key.DirectionRight -> moveBy(1)
                        Key.DirectionUp -> moveBy(-5)
                        Key.DirectionDown -> moveBy(5)
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> return@onPreviewKeyEvent true
                        else -> return@onPreviewKeyEvent false
                    } else if (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter) onMovingChanged(null)
                    true
                },
                horizontalArrangement = Arrangement.spacedBy(CardGap),
                verticalArrangement = Arrangement.spacedBy(CardGap),
                contentPadding = PaddingValues(start = Edge, end = Edge, top = 76.dp, bottom = 60.dp),
            ) {
                listOf("On Home" to order, (if (order.isEmpty()) "Your apps" else "More apps") to others).filter { it.second.isNotEmpty() }.forEachIndexed { index, (title, apps) ->
                    item(key = title, span = { GridItemSpan(maxLineSpan) }) { RowHeading(title, Modifier.padding(top = if (index == 0) 0.dp else 26.dp, bottom = 0.dp)) }
                    items(apps, key = { it.packageName }) { app ->
                        AppTile(
                            app, { onLaunchApp(app) }, onOptions = { onAppOptions(app) }, glow = true,
                            modifier = Modifier.fillMaxWidth()
                                .then(if (app.packageName == first) Modifier.focusRequester(firstApp) else Modifier)
                                .then(if (app.packageName == moving) Modifier.focusRequester(movingApp) else Modifier)
                                .graphicsLayer { alpha = if (moving == null || moving == app.packageName) 1f else 0.45f },
                        )
                    }
                }
            }
        }
        val travel = with(LocalDensity.current) { 40.dp.toPx() }
        Box(
            Modifier.fillMaxWidth().height(MenuBackingHeight)
                .fades { if (grid.firstVisibleItemIndex > 0) 1f else (grid.firstVisibleItemScrollOffset / travel).coerceAtMost(1f) }
                .background(MenuBacking),
        )
        TopMenu(TopPage.APPS, onOpenPage, menuUsable = moving == null)
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(60.dp).background(FootBacking))
        KeyBar(
            Modifier.align(Alignment.BottomStart).padding(start = Edge, end = Edge, bottom = 19.dp),
            ok = if (moving != null) "OK when it's in the right place" else "OK to open",
        ) { if (moving == null) KeyHint(ButtonBlue, "More, or hold OK") else KeyHint(Violet, "Left and Right to move it") }
    }
}
