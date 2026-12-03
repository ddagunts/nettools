package com.dima.nettools.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dima.nettools.AppContainer
import com.dima.nettools.R
import com.dima.nettools.core.Tool
import com.dima.nettools.history.FavoriteEntity
import com.dima.nettools.ui.common.NtCard
import com.dima.nettools.ui.common.ToolIcon
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(onOpen: (tool: Tool, favoriteId: Long, autorun: Boolean) -> Unit) {
    val repo = AppContainer.favoritesRepository
    val flow = remember { repo.observeAll() }
    val items by flow.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    val delete: (FavoriteEntity) -> Unit = { fav ->
        scope.launch {
            repo.delete(fav.id)
            val result = snackbar.showSnackbar(
                resources.getString(R.string.favorite_removed, fav.label),
                actionLabel = resources.getString(R.string.action_undo),
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) repo.restore(fav)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_favorites)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val list = items
        when {
            list == null -> Unit
            list.isEmpty() -> EmptyState(
                icon = Icons.Outlined.StarOutline,
                title = stringResource(R.string.favorites_empty_title),
                subtitle = stringResource(R.string.favorites_empty_body),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(list, key = { it.id }) { fav ->
                    val tool = Tool.fromKey(fav.tool)
                    SwipeToDelete(onDelete = { delete(fav) }, modifier = Modifier.animateItem()) {
                        FavoriteCard(
                            fav = fav,
                            tool = tool,
                            onOpen = { tool?.let { onOpen(it, fav.id, false) } },
                            onRun = { tool?.let { onOpen(it, fav.id, true) } },
                            onDelete = { delete(fav) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteCard(fav: FavoriteEntity, tool: Tool?, onOpen: () -> Unit, onRun: () -> Unit, onDelete: () -> Unit) {
    val deleteLabel = stringResource(R.string.action_delete)
    NtCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().semantics { customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true }) },
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolIcon(tool)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(fav.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    tool?.let { stringResource(it.title) } ?: fav.tool,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(onClick = onRun, enabled = tool != null) {
                Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.favorite_run, fav.label))
            }
        }
    }
}
