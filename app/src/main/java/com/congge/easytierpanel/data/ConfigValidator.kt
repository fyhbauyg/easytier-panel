package com.congge.easytierpanel.data

class ConfigValidationException(message: String) : EasyTierPanelException(message)

/**
 * The Magisk module expands command_args unquoted in its shell script. Besides the
 * module's documented no-quote rule, reject shell metacharacters so a saved editor
 * draft can never become shell syntax. config.toml is passed as a quoted -c path.
 */
object ConfigValidator {
    const val MAX_COMMAND_ARGS = 8_192
    const val MAX_CONFIG_TOML = 65_536

    fun validate(mode: ConfigFileMode, draft: String): String? {
        if (draft.isBlank()) return "内容不能为空"
        return when (mode) {
            ConfigFileMode.COMMAND_ARGS -> validateCommandArgs(draft)
            ConfigFileMode.CONFIG_TOML -> validateToml(draft)
        }
    }

    private fun validateCommandArgs(draft: String): String? {
        if (draft.length > MAX_COMMAND_ARGS) return "启动参数过长（上限 $MAX_COMMAND_ARGS 字符）"
        if (!draft.trimStart().startsWith("--")) return "启动参数应以 -- 选项开头"
        if (draft.contains('"') || draft.contains('\'')) return "启动参数不能包含单引号或双引号（模块限制）"
        val allowedBreaks = setOf('\n', '\r', '\t')
        val forbidden = draft.firstOrNull { ch ->
            !(ch.isLetterOrDigit() && ch.code < 128) && ch !in " _-.:/=," && ch !in allowedBreaks
        }
        if (forbidden != null) {
            return "启动参数含不支持的字符：${describeChar(forbidden)}。仅允许 ASCII 字母数字、空格和 _ - . : / = , 及换行"
        }
        return null
    }

    private fun validateToml(draft: String): String? {
        if (draft.length > MAX_CONFIG_TOML) return "配置文件过长（上限 $MAX_CONFIG_TOML 字符）"
        val badControl = draft.firstOrNull { ch ->
            (ch.code < 0x20 && ch != '\n' && ch != '\r' && ch != '\t') || ch.code == 0x7F
        }
        if (badControl != null) return "配置文件包含不可见控制字符（0x${badControl.code.toString(16)}）"
        if (!draft.contains('=')) return "配置文件缺少 key = value 内容"
        return null
    }

    private fun describeChar(ch: Char): String =
        if (ch.code in 0x20..0x7E) "'$ch'" else "U+${ch.code.toString(16).uppercase().padStart(4, '0')}"
}
