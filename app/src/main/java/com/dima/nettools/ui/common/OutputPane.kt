package com.dima.nettools.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dima.nettools.core.result.LineEvent

@Composable
fun OutputPane(
    lines: List<LineEvent>,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            val atBottom = last == null || last.index >= info.totalItemsCount - 3
            if (atBottom) listState.scrollToItem(lines.lastIndex)
        }
    }

    Surface(
        modifier = modifier.clip(RoundedCornerShape(12.dp)),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutputHeader(lines.size)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (lines.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "output will appear here",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 6.dp),
                ) {
                    items(lines) { line -> OutputRow(line) }
                }
            }
        }
    }
}

@Composable
private fun OutputHeader(lineCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "OUTPUT",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (lineCount == 0) "" else "  ·  $lineCount line${if (lineCount == 1) "" else "s"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OutputRow(line: LineEvent) {
    val gutter = gutterColor(line)
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(gutter),
        )
        Text(
            text = line.text.ifEmpty { " " },
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = contentColor(line),
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 1.dp, bottom = 1.dp),
        )
    }
}

@Composable
private fun gutterColor(line: LineEvent): Color = when (line) {
    is LineEvent.Info -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    is LineEvent.Warn -> MaterialTheme.colorScheme.tertiary
    is LineEvent.Err -> MaterialTheme.colorScheme.error
    is LineEvent.Done -> MaterialTheme.colorScheme.secondary
    is LineEvent.Output -> Color.Transparent
}

@Composable
private fun contentColor(line: LineEvent): Color = when (line) {
    is LineEvent.Info -> MaterialTheme.colorScheme.onSurfaceVariant
    is LineEvent.Warn -> MaterialTheme.colorScheme.tertiary
    is LineEvent.Err -> MaterialTheme.colorScheme.error
    is LineEvent.Done -> MaterialTheme.colorScheme.secondary
    is LineEvent.Output -> MaterialTheme.colorScheme.onSurface
}
