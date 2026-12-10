package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.i18n.LocalStrings
import com.example.data.model.AdventureSave
import com.example.data.model.UserProfile
import com.example.ui.components.PerfectCampaignStatus
import com.example.ui.theme.LocalFelgrimAccents

/**
 * Shown at the end of the free 10-section Book II playable prologue.
 * Displays the Book II cover, synopsis, DLC lock state, and Hero Legacy benefit
 * without unlocking the full Book II campaign.
 */
@Composable
fun BookTwoDlcLockScreen(
    profile: UserProfile?,
    saves: List<AdventureSave>,
    onReturnToBookshelf: () -> Unit,
) {
    BackHandler { onReturnToBookshelf() }
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val legacyStatus = PerfectCampaignStatus.evaluate(profile, saves)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("book2_dlc_lock_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Cover Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(20.dp)),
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
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.2f),
                                    Color.Black.copy(alpha = 0.88f),
                                )
                            )
                        )
                        .padding(18.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accents.crimson.copy(alpha = 0.92f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = strings.bookTwoDlcLockedBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                        Text(
                            text = strings.bookTwoTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = strings.bookTwoPrologueEndTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFFFE5AE),
                        )
                    }
                }
            }

            // End of Prologue Cliffhanger Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, accents.gold.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = strings.bookTwoSynopsisTitle.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = accents.gold,
                    )
                    Text(
                        text = strings.bookTwoPrologueEndBody,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = strings.bookTwoSynopsisBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = accents.mutedInk,
                    )
                }
            }

            // Hero Legacy Benefit Card
            val legacyAccent = if (legacyStatus.isPerfectEarned) accents.emerald else accents.gold
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = legacyAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.5.dp, legacyAccent),
                modifier = Modifier.testTag("book2_dlc_legacy_benefit_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = strings.bookTwoPerfectTitle,
                        tint = legacyAccent,
                        modifier = Modifier.size(26.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (legacyStatus.isPerfectEarned) {
                                "${strings.bookTwoPerfectTitle.uppercase()} · ${strings.bookTwoPerfectEarnedTag}"
                            } else {
                                "${strings.bookTwoPerfectTitle.uppercase()} (${legacyStatus.completedCount}/3)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = legacyAccent,
                        )
                        Text(
                            text = if (legacyStatus.isPerfectEarned) {
                                strings.bookTwoLegacyEarnedBenefit
                            } else {
                                strings.bookTwoLegacyPendingBenefit
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Locked DLC Purchase CTA (Disabled until Google Play DLC launch)
            Button(
                onClick = {},
                enabled = false,
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = accents.crimson.copy(alpha = 0.28f),
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("book2_dlc_locked_button"),
            ) {
                Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(strings.bookTwoDlcPurchaseCta, style = MaterialTheme.typography.labelLarge)
            }

            Text(
                text = strings.bookTwoDlcComingSoonNotice,
                style = MaterialTheme.typography.bodySmall,
                color = accents.mutedInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedButton(
                onClick = onReturnToBookshelf,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("book2_dlc_return_bookshelf_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.returnToBookshelfButton, style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
