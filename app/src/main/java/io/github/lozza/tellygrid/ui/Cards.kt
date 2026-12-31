package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import kotlin.math.abs
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.playback.InstalledTvApp

/** What a card shows, wherever it came from. */
internal data class Show(
    /** Unique in its row. */
    val key: String,
    val title: String,
    val caption: String?,
    val artworkUri: String?,
    val logoUri: String? = null,
    /** Shown in place of a logo, for channels that haven't got one. */
    val number: Int? = null,
    val progress: Float? = null,
    val onOpen: () -> Unit,
    val onOptions: (() -> Unit)? = null,
    val onRecord: (() -> Unit)? = null,
    val saved: Boolean = false,
)

private val PlateBrush = Brush.linearGradient(listOf(Color(0xFF59356A), Color(0xFF24203D)))

/** Room beside a row for the outline and glow, kept under [CardGap] so no half a card shows there. */
private val RowSpare = 13.dp

/** Keeps the highlighted card wholly between the margins, moving along by whole cards. */
@OptIn(ExperimentalFoundationApi::class)
private class WholeCards(private val spare: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
        offset < spare -> offset - spare
        offset + size > containerSize - spare -> offset + size - containerSize + spare
        else -> 0f
    }
}

/**
 * How far along its row the highlighted card is. Up and Down go by this, as a row that has only just
 * come up the page isn't in place yet, and pressing quickly used to land on whichever card was last.
 */
internal class RowColumn { var x: () -> Int = { 0 } }

internal val LocalRowColumn = staticCompositionLocalOf<RowColumn?> { null }

private fun nearestCard(state: LazyListState, x: Int): Any? = state.layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset - x) }?.key

