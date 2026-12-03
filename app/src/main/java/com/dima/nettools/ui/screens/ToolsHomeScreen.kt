package com.dima.nettools.ui.screens

import com.dima.nettools.core.Tool

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NetworkPing
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private enum class Category(val tint: Color) {
    Probe(Color(0xFF38BDF8)),
    Resolve(Color(0xFF5EEAD4)),
    Inspect(Color(0xFFFBBF24)),
}

private data class ToolEntry(
    val tool: Tool,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val category: Category,
)

private val tools = listOf(
    ToolEntry(Tool.Ping, "Ping", "ICMP echo, RTT and loss", Icons.Outlined.NetworkPing, Category.Probe),
    ToolEntry(Tool.Traceroute, "Traceroute", "Hop-by-hop path probe", Icons.Outlined.Route, Category.Probe),
    ToolEntry(Tool.Port, "Port check", "TCP connect, open/closed/filtered", Icons.Outlined.SettingsEthernet, Category.Probe),
    ToolEntry(Tool.Dns, "DNS", "A / AAAA / MX / TXT / …", Icons.Outlined.Dns, Category.Resolve),
    ToolEntry(Tool.Whois, "Whois", "Domain, IP and ASN lookups", Icons.Outlined.TravelExplore, Category.Resolve),
    ToolEntry(Tool.Http, "HTTP", "Request, timing and TLS", Icons.Outlined.Language, Category.Inspect),
    ToolEntry(Tool.MyIp, "My IP", "Public IPv4 and IPv6", Icons.Outlined.Public, Category.Inspect),
    ToolEntry(Tool.NetInfo, "Network info", "Interfaces, routes, DNS", Icons.Outlined.Lan, Category.Inspect),
)

@Composable
fun ToolsHomeScreen(onPick: (Tool) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("NetTools", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Sysadmin pocket toolkit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(tools, key = { it.tool.key }) { tool ->
                ToolCard(tool, onPick = { onPick(tool.tool) })
            }
        }
    }
}

@Composable
private fun ToolCard(tool: ToolEntry, onPick: () -> Unit) {
    Card(
        onClick = onPick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(tool.category.tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        tool.icon,
                        contentDescription = null,
                        tint = tool.category.tint,
                    )
                }
            }
            Text(tool.label, style = MaterialTheme.typography.titleMedium)
            Text(
                tool.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
