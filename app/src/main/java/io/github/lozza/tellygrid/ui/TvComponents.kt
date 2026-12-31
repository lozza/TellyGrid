package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * The parts Settings and the pages inside it are made of.
 */

/** A page inside Settings: the menu stays up top, then a big thin title and a line about it. */
@Composable
fun SubPage(title: String, subtitle: String?, onOpenPage: (TopPage) -> Unit, page: TopPage = TopPage.SETTINGS, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(PageBackground)) {
        Column(Modifier.fillMaxSize().padding(top = 80.dp)) {
            PageTitle(title, subtitle, Modifier.padding(start = Edge))
            content()
        }
        TopMenu(page, onOpenPage, reopens = true)
    }
}

@Composable
internal fun PageTitle(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        BigTitle(title, 30f, lines = 1)
        if (!subtitle.isNullOrBlank()) Text(subtitle, color = PaperSoft, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** The name of a group of settings. */
@Composable
fun SettingsSection(title: String, modifier: Modifier = Modifier) = RowHeading(title, modifier.padding(top = 14.dp, bottom = 4.dp))

/** Two columns of settings, level with both margins. */
internal val ColumnWidth = 422.dp

/**
 * Fills the rest of the page with a list that can scroll. The glow round a row needs the space
 * beside it, so the margins are inside the list.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ScrollingPage(scroll: ScrollState = rememberScrollState(), behind: Color = BehindSubPage, content: @Composable ColumnScope.() -> Unit) {
    val spec = with(LocalDensity.current) { remember(this) { KeepInView(34.dp.toPx(), 40.dp.toPx()) } }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        Column(Modifier.fillMaxSize().fadeUnderTitle(behind) { scroll.value > 0 }.verticalScroll(scroll).padding(start = Edge, end = Edge, top = 16.dp, bottom = 40.dp), content = content)
    }
}

@Composable
internal fun SettingsColumn(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.width(ColumnWidth), verticalArrangement = Arrangement.spacedBy(7.dp), content = content)

/** The page's own colour where a list starts, just below the title. */
private val BehindSubPage = Color(0xFF2E1F3E)

/** Rows fade out as they go up under the title, rather than being cut off by it. */
private fun Modifier.fadeUnderTitle(behind: Color, scrolled: () -> Boolean): Modifier = drawWithContent {
    drawContent()
    if (scrolled()) {
        val fade = 22.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(behind, behind.copy(alpha = 0f)), endY = fade), size = Size(size.width, fade))
    }
}

/** Side by side, each scrolling by itself. A long list on the right goes in [rightList]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TwoColumns(
    left: @Composable ColumnScope.() -> Unit,
    right: (@Composable ColumnScope.() -> Unit)?,
    rightList: (LazyListScope.() -> Unit)? = null,
) {
    val spec = with(LocalDensity.current) { remember(this) { KeepInView(34.dp.toPx(), 40.dp.toPx()) } }
    val leftScroll = rememberScrollState()
    val rightScroll = rememberScrollState()
    val listState = rememberLazyListState()
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        Row(Modifier.fillMaxSize().padding(start = Edge), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(
                Modifier.width(ColumnWidth).fillMaxHeight().focusGroup().fadeUnderTitle(BehindSubPage) { leftScroll.value > 0 }.verticalScroll(leftScroll).padding(top = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp), content = left,
            )
            if (right != null) Column(
                Modifier.width(ColumnWidth).fillMaxHeight().focusGroup().fadeUnderTitle(BehindSubPage) { rightScroll.value > 0 }.verticalScroll(rightScroll).padding(top = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp), content = right,
            )
            if (rightList != null) LazyColumn(
                Modifier.width(ColumnWidth).fillMaxHeight().fadeUnderTitle(BehindSubPage) { listState.canScrollBackward }, state = listState, verticalArrangement = Arrangement.spacedBy(5.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 40.dp), content = rightList,
            )
        }
    }
}

/**
 * Material shades whatever is highlighted, which made the selected item the dullest on the page.
 * TellyGrid draws its own highlight, so only a press gets a flash.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearHighlights(content: @Composable () -> Unit) = CompositionLocalProvider(
    LocalRippleConfiguration provides RippleConfiguration(
        color = Color.White,
        rippleAlpha = RippleAlpha(draggedAlpha = 0f, focusedAlpha = 0f, hoveredAlpha = 0f, pressedAlpha = 0.2f),
    ),
    content = content,
)

/**
 * The row a page highlights when it appears: the first one, or the one that was opened when
 * coming back from it. Used up once, so scrolling a long list doesn't pull the highlight back.
 */
class RowFocus(private var pending: String?) {
    fun returnTo(row: String) { pending = row }
    fun take(row: String): Boolean = (pending == row).also { if (it) pending = null }
}

/** Highlights this once it is on screen, which on a list can take a frame or two. */
suspend fun FocusRequester.requestWhenReady() {
    repeat(30) {
        withFrameNanos { }
        if (runCatching { requestFocus() }.isSuccess) return
    }
}

/** One setting: its name, a line about it, and what it's set to on the right. */
@Composable
fun SettingsRow(
    title: String,
    detail: String?,
    value: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    requestInitialFocus: Boolean = false,
    rowFocus: RowFocus? = null,
    height: Dp = 54.dp,
    leading: (@Composable () -> Unit)? = null,
    onPreviewKeyEvent: ((KeyEvent) -> Boolean)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (requestInitialFocus || rowFocus?.take(title) == true) focusRequester.requestWhenReady()
    }
    Row(
        modifier.fillMaxWidth()
            .height(height)
            .highlight { focused }
            .optionFill(focused, selected)
            .focusRequester(focusRequester)
            .then(onPreviewKeyEvent?.let { Modifier.onPreviewKeyEvent(it) } ?: Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!detail.isNullOrBlank()) Text(
                detail, color = if (focused) VioletSoft else PaperMuted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (selected) Tick(Modifier.padding(start = 12.dp))
        else if (value != null) Text(
            value, color = if (focused) Paper else VioletSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp).widthIn(max = 190.dp),
        )
    }
}
