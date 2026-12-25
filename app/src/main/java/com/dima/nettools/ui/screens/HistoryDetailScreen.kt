package com.dima.nettools.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.AppContainer
import com.dima.nettools.R
import com.dima.nettools.core.Tool
import com.dima.nettools.core.net.NetTarget
import com.dima.nettools.history.HistoryEntity
import com.dima.nettools.ui.common.AddressActionsSheet
import com.dima.nettools.ui.common.InstantSnackbarHost
import com.dima.nettools.ui.common.NtCard
import com.dima.nettools.ui.common.ToolIcon
import com.dima.nettools.ui.common.copyText
import com.dima.nettools.ui.common.needsCopyConfirmation
import com.dima.nettools.ui.common.outputText
import com.dima.nettools.ui.common.shareText
import com.dima.nettools.ui.theme.OutputTextStyle
import kotlinx.coroutines.launch
import java.time.Instant

@Composable
fun HistoryDetailScreen(id: Long, onBack: () -> Unit, onRunAgain: (tool: Tool, historyId: Long, autorun: Boolean) -> Unit) {
    val repo = AppContainer.historyRepository
    val entry by remember(id) { repo.observe(id) }.collectAsStateWithLifecycle(initialValue = null)
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val formatter = rememberTimestampFormatter()
    // Keep the last non-null entry on screen while a delete's undo snackbar is showing.
    var lastKnown by remember(id) { mutableStateOf<HistoryEntity?>(null) }
    var deletingHere by remember { mutableStateOf(false) }
    LaunchedEffect(entry) { if (entry != null) lastKnown = entry }
    val shown = entry ?: lastKnown
    val tool = shown?.let { Tool.fromKey(it.tool) }
    val lines = remember(shown?.output) { shown?.output?.lines().orEmpty() }
    val copied = stringResource(R.string.msg_copied)
    var target by remember { mutableStateOf<NetTarget?>(null) }
    val onTarget = remember { { t: NetTarget -> target = t } }
    val linkColor = MaterialTheme.colorScheme.primary

    // Deleted from another screen: leave. A delete from this screen stays for its undo snackbar.
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(entry) {
        if (entry != null) seen = true else if (seen && !deletingHere) onBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { InstantSnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(shown?.target.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val e = entry ?: return@IconButton
                            scope.launch {
                                clipboard.copyText(e.summary, e.output)
                                if (needsCopyConfirmation) snackbar.showSnackbar(copied)
                            }
                        },
                        enabled = entry != null,
                    ) { Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy_output)) }
                    IconButton(
                        onClick = { entry?.let { context.shareText(it.summary, it.output) } },
                        enabled = entry != null,
                    ) { Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share_output)) }
                    IconButton(
                        onClick = {
                            val e = entry ?: return@IconButton
                            scope.launch {
                                val deleted = repo.get(id) ?: return@launch
                                deletingHere = true
                                repo.delete(id)
                                val result = snackbar.showSnackbar(
                                    resources.getString(R.string.history_deleted, e.target),
                                    actionLabel = resources.getString(R.string.action_undo),
                                    withDismissAction = true,
                                    duration = SnackbarDuration.Long,
                                )
                                if (result == SnackbarResult.ActionPerformed) repo.restore(deleted)
                                deletingHere = false
                            }
                        },
                        enabled = entry != null,
                    ) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val e = shown ?: return@Scaffold
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        ) {
            item(key = "meta") {
                NtCard(modifier = Modifier.padding(bottom = 12.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ToolIcon(tool)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(tool?.let { stringResource(it.title) } ?: e.tool, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    formatter.format(Instant.ofEpochMilli(e.startedAt)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            e.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        if (tool != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                                Button(onClick = { onRunAgain(tool, id, true) }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_run_again))
                                }
                                OutlinedButton(onClick = { onRunAgain(tool, id, false) }) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_edit_inputs))
                                }
                            }
                        }
                    }
                }
            }
            // Lazy, one item per line: saved output can be thousands of lines.
            item(key = "top") {
                Spacer(Modifier.fillMaxWidth().height(12.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)))
            }
            items(lines.size, contentType = { "line" }) { i ->
                val text = remember(lines[i], linkColor) {
                    outputText(lines[i].ifEmpty { " " }, query = "", highlight = Color.Unspecified, linkColor = linkColor, onTarget = onTarget)
                }
                SelectionContainer {
                    Text(
                        text,
                        style = OutputTextStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp),
                    )
                }
            }
            item(key = "bottom") {
                Spacer(Modifier.fillMaxWidth().height(12.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)))
            }
        }
        target?.let { t ->
            AddressActionsSheet(
                target = t,
                onDismiss = { target = null },
                onCopied = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
            )
        }
    }
}
