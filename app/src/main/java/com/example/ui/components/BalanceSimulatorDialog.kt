package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.i18n.LocalStrings
import com.example.data.model.StorySection
import com.example.ui.theme.LocalFelgrimAccents
import com.example.viewmodel.BalanceSimulationResult
import com.example.viewmodel.BookBalanceSimulator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun BalanceSimulatorDialog(
    loadBookOne: suspend () -> Map<Int, StorySection>,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val scope = rememberCoroutineScope()

    var isRunning by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BalanceSimulationResult?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.5.dp, accents.gold.copy(alpha = 0.75f)),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 22.dp)
                .widthIn(max = 580.dp)
                .heightIn(max = 720.dp)
                .testTag("balance_simulator_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Analytics,
                            contentDescription = null,
                            tint = accents.gold,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = strings.balanceSimTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = strings.balanceSimSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = accents.gold,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_balance_sim_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = strings.closeButton, tint = accents.mutedInk)
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (isRunning) return@Button
                        isRunning = true
                        scope.launch {
                            val book = loadBookOne()
                            val sim = withContext(Dispatchers.Default) {
                                BookBalanceSimulator.simulate(book = book, runs = 1000)
                            }
                            result = sim
                            isRunning = false
                        }
                    },
                    enabled = !isRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("run_balance_sim_button"),
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(strings.balanceSimRunning, style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.balanceSimRunButton, style = MaterialTheme.typography.labelLarge)
                    }
                }

                val sim = result
                if (sim != null) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SimMetricRow(
                                    label = strings.balanceSimWinRate,
                                    value = String.format(Locale.US, "%.1f%% (%d/%d)", sim.winRatePct, sim.victories, sim.totalRuns),
                                    accent = accents.emerald,
                                )
                                SimMetricRow(
                                    label = strings.balanceSimStaminaLossRate,
                                    value = String.format(Locale.US, "%.1f%% (%d)", sim.staminaZeroLossPct, sim.staminaZeroDefeats),
                                    accent = accents.crimson,
                                )
                                SimMetricRow(
                                    label = strings.balanceSimAvgSections,
                                    value = String.format(Locale.US, "%.1f", sim.avgSectionsExplored),
                                    accent = accents.gold,
                                )
                                SimMetricRow(
                                    label = strings.balanceSimAvgFoes,
                                    value = String.format(Locale.US, "%.1f", sim.avgFoesDefeated),
                                    accent = accents.gold,
                                )
                                SimMetricRow(
                                    label = strings.balanceSimAvgWinStamina,
                                    value = String.format(Locale.US, "%.1f", sim.avgVictoryStamina),
                                    accent = accents.emerald,
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                SimMetricRow(
                                    label = strings.balanceSimCurrentLegacyAll,
                                    value = String.format(Locale.US, "%.1f%% (%d)", sim.currentLegacyAllPct, sim.currentLegacyMetCount),
                                    accent = accents.gold,
                                )
                                SimMetricRow(
                                    label = strings.balanceSimCurrentLegacyWinners,
                                    value = String.format(Locale.US, "%.1f%%", sim.currentLegacyWinnersPct),
                                    accent = accents.gold,
                                )
                            }
                        }

                        // Suggested Hero Legacy Calibration (Preview Only — Not Applied Automatically)
                        val sug = sim.suggestedThresholds
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accents.gold.copy(alpha = 0.1f),
                            border = BorderStroke(1.2.dp, accents.gold),
                            modifier = Modifier.testTag("balance_sim_suggestions_card"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, tint = accents.gold, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = strings.balanceSimSuggestedTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accents.gold,
                                    )
                                }
                                val relicSummary = buildString {
                                    if (sug.requireLightRelic) append("Relíquia da Luz + ")
                                    if (sug.requireAncientGrimoire) append("Grimório + ")
                                    append("${sug.minDistinctGear}+ itens")
                                }
                                SimMetricRow(
                                    label = "${strings.staminaLabel} final",
                                    value = "≥ ${sug.minVictoryStamina}",
                                    accent = accents.emerald,
                                )
                                SimMetricRow(
                                    label = "Relíquias / Armas",
                                    value = relicSummary,
                                    accent = accents.gold,
                                )
                                SimMetricRow(
                                    label = strings.foesVanquishedStat,
                                    value = "≥ ${sug.minFoesVanquished}",
                                    accent = accents.crimson,
                                )
                                SimMetricRow(
                                    label = strings.sectionsVisitedStat,
                                    value = "≥ ${sug.minSectionsExplored}",
                                    accent = accents.gold,
                                )
                                SimMetricRow(
                                    label = "Meta projetada (vencedores)",
                                    value = String.format(Locale.US, "%.1f%% (%.1f%% total)", sug.projectedWinnersPct, sug.projectedAllRunsPct),
                                    accent = accents.emerald,
                                )
                                Text(
                                    text = strings.balanceSimSuggestedNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accents.mutedInk,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimMetricRow(
    label: String,
    value: String,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}
