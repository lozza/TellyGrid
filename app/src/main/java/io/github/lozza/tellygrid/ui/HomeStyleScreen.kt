package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.HomeStyle

/** Settings > Home screen. */
@Composable
internal fun HomeStyleSettings(current: HomeStyle, onPicked: (HomeStyle) -> Unit, onOpenPage: (TopPage) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    SubPage("Home screen", "Pick the one you like.", onOpenPage) {
        HomeStylePicker(current, showsCurrent = true, onPicked, Modifier.padding(top = 9.dp))
    }
}

/** The six ways Home can look, in two groups, each with a small drawing of it. */
@Composable
internal fun HomeStylePicker(current: HomeStyle, showsCurrent: Boolean, onPicked: (HomeStyle) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(start = Edge), verticalArrangement = Arrangement.spacedBy(34.dp)) {
        StyleGroup("Channels first", "What's on, then your apps", HomeStyle.entries.filter { it.channelsFirst }, current, showsCurrent, onPicked)
        StyleGroup("Apps first", "Your apps, right under what's on", HomeStyle.entries.filter { !it.channelsFirst }, current, showsCurrent, onPicked)
    }
}

@Composable
private fun StyleGroup(title: String, about: String, styles: List<HomeStyle>, current: HomeStyle, showsCurrent: Boolean, onPicked: (HomeStyle) -> Unit) {
    Row {
        Column(Modifier.width(156.dp).padding(end = 18.dp)) {
            Text(title, color = Paper, fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Light)
            Text(about, color = PaperSoft, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            styles.forEach { style -> StyleTile(style, focusFirst = style == current, picked = showsCurrent && style == current) { onPicked(style) } }
        }
    }
}

@Composable
private fun StyleTile(style: HomeStyle, focusFirst: Boolean, picked: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    // Only on arriving, so picking another doesn't pull the highlight about.
    LaunchedEffect(Unit) { if (focusFirst) requester.requestWhenReady() }
    Column(Modifier.width(224.dp)) {
        Box(
            Modifier.fillMaxWidth().height(126.dp)
                .highlight { focused }
                .focusRequester(requester)
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onClick)
                .focusable()
                .semantics { contentDescription = "${if (style.channelsFirst) "Channels" else "Apps"} first, ${style.label}" }
                .clip(LookShape)
                .drawWithCache {
                    val back = if (style == HomeStyle.CHANNELS_AND_APPS || style == HomeStyle.APPS_BASICS) BasicsBackground else HomeBackground
                    val picture = Brush.radialGradient(
                        0f to Color(0xFFE0A86A), 0.35f to Color(0xFF8C5A6B), 0.75f to Color(0x66452A5E), 1f to Color.Transparent,
                        center = Offset(size.width * 0.8f, size.height * 0.22f), radius = size.width * 0.42f,
                    )
                    onDrawBehind {
                        drawRect(back)
                        if (style != HomeStyle.CHANNELS_AND_APPS && style != HomeStyle.APPS_BASICS) drawRect(picture)
                        drawHome(style)
                        if (!focused) drawRoundRect(Color(0x33FFFFFF), cornerRadius = CornerRadius(LookCorner.toPx()), style = Stroke(1.dp.toPx()))
                    }
                },
        )
        Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(style.label, color = if (focused) Paper else Color(0xFFD8D0E4), fontSize = 13.sp, lineHeight = 17.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal)
            if (picked) Tick(Modifier.padding(start = 8.dp), Violet)
        }
    }
}

private val AppColours = listOf(Color(0xFF7A1F4D), Color(0xFF1F5E63), Color(0xFF2F6E3A), Color(0xFF8C1018), Color(0xFF1F3F8C))
private val ShowColours = listOf(Color(0xFFB98A54), Color(0xFF3B4FA0), Color(0xFF9C6A46), Color(0xFF7E8AA6), Color(0xFF8C5140))

