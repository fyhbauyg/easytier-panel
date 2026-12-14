package com.congge.easytierpanel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.congge.easytierpanel.data.DisplaySettings
import com.congge.easytierpanel.data.SamplingSettings
import com.congge.easytierpanel.ui.theme.PanelColors

/**
 * Three-dot menu → 设置. Sampling values use official-style ranges and are validated
 * strictly. Display switches control every dashboard field and node-table column.
 */
@Composable
fun SettingsDialog(
    sampling: SamplingSettings,
    displaySettings: DisplaySettings,
    onApply: (SamplingSettings, DisplaySettings) -> Unit,
    onDismiss: () -> Unit,
) {
    var intervalText by rememberSaveable(sampling.intervalMs) { mutableStateOf(sampling.intervalMs.toString()) }
    var pointsText by rememberSaveable(sampling.maxPoints) { mutableStateOf(sampling.maxPoints.toString()) }
    var display by remember(displaySettings) { mutableStateOf(displaySettings) }
    val parsed = remember(intervalText, pointsText) { SamplingSettings.parseInputs(intervalText, pointsText) }
    val preview = parsed.settings

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).fillMaxHeight(0.9f),
            shape = RoundedCornerShape(22.dp),
            color = PanelColors.Card,
            border = BorderStroke(1.dp, PanelColors.BorderStrong),
        ) {
            Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(PanelColors.Accent.copy(alpha = 0.12f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Tune, null, tint = PanelColors.Accent, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "设置",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                            color = PanelColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "采样统计与页面显示内容",
                            style = MaterialTheme.typography.bodySmall,
                            color = PanelColors.TextSecondary,
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                        color = PanelColors.CardElevated,
                        border = BorderStroke(1.dp, PanelColors.Border),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "关闭设置", tint = PanelColors.TextSecondary, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 14.dp, bottom = 6.dp),
                ) {
                    SectionTitle(Icons.AutoMirrored.Rounded.ShowChart, "采样与统计")
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PanelColors.CardElevated.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, PanelColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 4.dp)) {
                            SamplingInputRow(
                                icon = Icons.AutoMirrored.Rounded.ShowChart,
                                title = "实时速率刷新（ms）",
                                helper = "范围 ${SamplingSettings.MIN_INTERVAL_MS} ~ ${SamplingSettings.MAX_INTERVAL_MS}，图表横轴随间隔联动",
                                value = intervalText,
                                onValueChange = { input -> intervalText = input.filter(Char::isDigit).take(4) },
                            )
                            Box(Modifier.fillMaxWidth().height(1.dp).background(PanelColors.Border))
                            SamplingInputRow(
                                icon = Icons.Rounded.BarChart,
                                title = "曲线采样点",
                                helper = "范围 ${SamplingSettings.MIN_POINTS} ~ ${SamplingSettings.MAX_POINTS}，默认 ${SamplingSettings.DEFAULT_MAX_POINTS}",
                                value = pointsText,
                                onValueChange = { input -> pointsText = input.filter(Char::isDigit).take(4) },
                            )
                        }
                    }

                    Spacer(Modifier.height(9.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelColors.Background.copy(alpha = 0.65f), RoundedCornerShape(11.dp))
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("图表窗口", style = MaterialTheme.typography.labelMedium, color = PanelColors.TextSecondary)
                            Text(
                                text = if (preview != null) {
                                    "${preview.windowLabel()} · ${preview.intervalChipLabel()} · 最多 ${preview.maxPoints} 点"
                                } else {
                                    "等待有效输入"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (preview != null) PanelColors.TextPrimary else PanelColors.TextMuted,
                            )
                        }
                        if (preview != null) {
                            Text(
                                text = preview.windowLabel().removePrefix("-"),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = PanelColors.Accent,
                            )
                        }
                    }
                    parsed.error?.let { error ->
                        Spacer(Modifier.height(8.dp))
                        Text(error, style = MaterialTheme.typography.bodySmall, color = PanelColors.Error)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "采样间隔越短，曲线越密，但 CPU、耗电和本机 RPC 压力越高。受每轮 CLI 查询耗时限制，实际周期不会快于一轮采集耗时；改变间隔会清空旧速率基线并重新积累图线，只改点数会立即裁剪或保留现有历史。",
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = PanelColors.TextMuted,
                    )

                    Spacer(Modifier.height(18.dp))
                    SectionTitle(Icons.Rounded.Visibility, "显示内容")
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PanelColors.CardElevated.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, PanelColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 6.dp)) {
                            DisplayGroupCaption("设备卡片")
                            ToggleRow("网络名称", display.networkName) { display = display.copy(networkName = it) }
                            ToggleRow("运行状态", display.runtimeStatus) { display = display.copy(runtimeStatus = it) }
                            ToggleRow("实例 ID", display.instanceId) { display = display.copy(instanceId = it) }
                            ToggleRow("主机名与虚拟 IP", display.hostAddress) { display = display.copy(hostAddress = it) }
                            ToggleRow("NAT 等级", display.natGrade) { display = display.copy(natGrade = it) }

                            DisplayDivider()
                            DisplayGroupCaption("速率与操作")
                            ToggleRow("采样间隔标签", display.samplingBadge) { display = display.copy(samplingBadge = it) }
                            ToggleRow("上传速率", display.uploadRate) { display = display.copy(uploadRate = it) }
                            ToggleRow("下载速率", display.downloadRate) { display = display.copy(downloadRate = it) }
                            ToggleRow("速率曲线", display.trafficChart) { display = display.copy(trafficChart = it) }
                            ToggleRow("节点详细信息", display.nodeDetails) { display = display.copy(nodeDetails = it) }
                            ToggleRow("VPN 门户配置", display.vpnPortal) { display = display.copy(vpnPortal = it) }
                            ToggleRow("事件日志", display.eventLogs) { display = display.copy(eventLogs = it) }

                            DisplayDivider()
                            DisplayGroupCaption("节点信息表")
                            ToggleRow("节点信息表", display.nodeTable) { display = display.copy(nodeTable = it) }
                            ToggleRow("虚拟 IPv4", display.tableIpv4) { display = display.copy(tableIpv4 = it) }
                            ToggleRow("主机名", display.tableHostname) { display = display.copy(tableHostname = it) }
                            ToggleRow("路由", display.tableRoute) { display = display.copy(tableRoute = it) }
                            ToggleRow("协议", display.tableProtocol) { display = display.copy(tableProtocol = it) }
                            ToggleRow("NAT 等级", display.tableNat) { display = display.copy(tableNat = it) }
                            ToggleRow("延迟", display.tableLatency) { display = display.copy(tableLatency = it) }
                            ToggleRow("丢包率", display.tableLossRate) { display = display.copy(tableLossRate = it) }
                            ToggleRow("上传速率", display.tableUpload) { display = display.copy(tableUpload = it) }
                            ToggleRow("下载速率", display.tableDownload) { display = display.copy(tableDownload = it) }

                            DisplayDivider()
                            DisplayGroupCaption("其他")
                            ToggleRow("模块与网络控制", display.moduleControl) { display = display.copy(moduleControl = it) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "以上开关默认全部开启。关闭后首页对应信息立即隐藏，重新开启即可恢复；节点表列全部关闭时整张节点表隐藏。",
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                        color = PanelColors.TextMuted,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = PanelColors.CardElevated,
                        border = BorderStroke(1.dp, PanelColors.BorderStrong),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("取消", style = MaterialTheme.typography.labelLarge, color = PanelColors.TextPrimary)
                        }
                    }
                    Surface(
                        onClick = { preview?.let { onApply(it, display) } },
                        enabled = preview != null,
                        modifier = Modifier.weight(1.25f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = PanelColors.Accent,
                        contentColor = Color(0xFF042F2E),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("应用设置", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = PanelColors.Accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = PanelColors.TextPrimary)
    }
}

