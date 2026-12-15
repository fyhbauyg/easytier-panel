package com.congge.easytierpanel.ui

import android.os.SystemClock
import android.app.Application
import android.net.Uri
import android.widget.Toast
import com.congge.easytierpanel.BuildConfig
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.congge.easytierpanel.data.ConfigValidator
import com.congge.easytierpanel.data.ConfigFileMode
import com.congge.easytierpanel.data.DocumentFormatException
import com.congge.easytierpanel.data.DocumentText
import com.congge.easytierpanel.data.DisplaySettings
import com.congge.easytierpanel.data.DisplaySettingsStore
import com.congge.easytierpanel.data.EasyTierPanelException
import com.congge.easytierpanel.data.EasyTierRepository
import com.congge.easytierpanel.data.GraphicalConfigCodec
import com.congge.easytierpanel.data.ModuleRuntimeStatus
import com.congge.easytierpanel.data.NodeListBuilder
import com.congge.easytierpanel.data.RateBaseline
import com.congge.easytierpanel.data.RootUnavailableException
import com.congge.easytierpanel.data.SamplingSettings
import com.congge.easytierpanel.data.SamplingSettingsStore
import com.congge.easytierpanel.data.TrafficCalculator
import com.congge.easytierpanel.data.TrafficSample
import com.congge.easytierpanel.data.UpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Foreground-only sampler (user-configurable interval/history) plus explicitly confirmed module controls.
 * Read polling never writes. Lifecycle/config actions run only from user button handlers.
 */
class PanelViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: EasyTierRepository = EasyTierRepository(),
    private val settingsStore: SamplingSettingsStore = SamplingSettingsStore(application),
    private val displayStore: DisplaySettingsStore = DisplaySettingsStore(application),
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(PanelUiState(settings = settingsStore.load(), display = displayStore.load()))
    val state: StateFlow<PanelUiState> = _state.asStateFlow()

    private val pollMutex = Mutex()
    private var pollJob: Job? = null
    private var vpnJob: Job? = null
    private var extrasJob: Job? = null
    private var controlJob: Job? = null
    private var editorJob: Job? = null
    private var documentJob: Job? = null
    private var updateJob: Job? = null
    private var baseline: RateBaseline? = null
    private var moduleVerified = false

    init {
        checkForUpdates(silent = true)
    }

    fun checkForUpdates(silent: Boolean = false, showDialog: Boolean = false) {
        if (updateJob?.isActive == true) return
        val app = getApplication<Application>()
        if (silent && !UpdateManager.shouldCheckOnLaunch(app)) return
        _state.update { old ->
            old.copy(update = old.update.copy(checking = true, error = null, status = if (silent) old.update.status else "正在检查更新…"))
        }
        updateJob = viewModelScope.launch {
            try {
                val info = withContext(Dispatchers.IO) { UpdateManager.check(app) }
                _state.update { old ->
                    val update = old.update
                    if (info != null) {
                        old.copy(update = update.copy(
                            checking = false,
                            info = info,
                            status = "发现新版本 v${info.version}",
                            error = null,
                            dialogVisible = update.dialogVisible || showDialog,
                        ))
                    } else {
                        old.copy(update = update.copy(checking = false, info = null, status = "已是最新版本 v${BuildConfig.VERSION_NAME}", error = null))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { old ->
                    if (silent) old.copy(update = old.update.copy(checking = false))
                    else old.copy(update = old.update.copy(checking = false, status = null, error = t.message ?: "检查更新失败"))
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        if (_state.value.update.downloading) return
        _state.update { old -> old.copy(update = old.update.copy(dialogVisible = false)) }
    }

    fun downloadAndInstallUpdate() {
        val info = _state.value.update.info ?: return
        if (_state.value.update.downloading) return
        val app = getApplication<Application>()
        _state.update { old ->
            old.copy(update = old.update.copy(downloading = true, progress = 0, error = null, status = "正在下载 v${info.version}…"))
        }
        updateJob = viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    UpdateManager.downloadApk(app, info) { pct ->
                        _state.update { old -> old.copy(update = old.update.copy(progress = pct, status = "正在下载 v${info.version}  $pct%")) }
                    }
                }
                val opened = withContext(Dispatchers.Main) { UpdateManager.install(app, file) }
                _state.update { old ->
                    old.copy(update = old.update.copy(
                        downloading = false,
                        progress = 100,
                        dialogVisible = false,
                        status = if (opened) "下载完成，请在系统安装界面确认更新" else "下载完成，未能启动系统安装界面",
                        error = if (opened) null else "请允许安装未知应用后重试",
                    ))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { old ->
                    old.copy(update = old.update.copy(downloading = false, status = null, error = t.message ?: "下载更新失败"))
                }
            }
        }
    }

    fun onForeground() {
        if (pollJob?.isActive == true) return
        baseline = null
        pollJob = viewModelScope.launch { pollLoop() }
    }

    fun onBackground() {
        pollJob?.cancel()
        pollJob = null
        baseline = null
        _state.update { it.copy(refreshing = false) }
    }

    fun refresh() {
        if (pollJob?.isActive != true) return
        viewModelScope.launch { pollOnce(showRefreshing = true) }
    }

    /**
     * Persists sampling settings. Changing the interval resets timing-dependent rate state
     * and history (the chart x-axis is linked to the interval); changing only the point
     * count trims/keeps existing samples immediately.
     */
    fun updateSamplingSettings(requested: SamplingSettings) {
        val safe = SamplingSettings.sanitize(requested.intervalMs, requested.maxPoints)
        val old = _state.value
        settingsStore.save(safe)
        val intervalChanged = safe.intervalMs != old.settings.intervalMs
        val wasPolling = pollJob?.isActive == true
        if (intervalChanged) {
            pollJob?.cancel()
            pollJob = null
            baseline = null
        }
        _state.update { current ->
            current.copy(
                settings = safe,
                trafficHistory = if (intervalChanged) emptyList() else current.trafficHistory.takeLast(safe.maxPoints),
                latestRates = if (intervalChanged) null else current.latestRates,
                rows = if (intervalChanged) {
                    current.rows.map { it.copy(uploadBytesPerSec = null, downloadBytesPerSec = null) }
                } else {
                    current.rows
                },
                refreshing = if (intervalChanged && wasPolling) true else current.refreshing,
            )
        }
        if (intervalChanged && wasPolling) {
            pollJob = viewModelScope.launch { pollLoop() }
        }
    }

    fun updateDisplaySettings(requested: DisplaySettings) {
        displayStore.save(requested)
        _state.update { it.copy(display = requested) }
    }

    /** Import a TOML file into config.toml, backup the old TOML and restart only when it is active. */
    fun importConfigFromUri(uri: Uri) {
        if (documentJob?.isActive == true || controlJob?.isActive == true) return
        _state.update {
            it.copy(
                controlBusy = true,
                controlTargetEnabled = null,
                controlError = null,
                controlNotice = null,
            )
        }
        documentJob = viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { readDocumentBytes(uri, DocumentText.MAX_IMPORT_BYTES) }
                val text = DocumentText.decodeConfigUtf8(bytes)
                val active = repository.loadActiveConfig()
                repository.saveConfigToml(text)
                val tomlIsActive = active.mode == ConfigFileMode.CONFIG_TOML
                val running = _state.value.runtimeStatus.runningNormally
                var restartError: String? = null
                if (tomlIsActive && running) {
                    try {
                        repository.restartCore()
                    } catch (t: Throwable) {
                        restartError = userMessage(t)
                    }
                }
                val restarted = tomlIsActive && running
                if (restarted) baseline = null
                val message = when {
                    restartError != null -> "config.toml 已导入并备份原文件，但$restartError"
                    !tomlIsActive -> "config.toml 已导入并备份；当前使用 command_args，切换启动项后生效"
                    running -> "config.toml 已导入并备份原文件，已通知 easytier-core 重启，等待恢复…"
                    else -> "config.toml 已导入并备份；模块已停用，将在启用时生效"
                }
                _state.update {
                    it.copy(
                        controlBusy = false,
                        controlTargetEnabled = null,
                        controlNotice = if (restartError == null) message else null,
                        controlError = if (restartError == null) null else message,
                        extras = if (restarted) null else it.extras,
                        latestRates = if (restarted) null else it.latestRates,
                    )
                }
                showToast(message)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val message = "导入配置失败：${documentErrorMessage(t)}"
                _state.update {
                    it.copy(
                        controlBusy = false,
                        controlTargetEnabled = null,
                        controlError = message,
                        controlNotice = null,
                    )
                }
                showToast(message)
            }
        }
    }

    /** Export config.toml itself, even when command_args is the active startup source. */
    fun exportConfigToUri(uri: Uri) {
        if (documentJob?.isActive == true) return
        documentJob = viewModelScope.launch {
            try {
                val raw = repository.readConfigTomlRawBytes()
                writeDocumentBytes(uri, raw)
                _state.update { it.copy(controlNotice = "config.toml 已导出", controlError = null) }
                showToast("config.toml 已导出")
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val message = "导出配置失败：${documentErrorMessage(t)}"
                _state.update { it.copy(controlError = message, controlNotice = null) }
                showToast(message)
            }
        }
    }

    /** Export sanitized module logs plus in-app errors to the chosen document URI. */
    fun exportLogsToUri(uri: Uri) {
        if (documentJob?.isActive == true) return
        documentJob = viewModelScope.launch {
            try {
                val freshLogs = try {
                    repository.readLog()
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    _state.value.logs
                }
                val errors = _state.value.appErrors
                val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
                val text = buildString {
                    appendLine("EasyTier Panel 日志导出")
                    appendLine("导出时间: $exportedAt")
                    appendLine("应用版本: ${com.congge.easytierpanel.BuildConfig.VERSION_NAME}")
                    appendLine("模块日志 ${freshLogs.size} 行；应用内错误 ${errors.size} 条。")
                    appendLine("令牌与拓扑标识已由面板掩码。")
                    appendLine()
                    appendLine("===== 模块日志 =====")
                    freshLogs.forEach { appendLine(EasyTierRepository.redactLogLine(it)) }
                    appendLine()
                    appendLine("===== 面板应用内错误 =====")
                    if (errors.isEmpty()) appendLine("无")
                    errors.asReversed().forEach { entry ->
                        appendLine("[${entry.timeLabel}] ${EasyTierRepository.redactLogLine(entry.message)}")
                    }
                }
                writeDocumentBytes(uri, text.toByteArray(Charsets.UTF_8))
                _state.update { it.copy(controlNotice = "日志已导出", controlError = null) }
                showToast("日志已导出")
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val message = "导出日志失败：${documentErrorMessage(t)}"
                _state.update { it.copy(controlError = message, controlNotice = null) }
                showToast(message)
            }
        }
    }

    private fun readDocumentBytes(uri: Uri, maxBytes: Int): ByteArray {
        val input = try {
            getApplication<Application>().contentResolver.openInputStream(uri)
        } catch (t: Throwable) {
            throw DocumentFormatException("无法读取所选文件")
        } ?: throw DocumentFormatException("无法读取所选文件")
        input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8_192)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw DocumentFormatException("所选文件过大，最大允许 $maxBytes 字节")
                output.write(buffer, 0, read)
            }
            return output.toByteArray()
        }
    }

    private suspend fun writeDocumentBytes(uri: Uri, bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            val output = try {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
            } catch (t: Throwable) {
                throw DocumentFormatException("无法打开导出文件")
            } ?: throw DocumentFormatException("无法打开导出文件")
            output.use { stream ->
                stream.write(bytes)
                stream.flush()
            }
        }
    }

    private fun documentErrorMessage(t: Throwable): String = when (t) {
        is DocumentFormatException -> t.message ?: "文件格式无效"
        is EasyTierPanelException -> t.message ?: "配置无效"
        is SecurityException -> "没有所选文件的读写权限"
        is java.io.IOException -> "读写所选文件失败"
        else -> "文件操作失败"
    }

    private fun showToast(message: String) {
        Toast.makeText(getApplication(), message, Toast.LENGTH_SHORT).show()
    }

    fun retry() {
        val snapshot = _state.value
        if (snapshot.phase == LoadPhase.NO_ROOT) {
            repository.resetRootSession()
            moduleVerified = false
        }
        if (!snapshot.hasData) {
            _state.value = snapshot.copy(
                phase = LoadPhase.INITIALIZING,
                errorMessage = null,
                refreshing = true,
            )
        } else {
            _state.value = snapshot.copy(refreshing = true)
        }
        baseline = null
        if (pollJob?.isActive != true) {
            pollJob = viewModelScope.launch { pollLoop() }
        } else {
            viewModelScope.launch { pollOnce(showRefreshing = true) }
        }
    }

    fun loadVpnPortal() {
        if (vpnJob?.isActive == true) return
        _state.update { it.copy(vpnLoading = true, vpnError = null) }
        vpnJob = viewModelScope.launch {
            try {
                val portal = repository.fetchVpnPortal()
                _state.update { it.copy(vpnPortal = portal, vpnLoading = false, vpnError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(vpnLoading = false, vpnError = userMessage(t)) }
            }
        }
    }

    /** Lazy Proxy/ACL/Connector snapshot for the local device detail tabs. */
    fun loadDeviceExtras() {
        if (extrasJob?.isActive == true) return
        val snapshot = _state.value
        if (!snapshot.runtimeStatus.runningNormally) {
            _state.update { it.copy(extrasLoading = false, extrasError = "核心未运行，暂时无法读取 Proxy / ACL 详情") }
            return
        }
        _state.update { it.copy(extrasLoading = true, extrasError = null) }
        extrasJob = viewModelScope.launch {
            try {
                val extras = repository.fetchDeviceExtras()
                _state.update { it.copy(extras = extras, extrasLoading = false, extrasError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(extrasLoading = false, extrasError = userMessage(t)) }
            }
        }
    }

    fun clearControlFeedback() {
        _state.update { it.copy(controlError = null, controlNotice = null) }
    }

    /**
     * Confirmed lifecycle action. Magisk's disable flag is handled by the module's own
     * watchdog: disabled -> core stopped and stays stopped; enabled -> watchdog starts core.
     */
    fun setModuleEnabled(enabled: Boolean) {
        if (controlJob?.isActive == true) return
        controlJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    controlBusy = true,
                    controlTargetEnabled = enabled,
                    controlError = null,
                    controlNotice = null,
                )
            }
            try {
                var status = repository.setModuleEnabled(enabled)
                if (callIsActive()) {
                    val deadline = SystemClock.elapsedRealtime() + CONTROL_WAIT_MS
                    while (SystemClock.elapsedRealtime() < deadline) {
                        val ready = if (enabled) status.moduleEnabled && status.coreRunning else !status.moduleEnabled && !status.coreRunning
                        if (ready) break
                        delay(450L)
                        status = repository.readRuntimeStatus()
                    }
                }
                baseline = null
                val reached = if (enabled) status.moduleEnabled && status.coreRunning else !status.moduleEnabled && !status.coreRunning
                val notice = when {
                    enabled && reached -> "已启用模块，easytier-core 已重新启动"
                    enabled -> "已移除停用标志，正在等待 easytier-core 启动…"
                    reached -> "已停用模块并断开全部连接。重启手机后仍保持停用，直到在此启用。"
                    else -> "已写入停用标志，正在等待核心退出…"
                }
                _state.update { old ->
                    applyRuntimeStatus(
                        state = old.copy(
                            runtimeStatus = status,
                            controlBusy = false,
                            controlTargetEnabled = null,
                            controlNotice = notice,
                        ),
                        runtime = status,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        controlBusy = false,
                        controlTargetEnabled = null,
                        controlError = userMessage(t),
                    )
                }
            }
        }
    }

    /** Restart the running core and wait until the watchdog brings up a new PID. */
    fun restartCore() {
        if (controlJob?.isActive == true) return
        controlJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    controlBusy = true,
                    controlTargetEnabled = true,
                    controlError = null,
                    controlNotice = "正在重启 easytier-core…",
                )
            }
            try {
                val before = repository.readRuntimeStatus()
                if (!before.moduleEnabled || !before.coreRunning) {
                    throw IllegalStateException("核心当前未运行，请先启用模块")
                }
                val oldPid = repository.readCorePid() ?: throw IllegalStateException("读取当前核心 PID 失败")
                repository.restartCore()
                var status = before
                var newPid: Int? = oldPid
                val deadline = SystemClock.elapsedRealtime() + CONTROL_WAIT_MS
                while (SystemClock.elapsedRealtime() < deadline) {
                    delay(350L)
                    if (!callIsActive()) return@launch
                    status = repository.readRuntimeStatus()
                    newPid = repository.readCorePid()
                    if (status.moduleEnabled && status.coreRunning && newPid != null && newPid != oldPid) break
                }
                val restarted = status.moduleEnabled && status.coreRunning && newPid != null && newPid != oldPid
                if (restarted) {
                    baseline = null
                    _state.update { old ->
                        applyRuntimeStatus(
                            state = old.copy(
                                runtimeStatus = status,
                                controlBusy = false,
                                controlTargetEnabled = null,
                                controlNotice = "核心已重启 · 新 PID $newPid",
                                controlError = null,
                                extras = null,
                                latestRates = null,
                            ),
                            runtime = status,
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            runtimeStatus = status,
                            controlBusy = false,
                            controlTargetEnabled = null,
                            controlNotice = null,
                            controlError = "已发送重启信号，但未在等待时间内确认新的核心 PID",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        controlBusy = false,
                        controlTargetEnabled = null,
                        controlNotice = null,
                        controlError = userMessage(t),
                    )
                }
            }
        }
    }

    fun openConfigEditor() {
        val existing = _state.value.editor
        if (existing != null) {
            if (existing.loading || existing.busy || existing.mode != null) return
        }
        _state.value = _state.value.copy(editor = ConfigEditorUiState(loading = true))
        editorJob = viewModelScope.launch {
            try {
                val snapshot = repository.loadActiveConfig()
                val baseline = GraphicalConfigCodec.canonicalize(snapshot.mode, snapshot.content)
                _state.update { old ->
                    old.copy(
                        editor = ConfigEditorUiState(
                            mode = snapshot.mode,
                            path = snapshot.path,
                            draft = baseline,
                            original = baseline,
                            hasBackup = snapshot.hasBackup,
                            canSwitchBackToArgs = snapshot.argsBakExists && snapshot.mode == com.congge.easytierpanel.data.ConfigFileMode.CONFIG_TOML,
                            tomlExists = snapshot.tomlExists,
                            loading = false,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { old ->
                    old.copy(editor = ConfigEditorUiState(loading = false, error = userMessage(t)))
                }
            }
        }
    }

    fun updateConfigDraft(text: String) {
        _state.update { old ->
            val editor = old.editor ?: return@update old
            old.copy(editor = editor.copy(draft = text, error = null, notice = null))
        }
    }

    fun dismissConfigEditor() {
        if (_state.value.editor?.busy == true) return
        _state.value = _state.value.copy(editor = null)
    }

    fun saveConfig() {
        val editor = _state.value.editor ?: return
        val mode = editor.mode ?: return
        if (editor.loading || editor.busy) return
        val validationError = ConfigValidator.validate(mode, editor.draft)
        if (validationError != null) {
            _state.update { old ->
                old.copy(editor = old.editor?.copy(error = validationError, notice = null))
            }
            return
        }
        _state.update { old -> old.copy(editor = old.editor?.copy(busy = true, error = null, notice = null)) }
        editorJob = viewModelScope.launch {
            var saved = false
            try {
                val snapshot = repository.saveActiveConfig(mode, editor.draft)
                saved = true
                val running = _state.value.runtimeStatus.runningNormally
                var restartError: String? = null
                if (running) {
                    try {
                        repository.restartCore()
                    } catch (t: Throwable) {
                        restartError = userMessage(t)
                    }
                }
                baseline = null
                if (restartError != null) {
                    _state.update { old ->
                        old.copy(
                            editor = old.editor?.copy(
                                draft = snapshot.content,
                                original = snapshot.content,
                                hasBackup = snapshot.hasBackup,
                                canSwitchBackToArgs = snapshot.argsBakExists && snapshot.mode == com.congge.easytierpanel.data.ConfigFileMode.CONFIG_TOML,
                                tomlExists = snapshot.tomlExists,
                                busy = false,
                                notice = "配置已保存并备份，但重启通知失败：$restartError",
                            )
                        )
                    }
                } else {
                    val notice = if (running) {
                        "配置已保存并备份，已通知 easytier-core 重启，等待新进程恢复…"
                    } else {
                        "配置已保存并备份；模块已停用，将在启用时按新配置启动"
                    }
                    _state.update { old ->
                        old.copy(
                            editor = null,
                            controlNotice = notice,
                            controlError = null,
                            extras = null,
                            latestRates = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { old ->
                    old.copy(
                        editor = old.editor?.copy(
                            busy = false,
                            error = userMessage(t),
                            notice = if (saved) "配置已保存并备份" else null,
                        )
                    )
                }
            }
        }
    }

    /**
     * Switch startup source by rename only: command_args -> command_args.bak activates
     * config.toml; moving .bak back activates startup arguments again. The editor stays
     * open and reloads the newly active file. Core restarts through the module watchdog.
     */
    fun switchStartupMode() {
        val editor = _state.value.editor ?: return
        val mode = editor.mode ?: return
        if (editor.loading || editor.busy) return
        if (editor.dirty) {
            _state.update { old -> old.copy(editor = old.editor?.copy(error = "切换启动选项会丢弃未保存草稿，请先保存或重新打开编辑器")) }
            return
        }
        if (mode == com.congge.easytierpanel.data.ConfigFileMode.COMMAND_ARGS && !editor.tomlExists) {
            _state.update { old -> old.copy(editor = old.editor?.copy(error = "模块目录缺少 config.toml，无法切换")) }
            return
        }
        if (mode == com.congge.easytierpanel.data.ConfigFileMode.CONFIG_TOML && !editor.canSwitchBackToArgs) {
            _state.update { old -> old.copy(editor = old.editor?.copy(error = "缺少 command_args.bak，无法切回启动参数模式")) }
            return
        }
        _state.update { old -> old.copy(editor = old.editor?.copy(busy = true, error = null, notice = null)) }
        editorJob = viewModelScope.launch {
            try {
                val snapshot = repository.switchStartupMode()
                val switchedBaseline = GraphicalConfigCodec.canonicalize(snapshot.mode, snapshot.content)
                val running = _state.value.runtimeStatus.runningNormally
                var restartError: String? = null
                if (running) {
                    try {
                        repository.restartCore()
                    } catch (t: Throwable) {
                        restartError = userMessage(t)
                    }
                }
                baseline = null
                val baseNotice = if (snapshot.mode == com.congge.easytierpanel.data.ConfigFileMode.CONFIG_TOML) {
                    "已切换为 config.toml 启动：command_args 已重命名为 command_args.bak"
                } else {
                    "已切回 command_args 启动：command_args.bak 已恢复为 command_args"
                }
                val notice = if (restartError != null) {
                    "$baseNotice，但$restartError"
                } else if (running) {
                    "$baseNotice；已通知 easytier-core 重启，等待新进程恢复…"
                } else {
                    "$baseNotice；模块已停用，将在启用时按该配置启动"
                }
                _state.update { old ->
                    old.copy(
                        editor = old.editor?.let {
                            ConfigEditorUiState(
                                mode = snapshot.mode,
                                path = snapshot.path,
                                draft = switchedBaseline,
                                original = switchedBaseline,
                                hasBackup = snapshot.hasBackup,
                                canSwitchBackToArgs = snapshot.argsBakExists && snapshot.mode == com.congge.easytierpanel.data.ConfigFileMode.CONFIG_TOML,
                                tomlExists = snapshot.tomlExists,
                                loading = false,
                                busy = false,
                                error = restartError,
                                notice = notice,
                            )
                        },
                        controlNotice = notice,
                        controlError = null,
                        extras = null,
                        latestRates = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { old ->
                    old.copy(editor = old.editor?.copy(busy = false, error = userMessage(t), notice = null))
                }
            }
        }
    }

    private suspend fun pollLoop() {
        while (currentCoroutineContext().isActive) {
            val started = SystemClock.elapsedRealtime()
            pollOnce(showRefreshing = _state.value.refreshing)
            val phase = _state.value.phase
            if (phase == LoadPhase.NO_ROOT || phase == LoadPhase.MODULE_MISSING) break
            val elapsed = SystemClock.elapsedRealtime() - started
            val interval = _state.value.settings.intervalMs.toLong()
            delay((interval - elapsed).coerceAtLeast(0L))
        }
    }

    private fun callIsActive(): Boolean =
        pollJob?.isActive == true || controlJob?.isActive == true || documentJob?.isActive == true

    /** Applies a stopped/starting runtime without touching control busy/notice/error fields. */
    private fun applyRuntimeStatus(state: PanelUiState, runtime: ModuleRuntimeStatus): PanelUiState {
        return if (!runtime.moduleEnabled) {
            baseline = null
            state.copy(
                phase = if (state.hasData) LoadPhase.READY else LoadPhase.DISABLED,
                refreshing = false,
                runtimeStatus = runtime,
                errorMessage = null,
                logError = null,
                latestRates = null,
                rows = state.rows.map { it.copy(uploadBytesPerSec = null, downloadBytesPerSec = null) },
                extras = null,
                extrasLoading = false,
                extrasError = null,
            )
        } else if (!runtime.coreRunning) {
            baseline = null
            state.copy(
                phase = if (state.hasData) LoadPhase.READY else LoadPhase.STARTING,
                refreshing = false,
                runtimeStatus = runtime,
                errorMessage = null,
                logError = null,
                latestRates = null,
                rows = state.rows.map { it.copy(uploadBytesPerSec = null, downloadBytesPerSec = null) },
                extras = null,
                extrasLoading = false,
                extrasError = null,
            )
        } else {
            state.copy(
                runtimeStatus = runtime,
                phase = if (!state.hasData && (state.phase == LoadPhase.DISABLED || state.phase == LoadPhase.STARTING)) {
                    LoadPhase.INITIALIZING
                } else {
                    state.phase
                },
            )
        }
    }

    private suspend fun pollOnce(showRefreshing: Boolean) {
        pollMutex.withLock {
            if (!currentCoroutineContext().isActive) return
            if (showRefreshing) {
                _state.update { it.copy(refreshing = true) }
            }
            try {
                if (!repository.ensureRoot()) {
                    baseline = null
                    _state.value = PanelReducer.noRoot(
                        _state.value,
                        "未获得 Root 权限，请在 Magisk 中允许本应用",
                        timeLabel(),
                    )
                    return
                }

                if (!moduleVerified) {
                    if (!repository.moduleAvailable()) {
                        baseline = null
                        _state.value = PanelReducer.moduleMissing(
                            _state.value,
                            "未检测到 EasyTier Magisk 模块或 easytier-cli",
                            timeLabel(),
                        )
                        return
                    }
                    moduleVerified = true
                }

                val runtime = repository.readRuntimeStatus()
                if (!runtime.runningNormally) {
                    if (_state.value.hasData) baseline = null
                    _state.update { applyRuntimeStatus(it, runtime) }
                    return
                }

                val data = repository.fetchCoreData()
                val elapsed = SystemClock.elapsedRealtime()
                val wall = System.currentTimeMillis()
                val previous = baseline
                val delta = if (previous == null) 0L else elapsed - previous.elapsedMs
                val totalsRate = TrafficCalculator.totals(previous?.totals, data.stats, delta)
                val peerRates = TrafficCalculator.peers(previous?.peers, data.peers, delta)
                val rows = NodeListBuilder.build(
                    node = data.node,
                    peers = data.peers,
                    routes = data.routes,
                    totalsRate = totalsRate,
                    peerRates = peerRates,
                )
                val sample = totalsRate?.let {
                    TrafficSample(
                        atElapsedMs = elapsed,
                        atWallMillis = wall,
                        uploadBytesPerSec = it.uploadBytesPerSec,
                        downloadBytesPerSec = it.downloadBytesPerSec,
                    )
                }
                var logError: String? = null
                var freshLogs: List<String>? = null
                try {
                    freshLogs = repository.readLog()
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    if (!currentCoroutineContext().isActive) return
                    logError = userMessage(t)
                }
                if (!currentCoroutineContext().isActive) return
                baseline = TrafficCalculator.baseline(elapsed, data.stats, data.peers)
                val old = _state.value
                var next = old.copy(
                    phase = LoadPhase.READY,
                    refreshing = false,
                    runtimeStatus = runtime,
                    node = data.node,
                    rows = rows,
                    peers = data.peers,
                    routes = data.routes,
                    peerCenters = data.peerCenters,
                    totals = data.stats,
                    latestRates = totalsRate,
                    trafficHistory = if (sample != null) {
                        PanelReducer.appendHistory(old.trafficHistory, sample, old.settings.maxPoints)
                    } else {
                        old.trafficHistory
                    },
                    logs = freshLogs ?: old.logs,
                    errorMessage = logError,
                    logError = logError,
                    lastUpdatedWallMs = wall,
                    lastUpdatedElapsedMs = elapsed,
                )
                if (logError != null) next = PanelReducer.recordError(next, logError, timeLabel())
                _state.value = next
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (!currentCoroutineContext().isActive) return
                val message = userMessage(t)
                if (t is RootUnavailableException) baseline = null
                _state.value = PanelReducer.pollFailure(_state.value, message, timeLabel())
            }
        }
    }

    private fun userMessage(t: Throwable): String {
        return when (t) {
            is EasyTierPanelException -> t.message ?: "EasyTier 操作失败"
            else -> "EasyTier 操作失败，请检查 Root 与模块状态"
        }
    }

    private fun timeLabel(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    override fun onCleared() {
        pollJob?.cancel()
        vpnJob?.cancel()
        extrasJob?.cancel()
        controlJob?.cancel()
        editorJob?.cancel()
        documentJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val POLL_PERIOD_MS = 2_000L
        private const val CONTROL_WAIT_MS = 16_000L
    }
}
