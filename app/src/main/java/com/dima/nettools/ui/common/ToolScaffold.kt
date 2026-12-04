package com.dima.nettools.ui.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.R
import com.dima.nettools.core.ToolViewModel
import com.dima.nettools.ui.theme.status
import kotlinx.coroutines.launch

/**
 * Shared layout for every tool, as ONE scrolling list so Run is always reachable (small screens,
 * keyboard open) and the output can be long:
 *
 *   [ inputs card: main inputs · Run/Stop · Options (small row, folded, summarized) ]
 *   [ recent targets ]
 *   [ summary strip: headline numbers ]
 *   [ OUTPUT header (sticky): line count · find ]
 *   [ output lines … ]
 */
@Composable
fun ToolScaffold(
    vm: ToolViewModel,
    onBack: () -> Unit,
    canRun: Boolean,
    optionsSummary: String? = null,
    options: (@Composable ColumnScope.() -> Unit)? = null,
    inputs: @Composable ColumnScope.() -> Unit,
) {
    val lines by vm.lines.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val recent by vm.recentTargets.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var menuOpen by remember { mutableStateOf(false) }
    var wrap by rememberSaveable { mutableStateOf(true) }
    var findOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var matchIndex by remember { mutableIntStateOf(0) }

    val title = stringResource(vm.tool.title)
    val shareSubject = stringResource(R.string.share_subject, title)
    val copiedMessage = stringResource(R.string.msg_copied)

    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(resources.getString(it)) } }

    val matches by remember(lines, query) {
        derivedStateOf {
            if (query.isBlank()) emptyList()
            else lines.indices.filter { lines[it].text.contains(query, ignoreCase = true) }
        }
    }
    // Index of the first output line inside the LazyColumn: everything above it is fixed chrome.
    val firstLineItem = 1 + (if (recent.isNotEmpty() && vm.primaryInput != null) 1 else 0) + (if (summary.isNotEmpty()) 1 else 0) + 1
    LaunchedEffect(matches, matchIndex) {
        val line = matches.getOrNull(matchIndex) ?: return@LaunchedEffect
        listState.animateScrollToItem(firstLineItem + line, scrollOffset = -120)
    }

    // Follow new output while the user is at the bottom; leave them alone if they scrolled up or are searching.
    LaunchedEffect(lines.size) {
        if (lines.isEmpty() || findOpen) return@LaunchedEffect
        val info = listState.layoutInfo
        if (info.totalItemsCount == 0) return@LaunchedEffect // not laid out yet
        val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (lastVisible >= info.totalItemsCount - 3) listState.scrollToItem(info.totalItemsCount - 1)
    }

    val outputText = { lines.joinToString("\n") { it.text } }
    val run = {
        focus.clearFocus()
        keyboard?.hide()
        vm.start()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        StatusChip(isRunning = running, hasOutput = lines.isNotEmpty(), modifier = Modifier.padding(start = 10.dp))
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { vm.saveAsFavorite() }, enabled = canRun) {
                        Icon(Icons.Outlined.StarOutline, contentDescription = stringResource(R.string.action_save_favorite))
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                clipboard.copyText(shareSubject, outputText())
                                if (needsCopyConfirmation) snackbar.showSnackbar(copiedMessage)
                            }
                        },
                        enabled = lines.isNotEmpty(),
                    ) { Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy_output)) }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_find)) },
                                enabled = lines.isNotEmpty(),
                                onClick = {
                                    menuOpen = false
                                    findOpen = true
                                },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_wrap)) },
                                onClick = { wrap = !wrap },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.WrapText, contentDescription = null) },
                                trailingIcon = { Checkbox(checked = wrap, onCheckedChange = null) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_share_output)) },
                                enabled = lines.isNotEmpty(),
                                onClick = {
                                    menuOpen = false
                                    context.shareText(shareSubject, outputText())
                                },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_clear_output)) },
                                enabled = lines.isNotEmpty() && !running,
                                onClick = {
                                    menuOpen = false
                                    vm.clear()
                                },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        ) {
            item(key = "inputs", contentType = "inputs") {
                NtCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            // The options row's own 48dp touch height stands in for bottom padding.
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (options != null) 4.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        inputs()
                        Column {
                            RunButton(isRunning = running, enabled = canRun, onRun = run, onStop = vm::stop)
                            if (options != null) OptionsSection(summary = optionsSummary.orEmpty(), content = options)
                        }
                    }
                }
            }
            val primary = vm.primaryInput
            if (primary != null && recent.isNotEmpty()) {
                item(key = "recent", contentType = "recent") {
                    RecentTargets(recent, onPick = { primary.value = it })
                }
            }
            if (summary.isNotEmpty()) {
                item(key = "summary", contentType = "summary") {
                    SummaryStrip(summary, modifier = Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            stickyHeader(key = "output-header", contentType = "header") {
                OutputHeader(
                    lineCount = lines.size,
                    findOpen = findOpen,
                    query = query,
                    onQuery = {
                        query = it
                        matchIndex = 0
                    },
                    matchCount = matches.size,
                    matchIndex = matchIndex,
                    onPrev = { if (matches.isNotEmpty()) matchIndex = (matchIndex - 1 + matches.size) % matches.size },
                    onNext = { if (matches.isNotEmpty()) matchIndex = (matchIndex + 1) % matches.size },
                    onClose = {
                        findOpen = false
                        query = ""
                    },
                )
            }
            if (lines.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.output_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp),
                        )
                    }
                }
            } else {
                val current = matches.getOrNull(matchIndex)
                itemsIndexed(lines, key = { i, _ -> i }, contentType = { _, _ -> "line" }) { i, line ->
                    OutputRow(line, wrap = wrap, query = if (findOpen) query else "", isCurrentMatch = i == current)
                }
            }
            item(key = "footer", contentType = "footer") { OutputFooter() }
        }
    }
}