/** A tiny Home, drawn on a grid 960 across to match the real one. */
private fun DrawScope.drawHome(style: HomeStyle) {
    val unit = size.width / 960f
    fun block(x: Float, y: Float, w: Float, h: Float, colour: Color, round: Float = 4f) = drawRoundRect(
        colour, Offset(x * unit, y * unit), Size(w * unit, h * unit), CornerRadius(round * unit),
    )
    fun words(x: Float, y: Float, w: Float, h: Float, colour: Color = Paper) = block(x, y, w, h, colour, h / 2)
    fun picked(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(
        Paper, Offset((x - 3) * unit, (y - 3) * unit), Size((w + 6) * unit, (h + 6) * unit), CornerRadius(6 * unit), style = Stroke(5 * unit),
    )
    fun row(y: Float, h: Float, colours: List<Color>, highlighted: Boolean, named: Boolean) = colours.forEachIndexed { index, colour ->
        val x = 48f + index * 175.6f
        block(x, y, 161.6f, h, colour)
        if (named) words(x, y + h + 12, 96f, 9f, Color(0xB3FFFFFF))
        if (highlighted && index == 0) picked(x, y, 161.6f, h)
    }
    words(48f, 30f, 92f, 18f)
    words(858f, 32f, 54f, 15f)
    val side = style.menuOnTheSide
    if (side) repeat(6) { words(62f, 108f + it * 38f, if (it == 0) 74f else 58f + it % 3 * 10f, if (it == 0) 15f else 11f, if (it == 0) Paper else Color(0x80FFFFFF)) }
    else repeat(6) { words(176f + it * 66f, 36f, 44f, 10f, if (it == 0) Paper else Color(0x80FFFFFF)) }
    if (style != HomeStyle.CHANNELS_AND_APPS && style != HomeStyle.APPS_BASICS) {
        val x = if (side) 278f else 48f
        words(x, 124f, 90f, 10f, Color(0xB3FFFFFF))
        words(x, 152f, 250f, 40f)
        words(x, 216f, 270f, 10f, Color(0x8CFFFFFF))
        words(x, 236f, 210f, 10f, Color(0x8CFFFFFF))
        words(x, 268f, 170f, 6f, Color(0x47FFFFFF))
        words(x, 268f, 90f, 6f, Violet)
    }
    when (style) {
        HomeStyle.CHANNELS_SIDE_MENU, HomeStyle.CHANNELS_TOP_MENU -> {
            words(48f, 350f, 62f, 12f)
            row(380f, 91f, ShowColours, highlighted = true, named = true)
        }
        HomeStyle.APPS_SIDE_MENU, HomeStyle.APPS_TOP_MENU -> {
            words(48f, 350f, 48f, 12f)
            row(382f, 91f, AppColours, highlighted = true, named = false)
        }
        HomeStyle.CHANNELS_AND_APPS -> {
            words(48f, 84f, 80f, 12f)
            repeat(2) { line ->
                repeat(5) { index ->
                    val x = 48f + index * 175.6f
                    val y = 112f + line * 105f
                    block(x, y, 161.6f, 91f, Color(0xD9100B18))
                    words(x + 53f, y + 36f, 56f, 19f, ShowColours[(index + line * 2) % 5])
                    if (line == 0 && index == 0) picked(x, y, 161.6f, 91f)
                }
            }
            words(48f, 334f, 48f, 12f)
            row(362f, 91f, AppColours, highlighted = false, named = false)
        }
        HomeStyle.APPS_BASICS -> {
            // The clock.
            listOf(48f, 104f, 184f, 240f).forEach { x ->
                drawRoundRect(Paper, Offset(x * unit, 148f * unit), Size(42f * unit, 78f * unit), CornerRadius(18f * unit), style = Stroke(8f * unit))
            }
            words(162f, 170f, 8f, 8f)
            words(162f, 200f, 8f, 8f)
            words(48f, 258f, 170f, 12f, Color(0x99FFFFFF))
            row(345f, 91f, AppColours, highlighted = true, named = false)
            words(48f, 474f, 230f, 11f, Color(0x99FFFFFF))
        }
    }
}
