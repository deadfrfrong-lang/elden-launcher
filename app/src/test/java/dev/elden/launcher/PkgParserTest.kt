package dev.elden.launcher

import dev.elden.launcher.ps4.PkgParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PkgParserTest {

    /** Build a synthetic 0x2000-header PKG with one plaintext names + param.sfo entry. */
    private fun syntheticPkg(): ByteArray {
        val out = ByteArrayOutputStream()
        val header = ByteBuffer.allocate(0x2000).order(ByteOrder.BIG_ENDIAN)
        header.putInt(0x7F434E54)          // magic
        header.putInt(0x81000001.toInt())  // pkg_type
        header.putInt(0)                   // 0x008
        header.putInt(1)                   // file_count @0x0C
        header.putInt(2)                   // entry_count @0x10
        header.putShort(2)                 // 0x14
        header.putShort(2)                 // 0x16
        header.putInt(0x2A80)              // entry table offset @0x18
        header.putInt(0)                   // 0x1C
        header.putLong(0x2000)             // body offset
        header.putLong(0x1000)             // body size
        header.putLong(0x3000)             // content offset
        header.putLong(0x1000)             // content size
        val contentId = "EP0700-CUSA18581_00-ELDENRING000000".toByteArray(Charsets.US_ASCII)
        val cid = ByteArray(0x24); System.arraycopy(contentId, 0, cid, 0, contentId.size)
        header.put(cid)                    // @0x40
        header.position(0x74); header.putInt(0x1A)   // content type GD
        header.position(0x78); header.putInt(0x02000000)
        header.position(0x410); header.putLong(0x900000) // pfs offset
        header.position(0x418); header.putLong(0x502B0000) // pfs size
        header.position(0x430); header.putLong(0x5C2B0000) // pkg size
        out.write(header.array())

        // entry table @0x2A80: [0]=names (0x200), [1]=param.sfo (0x1000, plaintext)
        val table = ByteBuffer.allocate(0x40).order(ByteOrder.BIG_ENDIAN)
        table.putInt(0x200); table.putInt(0); table.putInt(0x40000000.toInt()); table.putInt(0)
        table.putInt(0x2B00); table.putInt(10); table.putLong(0)
        table.putInt(0x1000); table.putInt(0); table.putInt(0x40000000.toInt()); table.putInt(0)
        table.putInt(0x2B10); table.putInt(0x40); table.putLong(0)
        while (out.size() < 0x2A80) out.write(0)
        out.write(table.array())

        // names blob @0x2B00: "param.sfo\u0000"
        val names = "param.sfo\u0000".toByteArray()
        while (out.size() < 0x2B00) out.write(0)
        out.write(names)
        while (out.size() < 0x2B10) out.write(0)
        val sfo = ByteArray(0x40)
        out.write(sfo)
        while (out.size() < 0x2B50) out.write(0)
        return out.toByteArray()
    }

    private class MemSrc(
        private val data: ByteArray,
        private val maxRead: Int = Int.MAX_VALUE,
    ) : PkgParser.PkgSource {
        override fun readAt(offset: Long, buffer: ByteArray, bufferOffset: Int, len: Int): Int {
            val o = offset.toInt()
            val n = minOf(len, maxRead, data.size - o)
            if (n <= 0) return -1
            System.arraycopy(data, o, buffer, bufferOffset, n)
            return n
        }
        override fun size(): Long = data.size.toLong()
        override fun close() {}
    }

    @Test
    fun `parses header with correct magic and title id`() {
        val parser = PkgParser(MemSrc(syntheticPkg()))
        val h = parser.parseHeader()
        assertEquals("CUSA18581", h.titleId)
        assertEquals(2L, h.entryCount)
        assertEquals(0x1AL, h.contentType)
    }

    @Test
    fun `rejects bad magic`() {
        val data = syntheticPkg().also { it[0] = 0 }
        val parser = PkgParser(MemSrc(data))
        var threw = false
        try { parser.parseHeader() } catch (e: Exception) { threw = true }
        assertTrue(threw)
    }

    @Test
    fun `entry table resolves names`() {
        val parser = PkgParser(MemSrc(syntheticPkg()))
        val h = parser.parseHeader()
        val entries = parser.parseEntries(h)
        assertEquals(2, entries.size)
        assertEquals("param.sfo", entries[1].name)
    }

    @Test
    fun `reads header tables and names across short reads`() {
        val parser = PkgParser(MemSrc(syntheticPkg(), maxRead = 7))
        val header = parser.parseHeader()

        assertEquals("param.sfo", parser.parseEntries(header)[1].name)
    }

    @Test
    fun `rejects unreasonable entry counts before allocating`() {
        val data = syntheticPkg().also {
            ByteBuffer.wrap(it).order(ByteOrder.BIG_ENDIAN).putInt(0x10, Int.MAX_VALUE)
        }
        val parser = PkgParser(MemSrc(data))
        val header = parser.parseHeader()

        assertThrows(IOException::class.java) { parser.parseEntries(header) }
    }

    @Test
    fun `reports encrypted entries without trying to decrypt them`() {
        val data = syntheticPkg().also {
            ByteBuffer.wrap(it).order(ByteOrder.BIG_ENDIAN).putInt(0x2AA8, 0xC0000000.toInt())
        }
        val parser = PkgParser(MemSrc(data))
        val header = parser.parseHeader()
        val report = parser.verify(header, parser.parseEntries(header))

        assertEquals(1, report.encryptedEntryCount)
        assertTrue(report.hasEncryptedEntries)
    }

    @Test
    fun `verify flags missing entries`() {
        val parser = PkgParser(MemSrc(syntheticPkg()))
        val h = parser.parseHeader()
        val entries = parser.parseEntries(h)
        val report = parser.verify(h, entries)
        assertTrue(report.issues.any { it.contains("icon0") })
    }
}
