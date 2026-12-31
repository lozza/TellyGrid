package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.playback.ButtonDestination
import io.github.lozza.tellygrid.playback.RemoteButtonCapture
import io.github.lozza.tellygrid.playback.RemoteButtonStore
import io.github.lozza.tellygrid.playback.RemoteButtons

private sealed interface RemoteButtonsStep {
    data object List : RemoteButtonsStep
    data object Capturing : RemoteButtonsStep
    data class Choosing(val keyCode: Int) : RemoteButtonsStep
}

/**
 * Settings > Remote buttons: press a button on the remote, then pick the page it opens.
 * The accessibility service catches the button anywhere on the TV, including inside other apps.
 */
@Composable
fun RemoteButtonsScreen(remoteAllowed: Boolean, onAllowRemote: () -> Unit, onOpenPage: (TopPage) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var mappings by remember { mutableStateOf(RemoteButtonStore.all(context)) }
    var step by remember { mutableStateOf<RemoteButtonsStep>(RemoteButtonsStep.List) }

    BackHandler {
        if (step == RemoteButtonsStep.List) onBack() else step = RemoteButtonsStep.List
    }

    val choosing = step as? RemoteButtonsStep.Choosing
    if (choosing != null) key(choosing.keyCode) {
        val keyCode = choosing.keyCode
        val existing = mappings[keyCode]
        fun save(destination: ButtonDestination?) {
            RemoteButtonStore.set(context, keyCode, destination)
            mappings = RemoteButtonStore.all(context)
            step = RemoteButtonsStep.List
        }
        OptionsPanel(
            "${RemoteButtons.label(keyCode)} button", { step = RemoteButtonsStep.List },
            detail = "What should it open?" + (RemoteButtons.inAppUse(keyCode)?.let { " $it, which this replaces." } ?: ""),
        ) {
            ButtonDestination.entries.forEach { destination ->
                OptionRow(destination.label, { save(destination) }, ticked = destination == existing, initialFocus = destination == (existing ?: ButtonDestination.entries.first()))
            }
            if (existing != null) OptionRow("Give it back to the TV", { save(null) })
        }
    }

    if (step == RemoteButtonsStep.Capturing) {
        DisposableEffect(Unit) {
            RemoteButtonCapture.listener = { keyCode -> step = RemoteButtonsStep.Choosing(keyCode) }
            onDispose { RemoteButtonCapture.listener = null }
        }
        SubPage("Press a button", "Press the button on your remote you want to use.", onOpenPage) {
            Column(Modifier.padding(start = Edge, top = 30.dp).width(ColumnWidth)) {
                Text("Waiting for a button…", color = Paper, fontSize = 24.sp, letterSpacing = (-0.7).sp, fontWeight = FontWeight.Light)
                Text(
                    "The arrows, OK, Back, Home, volume, power and number buttons can't be changed.",
                    color = PaperSoft, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                )
                LookButton("Cancel", { step = RemoteButtonsStep.List }, initialFocus = true)
            }
        }
        return
    }

    SubPage("Remote buttons", "Pick what a button on your remote opens. It works everywhere, even in other apps.", onOpenPage) {
        TwoColumns(
            left = {
                // The same service catches both, so without it no press would ever arrive.
                if (!remoteAllowed) SettingsRow("Switch TellyGrid on first", "It can't tell which button you press until you do", onClick = onAllowRemote, requestInitialFocus = true)
                else SettingsRow("Add a button", "Press a button on your remote, then pick where it goes", onClick = { step = RemoteButtonsStep.Capturing }, requestInitialFocus = true)
                if (mappings.isNotEmpty()) SettingsSection("Your buttons")
                mappings.entries.sortedBy { RemoteButtons.label(it.key) }.forEach { (keyCode, destination) ->
                    key(keyCode) {
                        SettingsRow("${RemoteButtons.label(keyCode)} button", "Opens ${when (destination) { ButtonDestination.GUIDE -> "the TV guide"; ButtonDestination.SMALL_GUIDE -> "the small guide over apps"; else -> destination.label }}", "Change", { step = RemoteButtonsStep.Choosing(keyCode) })
                    }
                }
            },
            right = {
                Column(Modifier.fillMaxWidth().height(232.dp).optionFill(false).padding(24.dp)) {
                    Text("What can they open?", color = Paper, fontSize = 19.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Light)
                    ButtonDestination.entries.chunked(2).forEach { pair ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            pair.forEach { Text(it.label, color = Paper, fontSize = 14.sp, modifier = Modifier.weight(1f)) }
                        }
                    }
                }
            },
        )
    }
}
