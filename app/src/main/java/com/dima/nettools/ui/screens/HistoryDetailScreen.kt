package com.dima.nettools.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.AppContainer
import com.dima.nettools.core.Tool
import com.dima.nettools.ui.common.copyText
import com.dima.nettools.ui.common.needsCopyConfirmation
import com.dima.nettools.ui.common.shareText
import kotlinx.coroutines.launch
import java.time.Instant

@Composable
fun HistoryDetailScreen(id: Long, onBack: () -> Unit, onRunAgain: (tool: Tool, historyId: Long, autorun: Boolean) -> Unit) {
    val repo = AppContainer.historyRepository
    val entry by remember(id) { repo.observe(id) }.collectAsStateWithLifecycle(initialValue = null)
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val formatter = rememberTimestampFormatter()
    val tool = entry?.let { Tool.fromKey(it.tool) }
    val lines = remember(entry?.output) { entry?.output?.lines().orEmpty() }

    // Deleted from another screen (or here): leave.
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(entry) {
        if (entry != null) seen = true else if (seen) onBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        entry?.let { "${tool?.title ?: it.tool} · ${it.target}" } ?: "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val e = entry ?: return@IconButton
                            scope.launch {
                                clipboard.copyText("NetTools output", e.output)
                                if (needsCopyConfirmation) snackbar.showSnackbar("Output copied")
                            }
                        },
                        enabled = entry != null,
                    ) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy output") }
                    IconButton(
                        onClick = { entry?.let { context.shareText("${it.summary} — NetTools", it.output) } },
                        enabled = entry != null,
                    ) { Icon(Icons.Default.Share, contentDescription = "Share output") }
                    IconButton(
                        onClick = { scope.launch { repo.delete(id) } },
                        enabled = entry != null,
                    ) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val e = entry ?: return@Scaffold
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item(key = "meta") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(e.summary, style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Monospace)
                    Text(
                        formatter.format(Instant.ofEpochMilli(e.startedAt)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (tool != null) {
                            Button(onClick = { onRunAgain(tool, id, true) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Text("  Run again")
                            }
                            OutlinedButton(onClick = { onRunAgain(tool, id, false) }) { Text("Edit inputs") }
                        }
                    }
                }
            }
            items(lines.size, contentType = { "line" }) { i ->
                Text(
                    lines[i].ifEmpty { " " },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}
