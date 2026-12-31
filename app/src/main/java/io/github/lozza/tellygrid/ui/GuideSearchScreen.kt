package io.github.lozza.tellygrid.ui

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.GuideSearchGroup
import io.github.lozza.tellygrid.data.GuideSearchResult
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.searchGuide
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val openedRow = remember { FocusRequester() }
    val listState = rememberLazyListState()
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
    // The same on coming back from one of them.
    var toResults by remember { mutableStateOf(query.isNotBlank()) }
    val voice = rememberVoiceSearch { spoken -> query = spoken; toResults = true }
    LaunchedEffect(results) {
        if (toResults && results != null) {
            toResults = false
            // Each group has a heading above it.
            val at = results.orEmpty().flatMap { group -> listOf<String?>(null) + group.results.map { it.key } }.indexOf(opened ?: "")
            if (at > 0) {
                listState.scrollToItem((at - 2).coerceAtLeast(0))
                openedRow.requestWhenReady()
            } else (if (results.isNullOrEmpty()) inputFocus else firstRow).requestWhenReady()
            opened = null
        }
    }

    LaunchedEffect(Unit) { if (query.isBlank()) inputFocus.requestWhenReady() }

    val now by rememberCurrentMinute()
    Box(Modifier.fillMaxSize().background(PageBackground)) {
        Column(Modifier.fillMaxSize().padding(top = 88.dp)) {
            Row(Modifier.padding(horizontal = Edge), verticalAlignment = Alignment.Bottom) {
                SearchInput(
                    query = query,
                    onQueryChanged = { query = it },
                    focusRequester = inputFocus,
                    // Stays put when there is nothing below to go to.
                    onMoveToResults = { runCatching { firstRow.requestFocus() } },
                    modifier = Modifier.weight(1f),
                )
                if (voice != null) {
                    Spacer(Modifier.width(20.dp))
                    LookButton("Speak", voice)
                }
            }
            val found = results
            LazyColumn(
                Modifier.fillMaxSize(), state = listState, verticalArrangement = Arrangement.spacedBy(11.dp),
                contentPadding = PaddingValues(start = Edge, end = Edge, top = 26.dp, bottom = 40.dp),
            ) {
                when {
                    query.isBlank() -> if (recentSearches.isEmpty()) item {
                        SearchNote("Type the name of a show or channel. You'll see what's on now and in the next couple of days.")
                    }
                    found == null -> Unit
                    found.isEmpty() -> item { SearchNote("Nothing called \"${query.trim()}\" is coming up.") }
                    else -> found.forEachIndexed { groupIndex, group ->
                        item(key = "section-${group.section.name}") { RowHeading(group.section.label) }
                        itemsIndexed(group.results, key = { _, it -> it.key }) { index, result ->
                            SearchResultRow(
                                result = result,
                                now = now,
                                onClick = {
                                    onSearched(query)
                                    opened = result.key
                                    onResultSelected(result.channel, result.programme)
                                },
                                focusRequester = if (result.key == opened) openedRow else firstRow.takeIf { groupIndex == 0 && index == 0 },
                            )
                        }
                    }
                }
                if (recentSearches.isNotEmpty() && (query.isBlank() || found != null)) item(key = "recent") {
                    Column {
                        RowHeading("Recent searches", Modifier.padding(bottom = 11.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            // As many as fit on one line, as long searches would run off the side.
                            var room = 92
                            recentSearches.takeWhile { room -= it.length + 5; room >= 0 }.forEachIndexed { index, recent ->
                                LookButton(
                                    recent, { query = recent; toResults = true }, height = 36.dp,
                                    modifier = if (index == 0 && (query.isBlank() || found.isNullOrEmpty())) Modifier.focusRequester(firstRow) else Modifier,
                                )
                            }
                            LookButton("Clear", { onClearSearches(); inputFocus.requestFocus() }, height = 36.dp)
                        }
                    }
                }
            }
        }
        TopMenu(TopPage.SEARCH, onOpenPage)
    }
}

private val GuideSearchResult.key: String get() = "${channel.id}-${programme.id}"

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
    Text(text, color = PaperSoft, fontSize = 14.sp)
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
        cursorBrush = SolidColor(Violet),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        textStyle = LocalTextStyle.current.copy(color = Paper, fontSize = 36.sp, letterSpacing = (-1.2).sp, fontWeight = FontWeight.Light),
        modifier = modifier
            .height(56.dp)
            .drawBehind {
                val line = (if (focused) 2.dp else 1.dp).toPx()
                drawRect(if (focused) Paper else Color(0x6BFFFFFF), topLeft = Offset(0f, size.height - line), size = Size(size.width, line))
                // A magnifying glass.
                val stroke = 1.6.dp.toPx()
                val middle = Offset(11.dp.toPx(), 25.dp.toPx())
                val radius = 7.dp.toPx()
                drawCircle(Paper, radius, middle, style = Stroke(stroke))
                drawLine(Paper, middle + Offset(radius * 0.72f, radius * 0.72f), middle + Offset(radius * 1.65f, radius * 1.65f), stroke)
            }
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
            .padding(start = 39.dp),
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isBlank()) Text("Search for a show or channel", color = Color(0x99FFFFFF), fontSize = 30.sp, letterSpacing = (-1).sp, fontWeight = FontWeight.Light, maxLines = 1)
                field()
            }
        },
    )
}

@Composable
private fun SearchResultRow(result: GuideSearchResult, now: Instant, onClick: () -> Unit, focusRequester: FocusRequester?) {
    var focused by remember(result.programme.id) { mutableStateOf(false) }
    val picture by rememberRemoteImage(cardArtworkUri(result.programme.imageUri), maxWidth = 360, fallback = result.programme.imageUri)
    Row(
        Modifier.fillMaxWidth()
            .height(74.dp)
            .highlight { focused }
            .optionFill(focused)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .clip(LookShape)
            .padding(end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(131.5.dp).height(74.dp).background(PlateColour)) {
            picture?.let { Image(it, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(result.programme.title, color = Paper, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (result.programme.startsAt.isAfter(now)) dayAndTime(result.programme.startsAt, now) else "On now, until ${timeOfDay(result.programme.endsAt)}",
                color = if (focused) Color(0xFFEFE8FF) else PaperMuted, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp),
            )
        }
        ChannelPlate(result.channel, Modifier.size(64.dp, 30.dp))
    }
}
