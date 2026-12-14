package com.congge.easytierpanel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.congge.easytierpanel.data.ByteSize
import com.congge.easytierpanel.data.DisplaySettings
import com.congge.easytierpanel.data.NodeRow
import com.congge.easytierpanel.data.RouteKind
import com.congge.easytierpanel.ui.theme.PanelColors

private val COL_IPV4: Dp = 138.dp
private val COL_HOST: Dp = 142.dp
private val COL_ROUTE: Dp = 62.dp
private val COL_PROTOCOL: Dp = 100.dp
private val COL_NAT: Dp = 122.dp
private val COL_LATENCY: Dp = 84.dp
private val COL_LOSS_RATE: Dp = 82.dp
private val COL_UPLOAD: Dp = 88.dp
private val COL_DOWNLOAD: Dp = 88.dp

private fun tableWidth(display: DisplaySettings): Dp {
    var width = 0.dp
    if (display.tableIpv4) width += COL_IPV4
    if (display.tableHostname) width += COL_HOST
    if (display.tableRoute) width += COL_ROUTE
    if (display.tableProtocol) width += COL_PROTOCOL
    if (display.tableNat) width += COL_NAT
    if (display.tableLatency) width += COL_LATENCY
    if (display.tableLossRate) width += COL_LOSS_RATE
    if (display.tableUpload) width += COL_UPLOAD
    if (display.tableDownload) width += COL_DOWNLOAD
    return width
}

