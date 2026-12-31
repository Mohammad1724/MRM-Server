package com.mrm.server.ui.update

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrm.server.model.PersianFormat
import com.mrm.server.ui.designsystem.MrmAppColors
import com.mrm.server.ui.designsystem.MrmColors
import com.mrm.server.ui.designsystem.MrmShapes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Phase A (UI audit): the terminal palette lives in the design system so the
// same navy/ink is not re-declared per file.
private val TermBg = MrmAppColors.TerminalBackground
private val TermText = MrmAppColors.TerminalText
private val HitMint = MrmAppColors.SuccessBadge

/**
 * Raw-log mockup 1 (user-picked): a live terminal window over the
 * exact server log — line numbers, a «زنده» badge while running,
 * syntax colours (Hit mint, Get/Fetched moon-orange, sizes and
 * suite names yellow, errors red), highlighted important lines,
 * auto-scroll with a jump-to-end button, copy and search. The log
 * text itself is never altered: search only filters which real
 * lines show (keeping their original numbers) and copy puts the
 * untouched log on the clipboard.
 */
@Composable
fun RawLogTerminal(log: String, command: String?, running: Boolean) {
    val lines = remember(log) { log.removeSuffix("\n").lines() }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var autoScroll by remember { mutableStateOf(true) }
    var copied by remember { mutableStateOf(false) }
    val visible = remember(lines, query) {
        lines.withIndex().filter { query.isBlank() || it.value.contains(query, ignoreCase = true) }
    }
    // Respect the system animator scale for the blinking cursor.
    val context = LocalContext.current
    val animatorScale = remember {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        )
    }
    val listState = rememberLazyListState()
    // The log owns every drag that starts on it: the list scrolls
    // itself first (this connection returns Zero mid-list), and
    // leftover drag/fling delta at the edges is eaten here so it
    // can never chain into the page scroller behind the terminal.
    // Signs: positive y is toward the end (finger up) — round 2
    // had them inverted. Round 3's Main-pass detector was starved
    // by the list's own detector and round 4's Initial-pass layer
    // could starve the list itself, so neither stays.
    val logNestedBlocker = remember(listState) {
        object : NestedScrollConnection {
            private fun blockedByEdge(deltaY: Float): Boolean =
                (deltaY > 0f && !listState.canScrollForward) ||
                    (deltaY < 0f && !listState.canScrollBackward)

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (blockedByEdge(available.y)) available else Offset.Zero

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = if (blockedByEdge(available.y)) available else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity =
                if (blockedByEdge(available.y)) available else Velocity.Zero

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                if (blockedByEdge(available.y)) available else Velocity.Zero
        }
    }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(visible.size, autoScroll) {
        // Follow the tail only while already at the bottom (real
        // terminal semantics): once the user scrolls up to read,
        // new lines must never yank the log back down. This guard
        // alone makes auto-scroll unable to fight a manual drag,
        // in every state (streaming or finished).
        if (autoScroll && visible.isNotEmpty() && !listState.canScrollForward) {
            listState.animateScrollToItem(visible.lastIndex)
        }
    }
    // A manual drag takes over from auto-scroll: while running,
    // streaming lines would otherwise snap the log back to the
    // bottom under the user's finger.
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) autoScroll = false
        }
    }
    // Backup yield, direction-based: if the visible window moves
    // away from the end while a scroll is in progress, the user
    // is reading back — stop following the tail. Programmatic
    // auto-scroll only ever moves toward the end, so it cannot
    // trigger this.
    LaunchedEffect(listState) {
        var lastIndex = -1
        snapshotFlow { listState.isScrollInProgress to listState.firstVisibleItemIndex }
            .collect { (inProgress, index) ->
                if (inProgress && lastIndex >= 0 && index < lastIndex) autoScroll = false
                lastIndex = index
            }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(MrmShapes.Card).background(TermBg)
                .border(1.dp, MrmColors.Border, MrmShapes.Card)
        ) {
            // Header: the real command and the live badge (no window chrome).
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier.fillMaxWidth().background(MrmColors.Surface)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        command ?: "log", color = MrmColors.SecondaryText,
                        fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                    )
                    Row(
                        Modifier.clip(MrmShapes.Chip)
                            .background(if (running) MrmColors.PrimaryContainer else MrmColors.ElevatedSurface)
                            .border(1.dp, if (running) MrmColors.Primary else MrmColors.BorderSoft, MrmShapes.Chip)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                            .semantics { contentDescription = if (running) "لاگ زنده است" else "لاگ تمام شده است" },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            Modifier.size(7.dp).clip(CircleShape)
                                .background(if (running) MrmColors.Primary else MrmColors.QuietText)
                        )
                        Text(
                            if (running) "زنده" else "تمام شد",
                            color = if (running) MrmColors.Primary else MrmColors.QuietText,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (searchOpen) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("جستجو در لاگ…", fontSize = 12.sp) },
                        singleLine = true, modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp)
                    )
                    Text(
                        PersianFormat.digits(visible.size) + " خط",
                        color = MrmColors.QuietText, fontSize = 12.sp
                    )
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                if (visible.isEmpty()) {
                    Text(
                        "خطی با این جستجو پیدا نشد.",
                        color = MrmColors.QuietText, fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                    // The nested-scroll blocker sits on this
                    // ancestor box (not on the list itself) so the
                    // list's scrollable definitely dispatches
                    // through it: mid-list it consumes nothing and
                    // the list scrolls freely; at the edges it eats
                    // the leftover drag/fling so the page behind
                    // the terminal never takes over.
                    Box(Modifier.nestedScroll(logNestedBlocker)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth()
                            .height(300.dp).padding(vertical = 6.dp)
                    ) {
                        items(visible, key = { it.index }) { (index, line) ->
                            val important = isImportantLine(line)
                            val failed = isErrorLine(line)
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(
                                        when {
                                            failed -> MrmColors.ErrorContainer
                                            important -> MrmColors.PrimaryContainer
                                            else -> Color.Transparent
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    (index + 1).toString(),
                                    color = MrmColors.QuietText, fontSize = 12.sp,
                                    lineHeight = 17.sp, fontFamily = FontFamily.Monospace,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(34.dp)
                                )
                                Text(
                                    colorizeLogLine(line, query),
                                    fontSize = 12.sp, lineHeight = 17.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (running) item(key = "cursor") {
                            val transition = rememberInfiniteTransition(label = "logCursor")
                            val blink by transition.animateFloat(
                                initialValue = 1f,
                                targetValue = if (animatorScale > 0f) 0.15f else 1f,
                                animationSpec = infiniteRepeatable(
                                    tween(550), RepeatMode.Reverse
                                ), label = "logCursorBlink"
                            )
                            Box(
                                Modifier.padding(start = 52.dp, top = 4.dp, bottom = 4.dp)
                                    .size(width = 9.dp, height = 16.dp)
                                    .alpha(blink).background(MrmColors.Primary)
                            )
                        }
                    }
                    }
                }
            }
            // Footer: auto-scroll switch + jump to end.
            Row(
                Modifier.fillMaxWidth().background(MrmColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("اسکرول خودکار", color = MrmColors.SecondaryText, fontSize = 12.sp)
                Switch(
                    checked = autoScroll, onCheckedChange = { autoScroll = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MrmColors.OnPrimary,
                        checkedTrackColor = MrmColors.Primary
                    ),
                    // A touch smaller than the stock switch; the
                    // layout box (and its touch area) stays full-size.
                    modifier = Modifier.graphicsLayer(scaleX = 0.75f, scaleY = 0.75f)
                        .semantics { contentDescription = "اسکرول خودکار لاگ" }
                )
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        autoScroll = true
                        scope.launch {
                            if (visible.isNotEmpty()) listState.animateScrollToItem(visible.lastIndex)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MrmColors.Primary, contentColor = MrmColors.OnPrimary
                    ),
                    modifier = Modifier.heightIn(min = 40.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("پرش به آخر", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(log))
                    copied = true
                    scope.launch {
                        delay(2_000)
                        copied = false
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Icon(
                    if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                    null, Modifier.size(17.dp),
                    tint = if (copied) MrmColors.Primary else MrmColors.SecondaryText
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (copied) "کپی شد" else "کپی لاگ",
                    color = MrmColors.SecondaryText, fontSize = 12.sp
                )
            }
            OutlinedButton(
                onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Icon(
                    if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                    null, Modifier.size(17.dp), tint = MrmColors.SecondaryText
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (searchOpen) "بستن جستجو" else "جستجو",
                    color = MrmColors.SecondaryText, fontSize = 12.sp
                )
            }
            Box(
                Modifier.clip(MrmShapes.Chip).border(1.dp, MrmColors.BorderSoft, MrmShapes.Chip)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    PersianFormat.digits(lines.size) + " خط",
                    color = MrmColors.QuietText, fontSize = 12.sp
                )
            }
        }
    }
}

private fun isImportantLine(line: String): Boolean =
    line.startsWith("Get:") || line.startsWith("Fetched") ||
        line.contains("Reading package lists") && line.contains("Done")

private fun isErrorLine(line: String): Boolean =
    line.startsWith("Err:") || line.startsWith("E:") ||
        line.contains("Failed to fetch") || line.contains("error", ignoreCase = true)

private val hitPattern = Regex("""^(Hit|Ign):\d+""")
private val getPattern = Regex("""^Get:\d+""")
private val fetchedPattern = Regex("""^Fetched""")
private val mrmPattern = Regex("""\[mrm\]""")
private val sizePattern = Regex("""\[\d+(?:\.\d+)?\s*[kMG]B\]|\d+(?:\.\d+)?\s*[kMG]B(?:/s)?""")
private val suitePattern = Regex("""\b[\w]+-(?:security|updates|backports)\b|\b(?:noble|jammy|focal|bookworm|bullseye)\b""")
private val donePattern = Regex("""\bDone\b""")
private val errorPattern = Regex("""^(Err:\d+|E:)|Failed to fetch""")

/** Syntax colours over the untouched line text. */
private fun colorizeLogLine(line: String, query: String): AnnotatedString =
    buildAnnotatedString {
        append(line)
        addStyle(SpanStyle(color = TermText), 0, line.length)
        fun paint(pattern: Regex, color: Color, bold: Boolean = false) {
            pattern.findAll(line).forEach { match ->
                addStyle(
                    SpanStyle(
                        color = color,
                        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
                    ),
                    match.range.first, match.range.last + 1
                )
            }
        }
        paint(suitePattern, MrmColors.Warning)
        paint(sizePattern, MrmColors.Warning)
        paint(hitPattern, HitMint, bold = true)
        paint(getPattern, MrmColors.Primary, bold = true)
        paint(fetchedPattern, MrmColors.Primary, bold = true)
        paint(mrmPattern, MrmColors.Primary, bold = true)
        paint(donePattern, HitMint, bold = true)
        paint(errorPattern, MrmColors.Error, bold = true)
        if (query.isNotBlank()) {
            var from = 0
            while (true) {
                val at = line.indexOf(query, from, ignoreCase = true)
                if (at < 0) break
                addStyle(
                    SpanStyle(background = MrmAppColors.TerminalHighlight, color = MrmAppColors.TextStrong),
                    at, at + query.length
                )
                from = at + query.length
            }
        }
    }
