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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.core.ToolViewModel
import kotlinx.coroutines.launch

/**
 * Shared layout for every tool: inputs, Run/Stop, then the output — all in ONE scrolling list, so
 * the Run button is always reachable (small screens, keyboard open) and the output can be long.
 */
@Composable
fun ToolScaffold(
    vm: ToolViewModel,
    onBack: () -> Unit,
    canRun: Boolean,
    options: @Composable ColumnScope.() -> Unit,
) {
    val lines by vm.lines.collectAsStateWithLifecycle()
    val running by vm.running.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    // Follow new output while the user is at the bottom; leave them alone if they scrolled up.
    LaunchedEffect(lines.size) {
        if (lines.isEmpty()) return@LaunchedEffect
        val info = listState.layoutInfo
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
                        Text(vm.tool.title, style = MaterialTheme.typography.titleLarge)
                        StatusChip(isRunning = running, hasOutput = lines.isNotEmpty(), modifier = Modifier.padding(start = 10.dp))
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.saveAsFavorite() }, enabled = canRun) {
                        Icon(Icons.Outlined.StarOutline, contentDescription = "Save to favorites")
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                clipboard.copyText("${vm.tool.title} output", outputText())
                                if (needsCopyConfirmation) snackbar.showSnackbar("Output copied")
                            }
                        },
                        enabled = lines.isNotEmpty(),
                    ) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy output") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Share output") },
                                enabled = lines.isNotEmpty(),
                                onClick = {
                                    menuOpen = false
                                    context.shareText("${vm.tool.title} output", outputText())
                                },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text("Clear output") },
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
            item(key = "options") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        options()
                        RunButton(isRunning = running, enabled = canRun, onRun = run, onStop = vm::stop)
                    }
                }
            }
            stickyHeader(key = "output-header") {
                OutputHeader(lineCount = lines.size)
            }
            if (lines.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Output will appear here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                    )
                }
            } else {
                itemsIndexed(lines, key = { i, _ -> i }, contentType = { _, _ -> "line" }) { _, line ->
                    OutputRow(line)
                }
            }
        }
    }
}

@Composable
private fun OutputHeader(lineCount: Int) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp, start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "OUTPUT",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (lineCount > 0) {
                    Text(
                        "  ·  $lineCount line${if (lineCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun RunButton(isRunning: Boolean, enabled: Boolean, onRun: () -> Unit, onStop: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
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
            shape = shape,
        ) {
            Icon(Icons.Default.Stop, contentDescription = null)
            Text("  Stop", fontWeight = FontWeight.SemiBold)
        }
    } else {
        Button(onClick = onRun, enabled = enabled, modifier = modifier, shape = shape) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Text("  Run", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StatusChip(isRunning: Boolean, hasOutput: Boolean, modifier: Modifier = Modifier) {
    val (color, label) = when {
        isRunning -> MaterialTheme.colorScheme.primary to "running"
        hasOutput -> MaterialTheme.colorScheme.secondary to "done"
        else -> MaterialTheme.colorScheme.onSurfaceVariant to "idle"
    }
    Surface(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Dot(color = color, pulsing = isRunning)
            Text(label, modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = color)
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
