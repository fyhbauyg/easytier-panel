package com.congge.easytierpanel.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.math.roundToLong

class DataParseException(message: String) : Exception(message)

private val ETK_TOKEN = Regex("""etk_[A-Za-z0-9_-]+""")
private val RESOLVE_HEX = Regex("""(peer-resolve/user/)[A-Fa-f0-9]{16,}""")
private val USER_HEX = Regex("""(/user/)[A-Fa-f0-9]{32,}""")

/** Masks EasyTier bearer tokens and long peer-resolver identifiers in any display text. */
fun redactSensitiveText(text: String): String = text
    .replace(ETK_TOKEN, "etk_••••••")
    .replace(RESOLVE_HEX, "$1••••••")
    .replace(USER_HEX, "$1••••••")

private val prettyJson = Json { prettyPrint = true }

/**
 * Hand-written JsonElement parsing keeps every field nullable and accepts both the
 * v2.6.x shapes observed on the phone and the newer multi-instance wrapper shape.
 */
class EasyTierJsonParser {

    fun parseNode(raw: String): NodeInfo {
        val obj = unwrapInstance(parse(raw)) as? JsonObject
            ?: throw DataParseException("node 返回的不是 JSON 对象")
        val config = obj.text("config")
        val stun = obj["stun_info"] as? JsonObject
        return NodeInfo(
            peerId = obj.text("peer_id"),
            hostname = obj.text("hostname"),
            ipv4Cidr = obj.text("ipv4_addr"),
            proxyCidrs = obj.stringList("proxy_cidrs"),
            instId = obj.text("inst_id"),
            instanceName = config?.let { extractInstanceName(it) },
            networkName = config?.let { extractNetworkName(it) },
            version = obj.text("version"),
            udpNatType = stun?.natCode("udp_nat_type"),
            tcpNatType = stun?.natCode("tcp_nat_type"),
            lastUpdateTime = stun?.text("last_update_time"),
            minPort = stun?.int("min_port"),
            maxPort = stun?.int("max_port"),
            publicIps = stun?.stringList("public_ip").orEmpty(),
            listeners = obj.stringList("listeners"),
            featureFlags = (obj["feature_flag"] as? JsonObject)?.booleanMap().orEmpty(),
        )
    }

