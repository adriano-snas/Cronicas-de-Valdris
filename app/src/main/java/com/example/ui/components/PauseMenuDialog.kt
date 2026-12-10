package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.i18n.LocalStrings
import com.example.data.model.AdventureSave
import com.example.ui.theme.LocalFelgrimAccents

@Composable
fun AdventureCodeCard(
    adventureCode: String,
    onCopyCode: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accents.gold.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_adventure_code_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Tag,
                    contentDescription = strings.adventureCodeTitle,
                    tint = accents.gold,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = strings.adventureCodeTitle.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = accents.gold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = adventureCode,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("${testTagPrefix}_adventure_code_value"),
                    )
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(
                    onClick = onCopyCode,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${testTagPrefix}_copy_code_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = strings.copyCodeButton,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.copyCodeButton, style = MaterialTheme.typography.labelMedium)
                }
            }

            Text(
                text = strings.adventureCodeHint,
                style = MaterialTheme.typography.bodySmall,
                color = accents.mutedInk,
            )
        }
    }
}

@Composable
fun PauseMenuDialog(
    save: AdventureSave?,
    displaySectionNumber: Int,
    adventureCode: String?,
    onCopyCode: () -> Unit,
    onResume: () -> Unit,
    onSaveBookmark: () -> Unit,
    onOpenHelp: () -> Unit,
    onReturnToGateway: () -> Unit,
    showBookmarkAction: Boolean = true,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current

    Dialog(
        onDismissRequest = onResume,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.5.dp, accents.gold.copy(alpha = 0.75f)),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .testTag("pause_menu_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = null,
                            tint = accents.gold,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = strings.pauseTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (save != null) {
                                Text(
                                    text = "${save.heroName} · ${strings.sectionPrefix}$displaySectionNumber · ${strings.staminaLabel} ${save.currentStamina}/${save.initialStamina}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accents.gold,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onResume,
                        modifier = Modifier.testTag("pause_close_icon_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.resumeAdventureButton,
                            tint = accents.mutedInk,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (!adventureCode.isNullOrBlank()) {
                    AdventureCodeCard(
                        adventureCode = adventureCode,
                        onCopyCode = onCopyCode,
                        testTagPrefix = "pause",
                    )
                }

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_resume_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.resumeAdventureButton, style = MaterialTheme.typography.labelLarge)
                }

                if (showBookmarkAction && save != null) {
                    OutlinedButton(
                        onClick = {
                            onSaveBookmark()
                            onResume()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pause_bookmark_button"),
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.saveBookmarkButton, style = MaterialTheme.typography.labelLarge)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onResume()
                            onOpenHelp()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_help_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.howToPlayButton, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            onResume()
                            onReturnToGateway()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_gateway_button"),
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.returnToGateway, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
