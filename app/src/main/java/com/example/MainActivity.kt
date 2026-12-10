package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.AudioSettingsState
import com.example.audio.ExperiencePreferencesManager
import com.example.audio.SoundtrackManager
import com.example.audio.StoryAmbience
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.i18n.stringsFor
import com.example.data.model.AdventureStatus
import com.example.data.model.ThemeMode
import com.example.data.repository.BookRepository
import com.example.data.repository.HybridAdventureRepository
import com.example.ui.components.AboutPrivacyDialog
import com.example.ui.components.BalanceSimulatorDialog
import com.example.ui.components.HowToPlayDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookTwoDlcLockScreen
import com.example.ui.screens.CharacterCreationScreen
import com.example.ui.screens.GatewayScreen
import com.example.ui.screens.StoryReaderScreen
import com.example.ui.theme.FelgrimTheme
import com.example.viewmodel.AdventureViewModel
import com.example.viewmodel.AppScreen
import com.example.viewmodel.CombatRoundPhase
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private lateinit var soundtrackManager: SoundtrackManager
    private lateinit var experienceManager: ExperiencePreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        soundtrackManager = SoundtrackManager(applicationContext)
        experienceManager = ExperiencePreferencesManager(applicationContext)
        setContent {
            FelgrimAppRoot(
                soundtrackManager = soundtrackManager,
                experienceManager = experienceManager,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (::soundtrackManager.isInitialized) {
            soundtrackManager.onHostResume()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::soundtrackManager.isInitialized) {
            soundtrackManager.onHostPause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::soundtrackManager.isInitialized) {
            soundtrackManager.release()
        }
    }
}

@Composable
private fun FelgrimAppRoot(
    soundtrackManager: SoundtrackManager,
    experienceManager: ExperiencePreferencesManager,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var preAuthLanguage by remember { mutableStateOf(AppLanguage.defaultFromDevice()) }
    var preAuthTheme by remember { mutableStateOf(ThemeMode.TORCHLIGHT_DARK) }
    val audioState by soundtrackManager.audioState.collectAsStateWithLifecycle()
    val experienceState by experienceManager.state.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null && !experienceState.guestModeActive) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val enteredSession = currentUser != null || experienceState.guestModeActive

    if (!enteredSession) {
        LaunchedEffect(Unit) {
            soundtrackManager.setAmbience(StoryAmbience.OAKHAVEN)
        }
        CompositionLocalProvider(
            LocalAppLanguage provides preAuthLanguage,
            LocalStrings provides stringsFor(preAuthLanguage),
        ) {
            FelgrimTheme(themeMode = preAuthTheme) {
                AuthScreen(
                    language = preAuthLanguage,
                    themeMode = preAuthTheme,
                    musicEnabled = audioState.musicEnabled,
                    onSelectLanguage = { preAuthLanguage = it },
                    onToggleTheme = {
                        preAuthTheme = if (preAuthTheme == ThemeMode.TORCHLIGHT_DARK) {
                            ThemeMode.PARCHMENT_LIGHT
                        } else {
                            ThemeMode.TORCHLIGHT_DARK
                        }
                    },
                    onToggleMusic = soundtrackManager::toggleMusic,
                    onPlayAsGuest = {
                        experienceManager.setGuestModeActive(true)
                    },
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    },
                )
            }
        }
    } else {
        OfflineFirstAdventureApp(
            isSignedInWithGoogle = currentUser != null,
            soundtrackManager = soundtrackManager,
            experienceManager = experienceManager,
            audioState = audioState,
            initialLanguage = preAuthLanguage,
            initialTheme = preAuthTheme,
            onConnectGoogle = {
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    },
                    onAuthError = {},
                    scope = scope,
                    onAuthCancelled = {},
                )
            },
            onSignOut = {
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = {
                        currentUser = null
                        experienceManager.setGuestModeActive(true)
                    },
                )
            },
        )
    }
}

