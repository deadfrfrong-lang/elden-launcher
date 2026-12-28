package dev.elden.launcher

import dev.elden.launcher.ps4.SfoParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SfoParserTest {

    @Test
    fun `title lookups return the values for their requested keys`() {
        val data = ByteBuffer.allocate(96).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(SfoParser.MAGIC)
            putInt(0x00000101)
            putInt(52)
            putInt(67)
            putInt(2)
            putShort(0)
            putShort(SfoParser.FMT_UTF8.toShort())
            putInt(10)
            putInt(10)
            putInt(0)
            putShort(9)
            putShort(SfoParser.FMT_UTF8.toShort())
            putInt(11)
            putInt(11)
            putInt(10)
            put("TITLE_ID\u0000TITLE\u0000".toByteArray(Charsets.UTF_8))
            put("CUSA18581\u0000ELDEN RING\u0000".toByteArray(Charsets.UTF_8))
        }.array()

        val parser = SfoParser(data)
        assertEquals("ELDEN RING", parser.title())
        assertEquals("CUSA18581", parser.titleId())
    }
}