    fun parsePeers(raw: String): List<PeerInfo> {
        val root = unwrapInstance(parse(raw))
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> listOf(root)
            else -> throw DataParseException("peer 返回格式无法识别")
        }
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            PeerInfo(
                id = obj.text("id"),
                hostname = obj.text("hostname"),
                ipv4 = obj.text("ipv4"),
                cidr = obj.text("cidr"),
                cost = obj.text("cost"),
                latMs = obj.number("lat_ms"),
                lossRate = obj.percent("loss_rate"),
                rxBytes = ByteSize.parse(obj.text("rx_bytes", allowDash = true)),
                txBytes = ByteSize.parse(obj.text("tx_bytes", allowDash = true)),
                tunnelProto = obj.text("tunnel_proto"),
                natType = obj.text("nat_type"),
                version = obj.text("version"),
            )
        }
    }

    fun parseRoutes(raw: String): List<RouteInfo> {
        val root = unwrapInstance(parse(raw))
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> listOf(root)
            else -> throw DataParseException("route 返回格式无法识别")
        }
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            RouteInfo(
                ipv4 = obj.text("ipv4"),
                hostname = obj.text("hostname"),
                proxyCidrs = obj.text("proxy_cidrs"),
                nextHopIpv4 = obj.text("next_hop_ipv4"),
                nextHopHostname = obj.text("next_hop_hostname"),
                nextHopLatencyMs = obj.number("next_hop_lat"),
                pathLen = obj.int("path_len"),
                pathLatencyMs = obj.number("path_latency"),
                version = obj.text("version"),
            )
        }
    }

    fun parseStats(raw: String): StatsTotals {
        val root = unwrapInstance(parse(raw))
        val metrics = when (root) {
            is JsonArray -> root
            is JsonObject -> listOf(root)
            else -> return StatsTotals()
        }
        var tx = 0.0
        var rx = 0.0
        var txSeen = false
        var rxSeen = false
        for (element in metrics) {
            val obj = element as? JsonObject ?: continue
            val name = obj.text("name") ?: continue
            if (name != "traffic_bytes_tx" && name != "traffic_bytes_rx") continue
            val value = obj.number("value") ?: continue
            if (!value.isFinite() || value < 0.0) continue
            // All label combinations are summed: the underlying counters are cumulative.
            if (name == "traffic_bytes_tx") {
                tx += value
                txSeen = true
            } else {
                rx += value
                rxSeen = true
            }
        }
        return StatsTotals(
            txBytes = if (txSeen) tx.roundToLong() else 0L,
            rxBytes = if (rxSeen) rx.roundToLong() else 0L,
        )
    }

    fun parsePeerCenters(raw: String): List<PeerCenterNode> {
        val root = unwrapInstance(parse(raw))
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> listOf(root)
            else -> emptyList()
        }
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val direct = (obj["direct_peers"] as? JsonArray).orEmpty()
            PeerCenterNode(
                nodeId = obj.text("node_id"),
                hostname = obj.text("hostname"),
                ipv4 = obj.text("ipv4"),
                directPeerIds = direct.mapNotNull { (it as? JsonObject)?.text("node_id") },
            )
        }
    }

    fun parseVpnPortal(raw: String): VpnPortalInfo {
        val obj = unwrapInstance(parse(raw)) as? JsonObject
            ?: throw DataParseException("vpn-portal 返回的不是 JSON 对象")
        val clients = (obj["connected_clients"] as? JsonArray)?.size
            ?: obj.int("connected_clients")
        return VpnPortalInfo(
            vpnType = obj.text("vpn_type"),
            clientConfig = obj.text("client_config", allowDash = true)?.let(::maskVpnSecrets),
            connectedClients = clients,
        )
    }

    fun parseConnectors(raw: String): List<ConnectorInfo> {
        val root = unwrapInstance(parse(raw))
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> listOf(root)
            else -> return emptyList()
        }
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val urlElement = obj["url"]
            val url = when (urlElement) {
                is JsonObject -> urlElement.text("url")
                is JsonPrimitive -> urlElement.takeUnless { it is JsonNull }?.content
                else -> null
            }
            ConnectorInfo(
                displayUrl = url?.takeIf { it.isNotBlank() }?.let(::redactSensitiveText),
                statusCode = obj.int("status"),
            )
        }
    }

    /** Proxies are highly version-specific; show sanitized, pretty-printed runtime facts. */
    fun parseProxies(raw: String): String {
        val root = unwrapInstance(parse(raw))
        return redactSensitiveText(prettyJson.encodeToString(JsonElement.serializer(), root))
    }

    fun parseAcl(raw: String): AclSummary {
        val root = unwrapInstance(parse(raw)) as? JsonObject
            ?: throw DataParseException("acl 返回的不是 JSON 对象")
        val rules = (root["rules"] as? JsonArray)?.size ?: 0
        val tracked = (root["conn_track"] as? JsonArray)?.size ?: 0
        val global = root["global"] as? JsonObject
        return AclSummary(
            rulesCount = rules,
            trackedConnections = tracked,
            cacheSize = global?.number("CacheSize")?.roundToLong(),
            cacheMaxSize = global?.number("CacheMaxSize")?.roundToLong(),
            sanitizedJson = redactSensitiveText(prettyJson.encodeToString(JsonElement.serializer(), root)),
        )
    }

    /** Extracts network_name from a TOML document or from node.config's embedded TOML. */
    fun extractNetworkName(toml: String): String? =
        Regex("""(?m)^\s*network_name\s*=\s*["']([^"']*)["']""")
            .find(toml)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

    fun extractInstanceName(toml: String): String? =
        Regex("""(?m)^\s*instance_name\s*=\s*["']([^"']*)["']""")
            .find(toml)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Single-instance commands return an object or an array of domain objects. A multi-instance
     * command returns an array whose first item wraps the result under "result".
     */
    fun unwrapInstance(element: JsonElement): JsonElement {
        var current = element
        if (current is JsonArray && current.isNotEmpty()) {
            val first = current.firstOrNull() as? JsonObject
            if (first != null && first.containsKey("result")) {
                val result = first["result"]
                current = if (result is JsonPrimitive && result.isString) {
                    val text = result.content.trim()
                    if (text.startsWith("{") || text.startsWith("[")) {
                        runCatching { Json.parseToJsonElement(text) }.getOrDefault(result)
                    } else {
                        result
                    }
                } else {
                    result ?: JsonNull
                }
            }
        }
        return current
    }

    private fun parse(raw: String): JsonElement {
        val text = raw.trim()
        if (text.isEmpty()) throw DataParseException("CLI 没有返回数据")
        return try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw DataParseException("CLI 返回的内容不是有效 JSON")
        }
    }

    private fun maskVpnSecrets(config: String): String {
        return config.replace(
            Regex("""(?im)^(\s*(?:PrivateKey|PresharedKey|private_key|preshared_key)\s*=\s*).*$""")
        ) { match -> match.groupValues[1] + "••••••••" }
    }
}

private fun JsonObject.text(key: String, allowDash: Boolean = false): String? {
    val value = this[key] as? JsonPrimitive ?: return null
    if (value is JsonNull || !value.isString && value.contentOrNull() == null) return null
    val text = value.content.trim()
    if (text.isEmpty() || (!allowDash && text == "-")) return null
    return text
}

private fun JsonPrimitive.contentOrNull(): String? = this.content

private fun JsonObject.number(key: String): Double? {
    val value = this[key] as? JsonPrimitive ?: return null
    if (value is JsonNull) return null
    return value.doubleOrNull ?: value.content.trim().toDoubleOrNull()
}

private fun JsonObject.int(key: String): Int? {
    val value = this[key] as? JsonPrimitive ?: return null
    if (value is JsonNull) return null
    return value.intOrNull ?: value.content.trim().toIntOrNull()
}

private fun JsonObject.natCode(key: String): Int? {
    val value = this[key] as? JsonPrimitive ?: return null
    if (value is JsonNull) return null
    value.intOrNull?.let { return it }
    return NodeInfo.natCodeFromName(value.content)
}

private fun JsonObject.percent(key: String): Double? {
    val raw = text(key) ?: return null
    return raw.removeSuffix("%").trim().toDoubleOrNull()
}

private fun JsonObject.stringList(key: String): List<String> {
    val array = this[key] as? JsonArray ?: return emptyList()
    return array.mapNotNull { element ->
        (element as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content?.takeIf { it.isNotBlank() }
    }
}

private fun JsonObject.booleanMap(): Map<String, Boolean> {
    val result = linkedMapOf<String, Boolean>()
    for ((key, value) in this) {
        val primitive = value as? JsonPrimitive ?: continue
        if (primitive is JsonNull || !primitive.isString) {
            val parsed = primitive.content.toBooleanStrictOrNull() ?: continue
            result[key] = parsed
        }
    }
    return result
}
