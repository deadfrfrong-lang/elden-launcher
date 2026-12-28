package dev.elden.launcher.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.elden.launcher.ps4.ContentUriPkgSource
import dev.elden.launcher.ps4.PkgParser
import dev.elden.launcher.ps4.SfoParser
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface PkgInspectionState {
    data object Idle : PkgInspectionState
    data object Loading : PkgInspectionState
    data class Loaded(val title: String?, val report: PkgParser.VerifyReport) : PkgInspectionState
    data class Failed(val message: String) : PkgInspectionState
}

@Composable
fun Ps4PkgInspector(modifier: Modifier = Modifier) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<PkgInspectionState>(PkgInspectionState.Idle) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            state = PkgInspectionState.Loading
            scope.launch {
                state = try {
                    withContext(Dispatchers.IO) { inspectPkg(resolver, uri) }
                } catch (error: IOException) {
                    PkgInspectionState.Failed(error.message ?: "Could not read this PKG file.")
                } catch (error: SecurityException) {
                    PkgInspectionState.Failed("Permission to read the selected document was denied.")
                }
            }
        }
    }

    Card(modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Inspect a PS4 PKG", style = MaterialTheme.typography.titleMedium)
            Text(
                "Reads the package header and plaintext metadata only. It does not decrypt, install, or launch a game.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { picker.launch(arrayOf("application/octet-stream", "application/vnd.playstation.pkg", "*/*")) },
                enabled = state !is PkgInspectionState.Loading,
            ) {
                Text(if (state is PkgInspectionState.Loading) "Inspecting…" else "Choose .pkg")
            }
            when (val result = state) {
                PkgInspectionState.Idle -> Unit
                PkgInspectionState.Loading -> Text("Reading package metadata…")
                is PkgInspectionState.Failed -> Text(result.message, color = MaterialTheme.colorScheme.error)
                is PkgInspectionState.Loaded -> {
                    val header = result.report.header
                    Text("Title: ${result.title ?: "Unknown"}")
                    Text("Title ID: ${header.titleId} · ${header.contentId}")
                    Text("Encrypted entries: ${result.report.encryptedEntryCount}")
                    Text(
                        if (result.report.ok) "Metadata and file extents passed basic checks."
                        else result.report.issues.joinToString(separator = "\n"),
                        color = if (result.report.ok) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    if (result.report.hasEncryptedEntries) {
                        Text(
                            "Encrypted content is not supported by this launcher build.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

private fun inspectPkg(resolver: ContentResolver, uri: Uri): PkgInspectionState.Loaded {
    val descriptor = resolver.openFileDescriptor(uri, "r")
        ?: throw IOException("The selected document could not be opened.")
    val parser = PkgParser(ContentUriPkgSource(descriptor))
    return parser.use { pkg ->
        val header = pkg.parseHeader()
        val entries = pkg.parseEntries(header)
        val report = pkg.verify(header, entries)
        val sfoParser = entries.firstOrNull { entry ->
            entry.id == PkgParser.PARAM_SFO_ID && !entry.isEncrypted
        }?.let { entry ->
            SfoParser(pkg.readPlainEntry(header, entry))
        }
        val sfoTitleId = sfoParser?.titleId().orEmpty()
        val checkedReport = if (sfoTitleId.isNotBlank() && sfoTitleId != header.titleId) {
            report.copy(issues = report.issues + "param.sfo title ID $sfoTitleId does not match package title ID ${header.titleId}")
        } else {
            report
        }
        PkgInspectionState.Loaded(
            sfoParser?.title()?.takeIf { title -> title.isNotBlank() },
            checkedReport,
        )
    }
}
