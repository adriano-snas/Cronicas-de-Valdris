package com.example.data.model

import androidx.compose.runtime.Immutable

enum class EndingType {
    NONE,
    DEATH,
    VICTORY;

    companion object {
        fun fromRaw(raw: String?): EndingType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

@Immutable
data class SectionEffects(
    val addItems: List<String> = emptyList(),
    val goldDelta: Int = 0,
    val staminaDelta: Int = 0,
    val skillDelta: Int = 0,
    val luckDelta: Int = 0,
    val provisionsDelta: Int = 0,
) {
    val hasAny: Boolean
        get() = addItems.isNotEmpty() || goldDelta != 0 || staminaDelta != 0 ||
            skillDelta != 0 || luckDelta != 0 || provisionsDelta != 0
}

@Immutable
data class EnemySpec(
    val name: String,
    val title: String,
    val skill: Int,
    val stamina: Int,
)

@Immutable
data class CombatSpec(
    val enemies: List<EnemySpec>,
    val canFleeAfterRound: Int = 0,
    val fleeNextSection: Int = 1,
    val winNextSection: Int = 1,
)

@Immutable
data class LuckTestSpec(
    val prompt: String,
    val luckySection: Int,
    val unluckySection: Int,
)

@Immutable
data class StoryChoice(
    val label: String,
    val targetSection: Int,
    val requiredItemId: String? = null,
    val requiredGold: Int = 0,
    val consumeItem: Boolean = false,
)

@Immutable
data class StorySection(
    val id: Int,
    val act: Int,
    val location: String,
    val title: String,
    val narrative: String,
    val effects: SectionEffects = SectionEffects(),
    val combat: CombatSpec? = null,
    val luckTest: LuckTestSpec? = null,
    val choices: List<StoryChoice> = emptyList(),
    val endingType: EndingType = EndingType.NONE,
)
