package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideCursor
import io.github.lozza.tellygrid.data.GuideDensity
import io.github.lozza.tellygrid.data.GuideFilter
import io.github.lozza.tellygrid.data.GuideMoves
import io.github.lozza.tellygrid.data.GuidePosition
import io.github.lozza.tellygrid.data.GuideReminder
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.ProgrammeAction
import io.github.lozza.tellygrid.data.channelIndexForNumber
import io.github.lozza.tellygrid.data.favouriteKeyForGuide
import io.github.lozza.tellygrid.data.guideStripDates
import io.github.lozza.tellygrid.data.halfHourOf
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.data.opensDetailsAt
import io.github.lozza.tellygrid.data.programmeActions
import io.github.lozza.tellygrid.data.sameProgramme
import io.github.lozza.tellygrid.data.timelineStartForGuideDate
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val Ink = Color(0xFF21162E)
private val InkRaised = Color(0xFF422E4E)
private val InkGone = Color(0xFF35253F)
private val InkQuiet = Color(0xFF18131F)
private val Paper = Color(0xFFF7F3FF)
private val Muted = Color(0xFFB4A9CC)
private val Signal = Color(0xFFA88CFF)
private val FocusRed = Color(0xFFFF365B)
private val FocusGone = Color(0xFFD92A4C)
private val Live = Color(0xFFFFB52E)
private val RecordDotRed = Color(0xFFE8173A)
private val TileShape = RoundedCornerShape(3.dp)
internal val stationWidth = 200.dp
internal val rowGap = 3.dp
internal val guideWindowLength: Duration = Duration.ofHours(2)
private val zone: ZoneId = ZoneId.systemDefault()
internal val guideTimeFormat = DateTimeFormatter.ofPattern("HH:mm").withZone(zone)
private val dayFormatter = DateTimeFormatter.ofPattern("EEE d")

