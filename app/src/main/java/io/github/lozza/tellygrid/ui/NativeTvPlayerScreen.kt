package io.github.lozza.tellygrid.ui

import android.media.tv.TvInputManager
import android.media.tv.TvView
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideCursor
import io.github.lozza.tellygrid.data.GuideMoves
import io.github.lozza.tellygrid.data.GuideReminder
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.ProgrammeAction
import io.github.lozza.tellygrid.data.channelIndexForNumber
import io.github.lozza.tellygrid.data.favouriteKeyForGuide
import io.github.lozza.tellygrid.data.freeviewNumber
import io.github.lozza.tellygrid.data.halfHourOf
import io.github.lozza.tellygrid.data.isListed
import io.github.lozza.tellygrid.data.isOnAt
import io.github.lozza.tellygrid.data.programmeActions
import io.github.lozza.tellygrid.data.sameProgramme
import io.github.lozza.tellygrid.playback.NativeTvChannel
import kotlinx.coroutines.delay

private const val BANNER_MILLIS = 6_000L
/** Long enough to read about a few programmes, but it does go away if it is left up. */
internal const val GUIDE_MILLIS = 45_000L

/**
 * Full-screen live TV from the set's own tuner. Up and Down (or channel up and down) change
 * channel, a number goes straight to it, and OK brings up the guide over the picture.
 */