@Composable
fun NodeTableCard(
    rows: List<NodeRow>,
    display: DisplaySettings = DisplaySettings(),
    onNodeClick: (NodeRow) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!display.hasAnyTableColumn()) return
    val width = tableWidth(display)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PanelColors.Card,
        border = BorderStroke(1.dp, PanelColors.Border),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 17.dp, bottom = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "节点信息 (${rows.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = PanelColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "本机置顶",
                    style = MaterialTheme.typography.labelSmall,
                    color = PanelColors.TextMuted,
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PanelColors.Border)
            )

            val horizontal = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(horizontal)
            ) {
                Column(modifier = Modifier.width(width)) {
                    // Header and body share the same horizontal scroll state so labels stay aligned.
                    Row(
                        modifier = Modifier
                            .width(width)
                            .background(PanelColors.TableHeader)
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (display.tableIpv4) HeaderCell("虚拟 IPv4", COL_IPV4)
                        if (display.tableHostname) HeaderCell("主机名", COL_HOST)
                        if (display.tableRoute) HeaderCell("路由", COL_ROUTE)
                        if (display.tableProtocol) HeaderCell("协议", COL_PROTOCOL)
                        if (display.tableNat) HeaderCell("NAT 等级", COL_NAT)
                        if (display.tableLatency) HeaderCell("延迟", COL_LATENCY)
                        if (display.tableLossRate) HeaderCell("丢包率", COL_LOSS_RATE, color = PanelColors.Warning.copy(alpha = 0.96f))
                        if (display.tableUpload) HeaderCell("上传", COL_UPLOAD, color = PanelColors.Upload.copy(alpha = 0.92f))
                        if (display.tableDownload) HeaderCell("下载", COL_DOWNLOAD, color = PanelColors.Download.copy(alpha = 0.94f))
                    }
                    if (rows.isEmpty()) {
                        Text(
                            text = "暂无节点数据",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PanelColors.TextSecondary,
                            modifier = Modifier
                                .width(width)
                                .padding(vertical = 24.dp),
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        rows.forEachIndexed { index, row ->
                            NodeTableRow(row = row, index = index, display = display, width = width, onClick = { onNodeClick(row) })
                        }
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PanelColors.Border.copy(alpha = 0.7f))
            )
            Text(
                text = "点击节点查看运行详情 · 左右滑动查看完整指标",
                style = MaterialTheme.typography.labelSmall,
                color = PanelColors.TextMuted,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun HeaderCell(
    text: String,
    width: Dp,
    color: Color = PanelColors.TextSecondary,
) {
    Box(modifier = Modifier.width(width).padding(horizontal = 8.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun NodeTableRow(row: NodeRow, index: Int, display: DisplaySettings, width: Dp, onClick: () -> Unit) {
    val background = when {
        row.isLocal -> PanelColors.Accent.copy(alpha = 0.072f)
        index % 2 == 0 -> Color.Transparent
        else -> Color.White.copy(alpha = 0.018f)
    }
    Column(
        modifier = Modifier
            .width(width)
            .background(background)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .width(width)
                .heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (display.tableIpv4) BodyCell(COL_IPV4, primary = row.isLocal) {
                Text(
                    text = row.ipv4Cidr ?: "—",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = if (row.isLocal) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (row.isLocal) PanelColors.Accent else PanelColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (display.tableHostname) BodyCell(COL_HOST) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row.isLocal) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .background(PanelColors.Accent, CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = row.hostname ?: "—",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = PanelColors.TextPrimary,
                        fontWeight = if (row.isLocal) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (display.tableRoute) BodyCell(COL_ROUTE) {
                RouteBadge(row.route)
            }
            if (display.tableProtocol) BodyCell(COL_PROTOCOL) {
                Text(
                    text = row.protocol ?: "—",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                    ),
                    color = PanelColors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (display.tableNat) BodyCell(COL_NAT) {
                val natColor = when (row.natType) {
                    "OpenInternet", "NoPAT", "FullCone" -> PanelColors.Upload
                    "Restricted", "PortRestricted" -> PanelColors.Accent
                    "Symmetric", "SymmetricEasyInc", "SymmetricEasyDec" -> PanelColors.Warning
                    else -> PanelColors.TextMuted
                }
                Text(
                    text = row.natType ?: "—",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = if (row.natType != null) FontWeight.Medium else FontWeight.Normal,
                    ),
                    color = natColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (display.tableLatency) BodyCell(COL_LATENCY) {
                val latencyColor = when {
                    row.latencyMs == null -> PanelColors.TextMuted
                    row.latencyMs >= 100.0 -> PanelColors.Warning
                    else -> PanelColors.TextPrimary.copy(alpha = 0.9f)
                }
                Text(
                    text = ByteSize.formatLatency(row.latencyMs),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = latencyColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (display.tableLossRate) BodyCell(COL_LOSS_RATE) {
                val loss = row.lossPercent
                val lossColor = when {
                    loss == null -> PanelColors.TextMuted
                    loss <= 0.0 -> PanelColors.Upload
                    loss >= 5.0 -> PanelColors.Error
                    else -> PanelColors.Warning
                }
                Text(
                    text = ByteSize.formatLossPercent(loss),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = if (loss != null) FontWeight.Medium else FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                    ),
                    color = lossColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (display.tableUpload) BodyCell(COL_UPLOAD) {
                RateCell(row.uploadBytesPerSec, PanelColors.Upload)
            }
            if (display.tableDownload) BodyCell(COL_DOWNLOAD) {
                RateCell(row.downloadBytesPerSec, PanelColors.Download)
            }
        }
        Box(
            Modifier
                .width(width)
                .height(1.dp)
                .background(PanelColors.Border.copy(alpha = 0.55f))
        )
    }
}

@Composable
private fun BodyCell(
    width: Dp,
    primary: Boolean = false,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.width(width).padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        content()
    }
}

@Composable
private fun RateCell(bytesPerSecond: Double?, color: Color) {
    val available = bytesPerSecond != null
    Text(
        text = ByteSize.formatRate(bytesPerSecond),
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.sp,
            fontWeight = if (available) FontWeight.Medium else FontWeight.Normal,
            fontFeatureSettings = "tnum",
        ),
        color = if (available) color else PanelColors.TextMuted,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun RouteBadge(route: RouteKind) {
    val (foreground, background) = when (route) {
        RouteKind.LOCAL -> PanelColors.Accent to PanelColors.Accent.copy(alpha = 0.14f)
        RouteKind.DIRECT -> Color(0xFF86EFAC) to PanelColors.Upload.copy(alpha = 0.12f)
        RouteKind.RELAY -> PanelColors.Warning to PanelColors.Warning.copy(alpha = 0.13f)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = route.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = foreground,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
