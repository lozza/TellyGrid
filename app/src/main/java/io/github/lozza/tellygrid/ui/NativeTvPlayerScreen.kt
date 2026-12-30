package io.github.lozza.tellygrid.ui

import android.media.tv.TvInputManager
import android.media.tv.TvView
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.playback.NativeTvChannel
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val BANNER_MILLIS = 5_000L

/**
 * Full-screen live TV from the set's own tuner. Channel up/down (or Up/Down) changes channel,
 * and OK or Info shows what's on.
 */
@Composable
fun NativeTvPlayerScreen(
    channel: NativeTvChannel,
    /** The same channel in the guide, for its name and what's on. */
    guideChannel: GuideChannel?,
    onChangeChannel: (Int) -> Unit,
    onTuneFailed: () -> Unit,
) {
    val changeChannel by rememberUpdatedState(onChangeChannel)
    val tuneFailed by rememberUpdatedState(onTuneFailed)
    var bannerRequests by remember { mutableIntStateOf(0) }
    var showBanner by remember { mutableStateOf(true) }
    LaunchedEffect(channel, bannerRequests) {
        showBanner = true
        delay(BANNER_MILLIS)
        showBanner = false
    }

    // Keys are handled here, not by the TvView: it is created before it is on screen, when it can't
    // take focus yet. Back is the caller's BackHandler.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onKeyEvent { event ->
                val action: () -> Unit = when (event.nativeKeyEvent.keyCode) {
                    // The arrows move as they do in the Guide, where Down is the next channel.
                    KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_DPAD_DOWN -> ({ changeChannel(1) })
                    KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_DPAD_UP -> ({ changeChannel(-1) })
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_INFO ->
                        ({ bannerRequests++ })
                    else -> return@onKeyEvent false
                }
                // On release, so holding a button doesn't race through the channels.
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP) action()
                true
            }
            .focusRequester(focus)
            .focusable(),
    ) {
        key(channel) {
            // Only what the tuner itself reports: null means it hasn't said anything is wrong.
            var unavailableReason by remember { mutableStateOf<Int?>(null) }
            var noSignal by remember { mutableStateOf(false) }
            LaunchedEffect(unavailableReason) {
                noSignal = false
                // Every channel change is briefly "unavailable", so give it time to settle.
                val wait = noSignalDelayMillis(unavailableReason) ?: return@LaunchedEffect
                delay(wait)
                noSignal = true
            }
            val tvViewHolder = remember { arrayOfNulls<TvView>(1) }
            // The screen stays composed when another app opens or the TV goes to standby, so let go
            // of the tuner then, or its sound carries on underneath.
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            DisposableEffect(lifecycle) {
                var stopped = false
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            stopped = true
                            tvViewHolder[0]?.reset()
                        }
                        Lifecycle.Event.ON_START -> if (stopped) {
                            stopped = false
                            unavailableReason = null
                            tvViewHolder[0]?.tune(channel.inputId, channel.channelUri)
                        }
                        else -> Unit
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }
            DisposableEffect(Unit) {
                onDispose {
                    tvViewHolder[0]?.reset()
                    tvViewHolder[0] = null
                }
            }
            AndroidView(
                factory = { context ->
                    TvView(context).apply {
                        tvViewHolder[0] = this
                        // Nobody touches the remote during a film, so hold off the screensaver.
                        keepScreenOn = true
                        setCallback(
                            object : TvView.TvInputCallback() {
                                override fun onConnectionFailed(inputId: String) = tuneFailed()
                                override fun onDisconnected(inputId: String) = tuneFailed()
                                override fun onVideoAvailable(inputId: String) {
                                    unavailableReason = null
                                }
                                override fun onVideoUnavailable(inputId: String, reason: Int) {
                                    unavailableReason = reason
                                }
                            },
                        )
                        tune(channel.inputId, channel.channelUri)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (noSignal) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No signal", color = ScreenPaper, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Check the aerial cable, or press Up or Down for another channel.",
                        color = ScreenMuted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        if (showBanner) ChannelBanner(channel, guideChannel, Modifier.align(Alignment.BottomStart))
    }
}

/** How long to wait before saying there is no signal, or null when the picture isn't missing. */
internal fun noSignalDelayMillis(reason: Int?): Long? = when (reason) {
    null, TvInputManager.VIDEO_UNAVAILABLE_REASON_AUDIO_ONLY -> null
    TvInputManager.VIDEO_UNAVAILABLE_REASON_WEAK_SIGNAL -> 3_000L
    else -> 10_000L
}

@Composable
private fun ChannelBanner(channel: NativeTvChannel, guideChannel: GuideChannel?, modifier: Modifier) {
    val now by rememberCurrentMinute()
    val programme = guideChannel?.programmes?.firstOrNull { it.isListed && it.isOnAt(now) }
    Row(
        modifier.padding(50.dp).background(Color(0xE621162E), RoundedCornerShape(6.dp)).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${channel.lcn}", color = ScreenAccent, fontSize = 34.sp, fontWeight = FontWeight.Black)
        Column(Modifier.padding(start = 20.dp)) {
            Text(guideChannel?.name ?: "Freeview", color = ScreenPaper, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (programme != null) {
                val time = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
                Text(
                    "${programme.title}  ${time.format(programme.startsAt)}–${time.format(programme.endsAt)}",
                    color = ScreenMuted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
