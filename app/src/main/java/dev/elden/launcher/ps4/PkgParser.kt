package dev.elden.launcher.ps4

import java.io.EOFException
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * PS4 PKG container parser.
 *
 * Implements header + entry-table parsing per the PS4 PKG format (see
 * psdevwiki.com/ps4/PKG_files):
 *
 *  - Fixed header fields occupy the first 0x1000 bytes and are big-endian.
 *  - magic `0x7F434E54` (\x7fCNT) at 0x000.
 *  - entry_count u32 @0x010, entry_table_offset u32 @0x018.
 *  - content_id[36] @0x040, content_type u32 @0x074, content_flags u32 @0x078.
 *  - pkg_size u64 @0x430, pfs_image_offset u64 @0x410, pfs_image_size u64 @0x418.
 *  - Entry table rows are 0x20 bytes:
 *    id u32, filename_offset u32, flags1 u32, flags2 u32, offset u32, size u32, pad u64.
 *  - flags1 bit31 = encrypted entry; flags2 bits 12..15 = key slot.
 *  - Entry 0x0200 holds the filenames table; entry 0x1000 = param.sfo;
 *    0x1200 = icon0.png.
 *
 * The parser is **decryption-free**: it reads plaintext metadata and exposes
 * the PFS image extents, but cannot install retail encrypted payloads.
 */
class PkgParser(private val source: PkgSource) : AutoCloseable {

    companion object {
        const val MAGIC = 0x7F434E54
        const val HEADER_SIZE = 0x1000
        const val ENTRY_SIZE = 0x20
        private const val MAX_ENTRY_COUNT = 1_000_000L
        private const val MAX_NAMES_SIZE = 16 * 1024 * 1024
        private const val MAX_PLAIN_ENTRY_SIZE = 128 * 1024 * 1024
        const val ENTRY_NAMES_ID = 0x0200L
        const val PARAM_SFO_ID = 0x1000L
        const val ICON0_ID = 0x1200L
        const val FLAG_ENCRYPTED = 0x80000000u
        const val KEY_INDEX_MASK = 0xF000u
        const val KEY_INDEX_SHIFT = 12
        const val TITLE_IDS = "CUSA18581,CUSA18723,CUSA28527,CUSA28863"
    }

    data class PkgHeader(
        val pkgType: Long,
        val fileCount: Long,
        val entryCount: Long,
        val entryTableOffset: Long,
        val bodyOffset: Long,
        val bodySize: Long,
        val contentOffset: Long,
        val contentSize: Long,
        val contentId: String,
        val drmType: Long,
        val contentType: Long,
        val contentFlags: Long,
        val pfsImageFlags: Long,
        val pfsImageOffset: Long,
        val pfsImageSize: Long,
        val pkgSize: Long,
        val titleId: String,
    ) {
        val isGamePatch: Boolean get() = (contentFlags and 0x00100000L) != 0L
        val isRemaster: Boolean get() = (contentFlags and 0x00400000L) != 0L
    }

    data class PkgEntry(
        val id: Long,
        val filenameOffset: Long,
        val flags1: Long,
        val flags2: Long,
        val offset: Long,
        val size: Long,
        val name: String,
    ) {
        val isEncrypted: Boolean get() = (flags1 and FLAG_ENCRYPTED.toLong()) != 0L
        val keyIndex: Int get() = ((flags2 and KEY_INDEX_MASK.toLong()) shr KEY_INDEX_SHIFT).toInt()
    }

    /** Abstracts file vs stream-backed PKG access (RandomAccessFile, SAF fd, HTTP range). */
    interface PkgSource {
        /** Read up to [len] bytes at [offset] into [buffer] at [bufferOffset]; returns count read. */
        fun readAt(offset: Long, buffer: ByteArray, bufferOffset: Int, len: Int): Int
        fun size(): Long
        fun close()
    }