@Composable
fun NativeTvPlayerScreen(
    channel: NativeTvChannel,
    /** The same channel in the guide, for its name and what's on. */
    guideChannel: GuideChannel?,
    /** Every channel the tuner gets, in number order. */
    tunerChannels: List<GuideChannel>,
    reminders: Set<GuideReminder>,
    favouriteShowKeys: Set<String>,
    onChangeChannel: (Int) -> Unit,
    onWatchChannel: (GuideChannel) -> Unit,
    onToggleReminder: (GuideChannel, Programme) -> Unit,
    onToggleFavouriteShow: (GuideChannel, Programme) -> Unit,
    onTuneFailed: () -> Unit,
) {
    val tuneFailed by rememberUpdatedState(onTuneFailed)
    val now by rememberCurrentMinute()
    var bannerRequests by remember { mutableIntStateOf(0) }
    var showBanner by remember { mutableStateOf(true) }
    LaunchedEffect(channel, bannerRequests) {
        showBanner = true
        delay(BANNER_MILLIS)
        showBanner = false
    }

    val channels = remember(tunerChannels, guideChannel) {
        // Always includes the one being watched, even if it's hidden or the list isn't ready yet.
        if (guideChannel == null || tunerChannels.any { it.id == guideChannel.id }) tunerChannels
        else (tunerChannels + guideChannel).sortedBy { it.freeviewNumber }
    }
    val moves = remember(channels, now) { GuideMoves(channels, now, guideWindowLength) }
    var guideOpen by remember { mutableStateOf(false) }
    var moved by remember { mutableStateOf(GuideCursor(halfHourOf(now))) }
    val cursor = remember(moves, moved) { moves.settle(moved) }
    var presses by remember { mutableIntStateOf(0) }
    LaunchedEffect(guideOpen, presses) {
        if (guideOpen) {
            delay(GUIDE_MILLIS)
            guideOpen = false
        }
    }
    fun openGuide() {
        moved = moves.settle(GuideCursor(halfHourOf(now), guideChannel?.id, aim = now))
        showBanner = false
        guideOpen = true
    }
    // Changing channel with the guide up takes the highlight along.
    LaunchedEffect(guideChannel?.id) {
        val index = channels.indexOfFirst { it.id == guideChannel?.id }
        if (guideOpen && index >= 0) moved = moves.toChannel(cursor, index)
    }
    var showOptions by remember { mutableStateOf(false) }
    fun choose() {
        val chosen = moves.channel(cursor) ?: return
        val programme = moves.programme(cursor)
        when {
            programme != null && programme.hasTimes && programme.startsAt.isAfter(now) -> showOptions = true
            else -> {
                guideOpen = false
                if (chosen.id == guideChannel?.id) bannerRequests++ else onWatchChannel(chosen)
            }
        }
    }

    // The coloured buttons are for what is highlighted, or for what's being watched.
    val aboutChannel = if (guideOpen) moves.channel(cursor) else guideChannel
    val aboutProgramme = if (guideOpen) moves.programme(cursor) else guideChannel?.programmes?.firstOrNull { it.isListed && it.isOnAt(now) }
    val actions = if (aboutChannel == null) emptyList() else programmeActions(
        programme = aboutProgramme,
        now = now,
        hasReminder = aboutProgramme != null && reminders.any { it.sameProgramme(GuideReminder.forProgramme(aboutChannel, aboutProgramme)) },
        onWatchlist = aboutProgramme != null && favouriteKeyForGuide(aboutProgramme.title) in favouriteShowKeys,
    )
    fun perform(action: ProgrammeAction) {
        if (aboutChannel == null) return
        // So the change can be seen on the bar.
        if (!guideOpen) bannerRequests++
        when (action) {
            ProgrammeAction.REMIND, ProgrammeAction.CANCEL_REMINDER -> aboutProgramme?.let { onToggleReminder(aboutChannel, it) }
            ProgrammeAction.ADD_TO_WATCHLIST, ProgrammeAction.REMOVE_FROM_WATCHLIST -> aboutProgramme?.let { onToggleFavouriteShow(aboutChannel, it) }
            ProgrammeAction.MORE -> showOptions = true
        }
    }
    if (showOptions && aboutChannel != null) {
        fun choose(action: () -> Unit) {
            showOptions = false
            action()
        }
        val offered = actions.filter { it != ProgrammeAction.MORE }
        // On something later, a reminder is the likeliest thing to want.
        val likeliest = offered.firstOrNull { it == ProgrammeAction.REMIND || it == ProgrammeAction.CANCEL_REMINDER }?.takeIf { guideOpen } ?: offered.firstOrNull()
        val watchable = guideOpen && aboutChannel.id != guideChannel?.id && aboutProgramme?.startsAt?.isAfter(now) != true
        OptionsPanel(
            title = aboutProgramme?.takeIf { it.isListed }?.title ?: aboutChannel.name,
            onDismiss = { showOptions = false },
            detail = if (aboutProgramme?.hasTimes == true) "${aboutChannel.name}, ${timeOfDay(aboutProgramme.startsAt)} to ${timeOfDay(aboutProgramme.endsAt)}" else null,
            picture = aboutProgramme?.imageUri?.let { uri -> { PanelPicture(uri) } },
        ) {
            if (watchable) OptionRow("Watch now", { choose { guideOpen = false; onWatchChannel(aboutChannel) } }, initialFocus = true)
            offered.forEach { action ->
                OptionRow(action.label, { choose { perform(action) } }, mark = action.colour, initialFocus = !watchable && action == likeliest)
            }
            if (!guideOpen) OptionRow("See the guide", { choose { openGuide() } }, initialFocus = offered.isEmpty())
            OptionRow("Close", { showOptions = false }, initialFocus = guideOpen && !watchable && offered.isEmpty())
        }
    }

    var typed by remember { mutableStateOf("") }
    fun goToTyped() {
        val index = typed.toIntOrNull()?.let { channelIndexForNumber(channels, it) }
        typed = ""
        if (index == null) return
        if (guideOpen) moved = moves.toChannel(cursor, index)
        else if (channels[index].id == guideChannel?.id) bannerRequests++
        else onWatchChannel(channels[index])
    }
    // A lambda, not a ::reference, which Compose would take as unchanged and keep the first of.
    val currentGoToTyped by rememberUpdatedState { goToTyped() }
    LaunchedEffect(typed) {
        if (typed.isNotEmpty()) {
            delay(1_300)
            currentGoToTyped()
        }
    }

    var okHeld by remember { mutableStateOf(false) }
    fun onKey(event: KeyEvent): Boolean {
        val released = event.nativeKeyEvent.action == AndroidKeyEvent.ACTION_UP
        presses++
        event.typedDigit?.let { digit ->
            if (!released && event.nativeKeyEvent.repeatCount == 0) typed = (typed + digit).takeLast(4).trimStart('0')
            return true
        }
        val code = event.nativeKeyEvent.keyCode
        val isOk = code == AndroidKeyEvent.KEYCODE_DPAD_CENTER || code == AndroidKeyEvent.KEYCODE_ENTER || code == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
        if (isColouredButton(code)) {
            if (released) actions.forKey(code)?.let { perform(it) }
            return true
        }
        // Held down, OK gives the options for a remote without coloured buttons.
        if (isOk && !released) {
            if (event.nativeKeyEvent.repeatCount == 0) okHeld = false
            else if (!okHeld) {
                okHeld = true
                showOptions = true
            }
            return true
        }
        if (isOk && okHeld) {
            okHeld = false
            return true
        }
        if (guideOpen) {
            // These move while held, as in the Guide.
            val to = when (code) {
                AndroidKeyEvent.KEYCODE_DPAD_DOWN -> moves.vertical(cursor, 1)
                AndroidKeyEvent.KEYCODE_DPAD_UP -> moves.vertical(cursor, -1)
                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> moves.later(cursor)
                // The channel names are only labels here, so Left stops at what's on now.
                AndroidKeyEvent.KEYCODE_DPAD_LEFT -> moves.earlier(cursor).takeUnless { it.onChannelName }
                AndroidKeyEvent.KEYCODE_PAGE_DOWN -> moves.vertical(cursor, LIVE_GUIDE_ROWS - 1)
                AndroidKeyEvent.KEYCODE_PAGE_UP -> moves.vertical(cursor, 1 - LIVE_GUIDE_ROWS)
                AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> moves.toTime(cursor, cursor.windowStart.plus(guideWindowLength))
                AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> moves.toTime(cursor, cursor.windowStart.minus(guideWindowLength))
                else -> null
            }
            if (to != null && !released) moved = to
        }
        val action: () -> Unit = when {
            isOk && typed.isNotEmpty() -> ({ goToTyped() })
            isOk -> ({ if (guideOpen) choose() else openGuide() })
            code == AndroidKeyEvent.KEYCODE_GUIDE -> ({ if (guideOpen) guideOpen = false else openGuide() })
            // The arrows move as they do in the Guide, where Down is the next channel.
            code == AndroidKeyEvent.KEYCODE_CHANNEL_UP || !guideOpen && code == AndroidKeyEvent.KEYCODE_DPAD_DOWN -> ({ onChangeChannel(1) })
            code == AndroidKeyEvent.KEYCODE_CHANNEL_DOWN || !guideOpen && code == AndroidKeyEvent.KEYCODE_DPAD_UP -> ({ onChangeChannel(-1) })
            !guideOpen && (code == AndroidKeyEvent.KEYCODE_DPAD_LEFT || code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT) -> ({ openGuide() })
            code == AndroidKeyEvent.KEYCODE_INFO -> ({ if (guideOpen) guideOpen = false; bannerRequests++ })
            // The Record button does the same as red, as it's the one people reach for.
            code == AndroidKeyEvent.KEYCODE_MEDIA_RECORD -> ({ actions.forKey(AndroidKeyEvent.KEYCODE_PROG_RED)?.let { perform(it) } })
            else -> return guideOpen && code in GUIDE_KEYS
        }
        // On release, so holding a button doesn't race through the channels.
        if (released) action()
        return true
    }
    BackHandler(enabled = guideOpen) { guideOpen = false }

    // Keys are handled here, not by the TvView: it is created before it is on screen, when it can't
    // take focus yet. Back is the caller's BackHandler, unless the guide is up.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onKeyEvent { onKey(it) }
            .focusRequester(focus)
            .focusable(),
    ) {
        // Goes up each time the picture has to be set up from scratch on the same channel.
        var session by remember { mutableIntStateOf(0) }
        key(channel, session) {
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
                            // A fresh TvView: tuning the old one again gave sound but a black screen.
                            session++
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
                Column(
                    // Above the guide when that's up.
                    if (guideOpen) Modifier.align(Alignment.TopCenter).padding(top = 60.dp) else Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No signal", color = Paper, fontSize = 39.sp, letterSpacing = (-1.4).sp, fontWeight = FontWeight.Light)
                    Text(
                        "Check the aerial cable, or press Up or Down for another channel.",
                        color = PaperSoft, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        if (guideOpen) LiveGuide(
            channels = channels,
            cursor = cursor,
            now = now,
            playingId = guideChannel?.id,
            favouriteShowKeys = favouriteShowKeys,
            actions = actions,
            active = !showOptions,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) else if (showBanner) ChannelBanner(channel.lcn, guideChannel, now, Modifier.align(Alignment.BottomCenter))
        if (typed.isNotEmpty()) TypedNumber(typed, channels, Modifier.align(Alignment.Center))
    }
}

private val GUIDE_KEYS = setOf(
    AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN, AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
    AndroidKeyEvent.KEYCODE_PAGE_UP, AndroidKeyEvent.KEYCODE_PAGE_DOWN,
    AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD, AndroidKeyEvent.KEYCODE_MEDIA_REWIND,
)

/** How long to wait before saying there is no signal, or null when the picture isn't missing. */
internal fun noSignalDelayMillis(reason: Int?): Long? = when (reason) {
    null, TvInputManager.VIDEO_UNAVAILABLE_REASON_AUDIO_ONLY -> null
    // Weak signal too: a tuner can say that and then find the picture. BBC One HD has taken 10 seconds.
    else -> 15_000L
}
