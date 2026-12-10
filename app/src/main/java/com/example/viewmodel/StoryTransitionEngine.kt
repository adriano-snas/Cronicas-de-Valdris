package com.example.viewmodel

import com.example.data.i18n.ItemCatalog
import com.example.data.i18n.ItemCategory
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.CombatSpec
import com.example.data.model.EndingType
import com.example.data.model.SectionEffects
import com.example.data.model.StoryChoice
import com.example.data.model.StorySection
import kotlin.random.Random

data class SectionEntryResult(
    val updatedSave: AdventureSave,
    val appliedEffects: SectionEffects?,
    val finalStatus: AdventureStatus,
)

data class RolledAttributes(
    val skillDie: Int,
    val staminaDice: Pair<Int, Int>,
    val luckDie: Int,
) {
    val skill: Int get() = skillDie + 6
    val stamina: Int get() = staminaDice.first + staminaDice.second + 12
    val luck: Int get() = luckDie + 6
}

data class CombatRoundResolution(
    val heroDice: Pair<Int, Int>,
    val enemyDice: Pair<Int, Int>,
    val heroAttackTotal: Int,
    val enemyAttackTotal: Int,
    val outcome: RoundOutcome,
)

data class CombatDamageResolution(
    val updatedSave: AdventureSave,
    val updatedCombat: CombatUiState,
    val damageApplied: Int,
    val usedLuck: Boolean,
    val luckSucceeded: Boolean?,
    val luckDice: Pair<Int, Int>?,
)

data class StoryLuckResolution(
    val updatedSave: AdventureSave,
    val dice: Pair<Int, Int>,
    val succeeded: Boolean,
)

/**
 * Pure, deterministic narrative, combat, luck, and consumable engine shared by
 * [AdventureViewModel] and Robolectric tests.
 */
object StoryTransitionEngine {

    fun rollDie(random: Random = Random): Int = random.nextInt(1, 7)

    fun rollInitialAttributes(random: Random = Random): RolledAttributes = RolledAttributes(
        skillDie = rollDie(random),
        staminaDice = rollDie(random) to rollDie(random),
        luckDie = rollDie(random),
    )

    fun resolveCombatRound(
        heroEffectiveSkill: Int,
        enemySkill: Int,
        random: Random = Random,
    ): CombatRoundResolution {
        val h1 = rollDie(random)
        val h2 = rollDie(random)
        val e1 = rollDie(random)
        val e2 = rollDie(random)
        val heroTotal = h1 + h2 + heroEffectiveSkill
        val enemyTotal = e1 + e2 + enemySkill
        val outcome = when {
            heroTotal > enemyTotal -> RoundOutcome.HERO_HIT
            enemyTotal > heroTotal -> RoundOutcome.ENEMY_HIT
            else -> RoundOutcome.TIE
        }
        return CombatRoundResolution(
            heroDice = h1 to h2,
            enemyDice = e1 to e2,
            heroAttackTotal = heroTotal,
            enemyAttackTotal = enemyTotal,
            outcome = outcome,
        )
    }

