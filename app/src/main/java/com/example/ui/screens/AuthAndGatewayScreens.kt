package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.ui.components.AboutPrivacyDialog
import com.example.ui.components.AuthBookshelfPreview
import com.example.ui.components.BookTwoOutlineDialog
import com.example.ui.components.ChroniclesBookshelfSection
import com.example.ui.components.HowToPlayDialog
import com.example.ui.components.LanguageSwitcherBar
import com.example.ui.components.SoundTogglePill
import com.example.ui.components.ThemeTogglePill
import com.example.ui.theme.LocalFelgrimAccents
import com.example.viewmodel.RunMutationEngine

@Composable
fun AuthScreen(
    language: AppLanguage,
    themeMode: ThemeMode,
    musicEnabled: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleMusic: () -> Unit,
    onPlayAsGuest: () -> Unit,
    onAuthSuccess: () -> Unit,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showBookTwoPreview by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAboutPrivacy by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Atmospheric full-bleed dark fantasy artwork
        Image(
            painter = painterResource(id = R.drawable.img_hero_peak_1796750851294),
            contentDescription = strings.bookTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(274.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.18f),
                            MaterialTheme.colorScheme.background,
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Language & Theme Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LanguageSwitcherBar(selected = language, onSelect = onSelectLanguage)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SoundTogglePill(musicEnabled = musicEnabled, onToggle = onToggleMusic)
                    ThemeTogglePill(themeMode = themeMode, onToggle = onToggleTheme, compact = true)
                }
            }

            Spacer(Modifier.height(104.dp))

            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = strings.seriesTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.seriesSubtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = accents.gold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, accents.gold.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = strings.signInTagline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        Button(
                            onClick = onPlayAsGuest,
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("play_as_guest_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(strings.playAsGuestButton, style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                authError = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                    },
                                )
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button"),
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(strings.signingIn)
                            } else {
                                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(strings.signInWithGoogle, style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (authError != null) {
                            Text(
                                text = authError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Chronicles Bookshelf Showcase visible immediately before Sign-In
                AuthBookshelfPreview(
                    onOpenBookTwoPreview = { showBookTwoPreview = true },
                )

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { showHelpDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auth_help_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.howToPlayButton, style = MaterialTheme.typography.labelLarge)
                }

                TextButton(
                    onClick = { showAboutPrivacy = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auth_about_privacy_button"),
                ) {
                    Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = accents.mutedInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.aboutPrivacyButton, style = MaterialTheme.typography.labelMedium, color = accents.mutedInk)
                }

                Spacer(Modifier.height(10.dp))
            }
        }

        if (showBookTwoPreview) {
            BookTwoOutlineDialog(
                profile = null,
                saves = emptyList(),
                onDismiss = { showBookTwoPreview = false },
            )
        }
        if (showHelpDialog) {
            HowToPlayDialog(onDismiss = { showHelpDialog = false })
        }
        if (showAboutPrivacy) {
            AboutPrivacyDialog(onDismiss = { showAboutPrivacy = false })
        }
    }
}

