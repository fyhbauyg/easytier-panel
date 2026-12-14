package com.congge.easytierpanel.data

/**
 * Node list = local node + peers, deduplicated by id, local pinned first.
 *
 * v2.6.4's `peer` cost is the string "p2p" / "Local"; newer builds can emit a hop
 * count. For v2.6.4 we use route.path_len as the hop count. A numeric peer cost
 * takes precedence when present: 1 = direct, >1 = relay.
 */
object NodeListBuilder {
    fun build(
        node: NodeInfo,
        peers: List<PeerInfo>,
        routes: List<RouteInfo>,
        totalsRate: TrafficRates?,
        peerRates: Map<String, TrafficRates>,
    ): List<NodeRow> {
        val rows = LinkedHashMap<String, NodeRow>()
        val localPeer = peers.firstOrNull { isSelf(node, it) }
        val localKey = localKey(node, localPeer)
        val localRow = NodeRow(
            id = node.peerId ?: localPeer?.id,
            hostname = node.hostname ?: localPeer?.hostname,
            ipv4Cidr = node.ipv4Cidr ?: localPeer?.cidr ?: localPeer?.ipv4,
            route = RouteKind.LOCAL,
            protocol = null,
            latencyMs = null,
            uploadBytesPerSec = totalsRate?.uploadBytesPerSec,
            downloadBytesPerSec = totalsRate?.downloadBytesPerSec,
            isLocal = true,
            lossPercent = localPeer?.lossRate,
            natType = localPeer?.natType ?: node.udpNatLabel,
            version = node.version ?: localPeer?.version,
        )
        rows[localKey] = localRow

        for (peer in peers) {
            if (isSelf(node, peer)) continue
            val key = peerStableKey(peer)
            if (key == localKey || rows.containsKey(key)) continue
            val rate = peerRates[key]
            rows[key] = NodeRow(
                id = peer.id,
                hostname = peer.hostname,
                ipv4Cidr = peer.cidr?.takeIf { it.isNotBlank() } ?: peer.ipv4,
                route = classify(peer, routes),
                protocol = peer.tunnelProto,
                latencyMs = peer.latMs,
                uploadBytesPerSec = rate?.uploadBytesPerSec,
                downloadBytesPerSec = rate?.downloadBytesPerSec,
                isLocal = false,
                lossPercent = peer.lossRate,
                natType = peer.natType,
                version = peer.version,
            )
        }
        return rows.values.toList()
    }

    fun isSelf(node: NodeInfo, peer: PeerInfo): Boolean {
        if (peer.isLocal) return true
        if (!node.peerId.isNullOrBlank() && !peer.id.isNullOrBlank()) {
            return node.peerId == peer.id
        }
        val nodeIp = node.virtualIpv4
        val peerIp = peer.ipv4 ?: peer.cidr?.substringBefore('/')
        return !nodeIp.isNullOrBlank() && nodeIp == peerIp
    }

    fun classify(peer: PeerInfo, routes: List<RouteInfo>): RouteKind {
        val cost = peer.cost?.trim()?.toDoubleOrNull()
        if (cost != null) {
            return if (cost <= 1.0) RouteKind.DIRECT else RouteKind.RELAY
        }
        val route = routes.firstOrNull { routeMatches(peer, it) }
        val hops = route?.pathLen
        if (hops != null) {
            return when {
                hops <= 1 -> RouteKind.DIRECT
                else -> RouteKind.RELAY
            }
        }
        return when (peer.cost?.lowercase()) {
            "relay", "relayed" -> RouteKind.RELAY
            else -> RouteKind.DIRECT
        }
    }

    private fun localKey(node: NodeInfo, localPeer: PeerInfo?): String {
        localPeer?.let { peer ->
            if (peer.isLocal || (!node.peerId.isNullOrBlank() && peer.id == node.peerId)) {
                return peerStableKey(peer)
            }
        }
        return node.peerId?.takeIf { it.isNotBlank() }
            ?: "local:${node.ipv4Cidr ?: node.hostname ?: "node"}"
    }

    private fun routeMatches(peer: PeerInfo, route: RouteInfo): Boolean {
        val peerCidr = peer.cidr?.takeIf { it.isNotBlank() }
        val routeIpv4 = route.ipv4?.takeIf { it.isNotBlank() }
        if (peerCidr != null && routeIpv4 != null) {
            if (peerCidr == routeIpv4) return true
            if (!peerCidr.contains('/') && peerCidr == routeIpv4) return true
        }
        val peerIpv4 = peer.ipv4?.takeIf { it.isNotBlank() }
        if (peerIpv4 != null && routeIpv4 != null) {
            if (peerIpv4 == routeIpv4 || routeIpv4.substringBefore('/') == peerIpv4) return true
        }
        val host = peer.hostname?.takeIf { it.isNotBlank() }
        return host != null && host == route.hostname
    }
}