@Composable
fun GuideScreen(
    channels: List<GuideChannel>,
    loading: Boolean,
    /** Not a single channel this TV can open, rather than a filter with none. */
    nothingToWatch: Boolean,
    /** Only when something needs saying. */
    status: String?,
    onProgrammeSelected: (GuideChannel, Programme) -> Unit,
    onOpenPage: (TopPage) -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    settings: GuideSettings,
    onOpenFilter: () -> Unit,
    onClearFilters: () -> Unit,
    position: GuidePosition,
    onMoved: (channelId: String?, programmeId: String?, windowStartEpochMillis: Long) -> Unit,
    onProgrammeDetails: (GuideChannel, Programme) -> Unit,
    favouriteShowKeys: Set<String> = emptySet(),
    onToggleFavouriteShow: (GuideChannel, Programme) -> Unit = { _, _ -> },
    onToggleReminder: (GuideChannel, Programme) -> Unit = { _, _ -> },
) {
    val now by rememberCurrentMinute()
    val moves = remember(channels, now) { GuideMoves(channels, now, guideWindowLength) }
    var moved by remember(position) {
        val start = position.windowStartEpochMillis?.let(Instant::ofEpochMilli) ?: halfHourOf(now)
        mutableStateOf(GuideCursor(start, position.channelId, position.programmeId, aim = maxOf(start, now)))
    }
    // Worked out again as channels arrive and time passes, so it always points at something real.
    val cursor = remember(moves, moved) { moves.settle(moved) }
    val channel = moves.channel(cursor)
    val programme = moves.programme(cursor)
    fun go(to: GuideCursor?): Boolean {
        if (to == null) return false
        moved = to
        onMoved(to.channelId, to.programmeId, to.windowStart.toEpochMilli())
        return true
    }

    val today = now.atZone(zone).toLocalDate()
    val dates = remember(today, channels) { guideStripDates(today, channels, zone) }
    val startingSoon = remember(settings.reminders, now) {
        val from = now.toEpochMilli()
        settings.reminders.filter { it.startsAtEpochMillis in (from + 1)..(from + 30 * 60_000) }.minByOrNull { it.startsAtEpochMillis }
    }

    val gridFocus = remember { FocusRequester() }
    val dayFocus = remember { FocusRequester() }
    val menuFocus = remember { FocusRequester() }
    var gridFocused by remember { mutableStateOf(false) }
    var firstRow by remember(position) { mutableIntStateOf(position.firstRow ?: (moves.channelIndex(cursor) - 1).coerceAtLeast(0)) }
    DisposableEffect(position) { onDispose { position.firstRow = firstRow } }
    val rows = if (settings.density == GuideDensity.COMPACT) 9 else 7
    val selectedIndex = moves.channelIndex(cursor)
    val topRow = topRowFor(selectedIndex, firstRow, rows, channels.size)
    SideEffect { firstRow = topRow }
    LaunchedEffect(Unit) { gridFocus.requestWhenReady() }

    // Digits typed on the remote, acted on after a moment's pause like any TV.
    var typed by remember { mutableStateOf("") }
    fun goToTyped() {
        typed.toIntOrNull()?.let { channelIndexForNumber(channels, it) }?.let { go(moves.toChannel(cursor, it).copy(onChannelName = false)) }
        typed = ""
    }
    // Lambdas, not ::references: Compose takes two references to the same function as equal, and
    // would hold on to the first, with the cursor as it was back then.
    val currentGoToTyped by rememberUpdatedState { goToTyped() }
    LaunchedEffect(typed) {
        if (typed.isNotEmpty()) {
            delay(1_300)
            currentGoToTyped()
        }
    }

    fun openSelected() {
        when {
            typed.isNotEmpty() -> goToTyped()
            channel == null -> onClearFilters()
            programme == null -> Unit
            cursor.onChannelName -> onProgrammeDetails(channel, programme)
            else -> onProgrammeSelected(channel, programme)
        }
    }
    fun openDetails() {
        if (channel != null && programme != null) onProgrammeDetails(channel, programme)
    }

    val actions = if (channel == null || cursor.onChannelName) emptyList() else programmeActions(
        programme = programme,
        now = now,
        hasReminder = programme != null && settings.reminders.any { it.sameProgramme(GuideReminder.forProgramme(channel, programme)) },
        onWatchlist = programme != null && favouriteKeyForGuide(programme.title) in favouriteShowKeys,
    )
    fun perform(action: ProgrammeAction) {
        if (channel == null) return
        when (action) {
            ProgrammeAction.REMIND, ProgrammeAction.CANCEL_REMINDER -> programme?.let { onToggleReminder(channel, it) }
            ProgrammeAction.ADD_TO_WATCHLIST, ProgrammeAction.REMOVE_FROM_WATCHLIST -> programme?.let { onToggleFavouriteShow(channel, it) }
            ProgrammeAction.MORE -> openDetails()
        }
    }

    fun onGridKey(event: KeyEvent): Boolean {
        if (isColouredButton(event.nativeKeyEvent.keyCode)) {
            if (event.type == KeyEventType.KeyUp) actions.forKey(event.nativeKeyEvent.keyCode)?.let { perform(it) }
            return true
        }
        if (event.type == KeyEventType.KeyUp) {
            when (event.key) {
                Key.Info, Key.Menu -> openDetails()
                // The Record button does the same as red, as it's the one people reach for.
                Key.MediaRecord -> actions.forKey(android.view.KeyEvent.KEYCODE_PROG_RED)?.let { perform(it) }
                else -> return false
            }
            return true
        }
        if (event.type != KeyEventType.KeyDown) return false
        event.typedDigit?.let { digit ->
            typed = (typed + digit).takeLast(4).trimStart('0')
            return true
        }
        when (event.key) {
            Key.DirectionRight -> go(moves.later(cursor))
            Key.DirectionLeft -> go(moves.earlier(cursor))
            Key.DirectionDown -> go(moves.vertical(cursor, 1))
            Key.DirectionUp -> if (!go(moves.vertical(cursor, -1))) runCatching { dayFocus.requestFocus() }
            Key.ChannelUp, Key.PageUp -> go(moves.vertical(cursor, -(rows - 1)))
            Key.ChannelDown, Key.PageDown -> go(moves.vertical(cursor, rows - 1))
            Key.MediaFastForward -> go(moves.toTime(cursor, cursor.windowStart.plus(guideWindowLength)))
            Key.MediaRewind -> go(moves.toTime(cursor, cursor.windowStart.minus(guideWindowLength)))
            else -> return false
        }
        // Handled even when there is nowhere to go, or the highlight would jump somewhere else.
        return true
    }

    Column(Modifier.fillMaxSize().background(ScreenBackgroundDark)) {
        Box(Modifier.onDown { runCatching { dayFocus.requestFocus() }.isSuccess }) {
            TopMenu(TopPage.GUIDE, onOpenPage, selectedRequester = menuFocus, slim = true) {
                GuideButton(settings.headerFilterLabel, onOpenFilter)
                Spacer(Modifier.width(8.dp))
                RefreshButton(refreshing, onRefresh)
                Spacer(Modifier.width(16.dp))
            }
        }
        Column(Modifier.weight(1f).padding(start = 28.dp, end = 28.dp, bottom = 9.dp)) {
            ProgrammePanel(channel, programme, cursor.onChannelName, status, startingSoon, now)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().height(28.dp)) {
                DayChips(
                    dates = dates,
                    selected = cursor.windowStart.atZone(zone).toLocalDate(),
                    today = today,
                    focus = dayFocus,
                    onUp = { runCatching { menuFocus.requestFocus() }.isSuccess },
                    onDown = { runCatching { gridFocus.requestFocus() }.isSuccess },
                    onSelected = { date ->
                        go(moves.toTime(cursor, if (date == today) now else timelineStartForGuideDate(date, zone)))
                        runCatching { gridFocus.requestFocus() }
                    },
                )
                TimeLabels(cursor.windowStart, now)
            }
            Spacer(Modifier.height(4.dp))
            // One thing to highlight, not hundreds: the grid works out where each press goes and
            // draws it, so there is no hunting for the nearest tile and nothing to get lost.
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .focusRequester(gridFocus)
                    .onFocusChanged { gridFocused = it.isFocused }
                    .dpadOkPress({ openSelected() }, { openDetails() })
                    .onKeyEvent { onGridKey(it) }
                    .focusable()
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = listOfNotNull(
                            channel?.name,
                            programme?.title,
                            programme?.takeIf { it.hasTimes }?.let { guideTimeFormat.format(it.startsAt) },
                        ).joinToString(", ").ifEmpty { "TV guide" }
                    },
            ) {
                when {
                    loading -> GridMessage("Loading the TV guide…", null)
                    nothingToWatch -> GridMessage("There's nothing to watch here yet", "Press OK to choose what you watch on")
                    channels.isEmpty() -> GridMessage("No channels match that filter", "Press OK to show them all")
                    else -> {
                        // Shared out exactly, so there is never half a channel at the bottom.
                        val rowHeight = (maxHeight - rowGap * (rows - 1)) / rows
                        val gridWidth = maxWidth - stationWidth
                        val pick by rememberUpdatedState { picked: GuideChannel, chosen: Programme ->
                            if (picked.id == channel?.id && chosen.id == programme?.id) onProgrammeSelected(picked, chosen)
                            else {
                                runCatching { gridFocus.requestFocus() }
                                go(GuideCursor(cursor.windowStart, picked.id, chosen.id, aim = maxOf(chosen.startsAt, cursor.windowStart)))
                            }
                        }
                        ChannelGrid(
                            channels = channels,
                            cursor = cursor,
                            selectedIndex = selectedIndex,
                            topRow = topRow,
                            rows = rows,
                            now = now,
                            rowHeight = rowHeight,
                            gridWidth = gridWidth,
                            active = gridFocused,
                            favouriteShowKeys = favouriteShowKeys,
                            onPicked = { item, chosen -> pick(item, chosen) },
                        )
                    }
                }
                if (typed.isNotEmpty()) TypedNumber(typed, channels, Modifier.align(Alignment.Center))
            }
            ButtonBar(actions, Modifier.height(20.dp).padding(start = 8.dp, top = 5.dp))
        }
    }
}

