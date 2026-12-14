package com.congge.easytierpanel.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixtures under src/test/resources/fixtures were captured from a real v2.6.4 Magisk
 * module over adb. Tokens, keys, hostnames and addresses were redacted/anonymized; the
 * JSON schema, nullable/dash values and traffic counters are the captured ones.
 */
class FixtureParserTest {
    private val parser = EasyTierJsonParser()

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "missing fixture $name" }
            .readText(Charsets.UTF_8)

    @Test
    fun nodeFixture_mapsObservedFieldsAndDropsSecrets() {
        val node = parser.parseNode(fixture("node.json"))
        assertEquals("1000000001", node.peerId)
        assertEquals("Phone-Local", node.hostname)
        assertEquals("10.99.0.2/24", node.ipv4Cidr)
        assertEquals("10.99.0.2", node.virtualIpv4)
        assertEquals("11111111-2222-4333-8444-555555555555", node.instId)
        assertEquals("11111111", node.shortId)
        assertEquals("2.6.4-8428a89d", node.version)
        assertEquals(3, node.udpNatType)
        assertEquals(3, node.tcpNatType)
        assertEquals("FullCone", node.udpNatLabel)
        assertEquals("FullCone", node.tcpNatLabel)
        assertEquals(4479, node.minPort)
        assertEquals(4479, node.maxPort)
        assertEquals("1797263343", node.lastUpdateTime)
        assertEquals(true, node.featureFlags["kcp_input"])
        assertEquals(true, node.featureFlags["need_p2p"])
        assertEquals(false, node.featureFlags["avoid_relay_data"])
        assertEquals(listOf("203.0.113.10", "2001:db8::10"), node.publicIps)
        assertEquals(8, node.listeners.size)
        assertEquals("demo-net", node.instanceName)
        assertEquals("demo-net", node.networkName)
        assertEquals("demo-net", node.resolvedNetworkName)
        // The raw captured config carried an embedded TOML private key; only safe
        // metadata is represented in NodeInfo, and the shipped fixture is redacted.
        assertTrue(fixture("node.json").contains("local_private_key = \\\"REDACTED\\\""))
        assertTrue(fixture("node.json").contains("REDACTED_PEER_RESOLVE_TOKEN"))
    }

    @Test
    fun networkName_fallbackOrderIsNetworkNameThenInstanceNameThenDefault() {
        val config = """
            hostname = "demo"
            instance_name = "instance-foo"
            instance_id = "11111111-2222-4333-8444-555555555555"
            [network_identity]
            network_name = "mesh-home"
            network_secret = "dummy"
        """.trimIndent()
        val node = parser.parseNode(
            """{"peer_id": 42, "hostname":"demo", "ipv4_addr":"10.0.0.2/24", "config":${JsonPrimitive(config)}}"""
        )
        assertEquals("mesh-home", parser.extractNetworkName(config))
        assertEquals("instance-foo", parser.extractInstanceName(config))
        assertEquals("mesh-home", node.networkName)
        assertEquals("mesh-home", node.resolvedNetworkName)

        val withoutNetworkName = node.copy(networkName = null)
        assertEquals("instance-foo", withoutNetworkName.resolvedNetworkName)
        val bare = node.copy(networkName = null, instanceName = null)
        assertEquals("default", bare.resolvedNetworkName)
        assertEquals("42", bare.shortId) // falls back to peer_id when inst_id is absent
        assertEquals("—", NodeInfo().shortId)
        assertEquals("10.0.0.2", bare.virtualIpv4)

        val toml = "instance_name = \"foo\"\n[network_identity]\nnetwork_name = 'toml-net'\n"
        assertEquals("toml-net", parser.extractNetworkName(toml))
        assertNull(parser.extractNetworkName("hostname = \"foo\""))
    }

    @Test
    fun peerFixture_parsesCostsBytesLatencyAndNullableDashValues() {
        val peers = parser.parsePeers(fixture("peer.json"))
        assertEquals(6, peers.size)
        val local = peers.first()
        assertEquals("1000000001", local.id)
        assertEquals("Phone-Local", local.hostname)
        assertEquals("Local", local.cost)
        assertTrue(local.isLocal)
        assertEquals("FullCone", local.natType)
        assertNull(local.latMs)
        assertNull(local.lossRate)
        assertNull(local.rxBytes)
        assertNull(local.txBytes)
        assertNull(local.tunnelProto)

        val direct = peers.first { it.hostname == "Peer-One" }
        assertEquals("1000000003", direct.id)
        assertEquals("10.99.0.1/24", direct.cidr)
        assertEquals("10.99.0.1", direct.ipv4)
        assertEquals("p2p", direct.cost)
        assertEquals(2.80, direct.latMs!!, 0.001)
        assertEquals(0.0, direct.lossRate!!, 0.001)
        assertEquals(ByteSize.parse("5.46 kB"), direct.rxBytes)
        assertEquals(ByteSize.parse("4.95 kB"), direct.txBytes)
        assertEquals("tcp,tcp6", direct.tunnelProto)
        assertEquals("2.6.4-8428a89d~", direct.version)

        val server = peers.first { it.hostname == "PublicServer_demo" }
        assertNull(server.cidr)
        assertNull(server.ipv4)
        assertTrue(peers.any { it.tunnelProto == "https-udp" && it.natType == "PortRestricted" })
    }

    @Test
    fun routeAndPeerCenterFixtures_areParsedWithoutInventingFields() {
        val routes = parser.parseRoutes(fixture("route.json"))
        assertEquals(6, routes.size)
        val localRoute = routes.first()
        assertEquals("Phone-Local", localRoute.hostname)
        assertEquals("Local", localRoute.nextHopHostname)
        assertNull(localRoute.nextHopIpv4)
        assertEquals(0, localRoute.pathLen)
        assertNotNull(routes.firstOrNull { it.hostname == "Peer-One" && it.pathLen == 1 })

        val centers = parser.parsePeerCenters(fixture("peer-center.json"))
        assertTrue(centers.size >= 6)
        val center = centers.first { it.nodeId == "1000000005" }
        assertEquals("Peer-Three", center.hostname)
        assertEquals("10.99.0.4/24", center.ipv4)
        assertTrue(center.directPeerIds.contains("1000000001"))
    }

    @Test
    fun statsFixture_sumsOnlyExactTrafficCounterNames() {
        val totals = parser.parseStats(fixture("stats.json"))
        // Live v2.6.4 capture: one tagged cumulative RX sample (464) and TX sample (0).
        assertEquals(0L, totals.txBytes)
        assertEquals(464L, totals.rxBytes)
    }

    @Test
    fun stats_sumsMultipleTaggedSeriesAndIgnoresSubstringNames() {
        val raw = """
            [
              {"name":"traffic_bytes_tx","value":100,"labels":{"network_name":"a"}},
              {"name":"traffic_bytes_tx","value":"250","labels":{"network_name":"b","dst_peer_id":"9"}},
              {"name":"traffic_bytes_rx","value":1000,"labels":{"network_name":"a"}},
              {"name":"traffic_bytes_rx","value":234,"labels":{"network_name":"b"}},
              {"name":"traffic_control_bytes_tx","value":99999,"labels":{}},
              {"name":"traffic_bytes_rx_by_instance","value":88888,"labels":{}},
              {"name":"compression_bytes_tx_after","value":77777,"labels":{}},
              {"name":"traffic_bytes_tx","value":-5,"labels":{"bad":true}}
            ]
        """.trimIndent()
        assertEquals(StatsTotals(txBytes = 350L, rxBytes = 1234L), parser.parseStats(raw))
        assertEquals(StatsTotals(), parser.parseStats("[]"))
    }

    @Test
    fun multiInstanceWrappers_pickFirstResultForEveryCommand() {
        fun wrapped(result: kotlinx.serialization.json.JsonElement, name: String = "first") =
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("instance_id", "11111111-1111-1111-1111-111111111111")
                        put("instance_name", name)
                        put("result", result)
                    }
                )
                add(
                    buildJsonObject {
                        put("instance_id", "22222222-2222-2222-2222-222222222222")
                        put("instance_name", "second")
                        put("result", JsonArray(emptyList()))
                    }
                )
            }.toString()

        val nodeRaw = fixture("node.json")
        val peersRaw = fixture("peer.json")
        val routesRaw = fixture("route.json")
        val centersRaw = fixture("peer-center.json")
        val statsRaw = fixture("stats.json")
        assertEquals("Phone-Local", parser.parseNode(wrapped(Json.parseToJsonElement(nodeRaw))).hostname)
        assertEquals(6, parser.parsePeers(wrapped(Json.parseToJsonElement(peersRaw))).size)
        assertEquals(6, parser.parseRoutes(wrapped(Json.parseToJsonElement(routesRaw))).size)
        assertEquals(
            parser.parsePeerCenters(centersRaw),
            parser.parsePeerCenters(wrapped(Json.parseToJsonElement(centersRaw))),
        )
        assertEquals(StatsTotals(0, 464), parser.parseStats(wrapped(Json.parseToJsonElement(statsRaw))))
        // The wrapper's instance_name is metadata; the parsed domain object comes from result.
        assertEquals("Phone-Local", parser.parseNode(wrapped(Json.parseToJsonElement(nodeRaw), "first")).hostname)
    }

    @Test
    fun nullMissingAndDashFieldsRemainNullable() {
        val node = parser.parseNode("{}")
        assertNull(node.peerId)
        assertNull(node.hostname)
        assertNull(node.ipv4Cidr)
        assertEquals("default", node.resolvedNetworkName)
        assertEquals("—", node.shortId)

        val peers = parser.parsePeers(
            """[{}, {"id":123,"hostname":null,"cost":2,"lat_ms":"-","loss_rate":"-","rx_bytes":"-","tx_bytes":null,"nat_type":""}]"""
        )
        assertEquals(2, peers.size)
        assertNull(peers[0].id)
        assertEquals("123", peers[1].id)
        assertEquals("2", peers[1].cost)
        assertNull(peers[1].hostname)
        assertNull(peers[1].latMs)
        assertNull(peers[1].lossRate)
        assertNull(peers[1].rxBytes)
        assertNull(peers[1].txBytes)
        assertNull(peers[1].natType)
        assertNull(peers[1].tunnelProto)

        assertEquals(1, parser.parsePeers("""{"id":"solo","hostname":"One"}""").size)
        assertEquals(1, parser.parseRoutes("""[{}]""").size)
    }

    @Test
    fun vpnPortal_notStartedFixtureAndSensitiveKeyMasking() {
        val stopped = parser.parseVpnPortal(
            """{"vpn_type":"wireguard","client_config":"ERROR: Wireguard VPN Portal Not Started","connected_clients":[]}"""
        )
        assertFalse(stopped.isStarted)
        assertEquals("wireguard", stopped.vpnType)
        assertEquals(0, stopped.connectedClients)
        assertTrue(stopped.clientConfig!!.startsWith("ERROR:"))

        val started = parser.parseVpnPortal(
            """
            {"vpn_type":"wireguard","connected_clients":[{"name":"phone"}],
             "client_config":"[Interface]\nPrivateKey = SUPER_SECRET\nAddress = 10.0.0.9/32\n\n[Peer]\nPresharedKey = ALSO_SECRET\nPublicKey = visible\nEndpoint = 203.0.113.10:51820"}
            """.trimIndent()
        )
        assertTrue(started.isStarted)
        assertEquals(1, started.connectedClients)
        assertFalse(started.clientConfig!!.contains("SUPER_SECRET"))
        assertFalse(started.clientConfig!!.contains("ALSO_SECRET"))
        assertTrue(started.clientConfig!!.contains("PrivateKey = ••••••••"))
        assertTrue(started.clientConfig!!.contains("PublicKey = visible"))
    }

    @Test
    fun detailFixtures_parseProxyAclAndMaskedConnectors() {
        assertEquals("[]", parser.parseProxies(fixture("proxy.json")))

        val connectors = parser.parseConnectors(fixture("connectors.json"))
        assertEquals(1, connectors.size)
        assertEquals(0, connectors[0].statusCode)
        val url = connectors[0].displayUrl!!
        assertTrue(url.startsWith("https://api.console.easytier.net/api/v1/peer-resolve/user/"))
        assertTrue(url.endsWith("••••••"))
        assertFalse(url.contains("0123456789abcdef0123456789abcdef"))

        val acl = parser.parseAcl(fixture("acl.json"))
        assertEquals(0, acl.rulesCount)
        assertEquals(0, acl.trackedConnections)
        assertEquals(1024L, acl.cacheMaxSize)
        assertEquals(0L, acl.cacheSize)
        assertTrue(acl.sanitizedJson.contains("\"CacheMaxSize\""))
        // Pretty printing keeps the sanitized runtime facts readable.
        assertTrue(acl.sanitizedJson.contains("\n"))
    }

    @Test
    fun detailSummary_normalizesNumericNatAndMasksProxyTokens() {
        assertEquals("SymmetricEasyInc", NodeInfo.natTypeLabel(7))
        assertEquals("PortRestricted", NodeInfo.natTypeLabel(5))
        assertEquals("Unknown", NodeInfo.natTypeLabel(0))
        assertEquals("#99", NodeInfo.natTypeLabel(99))
        assertNull(NodeInfo.natTypeLabel(null))
        val proxies = parser.parseProxies(
            """[{"url":"https://example.test/etk_secretTOKEN123","state":"Connected","rx_bytes":12}]"""
        )
        assertFalse(proxies.contains("secretTOKEN123"))
        assertTrue(proxies.contains("etk_••••••"))
        assertTrue(proxies.contains("Connected"))
        // A real wrapper-shaped response still unwraps its first result.
        val wrapped = """[{"instance_id":"i1","instance_name":"n1","result":"[]"}]"""
        assertEquals("[]", parser.parseProxies(wrapped))
    }

    @Test
    fun natNamesFromNewerStunJsonNormalizeToOfficialLabels() {
        val node = parser.parseNode(
            """{"hostname":"OnePlus-PLU110","stun_info":{"udp_nat_type":"Symmetric","tcp_nat_type":"Full Cone"}}"""
        )
        assertEquals(6, node.udpNatType)
        assertEquals("Symmetric", node.udpNatLabel)
        assertEquals("FullCone", node.tcpNatLabel)
        assertEquals("PortRestricted", NodeInfo.natTypeLabel(NodeInfo.natCodeFromName("PortRestricted")))
        assertEquals(7, NodeInfo.natCodeFromName("SymmetricEasyInc"))
        assertEquals(8, NodeInfo.natCodeFromName("symmetriceasydec"))
        assertNull(NodeInfo.natCodeFromName("not-a-nat"))
        val mixed = parser.parseNode("""{"stun_info":{"udp_nat_type":"SymmetricEasyInc"}}""")
        assertEquals("SymmetricEasyInc", mixed.udpNatLabel)
        assertNull(mixed.tcpNatLabel)
    }
}