    fun applyCombatDamage(
        save: AdventureSave,
        combat: CombatUiState,
        spec: CombatSpec,
        useLuck: Boolean,
        random: Random = Random,
    ): CombatDamageResolution {
        var updatedSave = save
        var damage = 2
        var luckRollPair: Pair<Int, Int>? = null
        var luckSucceeded: Boolean? = null
        val didUseLuck = useLuck && save.currentLuck > 0L

        if (didUseLuck) {
            val l1 = rollDie(random)
            val l2 = rollDie(random)
            val lucky = (l1 + l2) <= save.currentLuck.toInt()
            luckRollPair = l1 to l2
            luckSucceeded = lucky
            updatedSave = updatedSave.copy(currentLuck = (save.currentLuck - 1L).coerceAtLeast(0L))

            damage = if (combat.roundOutcome == RoundOutcome.HERO_HIT) {
                if (lucky) 4 else 1
            } else {
                if (lucky) 1 else 3
            }
        }

        val updatedCombat = if (combat.roundOutcome == RoundOutcome.HERO_HIT) {
            val newEnemyStamina = (combat.enemyCurrentStamina - damage).coerceAtLeast(0)
            if (newEnemyStamina <= 0) {
                updatedSave = updatedSave.copy(enemiesDefeatedCount = updatedSave.enemiesDefeatedCount + 1L)
                val nextEnemyIdx = combat.enemyIndex + 1
                if (nextEnemyIdx < spec.enemies.size) {
                    val nextEnemy = spec.enemies[nextEnemyIdx]
                    combat.copy(
                        enemyIndex = nextEnemyIdx,
                        enemyCurrentStamina = nextEnemy.stamina,
                        enemyMaxStamina = nextEnemy.stamina,
                        phase = CombatRoundPhase.READY,
                        luckDice = luckRollPair,
                    )
                } else {
                    updatedSave = updatedSave.copy(
                        defeatedCombatSectionIds = (updatedSave.defeatedCombatSectionIds + combat.sectionId.toLong())
                            .distinct()
                            .takeLast(400),
                    )
                    combat.copy(
                        enemyCurrentStamina = 0,
                        phase = CombatRoundPhase.VICTORY,
                        luckDice = luckRollPair,
                    )
                }
            } else {
                combat.copy(
                    enemyCurrentStamina = newEnemyStamina,
                    phase = CombatRoundPhase.READY,
                    luckDice = luckRollPair,
                )
            }
        } else {
            val newHeroStamina = (updatedSave.currentStamina - damage).coerceAtLeast(0L)
            val defeated = newHeroStamina <= 0L
            updatedSave = updatedSave.copy(
                currentStamina = newHeroStamina,
                status = if (defeated) AdventureStatus.DEFEATED.name else AdventureStatus.IN_PROGRESS.name,
            )
            combat.copy(
                phase = if (defeated) CombatRoundPhase.DEFEAT else CombatRoundPhase.READY,
                luckDice = luckRollPair,
            )
        }

        return CombatDamageResolution(
            updatedSave = updatedSave,
            updatedCombat = updatedCombat,
            damageApplied = damage,
            usedLuck = didUseLuck,
            luckSucceeded = luckSucceeded,
            luckDice = luckRollPair,
        )
    }

    fun resolveStoryLuckTest(
        save: AdventureSave,
        sectionId: Int,
        random: Random = Random,
    ): StoryLuckResolution {
        val d1 = rollDie(random)
        val d2 = rollDie(random)
        val success = (d1 + d2) <= save.currentLuck.toInt()
        val updatedSave = save.copy(
            currentLuck = (save.currentLuck - 1L).coerceAtLeast(0L),
            resolvedLuckSectionIds = (save.resolvedLuckSectionIds + sectionId.toLong()).distinct().takeLast(400),
        )
        return StoryLuckResolution(
            updatedSave = updatedSave,
            dice = d1 to d2,
            succeeded = success,
        )
    }

    fun applyEatProvision(save: AdventureSave, inActiveCombat: Boolean): AdventureSave? {
        if (save.resolvedStatus() != AdventureStatus.IN_PROGRESS) return null
        if (inActiveCombat) return null
        if (save.provisions <= 0L) return null
        if (save.currentStamina >= save.initialStamina) return null
        return save.copy(
            provisions = (save.provisions - 1L).coerceAtLeast(0L),
            currentStamina = (save.currentStamina + 4L).coerceAtMost(save.initialStamina),
        )
    }

    fun applyDrinkPotion(save: AdventureSave, itemId: String): AdventureSave? {
        if (save.resolvedStatus() != AdventureStatus.IN_PROGRESS) return null
        val idx = save.items.indexOf(itemId)
        if (idx < 0) return null
        val def = ItemCatalog.get(itemId)
        val remaining = save.items.toMutableList().apply { removeAt(idx) }
        return when (def.category) {
            ItemCategory.HEALTH_POTION -> save.copy(
                items = remaining,
                currentStamina = save.initialStamina,
            )
            ItemCategory.LUCK_POTION -> {
                val newInitialLuck = (save.initialLuck + 1L).coerceAtMost(20L)
                save.copy(
                    items = remaining,
                    initialLuck = newInitialLuck,
                    currentLuck = newInitialLuck,
                )
            }
            else -> null
        }
    }

