package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AudioSettingsState
import com.example.audio.ReaderExperienceState
import com.example.audio.ReadingFontSize
import com.example.audio.StoryAmbience
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.ItemCatalog
import com.example.data.i18n.ItemCategory
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.model.AdventureSave
import com.example.data.model.ThemeMode
import com.example.ui.theme.LocalFelgrimAccents
import com.example.viewmodel.GoldLedgerEntry
import com.example.viewmodel.JournalEntry

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdventureSheetDrawerContent(
    save: AdventureSave?,
    journalEntries: List<JournalEntry>,
    goldLedgerEntries: List<GoldLedgerEntry> = emptyList(),
    adventureCode: String?,
    isPrologueMode: Boolean,
    isSignedInWithGoogle: Boolean,
    themeMode: ThemeMode,
    language: AppLanguage,
    audioState: AudioSettingsState,
    experienceState: ReaderExperienceState,
    inActiveCombat: Boolean,
    onCopyCode: () -> Unit,
    onEatProvision: () -> Unit,
    onDrinkPotion: (String) -> Unit,
    onSaveBookmark: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSelectFontSize: (ReadingFontSize) -> Unit,
    onToggleTheme: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAboutPrivacy: () -> Unit,
    onReturnToGateway: () -> Unit,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit,
    displaySectionNumber: (Int) -> Int = { it },
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val lang = LocalAppLanguage.current
    val accents = LocalFelgrimAccents.current

    ModalDrawerSheet(
        modifier = modifier.fillMaxHeight(),
        drawerContainerColor = MaterialTheme.colorScheme.background,
        drawerContentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = strings.adventureSheetTitle.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = accents.gold,
                    )
                    Text(
                        text = save?.heroName ?: strings.defaultHeroName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${strings.sectionPrefix} ${save?.let { displaySectionNumber(it.sectionIdInt) } ?: 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            if (!adventureCode.isNullOrBlank()) {
                AdventureCodeCard(
                    adventureCode = adventureCode,
                    onCopyCode = onCopyCode,
                    testTagPrefix = "sheet",
                )
            }

            if (save != null) {
                // Core Attributes Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StatPillBox(
                                icon = Icons.Filled.Shield,
                                label = strings.skillLabel,
                                value = if (save.weaponSkillBonus > 0) {
                                    "${save.currentSkill}+${save.weaponSkillBonus}"
                                } else {
                                    "${save.currentSkill}/${save.initialSkill}"
                                },
                                tint = accents.gold,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            StatPillBox(
                                icon = Icons.Filled.Favorite,
                                label = strings.staminaLabel,
                                value = "${save.currentStamina}/${save.initialStamina}",
                                tint = accents.crimson,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            StatPillBox(
                                icon = Icons.Filled.Casino,
                                label = strings.luckLabel,
                                value = "${save.currentLuck}/${save.initialLuck}",
                                tint = accents.emerald,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        // Stamina Vitality Bar
                        val staminaRatio = (save.currentStamina.toFloat() / save.initialStamina.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { staminaRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accents.crimson,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }

                // Gold & Provisions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.MonetizationOn, contentDescription = strings.goldLabel, tint = accents.gold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(strings.goldLabel, style = MaterialTheme.typography.labelSmall, color = accents.mutedInk)
                                Text("${save.gold}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1.35f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Restaurant, contentDescription = strings.provisionsLabel, tint = accents.emerald, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(strings.provisionsLabel, style = MaterialTheme.typography.labelSmall, color = accents.mutedInk)
                                    Text("${save.provisions}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            TextButton(
                                onClick = onEatProvision,
                                enabled = save.provisions > 0 && !inActiveCombat && save.currentStamina < save.initialStamina,
                                modifier = Modifier.testTag("eat_provision_button"),
                            ) {
                                Text(strings.eatProvisionButton, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Visual Gold Ledger (Gastos e Ganhos)
                if (goldLedgerEntries.isNotEmpty()) {
                    val totalEarned = goldLedgerEntries.filter { it.delta > 0 }.sumOf { it.delta }
                    val totalSpent = goldLedgerEntries.filter { it.delta < 0 }.sumOf { -it.delta }
                    Text(
                        strings.goldLedgerTitle.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = accents.gold,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("gold_ledger_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "${strings.goldTotalEarnedLabel}: +$totalEarned",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accents.emerald,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${strings.goldTotalSpentLabel}: -$totalSpent",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accents.crimson,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${strings.goldBalanceLabel}: ${save.gold}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accents.gold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            goldLedgerEntries.take(10).forEachIndexed { idx, entry ->
                                val itemNames = entry.itemIds
                                    .map { ItemCatalog.get(it).localizedName(lang) }
                                    .joinToString(", ")
                                val label = if (entry.isInitial) {
                                    strings.goldInitialLabel
                                } else {
                                    val base = "§${entry.displaySectionNumber} · ${entry.title}"
                                    if (itemNames.isNotEmpty()) "$base ($itemNames)" else base
                                }
                                val deltaColor = when {
                                    entry.isInitial -> accents.gold
                                    entry.delta < 0 -> accents.crimson
                                    else -> accents.emerald
                                }
                                val deltaText = if (entry.delta > 0) "+${entry.delta}" else "${entry.delta}"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${strings.goldBalanceLabel}: ${entry.balanceAfter} ${strings.goldLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accents.mutedInk,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = deltaText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor,
                                    )
                                }
                                if (idx < goldLedgerEntries.take(10).lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }

                // Potions Section
                Text(strings.potionsTitle.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.gold)
                val potions = save.items.filter {
                    val cat = ItemCatalog.get(it).category
                    cat == ItemCategory.HEALTH_POTION || cat == ItemCategory.LUCK_POTION
                }
                if (potions.isEmpty()) {
                    Text(strings.noPotionsLeft, style = MaterialTheme.typography.bodySmall, color = accents.mutedInk)
                } else {
                    potions.groupingBy { it }.eachCount().forEach { (itemId, count) ->
                        val def = ItemCatalog.get(itemId)
                        val tint = if (def.category == ItemCategory.HEALTH_POTION) accents.crimson else accents.emerald
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.LocalDrink, contentDescription = def.localizedName(lang), tint = tint, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "${def.localizedName(lang)} ×$count",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = def.localizedDesc(lang),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accents.mutedInk,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { onDrinkPotion(itemId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = tint),
                                    modifier = Modifier.testTag("drink_potion_$itemId"),
                                ) {
                                    Text(strings.drinkButton, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Weapons & Relics Inventory
                Text(strings.equipmentTitle.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.gold)
                val gearItems = save.items.filter {
                    val cat = ItemCatalog.get(it).category
                    cat == ItemCategory.WEAPON || cat == ItemCategory.KEY_RELIC
                }.distinct()

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    gearItems.forEach { itemId ->
                        val def = ItemCatalog.get(itemId)
                        val isEquipped = itemId == save.equippedWeaponId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isEquipped) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (def.category == ItemCategory.WEAPON) Icons.Filled.Shield else Icons.Filled.Key,
                                    contentDescription = def.localizedName(lang),
                                    tint = accents.gold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(def.localizedName(lang), style = MaterialTheme.typography.labelLarge)
                                    if (def.localizedDesc(lang).isNotBlank()) {
                                        Text(def.localizedDesc(lang), style = MaterialTheme.typography.bodySmall, color = accents.mutedInk)
                                    }
                                }
                                if (isEquipped) {
                                    Text(
                                        text = strings.equippedTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Adventure Journal (Chronological Milestones)
                Text(strings.adventureJournalTitle.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.gold)
                if (journalEntries.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("adventure_journal_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            journalEntries.take(8).forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (idx == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            text = "${strings.sectionPrefix}${entry.displaySectionNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (idx == 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = entry.location,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accents.mutedInk,
                                        )
                                    }
                                }
                                if (idx < journalEntries.take(8).lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                } else if (save.visitedSectionIds.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        save.visitedSectionIds.takeLast(8).forEach { secId ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = "${strings.sectionPrefix}${displaySectionNumber(secId.toInt())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoStories,
                            contentDescription = null,
                            tint = accents.mutedInk,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = strings.journalEmptyHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.mutedInk,
                        )
                    }
                }

                if (!isPrologueMode) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Bookmark Button (Saved Locally First, Synced if Signed In)
                    Button(
                        onClick = onSaveBookmark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_bookmark_button"),
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.saveBookmarkButton)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Soundtrack & Audio Ambience Controls
            val trackTitle = when (audioState.currentAmbience) {
                StoryAmbience.OAKHAVEN -> strings.trackOakhaven
                StoryAmbience.HOWLING_CRAGS -> strings.trackCrags
                StoryAmbience.CURSED_FORTRESS -> strings.trackFortress
                StoryAmbience.COMBAT -> strings.trackCombat
                StoryAmbience.VICTORY -> strings.trackVictory
            }
            Text(strings.soundtrackTitle.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.gold)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = strings.soundtrackTitle,
                            tint = if (audioState.musicEnabled) accents.gold else accents.mutedInk,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = trackTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (audioState.musicEnabled) MaterialTheme.colorScheme.onSurface else accents.mutedInk,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.musicLabel, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = audioState.musicEnabled,
                            onCheckedChange = { onToggleMusic() },
                            modifier = Modifier.testTag("drawer_music_toggle"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.sfxLabel, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = audioState.sfxEnabled,
                            onCheckedChange = { onToggleSfx() },
                            modifier = Modifier.testTag("drawer_sfx_toggle"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.hapticsLabel, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = experienceState.hapticsEnabled,
                            onCheckedChange = { onToggleHaptics() },
                            modifier = Modifier.testTag("drawer_haptics_toggle"),
                        )
                    }
                    Column {
                        Text(
                            text = "${strings.volumeLabel}: ${(audioState.musicVolume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.mutedInk,
                        )
                        Slider(
                            value = audioState.musicVolume,
                            onValueChange = onMusicVolumeChange,
                            enabled = audioState.musicEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = accents.gold,
                                activeTrackColor = accents.gold,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_volume_slider"),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Reading Font Size Control (A- / A / A+)
            Text(strings.textSizeLabel.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.gold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReadingFontSize.entries.forEach { sizeOption ->
                    val isSelected = sizeOption == experienceState.fontSize
                    Surface(
                        onClick = { onSelectFontSize(sizeOption) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("font_size_${sizeOption.name}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = sizeOption.chipLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Theme & Language Controls
            Text(strings.languageTitle.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.gold)
            LanguageSwitcherBar(selected = language, onSelect = onSelectLanguage)

            ThemeTogglePill(
                themeMode = themeMode,
                onToggle = onToggleTheme,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedButton(
                onClick = onOpenHelp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("drawer_help_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.howToPlayButton, style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = onOpenAboutPrivacy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("drawer_about_privacy_button"),
            ) {
                Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.aboutPrivacyButton, style = MaterialTheme.typography.labelLarge)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onReturnToGateway,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("drawer_gateway_button"),
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.returnToGateway, style = MaterialTheme.typography.labelSmall)
                }
                if (isSignedInWithGoogle) {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("drawer_signout_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.signOut, style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    Button(
                        onClick = onConnectGoogle,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("drawer_connect_google_button"),
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.signInWithGoogle, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPillBox(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = LocalFelgrimAccents.current.mutedInk)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
