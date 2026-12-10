package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.model.ThemeMode
import com.example.ui.components.DicePairRow
import com.example.ui.components.FantasyDieFace
import com.example.ui.components.HelpIconPill
import com.example.ui.components.LanguageSwitcherBar
import com.example.ui.components.SoundTogglePill
import com.example.ui.components.ThemeTogglePill
import com.example.ui.theme.LocalFelgrimAccents
import com.example.viewmodel.CharacterCreationState

@Composable
fun CharacterCreationScreen(
    creation: CharacterCreationState,
    isSaving: Boolean,
    language: AppLanguage,
    themeMode: ThemeMode,
    musicEnabled: Boolean,
    onUpdateHeroName: (String) -> Unit,
    onUpdateAdventureCode: (String) -> Unit,
    onRollStats: () -> Unit,
    onEmbark: () -> Unit,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleMusic: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("creation_back_button")) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.returnToGateway,
                    )
                }
                LanguageSwitcherBar(selected = language, onSelect = onSelectLanguage)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SoundTogglePill(musicEnabled = musicEnabled, onToggle = onToggleMusic)
                    ThemeTogglePill(themeMode = themeMode, onToggle = onToggleTheme, compact = true)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.characterCreationTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                HelpIconPill(onClick = onOpenHelp)
            }
            Text(
                text = strings.characterCreationSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = accents.mutedInk,
            )

            OutlinedTextField(
                value = creation.heroName,
                onValueChange = onUpdateHeroName,
                label = { Text(strings.heroNameLabel) },
                placeholder = { Text(strings.defaultHeroName) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_name_input"),
            )

            OutlinedTextField(
                value = creation.adventureCodeInput,
                onValueChange = onUpdateAdventureCode,
                label = { Text(strings.playWithCodeLabel) },
                placeholder = { Text(strings.playWithCodePlaceholder) },
                singleLine = true,
                isError = creation.adventureCodeInput.isNotBlank() && !creation.isCodeInputValid,
                supportingText = when {
                    creation.adventureCodeInput.isBlank() -> null
                    creation.isCodeInputValid -> ({
                        Text(strings.playWithCodeValid, color = accents.emerald)
                    })
                    else -> ({
                        Text(strings.playWithCodeInvalid, color = MaterialTheme.colorScheme.error)
                    })
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("play_with_code_input"),
            )

            // Attribute Dice Cards
            AttributeRollCard(
                label = strings.skillLabel,
                formula = strings.skillFormula,
                totalValue = if (creation.hasRolled || creation.isRolling) creation.rolledSkill else null,
                accentColor = accents.gold,
                diceContent = {
                    FantasyDieFace(
                        value = creation.skillDie,
                        isRolling = creation.isRolling,
                        accentColor = accents.gold,
                        size = 46.dp,
                    )
                },
            )

            AttributeRollCard(
                label = strings.staminaLabel,
                formula = strings.staminaFormula,
                totalValue = if (creation.hasRolled || creation.isRolling) creation.rolledStamina else null,
                accentColor = accents.crimson,
                diceContent = {
                    DicePairRow(
                        dice = creation.staminaDice,
                        isRolling = creation.isRolling,
                        accentColor = accents.crimson,
                        dieSize = 46.dp,
                    )
                },
            )

            AttributeRollCard(
                label = strings.luckLabel,
                formula = strings.luckFormula,
                totalValue = if (creation.hasRolled || creation.isRolling) creation.rolledLuck else null,
                accentColor = accents.emerald,
                diceContent = {
                    FantasyDieFace(
                        value = creation.luckDie,
                        isRolling = creation.isRolling,
                        accentColor = accents.emerald,
                        size = 46.dp,
                    )
                },
            )

            // Roll / Re-roll Button
            if (!creation.hasRolled) {
                Button(
                    onClick = onRollStats,
                    enabled = !creation.isRolling,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("roll_stats_button"),
                ) {
                    Icon(Icons.Filled.Casino, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(strings.rollAllStats, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                OutlinedButton(
                    onClick = onRollStats,
                    enabled = !creation.isRolling && !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reroll_stats_button"),
                ) {
                    Icon(Icons.Filled.Casino, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.rerollStats)
                }
            }

            // Confirmed Starting Equipment Kit Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accents.gold.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = accents.gold, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = strings.startingKitTitle.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = accents.gold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.startingKitSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Embark CTA
            Button(
                onClick = onEmbark,
                enabled = creation.hasRolled && creation.isCodeInputValid && !creation.isRolling && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("embark_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Filled.Explore, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(strings.embarkButton, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AttributeRollCard(
    label: String,
    formula: String,
    totalValue: Int?,
    accentColor: Color,
    diceContent: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                )
                Text(
                    text = formula,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalFelgrimAccents.current.mutedInk,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                diceContent()
                Text(
                    text = totalValue?.toString() ?: "—",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (totalValue != null) accentColor else LocalFelgrimAccents.current.mutedInk,
                )
            }
        }
    }
}
