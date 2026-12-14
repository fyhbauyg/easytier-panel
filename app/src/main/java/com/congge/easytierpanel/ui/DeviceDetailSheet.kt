package com.congge.easytierpanel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.congge.easytierpanel.data.AclSummary
import com.congge.easytierpanel.data.ByteSize
import com.congge.easytierpanel.data.NodeInfo
import com.congge.easytierpanel.data.NodeRow
import com.congge.easytierpanel.data.PeerInfo
import com.congge.easytierpanel.data.RouteInfo
import com.congge.easytierpanel.data.RouteKind
import com.congge.easytierpanel.ui.theme.PanelColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DetailTab(val label: String, val subtitle: String) {
    NODE("Node", "查看当前实例的运行身份、监听器和网络环境。"),
    PEER("Peer", "与本机保持连接的节点及节点级隧道统计。"),
    ROUTE("Route", "本机路由表、下一跳与路径延迟。"),
    PROXY("Proxy", "本机代理与连接器运行状态。"),
    ACL("ACL", "访问控制规则、连接跟踪与缓存概览。"),
}

/**
 * Pro-console-style bottom sheet. The local row exposes rich runtime details from this
 * phone's RPC portal. Remote rows are honest summaries: v2.6.4 CLI has no remote admin API.
 */
