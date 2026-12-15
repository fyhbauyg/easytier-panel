package com.congge.easytierpanel.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.congge.easytierpanel.BuildConfig
import com.congge.easytierpanel.data.VpnPortalInfo
import com.congge.easytierpanel.data.UpdateManager
import com.congge.easytierpanel.data.UpdateUiState
import com.congge.easytierpanel.ui.theme.PanelColors
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun EventLogDialog(
    logs: List<String>,
    appErrors: List<AppLogEntry>,
    logError: String?,
    onExportLogs: () -> Unit,
    onDismiss: () -> Unit,
) {
    val visibleLogs = logs.filter { it.isNotBlank() }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        delay(180)
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) listState.scrollToItem(total - 1)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(20.dp),
            color = PanelColors.Card,
            border = BorderStroke(1.dp, PanelColors.BorderStrong),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                DialogHeader(
                    title = "事件日志",
                    subtitle = "模块 log.log 末尾 100 行 + 应用内错误 · 支持导出",
                    onDismiss = onDismiss,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 11.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        onClick = onExportLogs,
                        shape = RoundedCornerShape(10.dp),
                        color = PanelColors.Accent.copy(alpha = 0.12f),
                        contentColor = PanelColors.Accent,
                        border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.30f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.FileDownload, null, tint = PanelColors.Accent, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("导出日志", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                DialogDivider()
                logError?.let { error ->
                    Text(
                        text = "日志读取失败，当前显示上一次内容：$error",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelColors.Warning.copy(alpha = 0.10f))
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    )
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    item(key = "module-header") {
                        SectionCaption("模块日志", "${visibleLogs.size} 行")
                    }
                    if (visibleLogs.isEmpty()) {
                        item(key = "module-empty") {
                            Text(
                                text = "暂无模块日志",
                                style = MaterialTheme.typography.bodySmall,
                                color = PanelColors.TextMuted,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        itemsIndexed(visibleLogs, key = { index, _ -> "log-$index" }) { _, line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                ),
                                color = when {
                                    line.contains("ERROR", ignoreCase = true) -> PanelColors.Error
                                    line.contains("WARN", ignoreCase = true) -> PanelColors.Warning
                                    else -> PanelColors.TextSecondary
                                },
                            )
                        }
                    }
                    item(key = "app-header") {
                        Spacer(Modifier.height(10.dp))
                        SectionCaption("应用内错误", "${appErrors.size} 条")
                    }
                    if (appErrors.isEmpty()) {
                        item(key = "app-empty") {
                            Text(
                                text = "暂无应用内错误",
                                style = MaterialTheme.typography.bodySmall,
                                color = PanelColors.TextMuted,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        // A timestamp + data-class hash is not unique: two identical failures in one second
                        // produced duplicate LazyColumn keys and crashed the log dialog. Position is unique.
                        itemsIndexed(appErrors.asReversed(), key = { index, _ -> appErrorItemKey(index) }) { _, entry ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = entry.timeLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                    ),
                                    color = PanelColors.Accent,
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    text = entry.message,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                    ),
                                    color = Color(0xFFFCA5A5),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun appErrorItemKey(index: Int): String = "app-error-$index"

@Composable
fun VpnPortalDialog(
    state: PanelUiState,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(20.dp),
            color = PanelColors.Card,
            border = BorderStroke(1.dp, PanelColors.BorderStrong),
        ) {
            Column {
                DialogHeader(
                    title = "VPN 门户配置",
                    subtitle = "只读查询 · easytier-cli vpn-portal",
                    onDismiss = onDismiss,
                )
                DialogDivider()
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    val portal = state.vpnPortal
                    when {
                        state.vpnLoading && portal == null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CircularProgressIndicator(
                                    color = PanelColors.Accent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "正在读取 VPN 门户状态…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PanelColors.TextSecondary,
                                )
                            }
                        }
                        state.vpnError != null && portal == null -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = PanelColors.Warning,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "无法读取 VPN 门户状态",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PanelColors.TextPrimary,
                                    )
                                    Text(
                                        state.vpnError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PanelColors.TextSecondary,
                                    )
                                }
                            }
                        }
                        portal != null -> VpnPortalContent(portal)
                        else -> Text(
                            "暂无 VPN 门户数据",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PanelColors.TextSecondary,
                        )
                    }
                    state.vpnError?.let { error ->
                        if (portal != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "本次刷新失败，显示上次结果：$error",
                                style = MaterialTheme.typography.bodySmall,
                                color = PanelColors.Warning,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "仅展示状态，不提供启停或配置修改。",
                            style = MaterialTheme.typography.labelSmall,
                            color = PanelColors.TextMuted,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            onClick = onRetry,
                            enabled = !state.vpnLoading,
                            shape = RoundedCornerShape(10.dp),
                            color = PanelColors.Accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, PanelColors.Accent.copy(alpha = 0.24f)),
                            contentColor = PanelColors.Accent,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (state.vpnLoading) {
                                    CircularProgressIndicator(
                                        color = PanelColors.Accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp),
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "重新读取",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VpnPortalContent(portal: VpnPortalInfo) {
    val started = portal.isStarted
    val tint = if (started) PanelColors.Upload else PanelColors.Warning
    val typeName = portal.vpnType?.takeIf { it.isNotBlank() }?.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
    } ?: "VPN"
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tint.copy(alpha = 0.095f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(tint.copy(alpha = 0.13f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Hub,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (started) "门户已启动" else "门户未启动",
                    style = MaterialTheme.typography.titleSmall,
                    color = tint,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "$typeName · 已连接客户端 ${portal.connectedClients ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PanelColors.TextSecondary,
                )
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    portal.clientConfig?.takeIf { it.isNotBlank() }?.let { config ->
        Text(
            text = if (started) "客户端配置（敏感字段已掩码）" else "模块返回信息",
            style = MaterialTheme.typography.labelMedium,
            color = PanelColors.TextSecondary,
        )
        Spacer(Modifier.height(7.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PanelColors.Background,
            border = BorderStroke(1.dp, PanelColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = config,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                ),
                color = if (started) PanelColors.TextPrimary else Color(0xFFFDE68A),
                modifier = Modifier.padding(13.dp),
            )
        }
    }
}

@Composable
fun AboutDialog(
    onDismiss: () -> Unit,
    update: UpdateUiState = UpdateUiState(),
    onCheckUpdate: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(max = 700.dp),
            shape = RoundedCornerShape(20.dp),
            color = PanelColors.Card,
            border = BorderStroke(1.dp, PanelColors.BorderStrong),
        ) {
            Column {
                DialogHeader(
                    title = "关于 EasyTier 面板",
                    subtitle = "版本 ${BuildConfig.VERSION_NAME} · 本机监控与控制",
                    onDismiss = onDismiss,
                )
                DialogDivider()
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(PanelColors.Accent, Color(0xFF38BDF8), PanelColors.Download)
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Hub,
                            contentDescription = null,
                            tint = Color(0xFF06131F),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "EasyTier 面板",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = PanelColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "实时网络监控 · 设备详情 · 模块控制",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PanelColors.TextSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    AboutParagraph(
                        "这是一个独立的本地面板，不是 EasyTier 官方发布。界面参考官方 EasyTier Android App 与 Pro 运行状态页，使用 Kotlin / Jetpack Compose 独立实现，未使用官方 Logo。",
                    )
                    Spacer(Modifier.height(11.dp))
                    AboutParagraph(
                        "数据通过 libsu 申请 Root 后调用本机 Magisk 模块的 easytier-cli，读取模块日志末尾 100 行。点击节点可查看 Node / Peer / Route / Proxy / ACL 详情；远端节点只展示本机可见摘要。首页和节点表显示 NAT 等级，节点表提供独立丢包率列。仅前台采样，三点菜单 → 设置可调实时刷新间隔 16–5000 ms、曲线采样点 10–2000，并可逐项开关设备卡片、速率曲线、操作按钮、节点表各列与控制卡片。",
                    )
                    Spacer(Modifier.height(11.dp))
                    AboutParagraph(
                        "启停控制需要二次确认：禁用网络/断开通过 Magisk disable 标志停止模块并断开全部节点，启用后由模块 watchdog 恢复。配置编辑器打开时为只读预览，必须点“切换到编辑模式”后才能修改当前生效文件，另一份配置始终只读；保存前自动备份 .panel.bak、原子替换并重启核心。可一键切换启动项 command_args ↔ command_args.bak，切换只重命名文件并重启，不改文件内容。官方 EasyTier 项目及其前端代码遵循 LGPL-3.0，本项目未复制官方前端资源。",
                    )
                    Spacer(Modifier.height(11.dp))
                    AboutParagraph(
                        "模块与网络控制卡片的导入 config.toml 与导出 config.toml 只针对模块配置文件，不读取或替换 command_args。导入沿用 TOML 校验并自动备份原文件；当前使用 command_args 时导入的配置需切换启动项后生效。日志导出位于事件日志弹窗，内容为脱敏模块日志与面板应用内错误。",
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateManager.REPO_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = PanelColors.CardElevated,
                        border = BorderStroke(1.dp, PanelColors.Border),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                            Text("项目仓库", style = MaterialTheme.typography.labelMedium, color = PanelColors.TextSecondary)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                UpdateManager.REPO_URL,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = PanelColors.Accent,
                                textDecoration = TextDecoration.Underline,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = PanelColors.CardElevated,
                        border = BorderStroke(1.dp, PanelColors.Border),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
                            Text("在线更新", style = MaterialTheme.typography.labelMedium, color = PanelColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            val info = update.info
                            val summary = when {
                                update.downloading -> "正在下载 v${info?.version.orEmpty()}  ${update.progress}%"
                                update.checking -> "正在检查更新…"
                                update.status != null -> update.status
                                info != null -> "发现新版本 v${info.version}"
                                else -> "当前版本 v${BuildConfig.VERSION_NAME} · 通过 GitHub Releases 检查更新"
                            }
                            Text(summary, style = MaterialTheme.typography.bodySmall, color = PanelColors.TextSecondary)
                            if (update.downloading) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { update.progress.coerceIn(0, 100) / 100f },
                                    modifier = Modifier.fillMaxWidth().height(5.dp),
                                    color = PanelColors.Accent,
                                    trackColor = PanelColors.Border,
                                )
                            }
                            if (!info?.notes.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    info?.notes.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 17.sp),
                                    color = PanelColors.TextSecondary,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            update.error?.let { err ->
                                Spacer(Modifier.height(5.dp))
                                Text(err, style = MaterialTheme.typography.labelSmall, color = PanelColors.Error)
                            }
                            Spacer(Modifier.height(9.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    onClick = onCheckUpdate,
                                    enabled = !update.checking && !update.downloading,
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = PanelColors.Background,
                                    border = BorderStroke(1.dp, PanelColors.BorderStrong),
                                ) { Box(contentAlignment = Alignment.Center) { Text("检查更新", style = MaterialTheme.typography.labelMedium, color = PanelColors.TextPrimary) } }
                                if (info != null) {
                                    Surface(
                                        onClick = onDownloadUpdate,
                                        enabled = !update.downloading && !update.checking && info.apkUrl.isNotBlank(),
                                        modifier = Modifier.weight(1f).height(38.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = PanelColors.Accent,
                                        contentColor = Color(0xFF042F2E),
                                    ) { Box(contentAlignment = Alignment.Center) { Text(if (update.downloading) "下载中…" else "立即更新", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) } }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        color = PanelColors.Accent,
                        contentColor = Color(0xFF042F2E),
                    ) {
                        Text(
                            "知道了",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 34.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateAvailableDialog(
    update: UpdateUiState,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val info = update.info ?: return
    if (!update.dialogVisible) return
    val context = LocalContext.current
    Dialog(onDismissRequest = { if (!update.downloading) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = PanelColors.Card,
            border = BorderStroke(1.dp, PanelColors.BorderStrong),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text("发现新版本 v${info.version}", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = PanelColors.TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(5.dp))
                Text("当前版本 v${BuildConfig.VERSION_NAME} · 最新版本 v${info.version}", style = MaterialTheme.typography.bodySmall, color = PanelColors.Accent)
                if (info.notes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(info.notes, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp), color = PanelColors.TextSecondary, maxLines = 10, overflow = TextOverflow.Ellipsis)
                }
                if (update.downloading) {
                    Spacer(Modifier.height(13.dp))
                    LinearProgressIndicator(
                        progress = { update.progress.coerceIn(0, 100) / 100f },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = PanelColors.Accent,
                        trackColor = PanelColors.Border,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("正在下载  ${update.progress}%", style = MaterialTheme.typography.labelMedium, color = PanelColors.TextSecondary)
                }
                update.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = PanelColors.Error)
                }
                Spacer(Modifier.height(14.dp))
                if (!info.pageUrl.isBlank()) {
                    Surface(
                        onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.pageUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                        enabled = !update.downloading,
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Transparent,
                    ) { Text("打开发布页", style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline), color = PanelColors.Accent, modifier = Modifier.padding(horizontal = 3.dp, vertical = 6.dp)) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = onDismiss,
                        enabled = !update.downloading,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = PanelColors.CardElevated,
                        border = BorderStroke(1.dp, PanelColors.BorderStrong),
                    ) { Box(contentAlignment = Alignment.Center) { Text("以后再说", color = if (update.downloading) PanelColors.TextMuted else PanelColors.TextPrimary, style = MaterialTheme.typography.labelLarge) } }
                    Surface(
                        onClick = onUpdate,
                        enabled = !update.downloading && info.apkUrl.isNotBlank(),
                        modifier = Modifier.weight(1.2f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = PanelColors.Accent,
                        contentColor = Color(0xFF042F2E),
                    ) { Box(contentAlignment = Alignment.Center) { Text(if (update.downloading) "下载中…" else "立即更新", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) } }
                }
                if (info.apkUrl.isBlank()) {
                    Spacer(Modifier.height(7.dp))
                    Text("最新 Release 没有 APK 资产，请打开发布页下载。", style = MaterialTheme.typography.labelSmall, color = PanelColors.Warning)
                }
            }
        }
    }
}

@Composable
private fun AboutParagraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
        color = PanelColors.TextSecondary,
        textAlign = TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DialogHeader(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PanelColors.TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = PanelColors.TextSecondary,
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onDismiss,
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = PanelColors.CardElevated,
            contentColor = PanelColors.TextSecondary,
            border = BorderStroke(1.dp, PanelColors.Border),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun DialogDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PanelColors.Border)
    )
}

@Composable
private fun SectionCaption(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = PanelColors.Accent,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelSmall,
            color = PanelColors.TextMuted,
        )
    }
}
