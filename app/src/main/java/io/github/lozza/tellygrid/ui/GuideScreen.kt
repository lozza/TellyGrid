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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import io.github.lozza.tellygrid.data.ProviderRegistry
import java.util.Locale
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

private val Quiet = Color(0xFFD5CDE1)
private val LaterText = Color(0xFFD8D0E4)
private val OnNowFill = Brush.verticalGradient(listOf(Color(0x45D6B4FF), Color(0x2ED6B4FF)))
private val LaterFill = Color(0x1AD6B4FF)
private val ChannelFill = Color(0x94100B18)
private val ChannelFillSelected = Color(0xE6100B18)
/** The channel names and the gap after them. */
internal val stationWidth = 152.dp
internal val rowGap = 3.dp
internal val guideWindowLength: Duration = Duration.ofHours(2)
private val zone: ZoneId = ZoneId.systemDefault()
internal val guideTimeFormat = DateTimeFormatter.ofPattern("HH:mm").withZone(zone)
private val dayFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.UK)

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
    settings: GuideSettings,
    onOpenFilter: () -> Unit,
    onClearFilters: () -> Unit,
    position: GuidePosition,
    onMoved: (channelId: String?, programmeId: String?, windowStartEpochMillis: Long) -> Unit,
    onProgrammeDetails: (GuideChannel, Programme) -> Unit,
    onToggleFavouriteChannel: (GuideChannel) -> Unit,
    onHideChannel: (GuideChannel) -> Unit,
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
    val filterFocus = remember { FocusRequester() }
    val menuFocus = remember { FocusRequester() }
    var gridFocused by remember { mutableStateOf(false) }
    var firstRow by remember(position) { mutableIntStateOf(position.firstRow ?: (moves.channelIndex(cursor) - 1).coerceAtLeast(0)) }
    DisposableEffect(position) { onDispose { position.firstRow = firstRow } }
    val rows = if (settings.density == GuideDensity.COMPACT) 8 else 6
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

    // What OK was held on, or the blue button pressed for.
    var showingOptions by remember { mutableStateOf(false) }
    fun openSelected() {
        when {
            typed.isNotEmpty() -> goToTyped()
            channel == null -> onClearFilters()
            cursor.onChannelName -> showingOptions = true
            programme == null -> Unit
            else -> onProgrammeSelected(channel, programme)
        }
    }
    fun openOptions() {
        if (channel != null) showingOptions = true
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
            ProgrammeAction.MORE -> openOptions()
        }
    }

    fun onGridKey(event: KeyEvent): Boolean {
        if (isColouredButton(event.nativeKeyEvent.keyCode)) {
            if (event.type == KeyEventType.KeyUp) actions.forKey(event.nativeKeyEvent.keyCode)?.let { perform(it) }
            return true
        }
        if (event.type == KeyEventType.KeyUp) {
            when (event.key) {
                Key.Info, Key.Menu -> openOptions()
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
            Key.DirectionUp -> if (!go(moves.vertical(cursor, -1))) runCatching { filterFocus.requestFocus() }
            Key.ChannelUp, Key.PageUp -> go(moves.vertical(cursor, -(rows - 1)))
            Key.ChannelDown, Key.PageDown -> go(moves.vertical(cursor, rows - 1))
            Key.MediaFastForward -> go(moves.toTime(cursor, cursor.windowStart.plus(guideWindowLength)))
            Key.MediaRewind -> go(moves.toTime(cursor, cursor.windowStart.minus(guideWindowLength)))
            else -> return false
        }
        // Handled even when there is nowhere to go, or the highlight would jump somewhere else.
        return true
    }

    if (showingOptions && channel != null) GuideOptions(
        channel = channel,
        programme = programme.takeUnless { cursor.onChannelName },
        now = now,
        actions = actions,
        isFavouriteChannel = channel.id in settings.favouriteChannelIds,
        onWatch = { programme?.let { onProgrammeSelected(channel, it) } },
        onAction = { perform(it) },
        onDetails = { programme?.let { onProgrammeDetails(channel, it) } },
        onToggleFavouriteChannel = { onToggleFavouriteChannel(channel) },
        onHideChannel = { onHideChannel(channel) },
        onDismiss = { showingOptions = false },
    )

    Box(Modifier.fillMaxSize().background(GuideBackground)) {
        // Waits for the highlight to rest, so flying through the Guide doesn't fetch every picture.
        FadedPicture(programme?.imageUri.takeUnless { cursor.onChannelName }, 620.dp, 240.dp, Modifier.align(Alignment.TopEnd), settleMillis = 250)
        MenuShade(Color(0xFF1B1227))
        ProgrammePanel(channel, programme, cursor.onChannelName, now)
        val note = startingSoon?.let { "Your reminder: ${it.programmeTitle} is on ${it.channelName} at ${guideTimeFormat.format(Instant.ofEpochMilli(it.startsAtEpochMillis))}" } ?: status
        if (note != null) Text(
            note, color = VioletSoft, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 209.dp, end = Edge).widthIn(max = 520.dp),
        )
        Column(Modifier.fillMaxSize().padding(start = Edge, end = Edge, top = 203.dp)) {
            DayNames(
                dates = dates,
                selected = cursor.windowStart.atZone(zone).toLocalDate(),
                today = today,
                focus = dayFocus,
                onUp = { runCatching { menuFocus.requestFocus() }.isSuccess },
                onDown = { runCatching { filterFocus.requestFocus() }.isSuccess },
                onSelected = { date ->
                    go(moves.toTime(cursor, if (date == today) now else timelineStartForGuideDate(date, zone)))
                    runCatching { gridFocus.requestFocus() }
                },
            )
            Row(Modifier.padding(top = 12.5.dp).fillMaxWidth().height(27.dp)) {
                Box(Modifier.width(stationWidth)) {
                    QuietTab(
                        settings.filterName, selected = false, onClick = onOpenFilter,
                        modifier = Modifier.focusRequester(filterFocus).onPreviewKeyEvent { event ->
                            event.type == KeyEventType.KeyDown && when (event.key) {
                                Key.DirectionUp -> runCatching { dayFocus.requestFocus() }.isSuccess
                                Key.DirectionDown -> runCatching { gridFocus.requestFocus() }.isSuccess
                                Key.DirectionLeft, Key.DirectionRight -> true
                                else -> false
                            }
                        },
                    )
                }
                TimeLabels(cursor.windowStart, now)
            }
            // One thing to highlight, not hundreds: the grid works out where each press goes and
            // draws it, so there is no hunting for the nearest tile and nothing to get lost.
            BoxWithConstraints(
                Modifier
                    .height(225.dp)
                    .fillMaxWidth()
                    .focusRequester(gridFocus)
                    .onFocusChanged { gridFocused = it.isFocused }
                    .dpadOkPress({ openSelected() }, { openOptions() })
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
                            active = gridFocused && !showingOptions,
                            favouriteShowKeys = favouriteShowKeys,
                            onPicked = { item, chosen -> pick(item, chosen) },
                        )
                    }
                }
                if (typed.isNotEmpty()) TypedNumber(typed, channels, Modifier.align(Alignment.Center))
            }
            ButtonBar(actions, okDoes(channel, programme, cursor.onChannelName, now), Modifier.padding(top = 16.dp).height(14.dp))
        }
        TopMenu(TopPage.GUIDE, onOpenPage, selectedRequester = menuFocus, modifier = Modifier.onDown { runCatching { dayFocus.requestFocus() }.isSuccess })
    }
}

