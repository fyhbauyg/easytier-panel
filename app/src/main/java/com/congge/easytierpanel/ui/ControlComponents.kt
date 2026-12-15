package com.congge.easytierpanel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.congge.easytierpanel.data.ConfigFileMode
import com.congge.easytierpanel.data.NetworkRuntimeState
import com.congge.easytierpanel.ui.theme.PanelColors

@Composable
fun ModuleControlCard(
    state: PanelUiState,
    onRequestDisable: () -> Unit,
    onRequestEnable: () -> Unit,
    onRequestRestart: () -> Unit = {},
    onEditConfig: () -> Unit,
    onImportConfig: () -> Unit,
    onExportConfig: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val runtime = state.runtimeState
    val activeColor = when (runtime) {
        NetworkRuntimeState.RUNNING -> PanelColors.Upload
        NetworkRuntimeState.STOPPED -> PanelColors.Error
        NetworkRuntimeState.STARTING, NetworkRuntimeState.STOPPING -> PanelColors.Warning
        NetworkRuntimeState.UNKNOWN -> PanelColors.TextSecondary
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = PanelColors.Card,
        border = BorderStroke(1.dp, PanelColors.Border),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(activeColor.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = activeColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "模块与网络控制",
                        style = MaterialTheme.typography.titleMedium,
                        color = PanelColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "操作前会二次确认 · 仅作用于本机 Magisk 模块",
                        style = MaterialTheme.typography.labelSmall,
                        color = PanelColors.TextMuted,
                    )
                }
                RuntimeBadge(runtime)
            }

            Spacer(Modifier.height(13.dp))
            Text(
                text = when (runtime) {
                    NetworkRuntimeState.RUNNING ->
                        "easytier-core 正在运行。禁用网络会停止核心并断开全部节点；模块的 disable 标志会保留到再次启用（重启手机后也保持停用）。"
                    NetworkRuntimeState.STOPPED ->
                        "模块已停用，easytier-core 未运行，网络已断开。启用后会移除 disable 标志，由模块自带的 watchdog 重新启动核心并自动重连。"
                    NetworkRuntimeState.STOPPING -> "正在停止 easytier-core 并等待全部连接断开…"
                    NetworkRuntimeState.STARTING -> "正在等待 easytier-core 启动并恢复 RPC…"
                    NetworkRuntimeState.UNKNOWN -> "等待读取模块运行状态…"
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = PanelColors.TextSecondary,
            )

            state.controlError?.let { error ->
                Spacer(Modifier.height(11.dp))
                FeedbackLine(error, PanelColors.Error, PanelColors.ErrorContainer, onDismissFeedback)
            }
            state.controlNotice?.let { notice ->
                Spacer(Modifier.height(11.dp))
                FeedbackLine(notice, PanelColors.Accent, PanelColors.Accent.copy(alpha = 0.08f), onDismissFeedback)
            }

            Spacer(Modifier.height(15.dp))
            if (runtime == NetworkRuntimeState.RUNNING) {
                ControlMainButton(
                    label = "禁用网络 · 断开全部连接",
                    busyLabel = "正在停用模块…",
                    busy = state.controlBusy,
                    enabled = !state.controlBusy,
                    color = Color(0xFFDC2626),
                    contentColor = Color.White,
                    onClick = onRequestDisable,
                )
            } else if (runtime == NetworkRuntimeState.STOPPED) {
                ControlMainButton(
                    label = "启用模块 · 恢复网络",
                    busyLabel = "正在启用模块…",
                    busy = state.controlBusy,
                    enabled = !state.controlBusy,
                    color = PanelColors.Upload,
                    contentColor = Color(0xFF052E16),
                    onClick = onRequestEnable,
                )
            } else {
                ControlMainButton(
                    label = if (runtime == NetworkRuntimeState.STOPPING) "正在停用模块…" else "正在启动核心…",
                    busyLabel = "",
                    busy = true,
                    enabled = false,
                    color = PanelColors.CardElevated,
                    contentColor = PanelColors.TextSecondary,
                    onClick = {},
                )
            }
            Spacer(Modifier.height(9.dp))
            // Restart keeps the module enabled and asks its watchdog to spawn a new core.
            Surface(
                onClick = onRequestRestart,
                enabled = runtime == NetworkRuntimeState.RUNNING && !state.controlBusy,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = PanelColors.Accent.copy(alpha = 0.10f),
                contentColor = PanelColors.Accent,
                border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.42f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (state.controlBusy) {
                        CircularProgressIndicator(color = PanelColors.Accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (state.controlBusy) "正在重启核心…" else "重启核心",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Surface(
                onClick = onEditConfig,
                enabled = !state.controlBusy,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = PanelColors.CardElevated,
                contentColor = PanelColors.TextPrimary,
                border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.72f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Edit, null, tint = PanelColors.Accent, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("编辑运行配置", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Surface(
                    onClick = onImportConfig,
                    enabled = !state.controlBusy,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = PanelColors.CardElevated,
                    contentColor = PanelColors.TextPrimary,
                    border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.62f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.FileUpload, null, tint = PanelColors.Accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("导入 config.toml", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onExportConfig,
                    enabled = !state.controlBusy,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = PanelColors.CardElevated,
                    contentColor = PanelColors.TextPrimary,
                    border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.62f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.FileDownload, null, tint = PanelColors.Accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("导出 config.toml", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "启停由 Magisk disable 标志控制；此模块只运行一个网络实例，因此“禁用网络”与“停用模块”是同一安全操作。导入与导出只操作模块 config.toml，不会改动应用设置。",
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                color = PanelColors.TextMuted,
            )
        }
    }
}

@Composable
private fun RuntimeBadge(runtime: NetworkRuntimeState) {
    val (label, color) = when (runtime) {
        NetworkRuntimeState.RUNNING -> "运行中" to PanelColors.Upload
        NetworkRuntimeState.STOPPED -> "已停用" to PanelColors.Error
        NetworkRuntimeState.STOPPING -> "停用中" to PanelColors.Warning
        NetworkRuntimeState.STARTING -> "启动中" to PanelColors.Warning
        NetworkRuntimeState.UNKNOWN -> "未知" to PanelColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FeedbackLine(text: String, color: Color, background: Color, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = background,
        border = BorderStroke(1.dp, color.copy(alpha = 0.24f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 11.dp, end = 5.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = color.copy(alpha = 0.95f),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            Surface(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = color,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭提示", modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun ControlMainButton(
    label: String,
    busyLabel: String,
    busy: Boolean,
    enabled: Boolean,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = color,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(busyLabel.ifBlank { label }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Rounded.PowerSettingsNew, null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ControlConfirmDialog(
    enable: Boolean,
    restart: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = when {
        restart -> PanelColors.Accent
        enable -> PanelColors.Upload
        else -> Color(0xFFF87171)
    }
    val title = when {
        restart -> "重启 EasyTier 核心？"
        enable -> "启用模块并恢复网络？"
        else -> "禁用网络并停用模块？"
    }
    val confirmLabel = when {
        restart -> "确认重启"
        enable -> "确认启用"
        else -> "确认禁用"
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            shape = RoundedCornerShape(20.dp),
            color = PanelColors.Card,
            border = BorderStroke(1.dp, PanelColors.BorderStrong),
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Box(
                    modifier = Modifier.size(48.dp).background(accent.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Warning, null, tint = accent, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = PanelColors.TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (restart) {
                        "将向 easytier-core 发送 SIGTERM，由模块 watchdog 重新拉起新进程。\n\n重启期间网络会短暂中断，模块保持启用，配置文件和 disable 状态不会修改。本应用会等待并确认新的核心 PID。"
                    } else if (enable) {
                        "将移除 /data/adb/modules/easytier_magisk/disable，由模块 watchdog 启动 easytier-core。\n\n恢复后会重新连接配置服务器并按当前配置建立隧道；本应用会继续轮询直到显示运行中。"
                    } else {
                        "将写入 /data/adb/modules/easytier_magisk/disable。模块 watchdog 会终止 easytier-core，所有节点连接和虚拟网络将立即断开。\n\n这是 Magisk 的持久停用标志：重启手机后仍保持停用，直到在面板中点“启用模块 · 恢复网络”。不会删除配置、日志或模块文件。"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = PanelColors.TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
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
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = when { restart -> PanelColors.Accent; enable -> PanelColors.Upload; else -> Color(0xFFDC2626) },
                        contentColor = when { restart -> Color(0xFF042F2E); enable -> Color(0xFF052E16); else -> Color.White },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(confirmLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfigEditorDialog(
    state: PanelUiState,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onSwitchStartupMode: () -> Unit,
    onRetryLoad: () -> Unit,
    onDismiss: () -> Unit,
) {
    val editor = state.editor ?: return
    var editingEnabled by remember(editor.mode, editor.path, editor.original) { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(top = 38.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.965f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = PanelColors.Card,
                border = BorderStroke(1.dp, PanelColors.BorderStrong.copy(alpha = 0.72f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "编辑运行配置",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                                color = PanelColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = when (editor.mode) {
                                    ConfigFileMode.COMMAND_ARGS -> "当前生效：启动参数模式 · command_args"
                                    ConfigFileMode.CONFIG_TOML -> "当前生效：本地配置模式 · config.toml"
                                    null -> "正在读取生效配置…"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = PanelColors.Accent,
                            )
                        }
                        Surface(
                            onClick = onDismiss,
                            enabled = !editor.busy,
                            modifier = Modifier.size(36.dp),
                            shape = CircleShape,
                            color = PanelColors.CardElevated,
                            border = BorderStroke(1.dp, PanelColors.Border),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Close, "关闭配置编辑器", tint = PanelColors.TextSecondary, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    when {
                        editor.loading -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(color = PanelColors.Accent, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.height(12.dp))
                                Text("正在读取模块当前生效的配置…", style = MaterialTheme.typography.bodyMedium, color = PanelColors.TextSecondary)
                            }
                        }
                        editor.mode == null -> {
                            Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
                                Text(
                                    editor.error ?: "无法读取生效配置",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PanelColors.Error,
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        onClick = onDismiss,
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = PanelColors.CardElevated,
                                        border = BorderStroke(1.dp, PanelColors.BorderStrong),
                                    ) { Box(contentAlignment = Alignment.Center) { Text("关闭", color = PanelColors.TextPrimary) } }
                                    Surface(
                                        onClick = onRetryLoad,
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = PanelColors.Accent,
                                        contentColor = Color(0xFF042F2E),
                                    ) { Box(contentAlignment = Alignment.Center) { Text("重试读取", fontWeight = FontWeight.Bold) } }
                                }
                            }
                        }
                        else -> {
                            Spacer(Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PanelColors.Warning.copy(alpha = 0.075f),
                                border = BorderStroke(1.dp, PanelColors.Warning.copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (editor.mode == ConfigFileMode.COMMAND_ARGS) {
                                        "当前存在 command_args，模块会忽略 config.toml，网络参数由配置服务器下发。下方以图形表单编辑实际生效的启动参数。保存前自动备份，保存后重启核心；含令牌/密钥，请勿截图分享。"
                                    } else {
                                        "当前没有 command_args，模块读取 config.toml。下方以图形表单编辑网络与协议参数。保存前自动备份，保存后由 watchdog 重启核心。文件可能含私钥或令牌，请勿截图分享。"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                                    color = Color(0xFFFDE68A),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                            Spacer(Modifier.height(9.dp))
                            Surface(
                                onClick = {
                                    if (editingEnabled) {
                                        if (!editor.dirty && !editor.busy) editingEnabled = false
                                    } else if (!editor.busy) {
                                        editingEnabled = true
                                    }
                                },
                                enabled = !editor.busy && (editingEnabled || !editor.dirty),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = if (editingEnabled) PanelColors.Accent.copy(alpha = 0.1f) else PanelColors.Warning.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, if (editingEnabled) PanelColors.Accent.copy(alpha = 0.42f) else PanelColors.Warning.copy(alpha = 0.42f)),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                    Text(
                                        if (editingEnabled) "编辑模式已启用 · 点此锁定为只读" else "只读预览 · 编辑已锁定",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (editingEnabled) PanelColors.Accent else PanelColors.Warning,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        if (editingEnabled) {
                                            "当前仅可修改生效的 ${if (editor.mode == ConfigFileMode.COMMAND_ARGS) "command_args" else "config.toml"}；另一份配置保持只读。"
                                        } else {
                                            "点按切换到编辑模式后才能修改当前生效的 ${if (editor.mode == ConfigFileMode.COMMAND_ARGS) "command_args" else "config.toml"}。未切换模式时禁止编辑。"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                        color = PanelColors.TextSecondary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(9.dp))
                            GraphicalConfigEditor(
                                mode = editor.mode,
                                draft = editor.draft,
                                resetKey = editor.original,
                                enabled = editingEnabled && !editor.busy,
                                onDraftChange = onDraftChange,
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            )
                            Spacer(Modifier.height(7.dp))
                            Text(
                                "文件：${editor.path}  ·  " + (if (editingEnabled) "图形化编辑" else "只读预览") + (if (editor.dirty) " · 已修改" else ""),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = if (editor.dirty) PanelColors.Warning else PanelColors.TextMuted,
                            )
                            editor.error?.let {
                                Spacer(Modifier.height(8.dp))
                                Text("保存失败 / 校验未通过：$it", style = MaterialTheme.typography.bodySmall, color = PanelColors.Error)
                            }
                            editor.notice?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(it, style = MaterialTheme.typography.bodySmall, color = PanelColors.Accent)
                            }
                            Spacer(Modifier.height(10.dp))
                            val switchingToToml = editor.mode == ConfigFileMode.COMMAND_ARGS
                            val switchAvailable = if (switchingToToml) editor.tomlExists else editor.canSwitchBackToArgs
                            Surface(
                                onClick = onSwitchStartupMode,
                                enabled = switchAvailable && !editor.busy && !editor.dirty,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = PanelColors.CardElevated,
                                contentColor = PanelColors.Accent,
                                border = BorderStroke(
                                    1.dp,
                                    if (switchAvailable && !editor.busy && !editor.dirty) PanelColors.Accent.copy(alpha = 0.32f) else PanelColors.Border,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = when {
                                            switchingToToml && switchAvailable -> "切换到 config.toml 启动"
                                            !switchingToToml && switchAvailable -> "切回 command_args 启动"
                                            switchingToToml -> "config.toml 不存在，无法切换"
                                            else -> "没有 command_args.bak，保留 config.toml 启动"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (switchAvailable && !editor.busy && !editor.dirty) PanelColors.Accent else PanelColors.TextMuted,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                }
                            }
                            if (editor.dirty) {
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    "有未保存修改：请先保存或重新打开编辑器，再切换启动选项（切换不会写入草稿）。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PanelColors.Warning,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Surface(
                                    onClick = onDismiss,
                                    enabled = !editor.busy,
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = PanelColors.CardElevated,
                                    border = BorderStroke(1.dp, PanelColors.BorderStrong),
                                ) { Box(contentAlignment = Alignment.Center) { Text("取消", style = MaterialTheme.typography.labelLarge, color = PanelColors.TextPrimary) } }
                                Surface(
                                    onClick = onSave,
                                    enabled = editor.canSave && editor.dirty && editingEnabled,
                                    modifier = Modifier.weight(1.3f).height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = PanelColors.Accent,
                                    contentColor = Color(0xFF042F2E),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        if (editor.busy) {
                                            CircularProgressIndicator(color = Color(0xFF042F2E), strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("处理中…", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        } else {
                                            Text(
                                                if (state.runtimeStatus.runningNormally) "保存并重启" else "保存",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "保存会先把原文件备份为同目录的 .panel.bak，再原子替换并重启核心。切换启动选项只重命名 command_args ↔ command_args.bak，不改文件内容并重启核心；切到 config.toml 后，编辑页面显示并编辑当前生效的 config.toml。",
                                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                                color = PanelColors.TextMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}
