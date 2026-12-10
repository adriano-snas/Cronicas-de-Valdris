package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ExperiencePreferencesManager
import com.example.audio.GameHaptic
import com.example.audio.GameSfx
import com.example.audio.SoundtrackManager
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.ItemCatalog
import com.example.data.i18n.ItemCategory
import com.example.data.i18n.stringsFor
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.SectionEffects
import com.example.data.model.StoryChoice
import com.example.data.model.StorySection
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.data.repository.BookRepository
import com.example.data.repository.HybridAdventureRepository
import com.example.ui.components.PerfectCampaignStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class AppScreen {
    GATEWAY,
    CHARACTER_CREATION,
    READER,
    BOOK2_DLC_LOCK,
}

enum class CombatRoundPhase {
    READY,
    ROLLING,
    AWAITING_LUCK_DECISION,
    VICTORY,
    DEFEAT,
}

enum class RoundOutcome {
    NONE,
    HERO_HIT,
    ENEMY_HIT,
    TIE,
}

data class CombatUiState(
    val sectionId: Int,
    val enemyIndex: Int = 0,
    val enemyCurrentStamina: Int = 0,
    val enemyMaxStamina: Int = 0,
    val roundNumber: Int = 0,
    val phase: CombatRoundPhase = CombatRoundPhase.READY,
    val heroDice: Pair<Int, Int> = 3 to 4,
    val enemyDice: Pair<Int, Int> = 2 to 5,
    val heroAttackTotal: Int = 0,
    val enemyAttackTotal: Int = 0,
    val roundOutcome: RoundOutcome = RoundOutcome.NONE,
    val luckDice: Pair<Int, Int>? = null,
    val lastBannerMessage: String? = null,
    val lastRoundSummaryLine: String? = null,
)

data class LuckTestUiState(
    val sectionId: Int,
    val isRolling: Boolean = false,
    val dice: Pair<Int, Int> = 3 to 3,
    val resolved: Boolean = false,
    val succeeded: Boolean = false,
)

data class CharacterCreationState(
    val heroName: String = "",
    val adventureCodeInput: String = "",
    val isRolling: Boolean = false,
    val hasRolled: Boolean = false,
    val skillDie: Int = 4,
    val staminaDice: Pair<Int, Int> = 3 to 4,
    val luckDie: Int = 4,
) {
    val rolledSkill: Int get() = skillDie + 6
    val rolledStamina: Int get() = staminaDice.first + staminaDice.second + 12
    val rolledLuck: Int get() = luckDie + 6

    val normalizedCodeOrNull: String?
        get() = RunMutationEngine.normalizeCode(adventureCodeInput)

    val isCodeInputValid: Boolean
        get() = adventureCodeInput.isBlank() || normalizedCodeOrNull != null
}

data class JournalEntry(
    val sectionId: Int,
    val displaySectionNumber: Int = sectionId,
    val location: String,
    val title: String,
)

data class GoldLedgerEntry(
    val sectionId: Int,
    val displaySectionNumber: Int = sectionId,
    val title: String,
    val itemIds: List<String> = emptyList(),
    val delta: Int,
    val balanceAfter: Int,
    val isInitial: Boolean = false,
)

data class AdventureUiState(
    val screen: AppScreen = AppScreen.GATEWAY,
    val isLoadingCloud: Boolean = true,
    val isSignedInWithGoogle: Boolean = false,
    val isSyncingCloud: Boolean = false,
    val cloudError: String? = null,
    val profile: UserProfile? = null,
    val saves: List<AdventureSave> = emptyList(),
    val activeSave: AdventureSave? = null,
    val prologueSave: AdventureSave? = null,
    val isPrologueMode: Boolean = false,
    val runMutation: RunMutationProfile? = null,
    val currentSection: StorySection? = null,
    val journalEntries: List<JournalEntry> = emptyList(),
    val goldLedgerEntries: List<GoldLedgerEntry> = emptyList(),
    val language: AppLanguage = AppLanguage.defaultFromDevice(),
    val themeMode: ThemeMode = ThemeMode.TORCHLIGHT_DARK,
    val creation: CharacterCreationState = CharacterCreationState(),
    val combat: CombatUiState? = null,
    val luckTest: LuckTestUiState? = null,
    val lastAppliedEffects: SectionEffects? = null,
    val toastMessage: String? = null,
    val isSaving: Boolean = false,
) {
    val readerSave: AdventureSave?
        get() = if (isPrologueMode) prologueSave else activeSave

    val currentAdventureCode: String?
        get() = if (isPrologueMode) null else runMutation?.adventureCode
}

