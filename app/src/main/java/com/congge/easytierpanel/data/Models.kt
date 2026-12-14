package com.congge.easytierpanel.data

/**
 * Nullable, presentation-ready view of the EasyTier CLI JSON.
 * Keep secrets out of this model: node.config is parsed for the network name only and discarded.
 */
data class NodeInfo(
    val peerId: String? = null,
    val hostname: String? = null,
    val ipv4Cidr: String? = null,
    val proxyCidrs: List<String> = emptyList(),
    val instId: String? = null,
    val instanceName: String? = null,
    val networkName: String? = null,
    val version: String? = null,
    val udpNatType: Int? = null,
    val tcpNatType: Int? = null,
    val lastUpdateTime: String? = null,
    val minPort: Int? = null,
    val maxPort: Int? = null,
    val publicIps: List<String> = emptyList(),
    val listeners: List<String> = emptyList(),
    val featureFlags: Map<String, Boolean> = emptyMap(),
) {
    /** network_name from config → instance_name → "default". */
    val resolvedNetworkName: String
        get() = networkName?.takeIf { it.isNotBlank() }
            ?: instanceName?.takeIf { it.isNotBlank() }
            ?: "default"

    val shortId: String
        get() = instId?.substringBefore('-')?.take(8)?.takeIf { it.isNotBlank() }
            ?: peerId?.takeLast(8)?.takeIf { it.isNotBlank() }
            ?: "—"

    val virtualIpv4: String?
        get() = ipv4Cidr?.substringBefore('/')?.trim()?.takeIf { it.isNotBlank() }

    val udpNatLabel: String? get() = natTypeLabel(udpNatType)
    val tcpNatLabel: String? get() = natTypeLabel(tcpNatType)

    companion object {
        /** v2.6.4 JSON encodes the NAT enum as an integer; newer displays use these names. */
        fun natTypeLabel(code: Int?): String? = when (code) {
            0 -> "Unknown"
            1 -> "OpenInternet"
            2 -> "NoPAT"
            3 -> "FullCone"
            4 -> "Restricted"
            5 -> "PortRestricted"
            6 -> "Symmetric"
            7 -> "SymmetricEasyInc"
            8 -> "SymmetricEasyDec"
            null -> null
            else -> "#$code"
        }

        /** Newer CLI/Pro JSON may encode NAT as a name; normalize it to the same enum. */
        fun natCodeFromName(name: String?): Int? = when (name?.lowercase()?.filter { it.isLetterOrDigit() }) {
            "unknown" -> 0
            "openinternet", "opennet" -> 1
            "nopat", "noportforward" -> 2
            "fullcone", "fullconecone" -> 3
            "restricted", "restrictedcone" -> 4
            "portrestricted", "portrestrictedcone" -> 5
            "symmetric" -> 6
            "symmetriceasyinc" -> 7
            "symmetriceasydec" -> 8
            else -> null
        }
    }
}

data class PeerInfo(
    val id: String? = null,
    val hostname: String? = null,
    val ipv4: String? = null,
    val cidr: String? = null,
    val cost: String? = null,
    val latMs: Double? = null,
    val lossRate: Double? = null,
    val rxBytes: Long? = null,
    val txBytes: Long? = null,
    val tunnelProto: String? = null,
    val natType: String? = null,
    val version: String? = null,
) {
    val isLocal: Boolean
        get() = cost.equals("Local", ignoreCase = true)
}

data class RouteInfo(
    val ipv4: String? = null,
    val hostname: String? = null,
    val proxyCidrs: String? = null,
    val nextHopIpv4: String? = null,
    val nextHopHostname: String? = null,
    val nextHopLatencyMs: Double? = null,
    val pathLen: Int? = null,
    val pathLatencyMs: Double? = null,
    val version: String? = null,
)

data class PeerCenterNode(
    val nodeId: String? = null,
    val hostname: String? = null,
    val ipv4: String? = null,
    val directPeerIds: List<String> = emptyList(),
)

data class StatsTotals(
    val txBytes: Long = 0L,
    val rxBytes: Long = 0L,
)

data class CollectedData(
    val node: NodeInfo,
    val peers: List<PeerInfo>,
    val routes: List<RouteInfo>,
    val peerCenters: List<PeerCenterNode>,
    val stats: StatsTotals,
)

data class VpnPortalInfo(
    val vpnType: String? = null,
    /** Private/preshared keys are masked before this value is stored. */
    val clientConfig: String? = null,
    val connectedClients: Int? = null,
) {
    val isStarted: Boolean
        get() {
            val config = clientConfig?.trim().orEmpty()
            return config.isNotEmpty() && !config.startsWith("ERROR", ignoreCase = true)
        }
}

data class ConnectorInfo(
    val displayUrl: String? = null,
    val statusCode: Int? = null,
)

/** Extra read-only runtime panes fetched on demand when the local device sheet is opened. */
data class DeviceExtras(
    val proxiesJson: String = "[]",
    val connectors: List<ConnectorInfo> = emptyList(),
    val acl: AclSummary = AclSummary(),
    val loadedAtWallMs: Long? = null,
) {
    val hasProxyEntries: Boolean
        get() = proxiesJson.trim().let { it != "[]" && it != "{}" && it.isNotEmpty() }
}

data class AclSummary(
    val rulesCount: Int = 0,
    val trackedConnections: Int = 0,
    val cacheSize: Long? = null,
    val cacheMaxSize: Long? = null,
    val sanitizedJson: String = "{}",
)

data class ModuleRuntimeStatus(
    val moduleEnabled: Boolean = true,
    val coreRunning: Boolean = false,
) {
    val runningNormally: Boolean get() = moduleEnabled && coreRunning
}

enum class NetworkRuntimeState {
    RUNNING,
    STOPPING,
    STOPPED,
    STARTING,
    UNKNOWN,
}

enum class ConfigFileMode(val fileName: String, val displayName: String) {
    COMMAND_ARGS("command_args", "启动参数"),
    CONFIG_TOML("config.toml", "配置文件"),
}

data class ActiveConfigSnapshot(
    val mode: ConfigFileMode,
    val path: String,
    val content: String,
    val hasBackup: Boolean,
    /** command_args.bak exists, so config.toml mode can switch back to startup arguments. */
    val argsBakExists: Boolean = false,
    /** config.toml exists, so command_args mode can switch to local TOML startup. */
    val tomlExists: Boolean = true,
)

enum class RouteKind(val label: String) {
    LOCAL("本机"),
    DIRECT("直连"),
    RELAY("中转"),
}

data class TrafficRates(
    val uploadBytesPerSec: Double,
    val downloadBytesPerSec: Double,
)

data class NodeRow(
    val id: String? = null,
    val hostname: String? = null,
    val ipv4Cidr: String? = null,
    val route: RouteKind = RouteKind.DIRECT,
    val protocol: String? = null,
    val latencyMs: Double? = null,
    val uploadBytesPerSec: Double? = null,
    val downloadBytesPerSec: Double? = null,
    val isLocal: Boolean = false,
    val lossPercent: Double? = null,
    val natType: String? = null,
    val version: String? = null,
) {
    val routeLabel: String get() = route.label
}

data class TrafficSample(
    val atElapsedMs: Long,
    val atWallMillis: Long,
    val uploadBytesPerSec: Double,
    val downloadBytesPerSec: Double,
)

/** A key whose value is missing gets a raw fallback such as hostname or ipv4. */
fun peerStableKey(peer: PeerInfo): String =
    peer.id?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(peer.hostname, peer.cidr ?: peer.ipv4).joinToString("|").ifBlank { "unknown-peer" }
