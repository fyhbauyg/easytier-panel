package com.congge.easytierpanel.ui

import com.congge.easytierpanel.data.NodeInfo
import com.congge.easytierpanel.data.NodeRow
import com.congge.easytierpanel.data.PeerCenterNode
import com.congge.easytierpanel.data.StatsTotals
import com.congge.easytierpanel.data.TrafficRates
import com.congge.easytierpanel.data.TrafficSample
import com.congge.easytierpanel.data.VpnPortalInfo
import com.congge.easytierpanel.data.ActiveConfigSnapshot
import com.congge.easytierpanel.data.ConfigFileMode
import com.congge.easytierpanel.data.DeviceExtras
import com.congge.easytierpanel.data.ModuleRuntimeStatus
import com.congge.easytierpanel.data.NetworkRuntimeState
import com.congge.easytierpanel.data.PeerInfo
import com.congge.easytierpanel.data.RouteInfo
import com.congge.easytierpanel.data.SamplingSettings
import com.congge.easytierpanel.data.DisplaySettings

enum class LoadPhase {
    INITIALIZING,
    STARTING,
    DISABLED,
    READY,
    NO_ROOT,
    MODULE_MISSING,
    ERROR,
}

data class AppLogEntry(
    val timeLabel: String,
    val message: String,
)

data class ConfigEditorUiState(
    val mode: ConfigFileMode? = null,
    val path: String = "",
    val draft: String = "",
    val original: String = "",
    val hasBackup: Boolean = false,
    val canSwitchBackToArgs: Boolean = false,
    val tomlExists: Boolean = true,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
) {
    val dirty: Boolean get() = draft != original
    val canSave: Boolean get() = !loading && !busy && draft.isNotBlank()
}

data class PanelUiState(
    val phase: LoadPhase = LoadPhase.INITIALIZING,
    val refreshing: Boolean = true,
    val node: NodeInfo? = null,
    val rows: List<NodeRow> = emptyList(),
    val peers: List<PeerInfo> = emptyList(),
    val routes: List<RouteInfo> = emptyList(),
    val peerCenters: List<PeerCenterNode> = emptyList(),
    val totals: StatsTotals? = null,
    val latestRates: TrafficRates? = null,
    val trafficHistory: List<TrafficSample> = emptyList(),
    val logs: List<String> = emptyList(),
    val appErrors: List<AppLogEntry> = emptyList(),
    val errorMessage: String? = null,
    val logError: String? = null,
    val lastUpdatedWallMs: Long? = null,
    val lastUpdatedElapsedMs: Long? = null,
    val vpnPortal: VpnPortalInfo? = null,
    val vpnLoading: Boolean = false,
    val vpnError: String? = null,
    // v2: controlled module lifecycle
    val runtimeStatus: ModuleRuntimeStatus = ModuleRuntimeStatus(moduleEnabled = true, coreRunning = false),
    val settings: SamplingSettings = SamplingSettings(),
    val display: DisplaySettings = DisplaySettings(),
    val controlBusy: Boolean = false,
    val controlTargetEnabled: Boolean? = null,
    val controlError: String? = null,
    val controlNotice: String? = null,
    // v2: lazy local device runtime panels
    val extras: DeviceExtras? = null,
    val extrasLoading: Boolean = false,
    val extrasError: String? = null,
    // v2: raw active config exists only while the editor UI is open
    val editor: ConfigEditorUiState? = null,
    val update: com.congge.easytierpanel.data.UpdateUiState = com.congge.easytierpanel.data.UpdateUiState(),
) {
    val hasData: Boolean get() = node != null
    val stable: Boolean get() = phase == LoadPhase.READY && errorMessage == null
    val runtimeState: NetworkRuntimeState
        get() = when {
            controlBusy && controlTargetEnabled == true -> NetworkRuntimeState.STARTING
            controlBusy && controlTargetEnabled == false -> NetworkRuntimeState.STOPPING
            !runtimeStatus.moduleEnabled -> NetworkRuntimeState.STOPPED
            runtimeStatus.coreRunning -> NetworkRuntimeState.RUNNING
            else -> NetworkRuntimeState.STARTING
        }
    val networkOnline: Boolean get() = stable && runtimeStatus.runningNormally
}

/** Pure state transitions, kept here so failure-retention is covered by JVM tests. */
object PanelReducer {
    const val MAX_HISTORY_POINTS = 60
    const val MAX_APP_ERRORS = 40

    fun recordError(state: PanelUiState, message: String, timeLabel: String): PanelUiState {
        val entry = AppLogEntry(timeLabel = timeLabel, message = message)
        return state.copy(appErrors = (state.appErrors + entry).takeLast(MAX_APP_ERRORS))
    }

    /** Keep node, rows, chart history and logs untouched; only annotate the failure. */
    fun pollFailure(state: PanelUiState, message: String, timeLabel: String): PanelUiState {
        val withError = recordError(state, message, timeLabel)
        return withError.copy(
            phase = if (state.hasData) LoadPhase.READY else LoadPhase.ERROR,
            refreshing = false,
            errorMessage = message,
        )
    }

    fun noRoot(state: PanelUiState, message: String, timeLabel: String): PanelUiState {
        val withError = recordError(state, message, timeLabel)
        return withError.copy(
            phase = if (state.hasData) LoadPhase.READY else LoadPhase.NO_ROOT,
            refreshing = false,
            errorMessage = message,
        )
    }

    fun moduleMissing(state: PanelUiState, message: String, timeLabel: String): PanelUiState {
        val withError = recordError(state, message, timeLabel)
        return withError.copy(
            phase = if (state.hasData) LoadPhase.READY else LoadPhase.MODULE_MISSING,
            refreshing = false,
            errorMessage = message,
        )
    }

    fun appendHistory(
        history: List<TrafficSample>,
        sample: TrafficSample,
        maxPoints: Int = MAX_HISTORY_POINTS,
    ): List<TrafficSample> = (history + sample).takeLast(maxPoints.coerceIn(1, SamplingSettings.MAX_POINTS))
}