/** Everything that can be done with a programme, or with its channel when the channel's name is highlighted. */
@Composable
internal fun GuideOptions(
    channel: GuideChannel,
    programme: Programme?,
    now: Instant,
    actions: List<ProgrammeAction>,
    isFavouriteChannel: Boolean,
    onWatch: () -> Unit,
    onAction: (ProgrammeAction) -> Unit,
    onDetails: () -> Unit,
    onToggleFavouriteChannel: () -> Unit,
    onHideChannel: () -> Unit,
    onDismiss: () -> Unit,
) {
    fun choose(action: () -> Unit) {
        onDismiss()
        action()
    }
    if (programme == null) {
        OptionsPanel(channel.name, onDismiss, detail = listOf("Number ${channel.number}", channel.providerLabel).filter { it != channel.name }.joinToString(", ")) {
            OptionRow("Watch now", { choose(onWatch) }, initialFocus = true)
            OptionRow(if (isFavouriteChannel) "Take off favourites" else "Favourite channel", { choose(onToggleFavouriteChannel) })
            OptionRow("Hide this channel", { choose(onHideChannel) })
        }
        return
    }
    val later = programme.startsAt.isAfter(now)
    OptionsPanel(
        programme.title, onDismiss,
        detail = if (programme.hasTimes) "${channel.name}, ${if (later) dayAndTime(programme.startsAt, now) else timeOfDay(programme.startsAt)} to ${timeOfDay(programme.endsAt)}" else channel.name,
        picture = programme.imageUri?.let { uri -> { PanelPicture(uri) } },
    ) {
        if (!later) OptionRow("Watch now", { choose(onWatch) }, initialFocus = true)
        val offered = actions.filter { it != ProgrammeAction.MORE }.sortedByDescending { it == ProgrammeAction.REMIND || it == ProgrammeAction.CANCEL_REMINDER }
        offered.forEachIndexed { index, action ->
            OptionRow(action.label, { choose { onAction(action) } }, mark = action.colour, initialFocus = later && index == 0)
        }
        OptionRow("More about this", { choose(onDetails) }, initialFocus = later && offered.isEmpty())
        OptionRow("Hide this channel", { choose(onHideChannel) })
    }
}

