package com.congge.easytierpanel.data

import com.congge.easytierpanel.ui.AppLogEntry
import com.congge.easytierpanel.ui.LoadPhase
import com.congge.easytierpanel.ui.PanelReducer
import com.congge.easytierpanel.ui.PanelUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrafficAndNodesTest {
    private val parser = EasyTierJsonParser()

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText(Charsets.UTF_8)

    @Test
    fun byteSize_parsesCliUnitsAndFormatsRates() {
        assertEquals(0L, ByteSize.parse("0 B"))
        assertEquals(512L, ByteSize.parse("512 B"))
        assertEquals((6.61 * 1024).toLong(), ByteSize.parse("6.61 kB"))
        assertEquals((1.5 * 1024 * 1024).toLong(), ByteSize.parse("1.5 MB"))
        assertEquals((2.0 * 1024 * 1024 * 1024).toLong(), ByteSize.parse("2 GiB"))
        assertNull(ByteSize.parse("-"))
        assertNull(ByteSize.parse(""))
        assertNull(ByteSize.parse("garbage"))
        assertNull(ByteSize.parse(null))

        assertEquals("—", ByteSize.formatRate(null))
        assertEquals("0 B/s", ByteSize.formatRate(0.0))
        assertEquals("512 B/s", ByteSize.formatRate(512.0))
        assertEquals("1.50 KB/s", ByteSize.formatRate(1536.0))
        assertEquals("1.00 MB/s", ByteSize.formatRate(1024.0 * 1024.0))
        assertEquals("—", ByteSize.formatLatency(null))
        assertEquals("2.80 ms", ByteSize.formatLatency(2.8))
        assertEquals("114.0 ms", ByteSize.formatLatency(114.0))
        assertNotNull(ByteSize.formatBytes(1024L))
    }

    @Test
    fun totalRates_areAdjacentCounterDeltaOverElapsedSeconds() {
        val previous = StatsTotals(txBytes = 1000, rxBytes = 5000)
        val current = StatsTotals(txBytes = 2300, rxBytes = 7400)
        val rate = TrafficCalculator.totals(previous, current, 2000L)!!
        assertEquals(650.0, rate.uploadBytesPerSec, 0.0001)
        assertEquals(1200.0, rate.downloadBytesPerSec, 0.0001)
        assertNull(TrafficCalculator.totals(null, current, 2000L))
        assertNull(TrafficCalculator.totals(previous, current, 0L))
    }

    @Test
    fun totalRates_counterResetClampsToZeroInsteadOfNegative() {
        val previous = StatsTotals(txBytes = 5000, rxBytes = 7000)
        val reset = StatsTotals(txBytes = 100, rxBytes = 9000)
        val rate = TrafficCalculator.totals(previous, reset, 1000L)!!
        assertEquals(0.0, rate.uploadBytesPerSec, 0.0001)
        assertEquals(2000.0, rate.downloadBytesPerSec, 0.0001)
    }

    @Test
    fun perPeerRates_useParsedByteStringsAndSkipNewOrMissingPeers() {
        val before = listOf(
            PeerInfo(id = "p1", rxBytes = 1000, txBytes = 500),
            PeerInfo(id = "p2", rxBytes = 2000, txBytes = 1000),
            PeerInfo(id = "p3", rxBytes = null, txBytes = 500),
            PeerInfo(id = "p4", rxBytes = 800, txBytes = 900),
        )
        val baseline = TrafficCalculator.baseline(10_000L, StatsTotals(), before)
        val after = listOf(
            PeerInfo(id = "p1", rxBytes = 2600, txBytes = 1300),
            PeerInfo(id = "p2", rxBytes = 100, txBytes = 1000),
            PeerInfo(id = "p3", rxBytes = null, txBytes = 700),
            PeerInfo(id = "p4", rxBytes = 800, txBytes = 700),
            PeerInfo(id = "new", rxBytes = 9000, txBytes = 9000),
        )
        val rates = TrafficCalculator.peers(baseline.peers, after, 2000L)
        assertEquals(400.0, rates["p1"]!!.uploadBytesPerSec, 0.0001)
        assertEquals(800.0, rates["p1"]!!.downloadBytesPerSec, 0.0001)
        assertEquals(0.0, rates["p2"]!!.downloadBytesPerSec, 0.0001)
        assertEquals(0.0, rates["p2"]!!.uploadBytesPerSec, 0.0001)
        assertFalse(rates.containsKey("p3"))
        assertEquals(0.0, rates["p4"]!!.uploadBytesPerSec, 0.0001)
        assertFalse(rates.containsKey("new"))
        assertTrue(TrafficCalculator.peers(null, after, 2000L).isEmpty())
        assertTrue(TrafficCalculator.peers(baseline.peers, after, 0L).isEmpty())
    }

    @Test
    fun perPeerRates_acceptRealHumanReadableFixtureCounters() {
        val peers = parser.parsePeers(fixture("peer.json"))
        val baseline = TrafficCalculator.baseline(1000L, StatsTotals(), peers)
        val updated = peers.map { peer ->
            when (peer.hostname) {
                "Peer-One" -> peer.copy(rxBytes = peer.rxBytes!! + 4096, txBytes = peer.txBytes!! + 2048)
                else -> peer
            }
        }
        val rates = TrafficCalculator.peers(baseline.peers, updated, 2000L)!!
        assertEquals(1024.0, rates["1000000003"]!!.uploadBytesPerSec, 0.001)
        assertEquals(2048.0, rates["1000000003"]!!.downloadBytesPerSec, 0.001)
    }

    @Test
    fun realFixtures_buildPinnedDeduplicatedNodeRows() {
        val node = parser.parseNode(fixture("node.json"))
        val peers = parser.parsePeers(fixture("peer.json"))
        val routes = parser.parseRoutes(fixture("route.json"))
        val totalsRate = TrafficRates(uploadBytesPerSec = 1234.0, downloadBytesPerSec = 5678.0)
        val peerRates = mapOf(
            "1000000003" to TrafficRates(uploadBytesPerSec = 100.0, downloadBytesPerSec = 200.0),
        )
        val rows = NodeListBuilder.build(node, peers, routes, totalsRate, peerRates)
        assertEquals(6, rows.size)
        assertEquals(6, rows.map { it.id }.distinct().size)
        val local = rows.first()
        assertTrue(local.isLocal)
        assertEquals("Phone-Local", local.hostname)
        assertEquals("10.99.0.2/24", local.ipv4Cidr)
        assertEquals(RouteKind.LOCAL, local.route)
        assertEquals("本机", local.routeLabel)
        assertEquals(1234.0, local.uploadBytesPerSec!!, 0.001)
        assertEquals(5678.0, local.downloadBytesPerSec!!, 0.001)
        assertNull(local.latencyMs)
        assertEquals(1, rows.count { it.isLocal })
        // v2.6.4 reports cost="p2p"; hop count comes from route.path_len=1.
        val peerOne = rows.first { it.hostname == "Peer-One" }
        assertEquals(RouteKind.DIRECT, peerOne.route)
        assertEquals("直连", peerOne.routeLabel)
        assertEquals("tcp,tcp6", peerOne.protocol)
        assertEquals(2.80, peerOne.latencyMs!!, 0.001)
        assertEquals(100.0, peerOne.uploadBytesPerSec!!, 0.001)
        assertEquals(200.0, peerOne.downloadBytesPerSec!!, 0.001)
        val publicServer = rows.first { it.hostname == "PublicServer_demo" }
        assertNull(publicServer.ipv4Cidr)
        assertEquals("https-udp", publicServer.protocol)
    }

    @Test
    fun builder_localIsPinned_dedupByIdAndSupportsNumericCostAndRelayHops() {
        val node = NodeInfo(peerId = "self", hostname = "LocalPhone", ipv4Cidr = "10.9.0.1/24")
        val peers = listOf(
            PeerInfo(id = "p-direct-cost", hostname = "CostOne", cidr = "10.9.0.2/24", cost = "1", txBytes = 300, rxBytes = 600),
            PeerInfo(id = "p-relay", hostname = "RelayTwo", cidr = "10.9.0.3/24", cost = "2"),
            PeerInfo(id = "p-self", hostname = "LocalPhone", cidr = "10.9.0.1/24", cost = "Local"),
            PeerInfo(id = "p-direct-cost", hostname = "CostOneDuplicate", cidr = "10.9.0.2/24", cost = "1"),
            PeerInfo(id = "p-hops", hostname = "ViaRelay", cidr = "10.9.0.4/24", cost = "p2p"),
            PeerInfo(id = "p-fallback", hostname = "FallbackDirect", ipv4 = "10.9.0.5", cost = "p2p"),
        )
        val routes = listOf(
            RouteInfo(ipv4 = "10.9.0.4/24", hostname = "ViaRelay", pathLen = 3),
        )
        val totalsRate = TrafficRates(uploadBytesPerSec = 9.0, downloadBytesPerSec = 8.0)
        val peerRates = mapOf(
            "p-direct-cost" to TrafficRates(uploadBytesPerSec = 150.0, downloadBytesPerSec = 300.0),
        )
        val rows = NodeListBuilder.build(node, peers, routes, totalsRate, peerRates)
        assertEquals(listOf("self", "p-direct-cost", "p-relay", "p-hops", "p-fallback"), rows.map { it.id })
        val local = rows.first()
        assertTrue(local.isLocal)
        assertEquals(RouteKind.LOCAL, local.route)
        assertNull(local.protocol)
        assertEquals("CostOne", rows[1].hostname) // duplicate id skipped
        assertEquals(RouteKind.DIRECT, rows[1].route)
        assertEquals(150.0, rows[1].uploadBytesPerSec!!, 0.001)
        assertEquals(300.0, rows[1].downloadBytesPerSec!!, 0.001)
        assertEquals(RouteKind.RELAY, rows[2].route)
        assertEquals("中转", rows[2].route.label)
        assertEquals(RouteKind.RELAY, rows[3].route) // no numeric cost, path_len=3
        assertEquals(RouteKind.DIRECT, rows[4].route) // no route info, p2p fallback
    }

    @Test
    fun nodeMayBeAbsentFromPeers_andNullIdsUseFallbackKey() {
        val node = NodeInfo(peerId = null, hostname = "OnlyLocal", ipv4Cidr = "10.5.0.2/24")
        val peers = listOf(
            PeerInfo(id = null, hostname = "NoIdA", ipv4 = "10.5.0.3", cost = "1"),
            PeerInfo(id = null, hostname = "NoIdA", ipv4 = "10.5.0.3", cost = "1"),
            PeerInfo(id = null, hostname = "NoIdB", ipv4 = "10.5.0.4", cost = "1"),
        )
        val rows = NodeListBuilder.build(node, peers, emptyList(), null, emptyMap())
        assertEquals(3, rows.size)
        assertTrue(rows.first().isLocal)
        assertEquals("OnlyLocal", rows.first().hostname)
        assertEquals(listOf("NoIdA", "NoIdB"), rows.drop(1).map { it.hostname })
        assertNull(rows.first().uploadBytesPerSec)
    }

    @Test
    fun failure_keepsLastGoodDataRowsHistoryAndLogs() {
        val ready = PanelUiState(
            phase = LoadPhase.READY,
            refreshing = false,
            node = NodeInfo(peerId = "self", hostname = "Phone", ipv4Cidr = "10.1.0.2/24"),
            rows = listOf(NodeRow(id = "self", hostname = "Phone", isLocal = true, route = RouteKind.LOCAL)),
            latestRates = TrafficRates(12.0, 34.0),
            trafficHistory = listOf(TrafficSample(1000L, 5000L, 12.0, 34.0)),
            logs = listOf("last good log"),
            lastUpdatedWallMs = 5000L,
        )
        val failed = PanelReducer.pollFailure(ready, "stats show 查询超时（5 秒）", "12:00:02")
        assertEquals(LoadPhase.READY, failed.phase)
        assertEquals(ready.node, failed.node)
        assertEquals(ready.rows, failed.rows)
        assertEquals(ready.latestRates, failed.latestRates)
        assertEquals(ready.trafficHistory, failed.trafficHistory)
        assertEquals(ready.logs, failed.logs)
        assertEquals(5000L, failed.lastUpdatedWallMs)
        assertEquals("stats show 查询超时（5 秒）", failed.errorMessage)
        assertFalse(failed.stable)
        assertEquals(AppLogEntry("12:00:02", "stats show 查询超时（5 秒）"), failed.appErrors.last())
        // Second consecutive failure still keeps the same cached sample.
        val failedAgain = PanelReducer.pollFailure(failed, "stats show 查询超时（5 秒）", "12:00:04")
        assertEquals(ready.trafficHistory, failedAgain.trafficHistory)
        assertEquals(ready.rows, failedAgain.rows)
        assertEquals(2, failedAgain.appErrors.size)
    }

    @Test
    fun failuresWithoutCachedDataChooseSpecificEmptyStates() {
        val initial = PanelUiState()
        val error = PanelReducer.pollFailure(initial, "node 查询失败", "12:00:00")
        assertEquals(LoadPhase.ERROR, error.phase)
        assertFalse(error.hasData)
        val noRoot = PanelReducer.noRoot(initial, "未获得 Root 权限", "12:00:01")
        assertEquals(LoadPhase.NO_ROOT, noRoot.phase)
        val missing = PanelReducer.moduleMissing(initial, "未检测到模块", "12:00:02")
        assertEquals(LoadPhase.MODULE_MISSING, missing.phase)
        // If data was already loaded, even an unavailable module keeps the panel alive with an error bar.
        val ready = initial.copy(phase = LoadPhase.READY, node = NodeInfo(hostname = "Phone"))
        assertEquals(LoadPhase.READY, PanelReducer.moduleMissing(ready, "模块丢失", "12:00:03").phase)
        assertEquals("Phone", PanelReducer.moduleMissing(ready, "模块丢失", "12:00:03").node?.hostname)
    }

    @Test
    fun historyIsCappedAt60_andAppErrorsAt40() {
        var history = emptyList<TrafficSample>()
        for (i in 0 until 75) {
            history = PanelReducer.appendHistory(
                history,
                TrafficSample(i * 2000L, i * 2000L, i.toDouble(), i * 2.0),
            )
        }
        assertEquals(60, history.size)
        assertEquals(15L * 2000L, history.first().atElapsedMs)
        assertEquals(74L * 2000L, history.last().atElapsedMs)

        var state = PanelUiState()
        for (i in 0 until 55) state = PanelReducer.recordError(state, "error-$i", "12:00:$i")
        assertEquals(40, state.appErrors.size)
        assertEquals("error-15", state.appErrors.first().message)
        assertEquals("error-54", state.appErrors.last().message)
    }

    @Test
    fun logRedaction_masksConfigServerTokenAndPeerResolveIdentifier() {
        val line = """INFO server="tcp://et-web.console.easytier.net:22020/etk_TESTTOKEN0123456789abcdef" peer=https://api.console.easytier.net/api/v1/peer-resolve/user/0123456789abcdef0123456789abcdef01234567"""
        val safe = EasyTierRepository.redactLogLine(line)
        assertFalse(safe.contains("TESTTOKEN0123"))
        assertFalse(safe.contains("0123456789abcdef0123"))
        assertTrue(safe.contains("etk_••••••"))
        assertTrue(safe.contains("peer-resolve/user/••••••"))
        assertTrue(safe.contains("et-web.console.easytier.net:22020"))
        assertEquals("plain INFO line", EasyTierRepository.redactLogLine("plain INFO line"))
    }
}
