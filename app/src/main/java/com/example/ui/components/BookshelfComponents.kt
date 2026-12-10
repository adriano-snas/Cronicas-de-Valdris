package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.i18n.ItemCatalog
import com.example.data.i18n.ItemCategory
import com.example.data.i18n.LocalStrings
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalFelgrimAccents
import com.example.viewmodel.RunMutationEngine

@Immutable
data class PerfectCampaignStatus(
    val beatBookOneWithVitality: Boolean,
    val gatheredRelics: Boolean,
    val masteredBattleAndTrail: Boolean,
) {
    val completedCount: Int
        get() = listOf(beatBookOneWithVitality, gatheredRelics, masteredBattleAndTrail).count { it }

    val isPerfectEarned: Boolean
        get() = beatBookOneWithVitality && gatheredRelics && masteredBattleAndTrail

    companion object {
        const val MIN_VICTORY_STAMINA = 12L
        const val MIN_DISTINCT_GEAR_COUNT = 7
        const val MIN_FOES_VANQUISHED = 6L
        const val MIN_SECTIONS_EXPLORED = 24

        fun evaluate(profile: UserProfile?, saves: List<AdventureSave>): PerfectCampaignStatus {
            val victoriousSaves = saves.filter { it.resolvedStatus() == AdventureStatus.VICTORY }
            if (victoriousSaves.isEmpty()) {
                return PerfectCampaignStatus(
                    beatBookOneWithVitality = false,
                    gatheredRelics = false,
                    masteredBattleAndTrail = false,
                )
            }

            // Evaluate on the single best victorious run so all 3 mastery conditions
            // must be achieved together in one cohesive campaign.
            return victoriousSaves
                .map { evaluateSingleVictory(it) }
                .maxByOrNull { it.completedCount }
                ?: PerfectCampaignStatus(false, false, false)
        }

        private fun evaluateSingleVictory(save: AdventureSave): PerfectCampaignStatus {
            val vitalityMet = save.currentStamina >= MIN_VICTORY_STAMINA
            val hasLightRelic = save.items.contains("amulet_of_dawn") || save.items.contains("starlight_prism")
            val hasGrimoire = save.items.contains("ancient_grimoire")
            val distinctGearCount = save.items.distinct().count { itemId ->
                val cat = ItemCatalog.get(itemId).category
                cat == ItemCategory.WEAPON || cat == ItemCategory.KEY_RELIC
            }
            val relicsMet = hasLightRelic && hasGrimoire && distinctGearCount >= MIN_DISTINCT_GEAR_COUNT
            val battleAndTrailMet = save.enemiesDefeatedCount >= MIN_FOES_VANQUISHED &&
                save.visitedSectionIds.distinct().size >= MIN_SECTIONS_EXPLORED

            return PerfectCampaignStatus(
                beatBookOneWithVitality = vitalityMet,
                gatheredRelics = relicsMet,
                masteredBattleAndTrail = battleAndTrailMet,
            )
        }
    }
}

