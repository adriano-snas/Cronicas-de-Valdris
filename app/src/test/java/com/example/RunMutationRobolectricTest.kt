package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.i18n.AppLanguage
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.CombatSpec
import com.example.data.model.EnemySpec
import com.example.data.model.StoryChoice
import com.example.data.model.StorySection
import com.example.data.repository.BookRepository
import com.example.ui.components.PerfectCampaignStatus
import com.example.viewmodel.RunMutationEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RunMutationRobolectricTest {

    @Test
    fun `section numbering is a strict bijection over 1 to 400 with anchored endpoints`() {
        val save = AdventureSave(id = "campaign_run_alpha")
        val profile = RunMutationEngine.forSave(save)

        assertEquals(1, profile.displayNumber(1))
        assertEquals(400, profile.displayNumber(400))

        val mappedInterior = (2..399).map { profile.displayNumber(it) }
        assertEquals(398, mappedInterior.toSet().size)
        assertTrue(mappedInterior.all { it in 2..399 })
        // Virtually impossible for Fisher-Yates to be identity across 398 elements
        assertTrue(mappedInterior.zip(2..399).count { (a, b) -> a != b } > 350)
    }

    @Test
    fun `different runs mutate trails and choice orders so copied routes diverge`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val book = BookRepository(context).loadBook(AppLanguage.PT_BR)
        assertEquals(400, book.size)

        val runA = RunMutationEngine.forSave(AdventureSave(id = "save_player_one"))
        val runB = RunMutationEngine.forSave(AdventureSave(id = "save_player_two"))

        assertNotEquals(runA.seed, runB.seed)

        // Compare mapped section numbers across interior sections
        val differentDisplayNumbers = (2..399).count { runA.displayNumber(it) != runB.displayNumber(it) }
        assertTrue("Expected nearly all section numbers to differ between runs", differentDisplayNumbers > 350)

        // Compare shuffled choice ordering across multi-choice sections
        val multiChoiceSections = book.values.filter { it.choices.size >= 2 }
        assertTrue(multiChoiceSections.size > 50)
        val differingChoiceOrders = multiChoiceSections.count { raw ->
            val aOrder = runA.mutateSection(raw).choices.map { it.targetSection }
            val bOrder = runB.mutateSection(raw).choices.map { it.targetSection }
            aOrder != bOrder
        }
        assertTrue(
            "Expected substantial choice-order divergence between campaigns ($differingChoiceOrders / ${multiChoiceSections.size})",
            differingChoiceOrders > multiChoiceSections.size / 3,
        )
    }

    @Test
    fun `same save id is completely deterministic across reloads`() {
        val save = AdventureSave(id = "persistent_cloud_slot_42")
        val first = RunMutationEngine.forSave(save)
        val second = RunMutationEngine.forSave(save)

        assertEquals(first.seed, second.seed)
        for (id in 1..400) {
            assertEquals(first.displayNumber(id), second.displayNumber(id))
        }

        val sample = StorySection(
            id = 57,
            act = 2,
            location = "Howling Crags",
            title = "Forked Ledge",
            narrative = "Three paths wind upward.",
            choices = listOf(
                StoryChoice("Path A", 88),
                StoryChoice("Path B", 104),
                StoryChoice("Path C", 129),
            ),
            combat = CombatSpec(
                enemies = listOf(EnemySpec("Mountain Bandit", "Scout", skill = 8, stamina = 8)),
                winNextSection = 88,
            ),
        )
        assertEquals(first.mutateSection(sample), second.mutateSection(sample))
    }

    @Test
    fun `non-boss encounters vary safely while major bosses keep canonical stats`() {
        val bossSection = StorySection(
            id = 395,
            act = 5,
            location = "Obsidian Spire",
            title = "Lord of Shadows",
            narrative = "Malakor raises his staff.",
            combat = CombatSpec(
                enemies = listOf(
                    EnemySpec("Sorcerer Malakor", "Shadow Lord", skill = 11, stamina = 18),
                    EnemySpec("Bone General", "Undead Commander", skill = 10, stamina = 14),
                    EnemySpec("Bridge Troll", "Crag Guardian", skill = 9, stamina = 12),
                ),
                winNextSection = 400,
            ),
        )
        val regularSection = StorySection(
            id = 44,
            act = 1,
            location = "Misty Trail",
            title = "Ambush",
            narrative = "A goblin leaps out.",
            combat = CombatSpec(
                enemies = listOf(EnemySpec("Goblin Stalker", "Raider", skill = 7, stamina = 7)),
                winNextSection = 45,
            ),
        )

        val observedRegularStats = mutableSetOf<Pair<Int, Int>>()
        for (runIdx in 1..25) {
            val profile = RunMutationEngine.forSave(AdventureSave(id = "variance_run_$runIdx"))

            val mutatedBosses = profile.mutateSection(bossSection).combat!!.enemies
            assertEquals(11, mutatedBosses[0].skill)
            assertEquals(18, mutatedBosses[0].stamina)
            assertEquals(10, mutatedBosses[1].skill)
            assertEquals(14, mutatedBosses[1].stamina)
            assertEquals(9, mutatedBosses[2].skill)
            assertEquals(12, mutatedBosses[2].stamina)

            val mutatedRegular = profile.mutateSection(regularSection).combat!!.enemies.first()
            assertTrue(mutatedRegular.skill in 6..8)
            assertTrue(mutatedRegular.stamina in 5..9)
            observedRegularStats += mutatedRegular.skill to mutatedRegular.stamina
        }
        assertTrue("Expected non-boss enemy stats to vary across runs", observedRegularStats.size >= 4)
    }

    @Test
    fun `hero legacy requires genuine single-run mastery and rejects rushed victories`() {
        // Rushed blind-click victory: low stamina, few relics, few foes/sections
        val rushedVictory = AdventureSave(
            id = "rushed_1",
            status = AdventureStatus.VICTORY.name,
            currentSectionId = 400L,
            currentStamina = 4L,
            items = listOf("basic_sword", "amulet_of_dawn", "ancient_grimoire"),
            enemiesDefeatedCount = 4L,
            visitedSectionIds = (1L..10L).toList(),
        )
        val rushedEval = PerfectCampaignStatus.evaluate(profile = null, saves = listOf(rushedVictory))
        assertFalse(rushedEval.beatBookOneWithVitality)
        assertFalse(rushedEval.gatheredRelics)
        assertFalse(rushedEval.masteredBattleAndTrail)
        assertFalse(rushedEval.isPerfectEarned)

        // Genuine mastery run: high vitality (12+), Light Relic + Grimoire + 7+ distinct gear, 6+ foes, 24+ sections
        val masteryVictory = AdventureSave(
            id = "mastery_1",
            status = AdventureStatus.VICTORY.name,
            currentSectionId = 400L,
            currentStamina = 12L,
            items = listOf(
                "sunforged_blade",
                "amulet_of_dawn",
                "ancient_grimoire",
                "dwarven_lantern",
                "sentinel_shield",
                "village_signet",
                "silver_moon_amulet",
            ),
            enemiesDefeatedCount = 7L,
            visitedSectionIds = (1L..25L).toList(),
        )
        val masteryEval = PerfectCampaignStatus.evaluate(profile = null, saves = listOf(masteryVictory))
        assertTrue(masteryEval.beatBookOneWithVitality)
        assertTrue(masteryEval.gatheredRelics)
        assertTrue(masteryEval.masteredBattleAndTrail)
        assertTrue(masteryEval.isPerfectEarned)
        assertEquals(3, masteryEval.completedCount)
    }
}
