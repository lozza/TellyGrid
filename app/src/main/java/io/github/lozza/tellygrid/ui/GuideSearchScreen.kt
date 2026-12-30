package io.github.lozza.tellygrid.ui

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import io.github.lozza.tellygrid.data.GuideSearchGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideSearchResult
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.searchGuide
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Finds programmes and channels in the listings already on the TV. */
@Composable
fun GuideSearchScreen(
    channels: List<GuideChannel>,
    recentSearches: List<String>,
    onSearched: (String) -> Unit,
    onClearSearches: () -> Unit,
    onResultSelected: (GuideChannel, Programme) -> Unit,
    onOpenPage: (TopPage) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val inputFocus = remember { FocusRequester() }
    val firstRow = remember { FocusRequester() }
    // Worked out away from the screen, and not until typing pauses, so the keyboard never sticks.
    val results by produceState<List<GuideSearchGroup>?>(null, channels, query) {
        if (query.isBlank()) {
            value = null
        } else {
            delay(150)
            value = withContext(Dispatchers.Default) { searchGuide(channels, query, Instant.now()) }
        }
    }
    // After a recent or spoken search there is nothing to type, so go straight to what it found.
    var toResults by remember { mutableStateOf(false) }
    val voice = rememberVoiceSearch { spoken -> query = spoken; toResults = true }
    LaunchedEffect(results) {
        if (toResults && results != null) {
            toResults = false
            (if (results.isNullOrEmpty()) inputFocus else firstRow).requestWhenReady()
        }
    }

    LaunchedEffect(Unit) { inputFocus.requestWhenReady() }

    Column(Modifier.fillMaxSize().background(ScreenBackground)) {
        TopMenu(TopPage.SEARCH, onOpenPage)
        Column(Modifier.weight(1f).padding(horizontal = 50.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SearchInput(
                    query = query,
                    onQueryChanged = { query = it },
                    focusRequester = inputFocus,
                    // Stays put when there is nothing below to go to.
                    onMoveToResults = { runCatching { firstRow.requestFocus() } },
                    modifier = Modifier.weight(1f),
                )
                if (voice != null) {
                    Spacer(Modifier.width(12.dp))
                    VoiceButton(voice)
                }
            }
            Spacer(Modifier.height(16.dp))
            val found = results
            when {
                query.isBlank() && recentSearches.isEmpty() ->
                    SearchNote("Type the name of a show or channel. You'll see what's on now and in the next couple of days.")
                query.isBlank() -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
                    item { SettingsSection("Recent searches") }
                    itemsIndexed(recentSearches, key = { _, it -> it }) { index, recent ->
                        SimpleRow(recent, if (index == 0) firstRow else null) { query = recent; toResults = true }
                    }
                    item { SimpleRow("Clear recent searches", null, quiet = true) { onClearSearches(); inputFocus.requestFocus() } }
                }
                found == null -> Unit
                found.isEmpty() -> SearchNote("Nothing called \"${query.trim()}\" is coming up.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
                    found.forEachIndexed { groupIndex, group ->
                        item(key = "section-${group.section.name}") { SettingsSection(group.section.label) }
                        itemsIndexed(group.results, key = { _, it -> "${it.channel.id}-${it.programme.id}" }) { index, result ->
                            SearchResultRow(
                                result = result,
                                onClick = {
                                    onSearched(query)
                                    onResultSelected(result.channel, result.programme)
                                },
                                focusRequester = firstRow.takeIf { groupIndex == 0 && index == 0 },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Android's own speech box, or null on a TV that hasn't got one. */
@Composable
private fun rememberVoiceSearch(onSpoken: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val intent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "What are you looking for?")
    }
    val available = remember { intent.resolveActivity(context.packageManager) != null }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onSpoken)
    }
    return if (available) ({ runCatching { launcher.launch(intent) } }) else null
}

@Composable
private fun SearchNote(text: String) {
    Text(text, color = ScreenMuted, fontSize = 15.sp)
}

@Composable
private fun VoiceButton(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.height(56.dp).clip(RowShape)
            .background(if (focused) RowFocused else RowIdle)
            .then(if (focused) Modifier.border(2.dp, FocusRing, RowShape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) { Text("Speak", color = ScreenPaper, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun SimpleRow(text: String, focusRequester: FocusRequester?, quiet: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(
        text,
        color = if (quiet && !focused) ScreenMuted else ScreenPaper,
        fontSize = if (quiet) 14.sp else 17.sp,
        fontWeight = if (quiet) FontWeight.Normal else FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().clip(RowShape)
            .background(if (focused) RowFocused else if (quiet) Color.Transparent else RowIdle)
            .then(if (focused) Modifier.border(2.dp, FocusRing, RowShape) else Modifier)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    )
}

@Composable
private fun SearchInput(
    query: String,
    onQueryChanged: (String) -> Unit,
    focusRequester: FocusRequester,
    onMoveToResults: () -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = query,
        onValueChange = onQueryChanged,
        singleLine = true,
        cursorBrush = SolidColor(Color.White),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
        modifier = modifier
            .height(56.dp)
            .clip(RowShape)
            .background(if (focused) Color(0xFF6D4C7A) else RowIdle)
            .then(if (focused) Modifier.border(2.dp, FocusRing, RowShape) else Modifier)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                // The text box would otherwise keep these for its cursor, with no way out of it.
                when {
                    event.type != KeyEventType.KeyDown -> false
                    event.key == Key.DirectionDown -> {
                        onMoveToResults()
                        true
                    }
                    event.key == Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                    event.key == Key.DirectionRight && query.isEmpty() -> focusManager.moveFocus(FocusDirection.Right)
                    else -> false
                }
            }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        decorationBox = { field ->
            if (query.isBlank()) Text("Search for a show or channel", color = Color(0xFFCDBFDB), fontSize = 20.sp)
            field()
        },
    )
}

@Composable
private fun SearchResultRow(
    result: GuideSearchResult,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
) {
    var focused by remember(result.programme.id) { mutableStateOf(false) }
    val times = remember {
        DateTimeFormatter.ofPattern("EEE HH:mm").withZone(ZoneId.systemDefault())
    }
    Row(
        Modifier.fillMaxWidth()
            .height(64.dp)
            .clip(RowShape)
            .background(if (focused) RowFocused else RowIdle)
            .then(if (focused) Modifier.border(2.dp, FocusRing, RowShape) else Modifier)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            result.channel.number.toString(),
            color = Color(0xFFE0B5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(42.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(result.programme.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${result.channel.name}  ·  ${times.format(result.programme.startsAt)}",
                color = Color(0xFFCDBFDB), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(if (focused) "SHOW IN GUIDE" else "", color = if (focused) Color.White else Color(0xFFCDBFDB), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
