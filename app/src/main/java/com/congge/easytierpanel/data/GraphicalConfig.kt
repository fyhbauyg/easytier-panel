package com.congge.easytierpanel.data

/** Structured view of module command_args. Unknown tokens are retained verbatim. */
data class CommandArgsModel(
    val configServer: String = "",
    val machineId: String = "",
    val networkName: String = "",
    val networkSecret: String = "",
    val ipv4: String = "",
    val ipv6: String = "",
    val dhcp: Boolean = false,
    val hostname: String = "",
    val instanceName: String = "",
    val peers: List<String> = emptyList(),
    val listeners: List<String> = emptyList(),
    val mappedListeners: List<String> = emptyList(),
    val proxyNetworks: List<String> = emptyList(),
    val exitNodes: List<String> = emptyList(),
    val defaultProtocol: String = "",
    val devName: String = "",
    val mtu: String = "",
    val latencyFirst: Boolean = false,
    val disableEncryption: Boolean = false,
    val encryptionAlgorithm: String = "",
    val compression: String = "",
    val noTun: Boolean = false,
    val useSmoltcp: Boolean = false,
    val noListener: Boolean = false,
    val enableExitNode: Boolean = false,
    val multiThread: Boolean = false,
    val multiThreadCount: String = "",
    val disableIpv6: Boolean = false,
    val p2pOnly: Boolean = false,
    val lazyP2p: Boolean = false,
    val disableP2p: Boolean = false,
    val disableUpnp: Boolean = false,
    val socks5: String = "",
    val relayAllPeerRpc: Boolean = false,
    val extraArgs: List<String> = emptyList(),
)

/** Structured view of config.toml. Comments on known keys are normalized on save. */
data class TomlPeerEntry(
    val uri: String = "",
    val extraLines: List<String> = emptyList(),
)

data class TomlConfigModel(
    val instanceName: String = "",
    val hostname: String = "",
    val dhcp: Boolean = false,
    val ipv4: String = "",
    val ipv6: String = "",
    val listeners: List<String> = emptyList(),
    val mappedListeners: List<String> = emptyList(),
    val exitNodes: List<String> = emptyList(),
    val rpcPortal: String = "",
    val networkName: String = "",
    val networkSecret: String = "",
    val peers: List<String> = emptyList(),
    val defaultProtocol: String = "",
    val devName: String = "",
    val enableEncryption: Boolean = true,
    val enableIpv6: Boolean = true,
    val mtu: String = "1380",
    val latencyFirst: Boolean = false,
    val enableExitNode: Boolean = false,
    val noTun: Boolean = false,
    val useSmoltcp: Boolean = false,
    val foreignNetworkWhitelist: String = "*",
    val disableP2p: Boolean = false,
    val relayAllPeerRpc: Boolean = false,
    val disableUdpHolePunching: Boolean = false,
    val disableTcpHolePunching: Boolean = false,
    val extraRoot: List<String> = emptyList(),
    val extraIdentity: List<String> = emptyList(),
    val extraFlags: List<String> = emptyList(),
    val extraPeerLines: List<String> = emptyList(),
    val extraSections: List<String> = emptyList(),
)

object GraphicalConfigCodec {
    fun canonicalize(mode: ConfigFileMode, raw: String): String =
        when (mode) {
            ConfigFileMode.COMMAND_ARGS -> serializeCommandArgs(parseCommandArgs(raw))
            ConfigFileMode.CONFIG_TOML -> serializeToml(parseToml(raw))
        }

