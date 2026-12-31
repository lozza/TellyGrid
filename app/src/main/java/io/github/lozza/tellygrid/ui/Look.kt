package io.github.lozza.tellygrid.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/*
 * TellyGrid's look, in one place: near-black at the top of Home and purple everywhere else, thin
 * lettering, big pictures, and a white outline with a violet glow on whatever is highlighted.
 */

internal val Violet = Color(0xFFA98BFF)
internal val Paper = Color.White
/** Writing under a title. */
internal val PaperSoft = Color(0xFFDDD5E9)
/** Second lines and anything that isn't the point. */
internal val PaperMuted = Color(0xFFD3C8E2)
internal val VioletSoft = Color(0xFFD9CCFF)
internal val Night = Color(0xFF08060F)
internal val PlateColour = Color(0xB8100B18)
internal val ButtonRed = Color(0xFFFF4D5E)
internal val ButtonGreen = Color(0xFF4CD07D)
internal val ButtonBlue = Color(0xFF4A9BFF)

/** The same margin on both sides of every page. */
internal val Edge = 48.dp
internal val CardGap = 14.dp
/** Five across, from margin to margin. */
internal val CardWidth = 161.6.dp
internal val PictureHeight = 91.dp

internal val LookCorner = 3.dp
internal val LookShape = RoundedCornerShape(LookCorner)

internal val HomeBackground = Brush.verticalGradient(
    0f to Night, 0.34f to Color(0xFF0B0814), 0.56f to Color(0xFF1C1229), 0.78f to Color(0xFF33213F), 1f to Color(0xFF4B3159),
)
internal val PageBackground = Brush.verticalGradient(0f to Color(0xFF21162E), 0.45f to Color(0xFF38264A), 1f to Color(0xFF4B3159))
internal val GuideBackground = Brush.verticalGradient(0f to Color(0xFF1B1227), 0.4f to Color(0xFF2C1D3A), 1f to Color(0xFF432C52))
internal val ProgrammeBackground = Brush.verticalGradient(0f to Night, 0.3f to Color(0xFF110C1B), 0.66f to Color(0xFF2A1B38), 1f to Color(0xFF4B3159))
internal val BasicsBackground = Brush.verticalGradient(0f to Color(0xFF120B1C), 0.38f to Color(0xFF21162E), 0.74f to Color(0xFF38264A), 1f to Color(0xFF4B3159))
internal val PanelBackground = Brush.verticalGradient(listOf(Color(0xFF2C1D3A), Color(0xFF432C52)))

private val OptionIdle = Brush.verticalGradient(listOf(Color(0x33D6B4FF), Color(0x1CD6B4FF)))
private val OptionPicked = Brush.verticalGradient(listOf(Color(0x59D6B4FF), Color(0x3DD6B4FF)))
internal val OptionFocused = Brush.verticalGradient(listOf(Color(0xFF8A62FF), Color(0xFF6A3FE0)))

/** A row or button's fill: violet when highlighted, a little lighter than the page otherwise. */
internal fun Modifier.optionFill(focused: Boolean, picked: Boolean = false): Modifier = drawBehind {
    val corner = CornerRadius(LookCorner.toPx())
    drawRoundRect(if (focused) OptionFocused else if (picked) OptionPicked else OptionIdle, cornerRadius = corner)
    if (!focused) drawRect(Color(0x24FFFFFF), topLeft = Offset(corner.x, 0f), size = Size(size.width - 2 * corner.x, 0.5.dp.toPx()))
}

/**
 * The white outline and violet glow, just outside the edges so nothing inside has to move. [on] is
 * only read while drawing, so moving the highlight redraws two outlines and nothing else.
 */
internal fun Modifier.highlight(glow: Boolean = true, on: () -> Boolean): Modifier = drawWithContent {
    val shown = on()
    if (shown && glow) drawGlow(Offset.Zero, size)
    drawContent()
    if (shown) drawOutline(Offset.Zero, size)
}

internal fun DrawScope.drawOutline(topLeft: Offset, size: Size, colour: Color = Paper) {
    val line = 2.dp.toPx()
    drawRoundRect(
        colour,
        topLeft = topLeft - Offset(line / 2, line / 2),
        size = Size(size.width + line, size.height + line),
        cornerRadius = CornerRadius(LookCorner.toPx() + line / 2),
        style = Stroke(line),
    )
}

/** The soft violet light around whatever is highlighted. */
internal fun DrawScope.drawGlow(topLeft: Offset, size: Size, strength: Float = 1f) {
    val widthDp = (size.width / density).roundToInt()
    val heightDp = (size.height / density).roundToInt()
    if (widthDp <= 0 || heightDp <= 0) return
    val reach = Glow.REACH_DP * density
    drawImage(
        Glow.image(widthDp, heightDp),
        dstOffset = IntOffset((topLeft.x - reach).roundToInt(), (topLeft.y - reach + 9 * density).roundToInt()),
        dstSize = IntSize((size.width + 2 * reach).roundToInt(), (size.height + 2 * reach).roundToInt()),
        alpha = strength,
    )
}

/**
 * Drawn small once for each size it is needed at, then stretched, because blurring on the fly is
 * too much for a TV and Android only does it from version 12.
 */
private object Glow {
    const val REACH_DP = 50
    private const val DP_PER_PIXEL = 4f
    private const val SPREAD = 3f
    private const val BLUR = 17.5f
    private val made = LruCache<Int, ImageBitmap>(40)

