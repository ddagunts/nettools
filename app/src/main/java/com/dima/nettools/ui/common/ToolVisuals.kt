package com.dima.nettools.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NetworkPing
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dima.nettools.core.Tool
import com.dima.nettools.ui.theme.status

/** Tools are grouped by what they do; each group has one theme-aware color. */
enum class ToolCategory { Probe, Resolve, Inspect }

val Tool.icon: ImageVector
    get() = when (this) {
        Tool.Ping -> Icons.Outlined.NetworkPing
        Tool.Traceroute -> Icons.Outlined.Route
        Tool.Port -> Icons.Outlined.SettingsEthernet
        Tool.Dns -> Icons.Outlined.Dns
        Tool.Whois -> Icons.Outlined.TravelExplore
        Tool.Http -> Icons.Outlined.Language
        Tool.MyIp -> Icons.Outlined.Public
        Tool.NetInfo -> Icons.Outlined.Lan
    }

val Tool.category: ToolCategory
    get() = when (this) {
        Tool.Ping, Tool.Traceroute, Tool.Port -> ToolCategory.Probe
        Tool.Dns, Tool.Whois -> ToolCategory.Resolve
        Tool.Http, Tool.MyIp, Tool.NetInfo -> ToolCategory.Inspect
    }

/** Foreground and container colors; the foreground meets 4.5:1 on its container in both themes. */
@Composable
fun ToolCategory.colors(): Pair<Color, Color> = when (this) {
    ToolCategory.Probe -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
    ToolCategory.Resolve -> MaterialTheme.status.success to MaterialTheme.status.successContainer
    ToolCategory.Inspect -> MaterialTheme.status.warning to MaterialTheme.status.warningContainer
}

/** The tool's icon on its category tint. Decorative: the tool name is always shown next to it. */
@Composable
fun ToolIcon(tool: Tool?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val (fg, bg) = (tool?.category ?: ToolCategory.Probe).colors()
    Box(
        modifier = modifier
            .size(size)
            .background(bg, RoundedCornerShape(size / 4)),
        contentAlignment = Alignment.Center,
    ) {
        if (tool != null) Icon(tool.icon, contentDescription = null, tint = fg, modifier = Modifier.size(size * 0.55f))
    }
}