    fun parseCommandArgs(raw: String): CommandArgsModel {
        val tokens = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val extra = mutableListOf<String>()
        var model = CommandArgsModel()
        var i = 0
        fun boolValue(text: String?): Boolean? = when (text?.lowercase()) {
            "true", "1", "yes", "on" -> true
            "false", "0", "no", "off" -> false
            else -> null
        }
        while (i < tokens.size) {
            val token = tokens[i]
            if (!token.startsWith("-")) {
                extra += token
                i++
                continue
            }
            val eq = token.indexOf('=')
            val name = if (eq > 0) token.substring(0, eq) else token
            val inline = if (eq > 0) token.substring(eq + 1) else null
            fun required(): String? {
                if (inline != null) return inline
                if (i + 1 < tokens.size) {
                    i++
                    return tokens[i]
                }
                return null
            }
            fun boolFlag(): Boolean {
                if (inline != null) return boolValue(inline) ?: true
                val next = tokens.getOrNull(i + 1)
                val parsed = boolValue(next)
                if (parsed != null) {
                    i++
                    return parsed
                }
                return true
            }
            fun listValues(): List<String> {
                if (inline != null) return listOf(inline)
                val values = mutableListOf<String>()
                while (i + 1 < tokens.size && !tokens[i + 1].startsWith("--")) {
                    i++
                    values += tokens[i]
                }
                return values
            }
            var consumed = true
            when (name) {
                "-w", "--config-server" -> required()?.let { model = model.copy(configServer = it) } ?: run { consumed = false }
                "--machine-id" -> required()?.let { model = model.copy(machineId = it) } ?: run { consumed = false }
                "--network-name" -> required()?.let { model = model.copy(networkName = it) } ?: run { consumed = false }
                "--network-secret" -> required()?.let { model = model.copy(networkSecret = it) } ?: run { consumed = false }
                "-i", "--ipv4" -> required()?.let { model = model.copy(ipv4 = it) } ?: run { consumed = false }
                "--ipv6" -> required()?.let { model = model.copy(ipv6 = it) } ?: run { consumed = false }
                "-d", "--dhcp" -> model = model.copy(dhcp = boolFlag())
                "--hostname" -> required()?.let { model = model.copy(hostname = it) } ?: run { consumed = false }
                "-m", "--instance-name" -> required()?.let { model = model.copy(instanceName = it) } ?: run { consumed = false }
                "-p", "--peers" -> model = model.copy(peers = model.peers + listValues())
                "-l", "--listeners" -> model = model.copy(listeners = model.listeners + listValues())
                "--mapped-listeners" -> model = model.copy(mappedListeners = model.mappedListeners + listValues())
                "-n", "--proxy-networks" -> model = model.copy(proxyNetworks = model.proxyNetworks + listValues())
                "--exit-nodes" -> model = model.copy(exitNodes = model.exitNodes + listValues())
                "--default-protocol" -> required()?.let { model = model.copy(defaultProtocol = it) } ?: run { consumed = false }
                "--dev-name" -> required()?.let { model = model.copy(devName = it) } ?: run { consumed = false }
                "--mtu" -> required()?.let { model = model.copy(mtu = it) } ?: run { consumed = false }
                "--latency-first" -> model = model.copy(latencyFirst = boolFlag())
                "-u", "--disable-encryption" -> model = model.copy(disableEncryption = boolFlag())
                "--encryption-algorithm" -> required()?.let { model = model.copy(encryptionAlgorithm = it) } ?: run { consumed = false }
                "--compression" -> required()?.let { model = model.copy(compression = it) } ?: run { consumed = false }
                "--no-tun" -> model = model.copy(noTun = boolFlag())
                "--use-smoltcp" -> model = model.copy(useSmoltcp = boolFlag())
                "--no-listener" -> model = model.copy(noListener = true)
                "--enable-exit-node" -> model = model.copy(enableExitNode = boolFlag())
                "--multi-thread" -> model = model.copy(multiThread = boolFlag())
                "--multi-thread-count" -> required()?.let { model = model.copy(multiThreadCount = it) } ?: run { consumed = false }
                "--disable-ipv6" -> model = model.copy(disableIpv6 = boolFlag())
                "--p2p-only" -> model = model.copy(p2pOnly = boolFlag())
                "--lazy-p2p" -> model = model.copy(lazyP2p = boolFlag())
                "--disable-p2p" -> model = model.copy(disableP2p = boolFlag())
                "--disable-upnp" -> model = model.copy(disableUpnp = boolFlag())
                "--socks5" -> required()?.let { model = model.copy(socks5 = it) } ?: run { consumed = false }
                "--relay-all-peer-rpc" -> model = model.copy(relayAllPeerRpc = boolFlag())
                else -> consumed = false
            }
            if (!consumed) extra += token
            i++
        }
        return model.copy(extraArgs = extra)
    }