@Composable
fun GatewayScreen(
    profile: UserProfile?,
    saves: List<AdventureSave>,
    activeSave: AdventureSave?,
    isLoadingCloud: Boolean,
    isSignedInWithGoogle: Boolean,
    isSyncingCloud: Boolean,
    cloudError: String?,
    toastMessage: String?,
    language: AppLanguage,
    themeMode: ThemeMode,
    musicEnabled: Boolean,
    onClearToast: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleMusic: () -> Unit,
    onContinueAdventure: (AdventureSave) -> Unit,
    onBeginNewQuest: () -> Unit,
    onPlayBookTwoPrologue: () -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAboutPrivacy: () -> Unit,
    onConnectGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    var showBookTwoPreview by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            snackbarHostState.showSnackbar(toastMessage)
            onClearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Top Bar with Language, Theme, Optional Sync / Sign-Out
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LanguageSwitcherBar(selected = language, onSelect = onSelectLanguage)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SoundTogglePill(musicEnabled = musicEnabled, onToggle = onToggleMusic)
                        ThemeTogglePill(themeMode = themeMode, onToggle = onToggleTheme, compact = true)
                        if (isSignedInWithGoogle) {
                            IconButton(
                                onClick = onSyncNow,
                                enabled = !isSyncingCloud,
                                modifier = Modifier.testTag("gateway_sync_button"),
                            ) {
                                Icon(
                                    Icons.Filled.CloudSync,
                                    contentDescription = strings.cloudSyncActive,
                                    tint = accents.gold,
                                )
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("gateway_signout_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = strings.signOut,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                }

                // Hero Banner Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(18.dp)),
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
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.82f),
                                    )
                                )
                            )
                            .padding(18.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isSignedInWithGoogle) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = accents.gold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                val syncLabel = if (isSignedInWithGoogle) strings.cloudSyncActive else strings.guestModeTag
                                Text(
                                    text = "$syncLabel · ${profile?.victoriesCount ?: 0} ${strings.victoriesLabel} · ${profile?.runsStartedCount ?: 0} ${strings.runsLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFE5AE),
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = strings.seriesTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                            )
                            Text(
                                text = strings.seriesSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE0D4BE),
                            )
                        }
                    }
                }

                // Optional Google Cloud Sync banner when playing as Offline Guest
                if (!isSignedInWithGoogle) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, accents.gold.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("guest_cloud_sync_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.localOfflineTag,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = accents.gold,
                                )
                                Text(
                                    text = strings.connectGoogleSyncButton,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accents.mutedInk,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = onConnectGoogle,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("gateway_connect_google_button"),
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Google", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                if (cloudError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = cloudError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                if (isLoadingCloud) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = accents.gold)
                    }
                } else {
                    // Chronicles Bookshelf: Book I (Free & Playable) + Book II (Plot Preview & Perfect Campaign Unlock)
                    ChroniclesBookshelfSection(
                        profile = profile,
                        saves = saves,
                        activeSave = activeSave,
                        onContinueAdventure = onContinueAdventure,
                        onBeginNewQuest = onBeginNewQuest,
                        onOpenBookTwoPreview = { showBookTwoPreview = true },
                    )

                    // How to Play / Rules Guide CTA
                    OutlinedButton(
                        onClick = onOpenHelp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("gateway_help_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.howToPlayButton, style = MaterialTheme.typography.labelLarge)
                    }

                    // Saved Bookmarks & Past Chronicles
                    Text(
                        text = strings.savedBookmarks.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = accents.gold,
                    )
                    val secondarySaves = saves.filter { it.id != activeSave?.id || it.resolvedStatus() != AdventureStatus.IN_PROGRESS }
                    if (secondarySaves.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = strings.noBookmarksYet,
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.mutedInk,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            secondarySaves.forEach { save ->
                                val status = save.resolvedStatus()
                                val statusText = when (status) {
                                    AdventureStatus.IN_PROGRESS -> strings.inProgressTag
                                    AdventureStatus.VICTORY -> strings.victoryTag
                                    AdventureStatus.DEFEATED -> strings.defeatedTag
                                }
                                val statusColor = when (status) {
                                    AdventureStatus.IN_PROGRESS -> accents.gold
                                    AdventureStatus.VICTORY -> accents.emerald
                                    AdventureStatus.DEFEATED -> accents.crimson
                                }
                                Surface(
                                    onClick = { onContinueAdventure(save) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.testTag("bookmark_card_${save.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            val displaySec = RunMutationEngine.forSave(save).displayNumber(save.sectionIdInt)
                                            Text(save.slotName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "${strings.sectionPrefix} $displaySec · ${strings.staminaLabel} ${save.currentStamina}/${save.initialStamina} · $statusText",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = statusColor,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteBookmark(save.id) },
                                            modifier = Modifier.testTag("delete_bookmark_${save.id}"),
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = strings.deleteBookmark,
                                                tint = accents.mutedInk,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        TextButton(
                            onClick = onOpenAboutPrivacy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("gateway_about_privacy_button"),
                        ) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = accents.mutedInk, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.aboutPrivacyButton, style = MaterialTheme.typography.labelMedium, color = accents.mutedInk)
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )

        if (showBookTwoPreview) {
            BookTwoOutlineDialog(
                profile = profile,
                saves = saves,
                onDismiss = { showBookTwoPreview = false },
                onPlayBookTwoPrologue = onPlayBookTwoPrologue,
            )
        }
    }
}
