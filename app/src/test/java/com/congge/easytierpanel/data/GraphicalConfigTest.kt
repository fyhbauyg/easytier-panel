package com.congge.easytierpanel.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicalConfigTest {
    private val sampleArgs = "--config-server tcp://example.test:22020/etk_TESTONLY --machine-id xixi"

    @Test
    fun commandArgs_currentShapeRoundTripsExactlyWithoutExposingSecrets() {
        val model = GraphicalConfigCodec.parseCommandArgs(sampleArgs)
        assertEquals("tcp://example.test:22020/etk_TESTONLY", model.configServer)
        assertEquals("xixi", model.machineId)
        assertTrue(model.extraArgs.isEmpty())
        assertEquals(sampleArgs, GraphicalConfigCodec.serializeCommandArgs(model))
        assertEquals(sampleArgs, GraphicalConfigCodec.canonicalize(ConfigFileMode.COMMAND_ARGS, sampleArgs))
    }

    @Test
    fun commandArgs_guiEditsProduceValidStartupArguments() {
        val edited = CommandArgsModel(
            configServer = "tcp://example.test:22020/etk_TESTONLY",
            machineId = "lab-phone",
            hostname = "Redmi",
            ipv4 = "10.126.126.8/24",
            dhcp = true,
            listeners = listOf("tcp://0.0.0.0:11010", "udp://0.0.0.0:11010"),
            peers = listOf("tcp://peer.example:11010"),
            defaultProtocol = "quic",
            mtu = "1380",
            latencyFirst = true,
            disableEncryption = false,
            noTun = false,
            p2pOnly = true,
        )
        val raw = GraphicalConfigCodec.serializeCommandArgs(edited)
        assertTrue(raw.startsWith("--config-server tcp://example.test:22020/etk_TESTONLY --machine-id lab-phone"))
        assertTrue(raw.contains("--listeners tcp://0.0.0.0:11010 --listeners udp://0.0.0.0:11010"))
        assertTrue(raw.contains("--peers tcp://peer.example:11010"))
        assertTrue(raw.contains("--latency-first"))
        assertEquals(null, ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, raw))
        val reparsed = GraphicalConfigCodec.parseCommandArgs(raw)
        assertEquals(edited.copy(extraArgs = emptyList()), reparsed)
    }

    @Test
    fun commandArgs_unknownTokensArePreservedAtEnd() {
        val raw = "--machine-id xixi --some-future-flag value --config-server tcp://example.test/etk_TESTONLY"
        val model = GraphicalConfigCodec.parseCommandArgs(raw)
        assertEquals("xixi", model.machineId)
        assertEquals("tcp://example.test/etk_TESTONLY", model.configServer)
        assertEquals(listOf("--some-future-flag", "value"), model.extraArgs)
        val canonical = GraphicalConfigCodec.serializeCommandArgs(model)
        assertEquals("--config-server tcp://example.test/etk_TESTONLY --machine-id xixi --some-future-flag value", canonical)
    }

    @Test
    fun toml_templateIsParsedIntoTypedFieldsAndCanonicalRoundTrips() {
        val template = """
            instance_name = "default"
            dhcp = false
            #ipv4="本机ip"
            listeners = [
                "tcp://0.0.0.0:11010",
                "udp://0.0.0.0:11010",
                "wg://0.0.0.0:11011",
                "ws://0.0.0.0:11011/",
                "wss://0.0.0.0:11012/",
            ]
            mapped_listeners = []
            exit_nodes = []
            rpc_portal = "0.0.0.0:15888"

            [network_identity]
            network_name = "default"
            network_secret = "TESTKEY"

            [[peer]]
            #uri = "协议://中转ip:端口"

            [flags]
            default_protocol = "tcp"
            dev_name = ""
            enable_encryption = true
            enable_ipv6 = true
            mtu = 1380
            latency_first = false
            enable_exit_node = false
            no_tun = false
            use_smoltcp = false
            foreign_network_whitelist = "*"
            disable_p2p = false
            relay_all_peer_rpc = false
            disable_udp_hole_punching = false
            disable_tcp_hole_punching = false
        """.trimIndent()
        val model = GraphicalConfigCodec.parseToml(template)
        assertEquals("default", model.instanceName)
        assertEquals("", model.ipv4)
        assertEquals(5, model.listeners.size)
        assertEquals("wss://0.0.0.0:11012/", model.listeners.last())
        assertTrue(model.mappedListeners.isEmpty())
        assertTrue(model.peers.isEmpty())
        assertEquals("default", model.networkName)
        assertEquals("TESTKEY", model.networkSecret)
        assertEquals("tcp", model.defaultProtocol)
        assertEquals("1380", model.mtu)
        assertTrue(model.enableEncryption)
        assertTrue(model.enableIpv6)
        assertFalse(model.latencyFirst)
        assertEquals("*", model.foreignNetworkWhitelist)
        assertTrue(model.extraRoot.isEmpty())
        assertTrue(model.extraIdentity.isEmpty())
        assertTrue(model.extraFlags.isEmpty())
        val canonical = GraphicalConfigCodec.serializeToml(model)
        assertEquals(null, ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, canonical))
        assertEquals(model, GraphicalConfigCodec.parseToml(canonical))
        assertEquals(canonical, GraphicalConfigCodec.serializeToml(GraphicalConfigCodec.parseToml(canonical)))
    }

    @Test
    fun toml_guiEditsPeersFlagsAndKeepsUnknownSections() {
        val raw = """
            instance_name = "old"
            dhcp = false
            custom_root = ["keep"]
            listeners = []
            [network_identity]
            network_name = "mesh"
            network_secret = "testkey"
            custom_identity = 7
            [[peer]]
            uri = "tcp://one.example:11010"
            [[peer]]
            uri = "udp://two.example:11010"
            [flags]
            default_protocol = "tcp"
            enable_encryption = true
            custom_flag = "keep-flags"
            [custom_section]
            answer = 42
        """.trimIndent()
        val model = GraphicalConfigCodec.parseToml(raw)
        assertEquals(listOf("tcp://one.example:11010", "udp://two.example:11010"), model.peers)
        assertEquals(listOf("custom_root = [\"keep\"]"), model.extraRoot)
        assertEquals(listOf("custom_identity = 7"), model.extraIdentity)
        assertEquals(listOf("custom_flag = \"keep-flags\""), model.extraFlags)
        assertTrue(model.extraSections.containsAll(listOf("[custom_section]", "answer = 42")))
        val edited = model.copy(
            instanceName = "new-name",
            hostname = "phone",
            ipv4 = "10.1.2.3/24",
            listeners = listOf("tcp://0.0.0.0:11010"),
            peers = model.peers + "tcp://three.example:11010",
            mtu = "1360",
            enableIpv6 = false,
            latencyFirst = true,
        )
        val rawOut = GraphicalConfigCodec.serializeToml(edited)
        assertTrue(rawOut.contains("hostname = \"phone\""))
        assertTrue(rawOut.contains("ipv4 = \"10.1.2.3/24\""))
        assertTrue(rawOut.contains("mtu = 1360"))
        assertTrue(rawOut.contains("enable_ipv6 = false"))
        assertTrue(rawOut.contains("latency_first = true"))
        assertEquals(3, Regex("\\[\\[peer]]").findAll(rawOut).count())
        assertTrue(rawOut.contains("[custom_section]"))
        assertNotNull(rawOut.indexOf("custom_root"))
        assertTrue(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, rawOut) == null)
        val again = GraphicalConfigCodec.parseToml(rawOut)
        assertEquals(edited.instanceName, again.instanceName)
        assertEquals(edited.peers, again.peers)
        assertEquals(edited.mtu, again.mtu)
        assertTrue(again.extraSections.containsAll(listOf("[custom_section]", "answer = 42")))
    }
}