    fun serializeCommandArgs(model: CommandArgsModel): String {
        val out = mutableListOf<String>()
        fun value(flag: String, v: String) {
            if (v.isNotBlank()) {
                out += flag
                out += v
            }
        }
        fun texts(flag: String, values: List<String>) {
            values.map { it.trim() }.filter { it.isNotEmpty() }.forEach { out += flag; out += it }
        }
        value("--config-server", model.configServer)
        value("--machine-id", model.machineId)
        value("--network-name", model.networkName)
        value("--network-secret", model.networkSecret)
        value("--ipv4", model.ipv4)
        value("--ipv6", model.ipv6)
        if (model.dhcp) out += "--dhcp"
        value("--hostname", model.hostname)
        value("--instance-name", model.instanceName)
        texts("--peers", model.peers)
        texts("--listeners", model.listeners)
        texts("--mapped-listeners", model.mappedListeners)
        texts("--proxy-networks", model.proxyNetworks)
        texts("--exit-nodes", model.exitNodes)
        value("--default-protocol", model.defaultProtocol)
        value("--dev-name", model.devName)
        value("--mtu", model.mtu)
        if (model.latencyFirst) out += "--latency-first"
        if (model.disableEncryption) out += "--disable-encryption"
        value("--encryption-algorithm", model.encryptionAlgorithm)
        value("--compression", model.compression)
        if (model.noTun) out += "--no-tun"
        if (model.useSmoltcp) out += "--use-smoltcp"
        if (model.noListener) out += "--no-listener"
        if (model.enableExitNode) out += "--enable-exit-node"
        if (model.multiThread) out += "--multi-thread"
        value("--multi-thread-count", model.multiThreadCount)
        if (model.disableIpv6) out += "--disable-ipv6"
        if (model.p2pOnly) out += "--p2p-only"
        if (model.lazyP2p) out += "--lazy-p2p"
        if (model.disableP2p) out += "--disable-p2p"
        if (model.disableUpnp) out += "--disable-upnp"
        value("--socks5", model.socks5)
        if (model.relayAllPeerRpc) out += "--relay-all-peer-rpc"
        out += model.extraArgs
        return out.joinToString(" ")
    }

    private fun parseTomlScalar(raw: String): String = when {
        raw.length >= 2 && raw.first() == '"' && raw.last() == '"' -> unescapeToml(raw.substring(1, raw.length - 1))
        raw.length >= 2 && raw.first() == '\'' && raw.last() == '\'' -> raw.substring(1, raw.length - 1)
        else -> raw.trim()
    }

