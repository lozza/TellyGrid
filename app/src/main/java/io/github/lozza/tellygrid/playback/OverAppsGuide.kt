package io.github.lozza.tellygrid.playback

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.ui.GuideOverApp

/**
 * What the guide over other apps needs from TellyGrid. Both run in one process, and it stays up
 * while the accessibility service is switched on.
 */
object OverAppsGuide {
    @Volatile var channels: List<GuideChannel> = emptyList()

    /** The channel last opened in another app. Changing channel inside that app can't be seen. */
    @Volatile private var opened: String? = null
    @Volatile private var openedIn: String? = null
    @Volatile private var onScreen: String? = null

    fun opened(channelId: String?) {
        opened = channelId
        openedIn = null
    }

    fun appOnScreen(packageName: String) {
        onScreen = packageName
        if (openedIn == null) openedIn = packageName
    }

    /** Null once a different app is on screen, when there's no telling what's playing. */
    fun playingId(): String? = opened.takeIf { onScreen != null && onScreen == openedIn }
}

/** TellyGrid's small guide, drawn over whichever app is playing. */
internal class OverAppsGuideWindow(
    private val service: AccessibilityService,
    private val onPicked: (GuideChannel, Programme?) -> Unit,
) {
    private var shown: Shown? = null

    val isShown: Boolean get() = shown != null

    /** False if there is nothing to show, or the TV won't have it. */
    fun show(): Boolean {
        val channels = OverAppsGuide.channels
        if (channels.isEmpty()) return false
        if (shown != null) return true
        val owner = Shown()
        var onKey: (KeyEvent) -> Boolean = { false }
        val view = object : FrameLayout(service) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean = onKey(event) || super.dispatchKeyEvent(event)
        }
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        view.isFocusableInTouchMode = true
        view.addView(
            ComposeView(service).apply {
                setContent {
                    GuideOverApp(
                        channels, OverAppsGuide.playingId(), onKeys = { onKey = it }, onClose = ::hide,
                        onPicked = { channel, programme -> hide(); onPicked(channel, programme) },
                    )
                }
            },
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            title = "TellyGrid guide"
        }
        return runCatching { windows().addView(view, params) }.onSuccess {
            owner.view = view
            owner.start()
            shown = owner
            view.requestFocus()
        }.isSuccess
    }

    fun hide() {
        val owner = shown ?: return
        shown = null
        owner.stop()
        runCatching { windows().removeView(owner.view) }
    }

    private fun windows() = service.getSystemService(WindowManager::class.java)

    /** Stands in for the activity Compose expects to be part of. */
    private class Shown : LifecycleOwner, SavedStateRegistryOwner {
        lateinit var view: FrameLayout
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this).apply { performRestore(null) }
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        fun start() { registry.currentState = Lifecycle.State.RESUMED }
        fun stop() { registry.currentState = Lifecycle.State.DESTROYED }
    }
}
