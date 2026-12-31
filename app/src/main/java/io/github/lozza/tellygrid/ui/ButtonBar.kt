package io.github.lozza.tellygrid.ui

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.ProgrammeAction
import io.github.lozza.tellygrid.playback.RemoteButtonStore

private val ProgrammeAction.keyCode: Int
    get() = when (this) {
        ProgrammeAction.ADD_TO_WATCHLIST, ProgrammeAction.REMOVE_FROM_WATCHLIST -> KeyEvent.KEYCODE_PROG_RED
        ProgrammeAction.REMIND, ProgrammeAction.CANCEL_REMINDER -> KeyEvent.KEYCODE_PROG_GREEN
        ProgrammeAction.MORE -> KeyEvent.KEYCODE_PROG_BLUE
    }

internal val ProgrammeAction.colour: Color
    get() = when (this) {
        ProgrammeAction.ADD_TO_WATCHLIST, ProgrammeAction.REMOVE_FROM_WATCHLIST -> ButtonRed
        ProgrammeAction.REMIND, ProgrammeAction.CANCEL_REMINDER -> ButtonGreen
        ProgrammeAction.MORE -> ButtonBlue
    }

/** The action a coloured button stands for here, or null when it has nothing to do. */
internal fun List<ProgrammeAction>.forKey(keyCode: Int): ProgrammeAction? = firstOrNull { it.keyCode == keyCode }

internal fun isColouredButton(keyCode: Int): Boolean =
    keyCode in KeyEvent.KEYCODE_PROG_RED..KeyEvent.KEYCODE_PROG_BLUE

/** Which coloured button does what, along the bottom of the Guide and live TV, and what OK does. */
@Composable
internal fun ButtonBar(actions: List<ProgrammeAction>, ok: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // A button given another job in Settings never gets here, so it shouldn't be promised.
    val taken = remember { RemoteButtonStore.all(context).keys }
    KeyBar(modifier, ok) { actions.forEach { if (it.keyCode !in taken) KeyHint(it.colour, it.short) } }
}
