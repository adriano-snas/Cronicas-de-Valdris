package com.example.viewmodel

import com.example.data.i18n.ItemCatalog
import com.example.data.i18n.ItemCategory
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.StorySection
import com.example.ui.components.PerfectCampaignStatus
import kotlin.math.abs
import kotlin.random.Random

data class SuggestedLegacyThresholds(
    val minVictoryStamina: Int,
    val minDistinctGear: Int,
    val requireLightRelic: Boolean,
    val requireAncientGrimoire: Boolean,
    val minFoesVanquished: Int,
    val minSectionsExplored: Int,
    val projectedWinnersPct: Double,
    val projectedAllRunsPct: Double,
)

data class BalanceSimulationResult(
    val totalRuns: Int,
    val victories: Int,
    val staminaZeroDefeats: Int,
    val narrativeDefeats: Int,
    val avgSectionsExplored: Double,
    val avgFoesDefeated: Double,
    val avgVictoryStamina: Double,
    val currentLegacyMetCount: Int,
    val currentLegacyAllPct: Double,
    val currentLegacyWinnersPct: Double,
    val suggestedThresholds: SuggestedLegacyThresholds,
) {
    val winRatePct: Double get() = if (totalRuns > 0) victories * 100.0 / totalRuns else 0.0
    val staminaZeroLossPct: Double get() = if (totalRuns > 0) staminaZeroDefeats * 100.0 / totalRuns else 0.0
    val narrativeLossPct: Double get() = if (totalRuns > 0) narrativeDefeats * 100.0 / totalRuns else 0.0
}

/**
 * Internal Monte Carlo Balance Simulator for Book I (1,000 automated runs).
 * Uses the exact production [StoryTransitionEngine] + [RunMutationEngine] without
 * altering live game balance or production [PerfectCampaignStatus] thresholds.
 */
object BookBalanceSimulator {

    private data class VictorySample(
        val finalStamina: Int,
        val hasLightRelic: Boolean,
        val hasAncientGrimoire: Boolean,
        val distinctGearCount: Int,
        val foesDefeated: Int,
        val sectionsExplored: Int,
    )

    fun simulate(
        book: Map<Int, StorySection>,
        runs: Int = 1000,
        baseSeed: Long = 20260401L,
    ): BalanceSimulationResult {
        if (book.isEmpty() || runs <= 0) {
            return BalanceSimulationResult(
                totalRuns = 0,
                victories = 0,
                staminaZeroDefeats = 0,
                narrativeDefeats = 0,
                avgSectionsExplored = 0.0,
                avgFoesDefeated = 0.0,
                avgVictoryStamina = 0.0,
                currentLegacyMetCount = 0,
                currentLegacyAllPct = 0.0,
                currentLegacyWinnersPct = 0.0,
                suggestedThresholds = SuggestedLegacyThresholds(
                    minVictoryStamina = PerfectCampaignStatus.MIN_VICTORY_STAMINA.toInt(),
                    minDistinctGear = PerfectCampaignStatus.MIN_DISTINCT_GEAR_COUNT,
                    requireLightRelic = true,
                    requireAncientGrimoire = true,
                    minFoesVanquished = PerfectCampaignStatus.MIN_FOES_VANQUISHED.toInt(),
                    minSectionsExplored = PerfectCampaignStatus.MIN_SECTIONS_EXPLORED,
                    projectedWinnersPct = 0.0,
                    projectedAllRunsPct = 0.0,
                ),
            )
        }

        var victories = 0
        var staminaZeroDefeats = 0
        var narrativeDefeats = 0
        var totalSectionsExplored = 0L
        var totalFoesDefeated = 0L
        var totalVictoryStamina = 0L
        var currentLegacyMet = 0
        val victorySamples = ArrayList<VictorySample>(runs / 2)

        for (i in 0 until runs) {
            val runSeed = baseSeed + i * 7919L
            val rng = Random(runSeed)
            val mutation = RunMutationEngine.forSeed(runSeed)
            val finalSave = runSingleGame(book, mutation, rng)

            val distinctSections = finalSave.visitedSectionIds.distinct().size
            totalSectionsExplored += distinctSections
            totalFoesDefeated += finalSave.enemiesDefeatedCount

            when (finalSave.resolvedStatus()) {
                AdventureStatus.VICTORY -> {
                    victories++
                    totalVictoryStamina += finalSave.currentStamina

                    val legacy = PerfectCampaignStatus.evaluate(null, listOf(finalSave))
                    if (legacy.isPerfectEarned) {
                        currentLegacyMet++
                    }

                    val hasLight = finalSave.items.contains("amulet_of_dawn") ||
                        finalSave.items.contains("starlight_prism")
                    val hasGrimoire = finalSave.items.contains("ancient_grimoire")
                    val gearCount = finalSave.items.distinct().count { itemId ->
                        val cat = ItemCatalog.get(itemId).category
                        cat == ItemCategory.WEAPON || cat == ItemCategory.KEY_RELIC
                    }
                    victorySamples += VictorySample(
                        finalStamina = finalSave.currentStamina.toInt(),
                        hasLightRelic = hasLight,
                        hasAncientGrimoire = hasGrimoire,
                        distinctGearCount = gearCount,
                        foesDefeated = finalSave.enemiesDefeatedCount.toInt(),
                        sectionsExplored = distinctSections,
                    )
                }
                AdventureStatus.DEFEATED -> {
                    if (finalSave.currentStamina <= 0L) {
                        staminaZeroDefeats++
                    } else {
                        narrativeDefeats++
                    }
                }
                AdventureStatus.IN_PROGRESS -> {
                    narrativeDefeats++
                }
            }
        }

        val suggested = calibrateLegacyThresholds(victorySamples, runs)

        return BalanceSimulationResult(
            totalRuns = runs,
            victories = victories,
            staminaZeroDefeats = staminaZeroDefeats,
            narrativeDefeats = narrativeDefeats,
            avgSectionsExplored = totalSectionsExplored.toDouble() / runs,
            avgFoesDefeated = totalFoesDefeated.toDouble() / runs,
            avgVictoryStamina = if (victories > 0) totalVictoryStamina.toDouble() / victories else 0.0,
            currentLegacyMetCount = currentLegacyMet,
            currentLegacyAllPct = currentLegacyMet * 100.0 / runs,
            currentLegacyWinnersPct = if (victories > 0) currentLegacyMet * 100.0 / victories else 0.0,
            suggestedThresholds = suggested,
        )
    }

