package com.congge.easytierpanel.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.congge.easytierpanel.data.NodeInfo
import com.congge.easytierpanel.data.NetworkRuntimeState
import com.congge.easytierpanel.data.NodeRow
import com.congge.easytierpanel.data.SamplingSettings
import com.congge.easytierpanel.data.DisplaySettings
import com.congge.easytierpanel.ui.components.NetworkStatusCard
import com.congge.easytierpanel.ui.components.NodeTableCard
import com.congge.easytierpanel.ui.theme.PanelColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DIALOG_LOGS = "logs"
private const val DIALOG_VPN = "vpn"
private const val DIALOG_ABOUT = "about"
private const val DIALOG_SETTINGS = "settings"

@Composable
fun PanelRoute(viewModel: PanelViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val importConfigLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importConfigFromUri(uri)
    }
    val exportConfigLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/toml")) { uri ->
        if (uri != null) viewModel.exportConfigToUri(uri)
    }
    val exportLogsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportLogsToUri(uri)
    }
    val stamp = { SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) }
    EasyTierPanelScreen(
        state = state,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onLoadVpnPortal = viewModel::loadVpnPortal,
        onSetModuleEnabled = viewModel::setModuleEnabled,
        onRestartCore = viewModel::restartCore,
        onRefreshExtras = viewModel::loadDeviceExtras,
        onOpenConfigEditor = viewModel::openConfigEditor,
        onDraftChange = viewModel::updateConfigDraft,
        onSaveConfig = viewModel::saveConfig,
        onSwitchStartupMode = viewModel::switchStartupMode,
        onApplySamplingSettings = viewModel::updateSamplingSettings,
        onDismissEditor = viewModel::dismissConfigEditor,
        onDismissControlFeedback = viewModel::clearControlFeedback,
        onImportConfig = { importConfigLauncher.launch(arrayOf("*/*")) },
        onExportConfig = { exportConfigLauncher.launch("EasyTier-config-${stamp()}.toml") },
        onExportLogs = { exportLogsLauncher.launch("EasyTier-logs-${stamp()}.txt") },
        onApplyDisplaySettings = viewModel::updateDisplaySettings,
        onCheckUpdate = { viewModel.checkForUpdates(silent = false) },
        onDownloadUpdate = viewModel::downloadAndInstallUpdate,
        onDismissUpdateDialog = viewModel::dismissUpdateDialog,
    )
}

