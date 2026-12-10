package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioSettingsState
import com.example.audio.ReaderExperienceState
import com.example.audio.ReadingFontSize
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.ItemCatalog
import com.example.data.i18n.LocalAppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.CombatSpec
import com.example.data.model.LuckTestSpec
import com.example.data.model.SectionEffects
import com.example.data.model.StoryChoice
import com.example.data.model.StorySection
import com.example.data.model.ThemeMode
import com.example.ui.components.AdventureSheetDrawerContent
import com.example.ui.components.DicePairRow
import com.example.ui.components.HelpIconPill
import com.example.ui.components.PauseMenuDialog
import com.example.ui.components.SoundTogglePill
import com.example.ui.components.ThemeTogglePill
import com.example.ui.theme.LocalFelgrimAccents
import com.example.viewmodel.CombatRoundPhase
import com.example.viewmodel.CombatUiState
import com.example.viewmodel.GoldLedgerEntry
import com.example.viewmodel.JournalEntry
import com.example.viewmodel.LuckTestUiState
import com.example.viewmodel.RoundOutcome
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryReaderScreen(
    save: AdventureSave?,
    section: StorySection?,
    journalEntries: List<JournalEntry>,
    goldLedgerEntries: List<GoldLedgerEntry> = emptyList(),
    adventureCode: String?,
    isPrologueMode: Boolean,
    isSignedInWithGoogle: Boolean,
    combat: CombatUiState?,
    luckTest: LuckTestUiState?,
    lastEffects: SectionEffects?,
    toastMessage: String?,
    themeMode: ThemeMode,
    language: AppLanguage,
    audioState: AudioSettingsState,
    experienceState: ReaderExperienceState,
    onClearToast: () -> Unit,
    onCopyCode: () -> Unit,
    onSelectChoice: (StoryChoice) -> Unit,
    onRollCombatRound: () -> Unit,
    onResolveCombatDamage: (Boolean) -> Unit,
    onProceedAfterCombatVictory: () -> Unit,
    onFleeCombat: () -> Unit,
    onPerformStoryLuckTest: () -> Unit,
    onProceedAfterLuckTest: () -> Unit,
    onEatProvision: () -> Unit,
    onDrinkPotion: (String) -> Unit,
    onSaveBookmark: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleFastCombat: () -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSelectFontSize: (ReadingFontSize) -> Unit,
    onToggleTheme: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAboutPrivacy: () -> Unit,
    onReturnToGateway: () -> Unit,
    onRollNewHero: () -> Unit,
    onStartBookTwoPrologue: () -> Unit,
    onOpenBookTwoDlcLock: () -> Unit,
    onConnectGoogle: () -> Unit,
    onSignOut: () -> Unit,
    displaySectionNumber: (Int) -> Int = { it },
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    var showPauseDialog by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showPauseDialog -> showPauseDialog = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            else -> showPauseDialog = true
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            snackbarHostState.showSnackbar(toastMessage)
            onClearToast()
        }
    }

    val inActiveCombat = combat != null && combat.phase != CombatRoundPhase.VICTORY && combat.phase != CombatRoundPhase.DEFEAT

    val drawerContent: @Composable () -> Unit = {
        AdventureSheetDrawerContent(
            save = save,
            journalEntries = journalEntries,
            goldLedgerEntries = goldLedgerEntries,
            adventureCode = adventureCode,
            isPrologueMode = isPrologueMode,
            isSignedInWithGoogle = isSignedInWithGoogle,
            themeMode = themeMode,
            language = language,
            audioState = audioState,
            experienceState = experienceState,
            inActiveCombat = inActiveCombat,
            onCopyCode = onCopyCode,
            onEatProvision = onEatProvision,
            onDrinkPotion = onDrinkPotion,
            onSaveBookmark = onSaveBookmark,
            onToggleMusic = onToggleMusic,
            onToggleSfx = onToggleSfx,
            onToggleHaptics = onToggleHaptics,
            onMusicVolumeChange = onMusicVolumeChange,
            onSelectFontSize = onSelectFontSize,
            onToggleTheme = onToggleTheme,
            onSelectLanguage = onSelectLanguage,
            onOpenHelp = {
                scope.launch { drawerState.close() }
                onOpenHelp()
            },
            onOpenAboutPrivacy = {
                scope.launch { drawerState.close() }
                onOpenAboutPrivacy()
            },
            onReturnToGateway = {
                scope.launch { drawerState.close() }
                onReturnToGateway()
            },
            onConnectGoogle = {
                scope.launch { drawerState.close() }
                onConnectGoogle()
            },
            onSignOut = {
                scope.launch { drawerState.close() }
                onSignOut()
            },
            displaySectionNumber = displaySectionNumber,
        )
    }

    val readerBody: @Composable (Boolean) -> Unit = { showDrawerToggle ->
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    navigationIcon = {
                        if (showDrawerToggle) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_adventure_sheet_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = strings.adventureSheetTitle,
                                    tint = LocalFelgrimAccents.current.gold,
                                )
                            }
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${strings.sectionPrefix} ${displaySectionNumber(section?.id ?: save?.sectionIdInt ?: 1)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            if (save != null) {
                                Surface(
                                    onClick = { if (showDrawerToggle) scope.launch { drawerState.open() } },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.testTag("top_stats_pill"),
                                ) {
                                    Text(
                                        text = "${save.effectiveCombatSkill} · ${save.currentStamina}/${save.initialStamina} · ${save.currentLuck}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            IconButton(
                                onClick = { showPauseDialog = true },
                                modifier = Modifier.testTag("reader_pause_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Pause,
                                    contentDescription = strings.pauseButtonDesc,
                                    tint = LocalFelgrimAccents.current.gold,
                                )
                            }
                            HelpIconPill(onClick = onOpenHelp)
                            SoundTogglePill(
                                musicEnabled = audioState.musicEnabled,
                                onToggle = onToggleMusic,
                            )
                            ThemeTogglePill(
                                themeMode = themeMode,
                                onToggle = onToggleTheme,
                                compact = true,
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            if (section == null || save == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(strings.bookTitle, style = MaterialTheme.typography.headlineSmall)
                }
            } else {
                val scrollState = rememberScrollState()
                LaunchedEffect(section.id) {
                    scrollState.scrollTo(0)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    AnimatedContent(
                        targetState = section.id,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "section_transition",
                    ) { _ ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // Act Banner Art
                            ActHeaderBanner(
                                section = section,
                                displaySectionNumber = displaySectionNumber(section.id),
                                isPrologueMode = isPrologueMode,
                            )

                            // Prose Card
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                val fontScale = experienceState.fontSize.scale
                                val titleBase = MaterialTheme.typography.headlineSmall
                                val bodyBase = MaterialTheme.typography.bodyLarge
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = section.title,
                                        style = titleBase.copy(
                                            fontSize = titleBase.fontSize * fontScale,
                                            lineHeight = titleBase.lineHeight * fontScale,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = section.narrative,
                                        style = bodyBase.copy(
                                            fontSize = bodyBase.fontSize * fontScale,
                                            lineHeight = bodyBase.lineHeight * fontScale,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }

                            // Loot / Encounter Effects Banner
                            if (lastEffects != null && lastEffects.hasAny) {
                                EffectsCalloutCard(effects = lastEffects)
                            }

                            // Discrete Low-Stamina / Low-Luck Alert Banners with 1-Tap Quick Actions
                            val status = save.resolvedStatus()
                            if (status == AdventureStatus.IN_PROGRESS) {
                                VitalityWarningBanners(
                                    save = save,
                                    inActiveCombat = inActiveCombat,
                                    canOpenDrawer = showDrawerToggle,
                                    onDrinkPotion = onDrinkPotion,
                                    onEatProvision = onEatProvision,
                                    onOpenSheet = { scope.launch { drawerState.open() } },
                                )
                            }

                            // Action Zone: Victory / Defeat / Combat / LuckTest / Choices
                            when {
                                status == AdventureStatus.VICTORY -> {
                                    EndingSummaryCard(
                                        isVictory = true,
                                        isPrologueMode = isPrologueMode,
                                        save = save,
                                        onRollNewHero = onRollNewHero,
                                        onReturnToGateway = onReturnToGateway,
                                        onStartBookTwoPrologue = onStartBookTwoPrologue,
                                        onOpenBookTwoDlcLock = onOpenBookTwoDlcLock,
                                    )
                                }
                                status == AdventureStatus.DEFEATED -> {
                                    EndingSummaryCard(
                                        isVictory = false,
                                        isPrologueMode = isPrologueMode,
                                        save = save,
                                        onRollNewHero = onRollNewHero,
                                        onReturnToGateway = onReturnToGateway,
                                        onStartBookTwoPrologue = onStartBookTwoPrologue,
                                        onOpenBookTwoDlcLock = onOpenBookTwoDlcLock,
                                    )
                                }
                                combat != null && section.combat != null -> {
                                    CombatArenaCard(
                                        save = save,
                                        spec = section.combat,
                                        combat = combat,
                                        fastCombatEnabled = experienceState.fastCombatEnabled,
                                        onToggleFastCombat = onToggleFastCombat,
                                        onRollRound = onRollCombatRound,
                                        onResolveDamage = onResolveCombatDamage,
                                        onProceedVictory = onProceedAfterCombatVictory,
                                        onFlee = onFleeCombat,
                                    )
                                }
                                luckTest != null && section.luckTest != null -> {
                                    StoryLuckTestCard(
                                        save = save,
                                        spec = section.luckTest,
                                        luckState = luckTest,
                                        onRollLuck = onPerformStoryLuckTest,
                                        onProceed = onProceedAfterLuckTest,
                                    )
                                }
                                else -> {
                                    val choicesToShow = if (section.choices.isNotEmpty()) {
                                        section.choices
                                    } else if (section.combat != null) {
                                        listOf(StoryChoice(strings.proceedAfterVictory, section.combat.winNextSection))
                                    } else if (section.luckTest != null) {
                                        listOf(StoryChoice(strings.proceedLucky, section.luckTest.luckySection))
                                    } else {
                                        emptyList()
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        choicesToShow.forEachIndexed { idx, choice ->
                                            ChoiceActionCard(
                                                choice = choice,
                                                displayTargetSection = displaySectionNumber(choice.targetSection),
                                                save = save,
                                                index = idx,
                                                fontScale = experienceState.fontSize.scale,
                                                onClick = { onSelectChoice(choice) },
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= 840.dp) {
            PermanentNavigationDrawer(
                drawerContent = drawerContent,
                content = { readerBody(false) },
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = drawerContent,
                content = { readerBody(true) },
            )
        }

        if (showPauseDialog) {
            PauseMenuDialog(
                save = save,
                displaySectionNumber = displaySectionNumber(section?.id ?: save?.sectionIdInt ?: 1),
                adventureCode = adventureCode,
                onCopyCode = onCopyCode,
                onResume = { showPauseDialog = false },
                onSaveBookmark = onSaveBookmark,
                onOpenHelp = onOpenHelp,
                onReturnToGateway = onReturnToGateway,
                showBookmarkAction = !isPrologueMode,
            )
        }
    }
}

@Composable
private fun ActHeaderBanner(
    section: StorySection,
    displaySectionNumber: Int,
    isPrologueMode: Boolean = false,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val drawableId = if (isPrologueMode) {
        R.drawable.img_book2_cover_1796830005464
    } else {
        when (section.act) {
            1 -> R.drawable.img_act_oakhaven_1796750849646
            2 -> R.drawable.img_hero_peak_1796750851294
            3 -> R.drawable.img_act_fortress_1796750851769
            4, 5 -> R.drawable.img_act_sanctum_1796750851934
            else -> R.drawable.img_hero_peak_1796750851294
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp)
            .clip(RoundedCornerShape(16.dp)),
    ) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = section.location,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.82f))
                    )
                )
                .padding(14.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            Column {
                Text(
                    text = if (isPrologueMode) {
                        "${strings.bookTwoPrologueHeader.uppercase()} · ${strings.sectionPrefix} $displaySectionNumber / 10"
                    } else {
                        "${strings.actLabel.uppercase()} ${section.act} · ${strings.sectionPrefix} $displaySectionNumber"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = accents.gold,
                )
                Text(
                    text = section.location,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun EffectsCalloutCard(effects: SectionEffects) {
    val strings = LocalStrings.current
    val lang = LocalAppLanguage.current
    val accents = LocalFelgrimAccents.current

    val itemsList = buildList {
        effects.addItems.forEach { add("+ ${ItemCatalog.get(it).localizedName(lang)}") }
        if (effects.goldDelta != 0) add("${if (effects.goldDelta > 0) "+" else ""}${effects.goldDelta} ${strings.goldLabel}")
        if (effects.provisionsDelta != 0) add("${if (effects.provisionsDelta > 0) "+" else ""}${effects.provisionsDelta} ${strings.provisionsLabel}")
        if (effects.staminaDelta != 0) add("${if (effects.staminaDelta > 0) "+" else ""}${effects.staminaDelta} ${strings.staminaLabel}")
        if (effects.skillDelta != 0) add("${if (effects.skillDelta > 0) "+" else ""}${effects.skillDelta} ${strings.skillLabel}")
        if (effects.luckDelta != 0) add("${if (effects.luckDelta > 0) "+" else ""}${effects.luckDelta} ${strings.luckLabel}")
    }

    val isNegativeOnly = effects.staminaDelta < 0 && effects.addItems.isEmpty() && effects.goldDelta <= 0
    val borderColor = if (isNegativeOnly) accents.crimson else accents.emerald

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = borderColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isNegativeOnly) Icons.Filled.Warning else Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = borderColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(strings.discoveryBannerTitle.uppercase(), style = MaterialTheme.typography.labelMedium, color = borderColor)
                Text(
                    text = itemsList.joinToString("  ·  "),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

@Composable
private fun CombatArenaCard(
    save: AdventureSave,
    spec: CombatSpec,
    combat: CombatUiState,
    fastCombatEnabled: Boolean,
    onToggleFastCombat: () -> Unit,
    onRollRound: () -> Unit,
    onResolveDamage: (Boolean) -> Unit,
    onProceedVictory: () -> Unit,
    onFlee: () -> Unit,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val enemy = spec.enemies.getOrNull(combat.enemyIndex) ?: spec.enemies.first()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accents.crimson),
        modifier = Modifier.testTag("combat_arena_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header with Round Counter & Fast Combat ("Acelerar") Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = accents.crimson, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.combatHeader.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.crimson)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (combat.roundNumber > 0) {
                        Text(
                            text = "${strings.roundLabel} ${combat.roundNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accents.gold,
                        )
                    }
                    Surface(
                        onClick = onToggleFastCombat,
                        shape = RoundedCornerShape(10.dp),
                        color = if (fastCombatEnabled) accents.gold else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (fastCombatEnabled) accents.gold else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("combat_fast_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = strings.fastCombatLabel,
                                tint = if (fastCombatEnabled) Color.Black else accents.gold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = strings.fastCombatLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (fastCombatEnabled) Color.Black else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Dedicated Boss Portrait Banner for Major Bosses (Troll, Bone General, Malakor)
            val bossDrawable = bossPortraitDrawable(enemy.name)
            if (bossDrawable != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("boss_portrait_banner"),
                ) {
                    Image(
                        painter = painterResource(id = bossDrawable),
                        contentDescription = enemy.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Black.copy(alpha = 0.85f),
                                    )
                                )
                            )
                            .padding(12.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accents.crimson.copy(alpha = 0.88f),
                            ) {
                                Text(
                                    text = strings.bossEncounterTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = enemy.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            if (enemy.title.isNotBlank()) {
                                Text(
                                    text = enemy.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFFE5AE),
                                )
                            }
                        }
                    }
                }
            }

            // Enemy vs Hero Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CombatantPanel(
                    name = save.heroName,
                    subtitle = "${strings.skillLabel} ${save.effectiveCombatSkill}",
                    stamina = save.currentStamina.toInt(),
                    maxStamina = save.initialStamina.toInt(),
                    attackTotal = combat.heroAttackTotal,
                    accent = accents.gold,
                    modifier = Modifier.weight(1f),
                )
                CombatantPanel(
                    name = enemy.name,
                    subtitle = "${strings.skillLabel} ${enemy.skill}",
                    stamina = combat.enemyCurrentStamina,
                    maxStamina = combat.enemyMaxStamina,
                    attackTotal = combat.enemyAttackTotal,
                    accent = accents.crimson,
                    modifier = Modifier.weight(1f),
                )
            }

            // Dual Dice Tray
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(strings.heroCombatant, style = MaterialTheme.typography.labelSmall, color = accents.gold)
                    Spacer(Modifier.height(6.dp))
                    DicePairRow(
                        dice = combat.heroDice,
                        isRolling = combat.phase == CombatRoundPhase.ROLLING && combat.luckDice == null,
                        accentColor = accents.gold,
                        dieSize = 42.dp,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(enemy.name.take(14), style = MaterialTheme.typography.labelSmall, color = accents.crimson)
                    Spacer(Modifier.height(6.dp))
                    DicePairRow(
                        dice = combat.enemyDice,
                        isRolling = combat.phase == CombatRoundPhase.ROLLING && combat.luckDice == null,
                        accentColor = accents.crimson,
                        dieSize = 42.dp,
                    )
                }
            }

            // Luck Dice display if used
            if (combat.luckDice != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${strings.luckLabel}: ", style = MaterialTheme.typography.labelMedium, color = accents.emerald)
                    Spacer(Modifier.width(8.dp))
                    DicePairRow(
                        dice = combat.luckDice,
                        isRolling = combat.phase == CombatRoundPhase.ROLLING,
                        accentColor = accents.emerald,
                        dieSize = 36.dp,
                    )
                }
            }

            // 1-Line Compact Round Summary
            if (!combat.lastRoundSummaryLine.isNullOrBlank()) {
                val summaryColor = when (combat.roundOutcome) {
                    RoundOutcome.HERO_HIT -> accents.emerald
                    RoundOutcome.ENEMY_HIT -> accents.crimson
                    else -> accents.gold
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = summaryColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, summaryColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("combat_one_line_summary"),
                ) {
                    Text(
                        text = combat.lastRoundSummaryLine,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            } else if (combat.lastBannerMessage != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = combat.lastBannerMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Combat Action Controls
            when (combat.phase) {
                CombatRoundPhase.READY -> {
                    Button(
                        onClick = onRollRound,
                        colors = ButtonDefaults.buttonColors(containerColor = accents.crimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("combat_strike_button"),
                    ) {
                        Icon(Icons.Filled.Casino, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.rollAttackButton, style = MaterialTheme.typography.labelLarge)
                    }
                    if (spec.canFleeAfterRound > 0 && combat.roundNumber >= spec.canFleeAfterRound) {
                        OutlinedButton(
                            onClick = onFlee,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("combat_flee_button"),
                        ) {
                            Text(strings.fleeCombatButton)
                        }
                    }
                }
                CombatRoundPhase.ROLLING -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text("...")
                    }
                }
                CombatRoundPhase.AWAITING_LUCK_DECISION -> {
                    val luckBtnText = if (combat.roundOutcome == RoundOutcome.HERO_HIT) {
                        strings.combatLuckButtonAttack
                    } else {
                        strings.combatLuckButtonDefend
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (save.currentLuck > 0L) {
                            Button(
                                onClick = { onResolveDamage(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = accents.emerald),
                                modifier = Modifier
                                    .weight(1.15f)
                                    .height(52.dp)
                                    .testTag("combat_test_luck_button"),
                            ) {
                                Text(luckBtnText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                        OutlinedButton(
                            onClick = { onResolveDamage(false) },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("combat_normal_damage_button"),
                        ) {
                            Text(strings.applyNormalDamage, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        }
                    }
                }
                CombatRoundPhase.VICTORY -> {
                    Button(
                        onClick = onProceedVictory,
                        colors = ButtonDefaults.buttonColors(containerColor = accents.emerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("combat_victory_continue_button"),
                    ) {
                        Text(strings.proceedAfterVictory, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                    }
                }
                CombatRoundPhase.DEFEAT -> Unit
            }
        }
    }
}

@Composable
private fun CombatantPanel(
    name: String,
    subtitle: String,
    stamina: Int,
    maxStamina: Int,
    attackTotal: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accent)
            Text("${strings.staminaLabel}: $stamina / $maxStamina", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { (stamina.toFloat() / maxStamina.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.background,
            )
            if (attackTotal > 0) {
                Text(
                    text = "${strings.attackStrength}: $attackTotal",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun StoryLuckTestCard(
    save: AdventureSave,
    spec: LuckTestSpec,
    luckState: LuckTestUiState,
    onRollLuck: () -> Unit,
    onProceed: () -> Unit,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accents.emerald),
        modifier = Modifier.testTag("story_luck_test_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(strings.luckTestHeader.uppercase(), style = MaterialTheme.typography.titleSmall, color = accents.emerald)
            Text(spec.prompt, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Text(
                text = strings.currentLuckOdds.format(save.currentLuck.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = accents.mutedInk,
            )

            DicePairRow(
                dice = luckState.dice,
                isRolling = luckState.isRolling,
                accentColor = if (!luckState.resolved) accents.emerald else if (luckState.succeeded) accents.emerald else accents.crimson,
                dieSize = 52.dp,
            )

            if (!luckState.resolved) {
                Button(
                    onClick = onRollLuck,
                    enabled = !luckState.isRolling,
                    colors = ButtonDefaults.buttonColors(containerColor = accents.emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("roll_story_luck_button"),
                ) {
                    Icon(Icons.Filled.Casino, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.testYourLuckButton, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                val resultColor = if (luckState.succeeded) accents.emerald else accents.crimson
                Text(
                    text = "${if (luckState.succeeded) strings.luckSuccessTitle else strings.luckFailureTitle} (${luckState.dice.first + luckState.dice.second})",
                    style = MaterialTheme.typography.headlineSmall,
                    color = resultColor,
                )
                Button(
                    onClick = onProceed,
                    colors = ButtonDefaults.buttonColors(containerColor = resultColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("proceed_story_luck_button"),
                ) {
                    Text(if (luckState.succeeded) strings.proceedLucky else strings.proceedUnlucky)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun ChoiceActionCard(
    choice: StoryChoice,
    displayTargetSection: Int,
    save: AdventureSave,
    index: Int,
    fontScale: Float,
    onClick: () -> Unit,
) {
    val strings = LocalStrings.current
    val lang = LocalAppLanguage.current
    val accents = LocalFelgrimAccents.current

    val hasItem = choice.requiredItemId == null || save.items.contains(choice.requiredItemId)
    val hasGold = choice.requiredGold <= 0 || save.gold >= choice.requiredGold
    val unlocked = hasItem && hasGold

    Surface(
        onClick = onClick,
        enabled = unlocked,
        shape = RoundedCornerShape(14.dp),
        color = if (unlocked) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            width = if (unlocked) 1.2.dp else 1.dp,
            color = if (unlocked) accents.gold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("choice_button_${choice.targetSection}_$index"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val choiceStyle = MaterialTheme.typography.titleMedium
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = choice.label,
                    style = choiceStyle.copy(
                        fontSize = choiceStyle.fontSize * fontScale,
                        lineHeight = choiceStyle.lineHeight * fontScale,
                    ),
                    color = if (unlocked) MaterialTheme.colorScheme.onSurface else accents.mutedInk,
                )
                if (choice.requiredItemId != null) {
                    val reqName = ItemCatalog.get(choice.requiredItemId).localizedName(lang)
                    Text(
                        text = "${strings.requiresItemPrefix} $reqName",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasItem) accents.emerald else accents.crimson,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (choice.requiredGold > 0) {
                    Text(
                        text = strings.requiresGoldPrefix.format(choice.requiredGold),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasGold) accents.gold else accents.crimson,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            if (unlocked) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${strings.sectionPrefix}$displayTargetSection",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            } else {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = accents.mutedInk, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun EndingSummaryCard(
    isVictory: Boolean,
    isPrologueMode: Boolean,
    save: AdventureSave,
    onRollNewHero: () -> Unit,
    onReturnToGateway: () -> Unit,
    onStartBookTwoPrologue: () -> Unit,
    onOpenBookTwoDlcLock: () -> Unit,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    val accent = if (isVictory) accents.gold else accents.crimson

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, accent),
            modifier = Modifier.testTag(if (isVictory) "victory_card" else "defeat_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = if (isVictory) Icons.Filled.EmojiEvents else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = when {
                        isPrologueMode && isVictory -> strings.bookTwoPrologueEndTitle
                        isVictory -> strings.victoryTitle
                        else -> strings.defeatTitle
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = when {
                        isPrologueMode && isVictory -> strings.bookTwoPrologueEndBody
                        isVictory -> strings.victorySubtitle
                        else -> strings.defeatSubtitle
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = accents.mutedInk,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${save.visitedSectionIds.size}", style = MaterialTheme.typography.headlineSmall, color = accents.gold)
                        Text(strings.sectionsVisitedStat, style = MaterialTheme.typography.labelSmall, color = accents.mutedInk)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${save.enemiesDefeatedCount}", style = MaterialTheme.typography.headlineSmall, color = accents.crimson)
                        Text(strings.foesVanquishedStat, style = MaterialTheme.typography.labelSmall, color = accents.mutedInk)
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (isPrologueMode && isVictory) {
                    Button(
                        onClick = onOpenBookTwoDlcLock,
                        colors = ButtonDefaults.buttonColors(containerColor = accents.crimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("prologue_open_dlc_lock_button"),
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.bookTwoTitle, style = MaterialTheme.typography.labelLarge)
                    }
                } else if (isPrologueMode && !isVictory) {
                    Button(
                        onClick = onStartBookTwoPrologue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("prologue_retry_button"),
                    ) {
                        Text(strings.retryButton)
                    }
                } else {
                    Button(
                        onClick = onRollNewHero,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("ending_new_hero_button"),
                    ) {
                        Text(strings.rollNewHeroButton)
                    }
                }
                OutlinedButton(
                    onClick = onReturnToGateway,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ending_gateway_button"),
                ) {
                    Text(strings.returnToGateway)
                }
            }
        }

        // Strong Post-Victory Book II Hook Card (Shown after Book I §400 Victory without changing §400 text)
        if (isVictory && !isPrologueMode) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, accents.crimson),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("victory_book2_hook_card"),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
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
                                        colors = listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.88f))
                                    )
                                )
                                .padding(14.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Column {
                                Text(
                                    text = strings.bookTwoVolumeTag.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFD6A5),
                                )
                                Text(
                                    text = strings.bookTwoTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = strings.victoryBookTwoHookTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = accents.gold,
                        )
                        Text(
                            text = strings.victoryBookTwoHookBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Button(
                            onClick = onStartBookTwoPrologue,
                            colors = ButtonDefaults.buttonColors(containerColor = accents.crimson),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("victory_play_book2_prologue_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.playBookTwoPrologueButton, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

private fun bossPortraitDrawable(enemyName: String): Int? {
    val lower = enemyName.lowercase()
    return when {
        lower.contains("malakor") -> R.drawable.img_boss_malakor_1796821198035
        lower.contains("general") -> R.drawable.img_boss_bone_general_1796821197002
        lower.contains("troll") -> R.drawable.img_boss_troll_1796821195220
        else -> null
    }
}

@Composable
private fun VitalityWarningBanners(
    save: AdventureSave,
    inActiveCombat: Boolean,
    canOpenDrawer: Boolean,
    onDrinkPotion: (String) -> Unit,
    onEatProvision: () -> Unit,
    onOpenSheet: () -> Unit,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current

    val isLowStamina = save.currentStamina > 0L && (
        save.currentStamina <= 6L ||
            save.currentStamina * 100L <= save.initialStamina.coerceAtLeast(1L) * 35L
        )
    val isLowLuck = save.currentLuck <= 3L

    if (!isLowStamina && !isLowLuck) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isLowStamina) {
            val hasHealthPotion = save.items.contains("health_potion")
            val canEatNow = !inActiveCombat && save.provisions > 0L && save.currentStamina < save.initialStamina

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accents.crimson.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accents.crimson.copy(alpha = 0.7f)),
                modifier = Modifier.testTag("low_stamina_warning_banner"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = strings.lowStaminaWarningTitle,
                            tint = accents.crimson,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.lowStaminaWarningTitle.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accents.crimson,
                            )
                            Text(
                                text = strings.lowStaminaWarningBody.format(save.currentStamina.toInt(), save.initialStamina.toInt()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasHealthPotion) {
                            Button(
                                onClick = { onDrinkPotion("health_potion") },
                                colors = ButtonDefaults.buttonColors(containerColor = accents.crimson),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("quick_drink_health_potion_button"),
                            ) {
                                Icon(Icons.Filled.LocalDrink, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.useHealthPotionNow, style = MaterialTheme.typography.labelSmall)
                            }
                        } else if (canEatNow) {
                            Button(
                                onClick = onEatProvision,
                                colors = ButtonDefaults.buttonColors(containerColor = accents.emerald),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("quick_eat_provision_button"),
                            ) {
                                Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.eatProvisionNow, style = MaterialTheme.typography.labelSmall)
                            }
                        } else if (canOpenDrawer) {
                            OutlinedButton(
                                onClick = onOpenSheet,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("quick_open_sheet_stamina_button"),
                            ) {
                                Text(strings.openPackButton, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        if (isLowLuck) {
            val hasLuckPotion = save.items.contains("luck_potion")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accents.gold.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accents.gold.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("low_luck_warning_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Casino,
                        contentDescription = strings.lowLuckWarningTitle,
                        tint = accents.gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.lowLuckWarningTitle.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accents.gold,
                        )
                        Text(
                            text = strings.lowLuckWarningBody.format(save.currentLuck.toInt(), save.initialLuck.toInt()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (hasLuckPotion) {
                        Button(
                            onClick = { onDrinkPotion("luck_potion") },
                            colors = ButtonDefaults.buttonColors(containerColor = accents.emerald),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quick_drink_luck_potion_button"),
                        ) {
                            Text(strings.drinkButton, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