@Composable
fun DeviceDetailSheet(
    selected: NodeRow?,
    state: PanelUiState,
    onDismiss: () -> Unit,
    onRefreshMain: () -> Unit,
    onRefreshExtras: () -> Unit,
) {
    val row = selected ?: return
    var tabName by rememberSaveable(row.id, row.hostname) { mutableStateOf(DetailTab.NODE.name) }
    val tab = runCatching { DetailTab.valueOf(tabName) }.getOrDefault(DetailTab.NODE)
    LaunchedEffect(row.isLocal, row.id) {
        if (row.isLocal) onRefreshExtras()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 34.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.965f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = PanelColors.Background,
                border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.72f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "运行状态 · ${row.hostname ?: "未知设备"}",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                                color = PanelColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (row.isLocal) "本机实例 · 直接读取 easytier-cli" else "远程节点 · 本机可见摘要",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (row.isLocal) PanelColors.Accent else PanelColors.TextSecondary,
                            )
                        }
                        Surface(
                            onClick = onDismiss,
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = PanelColors.CardElevated,
                            border = BorderStroke(1.dp, PanelColors.Border),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "关闭设备详情",
                                    tint = PanelColors.TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                    ) {
                        DetailTab.entries.forEach { item ->
                            val active = item == tab
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { tabName = item.name }
                                    .padding(top = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) PanelColors.Accent else PanelColors.TextSecondary,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                Spacer(Modifier.height(9.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(if (active) PanelColors.Accent else Color.Transparent)
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(PanelColors.Border))

                    when (tab) {
                        DetailTab.NODE -> NodeTab(row, state, onRefreshMain)
                        DetailTab.PEER -> PeerTab(row, state, onRefreshMain)
                        DetailTab.ROUTE -> RouteTab(row, state, onRefreshMain)
                        DetailTab.PROXY -> ProxyTab(row, state, onRefreshExtras)
                        DetailTab.ACL -> AclTab(row, state, onRefreshExtras)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailIntro(text: String, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = PanelColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
private fun DetailRefreshAction(label: String = "刷新", loading: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = !loading,
        shape = RoundedCornerShape(10.dp),
        color = PanelColors.Accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.23f)),
        contentColor = PanelColors.Accent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(color = PanelColors.Accent, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            } else {
                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun InfoPills(items: List<String>, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            Surface(
                shape = RoundedCornerShape(50),
                color = PanelColors.CardElevated,
                border = BorderStroke(1.dp, PanelColors.Border),
            ) {
                Text(
                    text = item,
                    style = MaterialTheme.typography.labelMedium,
                    color = PanelColors.TextPrimary.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailFieldCard(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PanelColors.CardElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, PanelColors.Border),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = PanelColors.TextSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = value?.takeIf { it.isNotBlank() } ?: "—",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
                    fontSize = if (mono) 13.sp else 15.sp,
                    lineHeight = if (mono) 20.sp else 22.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = PanelColors.TextPrimary,
            )
        }
    }
}

@Composable
private fun NodeTab(row: NodeRow, state: PanelUiState, onRefresh: () -> Unit) {
    val node = state.node
    if (!row.isLocal || node == null) {
        RemoteNodeSummary(row, state)
        return
    }
    val trueFlags = node.featureFlags.filterValues { it }.keys.toList()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DetailIntro(DetailTab.NODE.subtitle) {
                DetailRefreshAction(loading = state.refreshing, onClick = onRefresh)
            }
        }
        item {
            InfoPills(
                listOf(
                    "监听地址 ${node.listeners.size}",
                    "公网地址 ${node.publicIps.size}",
                    "功能开启 ${trueFlags.size}/${node.featureFlags.size}",
                )
            )
        }
        item { DetailFieldCard("Hostname", node.hostname) }
        item { DetailFieldCard("Virtual IP", node.ipv4Cidr, mono = true) }
        item { DetailFieldCard("Peer ID", node.peerId, mono = true) }
        item { DetailFieldCard("Version", node.version, mono = true) }
        item { DetailFieldCard("Instance ID", node.instId, mono = true) }
        item { DetailFieldCard("Instance / Network", "实例  ${node.instanceName ?: "—"}\n网络  ${node.resolvedNetworkName}", mono = true) }
        item {
            DetailFieldCard(
                "NAT / STUN",
                buildString {
                    append("UDP NAT  ${node.udpNatLabel ?: "—"}\n")
                    append("TCP NAT  ${node.tcpNatLabel ?: "—"}")
                    if (node.minPort != null || node.maxPort != null) {
                        append("\n端口范围  ${node.minPort ?: "—"} – ${node.maxPort ?: "—"}")
                    }
                    if (!node.lastUpdateTime.isNullOrBlank()) {
                        append("\nSTUN 更新时间  ${formatStunTime(node.lastUpdateTime)}")
                    }
                },
                mono = true,
            )
        }
        item { DetailFieldCard("Public IP", node.publicIps.joinToString("\n"), mono = true) }
        item { DetailFieldCard("Listeners", node.listeners.joinToString(", "), mono = true) }
        item { DetailFieldCard("Proxy CIDRs", node.proxyCidrs.joinToString(", ").ifBlank { "—" }, mono = true) }
        item {
            DetailFieldCard(
                "Feature Flags · 已开启",
                trueFlags.joinToString("  ·  ").ifBlank { "—" },
                mono = true,
            )
        }
        item {
            Text(
                text = "以上直接来自本机 easytier-cli node info。私钥与配置中的解析令牌不会在此展示。",
                style = MaterialTheme.typography.bodySmall,
                color = PanelColors.TextMuted,
            )
        }
    }
}

private fun formatStunTime(raw: String?): String {
    val seconds = raw?.toLongOrNull() ?: return raw ?: "—"
    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(seconds * 1000L))
}

@Composable
private fun RemoteNodeSummary(row: NodeRow, state: PanelUiState) {
    val peer = state.peers.firstOrNull { it.id == row.id && row.id != null }
        ?: state.peers.firstOrNull { it.hostname == row.hostname && row.hostname != null }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DetailIntro("远程设备详情摘要。当前手机只能直连本机 RPC portal，无法读取该设备的完整运行状态。")
        }
        item {
            InfoPills(
                listOfNotNull(
                    row.routeLabel,
                    row.protocol,
                    row.latencyMs?.let(ByteSize::formatLatency),
                )
            )
        }
        item { DetailFieldCard("Hostname", row.hostname) }
        item { DetailFieldCard("Virtual IPv4", row.ipv4Cidr ?: "未分配（公共/中继节点）", mono = true) }
        item { DetailFieldCard("Peer ID", row.id, mono = true) }
        item { DetailFieldCard("Route", row.routeLabel) }
        item { DetailFieldCard("Tunnel Protocol", row.protocol, mono = true) }
        item { DetailFieldCard("Latency / Loss", "${ByteSize.formatLatency(row.latencyMs)}  ·  丢包 ${ByteSize.formatLossPercent(row.lossPercent)}") }
        item { DetailFieldCard("NAT Type", row.natType) }
        item { DetailFieldCard("Version", row.version, mono = true) }
        item {
            DetailFieldCard(
                "Peer Traffic",
                "当前上传  ${ByteSize.formatRate(row.uploadBytesPerSec)}\n当前下载  ${ByteSize.formatRate(row.downloadBytesPerSec)}\n累计发送  ${ByteSize.formatBytes(peer?.txBytes)}\n累计接收  ${ByteSize.formatBytes(peer?.rxBytes)}",
                mono = true,
            )
        }
        item {
            NoteCard("Peer / Proxy / ACL 等完整运行状态只能在该远程设备本机查询。此处不伪造远程数据，也不向远程节点发起控制。")
        }
    }
}