@Composable
fun EasyTierPanelScreen(
    state: PanelUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadVpnPortal: () -> Unit,
    onSetModuleEnabled: (Boolean) -> Unit = {},
    onRestartCore: () -> Unit = {},
    onRefreshExtras: () -> Unit = {},
    onOpenConfigEditor: () -> Unit = {},
    onDraftChange: (String) -> Unit = {},
    onSaveConfig: () -> Unit = {},
    onSwitchStartupMode: () -> Unit = {},
    onApplySamplingSettings: (SamplingSettings) -> Unit = {},
    onApplyDisplaySettings: (DisplaySettings) -> Unit = {},
    onDismissEditor: () -> Unit = {},
    onDismissControlFeedback: () -> Unit = {},
    onImportConfig: () -> Unit = {},
    onExportConfig: () -> Unit = {},
    onExportLogs: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onDismissUpdateDialog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeDialog by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedNode by remember { mutableStateOf<NodeRow?>(null) }
    var confirmControlTarget by remember { mutableStateOf<Boolean?>(null) }
    var confirmRestartCore by remember { mutableStateOf(false) }
    val liveSelected = selectedNode?.let { old ->
        state.rows.firstOrNull { it.id != null && it.id == old.id }
            ?: state.rows.firstOrNull { it.hostname != null && it.hostname == old.hostname }
            ?: old
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PanelColors.Background)
    ) {
        if (state.hasData) {
            ReadyContent(
                state = state,
                onRefresh = onRefresh,
                onRetry = onRetry,
                onOpenLogs = { activeDialog = DIALOG_LOGS },
                onOpenVpn = {
                    activeDialog = DIALOG_VPN
                    onLoadVpnPortal()
                },
                onOpenAbout = { activeDialog = DIALOG_ABOUT },
                onOpenSettings = { activeDialog = DIALOG_SETTINGS },
                onImportConfig = onImportConfig,
                onExportConfig = onExportConfig,
                onNodeClick = { selectedNode = it },
                onRequestDisable = { confirmControlTarget = false },
                onRequestEnable = { confirmControlTarget = true },
                onRequestRestart = { confirmRestartCore = true },
                onEditConfig = onOpenConfigEditor,
                onDismissControlFeedback = onDismissControlFeedback,
            )
        } else {
            StatusContent(
                state = state,
                onRetry = onRetry,
                onRequestEnable = { confirmControlTarget = true },
            )
        }

        when (activeDialog) {
            DIALOG_LOGS -> EventLogDialog(
                logs = state.logs,
                appErrors = state.appErrors,
                logError = state.logError,
                onExportLogs = onExportLogs,
                onDismiss = { activeDialog = null },
            )
            DIALOG_VPN -> VpnPortalDialog(
                state = state,
                onRetry = onLoadVpnPortal,
                onDismiss = { activeDialog = null },
            )
            DIALOG_ABOUT -> AboutDialog(
                onDismiss = { activeDialog = null },
                update = state.update,
                onCheckUpdate = onCheckUpdate,
                onDownloadUpdate = onDownloadUpdate,
            )
            DIALOG_SETTINGS -> SettingsDialog(
                sampling = state.settings,
                displaySettings = state.display,
                onApply = { sampling, display ->
                    onApplySamplingSettings(sampling)
                    onApplyDisplaySettings(display)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }
        liveSelected?.let { row ->
            DeviceDetailSheet(
                selected = row,
                state = state,
                onDismiss = { selectedNode = null },
                onRefreshMain = onRefresh,
                onRefreshExtras = onRefreshExtras,
            )
        }
        confirmControlTarget?.let { enable ->
            ControlConfirmDialog(
                enable = enable,
                onConfirm = {
                    confirmControlTarget = null
                    onSetModuleEnabled(enable)
                },
                onDismiss = { confirmControlTarget = null },
            )
        }
        if (confirmRestartCore) {
            ControlConfirmDialog(
                enable = true,
                restart = true,
                onConfirm = {
                    confirmRestartCore = false
                    onRestartCore()
                },
                onDismiss = { confirmRestartCore = false },
            )
        }
        if (state.editor != null) {
            ConfigEditorDialog(
                state = state,
                onDraftChange = onDraftChange,
                onSave = onSaveConfig,
                onSwitchStartupMode = onSwitchStartupMode,
                onRetryLoad = onOpenConfigEditor,
                onDismiss = onDismissEditor,
            )
        }
        UpdateAvailableDialog(
            update = state.update,
            onUpdate = onDownloadUpdate,
            onDismiss = onDismissUpdateDialog,
        )
    }
}

@Composable
private fun ReadyContent(
    state: PanelUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenVpn: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportConfig: () -> Unit,
    onExportConfig: () -> Unit,
    onNodeClick: (NodeRow) -> Unit,
    onRequestDisable: () -> Unit,
    onRequestEnable: () -> Unit,
    onRequestRestart: () -> Unit = {},
    onEditConfig: () -> Unit,
    onDismissControlFeedback: () -> Unit,
) {
    val node = state.node ?: return
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PanelColors.Background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") { AppTitleRow() }
        item(key = "header") {
            NetworkHeaderCard(
                node = node,
                localNat = node.udpNatLabel ?: state.rows.firstOrNull { it.isLocal }?.natType,
                display = state.display,
                runtime = state.runtimeState,
                dataHealthy = state.stable,
                refreshing = state.refreshing,
                onRefresh = onRefresh,
                onAbout = onOpenAbout,
                onSettings = onOpenSettings,
            )
        }
        state.errorMessage?.let { message ->
            item(key = "error") {
                RefreshErrorBar(message = message, onRetry = onRetry)
            }
        }
        if (state.display.hasTrafficPanelContent()) item(key = "status") {
            NetworkStatusCard(
                node = node,
                rows = state.rows,
                peerCenters = state.peerCenters,
                latestRates = state.latestRates,
                history = state.trafficHistory,
                sampling = state.settings,
                display = state.display,
                expanded = detailsExpanded,
                onToggleExpanded = { detailsExpanded = !detailsExpanded },
                onOpenVpnPortal = onOpenVpn,
                onOpenLogs = onOpenLogs,
            )
        }
        if (state.display.nodeTable && state.display.hasAnyTableColumn()) {
            item(key = "nodes") { NodeTableCard(rows = state.rows, display = state.display, onNodeClick = onNodeClick) }
        }
        if (state.display.moduleControl) item(key = "control") {
            ModuleControlCard(
                state = state,
                onRequestDisable = onRequestDisable,
                onRequestEnable = onRequestEnable,
                onRequestRestart = onRequestRestart,
                onEditConfig = onEditConfig,
                onImportConfig = onImportConfig,
                onExportConfig = onExportConfig,
                onDismissFeedback = onDismissControlFeedback,
            )
        }
        item(key = "footer") {
            UpdatedFooter(lastUpdatedWallMs = state.lastUpdatedWallMs)
        }
    }
}

