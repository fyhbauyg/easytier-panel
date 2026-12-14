package com.congge.easytierpanel.data

import android.content.Context

/** Persisted visibility switches for dashboard information and node-table columns. */
data class DisplaySettings(
    val networkName: Boolean = true,
    val runtimeStatus: Boolean = true,
    val instanceId: Boolean = true,
    val hostAddress: Boolean = true,
    val natGrade: Boolean = true,
    val samplingBadge: Boolean = true,
    val uploadRate: Boolean = true,
    val downloadRate: Boolean = true,
    val trafficChart: Boolean = true,
    val nodeDetails: Boolean = true,
    val vpnPortal: Boolean = true,
    val eventLogs: Boolean = true,
    val moduleControl: Boolean = true,
    val nodeTable: Boolean = true,
    val tableIpv4: Boolean = true,
    val tableHostname: Boolean = true,
    val tableRoute: Boolean = true,
    val tableProtocol: Boolean = true,
    val tableNat: Boolean = true,
    val tableLatency: Boolean = true,
    val tableLossRate: Boolean = true,
    val tableUpload: Boolean = true,
    val tableDownload: Boolean = true,
) {
    fun isHeaderEmpty(): Boolean = !networkName && !runtimeStatus && !instanceId && !hostAddress && !natGrade

    fun hasTrafficPanelContent(): Boolean =
        samplingBadge || uploadRate || downloadRate || trafficChart || nodeDetails || vpnPortal || eventLogs

    fun hasAnyTableColumn(): Boolean =
        tableIpv4 || tableHostname || tableRoute || tableProtocol || tableNat ||
            tableLatency || tableLossRate || tableUpload || tableDownload

    internal fun disabledKeys(): Set<String> = buildSet {
        if (!networkName) add(KEY_NETWORK_NAME)
        if (!runtimeStatus) add(KEY_RUNTIME_STATUS)
        if (!instanceId) add(KEY_INSTANCE_ID)
        if (!hostAddress) add(KEY_HOST_ADDRESS)
        if (!natGrade) add(KEY_NAT_GRADE)
        if (!samplingBadge) add(KEY_SAMPLING_BADGE)
        if (!uploadRate) add(KEY_UPLOAD_RATE)
        if (!downloadRate) add(KEY_DOWNLOAD_RATE)
        if (!trafficChart) add(KEY_TRAFFIC_CHART)
        if (!nodeDetails) add(KEY_NODE_DETAILS)
        if (!vpnPortal) add(KEY_VPN_PORTAL)
        if (!eventLogs) add(KEY_EVENT_LOGS)
        if (!moduleControl) add(KEY_MODULE_CONTROL)
        if (!nodeTable) add(KEY_NODE_TABLE)
        if (!tableIpv4) add(KEY_TABLE_IPV4)
        if (!tableHostname) add(KEY_TABLE_HOSTNAME)
        if (!tableRoute) add(KEY_TABLE_ROUTE)
        if (!tableProtocol) add(KEY_TABLE_PROTOCOL)
        if (!tableNat) add(KEY_TABLE_NAT)
        if (!tableLatency) add(KEY_TABLE_LATENCY)
        if (!tableLossRate) add(KEY_TABLE_LOSS_RATE)
        if (!tableUpload) add(KEY_TABLE_UPLOAD)
        if (!tableDownload) add(KEY_TABLE_DOWNLOAD)
    }

    companion object {
        const val KEY_NETWORK_NAME = "networkName"
        const val KEY_RUNTIME_STATUS = "runtimeStatus"
        const val KEY_INSTANCE_ID = "instanceId"
        const val KEY_HOST_ADDRESS = "hostAddress"
        const val KEY_NAT_GRADE = "natGrade"
        const val KEY_SAMPLING_BADGE = "samplingBadge"
        const val KEY_UPLOAD_RATE = "uploadRate"
        const val KEY_DOWNLOAD_RATE = "downloadRate"
        const val KEY_TRAFFIC_CHART = "trafficChart"
        const val KEY_NODE_DETAILS = "nodeDetails"
        const val KEY_VPN_PORTAL = "vpnPortal"
        const val KEY_EVENT_LOGS = "eventLogs"
        const val KEY_MODULE_CONTROL = "moduleControl"
        const val KEY_NODE_TABLE = "nodeTable"
        const val KEY_TABLE_IPV4 = "tableIpv4"
        const val KEY_TABLE_HOSTNAME = "tableHostname"
        const val KEY_TABLE_ROUTE = "tableRoute"
        const val KEY_TABLE_PROTOCOL = "tableProtocol"
        const val KEY_TABLE_NAT = "tableNat"
        const val KEY_TABLE_LATENCY = "tableLatency"
        const val KEY_TABLE_LOSS_RATE = "tableLossRate"
        const val KEY_TABLE_UPLOAD = "tableUpload"
        const val KEY_TABLE_DOWNLOAD = "tableDownload"

        fun fromDisabledKeys(hidden: Set<String>): DisplaySettings = DisplaySettings(
            networkName = KEY_NETWORK_NAME !in hidden,
            runtimeStatus = KEY_RUNTIME_STATUS !in hidden,
            instanceId = KEY_INSTANCE_ID !in hidden,
            hostAddress = KEY_HOST_ADDRESS !in hidden,
            natGrade = KEY_NAT_GRADE !in hidden,
            samplingBadge = KEY_SAMPLING_BADGE !in hidden,
            uploadRate = KEY_UPLOAD_RATE !in hidden,
            downloadRate = KEY_DOWNLOAD_RATE !in hidden,
            trafficChart = KEY_TRAFFIC_CHART !in hidden,
            nodeDetails = KEY_NODE_DETAILS !in hidden,
            vpnPortal = KEY_VPN_PORTAL !in hidden,
            eventLogs = KEY_EVENT_LOGS !in hidden,
            moduleControl = KEY_MODULE_CONTROL !in hidden,
            nodeTable = KEY_NODE_TABLE !in hidden,
            tableIpv4 = KEY_TABLE_IPV4 !in hidden,
            tableHostname = KEY_TABLE_HOSTNAME !in hidden,
            tableRoute = KEY_TABLE_ROUTE !in hidden,
            tableProtocol = KEY_TABLE_PROTOCOL !in hidden,
            tableNat = KEY_TABLE_NAT !in hidden,
            tableLatency = KEY_TABLE_LATENCY !in hidden,
            tableLossRate = KEY_TABLE_LOSS_RATE !in hidden,
            tableUpload = KEY_TABLE_UPLOAD !in hidden,
            tableDownload = KEY_TABLE_DOWNLOAD !in hidden,
        )
    }
}

class DisplaySettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(SamplingSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): DisplaySettings {
        val hidden = prefs.getStringSet(KEY_HIDDEN, emptySet())?.toSet() ?: emptySet()
        return DisplaySettings.fromDisabledKeys(hidden)
    }

    fun save(settings: DisplaySettings) {
        prefs.edit().putStringSet(KEY_HIDDEN, settings.disabledKeys()).apply()
    }

    companion object {
        const val KEY_HIDDEN = "hidden_display_items"
    }
}