    private fun runSingleGame(
        book: Map<Int, StorySection>,
        mutation: RunMutationProfile,
        rng: Random,
    ): AdventureSave {
        val attrs = StoryTransitionEngine.rollInitialAttributes(rng)
        var save = AdventureSave(
            id = "sim_${mutation.rawAdventureCode}",
            heroName = "SimHero",
            status = AdventureStatus.IN_PROGRESS.name,
            currentSectionId = 1L,
            initialSkill = attrs.skill.toLong(),
            currentSkill = attrs.skill.toLong(),
            initialStamina = attrs.stamina.toLong(),
            currentStamina = attrs.stamina.toLong(),
            initialLuck = attrs.luck.toLong(),
            currentLuck = attrs.luck.toLong(),
            gold = 10L,
            provisions = 4L,
            items = listOf("basic_sword", "health_potion"),
            equippedWeaponId = "basic_sword",
            weaponSkillBonus = 0L,
            visitedSectionIds = listOf(1L),
        )

        var currentSectionId = 1
        var steps = 0

        while (steps < 160) {
            steps++
            val rawSection = book[currentSectionId] ?: break
            val section = mutation.mutateSection(rawSection)

            val entry = StoryTransitionEngine.applySectionEntry(save, section)
            save = entry.updatedSave
            if (entry.finalStatus != AdventureStatus.IN_PROGRESS) {
                return save
            }

            // Smart recovery between encounters
            save = applySmartRecovery(save, inCombat = false, act = section.act)

            // 1. Resolve combat if present and not yet defeated
            val combatSpec = section.combat
            if (combatSpec != null && !save.defeatedCombatSectionIds.contains(section.id.toLong())) {
                val firstEnemy = combatSpec.enemies.firstOrNull()
                if (firstEnemy != null) {
                    var combat = CombatUiState(
                        sectionId = section.id,
                        enemyIndex = 0,
                        enemyCurrentStamina = firstEnemy.stamina,
                        enemyMaxStamina = firstEnemy.stamina,
                    )
                    var combatRounds = 0
                    var fled = false
                    while (combat.phase != CombatRoundPhase.VICTORY &&
                        combat.phase != CombatRoundPhase.DEFEAT &&
                        combatRounds < 60
                    ) {
                        combatRounds++
                        // Drink health potion mid-fight if critically low
                        if (save.currentStamina <= 6L && save.items.contains("health_potion")) {
                            save = StoryTransitionEngine.applyDrinkPotion(save, "health_potion") ?: save
                        }
                        val enemy = combatSpec.enemies.getOrNull(combat.enemyIndex) ?: break
                        val roundRes = StoryTransitionEngine.resolveCombatRound(
                            heroEffectiveSkill = save.effectiveCombatSkill,
                            enemySkill = enemy.skill,
                            random = rng,
                        )
                        combat = combat.copy(
                            roundNumber = combat.roundNumber + 1,
                            heroDice = roundRes.heroDice,
                            enemyDice = roundRes.enemyDice,
                            heroAttackTotal = roundRes.heroAttackTotal,
                            enemyAttackTotal = roundRes.enemyAttackTotal,
                            roundOutcome = roundRes.outcome,
                        )
                        when (roundRes.outcome) {
                            RoundOutcome.HERO_HIT -> {
                                val useLuck = save.currentLuck >= 7L &&
                                    (combat.enemyCurrentStamina >= 4 || RunMutationProfile.isMajorBoss(enemy))
                                val dmgRes = StoryTransitionEngine.applyCombatDamage(
                                    save = save,
                                    combat = combat,
                                    spec = combatSpec,
                                    useLuck = useLuck,
                                    random = rng,
                                )
                                save = dmgRes.updatedSave
                                combat = dmgRes.updatedCombat
                            }
                            RoundOutcome.ENEMY_HIT -> {
                                val useLuck = save.currentLuck >= 5L && save.currentStamina <= 5L
                                val dmgRes = StoryTransitionEngine.applyCombatDamage(
                                    save = save,
                                    combat = combat,
                                    spec = combatSpec,
                                    useLuck = useLuck,
                                    random = rng,
                                )
                                save = dmgRes.updatedSave
                                combat = dmgRes.updatedCombat
                            }
                            RoundOutcome.TIE, RoundOutcome.NONE -> Unit
                        }

                        if (combat.phase == CombatRoundPhase.READY &&
                            combatSpec.canFleeAfterRound > 0 &&
                            combat.roundNumber >= combatSpec.canFleeAfterRound &&
                            save.currentStamina <= 4L &&
                            combat.enemyCurrentStamina >= 4
                        ) {
                            val afterFlee = (save.currentStamina - 2L).coerceAtLeast(0L)
                            save = save.copy(
                                currentStamina = afterFlee,
                                status = if (afterFlee <= 0L) AdventureStatus.DEFEATED.name else AdventureStatus.IN_PROGRESS.name,
                            )
                            if (afterFlee <= 0L) return save
                            currentSectionId = combatSpec.fleeNextSection
                            fled = true
                            break
                        }
                    }

                    if (fled) continue
                    if (save.resolvedStatus() != AdventureStatus.IN_PROGRESS) return save
                    currentSectionId = combatSpec.winNextSection
                    continue
                }
            }

            // 2. Resolve standalone Luck Test if present
            val luckSpec = section.luckTest
            if (luckSpec != null && !save.resolvedLuckSectionIds.contains(section.id.toLong())) {
                if (save.currentLuck <= 5L && save.items.contains("luck_potion")) {
                    save = StoryTransitionEngine.applyDrinkPotion(save, "luck_potion") ?: save
                }
                val luckRes = StoryTransitionEngine.resolveStoryLuckTest(save, section.id, rng)
                save = luckRes.updatedSave
                currentSectionId = if (luckRes.succeeded) luckSpec.luckySection else luckSpec.unluckySection
                continue
            }

            // 3. Pick next choice among unlocked options
            val unlocked = section.choices.filter { choice ->
                (choice.requiredItemId == null || save.items.contains(choice.requiredItemId)) &&
                    (choice.requiredGold <= 0 || save.gold >= choice.requiredGold)
            }
            if (unlocked.isEmpty()) break

            val unvisited = unlocked.filter { !save.visitedSectionIds.contains(it.targetSection.toLong()) }
            val pool = unvisited.ifEmpty { unlocked }

            val itemGated = pool.filter { it.requiredItemId != null }
            val chosen = if (itemGated.isNotEmpty() && rng.nextFloat() < 0.72f) {
                itemGated[rng.nextInt(itemGated.size)]
            } else {
                pool[rng.nextInt(pool.size)]
            }

            val nextRaw = book[chosen.targetSection]
            save = StoryTransitionEngine.prepareChoice(save, chosen, nextRaw) ?: break
            currentSectionId = chosen.targetSection
        }

        return save
    }

