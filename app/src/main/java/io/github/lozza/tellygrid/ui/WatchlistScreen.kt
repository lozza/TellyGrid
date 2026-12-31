package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.FavouriteAiring
import io.github.lozza.tellygrid.data.FavouriteShow
import io.github.lozza.tellygrid.data.FavouriteSource
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideReminder
import io.github.lozza.tellygrid.data.nextAiring
import io.github.lozza.tellygrid.data.progressAt
import io.github.lozza.tellygrid.data.sameProgramme
import io.github.lozza.tellygrid.playback.InstalledTvApp
import kotlinx.coroutines.delay
import java.time.Instant

/** Something on the Watchlist: a saved show, a reminder, or a show with a reminder set. */
private class Saved(
    val show: FavouriteShow?,
    val airing: FavouriteAiring?,
    val reminder: GuideReminder?,
    val card: Show,
    val feature: Feature,
)

private const val WATCHLIST_FIRST_ROW = 309

/** Every saved show and reminder: what's on or coming up first, then what is in an app. */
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
    /** Sets a reminder, or cancels it if there is one. */
    onReminder: (GuideReminder) -> Unit,
    onShowInGuide: (GuideReminder) -> Unit,
    onOpenPage: (TopPage) -> Unit,
) {
    val now by rememberCurrentMinute()
    var optionsKey by remember { mutableStateOf<String?>(null) }
    val appsByPackage = remember(installedApps) { installedApps.associateBy { it.packageName } }

    fun saved(show: FavouriteShow?, airing: FavouriteAiring?, reminder: GuideReminder?): Saved {
        val key = show?.key ?: "reminder:${reminder?.channelId}:${reminder?.programmeId}"
        val channel = airing?.channel ?: guideChannels.firstOrNull { it.id == (show?.channelId ?: reminder?.channelId) }
        val title = show?.title ?: reminder?.programmeTitle?.ifBlank { null } ?: "Reminder"
        val starts = airing?.programme?.startsAt ?: reminder?.let { Instant.ofEpochMilli(it.startsAtEpochMillis) }
        val app = show?.packageName?.let(appsByPackage::get)
        val times = when {
            airing?.onNow == true -> "On now until ${timeOfDay(airing.programme.endsAt)}"
            starts != null -> dayAndTime(starts, now) + (airing?.let { " to ${timeOfDay(it.programme.endsAt)}" } ?: "")
            show?.source == FavouriteSource.APP -> if (app == null) "${show.subtitle ?: "The app"} isn't on this TV any more" else "In ${app.label}"
            show?.source == FavouriteSource.BBC_IPLAYER -> "On BBC iPlayer"
            else -> "Not in the TV guide right now"
        }
        val artwork = airing?.programme?.imageUri ?: show?.artworkUri
        val open = { if (show != null) onOpenFavourite(show) else if (reminder != null) onShowInGuide(reminder) }
        val card = Show(
            key = key, title = title,
            caption = when {
                airing?.onNow == true || starts == null -> times
                else -> dayAndTime(starts, now)
            },
            artworkUri = artwork, logoUri = channel?.logoUri, number = channel?.number?.takeIf { channel.logoUri == null },
            progress = airing?.takeIf { it.onNow }?.programme?.progressAt(now),
            onOpen = open, onOptions = { optionsKey = key },
            onRecord = show?.let { { onRemoveFavourite(it) } },
        )
        return Saved(
            show, airing, reminder, card,
            Feature(
                key, title, airing?.programme?.synopsis.orEmpty(), artwork, channel?.logoUri, times, card.progress,
                airing?.takeIf { it.onNow }?.let { timeLeft(it.programme, now) }, card,
                note = if (reminder != null) "You'll get a reminder" else null,
            ),
        )
    }

    val rows = remember(favourites, reminders, guideChannels, appsByPackage, now) {
        val waiting = reminders.filter { it.startsAtEpochMillis > now.toEpochMilli() }.toMutableList()
        val shows = favourites.map { show ->
            val airing = show.nextAiring(guideChannels, now)
            val reminder = airing?.let { found -> waiting.firstOrNull { it.sameProgramme(GuideReminder.forProgramme(found.channel, found.programme)) } }
            if (reminder != null) waiting -= reminder
            saved(show, airing, reminder)
        }
        val alone = waiting.map { reminder ->
            val channel = guideChannels.firstOrNull { it.id == reminder.channelId }
            val programme = channel?.programmes?.firstOrNull { it.id == reminder.programmeId }
            saved(null, if (channel != null && programme != null) FavouriteAiring(channel, programme, onNow = false) else null, reminder)
        }
        fun Saved.starts() = airing?.programme?.startsAt?.toEpochMilli() ?: reminder?.startsAtEpochMillis
        val (dated, undated) = (shows + alone).partition { it.starts() != null }
        val (guide, apps) = undated.partition { it.show?.source == FavouriteSource.GUIDE }
        listOf("Coming up" to dated.sortedBy { it.starts() }, "In your apps" to apps, "Not on at the moment" to guide).filter { it.second.isNotEmpty() }
    }
    val all = rows.flatMap { it.second }

    all.firstOrNull { it.card.key == optionsKey }?.let { item ->
        val airing = item.airing
        OptionsPanel(item.card.title, onDismiss = { optionsKey = null }, detail = item.feature.line, picture = item.card.artworkUri?.let { uri -> { PanelPicture(uri) } }) {
            OptionRow(if (airing?.onNow == true || airing == null && item.reminder == null) "Watch" else "More about this", { optionsKey = null; item.card.onOpen() }, initialFocus = true)
            val reminder = item.reminder ?: airing?.takeIf { !it.onNow }?.let { GuideReminder.forProgramme(it.channel, it.programme) }
            if (reminder != null) {
                OptionRow(if (item.reminder != null) "Cancel reminder" else "Remind me", { optionsKey = null; onReminder(reminder) }, mark = ButtonGreen)
                OptionRow("Show in the TV guide", { optionsKey = null; onShowInGuide(reminder) })
            }
            item.show?.let { show -> OptionRow("Remove from Watchlist", { optionsKey = null; onRemoveFavourite(show) }, mark = ButtonRed) }
        }
    }

    val first = remember { FocusRequester() }
    val menu = remember { FocusRequester() }
    val empty = all.isEmpty()
    LaunchedEffect(empty) { if (!empty) first.requestWhenReady() }
    var highlighted by remember { mutableStateOf<String?>(null) }
    // The card that was highlighted has been removed, so move to one that's left.
    LaunchedEffect(all.size) {
        if (!empty && highlighted != null && all.none { it.card.key == highlighted }) {
            delay(50)
            first.requestWhenReady()
        }
    }

    Box(Modifier.fillMaxSize().background(GuideBackground)) {
        if (empty) {
            EmptyWatchlist { onOpenPage(TopPage.GUIDE) }
            TopMenu(TopPage.FAVOURITES, onOpenPage, selectedRequester = menu)
            return@Box
        }
        val listState = rememberLazyListState()
        val travel = with(LocalDensity.current) { 300.dp.toPx() }
        val spec = with(LocalDensity.current) { remember(this) { UnderTheMenu(RowTop.toPx()) } }
        val chosen = all.firstOrNull { it.card.key == highlighted } ?: all.first()
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            LazyColumn(
                state = listState, contentPadding = PaddingValues(bottom = 60.dp),
                modifier = Modifier.fillMaxSize().onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyUp || event.key != Key.ProgramGreen) return@onKeyEvent false
                    (chosen.reminder ?: chosen.airing?.takeIf { !it.onNow }?.let { GuideReminder.forProgramme(it.channel, it.programme) })?.let(onReminder)
                    true
                },
            ) {
                rows.forEachIndexed { index, (title, items) ->
                    val row: @Composable (Modifier) -> Unit = { modifier ->
                        CardRow(items, key = { it.card.key }, glowHeight = PictureHeight, modifier = modifier, onFocused = { highlighted = it.card.key }) { i, item, card ->
                            ShowCard(item.card, card.then(if (index == 0 && i == 0) Modifier.focusRequester(first) else Modifier))
                        }
                    }
                    if (index == 0) item(key = "top") {
                        Box(Modifier.fillMaxWidth().height(500.dp).scrollsAsOne()) {
                            var shown by remember { mutableStateOf(chosen.card.key) }
                            LaunchedEffect(chosen.card.key) { if (shown != chosen.card.key) delay(200); shown = chosen.card.key }
                            val feature = (all.firstOrNull { it.card.key == shown } ?: chosen).feature
                            FeaturePicture(feature, side = false)
                            FeatureText(feature, side = false, large = 40f, modifier = Modifier.offset(y = (-22).dp))
                            RowHeading(title, Modifier.offset(Edge, (WATCHLIST_FIRST_ROW - 3).dp))
                            row(Modifier.offset(y = (WATCHLIST_FIRST_ROW + 26).dp))
                        }
                    } else homeRow(title, title) { row(Modifier) }
                }
                if (!status.isNullOrBlank()) item(key = "status") { Text(status, color = PaperMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = Edge)) }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(MenuBackingHeight)
                .fades { if (listState.firstVisibleItemIndex > 0) 1f else (listState.firstVisibleItemScrollOffset / travel).coerceAtMost(1f) }
                .drawBehind { drawRect(GuideMenuBacking) },
        )
        TopMenu(TopPage.FAVOURITES, onOpenPage, selectedRequester = menu)
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(46.dp).background(GuideFootBacking))
        KeyBar(Modifier.align(Alignment.BottomStart).padding(start = Edge, end = Edge, bottom = 19.dp), ok = if (chosen.airing?.onNow == true || chosen.feature.progress != null) "OK to watch" else "OK to open") {
            if (chosen.show != null) KeyHint(ButtonRed, "Remove")
            if (chosen.reminder != null) KeyHint(ButtonGreen, "Cancel reminder") else if (chosen.airing?.onNow == false) KeyHint(ButtonGreen, "Remind me")
            KeyHint(ButtonBlue, "More")
        }
    }
}

@Composable
private fun EmptyWatchlist(onOpenGuide: () -> Unit) {
    Column(Modifier.offset(Edge, 190.dp)) {
        Box(Modifier.size(40.dp, 34.dp).drawBehind {
            val left = 9.dp.toPx()
            val width = 22.dp.toPx()
            val height = 28.dp.toPx()
            val top = 2.dp.toPx()
            drawPath(
                Path().apply {
                    moveTo(left, top); lineTo(left + width, top); lineTo(left + width, top + height)
                    lineTo(left + width / 2, top + height - 7.dp.toPx()); lineTo(left, top + height); close()
                },
                Violet, style = Stroke(1.8.dp.toPx()),
            )
        })
        BigTitle("Nothing saved yet", 42f, Modifier.padding(top = 16.dp, bottom = 8.dp))
        Text("See something you fancy in the TV guide? Hold OK on it to save it here.", color = PaperSoft, fontSize = 14.sp)
        LookButton("Open the TV guide", onOpenGuide, Modifier.padding(top = 18.dp), initialFocus = true)
    }
}