class AdventureViewModel(
    private val bookRepository: BookRepository,
    private val repository: HybridAdventureRepository,
    private val soundtrackManager: SoundtrackManager,
    private val experienceManager: ExperiencePreferencesManager,
    initialLanguage: AppLanguage,
    initialTheme: ThemeMode,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AdventureUiState(
            language = initialLanguage,
            themeMode = initialTheme,
            isSignedInWithGoogle = repository.isSignedIn,
        )
    )
    val uiState: StateFlow<AdventureUiState> = _uiState.asStateFlow()

    private var bookSections: Map<Int, StorySection> = emptyMap()
    private var bookTwoPrologueSections: Map<Int, StorySection> = emptyMap()
    private var syncedProfilePrefs = false

    init {
        viewModelScope.launch {
            loadBookEdition(initialLanguage)
            repository.ensureUserProfile(initialTheme, initialLanguage)
            observeProfile()
            observeSaves()
            if (repository.isSignedIn) {
                syncWithCloud(showSuccessToast = false)
            }
        }
    }

    suspend fun getBookOneSections(): Map<Int, StorySection> {
        if (bookSections.isNotEmpty()) return bookSections
        return bookRepository.loadBook(_uiState.value.language).also { bookSections = it }
    }

    fun onAuthStateChanged(isSignedIn: Boolean) {
        val wasSignedIn = _uiState.value.isSignedInWithGoogle
        _uiState.update { it.copy(isSignedInWithGoogle = isSignedIn) }
        if (isSignedIn && !wasSignedIn) {
            viewModelScope.launch {
                syncWithCloud(showSuccessToast = true)
            }
        }
    }

    fun triggerManualCloudSync() {
        if (!_uiState.value.isSignedInWithGoogle) return
        viewModelScope.launch {
            syncWithCloud(showSuccessToast = true)
        }
    }

    private suspend fun syncWithCloud(showSuccessToast: Boolean) {
        if (_uiState.value.isSyncingCloud) return
        _uiState.update { it.copy(isSyncingCloud = true, cloudError = null) }
        val state = _uiState.value
        val strings = stringsFor(state.language)
        val summary = runCatching {
            repository.syncWithCloudIfSignedIn(
                defaultTheme = state.themeMode,
                defaultLanguage = state.language,
            )
        }.getOrNull()

        val message = when {
            summary == null || !summary.syncedSuccessfully -> null
            summary.conflicts.isNotEmpty() -> {
                val first = summary.conflicts.first()
                strings.syncConflictNotice.format(first.heroName)
            }
            showSuccessToast -> strings.syncCompleteToast
            else -> null
        }

        _uiState.update {
            it.copy(
                isSyncingCloud = false,
                toastMessage = message ?: it.toastMessage,
            )
        }
    }

    private fun resolveMutation(save: AdventureSave?): RunMutationProfile? {
        if (save == null) return null
        val seed = RunMutationEngine.seedForSave(save)
        val existing = _uiState.value.runMutation
        return if (existing != null && existing.seed == seed) {
            existing
        } else {
            RunMutationEngine.forSave(save)
        }
    }

    private fun activeSectionsMap(isPrologue: Boolean = _uiState.value.isPrologueMode): Map<Int, StorySection> {
        return if (isPrologue) bookTwoPrologueSections else bookSections
    }

    private fun buildJournalEntries(
        save: AdventureSave?,
        mutation: RunMutationProfile?,
        isPrologue: Boolean = false,
    ): List<JournalEntry> {
        val sections = activeSectionsMap(isPrologue)
        if (save == null || sections.isEmpty()) return emptyList()
        return save.visitedSectionIds
            .takeLast(12)
            .reversed()
            .mapNotNull { idLong ->
                val sec = sections[idLong.toInt()] ?: return@mapNotNull null
                JournalEntry(
                    sectionId = sec.id,
                    displaySectionNumber = if (isPrologue) sec.id else (mutation?.displayNumber(sec.id) ?: sec.id),
                    location = sec.location,
                    title = sec.title,
                )
            }
    }

    private fun buildGoldLedgerEntries(
        save: AdventureSave?,
        mutation: RunMutationProfile?,
        isPrologue: Boolean = false,
    ): List<GoldLedgerEntry> {
        val sections = activeSectionsMap(isPrologue)
        if (save == null) return emptyList()
        val entries = mutableListOf(
            GoldLedgerEntry(
                sectionId = 1,
                displaySectionNumber = 1,
                title = "",
                delta = 10,
                balanceAfter = 10,
                isInitial = true,
            ),
        )
        var runningBalance = 10
        for (idLong in save.claimedSectionIds) {
            val sec = sections[idLong.toInt()] ?: continue
            val delta = sec.effects.goldDelta
            if (delta != 0) {
                runningBalance = (runningBalance + delta).coerceAtLeast(0)
                entries.add(
                    GoldLedgerEntry(
                        sectionId = sec.id,
                        displaySectionNumber = if (isPrologue) sec.id else (mutation?.displayNumber(sec.id) ?: sec.id),
                        title = sec.title,
                        itemIds = sec.effects.addItems,
                        delta = delta,
                        balanceAfter = runningBalance,
                    ),
                )
            }
        }
        return entries.reversed()
    }

    private suspend fun loadBookEdition(lang: AppLanguage) {
        bookSections = bookRepository.loadBook(lang)
        bookTwoPrologueSections = bookRepository.loadBookTwoPrologue(lang)
        val curState = _uiState.value
        if (curState.isPrologueMode) {
            val pSave = curState.prologueSave
            if (pSave != null) {
                val sec = bookTwoPrologueSections[pSave.sectionIdInt]
                _uiState.update {
                    it.copy(
                        currentSection = sec,
                        journalEntries = buildJournalEntries(pSave, null, isPrologue = true),
                        goldLedgerEntries = buildGoldLedgerEntries(pSave, null, isPrologue = true),
                    )
                }
            }
        } else {
            val active = curState.activeSave
            if (active != null) {
                val mutation = resolveMutation(active)
                val sec = bookSections[active.sectionIdInt]?.let { mutation?.mutateSection(it) ?: it }
                _uiState.update {
                    it.copy(
                        runMutation = mutation,
                        currentSection = sec,
                        journalEntries = buildJournalEntries(active, mutation, isPrologue = false),
                        goldLedgerEntries = buildGoldLedgerEntries(active, mutation, isPrologue = false),
                    )
                }
            }
        }
    }

    private fun observeProfile() {
        viewModelScope.launch {
            repository.observeUserProfile()
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingCloud = false,
                            cloudError = error.message,
                        )
                    }
                }
                .collect { profile ->
                    if (profile != null) {
                        val storedLang = AppLanguage.fromCode(profile.languageCode)
                        val storedTheme = profile.resolvedThemeMode()
                        val langChanged = !syncedProfilePrefs && storedLang != _uiState.value.language
                        syncedProfilePrefs = true
                        _uiState.update {
                            it.copy(
                                profile = profile,
                                language = if (langChanged) storedLang else it.language,
                                themeMode = storedTheme,
                                cloudError = null,
                            )
                        }
                        if (langChanged) {
                            loadBookEdition(storedLang)
                        }
                    }
                }
        }
    }

    private fun observeSaves() {
        viewModelScope.launch {
            repository.observeSaves()
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingCloud = false,
                            cloudError = error.message,
                        )
                    }
                }
                .collect { saves ->
                    val currentActiveId = _uiState.value.activeSave?.id
                    val resolvedActive = saves.firstOrNull { it.activeSlot }
                        ?: saves.firstOrNull { it.id == currentActiveId }
                        ?: saves.firstOrNull()

                    _uiState.update { state ->
                        if (state.isPrologueMode) {
                            state.copy(
                                isLoadingCloud = false,
                                cloudError = null,
                                saves = saves,
                                activeSave = resolvedActive,
                            )
                        } else {
                            val mutation = resolveMutation(resolvedActive)
                            val sec = resolvedActive?.let { s ->
                                bookSections[s.sectionIdInt]?.let { raw -> mutation?.mutateSection(raw) ?: raw }
                            } ?: state.currentSection
                            state.copy(
                                isLoadingCloud = false,
                                cloudError = null,
                                saves = saves,
                                activeSave = resolvedActive,
                                runMutation = mutation,
                                currentSection = sec,
                                journalEntries = buildJournalEntries(resolvedActive, mutation, isPrologue = false),
                                goldLedgerEntries = buildGoldLedgerEntries(resolvedActive, mutation, isPrologue = false),
                            )
                        }
                    }
                }
        }
    }

    fun setLanguage(language: AppLanguage) {
        if (_uiState.value.language == language) return
        _uiState.update { it.copy(language = language) }
        viewModelScope.launch {
            loadBookEdition(language)
            repository.updateUserPreferences(language = language)
        }
    }

    fun toggleTheme() {
        val next = if (_uiState.value.themeMode == ThemeMode.TORCHLIGHT_DARK) {
            ThemeMode.PARCHMENT_LIGHT
        } else {
            ThemeMode.TORCHLIGHT_DARK
        }
        _uiState.update { it.copy(themeMode = next) }
        viewModelScope.launch {
            repository.updateUserPreferences(themeMode = next)
        }
    }

    fun showCodeCopiedToast() {
        val strings = stringsFor(_uiState.value.language)
        _uiState.update { it.copy(toastMessage = strings.codeCopiedToast) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun navigateToGateway() {
        _uiState.update {
            it.copy(
                screen = AppScreen.GATEWAY,
                isPrologueMode = false,
                prologueSave = null,
                combat = null,
                luckTest = null,
                lastAppliedEffects = null,
            )
        }
    }

    fun openBookTwoDlcLock() {
        _uiState.update {
            it.copy(
                screen = AppScreen.BOOK2_DLC_LOCK,
                combat = null,
                luckTest = null,
                lastAppliedEffects = null,
            )
        }
    }

    fun startBookTwoPrologue() {
        val state = _uiState.value
        val strings = stringsFor(state.language)
        viewModelScope.launch {
            if (bookTwoPrologueSections.isEmpty()) {
                bookTwoPrologueSections = bookRepository.loadBookTwoPrologue(state.language)
            }
            val legacyEarned = PerfectCampaignStatus.evaluate(state.profile, state.saves).isPerfectEarned
            val baseHero = state.activeSave
            val heroName = baseHero?.heroName?.ifBlank { strings.defaultHeroName } ?: strings.defaultHeroName
            val initSkill = (baseHero?.initialSkill ?: 10L).coerceIn(8L, 12L)
            val initStamina = (baseHero?.initialStamina ?: 20L).coerceIn(16L, 24L)
            val initLuck = ((baseHero?.initialLuck ?: 10L) + if (legacyEarned) 1L else 0L).coerceIn(8L, 14L)
            val startingItems = buildList {
                add("basic_sword")
                add("health_potion")
                if (legacyEarned) add("ember_heirloom")
            }

            val prologueSession = AdventureSave(
                id = "book2_prologue_session",
                slotName = strings.bookTwoPrologueHeader,
                heroName = heroName,
                activeSlot = false,
                status = AdventureStatus.IN_PROGRESS.name,
                currentSectionId = 1L,
                initialSkill = initSkill,
                currentSkill = initSkill,
                initialStamina = initStamina,
                currentStamina = initStamina,
                initialLuck = initLuck,
                currentLuck = initLuck,
                gold = 10L,
                provisions = 3L,
                items = startingItems,
                equippedWeaponId = "basic_sword",
                weaponSkillBonus = 0L,
                visitedSectionIds = listOf(1L),
            )

            _uiState.update {
                it.copy(
                    isPrologueMode = true,
                    prologueSave = prologueSession,
                    screen = AppScreen.READER,
                    combat = null,
                    luckTest = null,
                    lastAppliedEffects = null,
                )
            }
            enterSection(prologueSession, 1, fromStart = true, isPrologue = true)
        }
    }

    fun openCharacterCreation() {
        _uiState.update {
            it.copy(
                screen = AppScreen.CHARACTER_CREATION,
                isPrologueMode = false,
                prologueSave = null,
                creation = CharacterCreationState(heroName = "", adventureCodeInput = ""),
            )
        }
    }

    fun updateHeroName(name: String) {
        _uiState.update { it.copy(creation = it.creation.copy(heroName = name.take(40))) }
    }

    fun updateAdventureCode(code: String) {
        val sanitized = code.uppercase().filter { it.isLetterOrDigit() || it == '-' || it == ' ' }.take(11)
        _uiState.update { it.copy(creation = it.creation.copy(adventureCodeInput = sanitized)) }
    }

    fun rollCharacterAttributes() {
        if (_uiState.value.creation.isRolling) return
        soundtrackManager.playSfx(GameSfx.DICE_ROLL)
        experienceManager.performHaptic(GameHaptic.DICE_ROLL)
        viewModelScope.launch {
            _uiState.update { it.copy(creation = it.creation.copy(isRolling = true)) }
            repeat(7) {
                _uiState.update {
                    it.copy(
                        creation = it.creation.copy(
                            skillDie = Random.nextInt(1, 7),
                            staminaDice = Random.nextInt(1, 7) to Random.nextInt(1, 7),
                            luckDie = Random.nextInt(1, 7),
                        )
                    )
                }
                delay(55L)
            }
            val rolled = StoryTransitionEngine.rollInitialAttributes()
            _uiState.update {
                it.copy(
                    creation = it.creation.copy(
                        isRolling = false,
                        hasRolled = true,
                        skillDie = rolled.skillDie,
                        staminaDice = rolled.staminaDice,
                        luckDie = rolled.luckDie,
                    )
                )
            }
        }
    }

    fun embarkNewAdventure() {
        val state = _uiState.value
        val creation = state.creation
        if (!creation.hasRolled || !creation.isCodeInputValid || state.isSaving) return
        val strings = stringsFor(state.language)
        val heroName = creation.heroName.trim().ifBlank { strings.defaultHeroName }
        val prevActiveIds = state.saves.filter { it.activeSlot }.map { it.id }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = repository.createNewAdventure(
                heroName = heroName,
                initialSkill = creation.rolledSkill,
                initialStamina = creation.rolledStamina,
                initialLuck = creation.rolledLuck,
                slotName = "$heroName · ${strings.inProgressTag}",
                previousActiveIds = prevActiveIds,
                adventureCode = creation.normalizedCodeOrNull,
            )
            result.onSuccess { freshSave ->
                _uiState.update { it.copy(isPrologueMode = false, prologueSave = null) }
                enterSection(freshSave, 1, fromStart = true, isPrologue = false)
                _uiState.update { it.copy(screen = AppScreen.READER, isSaving = false) }
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false, toastMessage = err.localizedMessage) }
            }
        }
    }

    fun continueAdventure(save: AdventureSave) {
        viewModelScope.launch {
            if (!save.activeSlot && save.id.isNotBlank()) {
                repository.activateSaveSlot(save.id, _uiState.value.saves)
            }
            val mutation = RunMutationEngine.forSave(save)
            val sec = bookSections[save.sectionIdInt]?.let { mutation.mutateSection(it) }
            val initCombat = buildInitialCombatState(save, sec)
            val initLuck = buildInitialLuckState(save, sec)
            val activeUpdated = save.copy(activeSlot = true)
            _uiState.update {
                it.copy(
                    screen = AppScreen.READER,
                    isPrologueMode = false,
                    prologueSave = null,
                    activeSave = activeUpdated,
                    runMutation = mutation,
                    currentSection = sec,
                    journalEntries = buildJournalEntries(activeUpdated, mutation, isPrologue = false),
                    goldLedgerEntries = buildGoldLedgerEntries(activeUpdated, mutation, isPrologue = false),
                    combat = initCombat,
                    luckTest = initLuck,
                    lastAppliedEffects = null,
                )
            }
        }
    }

    fun deleteBookmark(saveId: String) {
        viewModelScope.launch {
            repository.deleteSaveSlot(saveId)
        }
    }

    fun saveCloudBookmark() {
        if (_uiState.value.isPrologueMode) return
        val active = _uiState.value.activeSave ?: return
        val strings = stringsFor(_uiState.value.language)
        val mutation = _uiState.value.runMutation ?: RunMutationEngine.forSave(active)
        val displaySec = mutation.displayNumber(active.sectionIdInt)
        viewModelScope.launch {
            val label = "${active.heroName} · ${strings.sectionPrefix}$displaySec"
            val res = repository.createBookmarkFrom(active, label)
            res.onSuccess {
                _uiState.update { it.copy(toastMessage = strings.bookmarkSavedToast) }
            }.onFailure { e ->
                _uiState.update { it.copy(toastMessage = e.localizedMessage) }
            }
        }
    }

    fun selectChoice(choice: StoryChoice) {
        val state = _uiState.value
        val active = state.readerSave ?: return
        val isPrologue = state.isPrologueMode
        val targetSection = activeSectionsMap(isPrologue)[choice.targetSection]
        val prepSave = StoryTransitionEngine.prepareChoice(active, choice, targetSection) ?: return

        viewModelScope.launch {
            enterSection(prepSave, choice.targetSection, fromStart = false, isPrologue = isPrologue)
        }
    }

    private suspend fun enterSection(
        baseSave: AdventureSave,
        sectionId: Int,
        fromStart: Boolean,
        isPrologue: Boolean,
    ) {
        val rawSection = activeSectionsMap(isPrologue)[sectionId] ?: return
        val mutation = if (isPrologue) null else (resolveMutation(baseSave) ?: RunMutationEngine.forSave(baseSave))
        val section = mutation?.mutateSection(rawSection) ?: rawSection
        val wasVictoryBefore = baseSave.resolvedStatus() == AdventureStatus.VICTORY

        val entry = StoryTransitionEngine.applySectionEntry(baseSave, section)
        val save = entry.updatedSave
        val appliedEffects = entry.appliedEffects
        val finalStatus = entry.finalStatus

        if (appliedEffects != null && (
                appliedEffects.addItems.isNotEmpty() ||
                    appliedEffects.goldDelta > 0 ||
                    appliedEffects.provisionsDelta > 0 ||
                    appliedEffects.luckDelta > 0
                )
        ) {
            soundtrackManager.playSfx(GameSfx.LUCK_CHIME)
            experienceManager.performHaptic(GameHaptic.LUCK_SUCCESS)
        } else if (appliedEffects != null && appliedEffects.staminaDelta < 0) {
            experienceManager.performHaptic(GameHaptic.PLAYER_DAMAGED)
        }
        if (finalStatus == AdventureStatus.VICTORY && !wasVictoryBefore) {
            experienceManager.performHaptic(GameHaptic.VICTORY)
        }

        val initCombat = if (finalStatus == AdventureStatus.IN_PROGRESS) buildInitialCombatState(save, section) else null
        val initLuck = if (finalStatus == AdventureStatus.IN_PROGRESS) buildInitialLuckState(save, section) else null

        _uiState.update {
            it.copy(
                activeSave = if (isPrologue) it.activeSave else save,
                prologueSave = if (isPrologue) save else it.prologueSave,
                runMutation = if (isPrologue) it.runMutation else mutation,
                currentSection = section,
                journalEntries = buildJournalEntries(save, mutation, isPrologue = isPrologue),
                goldLedgerEntries = buildGoldLedgerEntries(save, mutation, isPrologue = isPrologue),
                combat = initCombat,
                luckTest = initLuck,
                lastAppliedEffects = appliedEffects,
            )
        }

        if (!isPrologue) {
            if (!fromStart || appliedEffects != null) {
                repository.updateAdventureProgress(save)
            }
            if (finalStatus == AdventureStatus.VICTORY && !wasVictoryBefore) {
                repository.incrementVictories()
            }
        }
    }

    private fun buildInitialCombatState(save: AdventureSave, section: StorySection?): CombatUiState? {
        val spec = section?.combat ?: return null
        if (save.defeatedCombatSectionIds.contains(section.id.toLong())) return null
        val firstEnemy = spec.enemies.firstOrNull() ?: return null
        return CombatUiState(
            sectionId = section.id,
            enemyIndex = 0,
            enemyCurrentStamina = firstEnemy.stamina,
            enemyMaxStamina = firstEnemy.stamina,
            roundNumber = 0,
            phase = CombatRoundPhase.READY,
        )
    }

    private fun buildInitialLuckState(save: AdventureSave, section: StorySection?): LuckTestUiState? {
        if (section?.luckTest == null) return null
        if (save.resolvedLuckSectionIds.contains(section.id.toLong())) return null
        return LuckTestUiState(sectionId = section.id)
    }

    // --- COMBAT MECHANICS (Shared by Book I & Book II Prologue) ---
    fun rollCombatRound() {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val combat = state.combat ?: return
        val spec = state.currentSection?.combat ?: return
        val enemy = spec.enemies.getOrNull(combat.enemyIndex) ?: return
        if (combat.phase != CombatRoundPhase.READY) return

        val strings = stringsFor(state.language)
        val fastCombat = experienceManager.state.value.fastCombatEnabled

        viewModelScope.launch {
            soundtrackManager.playSfx(GameSfx.DICE_ROLL)
            experienceManager.performHaptic(GameHaptic.DICE_ROLL)
            if (!fastCombat) {
                _uiState.update {
                    it.copy(combat = combat.copy(phase = CombatRoundPhase.ROLLING, luckDice = null, lastBannerMessage = null))
                }
                repeat(6) {
                    _uiState.update { cur ->
                        val c = cur.combat ?: return@update cur
                        cur.copy(
                            combat = c.copy(
                                heroDice = Random.nextInt(1, 7) to Random.nextInt(1, 7),
                                enemyDice = Random.nextInt(1, 7) to Random.nextInt(1, 7),
                            )
                        )
                    }
                    delay(55L)
                }
            }

            val res = StoryTransitionEngine.resolveCombatRound(
                heroEffectiveSkill = save.effectiveCombatSkill,
                enemySkill = enemy.skill,
            )
            val nextRound = combat.roundNumber + 1

            when (res.outcome) {
                RoundOutcome.TIE -> {
                    val summaryLine = strings.combatSummaryTie.format(nextRound, res.heroAttackTotal, res.enemyAttackTotal)
                    _uiState.update { cur ->
                        cur.copy(
                            combat = cur.combat?.copy(
                                roundNumber = nextRound,
                                heroDice = res.heroDice,
                                enemyDice = res.enemyDice,
                                heroAttackTotal = res.heroAttackTotal,
                                enemyAttackTotal = res.enemyAttackTotal,
                                roundOutcome = RoundOutcome.TIE,
                                phase = CombatRoundPhase.READY,
                                luckDice = null,
                                lastBannerMessage = strings.tieRoundPrompt,
                                lastRoundSummaryLine = summaryLine,
                            )
                        )
                    }
                }
                RoundOutcome.HERO_HIT -> {
                    soundtrackManager.playSfx(GameSfx.SWORD_HIT)
                    experienceManager.performHaptic(GameHaptic.COMBAT_STRIKE)
                    val summaryLine = strings.combatSummaryHeroHit.format(nextRound, res.heroAttackTotal, res.enemyAttackTotal)
                    _uiState.update { cur ->
                        cur.copy(
                            combat = cur.combat?.copy(
                                roundNumber = nextRound,
                                heroDice = res.heroDice,
                                enemyDice = res.enemyDice,
                                heroAttackTotal = res.heroAttackTotal,
                                enemyAttackTotal = res.enemyAttackTotal,
                                roundOutcome = RoundOutcome.HERO_HIT,
                                phase = CombatRoundPhase.AWAITING_LUCK_DECISION,
                                luckDice = null,
                                lastBannerMessage = strings.youHitPrompt,
                                lastRoundSummaryLine = summaryLine,
                            )
                        )
                    }
                }
                RoundOutcome.ENEMY_HIT -> {
                    soundtrackManager.playSfx(GameSfx.SWORD_HIT)
                    experienceManager.performHaptic(GameHaptic.PLAYER_DAMAGED)
                    val summaryLine = strings.combatSummaryEnemyHit.format(nextRound, res.heroAttackTotal, res.enemyAttackTotal)
                    _uiState.update { cur ->
                        cur.copy(
                            combat = cur.combat?.copy(
                                roundNumber = nextRound,
                                heroDice = res.heroDice,
                                enemyDice = res.enemyDice,
                                heroAttackTotal = res.heroAttackTotal,
                                enemyAttackTotal = res.enemyAttackTotal,
                                roundOutcome = RoundOutcome.ENEMY_HIT,
                                phase = CombatRoundPhase.AWAITING_LUCK_DECISION,
                                luckDice = null,
                                lastBannerMessage = strings.enemyHitPrompt,
                                lastRoundSummaryLine = summaryLine,
                            )
                        )
                    }
                }
                RoundOutcome.NONE -> Unit
            }
        }
    }

    fun resolveCombatDamage(useLuck: Boolean) {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val combat = state.combat ?: return
        val spec = state.currentSection?.combat ?: return
        if (combat.phase != CombatRoundPhase.AWAITING_LUCK_DECISION) return
        val strings = stringsFor(state.language)
        val fastCombat = experienceManager.state.value.fastCombatEnabled
        val isPrologue = state.isPrologueMode

        viewModelScope.launch {
            if (useLuck && save.currentLuck > 0L) {
                soundtrackManager.playSfx(GameSfx.DICE_ROLL)
                experienceManager.performHaptic(GameHaptic.DICE_ROLL)
                if (!fastCombat) {
                    _uiState.update { it.copy(combat = combat.copy(phase = CombatRoundPhase.ROLLING)) }
                    repeat(5) {
                        _uiState.update { cur ->
                            cur.copy(combat = cur.combat?.copy(luckDice = Random.nextInt(1, 7) to Random.nextInt(1, 7)))
                        }
                        delay(50L)
                    }
                }
            } else {
                soundtrackManager.playSfx(GameSfx.SWORD_HIT)
            }

            val res = StoryTransitionEngine.applyCombatDamage(
                save = save,
                combat = combat,
                spec = spec,
                useLuck = useLuck,
            )
            if (res.updatedCombat.phase == CombatRoundPhase.VICTORY) {
                experienceManager.performHaptic(GameHaptic.VICTORY)
            } else if (res.luckSucceeded == true) {
                soundtrackManager.playSfx(GameSfx.LUCK_CHIME)
                experienceManager.performHaptic(GameHaptic.LUCK_SUCCESS)
            } else if (combat.roundOutcome == RoundOutcome.ENEMY_HIT) {
                experienceManager.performHaptic(GameHaptic.PLAYER_DAMAGED)
            }

            val banner = when {
                res.usedLuck && combat.roundOutcome == RoundOutcome.HERO_HIT ->
                    if (res.luckSucceeded == true) strings.luckyStrikeMsg else strings.unluckyStrikeMsg
                res.usedLuck && combat.roundOutcome == RoundOutcome.ENEMY_HIT ->
                    if (res.luckSucceeded == true) strings.luckyDefenseMsg else strings.unluckyDefenseMsg
                res.updatedCombat.phase == CombatRoundPhase.VICTORY -> strings.combatVictoryBanner
                else -> null
            }

            val summaryOutcome = if (res.usedLuck) {
                val tag = if (res.luckSucceeded == true) strings.luckSuccessTitle else strings.luckFailureTitle
                "R${combat.roundNumber} · ${combat.heroAttackTotal} vs ${combat.enemyAttackTotal} · $tag (${res.damageApplied} dmg)"
            } else {
                "R${combat.roundNumber} · ${combat.heroAttackTotal} vs ${combat.enemyAttackTotal} · ${res.damageApplied} dmg"
            }

            _uiState.update {
                it.copy(
                    activeSave = if (isPrologue) it.activeSave else res.updatedSave,
                    prologueSave = if (isPrologue) res.updatedSave else it.prologueSave,
                    combat = res.updatedCombat.copy(
                        lastBannerMessage = banner,
                        lastRoundSummaryLine = summaryOutcome,
                    ),
                )
            }

            val shouldPersist = !isPrologue && (
                res.usedLuck ||
                    combat.roundOutcome == RoundOutcome.ENEMY_HIT ||
                    res.updatedCombat.phase == CombatRoundPhase.VICTORY ||
                    res.updatedCombat.enemyIndex != combat.enemyIndex
                )
            if (shouldPersist) {
                repository.updateAdventureProgress(res.updatedSave)
            }
        }
    }

    fun proceedAfterCombatVictory() {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val spec = state.currentSection?.combat ?: return
        val isPrologue = state.isPrologueMode
        viewModelScope.launch {
            enterSection(save, spec.winNextSection, fromStart = false, isPrologue = isPrologue)
        }
    }

    fun fleeCombat() {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val spec = state.currentSection?.combat ?: return
        val combat = state.combat ?: return
        val isPrologue = state.isPrologueMode
        if (spec.canFleeAfterRound <= 0 || combat.roundNumber < spec.canFleeAfterRound) return

        val afterFleeStamina = (save.currentStamina - 2L).coerceAtLeast(0L)
        val updated = save.copy(
            currentStamina = afterFleeStamina,
            status = if (afterFleeStamina <= 0L) AdventureStatus.DEFEATED.name else AdventureStatus.IN_PROGRESS.name,
        )
        viewModelScope.launch {
            if (afterFleeStamina <= 0L) {
                _uiState.update {
                    it.copy(
                        activeSave = if (isPrologue) it.activeSave else updated,
                        prologueSave = if (isPrologue) updated else it.prologueSave,
                        combat = combat.copy(phase = CombatRoundPhase.DEFEAT),
                    )
                }
                if (!isPrologue) {
                    repository.updateAdventureProgress(updated)
                }
            } else {
                enterSection(updated, spec.fleeNextSection, fromStart = false, isPrologue = isPrologue)
            }
        }
    }

    // --- STANDALONE STORY LUCK TEST ---
    fun performStoryLuckTest() {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val lt = state.luckTest ?: return
        val isPrologue = state.isPrologueMode
        if (lt.isRolling || lt.resolved) return
        val fastCombat = experienceManager.state.value.fastCombatEnabled

        viewModelScope.launch {
            soundtrackManager.playSfx(GameSfx.DICE_ROLL)
            experienceManager.performHaptic(GameHaptic.DICE_ROLL)
            if (!fastCombat) {
                _uiState.update { it.copy(luckTest = lt.copy(isRolling = true)) }
                repeat(6) {
                    _uiState.update { cur ->
                        cur.copy(luckTest = cur.luckTest?.copy(dice = Random.nextInt(1, 7) to Random.nextInt(1, 7)))
                    }
                    delay(55L)
                }
            }
            val res = StoryTransitionEngine.resolveStoryLuckTest(save, lt.sectionId)
            if (res.succeeded) {
                soundtrackManager.playSfx(GameSfx.LUCK_CHIME)
                experienceManager.performHaptic(GameHaptic.LUCK_SUCCESS)
            } else {
                experienceManager.performHaptic(GameHaptic.PLAYER_DAMAGED)
            }
            _uiState.update {
                it.copy(
                    activeSave = if (isPrologue) it.activeSave else res.updatedSave,
                    prologueSave = if (isPrologue) res.updatedSave else it.prologueSave,
                    luckTest = lt.copy(
                        isRolling = false,
                        dice = res.dice,
                        resolved = true,
                        succeeded = res.succeeded,
                    ),
                )
            }
            if (!isPrologue) {
                repository.updateAdventureProgress(res.updatedSave)
            }
        }
    }

    fun proceedAfterLuckTest() {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val lt = state.luckTest ?: return
        val spec = state.currentSection?.luckTest ?: return
        val isPrologue = state.isPrologueMode
        if (!lt.resolved) return
        val target = if (lt.succeeded) spec.luckySection else spec.unluckySection
        viewModelScope.launch {
            enterSection(save, target, fromStart = false, isPrologue = isPrologue)
        }
    }

    // --- CONSUMABLES (PROVISIONS & POTIONS) ---
    fun eatProvision() {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val isPrologue = state.isPrologueMode
        val strings = stringsFor(state.language)
        if (save.resolvedStatus() != AdventureStatus.IN_PROGRESS) return
        val inActiveCombat = state.combat != null && state.combat.phase != CombatRoundPhase.VICTORY
        if (inActiveCombat) {
            _uiState.update { it.copy(toastMessage = strings.cannotEatInCombat) }
            return
        }
        if (save.provisions <= 0L) return
        if (save.currentStamina >= save.initialStamina) {
            _uiState.update { it.copy(toastMessage = strings.staminaAlreadyFull) }
            return
        }
        val updated = StoryTransitionEngine.applyEatProvision(save, inActiveCombat = false) ?: return
        soundtrackManager.playSfx(GameSfx.POTION_DRINK)
        _uiState.update {
            it.copy(
                activeSave = if (isPrologue) it.activeSave else updated,
                prologueSave = if (isPrologue) updated else it.prologueSave,
                toastMessage = strings.provisionRestoredMsg,
            )
        }
        if (!isPrologue) {
            viewModelScope.launch { repository.updateAdventureProgress(updated) }
        }
    }

    fun drinkPotion(itemId: String) {
        val state = _uiState.value
        val save = state.readerSave ?: return
        val isPrologue = state.isPrologueMode
        val strings = stringsFor(state.language)
        val def = ItemCatalog.get(itemId)
        val updated = StoryTransitionEngine.applyDrinkPotion(save, itemId) ?: return
        val msg = if (def.category == ItemCategory.HEALTH_POTION) strings.healthPotionUsedMsg else strings.luckPotionUsedMsg
        soundtrackManager.playSfx(GameSfx.POTION_DRINK)
        _uiState.update {
            it.copy(
                activeSave = if (isPrologue) it.activeSave else updated,
                prologueSave = if (isPrologue) updated else it.prologueSave,
                toastMessage = msg,
            )
        }
        if (!isPrologue) {
            viewModelScope.launch { repository.updateAdventureProgress(updated) }
        }
    }
}