@Composable
private fun AppTitleRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(
                        listOf(PanelColors.Accent, Color(0xFF38BDF8), PanelColors.Download)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Hub,
                contentDescription = null,
                tint = Color(0xFF06131F),
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "EasyTier",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PanelColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = PanelColors.Accent.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.24f)),
                ) {
                    Text(
                    text = "本机控制",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = PanelColors.Accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = "Magisk 模块 · 实时网络监控",
                style = MaterialTheme.typography.bodySmall,
                color = PanelColors.TextSecondary,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

@Composable
private fun NetworkHeaderCard(
    node: NodeInfo,
    localNat: String?,
    display: DisplaySettings,
    runtime: NetworkRuntimeState,
    dataHealthy: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onAbout: () -> Unit,
    onSettings: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val infinite = rememberInfiniteTransition(label = "refresh-spin")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "refresh-angle",
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PanelColors.Card,
        border = BorderStroke(1.dp, PanelColors.Border),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Lan,
                    contentDescription = null,
                    tint = PanelColors.Accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "网络",
                    style = MaterialTheme.typography.labelMedium,
                    color = PanelColors.TextSecondary,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onRefresh,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = PanelColors.CardElevated,
                    contentColor = PanelColors.Accent,
                    border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.75f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "立即刷新",
                            tint = PanelColors.Accent,
                            modifier = Modifier
                                .size(21.dp)
                                .rotate(if (refreshing) angle else 0f),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    Surface(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        color = PanelColors.CardElevated,
                        contentColor = PanelColors.TextPrimary,
                        border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.75f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "更多操作",
                                tint = PanelColors.TextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = PanelColors.CardElevated,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        DropdownMenuItem(
                            text = { Text("立即刷新", color = PanelColors.TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Refresh, null, tint = PanelColors.Accent, modifier = Modifier.size(19.dp))
                            },
                            onClick = {
                                menuExpanded = false
                                onRefresh()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("设置", color = PanelColors.TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Tune, null, tint = PanelColors.Accent, modifier = Modifier.size(19.dp))
                            },
                            onClick = {
                                menuExpanded = false
                                onSettings()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("关于与使用说明", color = PanelColors.TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Info, null, tint = PanelColors.Accent, modifier = Modifier.size(19.dp))
                            },
                            onClick = {
                                menuExpanded = false
                                onAbout()
                            },
                        )
                    }
                }
            }

            if (display.networkName) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = node.resolvedNetworkName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 23.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = PanelColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (display.runtimeStatus || display.instanceId) {
                Spacer(Modifier.height(if (display.networkName) 11.dp else 12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (display.runtimeStatus) {
                        StatusPill(runtime = runtime, dataHealthy = dataHealthy)
                    }
                    if (display.runtimeStatus && display.instanceId) Spacer(Modifier.width(9.dp))
                    if (display.instanceId) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = PanelColors.Accent.copy(alpha = 0.095f),
                            border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.17f)),
                        ) {
                            Text(
                                text = "ID ${node.shortId}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                ),
                                color = PanelColors.Accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            if (display.hostAddress) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${node.hostname ?: "—"}  ·  ${node.ipv4Cidr ?: "—"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = PanelColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (display.natGrade) {
                Spacer(Modifier.height(10.dp))
                NatGradeRow(localNat)
            }
        }
    }
}

@Composable
private fun NatGradeRow(nat: String?) {
    val color = when (nat) {
        "OpenInternet", "NoPAT", "FullCone" -> PanelColors.Upload
        "Restricted", "PortRestricted" -> PanelColors.Accent
        "Symmetric", "SymmetricEasyInc", "SymmetricEasyDec" -> PanelColors.Warning
        else -> PanelColors.TextSecondary
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "NAT 等级",
            style = MaterialTheme.typography.labelMedium,
            color = PanelColors.TextSecondary,
            letterSpacing = 0.4.sp,
        )
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = color.copy(alpha = 0.115f),
            border = BorderStroke(1.dp, color.copy(alpha = 0.24f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(5.dp).background(color, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = nat?.takeIf { it.isNotBlank() } ?: "—",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = color,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "UDP NAT",
            style = MaterialTheme.typography.labelSmall,
            color = PanelColors.TextMuted,
        )
    }
}

@Composable
private fun StatusPill(runtime: NetworkRuntimeState, dataHealthy: Boolean) {
    val (label, color) = when (runtime) {
        NetworkRuntimeState.RUNNING ->
            if (dataHealthy) "运行中" to PanelColors.Upload else "数据延迟" to PanelColors.Warning
        NetworkRuntimeState.STOPPED -> "已停用" to PanelColors.Error
        NetworkRuntimeState.STOPPING -> "正在停用…" to PanelColors.Warning
        NetworkRuntimeState.STARTING -> "正在启动…" to PanelColors.Warning
        NetworkRuntimeState.UNKNOWN -> "状态未知" to PanelColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun RefreshErrorBar(message: String, onRetry: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PanelColors.ErrorContainer,
        border = BorderStroke(1.dp, PanelColors.Error.copy(alpha = 0.33f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 13.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = PanelColors.Error,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "刷新失败 · 保留上次数据",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFFECACA),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFCA5A5).copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onRetry,
                shape = RoundedCornerShape(9.dp),
                color = PanelColors.Error.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, PanelColors.Error.copy(alpha = 0.28f)),
            ) {
                Text(
                    text = "重试",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFFEE2E2),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun UpdatedFooter(lastUpdatedWallMs: Long?) {
    val time = lastUpdatedWallMs?.let {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(it))
    } ?: "—"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 3.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Hub,
            contentDescription = null,
            tint = PanelColors.TextMuted,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "EasyTier 面板 v2 · 本机控制需二次确认 · 最近更新 $time",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = PanelColors.TextMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatusContent(state: PanelUiState, onRetry: () -> Unit, onRequestEnable: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PanelColors.Background)
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 22.dp),
    ) {
        AppTitleRow()
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.phase == LoadPhase.DISABLED && state.runtimeState == NetworkRuntimeState.STARTING ->
                    StatusCard(
                        icon = Icons.Rounded.PowerSettingsNew,
                        iconTint = PanelColors.Accent,
                        title = "正在启用模块…",
                        message = "已移除 disable 标志，等待模块 watchdog 重新启动 easytier-core。",
                        loading = true,
                    )
                state.phase == LoadPhase.DISABLED -> StatusCard(
                    icon = Icons.Rounded.PowerSettingsNew,
                    iconTint = PanelColors.Warning,
                    title = "EasyTier 模块已停用",
                    message = (state.controlError?.let { "$it\n\n" } ?: "") +
                        "easytier-core 未运行，全部隧道连接已断开。\n重启手机后仍保持停用，直到在此启用；配置与日志不会丢失。",
                    actionLabel = "启用模块并重连",
                    onAction = onRequestEnable,
                )
                state.phase == LoadPhase.STARTING -> StatusCard(
                    icon = Icons.Rounded.PowerSettingsNew,
                    iconTint = PanelColors.Accent,
                    title = "正在启动 EasyTier 核心…",
                    message = "模块已启用，等待 easytier-core 启动并恢复本机 RPC。\n通常需要数秒，面板会自动继续检测。",
                    loading = true,
                )
                state.phase == LoadPhase.INITIALIZING -> StatusCard(
                    icon = Icons.Rounded.Lock,
                    iconTint = PanelColors.Accent,
                    title = "正在申请 Root 权限…",
                    message = "首次启动请在 Magisk 超级用户弹窗中允许本应用。\n授权后将每 2 秒刷新一次网络状态。",
                    loading = true,
                )
                state.phase == LoadPhase.NO_ROOT -> StatusCard(
                    icon = Icons.Rounded.Lock,
                    iconTint = PanelColors.Warning,
                    title = "未获得 Root 权限",
                    message = "本应用通过 root 调用本机 easytier-cli 并管理模块。\n请在 Magisk 中为本应用授予超级用户权限，然后重试。",
                    actionLabel = "重试申请 Root",
                    onAction = onRetry,
                )
                state.phase == LoadPhase.MODULE_MISSING -> StatusCard(
                    icon = Icons.Rounded.Warning,
                    iconTint = PanelColors.Warning,
                    title = "未检测到 EasyTier Magisk 模块",
                    message = "未找到可执行的 easytier-cli：\n/data/adb/modules/easytier_magisk/easytier-cli\n请确认模块已安装并启用，然后重试。",
                    actionLabel = "重新检测",
                    onAction = onRetry,
                )
                else -> StatusCard(
                    icon = Icons.Rounded.Warning,
                    iconTint = PanelColors.Error,
                    title = "暂时无法读取 EasyTier 状态",
                    message = "${state.errorMessage ?: "未知错误"}\n\n请确认 EasyTier Magisk 模块与 easytier-core 正在运行。",
                    actionLabel = "重试",
                    onAction = onRetry,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = PanelColors.TextMuted,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "EasyTier 面板 v2 · 本机状态与模块控制",
                style = MaterialTheme.typography.labelSmall,
                color = PanelColors.TextMuted,
            )
        }
    }
}

@Composable
private fun StatusCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    message: String,
    loading: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = PanelColors.Card,
        border = BorderStroke(1.dp, PanelColors.Border),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .background(iconTint.copy(alpha = 0.11f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = PanelColors.Accent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp),
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                color = PanelColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(11.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = PanelColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(24.dp))
                Surface(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    color = PanelColors.Accent,
                    contentColor = Color(0xFF042F2E),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