@Composable
private fun NoteCard(text: String) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = PanelColors.Accent.copy(alpha = 0.065f),
        border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, null, tint = PanelColors.Accent, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp), color = PanelColors.TextSecondary)
        }
    }
}

@Composable
private fun PeerTab(row: NodeRow, state: PanelUiState, onRefresh: () -> Unit) {
    if (!row.isLocal) {
        UnavailablePane("远程 Peer 运行详情不可用", "当前手机仅保存了该节点的节点级摘要，请切换到 Node 标签查看；完整连接列表需在目标设备上查询。")
        return
    }
    val remoteRows = state.rows.filter { !it.isLocal }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DetailIntro(DetailTab.PEER.subtitle) {
                DetailRefreshAction(loading = state.refreshing, onClick = onRefresh)
            }
        }
        item { InfoPills(listOf("已连接节点 ${remoteRows.size}", "本机条目已排除")) }
        if (remoteRows.isEmpty()) {
            item { NoteCard("当前没有已连接的远端节点。") }
        } else {
            items(remoteRows, key = { it.id ?: it.hostname ?: it.ipv4Cidr ?: it.hashCode().toString() }) { peerRow ->
                val raw = state.peers.firstOrNull { it.id == peerRow.id && peerRow.id != null }
                    ?: state.peers.firstOrNull { it.hostname == peerRow.hostname && peerRow.hostname != null }
                PeerSummaryCard(peerRow, raw)
            }
        }
        item {
            NoteCard("v2.6.4 的 easytier-cli peer list 只返回节点级摘要（延迟、丢包、收发字节、协议、NAT）。Pro 控制台截图里的 noise 公钥、逐连接 conn_id/rx_packets 等字段不由该 CLI 暴露。")
        }
    }
}

@Composable
private fun PeerSummaryCard(row: NodeRow, raw: PeerInfo?) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = PanelColors.CardElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, PanelColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.hostname ?: "—",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        color = PanelColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Peer ID ${row.id ?: "—"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = PanelColors.TextMuted,
                    )
                }
                DetailBadge(row.routeLabel, when (row.route) {
                    RouteKind.DIRECT -> PanelColors.Upload
                    RouteKind.RELAY -> PanelColors.Warning
                    RouteKind.LOCAL -> PanelColors.Accent
                })
            }
            Spacer(Modifier.height(11.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(PanelColors.Border))
            Spacer(Modifier.height(11.dp))
            DetailKeyValue("虚拟 IPv4", row.ipv4Cidr ?: "—", mono = true)
            DetailKeyValue("隧道协议", row.protocol ?: "—", mono = true)
            DetailKeyValue("NAT 类型", row.natType ?: "—")
            DetailKeyValue("延迟 / 丢包", "${ByteSize.formatLatency(row.latencyMs)}  ·  ${ByteSize.formatLossPercent(row.lossPercent)}")
            DetailKeyValue("累计上传 (tx)", ByteSize.formatBytes(raw?.txBytes))
            DetailKeyValue("累计下载 (rx)", ByteSize.formatBytes(raw?.rxBytes))
            DetailKeyValue("实时上传", ByteSize.formatRate(row.uploadBytesPerSec), PanelColors.Upload)
            DetailKeyValue("实时下载", ByteSize.formatRate(row.downloadBytesPerSec), PanelColors.Download)
            DetailKeyValue("版本", raw?.version ?: row.version ?: "—", mono = true)
        }
    }
}

