package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.OfficialGlossary
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.EndingType
import com.example.data.model.StorySection
import com.example.data.repository.BookRepository
import com.example.data.repository.ConflictWinner
import com.example.data.repository.LocalAdventureRepository
import com.example.data.repository.SaveConflictResolver
import com.example.ui.components.PerfectCampaignStatus
import com.example.viewmodel.BookBalanceSimulator
import com.example.viewmodel.BookGraphAuditor
import com.example.viewmodel.RunMutationEngine
import com.example.viewmodel.StoryTransitionEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybookFeaturesRobolectricTest {

    @Test
    fun `adventure code reproduces exact mutation across two players while anchoring 1 and 400`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val book = BookRepository(context).loadBook(AppLanguage.PT_BR)

        val code = RunMutationEngine.generateRandomCode()
        val formatted = RunMutationEngine.formatCode(code)
        assertEquals(9, formatted.length)
        assertEquals(code, RunMutationEngine.normalizeCode(formatted.lowercase()))
        assertNull(RunMutationEngine.normalizeCode("INVALID-0O1I"))

        val saveIdPlayerA = RunMutationEngine.buildSaveIdForCode("run", code)
        val saveIdPlayerB = RunMutationEngine.buildSaveIdForCode("run", formatted)
        assertTrue(saveIdPlayerA != saveIdPlayerB) // Distinct save IDs
        assertTrue(Regex("^[a-zA-Z0-9_\\-]+$").matches(saveIdPlayerA)) // Firestore-rule safe

        val profileA = RunMutationEngine.forSave(AdventureSave(id = saveIdPlayerA))
        val profileB = RunMutationEngine.forSave(AdventureSave(id = saveIdPlayerB))

        assertEquals(formatted, profileA.adventureCode)
        assertEquals(formatted, profileB.adventureCode)
        assertEquals(profileA.seed, profileB.seed)
        assertEquals(1, profileA.displayNumber(1))
        assertEquals(400, profileA.displayNumber(400))

        for (id in 1..400) {
            assertEquals(profileA.displayNumber(id), profileB.displayNumber(id))
            val sec = requireNotNull(book[id])
            assertEquals(profileA.mutateSection(sec), profileB.mutateSection(sec))
        }
    }

    @Test
    fun `official glossary enforces zero violations across Book I and Book II Prologue in all 3 languages`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = BookRepository(context)

        for (lang in AppLanguage.entries) {
            val book1 = repo.loadBook(lang)
            val b1Violations = OfficialGlossary.validateBookSections(lang, book1.values)
            assertTrue(
                "Book I ($lang) glossary violations: ${b1Violations.take(5)}",
                b1Violations.isEmpty(),
            )

            val prologue = repo.loadBookTwoPrologue(lang)
            assertEquals("Book II prologue must have exactly 10 sections ($lang)", 10, prologue.size)
            val b2Violations = OfficialGlossary.validateBookSections(lang, prologue.values)
            assertTrue(
                "Book II Prologue ($lang) glossary violations: ${b2Violations.take(5)}",
                b2Violations.isEmpty(),
            )
        }

        // Verify validator actively blocks drifted translations in future sections
        val badSection = StorySection(
            id = 999,
            act = 1,
            location = "Capela de Santo Aldous",
            title = "O Sanctum",
            narrative = "Ele segurava a corda com arpéu e uma poção de vida em Oakhaven.",
        )
        val caught = OfficialGlossary.validateBookSections(AppLanguage.PT_BR, listOf(badSection))
        assertTrue("Expected glossary validator to block drifted terms", caught.size >= 4)
    }

    @Test
    fun `book I and book II prologue pass complete graph audit with zero issues`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = BookRepository(context)

        for (lang in AppLanguage.entries) {
            val book1 = repo.loadBook(lang)
            val report1 = BookGraphAuditor.audit(book1, victorySectionId = 400)
            assertEquals("Book I ($lang) total issues must be 0: $report1", 0, report1.totalIssues)

            val prologue = repo.loadBookTwoPrologue(lang)
            val report2 = BookGraphAuditor.audit(prologue, victorySectionId = 10)
            assertEquals("Book II Prologue ($lang) total issues must be 0: $report2", 0, report2.totalIssues)
            assertEquals(EndingType.VICTORY, prologue[10]?.endingType)
        }
    }

    @Test
    fun `offline local repository persists guest saves and conflict resolver keeps higher progress`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val localRepo = LocalAdventureRepository(context)

        val created = localRepo.createNewAdventure(
            heroName = "Convidado Valdris",
            initialSkill = 10,
            initialStamina = 20,
            initialLuck = 10,
            slotName = "Convidado · Em Andamento",
            adventureCode = "V4K8M2RP",
        )
        assertTrue(created.id.contains("_c_V4K8M2RP_"))

        val advancedLocal = created.copy(
            currentSectionId = 196L,
            visitedSectionIds = (1L..25L).toList(),
            enemiesDefeatedCount = 5L,
        )
        localRepo.upsertSave(advancedLocal)

        val olderRemote = created.copy(
            currentSectionId = 90L,
            visitedSectionIds = (1L..6L).toList(),
            enemiesDefeatedCount = 1L,
        )

        assertTrue(SaveConflictResolver.hasMeaningfulConflict(advancedLocal, olderRemote))
        val (winnerSave, winner) = SaveConflictResolver.pickMoreAdvanced(advancedLocal, olderRemote)
        assertEquals(ConflictWinner.LOCAL, winner)
        assertEquals(196L, winnerSave.currentSectionId)

        val victoriousRemote = created.copy(
            status = AdventureStatus.VICTORY.name,
            currentSectionId = 400L,
            visitedSectionIds = (1L..22L).toList(),
            enemiesDefeatedCount = 7L,
        )
        val (winnerSave2, winner2) = SaveConflictResolver.pickMoreAdvanced(advancedLocal, victoriousRemote)
        assertEquals(ConflictWinner.CLOUD, winner2)
        assertEquals(400L, winnerSave2.currentSectionId)
    }

    @Test
    fun `book II prologue is playable end to end using same combat and luck engine`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prologue = BookRepository(context).loadBookTwoPrologue(AppLanguage.PT_BR)

        var save = AdventureSave(
            id = "book2_prologue_session",
            heroName = "Aldric",
            initialSkill = 11L,
            currentSkill = 11L,
            initialStamina = 22L,
            currentStamina = 22L,
            initialLuck = 11L,
            currentLuck = 11L,
            provisions = 3L,
            items = listOf("basic_sword", "health_potion", "ember_heirloom"),
            equippedWeaponId = "basic_sword",
            visitedSectionIds = listOf(1L),
        )

        // Follow path: §1 -> §3 (get Khaz-Varek Gate Seal) -> §4 (combat) -> §6 (use Seal) -> §7 -> §9 -> §10 (VICTORY)
        save = StoryTransitionEngine.applySectionEntry(save, requireNotNull(prologue[1])).updatedSave
        save = StoryTransitionEngine.applySectionEntry(save, requireNotNull(prologue[3])).updatedSave
        assertTrue(save.items.contains("khaz_varek_seal"))

        val sec4 = requireNotNull(prologue[4])
        assertNotNull(sec4.combat)
        save = StoryTransitionEngine.applySectionEntry(save, sec4).updatedSave
        assertEquals(AdventureStatus.IN_PROGRESS, save.resolvedStatus())

        val sec6 = requireNotNull(prologue[6])
        val sealChoice = requireNotNull(sec6.choices.firstOrNull { it.requiredItemId == "khaz_varek_seal" })
        save = requireNotNull(StoryTransitionEngine.prepareChoice(save, sealChoice, prologue[7]))
        save = StoryTransitionEngine.applySectionEntry(save, requireNotNull(prologue[7])).updatedSave
        save = StoryTransitionEngine.applySectionEntry(save, requireNotNull(prologue[9])).updatedSave
        val endRes = StoryTransitionEngine.applySectionEntry(save, requireNotNull(prologue[10]))
        assertEquals(AdventureStatus.VICTORY, endRes.finalStatus)
        assertFalse(endRes.updatedSave.items.isEmpty())
    }

    @Test
    fun `balance simulator runs 1000 Book I games and reports calibrated 10 to 15 percent Hero Legacy suggestions`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val book = BookRepository(context).loadBook(AppLanguage.PT_BR)

        val sim = BookBalanceSimulator.simulate(book = book, runs = 1000)

        assertEquals(1000, sim.totalRuns)
        assertTrue("Expected non-zero victories in 1000 runs", sim.victories > 0)
        assertTrue("Expected avg sections explored > 5", sim.avgSectionsExplored > 5.0)
        // Production Hero Legacy thresholds calibrated to 10%-15% of winners
        assertEquals(12L, PerfectCampaignStatus.MIN_VICTORY_STAMINA)
        assertEquals(7, PerfectCampaignStatus.MIN_DISTINCT_GEAR_COUNT)
        assertEquals(6L, PerfectCampaignStatus.MIN_FOES_VANQUISHED)
        assertEquals(24, PerfectCampaignStatus.MIN_SECTIONS_EXPLORED)
        assertTrue(
            "Expected calibrated Hero Legacy rate within 10%-15% of winners, got ${sim.currentLegacyWinnersPct}%",
            sim.currentLegacyWinnersPct in 10.0..15.0,
        )

        val sug = sim.suggestedThresholds
        println("===== BALANCE_SIMULATOR_1000_REPORT =====")
        println(String.format(Locale.US, "WIN_RATE=%.1f%% (%d/%d)", sim.winRatePct, sim.victories, sim.totalRuns))
        println(String.format(Locale.US, "STAMINA_ZERO_LOSS=%.1f%% (%d)", sim.staminaZeroLossPct, sim.staminaZeroDefeats))
        println(String.format(Locale.US, "NARRATIVE_LOSS=%.1f%% (%d)", sim.narrativeLossPct, sim.narrativeDefeats))
        println(String.format(Locale.US, "AVG_SECTIONS=%.2f", sim.avgSectionsExplored))
        println(String.format(Locale.US, "AVG_FOES=%.2f", sim.avgFoesDefeated))
        println(String.format(Locale.US, "AVG_VICTORY_STAMINA=%.2f", sim.avgVictoryStamina))
        println(String.format(Locale.US, "CURRENT_LEGACY_ALL=%.2f%% (%d/1000)", sim.currentLegacyAllPct, sim.currentLegacyMetCount))
        println(String.format(Locale.US, "CURRENT_LEGACY_WINNERS=%.2f%% (%d/%d)", sim.currentLegacyWinnersPct, sim.currentLegacyMetCount, sim.victories))
        println(
            String.format(
                Locale.US,
                "SUGGESTED: stamina>=%d, lightRelic=%s, grimoire=%s, distinctGear>=%d, foes>=%d, sections>=%d => %.2f%% of winners (%.2f%% of all)",
                sug.minVictoryStamina,
                sug.requireLightRelic,
                sug.requireAncientGrimoire,
                sug.minDistinctGear,
                sug.minFoesVanquished,
                sug.minSectionsExplored,
                sug.projectedWinnersPct,
                sug.projectedAllRunsPct,
            )
        )
        println("=========================================")

        assertTrue(
            "Expected suggested calibration within or close to 10%-15% of winners, got ${sug.projectedWinnersPct}%",
            sug.projectedWinnersPct in 8.0..18.0,
        )
    }
}
