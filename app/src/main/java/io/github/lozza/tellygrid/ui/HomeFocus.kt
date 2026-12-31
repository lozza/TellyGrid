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
    var key: String = FIRST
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

    /** A button was pressed before the old spot turned up, so leave the highlight to the viewer. */
    fun stopRestoring() {
        restoring = false
    }

    fun wants(itemKey: String, first: Boolean): Boolean = restoring && (key == itemKey || first && key == FIRST)

    /** Whatever is first on the page will do: nothing was remembered, or it has gone. */
    fun reset() {
        key = FIRST
    }

    companion object {
        const val FIRST = "first"
    }
}

val LocalHomeFocus = staticCompositionLocalOf<HomeFocus?> { null }

/**
 * Marks something on Home that can be highlighted. [key] must be unique on the page, and [first] is
 * for the one that is highlighted when Home opens.
 */
@Composable
fun Modifier.homeFocusKey(key: String?, first: Boolean = false): Modifier {
    val focus = LocalHomeFocus.current
    if (focus == null || key == null) return this
    val requester = remember { FocusRequester() }
    LaunchedEffect(focus, key, first) {
        if (focus.wants(key, first)) {
            withFrameNanos { }
            // Not if the highlight was moved in the meantime.
            if (focus.wants(key, first)) {
                focus.stopRestoring()
                runCatching { requester.requestFocus() }
            }
        }
    }
    return focusRequester(requester).onFocusChanged { if (it.isFocused) focus.focused(key) }
}