    /**
     * Validates a [choice] against [active] save state, consumes a required item if
     * [StoryChoice.consumeItem] is true, and deducts [StoryChoice.requiredGold] ONLY
     * when the target section does not already deduct gold via [SectionEffects.goldDelta].
     */
    fun prepareChoice(
        active: AdventureSave,
        choice: StoryChoice,
        targetSection: StorySection?,
    ): AdventureSave? {
        if (active.resolvedStatus() != AdventureStatus.IN_PROGRESS) return null
        if (choice.requiredItemId != null && !active.items.contains(choice.requiredItemId)) return null
        if (choice.requiredGold > 0 && active.gold < choice.requiredGold) return null

        var updatedItems = active.items
        if (choice.consumeItem && choice.requiredItemId != null) {
            val idx = updatedItems.indexOf(choice.requiredItemId)
            if (idx >= 0) {
                updatedItems = updatedItems.toMutableList().apply { removeAt(idx) }
            }
        }

        val targetAlreadyDeductsGold = targetSection != null &&
            !active.claimedSectionIds.contains(choice.targetSection.toLong()) &&
            targetSection.effects.goldDelta < 0
        val goldToDeductNow = if (targetAlreadyDeductsGold) 0L else choice.requiredGold.toLong()
        val updatedGold = (active.gold - goldToDeductNow).coerceAtLeast(0L)

        return active.copy(items = updatedItems, gold = updatedGold)
    }

    /**
     * Applies entry into [section]: updates visited trail, applies one-time [SectionEffects],
     * equips stronger weapons automatically, and evaluates victory/defeat status.
     */
    fun applySectionEntry(
        baseSave: AdventureSave,
        section: StorySection,
    ): SectionEntryResult {
        val sectionId = section.id
        var save = baseSave.copy(
            currentSectionId = sectionId.toLong(),
            visitedSectionIds = (baseSave.visitedSectionIds + sectionId.toLong()).distinct().takeLast(400),
        )

        var appliedEffects: SectionEffects? = null
        val alreadyClaimed = save.claimedSectionIds.contains(sectionId.toLong())
        if (!alreadyClaimed && section.effects.hasAny) {
            val eff = section.effects
            val newItems = save.items.toMutableList()
            var equippedId = save.equippedWeaponId
            var weaponBonus = save.weaponSkillBonus

            for (itemId in eff.addItems) {
                val def = ItemCatalog.get(itemId)
                val allowDuplicates = def.category == ItemCategory.HEALTH_POTION || def.category == ItemCategory.LUCK_POTION
                if (allowDuplicates || !newItems.contains(itemId)) {
                    if (newItems.size < 60) newItems.add(itemId)
                }
                if (def.category == ItemCategory.WEAPON && def.skillBonus > weaponBonus) {
                    equippedId = def.id
                    weaponBonus = def.skillBonus.toLong()
                }
            }

            val newSkill = (save.currentSkill + eff.skillDelta).coerceIn(1L, 20L)
            val newStamina = (save.currentStamina + eff.staminaDelta).coerceIn(0L, save.initialStamina)
            val newLuck = (save.currentLuck + eff.luckDelta).coerceIn(0L, save.initialLuck)
            val newGold = (save.gold + eff.goldDelta).coerceIn(0L, 10000L)
            val newProvisions = (save.provisions + eff.provisionsDelta).coerceIn(0L, 50L)

            save = save.copy(
                currentSkill = newSkill,
                currentStamina = newStamina,
                currentLuck = newLuck,
                gold = newGold,
                provisions = newProvisions,
                items = newItems,
                equippedWeaponId = equippedId,
                weaponSkillBonus = weaponBonus,
                claimedSectionIds = (save.claimedSectionIds + sectionId.toLong()).distinct().takeLast(400),
            )
            appliedEffects = eff
        }

        val finalStatus = when {
            save.currentStamina <= 0L || section.endingType == EndingType.DEATH -> AdventureStatus.DEFEATED
            section.endingType == EndingType.VICTORY || sectionId == 400 -> AdventureStatus.VICTORY
            else -> AdventureStatus.IN_PROGRESS
        }
        save = save.copy(status = finalStatus.name)

        return SectionEntryResult(
            updatedSave = save,
            appliedEffects = appliedEffects,
            finalStatus = finalStatus,
        )
    }
}