@Composable
private fun DetailBadge(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.20f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DetailKeyValue(label: String, value: String, color: Color = PanelColors.TextPrimary, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = PanelColors.TextSecondary,
            modifier = Modifier.width(112.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
                fontSize = 12.sp,
                fontWeight = if (color != PanelColors.TextPrimary) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = color,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RouteTab(row: NodeRow, state: PanelUiState, onRefresh: () -> Unit) {
    val routes = if (row.isLocal) state.routes else state.routes.filter {
        (it.hostname != null && it.hostname == row.hostname) ||
            (it.ipv4 != null && row.ipv4Cidr != null && (it.ipv4 == row.ipv4Cidr || it.ipv4.substringBefore('/') == row.ipv4Cidr.substringBefore('/')))
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DetailIntro(if (row.isLocal) DetailTab.ROUTE.subtitle else "该远程节点在本机路由表中的条目。") {
                if (row.isLocal) DetailRefreshAction(loading = state.refreshing, onClick = onRefresh)
            }
        }
        if (row.isLocal) {
            item {
                InfoPills(
                    listOf(
                        "路由 ${routes.size}",
                        "多跳 ${routes.count { (it.pathLen ?: 0) > 1 }}",
                        "直连 ${routes.count { it.pathLen == 1 }}",
                    )
                )
            }
        }
        if (routes.isEmpty()) {
            item { NoteCard(if (row.isLocal) "当前没有路由数据。若核心仍在启动，请稍后刷新。" else "没有找到该节点的路由条目。") }
        } else {
            items(routes, key = { "${it.hostname}|${it.ipv4}|${it.nextHopHostname}" }) { route -> RouteCard(route) }
        }
        if (row.isLocal) {
            item { NoteCard("路由按 easytier-cli route list 展示：path_len=0 为本机，1 为直连，>1 为中转；路径延迟单位为毫秒。") }
        }
    }
}

@Composable
private fun RouteCard(route: RouteInfo) {
    val hops = route.pathLen
    val kind = when {
        hops == 0 || route.nextHopHostname.equals("Local", ignoreCase = true) -> RouteKind.LOCAL
        hops != null && hops > 1 -> RouteKind.RELAY
        else -> RouteKind.DIRECT
    }
    val color = when (kind) {
        RouteKind.LOCAL -> PanelColors.Accent
        RouteKind.DIRECT -> PanelColors.Upload
        RouteKind.RELAY -> PanelColors.Warning
    }
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = PanelColors.CardElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, PanelColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = route.hostname ?: "未命名路由",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        color = PanelColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = route.ipv4 ?: "无 IPv4 前缀",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = PanelColors.TextMuted,
                    )
                }
                DetailBadge(kind.label, color)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(PanelColors.Border))
            Spacer(Modifier.height(9.dp))
            val direct = route.nextHopHostname.equals("DIRECT", ignoreCase = true) ||
                route.nextHopIpv4.equals("DIRECT", ignoreCase = true)
            DetailKeyValue(
                "下一跳",
                if (direct) "直连（DIRECT）" else route.nextHopHostname ?: route.nextHopIpv4 ?: "—",
                mono = !direct,
            )
            DetailKeyValue("下一跳地址", if (direct) "—" else route.nextHopIpv4 ?: "—", mono = true)
            DetailKeyValue("路径跳数", hops?.toString() ?: "—")
            DetailKeyValue("路径延迟", route.pathLatencyMs?.let { "${it.toLong()} ms" } ?: "—")
            DetailKeyValue("下一跳延迟", ByteSize.formatLatency(route.nextHopLatencyMs))
            if (!route.proxyCidrs.isNullOrBlank()) DetailKeyValue("代理 CIDR", route.proxyCidrs, mono = true)
            DetailKeyValue("版本", route.version ?: "—", mono = true)
        }
    }
}

