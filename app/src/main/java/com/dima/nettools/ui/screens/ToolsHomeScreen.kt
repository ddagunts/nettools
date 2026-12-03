package com.dima.nettools.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.AppContainer
import com.dima.nettools.R
import com.dima.nettools.core.Tool
import com.dima.nettools.history.HistoryListItem
import com.dima.nettools.ui.common.NtCard
import com.dima.nettools.ui.common.SectionLabel
import com.dima.nettools.ui.common.ToolIcon

@Composable
fun ToolsHomeScreen(onPick: (Tool) -> Unit, onOpenRecent: (Tool, historyId: Long) -> Unit) {
    val recentFlow = remember { AppContainer.historyRepository.observeList(limit = 3) }
    val recent by recentFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(Tool.entries, key = { it.key }) { tool ->
                ToolCard(tool, onPick = { onPick(tool) })
            }
            val runs = recent.mapNotNull { item -> Tool.fromKey(item.tool)?.let { it to item } }
            if (runs.isNotEmpty()) {
                item(key = "recent-title", span = { GridItemSpan(maxLineSpan) }) {
                    SectionLabel(stringResource(R.string.recent_targets), modifier = Modifier.padding(top = 12.dp, start = 4.dp))
                }
                item(key = "recent", span = { GridItemSpan(maxLineSpan) }) {
                    NtCard {
                        runs.forEachIndexed { i, (tool, item) ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            RecentRow(tool, item, onClick = { onOpenRecent(tool, item.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolCard(tool: Tool, onPick: () -> Unit) {
    NtCard(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 112.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ToolIcon(tool, size = 36.dp)
            Text(
                stringResource(tool.title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
            Text(
                stringResource(tool.description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentRow(tool: Tool, item: HistoryListItem, onClick: () -> Unit) {
    Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolIcon(tool, size = 32.dp)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(item.target, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(tool.title),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
}