    private fun applySmartRecovery(save: AdventureSave, inCombat: Boolean, act: Int): AdventureSave {
        var cur = save
        if (!inCombat) {
            while (cur.provisions > 0L && cur.currentStamina <= cur.initialStamina - 4L) {
                cur = StoryTransitionEngine.applyEatProvision(cur, inActiveCombat = false) ?: break
            }
        }
        val potionThreshold = if (act >= 4) (cur.initialStamina / 2L).coerceAtLeast(8L) else 7L
        if (cur.currentStamina <= potionThreshold && cur.items.contains("health_potion")) {
            cur = StoryTransitionEngine.applyDrinkPotion(cur, "health_potion") ?: cur
        }
        if (cur.currentLuck <= 4L && cur.items.contains("luck_potion")) {
            cur = StoryTransitionEngine.applyDrinkPotion(cur, "luck_potion") ?: cur
        }
        return cur
    }

    /**
     * Searches threshold combinations across the same 4 Hero Legacy axes
     * (final Stamina, relics, foes vanquished, sections explored) to find the
     * cleanest calibration landing inside 10%–15% of victorious players (target ~12.5%).
     */
    private fun calibrateLegacyThresholds(
        victories: List<VictorySample>,
        totalRuns: Int,
    ): SuggestedLegacyThresholds {
        if (victories.isEmpty()) {
            return SuggestedLegacyThresholds(
                minVictoryStamina = PerfectCampaignStatus.MIN_VICTORY_STAMINA.toInt(),
                minDistinctGear = PerfectCampaignStatus.MIN_DISTINCT_GEAR_COUNT,
                requireLightRelic = true,
                requireAncientGrimoire = true,
                minFoesVanquished = PerfectCampaignStatus.MIN_FOES_VANQUISHED.toInt(),
                minSectionsExplored = PerfectCampaignStatus.MIN_SECTIONS_EXPLORED,
                projectedWinnersPct = 0.0,
                projectedAllRunsPct = 0.0,
            )
        }

        val targetPct = 12.5
        val relicModes = listOf(
            true to true,   // Prefer keeping both Light Relic + Ancient Grimoire
            true to false,  // Fallback 1: Light Relic + distinct gear count
            false to false, // Fallback 2: Distinct gear/relic count only
        )

        var bestOverall: SuggestedLegacyThresholds? = null
        var bestScore = Double.MAX_VALUE

        for ((reqLight, reqGrimoire) in relicModes) {
            var foundInBandForMode = false

            for (minStam in listOf(8, 10, 12, 14, 16, 18)) {
                for (minGear in listOf(3, 4, 5, 6, 7, 8)) {
                    for (minFoes in listOf(3, 4, 5, 6, 7, 8, 9)) {
                        for (minSecs in listOf(14, 16, 18, 20, 22, 24, 26)) {
                            val count = victories.count { v ->
                                v.finalStamina >= minStam &&
                                    (!reqLight || v.hasLightRelic) &&
                                    (!reqGrimoire || v.hasAncientGrimoire) &&
                                    v.distinctGearCount >= minGear &&
                                    v.foesDefeated >= minFoes &&
                                    v.sectionsExplored >= minSecs
                            }
                            val pctOfWinners = count * 100.0 / victories.size
                            val inBand = pctOfWinners in 10.0..15.0

                            // Prefer values inside 10%-15% close to 12.5% and close to balanced defaults
                            val distFromTarget = abs(pctOfWinners - targetPct)
                            val closenessPenalty =
                                abs(minStam - 12) * 0.03 +
                                    abs(minGear - 5) * 0.04 +
                                    abs(minFoes - 6) * 0.04 +
                                    abs(minSecs - 18) * 0.01
                            val score = (if (inBand) 0.0 else 100.0) + distFromTarget + closenessPenalty

                            if (inBand) foundInBandForMode = true
                            if (score < bestScore) {
                                bestScore = score
                                bestOverall = SuggestedLegacyThresholds(
                                    minVictoryStamina = minStam,
                                    minDistinctGear = minGear,
                                    requireLightRelic = reqLight,
                                    requireAncientGrimoire = reqGrimoire,
                                    minFoesVanquished = minFoes,
                                    minSectionsExplored = minSecs,
                                    projectedWinnersPct = pctOfWinners,
                                    projectedAllRunsPct = if (totalRuns > 0) count * 100.0 / totalRuns else 0.0,
                                )
                            }
                        }
                    }
                }
            }

            // If we found a valid 10%–15% calibration keeping the stricter relic rule, stop here
            if (foundInBandForMode) break
        }

        return bestOverall!!
    }
}
