package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.ItemCatalog
import com.example.data.i18n.ItemCategory
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.repository.BookRepository
import com.example.viewmodel.CombatRoundPhase
import com.example.viewmodel.CombatUiState
import com.example.viewmodel.RoundOutcome
import com.example.viewmodel.StoryTransitionEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ElevenRunsSimulationRobolectricTest {

    private data class RunSummary(
        val runNumber: Int,
        val seed: Int,
        val style: String,
        val initialSkill: Int,
        val initialStamina: Int,
        val initialLuck: Int,
        val finalStatus: AdventureStatus,
        val finalSectionId: Int,
        val finalAct: Int,
        val sectionsVisited: Int,
        val combatsFought: Int,
        val combatRounds: Int,
        val ties: Int,
        val combatLuckRolls: Int,
        val storyLuckTests: Int,
        val luckSuccesses: Int,
        val provisionsUsed: Int,
        val potionsUsed: Int,
        val finalGold: Long,
        val finalWeaponBonus: Long,
    )

    @Test
    fun `execute 11 exhaustive simulated playthroughs verifying RNG, combat, luck, gold, and consumables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sections = BookRepository(context).loadBook(AppLanguage.PT_BR)
        assertEquals(400, sections.size)

        val dieHistogram = IntArray(7) // indices 1..6
        var totalDiceRolled = 0
        var totalCombatRounds = 0
        var totalCombats = 0
        var totalCombatLuckChecks = 0
        var totalStoryLuckTests = 0
        var totalPotionsUsed = 0
        var totalProvisionsUsed = 0
        var totalPurchases = 0

        fun recordDie(v: Int) {
            assertTrue("Die face $v out of 1..6 range!", v in 1..6)
            dieHistogram[v]++
            totalDiceRolled++
        }

        val playStyles = listOf(
            "Comprador de Corda + Cauteloso",
            "Comprador de Lanterna + Explorador",
            "Agressivo com Sorte em Combate",
            "Conservador (Sem Sorte em Combate)",
            "Caçador de Atalhos e Relíquias",
            "Rota da Herborista + Equilibrado",
            "Assalto Direto pela Estrada",
            "Aventureiro Destemido (Risco Alto)",
            "Estrategista de Poções e Provisões",
            "Explorador das Minas Anãs",
            "Veterano Completo (Busca do Cume)",
        )

        val summaries = mutableListOf<RunSummary>()

        for (runIdx in 0 until 11) {
            val seed = 202611 + runIdx * 97
            val rng = Random(seed)
            val style = playStyles[runIdx]

            // 1. Character Creation RNG Verification
            val rolled = StoryTransitionEngine.rollInitialAttributes(rng)
            recordDie(rolled.skillDie)
            recordDie(rolled.staminaDice.first)
            recordDie(rolled.staminaDice.second)
            recordDie(rolled.luckDie)

            assertEquals(rolled.skillDie + 6, rolled.skill)
            assertEquals(rolled.staminaDice.first + rolled.staminaDice.second + 12, rolled.stamina)
            assertEquals(rolled.luckDie + 6, rolled.luck)
            assertTrue(rolled.skill in 7..12)
            assertTrue(rolled.stamina in 14..24)
            assertTrue(rolled.luck in 7..12)

            var save = AdventureSave(
                id = "sim_run_${runIdx + 1}",
                slotName = "Sim #${runIdx + 1}",
                heroName = "Herói #${runIdx + 1}",
                activeSlot = true,
                status = AdventureStatus.IN_PROGRESS.name,
                currentSectionId = 1L,
                initialSkill = rolled.skill.toLong(),
                currentSkill = rolled.skill.toLong(),
                initialStamina = rolled.stamina.toLong(),
                currentStamina = rolled.stamina.toLong(),
                initialLuck = rolled.luck.toLong(),
                currentLuck = rolled.luck.toLong(),
                gold = 10L,
                provisions = 4L,
                items = listOf("basic_sword", "health_potion"),
                equippedWeaponId = "basic_sword",
                weaponSkillBonus = 0L,
                visitedSectionIds = listOf(1L),
            )

            // Enter §1
            val startEntry = StoryTransitionEngine.applySectionEntry(save, requireNotNull(sections[1]))
            save = startEntry.updatedSave
            assertEquals(10L, save.gold)
            assertTrue(save.items.contains("village_signet"))

            var combatsFought = 0
            var combatRounds = 0
            var ties = 0
            var combatLuckRolls = 0
            var storyLuckTests = 0
            var luckSuccesses = 0
            var provisionsUsed = 0
            var potionsUsed = 0
            var steps = 0

            while (save.resolvedStatus() == AdventureStatus.IN_PROGRESS && steps < 220) {
                steps++
                val sec = requireNotNull(sections[save.sectionIdInt])

                // Out-of-combat smart healing using real engine rules
                val hasActiveCombat = sec.combat != null && !save.defeatedCombatSectionIds.contains(sec.id.toLong())
                if (!hasActiveCombat) {
                    // Use Health Potion if critically wounded (<= 45% stamina)
                    val healthPotionId = save.items.firstOrNull { ItemCatalog.get(it).category == ItemCategory.HEALTH_POTION }
                    if (healthPotionId != null && save.currentStamina <= save.initialStamina / 2L) {
                        val beforeCount = save.items.size
                        val healed = requireNotNull(StoryTransitionEngine.applyDrinkPotion(save, healthPotionId))
                        assertEquals(save.initialStamina, healed.currentStamina)
                        assertEquals(beforeCount - 1, healed.items.size)
                        save = healed
                        potionsUsed++
                        totalPotionsUsed++
                    }
                    // Use Luck Potion if luck dropped <= 4
                    val luckPotionId = save.items.firstOrNull { ItemCatalog.get(it).category == ItemCategory.LUCK_POTION }
                    if (luckPotionId != null && save.currentLuck <= 4L) {
                        val expectedInitLuck = (save.initialLuck + 1L).coerceAtMost(20L)
                        val refreshed = requireNotNull(StoryTransitionEngine.applyDrinkPotion(save, luckPotionId))
                        assertEquals(expectedInitLuck, refreshed.initialLuck)
                        assertEquals(expectedInitLuck, refreshed.currentLuck)
                        save = refreshed
                        potionsUsed++
                        totalPotionsUsed++
                    }
                    // Eat provision if missing >= 4 stamina
                    if (save.provisions > 0L && save.currentStamina <= save.initialStamina - 4L) {
                        val beforeStam = save.currentStamina
                        val beforeProv = save.provisions
                        val fed = requireNotNull(StoryTransitionEngine.applyEatProvision(save, inActiveCombat = false))
                        assertEquals(beforeProv - 1L, fed.provisions)
                        assertEquals((beforeStam + 4L).coerceAtMost(save.initialStamina), fed.currentStamina)
                        save = fed
                        provisionsUsed++
                        totalProvisionsUsed++
                    }
                }

                // A. Resolve Combat if present and not yet defeated
                if (hasActiveCombat) {
                    val spec = requireNotNull(sec.combat)
                    combatsFought++
                    totalCombats++
                    var combat = CombatUiState(
                        sectionId = sec.id,
                        enemyIndex = 0,
                        enemyCurrentStamina = spec.enemies.first().stamina,
                        enemyMaxStamina = spec.enemies.first().stamina,
                        roundNumber = 0,
                        phase = CombatRoundPhase.READY,
                    )

                    var safetyRounds = 0
                    while (combat.phase == CombatRoundPhase.READY && safetyRounds < 80) {
                        safetyRounds++
                        val enemy = spec.enemies[combat.enemyIndex]
                        val res = StoryTransitionEngine.resolveCombatRound(
                            heroEffectiveSkill = save.effectiveCombatSkill,
                            enemySkill = enemy.skill,
                            random = rng,
                        )
                        recordDie(res.heroDice.first)
                        recordDie(res.heroDice.second)
                        recordDie(res.enemyDice.first)
                        recordDie(res.enemyDice.second)
                        combatRounds++
                        totalCombatRounds++

                        // Assert exact Combat Score math: 2d6 + SKILL
                        val expectedHeroTotal = res.heroDice.first + res.heroDice.second + save.effectiveCombatSkill
                        val expectedEnemyTotal = res.enemyDice.first + res.enemyDice.second + enemy.skill
                        assertEquals(expectedHeroTotal, res.heroAttackTotal)
                        assertEquals(expectedEnemyTotal, res.enemyAttackTotal)

                        if (res.outcome == RoundOutcome.TIE) {
                            assertEquals(expectedHeroTotal, expectedEnemyTotal)
                            ties++
                            combat = combat.copy(roundNumber = combat.roundNumber + 1, roundOutcome = RoundOutcome.TIE)
                            continue
                        }

                        combat = combat.copy(
                            roundNumber = combat.roundNumber + 1,
                            heroDice = res.heroDice,
                            enemyDice = res.enemyDice,
                            heroAttackTotal = res.heroAttackTotal,
                            enemyAttackTotal = res.enemyAttackTotal,
                            roundOutcome = res.outcome,
                            phase = CombatRoundPhase.AWAITING_LUCK_DECISION,
                        )

                        // Decide whether to Test Your Luck based on run style
                        val wantsLuck = when (runIdx % 4) {
                            2 -> save.currentLuck >= 5L // Aggressive luck user
                            3 -> false                   // Never uses combat luck
                            else -> save.currentLuck >= 7L && (res.outcome == RoundOutcome.ENEMY_HIT || combat.enemyCurrentStamina in 3..4)
                        }

                        val luckBefore = save.currentLuck
                        val heroStamBefore = save.currentStamina
                        val enemyStamBefore = combat.enemyCurrentStamina
                        val enemiesDefeatedBefore = save.enemiesDefeatedCount

                        val dmgRes = StoryTransitionEngine.applyCombatDamage(
                            save = save,
                            combat = combat,
                            spec = spec,
                            useLuck = wantsLuck,
                            random = rng,
                        )

                        if (dmgRes.usedLuck) {
                            val ld = requireNotNull(dmgRes.luckDice)
                            recordDie(ld.first)
                            recordDie(ld.second)
                            combatLuckRolls++
                            totalCombatLuckChecks++

                            val expectedLucky = (ld.first + ld.second) <= luckBefore.toInt()
                            assertEquals("Combat luck roll check mismatch!", expectedLucky, dmgRes.luckSucceeded)
                            if (expectedLucky) luckSuccesses++
                            assertEquals("Luck must decrease by 1!", (luckBefore - 1L).coerceAtLeast(0L), dmgRes.updatedSave.currentLuck)

                            val expectedDmg = if (res.outcome == RoundOutcome.HERO_HIT) {
                                if (expectedLucky) 4 else 1
                            } else {
                                if (expectedLucky) 1 else 3
                            }
                            assertEquals("Luck-modified damage mismatch!", expectedDmg, dmgRes.damageApplied)
                        } else {
                            assertEquals("Normal hit damage must be 2!", 2, dmgRes.damageApplied)
                            assertEquals("Luck must not change without luck test!", luckBefore, dmgRes.updatedSave.currentLuck)
                        }

                        if (res.outcome == RoundOutcome.HERO_HIT) {
                            if (enemyStamBefore - dmgRes.damageApplied <= 0) {
                                assertEquals(enemiesDefeatedBefore + 1L, dmgRes.updatedSave.enemiesDefeatedCount)
                            } else {
                                assertEquals(enemyStamBefore - dmgRes.damageApplied, dmgRes.updatedCombat.enemyCurrentStamina)
                            }
                        } else {
                            val expectedHeroStam = (heroStamBefore - dmgRes.damageApplied).coerceAtLeast(0L)
                            assertEquals(expectedHeroStam, dmgRes.updatedSave.currentStamina)
                        }

                        save = dmgRes.updatedSave
                        combat = dmgRes.updatedCombat

                        // Drink health potion mid-combat if allowed and critically low while still alive
                        if (combat.phase == CombatRoundPhase.READY && save.currentStamina in 1L..5L) {
                            val hp = save.items.firstOrNull { ItemCatalog.get(it).category == ItemCategory.HEALTH_POTION }
                            if (hp != null) {
                                val healed = requireNotNull(StoryTransitionEngine.applyDrinkPotion(save, hp))
                                assertEquals(save.initialStamina, healed.currentStamina)
                                save = healed
                                potionsUsed++
                                totalPotionsUsed++
                            }
                        }
                    }

                    if (combat.phase == CombatRoundPhase.VICTORY) {
                        assertTrue(save.defeatedCombatSectionIds.contains(sec.id.toLong()))
                        val nextSec = requireNotNull(sections[spec.winNextSection])
                        save = StoryTransitionEngine.applySectionEntry(save, nextSec).updatedSave
                        continue
                    } else {
                        assertEquals(AdventureStatus.DEFEATED, save.resolvedStatus())
                        break
                    }
                }

                // B. Resolve Standalone Story Luck Test if present and unresolved
                val hasActiveLuck = sec.luckTest != null && !save.resolvedLuckSectionIds.contains(sec.id.toLong())
                if (hasActiveLuck) {
                    val ltSpec = requireNotNull(sec.luckTest)
                    val luckBefore = save.currentLuck
                    val ltRes = StoryTransitionEngine.resolveStoryLuckTest(save, sec.id, rng)
                    recordDie(ltRes.dice.first)
                    recordDie(ltRes.dice.second)
                    storyLuckTests++
                    totalStoryLuckTests++

                    val expectedSuccess = (ltRes.dice.first + ltRes.dice.second) <= luckBefore.toInt()
                    assertEquals("Story luck test check mismatch!", expectedSuccess, ltRes.succeeded)
                    if (expectedSuccess) luckSuccesses++
                    assertEquals("Story luck must decrease by 1!", (luckBefore - 1L).coerceAtLeast(0L), ltRes.updatedSave.currentLuck)

                    save = ltRes.updatedSave
                    val targetId = if (ltRes.succeeded) ltSpec.luckySection else ltSpec.unluckySection
                    val nextSec = requireNotNull(sections[targetId])
                    save = StoryTransitionEngine.applySectionEntry(save, nextSec).updatedSave
                    continue
                }

                // C. Select Choice (preferring item/gold unlocked routes and avoiding already-visited loops)
                val availableChoices = sec.choices.filter { c ->
                    (c.requiredItemId == null || save.items.contains(c.requiredItemId)) &&
                        (c.requiredGold <= 0 || save.gold >= c.requiredGold)
                }
                assertTrue("No available choices at section ${sec.id} while IN_PROGRESS!", availableChoices.isNotEmpty())

                val chosen = when {
                    // Run 0 & 5 prefer tavern -> rope; Run 1 & 9 prefer tavern -> lantern; Run 7 tries risky temptations!
                    sec.id == 1 && runIdx in listOf(0, 1, 5, 9, 10) ->
                        availableChoices.firstOrNull { it.label.contains("taverna", ignoreCase = true) } ?: availableChoices.first()
                    sec.choices.any { it.requiredGold == 5 } && runIdx in listOf(0, 5, 10) && save.gold >= 5 ->
                        availableChoices.first { it.requiredGold == 5 }
                    sec.choices.any { it.requiredGold == 6 } && runIdx in listOf(1, 9) && save.gold >= 6 ->
                        availableChoices.first { it.requiredGold == 6 }
                    // Prefer unlocked special item choices (e.g., keys, lantern, rope, map, grimoire)
                    availableChoices.any { it.requiredItemId != null } && runIdx != 7 ->
                        availableChoices.first { it.requiredItemId != null }
                    // Run 7 deliberately takes risky/unexplored branches
                    else -> {
                        val unvisited = availableChoices.filter { !save.visitedSectionIds.contains(it.targetSection.toLong()) }
                        val pool = if (unvisited.isNotEmpty()) unvisited else availableChoices
                        // For non-reckless runs, avoid obvious instant-death choices on most runs to test deep Acts 3-5
                        val safePool = if (runIdx !in listOf(3, 7)) {
                            pool.filter { sections[it.targetSection]?.endingType?.name != "DEATH" }.ifEmpty { pool }
                        } else {
                            pool
                        }
                        safePool[rng.nextInt(safePool.size)]
                    }
                }

                val targetSec = requireNotNull(sections[chosen.targetSection])
                val goldBefore = save.gold
                val prep = requireNotNull(StoryTransitionEngine.prepareChoice(save, chosen, targetSec))
                val entry = StoryTransitionEngine.applySectionEntry(prep, targetSec)
                save = entry.updatedSave

                // Verify gold purchase math whenever requiredGold > 0
                if (chosen.requiredGold > 0) {
                    totalPurchases++
                    assertEquals(
                        "Gold purchase on §${sec.id}->§${targetSec.id} must deduct exactly ${chosen.requiredGold}!",
                        goldBefore - chosen.requiredGold.toLong(),
                        save.gold,
                    )
                }
            }

            val finalSec = requireNotNull(sections[save.sectionIdInt])
            assertTrue(
                "Run #${runIdx + 1} did not reach a terminal VICTORY or DEFEATED state (stopped at §${save.sectionIdInt}, steps=$steps)",
                save.resolvedStatus() == AdventureStatus.VICTORY || save.resolvedStatus() == AdventureStatus.DEFEATED,
            )

            summaries.add(
                RunSummary(
                    runNumber = runIdx + 1,
                    seed = seed,
                    style = style,
                    initialSkill = rolled.skill,
                    initialStamina = rolled.stamina,
                    initialLuck = rolled.luck,
                    finalStatus = save.resolvedStatus(),
                    finalSectionId = save.sectionIdInt,
                    finalAct = finalSec.act,
                    sectionsVisited = save.visitedSectionIds.size,
                    combatsFought = combatsFought,
                    combatRounds = combatRounds,
                    ties = ties,
                    combatLuckRolls = combatLuckRolls,
                    storyLuckTests = storyLuckTests,
                    luckSuccesses = luckSuccesses,
                    provisionsUsed = provisionsUsed,
                    potionsUsed = potionsUsed,
                    finalGold = save.gold,
                    finalWeaponBonus = save.weaponSkillBonus,
                )
            )
        }

        // Statistical RNG sanity verification across all 11 runs
        val weightedSum = (1..6).sumOf { face -> face * dieHistogram[face] }
        val meanDie = weightedSum.toDouble() / totalDiceRolled.toDouble()
        assertTrue("Expected at least 300 total dice rolled across 11 runs, got $totalDiceRolled", totalDiceRolled >= 300)
        for (face in 1..6) {
            assertTrue("Die face $face never appeared!", dieHistogram[face] > 0)
        }
        assertTrue("Die mean $meanDie is outside fair 1d6 bounds [3.0, 4.0]!", meanDie in 3.0..4.0)

        val victories = summaries.count { it.finalStatus == AdventureStatus.VICTORY }
        val defeats = summaries.count { it.finalStatus == AdventureStatus.DEFEATED }
        assertEquals(11, victories + defeats)

        val report = buildString {
            appendLine("=== RELATORIO EXAUSTIVO DE 11 PARTIDAS SIMULADAS ===")
            appendLine("Vitorias (§400): $victories | Derrotas: $defeats (Total: 11)")
            appendLine("Total de dados d6 rolados: $totalDiceRolled | Media d6: ${"%.3f".format(meanDie)} (teorica: 3.500)")
            appendLine(
                "Histograma d6: " + (1..6).joinToString(" | ") { f ->
                    "$f=${dieHistogram[f]} (${"%.1f".format(100.0 * dieHistogram[f] / totalDiceRolled)}%)"
                }
            )
            appendLine("Combates: $totalCombats | Rodadas de combate: $totalCombatRounds | Testes de Sorte em combate: $totalCombatLuckChecks | Testes de Sorte na historia: $totalStoryLuckTests")
            appendLine("Compras verificadas: $totalPurchases | Pocoes usadas: $totalPotionsUsed | Provisoes usadas: $totalProvisionsUsed")
            appendLine("--- DETALHE POR PARTIDA ---")
            for (s in summaries) {
                appendLine(
                    "Run #%02d [%s] | HAB=%d ENE=%d SOR=%d | %s na §%d (Ato %d) | Secoes=%d | Combates=%d (%d rodadas, %d empates) | Sorte=%d/%d | Ouro=%d | Arma=+%d | %s"
                        .format(
                            s.runNumber,
                            s.finalStatus.name,
                            s.initialSkill,
                            s.initialStamina,
                            s.initialLuck,
                            s.finalStatus.name,
                            s.finalSectionId,
                            s.finalAct,
                            s.sectionsVisited,
                            s.combatsFought,
                            s.combatRounds,
                            s.ties,
                            s.luckSuccesses,
                            s.combatLuckRolls + s.storyLuckTests,
                            s.finalGold,
                            s.finalWeaponBonus,
                            s.style,
                        )
                )
            }
        }
        println(report)
    }
}
