package io.github.lozza.tellygrid.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Why TellyGrid is asking to be switched on in Android's Accessibility settings. */
enum class RemoteSetup { HOME_BUTTON, OTHER_BUTTONS }

/**
 * How to switch TellyGrid on in Android's Accessibility settings, which is what lets it answer the
 * Home button and any others set up in Settings. Shown on first install, and again if the TV
 * switches it off later (some do after a restart or an update).
 *
 * On Android 13+ a sideloaded app's accessibility service is a "restricted setting": the switch
 * flips straight back off until the user picks Allow restricted settings on TellyGrid's App info
 * page, so those steps are shown on newer Android versions.
 *
 * MainActivity re-checks the service every time it resumes, so returning from Android's
 * settings with the service on moves straight past this screen.
 */
@Composable
fun HomeOverrideSetupScreen(
    reason: RemoteSetup,
    onOpenAccessibilitySettings: () -> Boolean,
    onOpenAppInfo: () -> Boolean,
    onCheckAgain: () -> Boolean,
    onSkip: () -> Unit,
) {
    val restricted = Build.VERSION.SDK_INT >= 33
    val forHome = reason == RemoteSetup.HOME_BUTTON
    var problem by remember { mutableStateOf<String?>(null) }
    // TellyGrid may be the launcher, so on first install Back has nowhere sensible to go from here.
    BackHandler { if (!forHome) onSkip() }
    SetupPage(
        if (forHome) "Make the Home button open TellyGrid" else "Let TellyGrid hear your remote",
        if (forHome) "Right now, Home on your remote opens your TV's own home screen."
        else "It needs switching on in your TV's settings before other buttons can open it.",
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = Edge, top = if (restricted) 20.dp else 30.dp, end = Edge),
            verticalArrangement = Arrangement.spacedBy(if (restricted) 9.dp else 14.dp),
        ) {
            val steps = if (restricted) listOf(
                // Android 13+: allow restricted settings first, or the switch flips back off.
                "Open TellyGrid's app info, using the button below",
                "Press ⋮ at the top right, pick Allow restricted settings, then press Back",
                "Open Accessibility settings and pick TellyGrid",
                "Switch it on, say OK, then press Back until you're here again",
            ) else listOf(
                "Open Accessibility settings, using the button below",
                "Pick TellyGrid",
                "Switch it on, say OK, then press Back until you're here again",
            )
            steps.forEachIndexed { index, step -> SetupStep(index + 1, step) }
            Text(
                problem ?: ((if (restricted) "If the switch turns itself back off, steps 1 and 2 sort it. No ⋮ menu? Run this from a computer: " +
                    "adb shell appops set io.github.lozza.tellygrid ACCESS_RESTRICTED_SETTINGS allow\n" else "") +
                    "Can't find it? Accessibility is usually under Device Preferences, System or General. On a Philips, try Android settings, then Device Preferences.\n" +
                    "TellyGrid can't see what's on your screen. It only listens for the Home button and any other buttons you set up."),
                color = if (problem != null) Color(0xFFFFB4C6) else PaperSoft, fontSize = if (restricted) 11.5.sp else 12.5.sp, lineHeight = if (restricted) 17.sp else 19.sp,
                modifier = Modifier.width(720.dp).padding(top = 6.dp),
            )
        }
        Row(Modifier.padding(start = Edge, top = 12.dp, bottom = 40.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (restricted) LookButton("Open TellyGrid app info", {
                if (!onOpenAppInfo()) problem = "Your TV wouldn't open that from here. Go to Settings, Apps, TellyGrid instead."
            }, initialFocus = true)
            LookButton("Open Accessibility settings", {
                if (!onOpenAccessibilitySettings()) problem = "Your TV wouldn't open its settings from here. Press the Settings button on your remote, then find Accessibility."
            }, initialFocus = !restricted)
            LookButton("I've turned it on", {
                if (!onCheckAgain()) problem = if (restricted) "It's still off. If the switch keeps turning itself off, do steps 1 and 2 first, then try again."
                else "It's still off. Open Accessibility settings, pick TellyGrid and switch it on."
            })
            LookButton(if (forHome) "Skip for now" else "Not now", onSkip)
        }
    }
}

@Composable
private fun SetupStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).optionFill(false), contentAlignment = Alignment.Center) {
            Text("$number", color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Light)
        }
        Text(text, color = Paper, fontSize = 15.5.sp, lineHeight = 21.sp, modifier = Modifier.padding(start = 15.dp))
    }
}