    private fun unescapeToml(text: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                i++
                sb.append(when (val n = text[i]) { 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'; else -> n })
            } else sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun escapeToml(text: String): String = buildString {
        for (c in text) when (c) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(c)
        }
    }

    private fun arrayValues(raw: String): List<String> {
        val inner = raw.trim().removePrefix("[").removeSuffix("]")
        val result = mutableListOf<String>()
        var i = 0
        while (i < inner.length) {
            while (i < inner.length && (inner[i].isWhitespace() || inner[i] == ',')) i++
            if (i >= inner.length) break
            val quote = inner[i]
            if (quote == '"' || quote == '\'') {
                val start = i + 1
                i++
                while (i < inner.length) {
                    if (quote == '"' && inner[i] == '\\') { i += 2; continue }
                    if (inner[i] == quote) break
                    i++
                }
                val content = inner.substring(start, i.coerceAtMost(inner.length))
                result += if (quote == '"') unescapeToml(content) else content
                i++
            } else {
                val start = i
                while (i < inner.length && inner[i] != ',') i++
                result += inner.substring(start, i).trim()
            }
        }
        return result.filter { it.isNotBlank() }
    }

    private fun stripComment(line: String): String {
        var quote: Char? = null
        var escape = false
        for (i in line.indices) {
            val c = line[i]
            if (escape) { escape = false; continue }
            if (c == '\\' && quote == '"') { escape = true; continue }
            if (quote != null) { if (c == quote) quote = null; continue }
            if (c == '"' || c == '\'') { quote = c; continue }
            if (c == '#') return line.substring(0, i)
        }
        return line
    }

    private fun balanced(text: String): Boolean {
        var square = 0
        var curly = 0
        var quote: Char? = null
        var escape = false
        for (c in text) {
            if (escape) { escape = false; continue }
            if (c == '\\' && quote == '"') { escape = true; continue }
            if (quote != null) { if (c == quote) quote = null; continue }
            when (c) {
                '"', '\'' -> quote = c
                '[' -> square++
                ']' -> square--
                '{' -> curly++
                '}' -> curly--
            }
        }
        return square <= 0 && curly <= 0 && quote == null
    }

    fun parseToml(raw: String): TomlConfigModel {
        var model = TomlConfigModel()
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var section = "root"
        var unknownSection: String? = null
        val unknownLines = mutableListOf<String>()
        var currentPeer: TomlPeerEntry? = null
        fun flushPeer() {
            currentPeer?.let { model = model.copy(peers = model.peers + it.uri) }
            currentPeer = null
        }
        var i = 0
        while (i < lines.size) {
            val original = lines[i]
            val trimmed = original.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) { i++; continue }
            if (trimmed.startsWith("[[") && trimmed.endsWith("]]")) {
                flushPeer()
                unknownSection = null
                val name = trimmed.removePrefix("[[").removeSuffix("]]").trim()
                section = if (name == "peer") "peer" else {
                    unknownLines += trimmed
                    unknownSection = name
                    "unknown"
                }
                i++
                continue
            }
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                flushPeer()
                unknownSection = null
                val name = trimmed.removePrefix("[").removeSuffix("]").trim()
                section = when (name) {
                    "network_identity", "flags" -> name
                    else -> {
                        unknownLines += trimmed
                        unknownSection = name
                        "unknown"
                    }
                }
                i++
                continue
            }
            val logical = StringBuilder(original)
            var safety = 0
            while (!balanced(logical.toString()) && i + 1 < lines.size && safety < 200) {
                i++
                logical.append('\n').append(lines[i])
                safety++
            }
            i++
            if (unknownSection != null) { unknownLines += logical.toString(); continue }
            val clean = stripComment(logical.toString())
            val eq = clean.indexOf('=')
            if (eq <= 0) {
                if (section == "unknown") unknownLines += logical.toString()
                else if (section == "flags") model = model.copy(extraFlags = model.extraFlags + logical.toString())
                else if (section == "network_identity") model = model.copy(extraIdentity = model.extraIdentity + logical.toString())
                else if (section == "peer") currentPeer = (currentPeer ?: TomlPeerEntry()).let { it.copy(extraLines = it.extraLines + logical.toString()) }
                else model = model.copy(extraRoot = model.extraRoot + logical.toString())
                continue
            }
            val key = clean.substring(0, eq).trim()
            val value = clean.substring(eq + 1).trim()
            val text = parseTomlScalar(value)
            val list = arrayValues(value)
            when (section) {
                "root" -> when (key) {
                    "instance_name" -> model = model.copy(instanceName = text)
                    "hostname" -> model = model.copy(hostname = text)
                    "dhcp" -> model = model.copy(dhcp = value.lowercase() == "true")
                    "ipv4" -> model = model.copy(ipv4 = text)
                    "ipv6" -> model = model.copy(ipv6 = text)
                    "listeners" -> model = model.copy(listeners = list)
                    "mapped_listeners" -> model = model.copy(mappedListeners = list)
                    "exit_nodes" -> model = model.copy(exitNodes = list)
                    "rpc_portal" -> model = model.copy(rpcPortal = text)
                    else -> model = model.copy(extraRoot = model.extraRoot + logical.toString())
                }
                "network_identity" -> when (key) {
                    "network_name" -> model = model.copy(networkName = text)
                    "network_secret" -> model = model.copy(networkSecret = text)
                    else -> model = model.copy(extraIdentity = model.extraIdentity + logical.toString())
                }
                "flags" -> when (key) {
                    "default_protocol" -> model = model.copy(defaultProtocol = text)
                    "dev_name" -> model = model.copy(devName = text)
                    "enable_encryption" -> model = model.copy(enableEncryption = value.lowercase() == "true")
                    "enable_ipv6" -> model = model.copy(enableIpv6 = value.lowercase() == "true")
                    "mtu" -> model = model.copy(mtu = value)
                    "latency_first" -> model = model.copy(latencyFirst = value.lowercase() == "true")
                    "enable_exit_node" -> model = model.copy(enableExitNode = value.lowercase() == "true")
                    "no_tun" -> model = model.copy(noTun = value.lowercase() == "true")
                    "use_smoltcp" -> model = model.copy(useSmoltcp = value.lowercase() == "true")
                    "foreign_network_whitelist" -> model = model.copy(foreignNetworkWhitelist = text)
                    "disable_p2p" -> model = model.copy(disableP2p = value.lowercase() == "true")
                    "relay_all_peer_rpc" -> model = model.copy(relayAllPeerRpc = value.lowercase() == "true")
                    "disable_udp_hole_punching" -> model = model.copy(disableUdpHolePunching = value.lowercase() == "true")
                    "disable_tcp_hole_punching" -> model = model.copy(disableTcpHolePunching = value.lowercase() == "true")
                    else -> model = model.copy(extraFlags = model.extraFlags + logical.toString())
                }
                "peer" -> {
                    if (key == "uri") currentPeer = (currentPeer ?: TomlPeerEntry()).let { it.copy(uri = text) }
                    else currentPeer = (currentPeer ?: TomlPeerEntry()).let { it.copy(extraLines = it.extraLines + logical.toString()) }
                }
            }
        }
        flushPeer()
        return model.copy(extraSections = unknownLines)
    }

    private fun tomlString(v: String) = "\"${escapeToml(v)}\""
    private fun tomlArray(key: String, values: List<String>): String {
        val items = values.map { it.trim() }.filter { it.isNotEmpty() }
        if (items.isEmpty()) return "$key = []"
        return "$key = [\n" + items.joinToString("\n") { "    ${tomlString(it)}," } + "\n]"
    }

    fun serializeToml(model: TomlConfigModel): String {
        val out = mutableListOf<String>()
        fun kv(key: String, value: String) { out += "$key = $value" }
        if (model.instanceName.isNotBlank()) kv("instance_name", tomlString(model.instanceName))
        if (model.hostname.isNotBlank()) kv("hostname", tomlString(model.hostname))
        kv("dhcp", model.dhcp.toString())
        if (model.ipv4.isNotBlank()) kv("ipv4", tomlString(model.ipv4))
        if (model.ipv6.isNotBlank()) kv("ipv6", tomlString(model.ipv6))
        kv("listeners", tomlArray("", model.listeners).removePrefix(" = "))
        kv("mapped_listeners", tomlArray("", model.mappedListeners).removePrefix(" = "))
        kv("exit_nodes", tomlArray("", model.exitNodes).removePrefix(" = "))
        if (model.rpcPortal.isNotBlank()) kv("rpc_portal", tomlString(model.rpcPortal))
        out += model.extraRoot
        out += ""
        out += "[network_identity]"
        kv("network_name", tomlString(model.networkName))
        kv("network_secret", tomlString(model.networkSecret))
        out += model.extraIdentity
        model.peers.map { it.trim() }.filter { it.isNotEmpty() }.forEach { uri ->
            out += ""
            out += "[[peer]]"
            kv("uri", tomlString(uri))
        }
        out += model.extraPeerLines
        out += ""
        out += "[flags]"
        kv("default_protocol", tomlString(model.defaultProtocol))
        kv("dev_name", tomlString(model.devName))
        kv("enable_encryption", model.enableEncryption.toString())
        kv("enable_ipv6", model.enableIpv6.toString())
        kv("mtu", model.mtu.toIntOrNull()?.toString() ?: "1380")
        kv("latency_first", model.latencyFirst.toString())
        kv("enable_exit_node", model.enableExitNode.toString())
        kv("no_tun", model.noTun.toString())
        kv("use_smoltcp", model.useSmoltcp.toString())
        kv("foreign_network_whitelist", tomlString(model.foreignNetworkWhitelist))
        kv("disable_p2p", model.disableP2p.toString())
        kv("relay_all_peer_rpc", model.relayAllPeerRpc.toString())
        kv("disable_udp_hole_punching", model.disableUdpHolePunching.toString())
        kv("disable_tcp_hole_punching", model.disableTcpHolePunching.toString())
        out += model.extraFlags
        out += model.extraSections
        return out.joinToString("\n") + "\n"
    }
}