    class FilePkgSource(private val raf: RandomAccessFile) : PkgSource {
        override fun readAt(offset: Long, buffer: ByteArray, bufferOffset: Int, len: Int): Int {
            raf.seek(offset)
            return raf.read(buffer, bufferOffset, len)
        }
        override fun size(): Long = raf.length()
        override fun close() = raf.close()
    }

    override fun close() = source.close()

    /** Parse fixed fields from the first 0x1000-byte big-endian header block. */
    fun parseHeader(): PkgHeader {
        val head = readExactAt(0, HEADER_SIZE, "PKG header")
        val buf = ByteBuffer.wrap(head).order(ByteOrder.BIG_ENDIAN)

        val magic = buf.int.toLong() and 0xFFFFFFFFL
        if (magic != MAGIC.toLong()) {
            throw IOException("Not a PS4 PKG (magic=0x${magic.toString(16)})")
        }

        buf.position(0x004); val pkgType = buf.int.toLong() and 0xFFFFFFFFL
        buf.position(0x00C); val fileCount = buf.int.toLong() and 0xFFFFFFFFL
        buf.position(0x010); val entryCount = buf.int.toLong() and 0xFFFFFFFFL
        buf.position(0x018); val tableOffset = buf.int.toLong() and 0xFFFFFFFFL
        buf.position(0x020); val bodyOffset = buf.long
        buf.position(0x028); val bodySize = buf.long
        buf.position(0x030); val contentOffset = buf.long
        buf.position(0x038); val contentSize = buf.long
        buf.position(0x040)
        val contentIdBytes = ByteArray(0x24)
        buf.get(contentIdBytes)
        val contentId = String(contentIdBytes, Charsets.US_ASCII).trimEnd('\u0000')
        buf.position(0x070); val drmType = buf.int.toLong() and 0xFFFFFFFFL
        buf.position(0x074); val contentType = buf.int.toLong() and 0xFFFFFFFFL
        buf.position(0x078); val contentFlags = buf.int.toLong() and 0xFFFFFFFFL
        buf.position(0x408); val pfsImageFlags = buf.long
        buf.position(0x410); val pfsImageOffset = buf.long
        buf.position(0x418); val pfsImageSize = buf.long
        buf.position(0x430); val pkgSize = buf.long

        // Title ID is chars 7..15 of content_id (e.g. EP4511-CUSA01114_00-...)
        val titleId = if (contentId.length >= 16) contentId.substring(7, 16) else ""

        return PkgHeader(
            pkgType, fileCount, entryCount, tableOffset,
            bodyOffset, bodySize, contentOffset, contentSize,
            contentId, drmType, contentType, contentFlags, pfsImageFlags,
            pfsImageOffset, pfsImageSize, pkgSize, titleId,
        )
    }

    /** Parse the full entry table; resolves names from the 0x0200 entry-names blob. */
    fun parseEntries(header: PkgHeader): List<PkgEntry> {
        if (header.entryCount !in 0L..MAX_ENTRY_COUNT) {
            throw IOException("Unreasonable PKG entry count: ${header.entryCount}")
        }
        val tableSize = header.entryCount * ENTRY_SIZE
        val table = readExactAt(header.entryTableOffset, tableSize.toInt(), "entry table")

        val entries = ArrayList<PkgEntry>(header.entryCount.toInt())
        val bb = ByteBuffer.wrap(table).order(ByteOrder.BIG_ENDIAN)
        var namesBlob: ByteArray? = null
        val raw = ArrayList<PkgEntry>(header.entryCount.toInt())

        for (i in 0 until header.entryCount.toInt()) {
            val id = bb.int.toLong() and 0xFFFFFFFFL
            val nameOff = bb.int.toLong() and 0xFFFFFFFFL
            val flags1 = bb.int.toLong() and 0xFFFFFFFFL
            val flags2 = bb.int.toLong() and 0xFFFFFFFFL
            val off = bb.int.toLong() and 0xFFFFFFFFL
            val size = bb.int.toLong() and 0xFFFFFFFFL
            bb.long // skip padding
            raw.add(PkgEntry(id, nameOff, flags1, flags2, off, size, ""))
            if (id == ENTRY_NAMES_ID) {
                if (size > MAX_NAMES_SIZE) throw IOException("PKG entry names table is too large")
                namesBlob = readExactAt(off, size.toInt(), "entry names")
            }
        }

        for (e in raw) {
            val name = namesBlob?.let { blob ->
                if (e.filenameOffset >= blob.size) return@let ""
                val start = e.filenameOffset.toInt()
                var end = start
                while (end < blob.size && blob[end] != 0.toByte()) end++
                String(blob, start, end - start, Charsets.US_ASCII)
            } ?: ""
            entries.add(e.copy(name = name))
        }
        return entries
    }

