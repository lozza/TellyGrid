package io.github.lozza.tellygrid.ui

import android.view.KeyEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideCursor
import io.github.lozza.tellygrid.data.GuideMoves
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.halfHourOf
import kotlinx.coroutines.delay

/** The small guide from live TV, over an app that's playing something else. */
@Composable
internal fun GuideOverApp(
    channels: List<GuideChannel>,
    playingId: String?,
    /** Hands over what to do with each press, as the window gets them first. */
    onKeys: ((KeyEvent) -> Boolean) -> Unit,
    onClose: () -> Unit,
    onPicked: (GuideChannel, Programme?) -> Unit,
) {
    val now by rememberCurrentMinute()
    val moves = remember(channels, now) { GuideMoves(channels, now, guideWindowLength) }
    var moved by remember { mutableStateOf(GuideCursor(halfHourOf(now), playingId, aim = now)) }
    val cursor = remember(moves, moved) { moves.settle(moved) }
    var presses by remember { mutableIntStateOf(0) }
    LaunchedEffect(presses) {
        delay(GUIDE_MILLIS)
        onClose()
    }
    SideEffect {
        onKeys { event ->
            val pressed = event.action == KeyEvent.ACTION_DOWN
            presses++
            val to = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> moves.vertical(cursor, 1)
                KeyEvent.KEYCODE_DPAD_UP -> moves.vertical(cursor, -1)
                KeyEvent.KEYCODE_DPAD_RIGHT -> moves.later(cursor)
                KeyEvent.KEYCODE_DPAD_LEFT -> moves.earlier(cursor).takeUnless { it.onChannelName }
                KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> moves.vertical(cursor, LIVE_GUIDE_ROWS - 1)
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> moves.vertical(cursor, 1 - LIVE_GUIDE_ROWS)
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                    if (!pressed) onClose()
                    return@onKeys true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (!pressed) moves.channel(cursor)?.let { channel ->
                        val programme = moves.programme(cursor)
                        if (channel.id == playingId && programme?.startsAt?.isAfter(now) != true) onClose() else onPicked(channel, programme)
                    }
                    return@onKeys true
                }
                KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE -> return@onKeys false
                else -> null
            }
            if (to != null && pressed) moved = to
            true
        }
    }
    MaterialTheme(typography = TellyGridTypography) {
        Box(Modifier.fillMaxSize()) {
            LiveGuide(
                channels = channels, cursor = cursor, now = now, playingId = playingId, hasReminder = { _, _ -> false },
                favouriteShowKeys = emptySet(), actions = emptyList(), active = true, laterHint = "OK to see more",
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
