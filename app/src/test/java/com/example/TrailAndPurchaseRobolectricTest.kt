package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.i18n.AppLanguage
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.repository.BookRepository
import com.example.viewmodel.StoryTransitionEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrailAndPurchaseRobolectricTest {

    private fun freshHeroSave(gold: Long = 10L): AdventureSave = AdventureSave(
        id = "test_run",
        slotName = "Aldric · Em Andamento",
        heroName = "Aldric",
        activeSlot = true,
        status = AdventureStatus.IN_PROGRESS.name,
        currentSectionId = 1L,
        initialSkill = 10L,
        currentSkill = 10L,
        initialStamina = 20L,
        currentStamina = 20L,
        initialLuck = 10L,
        currentLuck = 10L,
        gold = gold,
        provisions = 4L,
        items = listOf("basic_sword", "health_potion"),
        equippedWeaponId = "basic_sword",
        weaponSkillBonus = 0L,
        visitedSectionIds = listOf(1L),
    )

    @Test
    fun `initial trail to tavern and buying dwarf rope for 5 gold leaves 5 gold and adds rope`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sections = BookRepository(context).loadBook(AppLanguage.PT_BR)

        // Start at Section 1 with 10 initial gold
        val sec1 = requireNotNull(sections[1])
        val afterSec1 = StoryTransitionEngine.applySectionEntry(freshHeroSave(gold = 10L), sec1).updatedSave
        assertEquals(10L, afterSec1.gold)
        assertTrue(afterSec1.items.contains("village_signet"))

        // Choose tavern from Section 1 (shuffled Fighting Fantasy ID = 90)
        val choiceToTavern = requireNotNull(sec1.choices.firstOrNull { it.label.contains("taverna", ignoreCase = true) })
        val tavernSec = requireNotNull(sections[choiceToTavern.targetSection])
        assertTrue("Tavern ID should not be sequential near 1", abs(tavernSec.id - 1) > 8)
        val prepTavern = requireNotNull(StoryTransitionEngine.prepareChoice(afterSec1, choiceToTavern, tavernSec))
        val afterTavern = StoryTransitionEngine.applySectionEntry(prepTavern, tavernSec).updatedSave
        assertEquals(tavernSec.id, afterTavern.sectionIdInt)
        assertEquals(10L, afterTavern.gold)

        // Buy the Rope & Grapple for 5 Gold (shuffled Fighting Fantasy ID = 57)
        val buyRopeChoice = requireNotNull(tavernSec.choices.firstOrNull { it.requiredGold == 5 })
        val ropeSec = requireNotNull(sections[buyRopeChoice.targetSection])
        val prepRope = requireNotNull(StoryTransitionEngine.prepareChoice(afterTavern, buyRopeChoice, ropeSec))
        val entryRope = StoryTransitionEngine.applySectionEntry(prepRope, ropeSec)
        val afterRope = entryRope.updatedSave

        assertEquals(ropeSec.id, afterRope.sectionIdInt)
        assertEquals(5L, afterRope.gold)
        assertTrue(afterRope.items.contains("rope_and_grapple"))
        assertEquals(listOf(1L, tavernSec.id.toLong(), ropeSec.id.toLong()), afterRope.visitedSectionIds)
        assertEquals(-5, entryRope.appliedEffects?.goldDelta)
    }

    @Test
    fun `initial trail to tavern and buying dwarven lantern for 6 gold leaves 4 gold`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sections = BookRepository(context).loadBook(AppLanguage.PT_BR)

        val sec1 = requireNotNull(sections[1])
        val afterSec1 = StoryTransitionEngine.applySectionEntry(freshHeroSave(gold = 10L), sec1).updatedSave

        val choiceToTavern = sec1.choices.first { it.label.contains("taverna", ignoreCase = true) }
        val tavernSec = requireNotNull(sections[choiceToTavern.targetSection])
        val afterTavern = StoryTransitionEngine.applySectionEntry(
            requireNotNull(StoryTransitionEngine.prepareChoice(afterSec1, choiceToTavern, tavernSec)),
            tavernSec,
        ).updatedSave

        val buyLanternChoice = tavernSec.choices.first { it.requiredGold == 6 }
        val lanternSec = requireNotNull(sections[buyLanternChoice.targetSection])
        val prepLantern = requireNotNull(StoryTransitionEngine.prepareChoice(afterTavern, buyLanternChoice, lanternSec))
        val afterLantern = StoryTransitionEngine.applySectionEntry(prepLantern, lanternSec).updatedSave

        assertEquals(4L, afterLantern.gold)
        assertTrue(afterLantern.items.contains("dwarven_lantern"))
    }

    @Test
    fun `insufficient gold blocks buying dwarf rope`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sections = BookRepository(context).loadBook(AppLanguage.PT_BR)

        val sec1 = requireNotNull(sections[1])
        val choiceToTavern = sec1.choices.first { it.label.contains("taverna", ignoreCase = true) }
        val tavernSec = requireNotNull(sections[choiceToTavern.targetSection])
        val buyRopeChoice = tavernSec.choices.first { it.requiredGold == 5 }
        val ropeSec = requireNotNull(sections[buyRopeChoice.targetSection])

        val poorHero = freshHeroSave(gold = 4L).copy(currentSectionId = tavernSec.id.toLong())
        val blocked = StoryTransitionEngine.prepareChoice(poorHero, buyRopeChoice, ropeSec)
        assertNull(blocked)
    }

    @Test
    fun `all 400 sections across all 3 languages have unique prose, non-sequential jumps, full reachability, and single gold deduction`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = BookRepository(context)

        for (lang in AppLanguage.entries) {
            val sections = repo.loadBook(lang)
            assertEquals("Expected 400 sections for $lang", 400, sections.size)

            // 1. Every single section has unique narrative prose (no repetitive filler)
            val uniqueNarratives = sections.values.map { it.narrative }.toSet()
            assertEquals("Expected 400 unique narratives in $lang", 400, uniqueNarratives.size)

            // 2. Non-sequential Fighting Fantasy jumps (no target within +-8 of source)
            for (section in sections.values) {
                val targets = buildList {
                    section.choices.forEach { add(it.targetSection) }
                    section.combat?.let { c ->
                        add(c.winNextSection)
                        if (c.fleeNextSection > 0) add(c.fleeNextSection)
                    }
                    section.luckTest?.let { lt ->
                        add(lt.luckySection)
                        add(lt.unluckySection)
                    }
                }
                for (t in targets) {
                    assertTrue(
                        "Sequential jump ${section.id} -> $t found in $lang",
                        abs(t - section.id) > 8,
                    )
                }
            }

            // 3. Full reachability from §1 to all 400 sections including Victory §400
            val visited = mutableSetOf(1)
            val queue = ArrayDeque<Int>().apply { add(1) }
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                val s = requireNotNull(sections[cur])
                val nxts = buildList {
                    s.choices.forEach { add(it.targetSection) }
                    s.combat?.let { c ->
                        add(c.winNextSection)
                        if (c.fleeNextSection > 0) add(c.fleeNextSection)
                    }
                    s.luckTest?.let { lt ->
                        add(lt.luckySection)
                        add(lt.unluckySection)
                    }
                }
                for (n in nxts) {
                    if (visited.add(n)) queue.addLast(n)
                }
            }
            assertEquals("All 400 sections must be reachable in $lang", 400, visited.size)
            assertTrue("Victory section 400 must be reachable in $lang", 400 in visited)

            // 4. Every gold-spending choice deducts exact cost once
            for (section in sections.values) {
                for (choice in section.choices) {
                    if (choice.requiredGold > 0) {
                        val target = requireNotNull(sections[choice.targetSection])
                        val startGold = 20L
                        val save = freshHeroSave(gold = startGold).copy(
                            currentSectionId = section.id.toLong(),
                            items = if (choice.requiredItemId != null) {
                                listOf("basic_sword", choice.requiredItemId)
                            } else {
                                listOf("basic_sword")
                            },
                        )
                        val prep = StoryTransitionEngine.prepareChoice(save, choice, target)
                        assertNotNull("Choice ${section.id}->${choice.targetSection} should succeed in $lang", prep)
                        val after = StoryTransitionEngine.applySectionEntry(prep!!, target).updatedSave
                        val expectedGold = startGold - choice.requiredGold.toLong()
                        assertEquals(
                            "Expected single gold deduction on ${section.id}->${choice.targetSection} ($lang)",
                            expectedGold,
                            after.gold,
                        )
                    }
                }
            }
        }
    }
}
