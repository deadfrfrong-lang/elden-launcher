package dev.elden.launcher.ps4

import java.io.File

/**
 * PS4 game ingestion pipeline.
 *
 * Inspects the plaintext PKG metadata. Encrypted retail payloads are not
 * decrypted or installed by this class.
 */
class Ps4GameInstaller(
    private val pkgParserFactory: (File) -> PkgParser,
) {

    data class InstallStep(val label: String, val done: Boolean)

    /** Verify PKG metadata and extents without decrypting package contents. */
    fun verifyPkg(file: File): PkgParser.VerifyReport {
        val parser = pkgParserFactory(file)
        return parser.use {
            val header = it.parseHeader()
            val entries = it.parseEntries(header)
            it.verify(header, entries)
        }
    }

    /** Build the human-readable summary shown on the game detail page. */
    fun summarize(report: PkgParser.VerifyReport): String {
        val h = report.header
        return buildString {
            appendLine("Title: ${h.titleId}")
            appendLine("Content: ${h.contentId}")
            appendLine("Version flags: patch=${h.isGamePatch} remaster=${h.isRemaster}")
            appendLine("PFS image: ${h.pfsImageSize} bytes @ 0x${h.pfsImageOffset.toString(16)}")
            appendLine("Encrypted entries: ${report.encryptedEntryCount}")
            if (report.hasEncryptedEntries) {
                appendLine("Encrypted payloads are not decrypted by this launcher.")
            }
            if (report.issues.isNotEmpty()) {
                appendLine("Warnings:")
                report.issues.forEach { appendLine(" - $it") }
            }
        }
    }
}