/** Scrolls by whole channels, keeping one more in view beyond the highlighted one. */
internal fun topRowFor(selected: Int, firstRow: Int, rows: Int, channels: Int): Int = when {
    selected <= firstRow -> selected - 1
    selected >= firstRow + rows - 1 -> selected - rows + 2
    else -> firstRow
}.coerceIn(0, (channels - rows).coerceAtLeast(0))

/** The channels and what's on them, for the Guide and for the smaller one over live TV. */
@Composable
internal fun ChannelGrid(
    channels: List<GuideChannel>,
    cursor: GuideCursor,
    selectedIndex: Int,
    topRow: Int,
    rows: Int,
    now: Instant,
    rowHeight: Dp,
    gridWidth: Dp,
    active: Boolean,
    favouriteShowKeys: Set<String>,
    onPicked: (GuideChannel, Programme) -> Unit,
    /** The channel being watched, which gets a mark beside its number. */
    playingId: String? = null,
) {
    // The channels just off the top and bottom are drawn up while nothing else is
    // happening, so the press that brings one on screen only has to show it.
    var restedAt by remember { mutableIntStateOf(-1) }
    LaunchedEffect(topRow, channels, rows) {
        delay(60)
        restedAt = topRow
    }
    val drawn = remember(topRow, restedAt, rows, channels.size) {
        val waiting = if (restedAt < 0) emptyList() else listOf(restedAt - 1, restedAt + rows)
        (waiting + (topRow until topRow + rows)).filter { it in channels.indices }.distinct().sorted()
    }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        drawn.forEach { index ->
            val item = channels[index]
            key(item.id) {
                val selected = index == selectedIndex
                // Only the row being left and the row being entered have anything to redraw.
                Box(Modifier.offset(y = (rowHeight + rowGap) * (index - topRow))) {
                    ChannelRow(
                        channel = item,
                        windowStart = cursor.windowStart,
                        now = now,
                        height = rowHeight,
                        gridWidth = gridWidth,
                        selected = selected,
                        selectedProgrammeId = if (selected) cursor.programmeId else null,
                        onChannelName = selected && cursor.onChannelName,
                        active = selected && active,
                        playing = item.id == playingId,
                        favouriteShowKeys = favouriteShowKeys,
                        onPicked = { chosen -> onPicked(item, chosen) },
                    )
                }
            }
        }
    }
}