/** What pressing OK will do, said in the corner. */
internal fun okDoes(channel: GuideChannel?, programme: Programme?, onChannelName: Boolean, now: Instant): String? = when (val target = channel?.playback) {
    null -> null
    is PlaybackTarget.Unavailable -> null
    else -> when {
        onChannelName -> "OK for channel options"
        programme == null -> null
        programme.opensDetailsAt(now) -> "OK to see more"
        target is PlaybackTarget.PublishedChannel -> "OK to watch in ${target.appLabel}"
        target is PlaybackTarget.ProviderHandoff && (programme.contentUri != null || target.channelUri == null && target.terrestrialLcn == null) ->
            "OK to open ${target.provider.displayName}"
        else -> "OK to watch"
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
    Box(Modifier.fillMaxSize()) {
        drawn.forEach { index ->
            val item = channels[index]
            key(item.id) {
                val selected = index == selectedIndex
                val waiting = index < topRow || index >= topRow + rows
                // Only the row being left and the row being entered have anything to redraw. The
                // highlighted one goes on top, so its glow falls on the channels either side.
                Box(
                    Modifier.zIndex(if (selected) 1f else 0f).offset(y = (rowHeight + rowGap) * (index - topRow))
                        .graphicsLayer { alpha = if (waiting) 0f else 1f },
                ) {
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

internal fun Modifier.onDown(action: () -> Boolean): Modifier = onPreviewKeyEvent { event ->
    event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown && action()
}

@Composable
private fun GridMessage(title: String, detail: String?) {
    Column(Modifier.padding(top = 30.dp)) {
        BigTitle(title, 26f, lines = 1)
        if (detail != null) Text(detail, color = PaperSoft, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
internal fun TypedNumber(typed: String, channels: List<GuideChannel>, modifier: Modifier) {
    val match = remember(typed, channels) { typed.toIntOrNull()?.let { number -> channels.firstOrNull { it.number == number } } }
    Row(
        modifier.clip(LookShape).background(Color(0xF2100B18)).padding(horizontal = 26.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(typed, color = Paper, fontSize = 46.sp, letterSpacing = (-1.5).sp, fontWeight = FontWeight.ExtraLight)
        if (match != null) Text(match.name, color = VioletSoft, fontSize = 20.sp, modifier = Modifier.padding(start = 18.dp))
    }
}

/** A name that can be picked, with the menu's violet line under the one that's showing. */
@Composable
internal fun QuietTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val bright = selected || focused
    Text(
        label,
        color = if (bright) Paper else Color(0xFFCFC7DC),
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = if (bright) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .drawBehind {
                if (focused) drawRoundRect(
                    TabGlow, topLeft = Offset(-7.dp.toPx(), 0f), size = Size(size.width + 14.dp.toPx(), size.height),
                    cornerRadius = CornerRadius(LookCorner.toPx()),
                )
                if (bright) drawRect(
                    if (focused) Paper else Violet, topLeft = Offset(0f, size.height - 1.5.dp.toPx()), size = Size(size.width, 1.5.dp.toPx()),
                )
            }
            .padding(top = 3.dp, bottom = 5.5.dp),
    )
}

private val TabGlow = Brush.verticalGradient(listOf(Color(0x148B5CFF), Color(0x8C8B5CFF)))

/** A plain Row (not LazyRow) so every day is always there to be highlighted. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun DayNames(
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
        Modifier.focusGroup()
            .onPreviewKeyEvent { event ->
                event.type == KeyEventType.KeyDown && when (event.key) {
                    Key.DirectionUp -> onUp()
                    Key.DirectionDown -> onDown()
                    else -> false
                }
            },
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        dates.forEach { date -> key(date.toEpochDay()) {
            QuietTab(
                when (date) {
                    today -> "Today"
                    today.plusDays(1) -> "Tomorrow"
                    else -> date.format(dayFormatter)
                },
                selected = date == selected,
                onClick = { onSelected(date) },
                modifier = Modifier
                    .then(if (date == focusOn) Modifier.focusRequester(focus) else Modifier)
                    // There's nothing beyond either end, so don't let it wander off to the menu.
                    .focusProperties {
                        if (date == dates.first()) left = FocusRequester.Cancel
                        if (date == dates.last()) right = FocusRequester.Cancel
                    },
            )
        } }
    }
}

/** What is highlighted: its name, when it's on and what it's about. */
@Composable
private fun ProgrammePanel(channel: GuideChannel?, programme: Programme?, onChannelName: Boolean, now: Instant) {
    if (channel == null) return
    Column(Modifier.padding(start = Edge, top = 74.dp).width(560.dp)) {
        ProgrammeLine(
            channel,
            if (onChannelName) listOfNotNull("Number ${channel.number}", channel.providerLabel.takeIf { it != channel.name })
            else listOfNotNull(
                programme?.takeIf { it.hasTimes }?.let { "${timeOfDay(it.startsAt)} to ${timeOfDay(it.endsAt)}" },
                programme?.takeIf { it.hasTimes && it.isOnAt(now) }?.let { timeLeft(it, now) },
                programme?.episodeLabel?.takeIf(String::isNotBlank),
            ),
        )
        GuideTitle(if (onChannelName) channel.name else programme?.title ?: channel.name, Modifier.padding(top = 4.dp, bottom = 5.dp))
        Text(
            text = when {
                onChannelName -> "Press OK to make it a favourite or hide it"
                programme == null || !programme.isListed -> "Nothing listed for this time"
                else -> programme.synopsis
            },
            color = PaperSoft, fontSize = 12.5.sp, lineHeight = 17.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(400.dp),
        )
    }
}

/** The channel's logo, then the times and so on. */
@Composable
internal fun ProgrammeLine(channel: GuideChannel, words: List<String>, modifier: Modifier = Modifier) {
    val logo by rememberRemoteImage(channel.logoUri, maxWidth = 200)
    Row(modifier.height(26.dp), verticalAlignment = Alignment.CenterVertically) {
        val picture = logo
        if (picture != null) Image(picture, channel.name, Modifier.padding(end = 14.dp).height(25.dp).widthIn(max = 74.dp), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart)
        else Text(channel.name, color = Paper, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(end = 14.dp))
        words.forEach { Text(it, color = Color(0xFFE3DCEE), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 14.dp)) }
    }
}

/** One line, in smaller lettering for a longer name. */
@Composable
internal fun GuideTitle(title: String, modifier: Modifier = Modifier) {
    val size = when { title.length <= 22 -> 39f; title.length <= 34 -> 31f; else -> 24f }
    Text(
        title, color = Paper, fontSize = size.sp, lineHeight = 44.sp, letterSpacing = (-0.037f * size).sp, fontWeight = FontWeight.Light,
        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier,
    )
}

/** The half hours along the top, and a line up to the time it is now. */
@Composable
internal fun TimeLabels(windowStart: Instant, now: Instant) {
    val nowAt = windowFraction(now, windowStart)
    BoxWithConstraints(
        Modifier.fillMaxSize().drawBehind {
            if (nowAt == null) return@drawBehind
            val y = size.height - 6.5.dp.toPx()
            val x = size.width * nowAt
            drawLine(Violet, Offset(0f, y), Offset(x, y), 1.5.dp.toPx())
            drawCircle(NowGlow, 7.dp.toPx(), Offset(x, y))
            drawCircle(Paper, 3.dp.toPx(), Offset(x, y))
        },
    ) {
        repeat(4) { index ->
            Text(
                timeOfDay(windowStart.plusSeconds(index * 1800L)), color = Quiet, fontSize = 11.5.sp, lineHeight = 15.sp,
                modifier = Modifier.offset(x = maxWidth * (index / 4f), y = 3.dp),
            )
        }
    }
}

private val NowGlow = Color(0x59A98BFF)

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
                val picked = selected && !onChannelName && programme.id == selectedProgrammeId
                ProgrammeTile(
                    programme = programme,
                    live = programme.isOnAt(now),
                    isFavourite = favouriteShowKeys.isNotEmpty() && remember(programme) { favouriteKeyForGuide(programme.title) } in favouriteShowKeys,
                    selected = picked,
                    highlighted = picked && active,
                    // Always the true length: a minimum width made short programmes cover the next one.
                    width = gridWidth * (to - from) - (if (to < 1f) 2.dp else 0.dp),
                    tall = height >= 32.dp,
                    modifier = Modifier.offset(x = gridWidth * from).pointerInput(programme.id) {
                        detectTapGestures { onPicked(programme) }
                    },
                )
            } }
            if (visible.isEmpty()) {
                val highlighted = active && !onChannelName
                Box(
                    Modifier.fillMaxSize().highlight { highlighted }
                        .drawBehind { val corner = CornerRadius(LookCorner.toPx()); if (highlighted) drawRoundRect(OptionFocused, cornerRadius = corner) else drawRoundRect(LaterFill, cornerRadius = corner) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { Text("Nothing listed", color = if (highlighted) Paper else PaperMuted, fontSize = 11.5.sp) }
            }
        }
    }
}

@Composable
private fun ChannelName(channel: GuideChannel, selected: Boolean, highlighted: Boolean, playing: Boolean) {
    val logo by rememberRemoteImage(channel.logoUri, maxWidth = 200)
    Row(
        modifier = Modifier
            .padding(end = 8.dp)
            .width(stationWidth - 8.dp)
            .fillMaxHeight()
            .highlight { highlighted }
            .drawBehind {
                val corner = CornerRadius(LookCorner.toPx())
                if (highlighted) drawRoundRect(OptionFocused, cornerRadius = corner)
                else drawRoundRect(if (selected) ChannelFillSelected else ChannelFill, cornerRadius = corner)
                if (selected && !highlighted || playing) drawRoundRect(if (playing) Paper else Violet, size = Size(2.dp.toPx(), size.height), cornerRadius = CornerRadius(1.dp.toPx()))
            }
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = channel.number.toString(),
            color = if (selected) Paper else Color(0xFFCFC7DC),
            // Longer numbers would wrap at full size: 402, or TiviMate's 2000 and up.
            fontSize = when { channel.number > 999 -> 12.sp; channel.number > 99 -> 13.sp; else -> 15.sp },
            fontWeight = FontWeight.Light,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(29.dp),
        )
        val picture = logo
        if (picture != null) Box(Modifier.width(54.dp).fillMaxHeight().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            Image(picture, channel.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else Text(
            text = channel.name,
            color = Paper,
            // Smaller for a long name, or one long word that would be split in two.
            fontSize = if (channel.name.length > 18 || channel.name.split(' ').any { it.length > 10 }) 10.sp else 12.sp,
            lineHeight = 12.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProgrammeTile(
    programme: Programme,
    live: Boolean,
    isFavourite: Boolean,
    selected: Boolean,
    highlighted: Boolean,
    width: Dp,
    tall: Boolean,
    modifier: Modifier,
) {
    val narrow = width < 60.dp
    val room = width - (if (narrow) 9.dp else 18.dp) - (if (isFavourite) 11.dp else 0.dp)
    // Near enough to tell whether a name fits without having to measure every one.
    val fits = 6.2.dp * programme.title.length <= room
    val longestWord = remember(programme.title) { programme.title.split(' ', '-').maxOf { it.length } }
    // Over two lines rather than cut short, unless that would split a word such as "Midsomer".
    val twoLines = tall && !fits && width < 110.dp && (if (narrow) 5.4.dp else 6.dp) * longestWord <= room
    Column(
        modifier = modifier
            .zIndex(if (highlighted) 1f else 0f)
            .width(width.coerceAtLeast(2.dp))
            .fillMaxHeight()
            .drawWithContent {
                // Where the highlight will come back to when it's up in the menu.
                if (highlighted) drawGlow(Offset.Zero, size)
                val corner = CornerRadius(LookCorner.toPx())
                if (highlighted) drawRoundRect(OptionFocused, cornerRadius = corner)
                else if (live) drawRoundRect(OnNowFill, cornerRadius = corner)
                else drawRoundRect(LaterFill, cornerRadius = corner)
                if (!highlighted && size.width > 2 * corner.x) drawRect(
                    if (live) Color(0x29FFFFFF) else Color(0x14FFFFFF), topLeft = Offset(corner.x, 0f), size = Size(size.width - 2 * corner.x, 0.5.dp.toPx()),
                )
                drawContent()
                if (highlighted) drawOutline(Offset.Zero, size) else if (selected) drawOutline(Offset.Zero, size, Violet)
            }
            .padding(start = if (narrow) 6.dp else 10.dp, end = if (narrow) 3.dp else 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        // Too short for readable text: the words above name it when it's highlighted.
        if (width < 38.dp) return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = programme.title,
                color = if (live || highlighted) Paper else LaterText,
                fontSize = if (narrow) 10.sp else if (twoLines) 11.sp else 12.sp,
                lineHeight = if (narrow) 12.sp else if (twoLines) 13.5.sp else 14.sp,
                // The same weight highlighted or not, so moving only repaints and never lays text out again.
                fontWeight = FontWeight.Medium,
                maxLines = if (twoLines) 2 else 1,
                softWrap = twoLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            // A red dot, to match the red button, for a show on the Watchlist.
            if (isFavourite) Box(Modifier.padding(start = 6.dp).size(5.dp).clip(CircleShape).background(if (highlighted) Paper else ButtonRed))
        }
        if (tall && !twoLines && programme.hasTimes) Text(
            text = if (room >= 74.dp) "${timeOfDay(programme.startsAt)} to ${timeOfDay(programme.endsAt)}" else timeOfDay(programme.startsAt),
            color = if (highlighted) Color(0xFFEFE8FF) else PaperMuted,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

/** Stand-in entries, such as TiviMate's, span days, so their start and end mean nothing. */
internal val Programme.hasTimes: Boolean
    get() = isListed && Duration.between(startsAt, endsAt) < Duration.ofHours(24)

/** "Films", "Channels on NOW" or "Films on NOW", over the channel names. */
private val GuideSettings.filterName: String
    get() {
        val app = providerFilter?.let { id -> (ProviderRegistry.all + ProviderRegistry.freeview).firstOrNull { it.id == id }?.displayName }
        return when {
            app == null -> filter.label
            filter == GuideFilter.ALL -> "On $app"
            else -> "${filter.label} on $app"
        }
    }
