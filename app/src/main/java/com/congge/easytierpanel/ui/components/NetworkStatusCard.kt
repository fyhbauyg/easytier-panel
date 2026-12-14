package com.congge.easytierpanel.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.congge.easytierpanel.data.ByteSize
import com.congge.easytierpanel.data.NodeInfo
import com.congge.easytierpanel.data.NodeRow
import com.congge.easytierpanel.data.DisplaySettings
import com.congge.easytierpanel.data.PeerCenterNode
import com.congge.easytierpanel.data.SamplingSettings
import com.congge.easytierpanel.data.TrafficRates
import com.congge.easytierpanel.data.TrafficSample
import com.congge.easytierpanel.ui.theme.PanelColors

@Composable
fun NetworkStatusCard(
    node: NodeInfo,
    rows: List<NodeRow>,
    peerCenters: List<PeerCenterNode>,
    latestRates: TrafficRates?,
    history: List<TrafficSample>,
    sampling: SamplingSettings = SamplingSettings(),
    display: DisplaySettings = DisplaySettings(),
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenVpnPortal: () -> Unit,
    onOpenLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PanelColors.Card,
        border = BorderStroke(1.dp, PanelColors.Border),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "网络状态",
                    style = MaterialTheme.typography.titleMedium,
                    color = PanelColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                if (display.samplingBadge) {
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PanelColors.Accent.copy(alpha = 0.08f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .background(PanelColors.Accent, CircleShape)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = sampling.intervalChipLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = PanelColors.Accent.copy(alpha = 0.92f),
                        )
                    }
                }
            }

            val showRates = display.uploadRate || display.downloadRate
            val showChart = display.trafficChart && showRates
            if (showRates) {
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (display.uploadRate) {
                        RateMetric(
                            modifier = Modifier.weight(1f),
                            label = "上传速率",
                            value = ByteSize.formatRate(latestRates?.uploadBytesPerSec),
                            color = PanelColors.Upload,
                            icon = Icons.Rounded.ArrowUpward,
                        )
                    }
                    if (display.uploadRate && display.downloadRate) {
                        Box(
                            Modifier
                                .padding(horizontal = 16.dp)
                                .width(1.dp)
                                .height(40.dp)
                                .background(PanelColors.Border)
                        )
                    }
                    if (display.downloadRate) {
                        RateMetric(
                            modifier = Modifier.weight(1f),
                            label = "下载速率",
                            value = ByteSize.formatRate(latestRates?.downloadBytesPerSec),
                            color = PanelColors.Download,
                            icon = Icons.Rounded.ArrowDownward,
                        )
                    }
                }
            }

            if (showChart) {
                Spacer(Modifier.height(if (showRates) 14.dp else 12.dp))
                SpeedChart(
                    samples = history,
                    sampling = sampling,
                    showUpload = display.uploadRate,
                    showDownload = display.downloadRate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp),
                )
            }

            if (display.nodeDetails) {
                Spacer(Modifier.height(if (showChart || showRates) 8.dp else 4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(PanelColors.Border)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleExpanded)
                        .padding(vertical = 12.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "节点详细信息",
                        style = MaterialTheme.typography.bodyLarge,
                        color = PanelColors.TextPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))
                    if (!expanded) {
                        Text(
                            text = buildString {
                                append(node.ipv4Cidr ?: "无虚拟地址")
                                rows.firstOrNull { it.isLocal }?.natType?.let { append(" · $it") }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = PanelColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    val arrowRotation by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        label = "details-chevron",
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "收起节点详细信息" else "展开节点详细信息",
                        tint = PanelColors.Accent,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(arrowRotation),
                    )
                }
            }

            if (display.nodeDetails) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    NodeDetails(
                        node = node,
                        rows = rows,
                        peerCenters = peerCenters,
                    )
                }
            }

            if (display.vpnPortal || display.eventLogs) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (display.vpnPortal) {
                        StatusActionButton(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.VpnKey,
                            label = "VPN 门户配置",
                            onClick = onOpenVpnPortal,
                        )
                    }
                    if (display.eventLogs) {
                        StatusActionButton(
                            modifier = Modifier.weight(1f),
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            label = "事件日志",
                            onClick = onOpenLogs,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RateMetric(
    label: String,
    value: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(color.copy(alpha = 0.13f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = PanelColors.TextSecondary,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                ),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NodeDetails(
    node: NodeInfo,
    rows: List<NodeRow>,
    peerCenters: List<PeerCenterNode>,
) {
    val local = rows.firstOrNull { it.isLocal }
    val nat = local?.natType ?: when {
        node.udpNatType != null && node.tcpNatType != null ->
            "UDP #${node.udpNatType} · TCP #${node.tcpNatType}"
        node.udpNatType != null -> "UDP #${node.udpNatType}"
        node.tcpNatType != null -> "TCP #${node.tcpNatType}"
        else -> null
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DetailItem("虚拟 IPv4", node.ipv4Cidr, Modifier.weight(1f), mono = true)
            DetailItem("主机名", node.hostname, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DetailItem("节点 ID", node.peerId, Modifier.weight(1f), mono = true)
            DetailItem("运行版本", node.version, Modifier.weight(1f), mono = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DetailItem("NAT 类型", nat, Modifier.weight(1f))
            DetailItem("网络实例", node.instanceName, Modifier.weight(1f))
        }
        DetailItem("实例 ID", node.instId, Modifier.fillMaxWidth(), mono = true)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DetailItem(
                "监听地址",
                "${node.listeners.size} 个",
                Modifier.weight(1f),
            )
            DetailItem(
                "拓扑发现",
                "${peerCenters.size} 个节点",
                Modifier.weight(1f),
            )
        }
        if (node.publicIps.isNotEmpty()) {
            DetailItem("STUN 公网地址", node.publicIps.joinToString("\n"), Modifier.fillMaxWidth(), mono = true)
        }
    }
}

@Composable
private fun DetailItem(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PanelColors.TextSecondary,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value?.takeIf { it.isNotBlank() } ?: "—",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
                fontSize = if (mono) 12.sp else 13.sp,
                lineHeight = 18.sp,
            ),
            color = PanelColors.TextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(12.dp),
        color = PanelColors.CardElevated,
        contentColor = PanelColors.TextPrimary,
        border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.72f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PanelColors.Accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = PanelColors.TextPrimary,
                maxLines = 1,
            )
        }
    }
}
