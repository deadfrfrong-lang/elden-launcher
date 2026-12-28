package dev.elden.launcher.ps4

import java.io.IOException

/**
 * Minimal param.sfo reader — enough to pull TITLE and TITLE_ID out of the
 * plaintext param.sfo entry inside a PS4 PKG.
 *
 * SFO format (psdevwiki.com/ps4/Param.sfo):
 *  u32 magic 0x00PSF, u32 version, u32 key_table_start, u32 data_table_start,
 *  u32 entries_count; then per entry: key_offset u32, data_fmt u16,
 *  data_len u32, data_max_len u32, data_offset u32.
 */
class SfoParser(private val data: ByteArray) {

    companion object {
        const val MAGIC = 0x00505346 // 'PSF' with leading zero
        const val FMT_UTF8_SPECIAL = 0x0004
        const val FMT_UTF8 = 0x0204
        const val FMT_INT32 = 0x0404
        private const val MAX_ENTRY_COUNT = 100_000
    }

    fun title(): String = string("TITLE") ?: ""
    fun titleId(): String = string("TITLE_ID") ?: ""
    fun version(): String = string("APP_VER") ?: string("VERSION") ?: ""

    fun string(key: String): String? {
        val bb = java.nio.ByteBuffer.wrap(data).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        if (bb.remaining() < 20) return null
        val magic = bb.int
        if (magic != MAGIC) throw IOException("Not param.sfo (magic=0x${magic.toString(16)})")
        bb.int // version
        val keyTableStart = bb.int
        val dataTableStart = bb.int
        val count = bb.int
        if (keyTableStart !in data.indices || dataTableStart !in data.indices ||
            count !in 0..MAX_ENTRY_COUNT || 20L + count.toLong() * 16L > data.size
        ) {
            throw IOException("Invalid param.sfo table bounds")
        }

        repeat(count) {
            val keyOffset = bb.short.toInt() and 0xFFFF
            val fmt = bb.short.toInt() and 0xFFFF
            val dataLen = bb.int
            bb.int // dataMaxLen
            val dataOffset = bb.int
            if (fmt == FMT_UTF8 || fmt == FMT_UTF8_SPECIAL) {
                val entryKey = readCString(keyTableStart.toLong() + keyOffset)
                if (entryKey == key) {
                    val start = dataTableStart.toLong() + dataOffset
                    if (dataLen < 0 || start < 0L || start + dataLen > data.size) {
                        throw IOException("Invalid param.sfo value bounds for $key")
                    }
                    if (dataLen > 0) {
                        return String(data, start.toInt(), dataLen, Charsets.UTF_8).trimEnd('\u0000')
                    }
                }
            }
        }
        return null
    }

    private fun readCString(at: Long): String {
        if (at !in 0 until data.size.toLong()) return ""
        val start = at.toInt()
        var end = start
        while (end < data.size && data[end] != 0.toByte()) end++
        return String(data, start, end - start, Charsets.UTF_8)
    }
}
