package com.dima.nettools.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dima.nettools.core.Tool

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

/**
 * The tool's icon, plain and muted, centered in a [size] box so rows line up. Decorative: the tool
 * name is always shown next to it.
 */
@Composable
fun ToolIcon(tool: Tool?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (tool != null) {
            Icon(
                tool.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.6f),
            )
        }
    }
}
