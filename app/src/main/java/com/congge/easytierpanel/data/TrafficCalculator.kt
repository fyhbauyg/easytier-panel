package com.congge.easytierpanel.data

data class PeerCounters(
    val rxBytes: Long?,
    val txBytes: Long?,
)

data class RateBaseline(
    val elapsedMs: Long,
    val totals: StatsTotals,
    val peers: Map<String, PeerCounters>,
)

/** Computes rates only from two successful samples; counter resets clamp to zero. */
object TrafficCalculator {
    fun totals(previous: StatsTotals?, current: StatsTotals, elapsedMsDelta: Long): TrafficRates? {
        if (previous == null || elapsedMsDelta <= 0L) return null
        val seconds = elapsedMsDelta / 1000.0
        val txDelta = current.txBytes - previous.txBytes
        val rxDelta = current.rxBytes - previous.rxBytes
        val txRate = if (txDelta >= 0L) txDelta / seconds else 0.0
        val rxRate = if (rxDelta >= 0L) rxDelta / seconds else 0.0
        return TrafficRates(uploadBytesPerSec = txRate, downloadBytesPerSec = rxRate)
    }

    fun peers(
        previous: Map<String, PeerCounters>?,
        currentPeers: List<PeerInfo>,
        elapsedMsDelta: Long,
    ): Map<String, TrafficRates> {
        if (previous == null || elapsedMsDelta <= 0L) return emptyMap()
        val seconds = elapsedMsDelta / 1000.0
        val result = linkedMapOf<String, TrafficRates>()
        for (peer in currentPeers) {
            val key = peerStableKey(peer)
            val old = previous[key] ?: continue
            val txNow = peer.txBytes ?: continue
            val rxNow = peer.rxBytes ?: continue
            val txOld = old.txBytes ?: continue
            val rxOld = old.rxBytes ?: continue
            val txDelta = txNow - txOld
            val rxDelta = rxNow - rxOld
            result[key] = TrafficRates(
                uploadBytesPerSec = if (txDelta >= 0L) txDelta / seconds else 0.0,
                downloadBytesPerSec = if (rxDelta >= 0L) rxDelta / seconds else 0.0,
            )
        }
        return result
    }

    fun baseline(elapsedMs: Long, totals: StatsTotals, peers: List<PeerInfo>): RateBaseline =
        RateBaseline(
            elapsedMs = elapsedMs,
            totals = totals,
            peers = peers.associate { peerStableKey(it) to PeerCounters(it.rxBytes, it.txBytes) },
        )
}