    fun image(widthDp: Int, heightDp: Int): ImageBitmap {
        val key = widthDp * 4096 + heightDp
        made.get(key)?.let { return it }
        val across = strengths(widthDp)
        val down = strengths(heightDp)
        val pixels = IntArray(across.size * down.size) { i ->
            val alpha = (across[i % across.size] * down[i / across.size] * 0.65f * 255).roundToInt()
            alpha shl 24 or 0x8B5CFF
        }
        return Bitmap.createBitmap(pixels, across.size, down.size, Bitmap.Config.ARGB_8888).asImageBitmap().also { made.put(key, it) }
    }

    /** How strong the light is along one side: full in the middle, fading out past both ends. */
    private fun strengths(lengthDp: Int): FloatArray {
        val count = ((lengthDp + 2 * REACH_DP) / DP_PER_PIXEL).roundToInt().coerceAtLeast(2)
        val step = (lengthDp + 2f * REACH_DP) / count
        val half = lengthDp / 2f + SPREAD
        return FloatArray(count) { i ->
            val x = (i + 0.5f) * step - (lengthDp / 2f + REACH_DP)
            (erf((x + half) / (BLUR * 1.4142f)) - erf((x - half) / (BLUR * 1.4142f))) / 2f
        }
    }

    private fun erf(x: Float): Float {
        val t = 1f / (1f + 0.3275911f * abs(x))
        val y = 1f - ((((1.0614054f * t - 1.4531521f) * t + 1.4214138f) * t - 0.28449672f) * t + 0.2548296f) * t * exp(-x * x)
        return if (x < 0) -y else y
    }
}

/** How far through a programme is, as a thin violet line. */
@Composable
internal fun ProgressLine(progress: Float, modifier: Modifier, track: Color = Color(0x38FFFFFF)) {
    Box(modifier.drawBehind {
        val corner = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = corner)
        drawRoundRect(Violet, size = Size(size.width * progress.coerceIn(0f, 1f), size.height), cornerRadius = corner)
    })
}

/** A short coloured bar, like the buttons on the remote. */
@Composable
internal fun ButtonMark(colour: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(13.dp, 5.dp).clip(RoundedCornerShape(2.5.dp)).background(colour))
}

/** One of the main buttons on a page, such as Watch or Continue. */
@Composable
internal fun LookButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    initialFocus: Boolean = false,
    mark: Color? = null,
    height: Dp = 43.dp,
) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    if (initialFocus) LaunchedEffect(Unit) { requester.requestWhenReady() }
    Row(
        modifier.height(height)
            .highlight { focused }
            .optionFill(focused)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            // Opened by holding OK somewhere else: ignore that held press, only a fresh one clicks.
            .dpadOkPress(onClick, onLongClick = {})
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null) {
            ButtonMark(mark)
            Spacer(Modifier.width(9.dp))
        }
        Text(label, color = Paper, fontSize = 13.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

/** One choice in a list or a side panel: its name on the left, and a tick or a word on the right. */
@Composable
internal fun OptionRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ticked: Boolean = false,
    mark: Color? = null,
    height: Dp = 40.dp,
    initialFocus: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    if (initialFocus) LaunchedEffect(Unit) { requester.requestWhenReady() }
    Row(
        modifier.fillMaxWidth().height(height)
            .highlight { focused }
            .optionFill(focused, ticked)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .dpadOkPress(onClick, onLongClick = {})
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null) {
            ButtonMark(mark)
            Spacer(Modifier.width(9.dp))
        }
        Text(label, color = Paper, fontSize = 13.5.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, modifier = Modifier.weight(1f))
        if (ticked) Tick()
    }
}

@Composable
internal fun Tick(modifier: Modifier = Modifier, colour: Color = Paper, size: Dp = 9.dp) {
    Box(modifier.size(size).drawBehind {
        val line = 1.6.dp.toPx()
        val corner = Offset(this.size.width * 0.38f, this.size.height * 0.8f)
        drawLine(colour, Offset(this.size.width * 0.05f, this.size.height * 0.48f), corner, line)
        drawLine(colour, corner, Offset(this.size.width * 0.97f, this.size.height * 0.2f), line)
    })
}

/** A big, thin title. Long names get smaller lettering rather than being cut short. */
@Composable
internal fun BigTitle(title: String, largest: Float, modifier: Modifier = Modifier, lines: Int = 2) {
    val size = when {
        title.length <= 13 -> largest
        title.length <= 26 -> minOf(largest, 40f)
        else -> minOf(largest, 32f)
    }
    Text(
        title, color = Paper, fontSize = size.sp, lineHeight = (size * 1.06f).sp, letterSpacing = (-0.036f * size).sp,
        fontWeight = FontWeight.Light, maxLines = if (title.length <= 13) 1 else lines,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = modifier,
    )
}

/** The name of a row on Home, Apps and the Watchlist. */
@Composable
internal fun RowHeading(title: String, modifier: Modifier = Modifier) {
    Text(title, color = Paper, fontSize = 14.sp, lineHeight = 18.sp, modifier = modifier)
}

/** Lets a page's bottom line sit at both margins, for the coloured buttons and what OK does. */
@Composable
internal fun KeyBar(modifier: Modifier = Modifier, ok: String? = null, keys: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().height(14.dp), verticalAlignment = Alignment.CenterVertically) {
        keys()
        Spacer(Modifier.weight(1f).fillMaxHeight())
        if (ok != null) Text(ok, color = PaperMuted, fontSize = 11.sp, lineHeight = 13.sp)
    }
}

@Composable
internal fun KeyHint(colour: Color, label: String) {
    Row(Modifier.padding(end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        ButtonMark(colour)
        Text(label, color = PaperMuted, fontSize = 11.sp, lineHeight = 13.sp, modifier = Modifier.padding(start = 6.dp))
    }
}
