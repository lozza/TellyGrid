package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.sp
import android.os.Build
import io.github.lozza.tellygrid.R

/**
 * Full-screen setup gate shown whenever the "TellyGrid Home button" accessibility
 * service is off: on first install, and again if the TV switches it off later (some TVs do
 * after a restart or an app update). Without it the remote's Home button opens the stock
 * launcher instead of TellyGrid, but the user can choose "Skip for now" and carry on.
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
    onOpenAccessibilitySettings: () -> Boolean,
    onOpenAppInfo: () -> Boolean,
    onCheckAgain: () -> Boolean,
    onSkip: () -> Unit,
) {
    val restricted = Build.VERSION.SDK_INT >= 33
    var stillOff by remember { mutableStateOf(false) }
    var settingsFailed by remember { mutableStateOf(false) }
    var appInfoFailed by remember { mutableStateOf(false) }
    // TellyGrid is the launcher, so Back has nowhere sensible to go from here.
    BackHandler {}
    MaterialTheme(typography = TellyGridTypography) { ClearHighlights {
        Box(Modifier.fillMaxSize().background(ScreenBackground)) {
            Column(Modifier.fillMaxSize().padding(horizontal = 72.dp, vertical = 28.dp).widthIn(max = 820.dp)) {
                // The steps give way on a small screen, so the buttons below always stay on it.
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Image(
                    painter = painterResource(R.drawable.logo_full),
                    contentDescription = "TellyGrid",
                    modifier = Modifier.height(28.dp),
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    "ONE MORE THING",
                    color = ScreenAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Make the Home button open TellyGrid",
                    color = ScreenPaper,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Right now, Home on your remote opens your TV's own home screen. Turn on TellyGrid in the TV's " +
                        "Accessibility settings and it'll come here instead. TellyGrid can't see what's on your " +
                        "screen. It only listens for the Home button and any other buttons you set up.",
                    color = ScreenMuted,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(14.dp))
                if (restricted) {
                    // Android 13+: allow restricted settings first, or the switch flips back off.
                    SetupStep(1, "Open TellyGrid's app info, using the button below")
                    SetupStep(2, "Press ⋮ at the top right, pick Allow restricted settings, then press Back")
                    SetupStep(3, "Open Accessibility settings and pick TellyGrid Home button")
                    SetupStep(4, "Switch it on, say OK, then press Back until you're here again")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "If the switch turns itself back off, that's Android being careful with apps that aren't from " +
                            "the Play Store. Steps 1 and 2 sort it. No ⋮ menu? Run this from a computer: " +
                            "adb shell appops set io.github.lozza.tellygrid ACCESS_RESTRICTED_SETTINGS allow",
                        color = ScreenMuted,
                        fontSize = 13.sp,
                    )
                } else {
                    SetupStep(1, "Open Accessibility settings, using the button below")
                    SetupStep(2, "Pick TellyGrid Home button")
                    SetupStep(3, "Switch it on, say OK, then press Back until you're here again")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Can't find it? Look for Accessibility in your TV's own settings. It's usually under Device " +
                        "Preferences, System or General. On a Philips, try Android settings, then Device Preferences.",
                    color = ScreenMuted,
                    fontSize = 13.sp,
                )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (restricted) {
                        SetupButton("Open TellyGrid app info", { appInfoFailed = !onOpenAppInfo() }, primary = true)
                    }
                    SetupButton("Open Accessibility settings", { settingsFailed = !onOpenAccessibilitySettings() }, primary = !restricted)
                    SetupButton("I've turned it on", { stillOff = !onCheckAgain() }, primary = false)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SetupButton("Skip for now", onSkip, primary = false)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "You can still use TellyGrid, but Home will open your TV's own home screen. " +
                            "Change your mind any time in Settings, Home button.",
                        color = ScreenMuted,
                        fontSize = 13.sp,
                    )
                }
                if (appInfoFailed) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Your TV wouldn't open that from here. Go to Settings, Apps, TellyGrid instead.",
                        color = FocusRing,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (settingsFailed) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Your TV wouldn't open its settings from here. Press the Settings button on your remote " +
                            "(or the gear icon), then find Accessibility.",
                        color = FocusRing,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (stillOff) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (restricted) {
                            "It's still off. If the switch keeps turning itself off, do steps 1 and 2 first, then try again."
                        } else {
                            "It's still off. Open Accessibility settings and switch on TellyGrid Home button."
                        },
                        color = FocusRing,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    } }
}

@Composable
private fun SetupStep(number: Int, text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(RowSelected),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", color = ScreenPaper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, color = ScreenPaper, fontSize = 16.sp)
    }
}

@Composable
internal fun SetupButton(label: String, onClick: () -> Unit, primary: Boolean) {
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    if (primary) LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Box(
        Modifier.height(48.dp)
            .clip(RowShape)
            .background(if (focused) RowFocused else RowIdle)
            .then(if (focused) Modifier.border(2.dp, FocusRing, RowShape) else Modifier)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = ScreenPaper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}
