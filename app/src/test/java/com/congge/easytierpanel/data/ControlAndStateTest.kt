package com.congge.easytierpanel.data

import com.congge.easytierpanel.ui.LoadPhase
import com.congge.easytierpanel.ui.PanelReducer
import com.congge.easytierpanel.ui.PanelUiState
import com.congge.easytierpanel.ui.ConfigEditorUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlAndStateTest {
    @Test
    fun commandArgsValidator_acceptsTheRealShapeAndRejectsShellSyntax() {
        val sampleShape = "--config-server tcp://et-web.console.easytier.net:22020/etk_TESTTOKEN0123456789abcdef --machine-id xixi\n--hostname Redmi-M2007J22C"
        assertNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, sampleShape))
        assertNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, "--machine-id xixi --hostname Phone"))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, ""))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, "hostname=xixi"))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, "--machine-id \"xixi\""))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, "--machine-id 'xixi'"))
        for (bad in listOf("--machine-id xixi; reboot", "--hostname \$(id)", "--hostname `id`", "--hostname a|b", "--hostname a>b", "--hostname a&b", "--hostname 中文")) {
            assertNotNull("expected reject: $bad", ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, bad))
        }
        assertNotNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, "--" + "a".repeat(ConfigValidator.MAX_COMMAND_ARGS)))
    }

    @Test
    fun tomlValidator_checksNonEmptyShapeAndControlCharacters() {
        val toml = "hostname = \"Phone\"\ninstance_name = \"demo-net\"\n\n[network_identity]\nnetwork_name = \"demo-net\"\n"
        assertNull(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, toml))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, "  \n "))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, "not a toml document"))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, "hostname = \"bad\u0000value\""))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, "hostname = \"bad\u0007value\""))
        assertNotNull(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, "a = " + "x".repeat(ConfigValidator.MAX_CONFIG_TOML)))
    }

    @Test
    fun runtimeState_distinguishesRunningStoppedAndTransitions() {
        val running = PanelUiState(
            phase = LoadPhase.READY,
            refreshing = false,
            node = NodeInfo(hostname = "Phone"),
            runtimeStatus = ModuleRuntimeStatus(moduleEnabled = true, coreRunning = true),
        )
        assertEquals(NetworkRuntimeState.RUNNING, running.runtimeState)
        assertTrue(running.networkOnline)
        assertFalse(running.copy(errorMessage = "timeout").networkOnline)

        val starting = PanelUiState(
            phase = LoadPhase.STARTING,
            refreshing = false,
            runtimeStatus = ModuleRuntimeStatus(moduleEnabled = true, coreRunning = false),
        )
        assertEquals(NetworkRuntimeState.STARTING, starting.runtimeState)
        assertFalse(starting.networkOnline)

        val stopped = PanelUiState(
            phase = LoadPhase.DISABLED,
            refreshing = false,
            runtimeStatus = ModuleRuntimeStatus(moduleEnabled = false, coreRunning = false),
        )
        assertEquals(NetworkRuntimeState.STOPPED, stopped.runtimeState)
        assertFalse(stopped.networkOnline)

        val stopping = running.copy(controlBusy = true, controlTargetEnabled = false)
        assertEquals(NetworkRuntimeState.STOPPING, stopping.runtimeState)
        val enabling = stopped.copy(controlBusy = true, controlTargetEnabled = true)
        assertEquals(NetworkRuntimeState.STARTING, enabling.runtimeState)
        assertEquals(NetworkRuntimeState.STOPPED, enabling.copy(controlBusy = false, controlTargetEnabled = null).runtimeState)
    }

    @Test
    fun runtimeStatus_onlyNormallyWhenEnabledAndProcessAlive() {
        assertTrue(ModuleRuntimeStatus(moduleEnabled = true, coreRunning = true).runningNormally)
        assertFalse(ModuleRuntimeStatus(moduleEnabled = false, coreRunning = false).runningNormally)
        assertFalse(ModuleRuntimeStatus(moduleEnabled = false, coreRunning = true).runningNormally)
        assertFalse(ModuleRuntimeStatus(moduleEnabled = true, coreRunning = false).runningNormally)
    }

    @Test
    fun pollFailure_keepsRuntimeNoticeAndCachedNode() {
        val ready = PanelUiState(
            phase = LoadPhase.READY,
            refreshing = false,
            node = NodeInfo(hostname = "Phone"),
            runtimeStatus = ModuleRuntimeStatus(moduleEnabled = true, coreRunning = true),
            controlNotice = "已启用模块",
        )
        val failed = PanelReducer.pollFailure(ready, "node 查询超时（5 秒）", "03:40:00")
        assertEquals(LoadPhase.READY, failed.phase)
        assertEquals("Phone", failed.node?.hostname)
        assertEquals(ready.runtimeStatus, failed.runtimeStatus)
        assertEquals("已启用模块", failed.controlNotice)
        assertEquals(NetworkRuntimeState.RUNNING, failed.runtimeState)
    }

    @Test
    fun samplingSettings_defaultsRangesAndStrictInputValidation() {
        val defaults = SamplingSettings()
        assertEquals(2_000, defaults.intervalMs)
        assertEquals(120, defaults.maxPoints)
        assertEquals("-240 秒", defaults.windowLabel())
        assertEquals("每 2 秒采样", defaults.intervalChipLabel())

        assertEquals(16, SamplingSettings.MIN_INTERVAL_MS)
        assertEquals(5_000, SamplingSettings.MAX_INTERVAL_MS)
        assertEquals(10, SamplingSettings.MIN_POINTS)
        assertEquals(2_000, SamplingSettings.MAX_POINTS)
        assertNull(SamplingSettings.parseInputs("16", "10").error)
        assertEquals(SamplingSettings(16, 10), SamplingSettings.parseInputs("16", "10").settings)
        assertEquals(SamplingSettings(5000, 2000), SamplingSettings.parseInputs(" 5000 ", " 2000 ").settings)
        for ((interval, points) in listOf("15" to "120", "5001" to "120", "2000" to "9", "2000" to "2001", "abc" to "120", "2000" to "12.5", "" to "120")) {
            val result = SamplingSettings.parseInputs(interval, points)
            assertNull(result.settings)
            assertNotNull(result.error)
        }
        assertEquals(SamplingSettings(16, 2000), SamplingSettings.sanitize(1, 99999))
        assertEquals(SamplingSettings(2000, 120), SamplingSettings.sanitize(null, null))
    }

    @Test
    fun samplingLabels_followIntervalAndPointCount() {
        assertEquals("-1.9 秒", SamplingSettings(16, 120).windowLabel())
        assertEquals("-5 秒", SamplingSettings(500, 10).windowLabel())
        assertEquals("-160 秒", SamplingSettings(500, 320).windowLabel())
        assertEquals("-100 秒", SamplingSettings(500, 200).windowLabel())
        assertEquals("-90 秒", SamplingSettings(1500, 60).windowLabel())
        assertEquals("每 16 ms 采样", SamplingSettings(16, 120).intervalChipLabel())
        assertEquals("每 500 ms 采样", SamplingSettings(500, 120).intervalChipLabel())
        assertEquals("每 1.5 秒采样", SamplingSettings(1500, 60).intervalChipLabel())
        assertEquals("每 5 秒采样", SamplingSettings(5000, 2000).intervalChipLabel())
    }

    @Test
    fun historyLimit_isConfigurableUpTo2000() {
        var history = emptyList<TrafficSample>()
        for (i in 0 until 150) history = PanelReducer.appendHistory(history, TrafficSample(i * 16L, i.toLong(), i.toDouble(), 0.0), 120)
        assertEquals(120, history.size)
        assertEquals(30L * 16L, history.first().atElapsedMs)
        assertEquals(149L * 16L, history.last().atElapsedMs)
        val trimmed = history.takeLast(10)
        assertEquals(10, trimmed.size)
        assertEquals(140L * 16L, trimmed.first().atElapsedMs)
    }

    @Test
    fun editorDraftFlags_switchRequiresCleanDraftAndKnownBackupState() {
        val args = ConfigEditorUiState(
            mode = ConfigFileMode.COMMAND_ARGS,
            draft = "--machine-id xixi",
            original = "--machine-id xixi",
            tomlExists = true,
        )
        assertFalse(args.dirty)
        assertTrue(args.tomlExists)
        assertFalse(args.canSwitchBackToArgs)
        val toml = args.copy(
            mode = ConfigFileMode.CONFIG_TOML,
            draft = "hostname = \"Phone\"\n",
            original = "hostname = \"Phone\"\n",
            canSwitchBackToArgs = true,
        )
        assertFalse(toml.dirty)
        assertTrue(toml.canSwitchBackToArgs)
        assertTrue(toml.copy(draft = toml.draft + "# edited").dirty)
    }

    @Test
    fun displaySettings_defaultAllVisibleAndRoundTripEverySwitch() {
        val defaults = DisplaySettings()
        assertTrue(defaults.disabledKeys().isEmpty())
        assertFalse(defaults.isHeaderEmpty())
        assertTrue(defaults.hasTrafficPanelContent())
        assertTrue(defaults.hasAnyTableColumn())

        val hidden = setOf(
            DisplaySettings.KEY_NETWORK_NAME,
            DisplaySettings.KEY_UPLOAD_RATE,
            DisplaySettings.KEY_TRAFFIC_CHART,
            DisplaySettings.KEY_TABLE_LOSS_RATE,
            DisplaySettings.KEY_MODULE_CONTROL,
        )
        val parsed = DisplaySettings.fromDisabledKeys(hidden)
        assertFalse(parsed.networkName)
        assertFalse(parsed.uploadRate)
        assertFalse(parsed.trafficChart)
        assertFalse(parsed.tableLossRate)
        assertFalse(parsed.moduleControl)
        assertTrue(parsed.downloadRate)
        assertTrue(parsed.tableNat)
        assertEquals(hidden, parsed.disabledKeys())
    }

    @Test
    fun displaySettings_emptyGroupsAreDetectable() {
        val headerOff = DisplaySettings(
            networkName = false,
            runtimeStatus = false,
            instanceId = false,
            hostAddress = false,
            natGrade = false,
        )
        assertTrue(headerOff.isHeaderEmpty())
        val trafficOff = DisplaySettings(
            samplingBadge = false,
            uploadRate = false,
            downloadRate = false,
            trafficChart = false,
            nodeDetails = false,
            vpnPortal = false,
            eventLogs = false,
        )
        assertFalse(trafficOff.hasTrafficPanelContent())
        val columnsOff = DisplaySettings(
            tableIpv4 = false,
            tableHostname = false,
            tableRoute = false,
            tableProtocol = false,
            tableNat = false,
            tableLatency = false,
            tableLossRate = false,
            tableUpload = false,
            tableDownload = false,
        )
        assertFalse(columnsOff.hasAnyTableColumn())
    }

    @Test
    fun lossFormatter_showsOneDecimalPercentOrDash() {
        assertEquals("0.0%", ByteSize.formatLossPercent(0.0))
        assertEquals("12.5%", ByteSize.formatLossPercent(12.5))
        assertEquals("—", ByteSize.formatLossPercent(null))
        assertEquals("—", ByteSize.formatLossPercent(Double.NaN))
    }
}
