package com.congge.easytierpanel.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.congge.easytierpanel.data.NodeInfo
import com.congge.easytierpanel.data.NodeRow
import com.congge.easytierpanel.data.PeerCenterNode
import com.congge.easytierpanel.data.RouteKind
import com.congge.easytierpanel.data.StatsTotals
import com.congge.easytierpanel.data.TrafficRates
import com.congge.easytierpanel.data.TrafficSample
import com.congge.easytierpanel.data.ModuleRuntimeStatus
import com.congge.easytierpanel.ui.theme.EasyTierPanelTheme
import kotlin.math.abs
import kotlin.math.sin

/** Preview-only fake data; never touches libsu, the CLI, or the network. */
private object PreviewData {
    private val node = NodeInfo(
        peerId = "1000000001",
        hostname = "Phone-Local",
        ipv4Cidr = "10.99.0.2/24",
        instId = "11111111-2222-4333-8444-555555555555",
        instanceName = "demo-net",
        networkName = "demo-net",
        version = "2.6.4-8428a89d",
        udpNatType = 3,
        tcpNatType = 3,
        publicIps = listOf("203.0.113.10", "2001:db8::10"),
        listeners = listOf("tcp://0.0.0.0:36671", "udp://0.0.0.0:45196", "quic://0.0.0.0:41633"),
    )

    private val history: List<TrafficSample> = (0 until 48).map { i ->
        val t = i / 3.0
        val upload = 1600.0 + 1450.0 * (1 + sin(t * 0.72)) + 420.0 * abs(sin(t * 0.19))
        val download = 4300.0 + 3100.0 * (1 + sin(t * 0.48 + 1.3)) + 850.0 * abs(sin(t * 0.31))
        TrafficSample(
            atElapsedMs = i * 2000L,
            atWallMillis = 1_797_263_400_000L + i * 2000L,
            uploadBytesPerSec = upload,
            downloadBytesPerSec = download,
        )
    }

    val ready = PanelUiState(
        phase = LoadPhase.READY,
        refreshing = false,
        runtimeStatus = ModuleRuntimeStatus(moduleEnabled = true, coreRunning = true),
        node = node,
        rows = listOf(
            NodeRow(
                id = node.peerId, hostname = node.hostname, ipv4Cidr = node.ipv4Cidr,
                route = RouteKind.LOCAL, isLocal = true,
                uploadBytesPerSec = history.last().uploadBytesPerSec,
                downloadBytesPerSec = history.last().downloadBytesPerSec,
                natType = "FullCone", version = node.version,
            ),
            NodeRow(
                id = "1000000003", hostname = "Peer-One", ipv4Cidr = "10.99.0.1/24",
                route = RouteKind.DIRECT, protocol = "tcp,tcp6", latencyMs = 2.8,
                uploadBytesPerSec = 540.0, downloadBytesPerSec = 1260.0,
                natType = "FullCone", version = "2.6.4-8428a89d~",
            ),
            NodeRow(
                id = "1000000004", hostname = "Phone-Second", ipv4Cidr = "10.99.0.3/24",
                route = RouteKind.DIRECT, protocol = "udp6,udp", latencyMs = 72.4,
                uploadBytesPerSec = 0.0, downloadBytesPerSec = 320.0,
                natType = "Symmetric", version = "2.6.4-8428a89d",
            ),
            NodeRow(
                id = "1000000005", hostname = "Peer-Three", ipv4Cidr = "10.99.0.4/24",
                route = RouteKind.RELAY, protocol = "udp,udp6", latencyMs = 114.0,
                uploadBytesPerSec = 218.0, downloadBytesPerSec = 1180.0,
                natType = "SymmetricEasyInc", version = "2.6.4-8428a89d~",
            ),
            NodeRow(
                id = "1000000002", hostname = "PublicServer_demo", ipv4Cidr = null,
                route = RouteKind.DIRECT, protocol = "https-udp", latencyMs = 35.98,
                uploadBytesPerSec = 74.0, downloadBytesPerSec = 92.0,
                natType = "PortRestricted", version = "2.6.4-41ae2ba3",
            ),
            NodeRow(
                id = "1000000006", hostname = "relay-demo", ipv4Cidr = "198.51.100.1/24",
                route = RouteKind.RELAY, protocol = "udp", latencyMs = 37.5,
                uploadBytesPerSec = 0.0, downloadBytesPerSec = 0.0,
                natType = "NoPat", version = "2.7.0-4ae9deb7",
            ),
        ),
        peerCenters = listOf(
            PeerCenterNode("1000000005", "Peer-Three", "10.99.0.4/24", listOf("1000000001", "1000000003")),
            PeerCenterNode("1000000003", "Peer-One", "10.99.0.1/24", listOf("1000000001")),
        ),
        totals = StatsTotals(txBytes = 184_120, rxBytes = 693_450),
        latestRates = TrafficRates(history.last().uploadBytesPerSec, history.last().downloadBytesPerSec),
        trafficHistory = history,
        logs = listOf(
            "2026-12-14T15:49:00.166Z  INFO CORE::INSTANCE: [11111111] tun device ready dev=\"tun0\"",
            "2026-12-14T15:49:13.303Z  INFO CORE::INSTANCE::CONNECTION: new peer added peer_id=1000000003",
            "2026-12-14T15:49:14.112Z  INFO CORE::INSTANCE::CONNECTION: new peer added peer_id=1000000005",
        ),
        appErrors = listOf(AppLogEntry("23:55:42", "示例：stats show 查询超时（5 秒）")),
        lastUpdatedWallMs = history.last().atWallMillis,
    )
}

