package io.github.lozza.tellygrid.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.R
import io.github.lozza.tellygrid.update.AppUpdater
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The pages in the main menu, in the order they appear. */
enum class TopPage(val label: String) {
    HOME("Home"), GUIDE("TV guide"), FAVOURITES("Watchlist"), APPS("Apps"), SEARCH("Search"), SETTINGS("Settings")
}

/** Logo, main menu and clock, the same on every page so the menu never moves. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun TopMenu(
    page: TopPage,
    onOpen: (TopPage) -> Unit,
    selectedRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
    /** Shown in place of the names on Home when its menu is down the side. */
    instead: (@Composable () -> Unit)? = null,
    menuUsable: Boolean = true,
    /** Choosing the page you're on opens it afresh, for getting out of a page inside it. */
    reopens: Boolean = false,
    /** Off where the page has a clock of its own. */
    clock: Boolean = true,
    extras: @Composable RowScope.() -> Unit = {},
) {
    val current = selectedRequester ?: remember { FocusRequester() }
    // In a layer of its own, so it is kept as it is while the page behind it moves.
    Row(modifier.fillMaxWidth().graphicsLayer { }.padding(start = Edge, end = Edge, top = 24.dp).height(32.dp)) {
        Brand()
        Spacer(Modifier.width(24.dp))
        // Coming up to the menu lands on the page you're on, not whichever name is nearest.
        if (instead != null) instead() else Row(
            Modifier.focusProperties { enter = { if (it == FocusDirection.Up || it == FocusDirection.Down) current else FocusRequester.Default } }
                .focusGroup(),
        ) {
            TopPage.entries.forEach { item ->
                TopMenuItem(
                    item, selected = item == page, usable = menuUsable,
                    modifier = if (item == page) Modifier.focusRequester(current) else Modifier,
                    onClick = { if (item != page || reopens) onOpen(item) },
                )
            }
        }
        Spacer(Modifier.weight(1f))
        extras()
        if (clock) PageClock()
    }
}

@Composable
private fun TopMenuItem(page: TopPage, selected: Boolean, usable: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bright = selected || focused
    Row(
        modifier
            .focusProperties { canFocus = usable }
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = usable, onClick = onClick)
            .focusable(usable)
            .drawBehind {
                // Room for the glow and line comes from the gap between names, 12 each side.
                val inset = 12.dp.toPx()
                val line = 1.5.dp.toPx()
                val bottom = size.height - 2.dp.toPx()
                if (focused) drawRoundRect(
                    MenuGlow, topLeft = Offset(inset - 7.dp.toPx(), 0f),
                    size = Size(size.width - 2 * (inset - 7.dp.toPx()), bottom), cornerRadius = CornerRadius(LookCorner.toPx()),
                )
                if (bright) drawRect(
                    if (focused) Paper else Violet, topLeft = Offset(inset, bottom - line), size = Size(size.width - 2 * inset, line),
                )
            }
            .padding(start = 12.dp, end = 12.dp, top = 6.5.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            // Keeps room for the bolder name, so the others don't shuffle along as you move.
            Text(page.label, color = Color.Transparent, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clearAndSetSemantics { })
            Text(
                page.label, color = if (bright) Paper else Color(0xFFD8D0E4), fontSize = 12.5.sp, lineHeight = 16.sp,
                fontWeight = if (bright) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false,
            )
        }
        if (page == TopPage.SETTINGS && AppUpdater.availableUpdate != null) UpdateDot()
    }
}

private val MenuGlow = Brush.verticalGradient(listOf(Color(0x148B5CFF), Color(0x8C8B5CFF)))
private val SideGlow = Brush.horizontalGradient(listOf(Color(0xB38B5CFF), Color(0x008B5CFF)))

/** A new version is waiting in Settings. */
@Composable
private fun UpdateDot() {
    Box(Modifier.padding(start = 5.dp).size(6.dp).clip(CircleShape).background(Color(0xFFFF4FB3)))
}