@Composable
fun AuthBookshelfPreview(
    onOpenBookTwoPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = accents.gold,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = strings.bookshelfTitle.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = accents.gold,
                )
            }
            Text(
                text = strings.bookshelfSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accents.mutedInk,
            )
        }

        // Compact 2-Book Shelf Showcase (Book I Free + Book II Preview)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Book I Mini Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, accents.gold),
                modifier = Modifier
                    .weight(1f)
                    .testTag("auth_bookshelf_book1_card"),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(124.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_peak_1796750851294),
                            contentDescription = strings.bookTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                                    )
                                )
                                .padding(8.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = "${strings.bookOneVolumeTag} · ${strings.bookOneFreeTag}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFA7F3D0),
                            )
                        }
                    }
                    Text(
                        text = strings.bookTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Book II Mini Card (Clickable for Plot Preview)
            Surface(
                onClick = onOpenBookTwoPreview,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, accents.crimson.copy(alpha = 0.75f)),
                modifier = Modifier
                    .weight(1f)
                    .testTag("auth_bookshelf_book2_card"),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(124.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_book2_cover_1796830005464),
                            contentDescription = strings.bookTwoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f)),
                                    )
                                )
                                .padding(8.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = "${strings.bookTwoVolumeTag} · ${strings.bookTwoComingSoonTag}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFD6A5),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = Color(0xFFFFE5AE),
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = strings.bookTwoTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onOpenBookTwoPreview,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("auth_book2_preview_button"),
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("${strings.bookTwoVolumeTag}: ${strings.bookTwoPreviewButton}", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ChroniclesBookshelfSection(
    profile: UserProfile?,
    saves: List<AdventureSave>,
    activeSave: AdventureSave?,
    onContinueAdventure: (AdventureSave) -> Unit,
    onBeginNewQuest: () -> Unit,
    onOpenBookTwoPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val perfectStatus = PerfectCampaignStatus.evaluate(profile, saves)
    val hasActiveInProgress = activeSave != null && activeSave.resolvedStatus() == AdventureStatus.IN_PROGRESS

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = accents.gold,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = strings.bookshelfTitle.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = accents.gold,
                )
            }
            Text(
                text = strings.bookshelfSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accents.mutedInk,
            )
        }

        // BOOK I — FREE & PLAYABLE
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, accents.gold),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bookshelf_book1_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    BookCoverThumbnail(
                        drawableRes = R.drawable.img_hero_peak_1796750851294,
                        contentDescription = strings.bookTitle,
                        volumeTag = strings.bookOneVolumeTag,
                        accentBorder = accents.gold,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accents.emerald.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = strings.bookOneFreeTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accents.emerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            if (hasActiveInProgress) {
                                val displaySec = RunMutationEngine.forSave(activeSave).displayNumber(activeSave.sectionIdInt)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "${strings.sectionPrefix} $displaySec",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = strings.bookTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Text(
                            text = strings.bookOnePitch,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.mutedInk,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (hasActiveInProgress) {
                            Text(
                                text = "${activeSave.heroName} · ${strings.skillLabel} ${activeSave.effectiveCombatSkill} · ${strings.staminaLabel} ${activeSave.currentStamina}/${activeSave.initialStamina}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accents.gold,
                            )
                        }
                    }
                }

                if (hasActiveInProgress) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onContinueAdventure(activeSave) },
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("continue_quest_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.continueAdventure, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onBeginNewQuest,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("begin_new_quest_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.beginNewQuest, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    Button(
                        onClick = onBeginNewQuest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("begin_new_quest_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.beginNewQuest, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // BOOK II — SEQUEL ON BOOKSHELF (DLC OR PERFECT CAMPAIGN)
        Surface(
            onClick = onOpenBookTwoPreview,
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.2.dp,
                color = if (perfectStatus.isPerfectEarned) accents.emerald else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bookshelf_book2_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    BookCoverThumbnail(
                        drawableRes = R.drawable.img_book2_cover_1796830005464,
                        contentDescription = strings.bookTwoTitle,
                        volumeTag = strings.bookTwoVolumeTag,
                        accentBorder = if (perfectStatus.isPerfectEarned) accents.gold else accents.crimson.copy(alpha = 0.75f),
                        showLockBadge = true,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accents.crimson.copy(alpha = 0.18f),
                            ) {
                                Text(
                                    text = strings.bookTwoComingSoonTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accents.crimson,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            if (perfectStatus.isPerfectEarned) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accents.emerald.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = strings.bookTwoPerfectEarnedTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accents.emerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = strings.bookTwoTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Text(
                            text = strings.bookTwoPitch,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.mutedInk,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )

                        // Perfect Campaign Mini Progress
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = strings.bookTwoPerfectTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accents.gold,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${perfectStatus.completedCount}/3",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (perfectStatus.isPerfectEarned) accents.emerald else accents.gold,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { perfectStatus.completedCount / 3f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (perfectStatus.isPerfectEarned) accents.emerald else accents.gold,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }
                }

                Text(
                    text = strings.bookTwoUnlockSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = accents.mutedInk,
                )

                OutlinedButton(
                    onClick = onOpenBookTwoPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("book2_preview_button"),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.bookTwoPreviewButton, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun BookCoverThumbnail(
    drawableRes: Int,
    contentDescription: String,
    volumeTag: String,
    accentBorder: Color,
    showLockBadge: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, accentBorder),
        modifier = Modifier
            .width(96.dp)
            .height(134.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle book spine shadow on left edge
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Black.copy(alpha = 0.5f),
                            0.14f to Color.Transparent,
                        )
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                        )
                    )
                    .padding(6.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Text(
                    text = volumeTag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFE5AE),
                )
            }
            if (showLockBadge) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color(0xFFFFE5AE),
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BookTwoOutlineDialog(
    profile: UserProfile?,
    saves: List<AdventureSave>,
    onDismiss: () -> Unit,
    onPlayBookTwoPrologue: (() -> Unit)? = null,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val perfectStatus = PerfectCampaignStatus.evaluate(profile, saves)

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
                .testTag("book2_outline_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                // Header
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
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = accents.gold,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = strings.bookTwoDialogTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_book2_icon_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.closeButton,
                            tint = accents.mutedInk,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Cover Hero Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_book2_cover_1796830005464),
                            contentDescription = strings.bookTwoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Black.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.88f)),
                                    )
                                )
                                .padding(14.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accents.crimson.copy(alpha = 0.9f),
                                ) {
                                    Text(
                                        text = "${strings.bookTwoVolumeTag} · ${strings.bookTwoComingSoonTag}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                                Text(
                                    text = strings.bookTwoTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }

                    // Synopsis Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = strings.bookTwoSynopsisTitle.uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = accents.gold,
                            )
                            Text(
                                text = strings.bookTwoSynopsisBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    // 4-Act Story Outline
                    Text(
                        text = strings.bookTwoActsTitle.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = accents.gold,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActOutlineRow(strings.bookTwoAct1Title, strings.bookTwoAct1Body, accents.gold)
                        ActOutlineRow(strings.bookTwoAct2Title, strings.bookTwoAct2Body, accents.emerald)
                        ActOutlineRow(strings.bookTwoAct3Title, strings.bookTwoAct3Body, accents.crimson)
                        ActOutlineRow(strings.bookTwoAct4Title, strings.bookTwoAct4Body, accents.gold)
                    }

                    // Unlock Paths & Live Perfect Campaign Checklist
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = 1.2.dp,
                            color = if (perfectStatus.isPerfectEarned) accents.emerald else accents.gold.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier.testTag("perfect_campaign_checklist_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (perfectStatus.isPerfectEarned) accents.emerald else accents.gold,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = strings.bookTwoUnlockPathsTitle.uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (perfectStatus.isPerfectEarned) accents.emerald else accents.gold,
                                )
                            }
                            Text(
                                text = strings.bookTwoUnlockDlcBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.mutedInk,
                            )
                            PerfectConditionRow(
                                label = strings.perfectCondVictory,
                                satisfied = perfectStatus.beatBookOneWithVitality,
                            )
                            PerfectConditionRow(
                                label = strings.perfectCondRelics,
                                satisfied = perfectStatus.gatheredRelics,
                            )
                            PerfectConditionRow(
                                label = strings.perfectCondFoes,
                                satisfied = perfectStatus.masteredBattleAndTrail,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (onPlayBookTwoPrologue != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onPlayBookTwoPrologue()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("book2_dialog_play_prologue_button"),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.playBookTwoPrologueButton, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("close_book2_dialog_button"),
                    ) {
                        Text(strings.closeButton, style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("close_book2_dialog_button"),
                    ) {
                        Text(strings.closeButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActOutlineRow(
    title: String,
    body: String,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PerfectConditionRow(
    label: String,
    satisfied: Boolean,
) {
    val accents = LocalFelgrimAccents.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (satisfied) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (satisfied) accents.emerald else accents.mutedInk,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (satisfied) FontWeight.SemiBold else FontWeight.Normal,
            color = if (satisfied) MaterialTheme.colorScheme.onSurface else accents.mutedInk,
            modifier = Modifier.weight(1f),
        )
    }
}