@Composable
private fun DisplayGroupCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
        color = PanelColors.Accent.copy(alpha = 0.86f),
        modifier = Modifier.padding(top = 10.dp, bottom = 3.dp),
    )
}

@Composable
private fun DisplayDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(PanelColors.Border))
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable { onChange(!checked) }
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (checked) PanelColors.TextPrimary else PanelColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF042F2E),
                checkedTrackColor = PanelColors.Accent,
                uncheckedThumbColor = PanelColors.TextSecondary,
                uncheckedTrackColor = PanelColors.CardElevated,
                uncheckedBorderColor = PanelColors.BorderStrong,
            ),
        )
    }
}

@Composable
private fun SamplingInputRow(
    icon: ImageVector,
    title: String,
    helper: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color(0xFF93C5FD), modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = PanelColors.TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(helper, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = PanelColors.TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(
                color = PanelColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                fontFamily = FontFamily.SansSerif,
                fontFeatureSettings = "tnum",
            ),
            cursorBrush = SolidColor(PanelColors.Accent),
            modifier = Modifier.width(92.dp),
            decorationBox = { inner ->
                Column(horizontalAlignment = Alignment.End) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        inner()
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(PanelColors.Accent.copy(alpha = 0.65f))
                    )
                }
            },
        )
    }
}