/** Up or Down into this row goes to [card], if there is one to go to. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.entersInColumn(card: () -> FocusRequester?): Modifier = focusProperties {
    enter = { direction -> if (direction == FocusDirection.Down || direction == FocusDirection.Up) card() ?: FocusRequester.Default else FocusRequester.Default }
}.focusGroup()

/**
 * A row of cards, five across. The glow is drawn by the row rather than the card, or it would be cut
 * off at the row's ends. [card] is given the modifier for the thing that is highlighted.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun <T> CardRow(
    items: List<T>,
    key: (T) -> Any,
    glowHeight: Dp,
    modifier: Modifier = Modifier,
    onFocused: ((T) -> Unit)? = null,
    card: @Composable (Int, T, Modifier) -> Unit,
) {
    val state = rememberLazyListState()
    var focusedIndex by remember { mutableIntStateOf(-1) }
    val column = LocalRowColumn.current
    val cards = remember { mutableMapOf<Any, FocusRequester>() }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val spec = remember(density) { WholeCards(with(density) { RowSpare.toPx() }) }
    val outerSpec = LocalBringIntoViewSpec.current
    Box(
        modifier.fillMaxWidth().entersInColumn { column?.let { nearestCard(state, it.x())?.let { card -> cards[card] } } }.drawBehind {
            val shown = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == focusedIndex } ?: return@drawBehind
            drawGlow(Offset(Edge.toPx() + shown.offset, 0f), Size(shown.size.toFloat(), glowHeight.toPx()))
        },
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            LazyRow(
                state = state,
                modifier = Modifier.padding(horizontal = Edge - RowSpare),
                contentPadding = PaddingValues(horizontal = RowSpare),
                horizontalArrangement = Arrangement.spacedBy(CardGap),
            ) {
                itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
                    CompositionLocalProvider(LocalBringIntoViewSpec provides outerSpec) {
                        card(index, item, (if (index == 0) Modifier.leftOpensMenu() else Modifier).focusRequester(cards.getOrPut(key(item)) { FocusRequester() }).onFocusChanged {
                            if (it.isFocused) {
                                focusedIndex = index
                                var x = 0
                                column?.x = { state.layoutInfo.visibleItemsInfo.firstOrNull { shown -> shown.index == index }?.let { shown -> x = shown.offset }; x }
                                onFocused?.invoke(item)
                            } else if (focusedIndex == index) focusedIndex = -1
                        })
                    }
                }
            }
        }
    }
}

/** A programme or show: its picture, how far through it is, and what it's called. */
@Composable
internal fun ShowCard(show: Show, modifier: Modifier = Modifier, width: Dp = CardWidth, glow: Boolean = false) {
    val focused = remember { mutableStateOf(false) }
    Column(
        modifier.width(width)
            .onFocusChanged { focused.value = it.isFocused }
            .showCardClicks(show.onOpen, show.onOptions, show.onRecord)
            .focusable(),
    ) {
        CardPicture(show, Modifier.fillMaxWidth().height(width * 9f / 16f).highlight(glow) { focused.value })
        val logo by rememberRemoteImage(show.logoUri, maxWidth = 160)
        val picture = logo
        // With nothing beside them, names line up along the row whether or not there's a line below.
        Row(
            Modifier.padding(top = 8.dp).height(28.dp),
            verticalAlignment = if (picture == null && show.number == null) Alignment.Top else Alignment.CenterVertically,
        ) {
            if (picture != null) {
                Box(Modifier.size(38.dp, 24.dp).clip(LookShape).background(PlateColour).padding(horizontal = 5.dp, vertical = 4.dp)) {
                    Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            } else if (show.number != null) {
                Text("${show.number}", color = PaperMuted, fontSize = 14.sp, fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
            }
            Column(Modifier.weight(1f).padding(start = if (picture != null || show.number != null) 7.dp else 0.dp)) {
                Text(show.title, color = Paper, fontSize = 12.sp, lineHeight = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (show.caption != null) Text(show.caption, color = PaperMuted, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // Down here, as some apps put a badge in the corner of the picture.
            if (show.saved) SavedMark(Modifier.align(Alignment.Top).padding(start = 6.dp, top = 3.dp))
        }
    }
}

@Composable
private fun CardPicture(show: Show, modifier: Modifier) {
    val image by rememberRemoteImage(cardArtworkUri(show.artworkUri), maxWidth = 360, fallback = show.artworkUri)
    Box(modifier.clip(LookShape).background(PlateBrush)) {
        val picture = image
        // One that turns up late fades in, and its name isn't put there for the moment before it does.
        val here = remember { image != null }
        val shown = animateFloatAsState(if (picture != null) 1f else 0f, tween(if (here) 0 else 220), label = "picture")
        var waited by remember { mutableStateOf(show.artworkUri == null) }
        if (!waited) LaunchedEffect(Unit) { delay(1_200); waited = true }
        if (picture != null) {
            Image(picture, null, Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }, alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
        } else if (waited) {
            Text(
                show.title, color = Paper, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium, maxLines = 3,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.CenterStart).padding(12.dp),
            )
        }
        if (show.progress != null) {
            ProgressLine(show.progress, Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.5.dp), track = Color(0xA608060F))
        }
    }
}

/** A small red dot, to match the red button, on anything that is on the Watchlist. */
@Composable
internal fun SavedMark(modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).clip(CircleShape).background(Paper).padding(1.5.dp).clip(CircleShape).background(ButtonRed))
}

/** An app, shown with its own picture. */
@Composable
internal fun AppTile(
    app: InstalledTvApp,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onOptions: (() -> Unit)? = null,
    height: Dp = PictureHeight,
    glow: Boolean = false,
) {
    val focused = remember { mutableStateOf(false) }
    Box(
        modifier.width(CardWidth).height(height)
            .highlight(glow) { focused.value }
            .clip(LookShape)
            .onFocusChanged { focused.value = it.isFocused }
            .showCardClicks(onOpen, onOptions, null)
            .focusable(),
    ) { AppImage(app) }
}

/** The app's own banner, or its icon and name for one that hasn't got a banner. */
@Composable
internal fun AppImage(app: InstalledTvApp, modifier: Modifier = Modifier) {
    val loaded by AppIcons.remember(app.packageName)
    val picture = loaded
    if (picture?.isBanner == true) {
        Image(picture.image, app.label, modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
        Row(
            modifier.fillMaxSize().background(PlateBrush).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            if (picture != null) Image(picture.image, null, Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Fit)
            Text(
                app.label, color = Paper, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                overflow = TextOverflow.Ellipsis, textAlign = if (picture == null) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.padding(start = if (picture != null) 9.dp else 0.dp),
            )
        }
    }
}

/**
 * OK opens a show; holding OK, or pressing blue, Menu or Info, opens its options; red, or the
 * remote's Record button, adds it to the Watchlist or takes it off straight away.
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.showCardClicks(onClick: () -> Unit, onOptions: (() -> Unit)?, onRecord: (() -> Unit)?): Modifier =
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
        when (event.key) {
            Key.MediaRecord, Key.ProgramRed -> (onRecord ?: onOptions)?.let { it(); true } ?: false
            Key.Menu, Key.Info, Key.ProgramBlue -> onOptions?.let { it(); true } ?: false
            else -> false
        }
    }.dpadOkPress(onClick, onOptions).combinedClickable(onClick = onClick, onLongClick = onOptions)