    /** Find the first entry with [id]. */
    fun findEntry(entries: List<PkgEntry>, id: Long): PkgEntry? = entries.firstOrNull { it.id == id }

    /** Read a plaintext entry's bytes (throws if the entry is encrypted). */
    fun readPlainEntry(header: PkgHeader, entry: PkgEntry): ByteArray {
        if (entry.isEncrypted) {
            throw IOException("Entry 0x${entry.id.toString(16)} is encrypted; cannot read plaintext")
        }
        if (entry.size > MAX_PLAIN_ENTRY_SIZE) throw IOException("PKG entry is too large to read into memory")
        return readExactAt(entry.offset, entry.size.toInt(), "entry 0x${entry.id.toString(16)}")
    }

    /**
     * Full sanity check used before accepting a PKG into the library.
     * Verifies magic, that the PFS image extents are inside the file,
     * and that the title ID is one of the known Elden Ring CUSA IDs.
     */
    fun verify(header: PkgHeader, entries: List<PkgEntry>): VerifyReport {
        val issues = ArrayList<String>()
        val sourceSize = source.size()
        if (!isRangeWithin(header.pfsImageOffset, header.pfsImageSize, sourceSize)) {
            issues.add("PFS image extends past end of file")
        }
        if (header.pkgSize != sourceSize) {
            issues.add("header pkg_size ${header.pkgSize} does not match actual file size $sourceSize")
        }
        entries.firstOrNull { !isRangeWithin(it.offset, it.size, sourceSize) }?.let {
            issues.add("entry 0x${it.id.toString(16)} extends past end of file")
        }
        if (header.titleId !in TITLE_IDS.split(',')) {
            issues.add("unexpected title ID ${header.titleId} (expected one of $TITLE_IDS)")
        }
        val sfo = findEntry(entries, PARAM_SFO_ID)
        if (sfo == null) issues.add("missing param.sfo entry")
        val icon = findEntry(entries, ICON0_ID)
        if (icon == null) issues.add("missing icon0.png entry")
        return VerifyReport(header, issues, entries.count { it.isEncrypted })
    }

    private fun readExactAt(offset: Long, length: Int, label: String): ByteArray {
        if (length < 0 || !isRangeWithin(offset, length.toLong(), source.size())) {
            throw EOFException("$label is outside the PKG file")
        }
        val out = ByteArray(length)
        var done = 0
        while (done < length) {
            val read = source.readAt(offset + done, out, done, length - done)
            if (read <= 0) throw EOFException("Short read on $label")
            if (read > length - done) throw IOException("Invalid read length for $label")
            done += read
        }
        return out
    }

    private fun isRangeWithin(offset: Long, length: Long, totalSize: Long): Boolean =
        offset >= 0L && length >= 0L && totalSize >= 0L &&
            offset <= totalSize && length <= totalSize - offset

    data class VerifyReport(
        val header: PkgHeader,
        val issues: List<String>,
        val encryptedEntryCount: Int,
    ) {
        val ok: Boolean get() = issues.isEmpty()
        val hasEncryptedEntries: Boolean get() = encryptedEntryCount > 0
    }
}
