package com.congge.easytierpanel.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DocumentTextTest {
    @Test
    fun decodesUtf8AndStripsBomForTomlImport() {
        val original = "hostname = \"红米手机\"\n[flags]\ndefault_protocol = \"tcp\"\n"
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + original.toByteArray(Charsets.UTF_8)
        val decoded = DocumentText.decodeConfigUtf8(withBom)
        assertEquals(original, decoded)
        assertEquals(null, ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, decoded))
    }

    @Test
    fun commandArgsImportUsesSameValidationAsEditor() {
        val valid = "--config-server tcp://localhost:22020/etk_TESTONLY\n--machine-id lab-phone"
        assertEquals(valid, DocumentText.decodeConfigUtf8(valid.toByteArray()))
        assertEquals(null, ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, valid))
        val injected = "{\"hostname\":\"OnePlus\"}"
        assertNotNull(ConfigValidator.validate(ConfigFileMode.COMMAND_ARGS, injected))
        // Config import/export targets config.toml only; startup arguments are not valid TOML.
        assertNotNull(ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, valid))
    }

    @Test
    fun tomlImportAcceptsCommentedTemplateAndKeepsContentExact() {
        val template = """
            instance_name = "default"
            dhcp = false
            #ipv4="192.168.1.2"
            listeners = [
                "tcp://0.0.0.0:11010",
                "udp://0.0.0.0:11010",
            ]
            [network_identity]
            network_name = "default"
            network_secret = ""
            [[peer]]
            #uri = "协议://中转ip:端口"
            [flags]
            default_protocol = "tcp"
        """.trimIndent()
        val decoded = DocumentText.decodeConfigUtf8(template.toByteArray(Charsets.UTF_8))
        assertEquals(template, decoded)
        assertEquals(null, ConfigValidator.validate(ConfigFileMode.CONFIG_TOML, decoded))
    }

    @Test
    fun rejectsBinaryOversizeAndMalformedUtf8Documents() {
        val nul = "hostname = \"x\"\u0000".toByteArray()
        assertEquals("所选文件包含二进制内容，不是文本配置", assertThrows(DocumentFormatException::class.java) {
            DocumentText.decodeConfigUtf8(nul)
        }.message)
        assertEquals("所选文件过大，最大允许 4 字节", assertThrows(DocumentFormatException::class.java) {
            DocumentText.decodeConfigUtf8("abcde".toByteArray(), maxBytes = 4)
        }.message)
        val badUtf8 = byteArrayOf(0x68, 0x6F, 0xC3.toByte(), 0x28)
        val error = assertThrows(DocumentFormatException::class.java) {
            DocumentText.decodeConfigUtf8(badUtf8)
        }
        assertEquals("所选文件不是有效的 UTF-8 文本", error.message)
    }
}