internal val KeyEvent.typedDigit: Char?
    get() = when (val code = nativeKeyEvent.keyCode) {
        in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 -> '0' + (code - android.view.KeyEvent.KEYCODE_0)
        in android.view.KeyEvent.KEYCODE_NUMPAD_0..android.view.KeyEvent.KEYCODE_NUMPAD_9 -> '0' + (code - android.view.KeyEvent.KEYCODE_NUMPAD_0)
        else -> null
    }

private fun Modifier.onDown(action: () -> Boolean): Modifier = onPreviewKeyEvent { event ->
    event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown && action()
}

@Composable
private fun GridMessage(title: String, detail: String?) {
    Column(Modifier.padding(24.dp)) {
        Text(title, color = Paper, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (detail != null) Text(detail, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
internal fun TypedNumber(typed: String, channels: List<GuideChannel>, modifier: Modifier) {
    val match = remember(typed, channels) { typed.toIntOrNull()?.let { number -> channels.firstOrNull { it.number == number } } }
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(InkQuiet.copy(alpha = 0.96f))
            .border(2.dp, Signal, RoundedCornerShape(8.dp))
            .padding(horizontal = 26.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(typed, color = Paper, fontSize = 38.sp, fontWeight = FontWeight.Black)
        if (match != null) Text(match.name, color = Signal, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 18.dp))
    }
}

/** A plain Row (not LazyRow) so every day is always there to be highlighted. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun DayChips(
    dates: List<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    focus: FocusRequester,
    onUp: () -> Boolean,
    onDown: () -> Boolean,
    onSelected: (LocalDate) -> Unit,
) {
    val focusOn = selected.takeIf { it in dates } ?: dates.firstOrNull()
    Row(
        Modifier.width(stationWidth).fillMaxHeight().focusGroup()
            .onPreviewKeyEvent { event ->
                event.type == KeyEventType.KeyDown && when (event.key) {
                    Key.DirectionUp -> onUp()
                    Key.DirectionDown -> onDown()
                    else -> false
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dates.forEach { date -> key(date.toEpochDay()) {
            var focused by remember { mutableStateOf(false) }
            Text(
                when (date) {
                    today -> "TODAY"
                    today.plusDays(1) -> "TOMORROW"
                    else -> date.format(dayFormatter).uppercase()
                },
                color = if (focused || date == selected) Paper else Muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.3.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .then(if (date == focusOn) Modifier.focusRequester(focus) else Modifier)
                    // There's nothing beyond either end, so don't let it wander off to the menu.
                    .focusProperties {
                        if (date == dates.first()) left = FocusRequester.Cancel
                        if (date == dates.last()) right = FocusRequester.Cancel
                    }
                    .clip(TileShape)
                    .background(if (focused) FocusRed else if (date == selected) InkQuiet else Color.Transparent)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { onSelected(date) }
                    .focusable()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        } }
    }
}

/** What is highlighted: its name, when it's on and what it's about. */
@Composable
private fun ProgrammePanel(
    channel: GuideChannel?,
    programme: Programme?,
    onChannelName: Boolean,
    status: String?,
    startingSoon: GuideReminder?,
    now: Instant,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(90.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(PanelBackground),
    ) {
        Column(Modifier.weight(1f).padding(start = 18.dp, end = 18.dp, top = 7.dp)) {
            Text(
                text = if (onChannelName) channel?.name.orEmpty() else programme?.title ?: channel?.name.orEmpty(),
                color = Paper,
                fontSize = 22.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 2.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (channel != null) Text(
                    text = if (onChannelName) listOfNotNull("Number ${channel.number}", channel.providerLabel.takeIf { it != channel.name }).joinToString("  ·  ") else listOfNotNull(
                        channel.name,
                        programme?.takeIf { it.hasTimes }?.let { "${guideTimeFormat.format(it.startsAt)} to ${guideTimeFormat.format(it.endsAt)}" },
                        programme?.takeIf { it.hasTimes && it.isOnAt(now) }?.let { minutesLeft(it, now) },
                    ).joinToString("  ·  "),
                    color = Signal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (!onChannelName && !programme?.episodeLabel.isNullOrBlank()) {
                    Text("  ·  ${programme?.episodeLabel}", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(
                text = when {
                    onChannelName -> "Press OK to make it a favourite or hide it"
                    else -> programme?.synopsis?.takeIf { it.isNotBlank() } ?: if (programme == null && channel != null) "Nothing listed for this time" else ""
                },
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                // A reminder or a problem takes the second line.
                maxLines = if (startingSoon != null || status != null) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            val note = startingSoon?.let { "Your reminder: ${it.programmeTitle} is on ${it.channelName} at ${guideTimeFormat.format(Instant.ofEpochMilli(it.startsAtEpochMillis))}" } ?: status
            if (note != null) Text(note, color = Live, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ProgrammeArtwork(programme?.imageUri, channel?.logoUri, if (onChannelName) "CHANNEL OPTIONS  ›" else actionLabel(channel, programme, now))
    }
}

internal fun minutesLeft(programme: Programme, now: Instant): String {
    val minutes = Duration.between(now, programme.endsAt).toMinutes()
    return if (minutes < 1) "ending now" else if (minutes < 60) "$minutes min left" else "${minutes / 60}h ${minutes % 60}m left"
}

@Composable
private fun ProgrammeArtwork(imageUri: String?, logoUri: String?, action: String) {
    // Waits for the highlight to rest, so flying through the Guide doesn't fetch every picture.
    val image by rememberRemoteImage(imageUri, maxWidth = 480, settleMillis = 200)
    val logo by rememberRemoteImage(logoUri, maxWidth = 160)
    Box(Modifier.width(190.dp).fillMaxHeight()) {
        val picture = image
        if (picture != null) {
            Image(picture, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(ArtworkFade))
        } else logo?.let {
            Image(it, null, Modifier.fillMaxSize().padding(start = 50.dp, end = 50.dp, top = 12.dp, bottom = 34.dp), contentScale = ContentScale.Fit)
        }
        if (action.isNotEmpty()) Text(
            text = action,
            color = Ink,
            fontWeight = FontWeight.Black,
            fontSize = 10.sp,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(Signal)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        )
    }
}

@Composable
internal fun TimeLabels(windowStart: Instant, now: Instant) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val nowAt = windowFraction(now, windowStart)
        repeat(4) { index ->
            Text(
                text = guideTimeFormat.format(windowStart.plusSeconds(index * 1800L)),
                color = if (index == 0) Paper else Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterStart).offset(x = maxWidth * (index / 4f) + 8.dp),
            )
        }
        if (nowAt != null) Box(Modifier.align(Alignment.BottomStart).offset(x = maxWidth * nowAt - 4.dp).size(9.dp, 5.dp).clip(RoundedCornerShape(2.dp)).background(Live))
    }
}

/** How far across the grid [time] is, or null when it isn't on screen. */
private fun windowFraction(time: Instant, windowStart: Instant): Float? =
    (Duration.between(windowStart, time).toMillis() / guideWindowLength.toMillis().toFloat()).takeIf { it in 0f..1f }

@Composable
private fun ChannelRow(
    channel: GuideChannel,
    windowStart: Instant,
    now: Instant,
    height: Dp,
    gridWidth: Dp,
    selected: Boolean,
    selectedProgrammeId: String?,
    onChannelName: Boolean,
    active: Boolean,
    playing: Boolean,
    favouriteShowKeys: Set<String>,
    onPicked: (Programme) -> Unit,
) {
    val visible = remember(channel, windowStart) {
        val end = windowStart.plus(guideWindowLength)
        channel.programmes.filter { it.endsAt > windowStart && it.startsAt < end }
    }
    Row(Modifier.fillMaxWidth().height(height)) {
        ChannelName(channel, selected, highlighted = active && onChannelName, playing = playing)
        Box(Modifier.width(gridWidth).fillMaxHeight()) {
            visible.forEach { programme -> key(programme.id) {
                val from = windowFraction(programme.startsAt, windowStart) ?: 0f
                val to = windowFraction(programme.endsAt, windowStart) ?: 1f
                ProgrammeTile(
                    programme = programme,
                    live = programme.isOnAt(now),
                    gone = if (programme.isOnAt(now)) ((windowFraction(now, windowStart) ?: 0f) - from) / (to - from) else 0f,
                    isFavourite = favouriteShowKeys.isNotEmpty() && remember(programme) { favouriteKeyForGuide(programme.title) } in favouriteShowKeys,
                    selected = selected && !onChannelName && programme.id == selectedProgrammeId,
                    highlighted = active && !onChannelName && programme.id == selectedProgrammeId,
                    // Always the true length: a minimum width made short programmes cover the next one.
                    width = gridWidth * (to - from) - 2.dp,
                    twoLines = height >= 41.dp,
                    startsEarlier = programme.startsAt < windowStart,
                    modifier = Modifier.offset(x = gridWidth * from + 2.dp).pointerInput(programme.id) {
                        detectTapGestures { onPicked(programme) }
                    },
                )
            } }
            if (visible.isEmpty()) Box(
                Modifier.fillMaxSize().padding(start = 2.dp).clip(TileShape)
                    .background(if (active && !onChannelName) FocusRed else InkRaised.copy(alpha = 0.5f))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text("Nothing listed", color = if (active) Paper else Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ChannelName(channel: GuideChannel, selected: Boolean, highlighted: Boolean, playing: Boolean) {
    val logo by rememberRemoteImage(channel.logoUri, maxWidth = 160)
    Row(
        modifier = Modifier
            .width(stationWidth)
            .fillMaxHeight()
            .clip(TileShape)
            .background(if (highlighted) FocusRed else if (selected) InkRaised else InkQuiet)
            .drawBehind { if (playing) drawRect(Live, size = Size(4.dp.toPx(), size.height)) }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = channel.number.toString(),
            color = if (highlighted) Paper else Signal,
            // Longer numbers would wrap at full size: 402, or TiviMate's 2000 and up.
            fontSize = when { channel.number > 999 -> 13.sp; channel.number > 99 -> 15.sp; else -> 18.sp },
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(35.dp),
        )
        Box(Modifier.width(56.dp).fillMaxHeight().padding(horizontal = 3.dp, vertical = 3.dp), contentAlignment = Alignment.Center) {
            logo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        }
        Text(
            text = channel.name,
            color = Paper,
            // Smaller for a long name, or one long word that would be split in two.
            fontSize = if (channel.name.length > 18 || channel.name.split(' ').any { it.length > 9 }) 11.sp else 13.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 9.dp),
        )
    }
}

@Composable
private fun ProgrammeTile(
    programme: Programme,
    live: Boolean,
    /** How much of the part on screen has already been shown, from 0 to 1. */
    gone: Float,
    isFavourite: Boolean,
    selected: Boolean,
    highlighted: Boolean,
    width: Dp,
    twoLines: Boolean,
    startsEarlier: Boolean,
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .width(width.coerceAtLeast(2.dp))
            .fillMaxHeight()
            .clip(TileShape)
            .drawBehind {
                drawRect(if (highlighted) FocusRed else InkRaised)
                if (live) {
                    // The time that has gone is darker, with the line behind the writing, not through it.
                    drawRect(if (highlighted) FocusGone else InkGone, size = Size(size.width * gone, size.height))
                    drawRect(Live, topLeft = Offset(size.width * gone - 1.dp.toPx(), 0f), size = Size(2.dp.toPx(), size.height), alpha = 0.35f)
                }
            }
            // Where the highlight will come back to when it's up in the menu.
            .then(if (selected && !highlighted) Modifier.border(2.dp, Signal, TileShape) else Modifier)
            .padding(start = if (width < 80.dp) 5.dp else 11.dp, end = if (width < 80.dp) 1.dp else 8.dp, top = 2.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Too short for readable text: the panel above names it when it's highlighted.
        if (width < 38.dp) return@Column
        val narrow = width < 80.dp
        // Better one line cut short than "Midsome" over "r Murders".
        val longestWord = remember(programme.title) { programme.title.split(' ', '-').maxOf { it.length } }
        val splitsWord = (if (narrow) 6.dp else 7.5.dp) * longestWord > width - (if (narrow) 6.dp else 19.dp) - (if (isFavourite) 14.dp else 0.dp)
        Row {
            if (isFavourite) {
                // A red dot, to match the red button, for a show on the Watchlist. White when highlighted, as red on red would disappear.
                Box(Modifier.padding(top = 3.dp, end = 5.dp).size(9.dp).clip(CircleShape).background(if (highlighted) Paper else RecordDotRed))
            }
            Text(
                text = if (startsEarlier && !live && width > 110.dp) "‹ ${programme.title}" else programme.title,
                color = Paper,
                fontSize = if (narrow) 10.sp else 12.5.sp,
                lineHeight = if (narrow) 11.sp else 13.sp,
                // The same weight highlighted or not, so moving only repaints and never lays text out again.
                fontWeight = FontWeight.SemiBold,
                maxLines = if (twoLines && !splitsWord) 2 else 1,
                softWrap = !splitsWord,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!narrow && programme.hasTimes) Text(
            text = if (live) "until ${guideTimeFormat.format(programme.endsAt)}" else guideTimeFormat.format(programme.startsAt),
            color = if (highlighted) Paper else if (live) Live else Muted,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun GuideButton(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text = text,
        color = if (focused) Paper else Signal,
        fontWeight = FontWeight.Black,
        fontSize = 10.sp,
        letterSpacing = 0.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = 100.dp)
            .clip(TileShape)
            .background(if (focused) FocusRed else InkQuiet)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 11.dp, vertical = 8.dp),
    )
}

@Composable
private fun RefreshButton(refreshing: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Icon(
        Icons.Filled.Refresh,
        contentDescription = if (refreshing) "Updating the TV guide" else "Update the TV guide",
        tint = if (focused) Paper else if (refreshing) Live else Signal,
        modifier = Modifier
            .clip(TileShape)
            .background(if (focused) FocusRed else InkQuiet)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(6.dp)
            .size(16.dp),
    )
}

private val ScreenBackgroundDark = Brush.verticalGradient(listOf(Color(0xFF21162E), Color(0xFF2B1D37), Color(0xFF21162E)))
private val PanelBackground = Brush.horizontalGradient(listOf(Color(0xFF463052), Color(0xFF32223F)))
private val ArtworkFade = Brush.horizontalGradient(0f to Color(0xFF38274A), 0.4f to Color(0x6638274A), 1f to Color.Transparent)

private fun actionLabel(channel: GuideChannel?, programme: Programme?, now: Instant): String = when (val target = channel?.playback) {
    is PlaybackTarget.ProviderHandoff -> when {
        programme == null -> ""
        programme.opensDetailsAt(now) -> "MORE INFO  ›"
        programme.contentUri != null -> "OPEN EPISODE  ›"
        target.channelUri != null -> "WATCH LIVE  ›"
        target.terrestrialLcn != null -> "WATCH LIVE  ›"
        else -> "OPEN ${target.provider.displayName.uppercase()}  ›"
    }
    is PlaybackTarget.PublishedChannel -> "WATCH IN ${target.appLabel.uppercase()}  ›"
    is PlaybackTarget.Unavailable -> "UNAVAILABLE"
    null -> ""
}

/** Stand-in entries, such as TiviMate's, span days, so their start and end mean nothing. */
internal val Programme.hasTimes: Boolean
    get() = isListed && Duration.between(startsAt, endsAt) < Duration.ofHours(24)

private val GuideFilter.compactLabel: String
    get() = when (this) {
        GuideFilter.ALL -> "ALL"
        GuideFilter.FAVOURITES -> "FAV"
        GuideFilter.FREEVIEW -> "TV"
        GuideFilter.FAST -> "PLUTO TV"
        GuideFilter.TIVIMATE -> "TIVI"
        GuideFilter.ENTERTAINMENT -> "ENT"
        GuideFilter.MOVIES -> "FILMS"
        GuideFilter.SPORT -> "SPORT"
        GuideFilter.KIDS -> "KIDS"
        GuideFilter.NEWS -> "NEWS"
        GuideFilter.DOCUMENTARY -> "DOCS"
    }

private val GuideSettings.headerFilterLabel: String
    get() {
        val category = filter.compactLabel.takeUnless { filter == GuideFilter.ALL }
        val provider = providerFilter?.let {
            when (it.name) {
                "BBC_IPLAYER" -> "BBC"
                "ITVX" -> "ITVX"
                "CHANNEL_4" -> "C4"
                "FIVE" -> "5"
                "U" -> "U"
                "NOW" -> "NOW"
                "DISCOVERY_PLUS" -> "D+"
                "HBO_MAX" -> "HBO"
                "PLUTO_TV" -> "PLUTO"
                else -> "APP"
            }
        }
        return listOfNotNull(category, provider).joinToString("/").ifBlank { "FILTER" }
    }
