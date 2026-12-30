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
import androidx.compose.runtime.Composable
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

private val Purple = Color(0xFFA88CFF)
private val Amber = Color(0xFFFFB52E)
private val OverPicture = Brush.verticalGradient(0f to Color.Transparent, 0.16f to Color(0xD921162E), 0.4f to Color(0xF221162E), 1f to Color(0xFA21162E))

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
    modifier: Modifier,
) {
    val selectedIndex = channels.indexOfFirst { it.id == cursor.channelId }.coerceAtLeast(0)
    val channel = channels.getOrNull(selectedIndex)
    val programme = channel?.programmes?.firstOrNull { it.id == cursor.programmeId }
    var firstRow by remember { mutableIntStateOf((selectedIndex - 1).coerceAtLeast(0)) }
    val topRow = topRowFor(selectedIndex, firstRow, LIVE_GUIDE_ROWS, channels.size)
    SideEffect { firstRow = topRow }
    val rowHeight = 44.dp

    Column(modifier.fillMaxWidth().background(OverPicture).padding(start = 28.dp, end = 28.dp, top = 44.dp, bottom = 14.dp)) {
        Row(Modifier.height(86.dp)) {
            Column(Modifier.weight(1f).padding(end = 24.dp)) {
                Text(
                    programme?.title ?: channel?.name.orEmpty(), color = ScreenPaper, fontSize = 22.sp, lineHeight = 25.sp,
                    fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        channel?.name,
                        programme?.takeIf { it.hasTimes }?.let { "${dayBefore(it.startsAt, now)}${guideTimeFormat.format(it.startsAt)} to ${guideTimeFormat.format(it.endsAt)}" },
                        programme?.takeIf { it.hasTimes && it.isOnAt(now) }?.let { minutesLeft(it, now) },
                        programme?.episodeLabel?.takeIf(String::isNotBlank),
                    ).joinToString("  ·  "),
                    color = Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp, bottom = 3.dp),
                )
                Text(
                    programme?.synopsis?.takeIf(String::isNotBlank) ?: if (programme == null) "Nothing listed for this time" else "",
                    color = ScreenMuted, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(guideTimeFormat.format(now), color = ScreenPaper, fontSize = 20.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        channel == null -> ""
                        programme != null && programme.hasTimes && programme.startsAt.isAfter(now) ->
                            if (hasReminder(channel, programme)) "CANCEL REMINDER" else "SET REMINDER"
                        channel.id == playingId -> "YOU'RE WATCHING THIS"
                        else -> "WATCH  ›"
                    },
                    color = Color(0xFF21162E), fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp, maxLines = 1,
                    modifier = Modifier.padding(bottom = 6.dp).clip(RowShape).background(Purple).padding(horizontal = 11.dp, vertical = 5.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                dayBefore(cursor.windowStart, now).trim().ifEmpty { "Today" }.uppercase(),
                color = ScreenMuted, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(stationWidth).padding(start = 8.dp),
            )
            TimeLabels(cursor.windowStart, now)
        }
        Spacer(Modifier.height(3.dp))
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
                active = true,
                favouriteShowKeys = favouriteShowKeys,
                onPicked = { _, _ -> },
                playingId = playingId,
            )
        }
        ButtonBar(actions, Modifier.height(28.dp).padding(start = 8.dp, top = 8.dp))
    }
}

/** What's on now and next, along the bottom for a few seconds after changing channel. */
@Composable
internal fun ChannelBanner(number: Int, channel: GuideChannel?, now: Instant, actions: List<ProgrammeAction>, modifier: Modifier) {
    val listed = channel?.programmes.orEmpty().filter { it.isListed && it.hasTimes }
    val programme = listed.firstOrNull { it.isOnAt(now) }
    val next = listed.filter { it.startsAt.isAfter(now) }.take(2)
    val logo by rememberRemoteImage(channel?.logoUri, maxWidth = 160)
    Column(modifier.fillMaxWidth().background(OverPicture).padding(start = 50.dp, end = 50.dp, top = 60.dp, bottom = 26.dp)) {
    Row(Modifier.height(104.dp)) {
        Column(Modifier.width(150.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$number", color = Purple, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black, maxLines = 1)
                logo?.let { Image(it, null, Modifier.padding(start = 14.dp).size(64.dp, 34.dp), contentScale = ContentScale.Fit) }
            }
            Text(
                channel?.name ?: "Freeview", color = ScreenPaper, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, end = 10.dp),
            )
        }
        Column(Modifier.weight(1f).padding(end = 30.dp)) {
            Text(
                programme?.title ?: "Nothing listed for this time", color = ScreenPaper, fontSize = 22.sp, lineHeight = 26.sp,
                fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (programme != null) {
                Row(Modifier.padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(guideTimeFormat.format(programme.startsAt), color = ScreenMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.padding(horizontal = 10.dp).width(180.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x40FFFFFF))) {
                        val length = Duration.between(programme.startsAt, programme.endsAt).toMillis().coerceAtLeast(1)
                        val gone = Duration.between(programme.startsAt, now).toMillis() / length.toFloat()
                        Box(Modifier.fillMaxWidth(gone.coerceIn(0f, 1f)).fillMaxHeight().background(Amber))
                    }
                    Text(guideTimeFormat.format(programme.endsAt), color = ScreenMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(minutesLeft(programme, now), color = Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
                }
                Text(programme.synopsis, color = ScreenMuted, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.width(220.dp)) {
            next.forEachIndexed { index, later ->
                Text(
                    "${if (index == 0) "Next" else "Then"}, ${guideTimeFormat.format(later.startsAt)}", color = Purple, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
                )
                Text(
                    later.title, color = ScreenPaper, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 7.dp),
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ButtonBar(actions, Modifier.padding(start = 150.dp).weight(1f))
        Text("OK for the guide", color = ScreenPaper, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
    }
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