@Composable
private fun ProxyTab(row: NodeRow, state: PanelUiState, onRefreshExtras: () -> Unit) {
    if (!row.isLocal) {
        UnavailablePane("远程 Proxy 运行详情不可用", "Proxy/连接器统计只能从目标设备自己的 RPC portal 读取。当前面板只查询本机。")
        return
    }
    val extras = state.extras
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DetailIntro(DetailTab.PROXY.subtitle) {
                DetailRefreshAction(label = "刷新详情", loading = state.extrasLoading, onClick = onRefreshExtras)
            }
        }
        if (extras == null && state.extrasLoading) {
            item { DetailLoading("正在读取 Proxy / Connector / ACL…") }
        } else if (extras == null && state.extrasError != null) {
            item { DetailError(state.extrasError, onRefreshExtras) }
        } else if (extras != null) {
            state.extrasError?.let { item { DetailError(it, onRefreshExtras) } }
            item { InfoPills(listOf("Connector ${extras.connectors.size}", "Proxy ${if (extras.hasProxyEntries) "有活动项" else "空"}")) }
            item {
                DetailFieldCard(
                    "Connector 列表",
                    if (extras.connectors.isEmpty()) "[]"
                    else extras.connectors.joinToString("\n") { "${it.displayUrl ?: "—"}\n  status = ${it.statusCode ?: "—"}" },
                    mono = true,
                )
            }
            item {
                DetailFieldCard(
                    "TCP / KCP / QUIC Proxy",
                    if (extras.hasProxyEntries) extras.proxiesJson else "暂无活跃代理连接\n[]",
                    mono = true,
                )
            }
            item { NoteCard("数据来自 easytier-cli proxy 与 connector list。连接器 URL 中的令牌/解析标识已掩码；这里只展示，不修改连接器。") }
        } else {
            item { DetailError("尚未读取到 Proxy 详情", onRefreshExtras) }
        }
    }
}

@Composable
private fun AclTab(row: NodeRow, state: PanelUiState, onRefreshExtras: () -> Unit) {
    if (!row.isLocal) {
        UnavailablePane("远程 ACL 运行详情不可用", "访问控制规则和连接跟踪只能从目标设备自己的 RPC portal 读取。当前面板只查询本机。")
        return
    }
    val extras = state.extras
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DetailIntro(DetailTab.ACL.subtitle) {
                DetailRefreshAction(label = "刷新详情", loading = state.extrasLoading, onClick = onRefreshExtras)
            }
        }
        if (extras == null && state.extrasLoading) {
            item { DetailLoading("正在读取 ACL…") }
        } else if (extras == null && state.extrasError != null) {
            item { DetailError(state.extrasError, onRefreshExtras) }
        } else if (extras != null) {
            val acl: AclSummary = extras.acl
            item {
                InfoPills(
                    listOf(
                        "规则 ${acl.rulesCount}",
                        "连接跟踪 ${acl.trackedConnections}",
                        "缓存 ${acl.cacheSize ?: "—"}/${acl.cacheMaxSize ?: "—"}",
                    )
                )
            }
            if (acl.rulesCount == 0 && acl.trackedConnections == 0) {
                item { NoteCard("当前没有生效的 ACL 规则，也没有被跟踪的连接。下方为模块原始 ACL 摘要（已脱敏）。") }
            }
            item { DetailFieldCard("ACL Runtime JSON", acl.sanitizedJson.take(6000), mono = true) }
        } else {
            item { DetailError("尚未读取到 ACL 详情", onRefreshExtras) }
        }
    }
}

@Composable
private fun DetailLoading(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = PanelColors.Accent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(12.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = PanelColors.TextSecondary)
    }
}

@Composable
private fun DetailError(message: String, onRetry: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PanelColors.ErrorContainer,
        border = BorderStroke(1.dp, PanelColors.Error.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Warning, null, tint = PanelColors.Error, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("读取失败", style = MaterialTheme.typography.labelLarge, color = Color(0xFFFECACA), fontWeight = FontWeight.SemiBold)
                Text(message, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFCA5A5))
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onRetry,
                shape = RoundedCornerShape(9.dp),
                color = PanelColors.Error.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, PanelColors.Error.copy(alpha = 0.25f)),
            ) {
                Text("重试", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFEE2E2), modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
            }
        }
    }
}

@Composable
private fun UnavailablePane(title: String, message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 28.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = PanelColors.CardElevated.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, PanelColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Icon(Icons.Rounded.Info, null, tint = PanelColors.Warning, modifier = Modifier.size(25.dp))
                Spacer(Modifier.height(11.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = PanelColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp), color = PanelColors.TextSecondary)
            }
        }
    }
}
