package io.github.lozza.tellygrid.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Remembers what was highlighted on Home. Home leaves the screen while the Guide, Settings or
 * live TV is open, and the highlight goes with it, so without this nothing is highlighted on
 * the way back until another button is pressed.
 */
class HomeFocus {
    var key: String = TOP
        private set

    /** True from Home appearing until its highlight is back; other focus changes are ignored. */
    var restoring: Boolean = false
        private set

    fun beginRestore() {
        restoring = true
    }

    fun focused(itemKey: String) {
        if (restoring && itemKey != key) return
        restoring = false
        key = itemKey
    }

    /** The remembered item has gone (a finished programme, say): settle for the menu. */
    fun giveUp() {
        key = TOP
    }

    fun reset() {
        key = TOP
    }

    companion object {
        const val TOP = "menu:HOME"
    }
}

val LocalHomeFocus = staticCompositionLocalOf<HomeFocus?> { null }

/** Marks something on Home that can be highlighted. [key] must be unique on the page. */
@Composable
fun Modifier.homeFocusKey(key: String?): Modifier {
    val focus = LocalHomeFocus.current
    if (focus == null || key == null) return this
    val requester = remember { FocusRequester() }
    LaunchedEffect(focus, key) {
        if (focus.restoring && focus.key == key) {
            withFrameNanos { }
            runCatching { requester.requestFocus() }
        }
    }
    return focusRequester(requester).onFocusChanged { if (it.isFocused) focus.focused(key) }
}
