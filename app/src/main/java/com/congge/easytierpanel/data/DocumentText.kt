package com.congge.easytierpanel.data

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

class DocumentFormatException(message: String) : EasyTierPanelException(message)

/** Bounded, strict UTF-8 decoding for user-selected config documents. */
object DocumentText {
    const val MAX_IMPORT_BYTES = 262_144

    fun decodeConfigUtf8(bytes: ByteArray, maxBytes: Int = MAX_IMPORT_BYTES): String {
        if (bytes.size > maxBytes) throw DocumentFormatException("所选文件过大，最大允许 $maxBytes 字节")
        if (bytes.any { it == 0.toByte() }) throw DocumentFormatException("所选文件包含二进制内容，不是文本配置")
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val text = try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: Exception) {
            throw DocumentFormatException("所选文件不是有效的 UTF-8 文本")
        }
        return text.removePrefix("\uFEFF")
    }
}