@Preview(name = "在线 · 深色手机", showBackground = true, widthDp = 411, heightDp = 1000, backgroundColor = 0xFF0B1220)
@Composable
private fun PreviewReady() {
    EasyTierPanelTheme {
        EasyTierPanelScreen(state = PreviewData.ready, onRefresh = {}, onRetry = {}, onLoadVpnPortal = {})
    }
}

@Preview(name = "失败保留旧数据", showBackground = true, widthDp = 411, heightDp = 1000, backgroundColor = 0xFF0B1220)
@Composable
private fun PreviewRetainedError() {
    val failed = PanelReducer.recordError(
        PreviewData.ready.copy(errorMessage = "stats show 查询超时（5 秒）", refreshing = false),
        "stats show 查询超时（5 秒）",
        "23:56:02",
    )
    EasyTierPanelTheme {
        EasyTierPanelScreen(state = failed, onRefresh = {}, onRetry = {}, onLoadVpnPortal = {})
    }
}

@Preview(name = "等待 Root 授权", showBackground = true, widthDp = 411, heightDp = 800, backgroundColor = 0xFF0B1220)
@Composable
private fun PreviewRootWaiting() {
    EasyTierPanelTheme {
        EasyTierPanelScreen(state = PanelUiState(), onRefresh = {}, onRetry = {}, onLoadVpnPortal = {})
    }
}

@Preview(name = "未获得 Root", showBackground = true, widthDp = 411, heightDp = 800, backgroundColor = 0xFF0B1220)
@Composable
private fun PreviewNoRoot() {
    EasyTierPanelTheme {
        EasyTierPanelScreen(
            state = PanelUiState(
                phase = LoadPhase.NO_ROOT,
                refreshing = false,
                errorMessage = "未获得 Root 权限，请在 Magisk 中允许本应用",
            ),
            onRefresh = {},
            onRetry = {},
            onLoadVpnPortal = {},
        )
    }
}

@Preview(name = "模块不存在", showBackground = true, widthDp = 411, heightDp = 800, backgroundColor = 0xFF0B1220)
@Composable
private fun PreviewModuleMissing() {
    EasyTierPanelTheme {
        EasyTierPanelScreen(
            state = PanelUiState(
                phase = LoadPhase.MODULE_MISSING,
                refreshing = false,
                errorMessage = "未检测到 EasyTier Magisk 模块或 easytier-cli",
            ),
            onRefresh = {},
            onRetry = {},
            onLoadVpnPortal = {},
        )
    }
}