@Composable
private fun OfflineFirstAdventureApp(
    isSignedInWithGoogle: Boolean,
    soundtrackManager: SoundtrackManager,
    experienceManager: ExperiencePreferencesManager,
    audioState: AudioSettingsState,
    initialLanguage: AppLanguage,
    initialTheme: ThemeMode,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val viewModel: AdventureViewModel = viewModel(
        key = "valdris_offline_first_session",
        factory = viewModelFactory {
            initializer {
                AdventureViewModel(
                    bookRepository = BookRepository(appContext),
                    repository = HybridAdventureRepository(appContext),
                    soundtrackManager = soundtrackManager,
                    experienceManager = experienceManager,
                    initialLanguage = initialLanguage,
                    initialTheme = initialTheme,
                )
            }
        },
    )

    LaunchedEffect(isSignedInWithGoogle) {
        viewModel.onAuthStateChanged(isSignedInWithGoogle)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val experienceState by experienceManager.state.collectAsStateWithLifecycle()
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAboutPrivacyDialog by remember { mutableStateOf(false) }
    var showBalanceSimulatorDialog by remember { mutableStateOf(false) }

    val copyCurrentCode: () -> Unit = {
        val code = state.currentAdventureCode
        if (!code.isNullOrBlank()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Adventure Code", code))
            viewModel.showCodeCopiedToast()
        }
    }

    val targetAmbience = when (state.screen) {
        AppScreen.GATEWAY, AppScreen.CHARACTER_CREATION -> StoryAmbience.OAKHAVEN
        AppScreen.BOOK2_DLC_LOCK -> StoryAmbience.CURSED_FORTRESS
        AppScreen.READER -> {
            val activeReaderSave = state.readerSave
            val status = activeReaderSave?.resolvedStatus()
            val sec = state.currentSection
            val inCombat = state.combat != null &&
                state.combat?.phase != CombatRoundPhase.VICTORY &&
                state.combat?.phase != CombatRoundPhase.DEFEAT
            when {
                status == AdventureStatus.VICTORY || (!state.isPrologueMode && sec?.id == 400) -> StoryAmbience.VICTORY
                inCombat -> StoryAmbience.COMBAT
                state.isPrologueMode -> StoryAmbience.CURSED_FORTRESS
                sec?.act == 1 -> StoryAmbience.OAKHAVEN
                sec?.act == 2 -> StoryAmbience.HOWLING_CRAGS
                sec?.act == 3 || sec?.act == 4 -> StoryAmbience.CURSED_FORTRESS
                sec?.act == 5 -> StoryAmbience.COMBAT
                else -> StoryAmbience.OAKHAVEN
            }
        }
    }

    LaunchedEffect(targetAmbience) {
        soundtrackManager.setAmbience(targetAmbience)
    }

    CompositionLocalProvider(
        LocalAppLanguage provides state.language,
        LocalStrings provides stringsFor(state.language),
    ) {
        FelgrimTheme(themeMode = state.themeMode) {
            when (state.screen) {
                AppScreen.GATEWAY -> GatewayScreen(
                    profile = state.profile,
                    saves = state.saves,
                    activeSave = state.activeSave,
                    isLoadingCloud = state.isLoadingCloud,
                    isSignedInWithGoogle = state.isSignedInWithGoogle,
                    isSyncingCloud = state.isSyncingCloud,
                    cloudError = state.cloudError,
                    toastMessage = state.toastMessage,
                    language = state.language,
                    themeMode = state.themeMode,
                    musicEnabled = audioState.musicEnabled,
                    onClearToast = viewModel::clearToast,
                    onSelectLanguage = viewModel::setLanguage,
                    onToggleTheme = viewModel::toggleTheme,
                    onToggleMusic = soundtrackManager::toggleMusic,
                    onContinueAdventure = viewModel::continueAdventure,
                    onBeginNewQuest = viewModel::openCharacterCreation,
                    onPlayBookTwoPrologue = viewModel::startBookTwoPrologue,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onOpenHelp = { showHelpDialog = true },
                    onOpenAboutPrivacy = { showAboutPrivacyDialog = true },
                    onConnectGoogle = onConnectGoogle,
                    onSyncNow = viewModel::triggerManualCloudSync,
                    onSignOut = onSignOut,
                )
                AppScreen.CHARACTER_CREATION -> CharacterCreationScreen(
                    creation = state.creation,
                    isSaving = state.isSaving,
                    language = state.language,
                    themeMode = state.themeMode,
                    musicEnabled = audioState.musicEnabled,
                    onUpdateHeroName = viewModel::updateHeroName,
                    onUpdateAdventureCode = viewModel::updateAdventureCode,
                    onRollStats = viewModel::rollCharacterAttributes,
                    onEmbark = viewModel::embarkNewAdventure,
                    onBack = viewModel::navigateToGateway,
                    onSelectLanguage = viewModel::setLanguage,
                    onToggleTheme = viewModel::toggleTheme,
                    onToggleMusic = soundtrackManager::toggleMusic,
                    onOpenHelp = { showHelpDialog = true },
                )
                AppScreen.READER -> StoryReaderScreen(
                    save = state.readerSave,
                    section = state.currentSection,
                    journalEntries = state.journalEntries,
                    goldLedgerEntries = state.goldLedgerEntries,
                    adventureCode = state.currentAdventureCode,
                    isPrologueMode = state.isPrologueMode,
                    isSignedInWithGoogle = state.isSignedInWithGoogle,
                    combat = state.combat,
                    luckTest = state.luckTest,
                    lastEffects = state.lastAppliedEffects,
                    toastMessage = state.toastMessage,
                    themeMode = state.themeMode,
                    language = state.language,
                    audioState = audioState,
                    experienceState = experienceState,
                    onClearToast = viewModel::clearToast,
                    onCopyCode = copyCurrentCode,
                    onSelectChoice = viewModel::selectChoice,
                    onRollCombatRound = viewModel::rollCombatRound,
                    onResolveCombatDamage = viewModel::resolveCombatDamage,
                    onProceedAfterCombatVictory = viewModel::proceedAfterCombatVictory,
                    onFleeCombat = viewModel::fleeCombat,
                    onPerformStoryLuckTest = viewModel::performStoryLuckTest,
                    onProceedAfterLuckTest = viewModel::proceedAfterLuckTest,
                    onEatProvision = viewModel::eatProvision,
                    onDrinkPotion = viewModel::drinkPotion,
                    onSaveBookmark = viewModel::saveCloudBookmark,
                    onToggleMusic = soundtrackManager::toggleMusic,
                    onToggleSfx = soundtrackManager::toggleSfx,
                    onToggleHaptics = experienceManager::toggleHaptics,
                    onToggleFastCombat = experienceManager::toggleFastCombat,
                    onMusicVolumeChange = soundtrackManager::setMusicVolume,
                    onSelectFontSize = experienceManager::setFontSize,
                    onToggleTheme = viewModel::toggleTheme,
                    onSelectLanguage = viewModel::setLanguage,
                    onOpenHelp = { showHelpDialog = true },
                    onOpenAboutPrivacy = { showAboutPrivacyDialog = true },
                    onReturnToGateway = viewModel::navigateToGateway,
                    onRollNewHero = viewModel::openCharacterCreation,
                    onStartBookTwoPrologue = viewModel::startBookTwoPrologue,
                    onOpenBookTwoDlcLock = viewModel::openBookTwoDlcLock,
                    onConnectGoogle = onConnectGoogle,
                    onSignOut = onSignOut,
                    displaySectionNumber = { id ->
                        if (state.isPrologueMode) id else (state.runMutation?.displayNumber(id) ?: id)
                    },
                )
                AppScreen.BOOK2_DLC_LOCK -> BookTwoDlcLockScreen(
                    profile = state.profile,
                    saves = state.saves,
                    onReturnToBookshelf = viewModel::navigateToGateway,
                )
            }

            if (showHelpDialog) {
                HowToPlayDialog(onDismiss = { showHelpDialog = false })
            }
            if (showAboutPrivacyDialog) {
                AboutPrivacyDialog(
                    onDismiss = { showAboutPrivacyDialog = false },
                    onOpenBalanceSimulator = { showBalanceSimulatorDialog = true },
                )
            }
            if (showBalanceSimulatorDialog) {
                BalanceSimulatorDialog(
                    loadBookOne = viewModel::getBookOneSections,
                    onDismiss = { showBalanceSimulatorDialog = false },
                )
            }
        }
    }
}