@Composable
private fun RecentTargets(targets: List<String>, onPick: (String) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp),
    ) {
        Icon(
            Icons.Outlined.History,
            contentDescription = stringResource(R.string.recent_targets),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(start = 8.dp),
        ) {
            items(targets, key = { it }) { target ->
                SuggestionChip(
                    onClick = { onPick(target) },
                    label = { Text(target, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp)) },
                )
            }
        }
    }
}

@Composable
private fun OutputHeader(
    lineCount: Int,
    findOpen: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    matchCount: Int,
    matchIndex: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    Column(Modifier.background(MaterialTheme.colorScheme.background).padding(top = 12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                if (findOpen) {
                    FindBar(query, onQuery, matchCount, matchIndex, onPrev, onNext, onClose)
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(stringResource(R.string.output_title))
                        if (lineCount > 0) {
                            Text(
                                "  ·  " + pluralStringResource(R.plurals.output_lines, lineCount, lineCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun FindBar(
    query: String,
    onQuery: (String) -> Unit,
    matchCount: Int,
    matchIndex: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            if (query.isEmpty()) {
                Text(stringResource(R.string.find_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            Text(
                if (matchCount == 0) stringResource(R.string.find_none) else stringResource(R.string.find_count, matchIndex + 1, matchCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        IconButton(onClick = onPrev, enabled = matchCount > 0) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.action_previous_match))
        }
        IconButton(onClick = onNext, enabled = matchCount > 0) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.action_next_match))
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close_find))
        }
    }
}

@Composable
private fun RunButton(isRunning: Boolean, enabled: Boolean, onRun: () -> Unit, onStop: () -> Unit) {
    val modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
    if (isRunning) {
        Button(
            onClick = onStop,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(Icons.Default.Stop, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_stop), style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Button(onClick = onRun, enabled = enabled, modifier = modifier, shape = MaterialTheme.shapes.medium) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_run), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StatusChip(isRunning: Boolean, hasOutput: Boolean, modifier: Modifier = Modifier) {
    val (color, label) = when {
        isRunning -> MaterialTheme.colorScheme.primary to stringResource(R.string.status_running)
        hasOutput -> MaterialTheme.status.success to stringResource(R.string.status_done)
        else -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.status_idle)
    }
    Surface(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Dot(color = color, pulsing = isRunning)
            Text(
                label,
                modifier = Modifier.padding(start = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = color,
            )
        }
    }
}

@Composable
private fun Dot(color: Color, pulsing: Boolean) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val a by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(700), repeatMode = RepeatMode.Reverse),
            label = "pulseAlpha",
        )
        a
    } else 1f
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .alpha(alpha)
            .background(color),
    )
}
