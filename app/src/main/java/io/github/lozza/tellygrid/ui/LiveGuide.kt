package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideCursor
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.ProgrammeAction
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

internal const val LIVE_GUIDE_ROWS = 4

private val OverPicture = Brush.verticalGradient(
    0f to Color(0x0021162E), 0.3f to Color(0xCC21162E), 0.54f to Color(0xF730203C), 1f to Color(0xFF35233F),
)
private val BehindBanner = Brush.verticalGradient(0f to Color(0x0021162E), 0.42f to Color(0xC721162E), 0.66f to Color(0xF5261933), 1f to Color(0xFF2C1D3A))

/**
 * The guide over live TV: a few channels at the bottom, with the picture still showing above.
 * The player handles the remote, as it does when this isn't up.
 */
@Composable
internal fun LiveGuide(
    channels: List<GuideChannel>,
    cursor: GuideCursor,
    now: Instant,
    playingId: String?,
    hasReminder: (GuideChannel, Programme) -> Boolean,
    favouriteShowKeys: Set<String>,
    actions: List<ProgrammeAction>,
    /** False while the options are up, when the highlight is over there. */
    active: Boolean,
    modifier: Modifier,
    /** What OK does on something that hasn't started, if it isn't setting a reminder. */
    laterHint: String? = null,
) {
    val selectedIndex = channels.indexOfFirst { it.id == cursor.channelId }.coerceAtLeast(0)
    val channel = channels.getOrNull(selectedIndex)
    val programme = channel?.programmes?.firstOrNull { it.id == cursor.programmeId }
    var firstRow by remember { mutableIntStateOf((selectedIndex - 1).coerceAtLeast(0)) }
    val topRow = topRowFor(selectedIndex, firstRow, LIVE_GUIDE_ROWS, channels.size)
    SideEffect { firstRow = topRow }
    val rowHeight = 35.dp
    Column(modifier.fillMaxWidth().background(OverPicture).padding(start = Edge, end = Edge, top = 105.dp, bottom = 19.dp)) {
        Row(Modifier.height(98.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f).padding(end = 24.dp).fillMaxHeight()) {
                if (channel != null) ProgrammeLine(
                    channel,
                    listOfNotNull(
                        programme?.takeIf { it.hasTimes }?.let { "${dayBefore(it.startsAt, now)}${timeOfDay(it.startsAt)} to ${timeOfDay(it.endsAt)}" },
                        programme?.takeIf { it.hasTimes && it.isOnAt(now) }?.let { timeLeft(it, now) },
                        programme?.episodeLabel?.takeIf(String::isNotBlank),
                    ),
                )
                GuideTitle(programme?.takeIf { it.isListed }?.title ?: channel?.name.orEmpty(), Modifier.padding(top = 2.dp))
                Text(
                    if (programme == null || !programme.isListed) "Nothing listed for this time" else programme.synopsis,
                    color = PaperSoft, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(timeOfDay(now), color = Paper, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(bottom = 22.dp))
        }
        Row(Modifier.padding(top = 5.dp).fillMaxWidth().height(27.dp)) {
            Text(
                dayBefore(cursor.windowStart, now).trim().ifEmpty { "Today" },
                color = Color(0xFFD5CDE1), fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp).width(stationWidth),
            )
            TimeLabels(cursor.windowStart, now)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(rowHeight * LIVE_GUIDE_ROWS + rowGap * (LIVE_GUIDE_ROWS - 1))) {
            ChannelGrid(
                channels = channels,
                cursor = cursor,
                selectedIndex = selectedIndex,
                topRow = topRow,
                rows = LIVE_GUIDE_ROWS,
                now = now,
                rowHeight = rowHeight,
                gridWidth = maxWidth - stationWidth,
                active = active,
                favouriteShowKeys = favouriteShowKeys,
                onPicked = { _, _ -> },
                playingId = playingId,
            )
        }
        val ok = when {
            channel == null -> null
            programme != null && programme.hasTimes && programme.startsAt.isAfter(now) ->
                laterHint ?: if (hasReminder(channel, programme)) "OK to cancel the reminder" else "OK to be reminded"
            channel.id == playingId -> "You're watching this"
            else -> "OK to watch"
        }
        ButtonBar(actions, ok, Modifier.padding(top = 13.dp).height(14.dp))
    }
}

/** What's on now and next, along the bottom for a few seconds after changing channel. */
@Composable
internal fun ChannelBanner(number: Int, channel: GuideChannel?, now: Instant, modifier: Modifier) {
    val listed = channel?.programmes.orEmpty().filter { it.isListed && it.hasTimes }
    val programme = listed.firstOrNull { it.isOnAt(now) }
    val next = listed.firstOrNull { it.startsAt.isAfter(now) }
    val logo by rememberRemoteImage(channel?.logoUri, maxWidth = 200)
    Row(
        modifier.fillMaxWidth().height(310.dp).background(BehindBanner).padding(start = Edge, end = Edge, bottom = 38.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.width(100.dp)) {
            Text("$number", color = Paper, fontSize = if (number > 99) 40.sp else 52.sp, lineHeight = 50.sp, letterSpacing = (-2).sp, fontWeight = FontWeight.ExtraLight, maxLines = 1)
            val picture = logo
            if (picture != null) Image(picture, channel?.name, Modifier.padding(top = 7.dp).size(66.dp, 33.dp), alignment = Alignment.CenterStart, contentScale = ContentScale.Fit)
            else Text(channel?.name ?: "Freeview", color = PaperSoft, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
        }
        Column(Modifier.weight(1f).padding(start = 36.dp, end = 36.dp)) {
            GuideTitle(programme?.title ?: "Nothing listed for this time")
            if (programme != null) {
                if (programme.synopsis.isNotBlank()) Text(
                    programme.synopsis, color = Color(0xFFE3DCEE), fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 5.dp),
                )
                Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    val length = Duration.between(programme.startsAt, programme.endsAt).toMillis().coerceAtLeast(1)
                    Text(timeOfDay(programme.startsAt), color = Color(0xFFE3DCEE), fontSize = 11.5.sp)
                    ProgressLine(Duration.between(programme.startsAt, now).toMillis() / length.toFloat(), Modifier.padding(horizontal = 10.dp).weight(1f).height(3.dp))
                    Text(timeOfDay(programme.endsAt), color = Color(0xFFE3DCEE), fontSize = 11.5.sp)
                }
            }
        }
        Column(
            Modifier.width(165.dp).drawBehind { drawRect(Color(0x3DFFFFFF), size = Size(0.5.dp.toPx(), size.height)) }.padding(start = 24.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            if (next != null) BannerNote("Next, ${timeOfDay(next.startsAt)}", next.title)
            BannerNote("OK", "See the guide")
        }
    }
}

@Composable
private fun BannerNote(label: String, text: String) {
    Column {
        Text(label, color = VioletSoft, fontSize = 11.sp, lineHeight = 14.sp)
        Text(text, color = Paper, fontSize = 15.sp, lineHeight = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}

/** "Tomorrow " and so on, or nothing for today. */
private fun dayBefore(time: Instant, now: Instant): String {
    val zone = ZoneId.systemDefault()
    val day = time.atZone(zone).toLocalDate()
    val today = now.atZone(zone).toLocalDate()
    return when (day) {
        today -> ""
        today.plusDays(1) -> "Tomorrow "
        else -> day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK) + " "
    }
}
