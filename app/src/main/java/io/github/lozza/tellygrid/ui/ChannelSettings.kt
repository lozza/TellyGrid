package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideDensity
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.hdNumber

/** Which channels the Guide shows, in what order, and how many fit on the screen. */
@Composable
internal fun ChannelSettings(
    channels: List<GuideChannel>,
    /** The ones the Guide would show if they aren't hidden. */
    openable: Set<String>,
    settings: GuideSettings,
    onDensityChanged: (GuideDensity) -> Unit,
    onShowAllChannelsChanged: (Boolean) -> Unit,
    onToggleHidden: (String) -> Unit,
    onOrderChanged: (List<String>) -> Unit,
    onResetOrder: () -> Unit,
    onRestoreHiddenChannels: () -> Unit,
    onOpenPage: (TopPage) -> Unit,
    onBack: () -> Unit,
) {
    var moving by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf<GuideChannel?>(null) }
    BackHandler { if (moving != null) moving = null else onBack() }
    val hidden = channels.count { it.id in settings.hiddenChannelIds }
    val ordered = remember(channels, settings.channelOrder) {
        val place = settings.channelOrder.withIndex().associate { it.value to it.index }
        channels.sortedWith(compareBy<GuideChannel> { place[it.id] ?: Int.MAX_VALUE }.thenBy { it.number })
    }
    fun move(step: Int) {
        val index = ordered.indexOfFirst { it.id == moving }
        val next = index + step
        if (index < 0 || next !in ordered.indices) return
        val ids = ordered.map { it.id }.toMutableList()
        ids[index] = ids[next].also { ids[next] = ids[index] }
        onOrderChanged(ids)
    }

    options?.let { channel ->
        val isHidden = channel.id in settings.hiddenChannelIds
        OptionsPanel(channel.name, { options = null }, detail = channel.hdNumber?.let { "Channel ${channel.number}, or $it in HD" } ?: "Channel ${channel.number}") {
            OptionRow("Move it", { options = null; moving = channel.id }, initialFocus = true)
            OptionRow(if (isHidden) "Show in the TV guide" else "Hide from the TV guide", { options = null; onToggleHidden(channel.id) })
        }
    }

    SubPage("Channels", "Choose what shows in the TV guide, and in what order.", onOpenPage) {
        TwoColumns(
            left = {
                val small = settings.density == GuideDensity.COMPACT
                SettingsRow(
                    "Row size", if (small) "8 channels on screen" else "6 channels on screen", if (small) "Small" else "Normal",
                    { onDensityChanged(if (small) GuideDensity.COMFORTABLE else GuideDensity.COMPACT) }, requestInitialFocus = true,
                )
                SettingsRow(
                    "Channels to show", if (settings.showAllChannels) "All of them, even if you haven't got the app" else "Only the ones this TV can open",
                    if (settings.showAllChannels) "All" else null, { onShowAllChannelsChanged(!settings.showAllChannels) },
                )
                SettingsRow("Bring back hidden channels", if (hidden == 0) "You haven't hidden any" else "$hidden hidden", onClick = onRestoreHiddenChannels)
                SettingsRow("Reset channel order", if (settings.channelOrder.isEmpty()) "Channels are in number order" else "Put them back in number order", onClick = onResetOrder)
                Text(
                    if (moving != null) "Press Up or Down to move it, then OK when it's in the right place." else "Select a channel to move it or hide it.",
                    color = PaperSoft, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp),
                )
            },
            right = null,
            rightList = {
                itemsIndexed(ordered, key = { _, it -> it.id }) { _, channel ->
                    val held = moving == channel.id
                    SettingsRow(
                        channel.name, null,
                        value = when {
                            held -> "Moving"
                            channel.id in settings.hiddenChannelIds -> "Hidden"
                            channel.id !in openable -> "Not on this TV"
                            else -> "Showing"
                        },
                        onClick = { if (moving != null) moving = null else options = channel },
                        height = 42.dp,
                        leading = { ChannelLeading(channel) },
                        onPreviewKeyEvent = if (!held) null else { event ->
                            val step = when (event.key) { Key.DirectionUp -> -1; Key.DirectionDown -> 1; else -> 0 }
                            if (step != 0 && event.type == KeyEventType.KeyDown) move(step)
                            step != 0 || event.key == Key.DirectionLeft || event.key == Key.DirectionRight
                        },
                    )
                }
            },
        )
    }
}

@Composable
private fun ChannelLeading(channel: GuideChannel) {
    Text("${channel.number}", color = Paper, fontSize = if (channel.number > 999) 11.sp else 14.sp, fontWeight = FontWeight.Light, maxLines = 1, modifier = Modifier.width(32.dp))
    ChannelPlate(channel, Modifier.padding(end = 13.dp).size(50.dp, 28.dp))
}

/** A channel's logo on a small dark plate, or its name if there isn't one. */
@Composable
internal fun ChannelPlate(channel: GuideChannel, modifier: Modifier) {
    val logo by rememberRemoteImage(channel.logoUri, maxWidth = 160)
    Box(modifier.clip(RoundedCornerShape(1.5.dp)).background(PlateColour), contentAlignment = Alignment.Center) {
        val picture = logo
        if (picture != null) Image(picture, channel.name, Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp), contentScale = ContentScale.Fit)
        else Text(channel.name, color = Paper, fontSize = 7.5.sp, lineHeight = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 3.dp))
    }
}
