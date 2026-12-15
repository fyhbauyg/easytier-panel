package com.congge.easytierpanel.data

import java.util.Base64

/**
 * Read-only access to the Magisk module. Five CLI commands are sampled for one data snapshot;
 * the module log is read separately so a log read failure never discards a good sample.
 */
class EasyTierRepository(
    private val root: RootShell = RootShell(),
    private val parser: EasyTierJsonParser = EasyTierJsonParser(),
) {
    suspend fun ensureRoot(): Boolean = root.ensureRoot()

    fun resetRootSession() = root.resetSession()

    suspend fun moduleAvailable(): Boolean {
        val command = "if [ -x $CLI_PATH ]; then echo ET_MODULE_OK; elif [ -d $MODULE_DIR ]; then echo ET_MODULE_NO_CLI; else echo ET_MODULE_MISSING; fi"
        val result = try {
            root.run("模块探测", command)
        } catch (e: RootUnavailableException) {
            throw e
        } catch (e: EasyTierCommandException) {
            throw EasyTierCommandException("无法检查 EasyTier Magisk 模块")
        }
        return result.code == 0 && result.stdout.trim() == "ET_MODULE_OK"
    }

    suspend fun fetchCoreData(): CollectedData {
        val nodeRaw = runCli("node", "node")
        val peerRaw = runCli("peer", "peer")
        val routeRaw = runCli("route", "route")
        val statsRaw = runCli("stats show", "stats show")
        val peerCenterRaw = runCli("peer-center", "peer-center")

        val parsed = try {
            val node0 = parser.parseNode(nodeRaw)
            val node = if (node0.networkName.isNullOrBlank()) {
                node0.copy(networkName = readNetworkNameFallback())
            } else {
                node0
            }
            CollectedData(
                node = node,
                peers = parser.parsePeers(peerRaw),
                routes = parser.parseRoutes(routeRaw),
                peerCenters = parser.parsePeerCenters(peerCenterRaw),
                stats = parser.parseStats(statsRaw),
            )
        } catch (e: DataParseException) {
            throw EasyTierCommandException("数据解析失败：${e.message}")
        } catch (e: Exception) {
            throw EasyTierCommandException("数据解析失败：返回结构异常")
        }
        return parsed
    }

    /** Root-only, read-only tail -n 100; bearer tokens in log lines are masked before use. */
    suspend fun readLog(): List<String> {
        val result = root.run("事件日志", "tail -n 100 $LOG_PATH")
        if (result.code != 0) {
            throw EasyTierCommandException("读取模块日志失败（退出码 ${result.code}）")
        }
        return result.stdout.lineSequence()
            .map { redactLogLine(it) }
            .toList()
            .takeLast(100)
    }

    suspend fun fetchVpnPortal(): VpnPortalInfo {
        val raw = runCli("vpn-portal", "vpn-portal")
        return try {
            parser.parseVpnPortal(raw)
        } catch (e: DataParseException) {
            throw EasyTierCommandException("VPN 门户数据解析失败")
        }
    }

    /** Root-only read of the module's control surface; creates or changes nothing. */
    suspend fun readRuntimeStatus(): ModuleRuntimeStatus {
        val command = "if [ -f $DISABLE_FILE ]; then echo ET_STATE=disabled; else echo ET_STATE=enabled; fi; " +
            "if pidof easytier-core >/dev/null 2>&1; then echo ET_CORE=running; else echo ET_CORE=stopped; fi"
        val result = root.run("读取运行状态", command)
        if (result.code != 0) throw EasyTierCommandException("读取模块运行状态失败（退出码 ${result.code}）")
        val lines = result.stdout.lines().map { it.trim() }
        val enabled = when {
            "ET_STATE=enabled" in lines -> true
            "ET_STATE=disabled" in lines -> false
            else -> throw EasyTierCommandException("无法识别模块运行状态")
        }
        val running = when {
            "ET_CORE=running" in lines -> true
            "ET_CORE=stopped" in lines -> false
            enabled -> false
            else -> false
        }
        return ModuleRuntimeStatus(moduleEnabled = enabled, coreRunning = running)
    }

    /**
     * Uses Magisk's standard module "disable" flag. The module's own watchdog observes
     * it: it terminates easytier-core when disabled, and restarts it when re-enabled.
     */
    suspend fun setModuleEnabled(enabled: Boolean): ModuleRuntimeStatus {
        val command = if (enabled) {
            "rm -f $DISABLE_FILE; RC=\$?; sync; echo ET_CONTROL_RC=\$RC; echo ET_CONTROL=enabled"
        } else {
            "umask 022; : > $DISABLE_FILE; RC=\$?; chmod 0644 $DISABLE_FILE; sync; echo ET_CONTROL_RC=\$RC; echo ET_CONTROL=disabled"
        }
        val result = root.run(if (enabled) "启用模块" else "停用模块", command, 8_000L)
        if (result.code != 0 || "ET_CONTROL_RC=0" !in result.stdout || "ET_CONTROL=${if (enabled) "enabled" else "disabled"}" !in result.stdout) {
            throw EasyTierCommandException(if (enabled) "启用模块失败" else "停用模块失败")
        }
        return readRuntimeStatus()
    }

    /** Lazy on-demand Proxy / ACL / Connector queries for the local device sheet. */
    suspend fun fetchDeviceExtras(): DeviceExtras {
        val proxyRaw = runCli("proxy", "proxy")
        val aclRaw = runCli("acl", "acl")
        val connectorsRaw = runCli("connector list", "connector list")
        return try {
            DeviceExtras(
                proxiesJson = parser.parseProxies(proxyRaw),
                connectors = parser.parseConnectors(connectorsRaw),
                acl = parser.parseAcl(aclRaw),
                loadedAtWallMs = System.currentTimeMillis(),
            )
        } catch (e: DataParseException) {
            throw EasyTierCommandException("详情数据解析失败")
        } catch (e: Exception) {
            throw EasyTierCommandException("详情数据解析失败")
        }
    }

    /** Returns the actually active config only: command_args wins when both files exist. */
    suspend fun loadActiveConfig(): ActiveConfigSnapshot {
        val command = "if [ -f $COMMAND_ARGS_FILE ]; then M=command_args; F=$COMMAND_ARGS_FILE; " +
            "elif [ -f $CONFIG_TOML ]; then M=config.toml; F=$CONFIG_TOML; else M=none; F=; fi; " +
            "B=0; [ -n \"\$F\" ] && [ -f \"\$F.panel.bak\" ] && B=1; " +
            "S=0; [ -f $ARGS_BAK ] && S=1; T=0; [ -f $CONFIG_TOML ] && T=1; " +
            "echo \"ET_META|\$M|\$B|\$S|\$T\"; [ -n \"\$F\" ] && cat \"\$F\""
        val result = root.run("读取生效配置", command)
        if (result.code != 0) throw EasyTierCommandException("读取生效配置失败（退出码 ${result.code}）")
        val firstLine = result.stdout.substringBefore('\n')
        val parts = firstLine.split('|')
        if (parts.size != 5 || parts[0] != "ET_META") throw EasyTierCommandException("生效配置返回格式异常")
        val mode = when (parts[1]) {
            "command_args" -> ConfigFileMode.COMMAND_ARGS
            "config.toml" -> ConfigFileMode.CONFIG_TOML
            else -> throw EasyTierCommandException("模块缺少可编辑的生效配置")
        }
        val content = result.stdout.substringAfter('\n', "")
        return ActiveConfigSnapshot(
            mode = mode,
            path = if (mode == ConfigFileMode.COMMAND_ARGS) COMMAND_ARGS_FILE else CONFIG_TOML,
            content = content,
            hasBackup = parts[2] == "1",
            argsBakExists = parts[3] == "1",
            tomlExists = parts[4] == "1",
        )
    }

    /**
     * Atomic root write: UTF-8 draft travels as base64 (never interpolated as shell syntax),
     * is decoded to a private temp file, then the previous active file is backed up.
     */
    suspend fun saveActiveConfig(mode: ConfigFileMode, draft: String): ActiveConfigSnapshot {
        ConfigValidator.validate(mode, draft)?.let { throw ConfigValidationException(it) }
        val target = if (mode == ConfigFileMode.COMMAND_ARGS) COMMAND_ARGS_FILE else CONFIG_TOML
        val backup = "$target.panel.bak"
        val tmp = "$target.panel.tmp"
        val modeCheck = if (mode == ConfigFileMode.COMMAND_ARGS) {
            "[ -f $target ]"
        } else {
            "[ ! -f $COMMAND_ARGS_FILE ] && [ -f $target ]"
        }
        val encoded = Base64.getEncoder().encodeToString(draft.toByteArray(Charsets.UTF_8))
        val command = "if $modeCheck; then :; else echo ET_CONFIG_MODE_CHANGED; exit 3; fi; " +
            "umask 077; printf '%s' '$encoded' | base64 -d > $tmp && chown 0:0 $tmp && chmod 0600 $tmp && " +
            "cp -p $target $backup && chmod 0600 $backup && mv -f $tmp $target && sync && echo ET_CONFIG_SAVED"
        val result = root.run("保存配置", command, 8_000L)
        if (result.code != 0 || "ET_CONFIG_SAVED" !in result.stdout) {
            root.run("清理配置临时文件", "rm -f $tmp", 3_000L)
            if ("ET_CONFIG_MODE_CHANGED" in result.stdout) {
                throw EasyTierCommandException("生效的配置文件已变化，请重新打开编辑器")
            }
            throw EasyTierCommandException("配置保存失败（退出码 ${result.code}）")
        }
        return loadActiveConfig()
    }

    /** Reads config.toml directly even while command_args is the active startup source. */
    suspend fun loadConfigToml(): ActiveConfigSnapshot {
        val command = "if [ -f $CONFIG_TOML ]; then B=0; [ -f \"$CONFIG_TOML.panel.bak\" ] && B=1; " +
            "echo \"ET_TOML|\$B\"; cat $CONFIG_TOML; else echo ET_TOML|missing; exit 4; fi"
        val result = root.run("读取 config.toml", command)
        val firstLine = result.stdout.substringBefore('\n')
        val parts = firstLine.split('|')
        if (result.code != 0 || parts.size != 2 || parts[0] != "ET_TOML" || parts[1] == "missing") {
            throw EasyTierCommandException("模块缺少 config.toml")
        }
        return ActiveConfigSnapshot(
            mode = ConfigFileMode.CONFIG_TOML,
            path = CONFIG_TOML,
            content = result.stdout.substringAfter('\n', ""),
            hasBackup = parts[1] == "1",
            argsBakExists = false,
            tomlExists = true,
        )
    }

    /** Base64 read avoids text-channel newline normalization, preserving the file byte for byte. */
    suspend fun readConfigTomlRawBytes(): ByteArray {
        val result = root.run(
            "导出 config.toml",
            "if [ -f $CONFIG_TOML ]; then base64 $CONFIG_TOML; else echo ET_TOML_MISSING; exit 4; fi",
        )
        if (result.code != 0 || "ET_TOML_MISSING" in result.stdout) {
            throw EasyTierCommandException("模块缺少 config.toml")
        }
        val encoded = result.stdout.filterNot { it.isWhitespace() }
        if (encoded.isEmpty()) throw EasyTierCommandException("config.toml 读取结果为空")
        return try {
            Base64.getMimeDecoder().decode(encoded)
        } catch (e: IllegalArgumentException) {
            throw EasyTierCommandException("config.toml 导出数据解码失败")
        }
    }

    /**
     * Imports config.toml regardless of whether command_args currently takes precedence.
     * The caller decides whether the core needs a restart by checking the active mode.
     */
    suspend fun saveConfigToml(draft: String): ActiveConfigSnapshot {
        ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, draft)?.let { throw ConfigValidationException(it) }
        val backup = "$CONFIG_TOML.panel.bak"
        val tmp = "$CONFIG_TOML.panel.tmp"
        val encoded = Base64.getEncoder().encodeToString(draft.toByteArray(Charsets.UTF_8))
        val command = "if [ -f $CONFIG_TOML ]; then :; else echo ET_CONFIG_MISSING; exit 3; fi; " +
            "umask 077; printf '%s' '$encoded' | base64 -d > $tmp && chown 0:0 $tmp && chmod 0600 $tmp && " +
            "cp -p $CONFIG_TOML $backup && chmod 0600 $backup && mv -f $tmp $CONFIG_TOML && sync && echo ET_CONFIG_SAVED"
        val result = root.run("导入 config.toml", command, 8_000L)
        if (result.code != 0 || "ET_CONFIG_SAVED" !in result.stdout) {
            root.run("清理配置临时文件", "rm -f $tmp", 3_000L)
            if ("ET_CONFIG_MISSING" in result.stdout) throw EasyTierCommandException("模块缺少 config.toml")
            throw EasyTierCommandException("config.toml 保存失败（退出码 ${result.code}）")
        }
        return loadConfigToml()
    }

    /**
     * Switches the module's startup source without editing either file body:
     * command_args -> command_args.bak makes config.toml active; moving the .bak back
     * restores startup-argument mode. The caller restarts core through the watchdog.
     */
    suspend fun switchStartupMode(): ActiveConfigSnapshot {
        val command = "if [ -f $COMMAND_ARGS_FILE ] && [ -f $CONFIG_TOML ]; then " +
            "mv -f $COMMAND_ARGS_FILE $ARGS_BAK && sync && echo ET_SWITCHED=config.toml; " +
            "elif [ ! -f $COMMAND_ARGS_FILE ] && [ -f $ARGS_BAK ] && [ -f $CONFIG_TOML ]; then " +
            "mv -f $ARGS_BAK $COMMAND_ARGS_FILE && sync && echo ET_SWITCHED=command_args; " +
            "else echo ET_SWITCH_UNAVAILABLE; exit 7; fi"
        val result = root.run("切换启动选项", command, 8_000L)
        if (result.code != 0 || "ET_SWITCHED=" !in result.stdout) {
            if ("ET_SWITCH_UNAVAILABLE" in result.stdout) {
                throw EasyTierCommandException("没有可切换的启动配置文件")
            }
            throw EasyTierCommandException("切换启动选项失败（退出码 ${result.code}）")
        }
        return loadActiveConfig()
    }

    /** The watchdog brings easytier-core back with the newly saved config. */
    suspend fun restartCore(): Boolean {
        val command = "PIDS=\$(pidof easytier-core 2>/dev/null); if [ -n \"\$PIDS\" ]; then kill -TERM \$PIDS; fi; sync; echo ET_RESTART_SENT"
        val result = root.run("重启 EasyTier 核心", command, 5_000L)
        if (result.code != 0 || "ET_RESTART_SENT" !in result.stdout) {
            throw EasyTierCommandException("通知核心重启失败")
        }
        return true
    }

    /** Read the current core PID for confirming that a restart produced a new process. */
    suspend fun readCorePid(): Int? {
        val result = root.run("读取核心 PID", "pidof easytier-core 2>/dev/null", 5_000L)
        return result.stdout.trim().split(Regex("\\s+")).firstOrNull()?.toIntOrNull()
    }

    private suspend fun readNetworkNameFallback(): String? {
        val command = "if [ -f $CONFIG_TOML ]; then cat $CONFIG_TOML; fi"
        return runCatching { root.run("读取配置", command) }
            .getOrNull()
            ?.takeIf { it.code == 0 }
            ?.stdout
            ?.let(parser::extractNetworkName)
    }

    private suspend fun runCli(label: String, arguments: String): String {
        val result = root.run(label, "$CLI_PATH -o json $arguments")
        if (result.code != 0) {
            throw EasyTierCommandException("$label 查询失败（退出码 ${result.code}）")
        }
        if (result.stdout.isBlank()) {
            throw EasyTierCommandException("$label 查询没有返回数据")
        }
        return result.stdout
    }

    companion object {
        const val MODULE_DIR = "/data/adb/modules/easytier_magisk"
        const val CLI_PATH = "$MODULE_DIR/easytier-cli"
        const val LOG_PATH = "$MODULE_DIR/log.log"
        const val CONFIG_TOML = "$MODULE_DIR/config/config.toml"
        const val COMMAND_ARGS_FILE = "$MODULE_DIR/config/command_args"
        const val ARGS_BAK = "$COMMAND_ARGS_FILE.bak"
        const val DISABLE_FILE = "$MODULE_DIR/disable"

        internal fun redactLogLine(line: String): String {
            return redactSensitiveText(line)
        }
    }
}