/** The same menu down the left of Home. [toContent] is where Right, and Down from the last name, go. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun SideMenu(
    onOpen: (TopPage) -> Unit,
    current: FocusRequester,
    usable: Boolean,
    /** Opened on purpose, rather than highlighted because the page had nothing else on it yet. */
    opened: Boolean,
    toContent: (down: Boolean) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var focusedPage by remember { mutableStateOf<TopPage?>(null) }
    val last = remember { FocusRequester() }
    var moved by remember { mutableStateOf(false) }
    Column(
        modifier.width(186.dp)
            // Up from the row below lands on the nearest name, so Down goes straight back.
            .focusProperties { enter = { if (it == FocusDirection.Up) last else if (it == FocusDirection.Down || it == FocusDirection.Left) current else FocusRequester.Default } }
            .onFocusChanged { if (!it.hasFocus) moved = false }
            .focusGroup()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val down = event.key == Key.DirectionDown && (focusedPage == TopPage.entries.last() || !opened && !moved)
                (down || event.key == Key.DirectionRight) && toContent(down) || false.also { moved = true }
            },
    ) {
        TopPage.entries.forEach { page ->
            val focused = focusedPage == page
            // The bar and big lettering follow the highlight, and sit on Home when it's elsewhere.
            val large = focused || focusedPage == null && page == TopPage.HOME
            Row(
                (if (page == TopPage.HOME) Modifier.focusRequester(current) else if (page == TopPage.entries.last()) Modifier.focusRequester(last) else Modifier)
                    .focusProperties { canFocus = usable }
                    .onFocusChanged { if (it.isFocused) focusedPage = page else if (focusedPage == page) focusedPage = null }
                    .clickable(enabled = usable) { if (page != TopPage.HOME) onOpen(page) else toContent(false) }
                    .focusable(usable)
                    .fillMaxWidth().height(38.dp)
                    .drawBehind {
                        if (focused) drawRect(SideGlow, topLeft = Offset(0f, 5.dp.toPx()), size = Size(size.width, 28.dp.toPx()))
                        if (large) drawRoundRect(
                            if (focused) Paper else Violet, topLeft = Offset(0f, (size.height - 23.dp.toPx()) / 2),
                            size = Size(2.5.dp.toPx(), 23.dp.toPx()), cornerRadius = CornerRadius(1.5.dp.toPx()),
                        )
                    }
                    .padding(start = 14.5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    page.label, color = if (large) Paper else Color(0xFFC6BDD6), fontSize = if (large) 23.sp else 18.sp, lineHeight = 28.sp,
                    letterSpacing = (-0.4).sp, fontWeight = if (large) FontWeight.Medium else FontWeight.Light, maxLines = 1, softWrap = false,
                )
                if (page == TopPage.SETTINGS && AppUpdater.availableUpdate != null) UpdateDot()
            }
        }
    }
}

/** A faint line between the side menu and the picture. */
/** Opens Home's menu, given what to go back to. Null on pages where the menu is always in reach. */
internal val LocalOpenMenu = staticCompositionLocalOf<((FocusRequester) -> Unit)?> { null }

/** For the first thing in a row: Left from here opens the menu. */
@Composable
internal fun Modifier.leftOpensMenu(): Modifier {
    val open = LocalOpenMenu.current ?: return this
    val here = remember { FocusRequester() }
    return focusRequester(here).onPreviewKeyEvent { event ->
        if (event.key != Key.DirectionLeft) return@onPreviewKeyEvent false
        // Held down, Left stops at the start of the row.
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) open(here)
        true
    }
}

@Composable
internal fun MenuDivider(modifier: Modifier) {
    Box(
        modifier.width(0.5.dp).fillMaxHeight()
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.2f to Color(0x47FFFFFF), 0.8f to Color(0x47FFFFFF), 1f to Color.Transparent)),
    )
}

@Composable
internal fun Brand(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.logo_full), contentDescription = "TellyGrid", modifier = modifier.width(92.dp).height(20.dp))
}

/** On its own so a new minute redraws the clock, not the whole page. */
@Composable
internal fun PageClock(modifier: Modifier = Modifier) {
    val now by rememberCurrentMinute()
    Row(modifier.padding(top = 2.5.dp)) {
        Text(shortDate(now), color = Color(0xFFF1ECF8), fontSize = 11.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.alignByBaseline())
        Text(
            timeOfDay(now), color = Paper, fontSize = 19.sp, letterSpacing = (-0.25).sp, fontWeight = FontWeight.Light,
            modifier = Modifier.padding(start = 11.dp).alignByBaseline(),
        )
    }
}

private val localZone: ZoneId get() = ZoneId.systemDefault()
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
private val shortDateFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
private val longDateFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)

internal fun timeOfDay(instant: Instant): String = clockFormat.format(instant.atZone(localZone))
internal fun shortDate(instant: Instant): String = shortDateFormat.format(instant.atZone(localZone))
internal fun longDate(instant: Instant): String = longDateFormat.format(instant.atZone(localZone))

/** iPlayer calls some episodes by their date, such as 31/12/2026, which reads better as 31 December. */
internal fun plainDates(text: String): String = numericDate.replace(text) { found ->
    val (day, month, year) = found.destructured
    runCatching { LocalDate.of(year.toInt(), month.toInt(), day.toInt()).format(dayAndMonthFormat) }.getOrDefault(found.value)
}

private val numericDate = Regex("""\b(\d{1,2})/(\d{1,2})/(\d{4})\b""")
private val dayAndMonthFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.UK)

internal fun dayAndTime(instant: Instant, now: Instant): String {
    val day = instant.atZone(localZone).toLocalDate()
    val today = now.atZone(localZone).toLocalDate()
    val name = when (day) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> shortDate(instant)
    }
    return "$name, ${timeOfDay(instant)}"
}
