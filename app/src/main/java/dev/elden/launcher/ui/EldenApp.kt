package dev.elden.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.elden.launcher.engine.CpuGovernor
import dev.elden.launcher.settings.Edition
import dev.elden.launcher.settings.FrameGenConfig
import dev.elden.launcher.settings.FrameGenQuality
import dev.elden.launcher.settings.GraphicsProfile
import kotlin.math.roundToInt

/** Root navigation: Home grid of games + settings detail. */
@Composable
fun EldenApp(onToggleTheme: () -> Unit, darkMode: Boolean) {
    var selectedEdition by remember { mutableStateOf<Edition?>(null) }

    if (selectedEdition == null) {
        HomeScreen(
            onSelect = { selectedEdition = it },
            onToggleTheme = onToggleTheme,
            darkMode = darkMode,
        )
    } else {
        GameDetailScreen(edition = selectedEdition!!, onBack = { selectedEdition = null })
    }
}

@Composable
private fun HomeScreen(onSelect: (Edition) -> Unit, onToggleTheme: () -> Unit, darkMode: Boolean) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("ELDEN\nLAUNCHER", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text(
            "A focused library and tuning hub for your own game files.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Choose an edition", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Edition.entries.forEach { edition ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSelect(edition) },
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(edition.displayName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (edition.requiresRcpc) "Experimental · ARM64 RCpc required · .pkg / extracted"
                        else "Runtime integration required · .nup game dump",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Bring your own game files", style = MaterialTheme.typography.titleMedium)
                Text(
                    "This launcher does not include game data. Runtime libraries are not bundled in this build.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        OutlinedButton(onClick = onToggleTheme) {
            Text(if (darkMode) "Switch to light theme" else "Switch to dark theme")
        }
    }
}

@Composable
private fun GameDetailScreen(edition: Edition, onBack: () -> Unit) {
    var profile by remember { mutableStateOf(GraphicsProfile.Balanced) }
    var frameGen by remember { mutableStateOf(FrameGenConfig()) }
    val cpuGovernor = remember { CpuGovernor() }
    val clusters = remember(cpuGovernor) { cpuGovernor.detectClusters() }
    var cpu by remember(cpuGovernor) { mutableStateOf(cpuGovernor.planAuto()) }
    val cpuCount = Runtime.getRuntime().availableProcessors()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text("TUNING", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(edition.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onBack) { Text("Back") }
        }

        if (edition == Edition.Ps4) {
            Ps4PkgInspector(modifier = Modifier.fillMaxWidth())
        }

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Graphics profile", style = MaterialTheme.typography.titleMedium)
                GraphicsProfile.entries.chunked(2).forEach { profileRow ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        profileRow.forEach { option ->
                            val targetFps = 1000 / option.targetFrameMs
                            val label =
                                "${option.label}\n${(option.resolutionScale * 100).toInt()}% · ${option.anisotropy}x AF · ${targetFps}fps"
                            if (profile == option) {
                                Button(onClick = { profile = option }, modifier = Modifier.weight(1f)) { Text(label) }
                            } else {
                                OutlinedButton(onClick = { profile = option }, modifier = Modifier.weight(1f)) { Text(label) }
                            }
                        }
                    }
                }
                Text(profile.description, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Resolution scale and filtering require support from the linked graphics runtime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Frame generation", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = frameGen.enabled, onCheckedChange = { frameGen = frameGen.copy(enabled = it) })
                    Text(if (frameGen.enabled) "Enabled" else "Disabled", Modifier.padding(start = 8.dp))
                }
                FrameGenQuality.entries.chunked(3).forEach { qualityRow ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        qualityRow.forEach { quality ->
                            val isSelected = frameGen.quality == quality
                            val onClick = {
                                frameGen = frameGen.copy(quality = quality, enabled = quality != FrameGenQuality.Off)
                            }
                            if (isSelected) {
                                Button(onClick = onClick, modifier = Modifier.weight(1f)) { Text(quality.name) }
                            } else {
                                OutlinedButton(onClick = onClick, modifier = Modifier.weight(1f)) { Text(quality.name) }
                            }
                        }
                        repeat(3 - qualityRow.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    "Adaptive pacing preferences are available, but generated frames require a compatible runtime backend; none is bundled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Selected preset processing-cost estimate: ${(frameGen.quality.cost * 100).roundToInt()}% (runtime-dependent)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Multiplier: ${frameGen.multiplier}x", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = frameGen.multiplier.toFloat(),
                    onValueChange = { frameGen = frameGen.copy(multiplier = it.roundToInt()) },
                    valueRange = 2f..4f,
                    steps = 1,
                    enabled = frameGen.enabled,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = frameGen.adaptivePacing,
                        onCheckedChange = { frameGen = frameGen.copy(adaptivePacing = it) },
                        enabled = frameGen.enabled,
                    )
                    Text("Adaptive pacing", Modifier.padding(start = 8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = frameGen.autoDisableOnDrops,
                        onCheckedChange = { frameGen = frameGen.copy(autoDisableOnDrops = it) },
                        enabled = frameGen.enabled,
                    )
                    Text("Pause on heavy frame drops", Modifier.padding(start = 8.dp))
                }
            }
        }

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CPU compatibility", style = MaterialTheme.typography.titleMedium)
                Text("$cpuCount logical CPUs · ${clusters.size} frequency groups detected")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = cpu.allowMidCluster,
                        onCheckedChange = { cpu = cpu.copy(allowMidCluster = it) },
                        enabled = cpu.midCoreAffinity != 0L,
                    )
                    Text("Include middle-performance cores", Modifier.padding(start = 8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = cpu.enableSustainedPerf, onCheckedChange = { cpu = cpu.copy(enableSustainedPerf = it) })
                    Text("Sustained performance hint", Modifier.padding(start = 8.dp))
                }
                Text(
                    "Detected affinity mask: 0x${cpu.effectiveMask().toString(16).uppercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "CPU affinity is a runtime hint, not a governor override. Firmware and runtime support determine whether it is applied.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Runtime not linked", style = MaterialTheme.typography.titleMedium)
                Text(
                    "This build can preview tuning options, but cannot prepare or launch a game until its runtime is integrated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text("Prepare & launch unavailable")
        }
    }
}
