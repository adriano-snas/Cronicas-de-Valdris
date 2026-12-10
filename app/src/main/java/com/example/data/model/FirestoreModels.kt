package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode {
    PARCHMENT_LIGHT,
    TORCHLIGHT_DARK;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: TORCHLIGHT_DARK
    }
}

enum class AdventureStatus {
    IN_PROGRESS,
    VICTORY,
    DEFEATED;

    companion object {
        fun fromRaw(raw: String?): AdventureStatus =
            entries.firstOrNull { it.name == raw } ?: IN_PROGRESS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val themeMode: String = ThemeMode.TORCHLIGHT_DARK.name,
    val languageCode: String = "en",
    val victoriesCount: Long = 0L,
    val runsStartedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedThemeMode(): ThemeMode = ThemeMode.fromRaw(themeMode)
}

@Keep
@IgnoreExtraProperties
data class AdventureSave(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotName: String = "Active Quest",
    val heroName: String = "Aldric",
    val activeSlot: Boolean = true,
    val status: String = AdventureStatus.IN_PROGRESS.name,
    val currentSectionId: Long = 1L,
    val initialSkill: Long = 9L,
    val currentSkill: Long = 9L,
    val initialStamina: Long = 18L,
    val currentStamina: Long = 18L,
    val initialLuck: Long = 9L,
    val currentLuck: Long = 9L,
    val gold: Long = 10L,
    val provisions: Long = 4L,
    val items: List<String> = emptyList(),
    val equippedWeaponId: String = "basic_sword",
    val weaponSkillBonus: Long = 0L,
    val visitedSectionIds: List<Long> = listOf(1L),
    val claimedSectionIds: List<Long> = emptyList(),
    val defeatedCombatSectionIds: List<Long> = emptyList(),
    val resolvedLuckSectionIds: List<Long> = emptyList(),
    val enemiesDefeatedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedStatus(): AdventureStatus = AdventureStatus.fromRaw(status)
    val sectionIdInt: Int get() = currentSectionId.toInt().coerceIn(1, 400)
    val effectiveCombatSkill: Int get() = (currentSkill + weaponSkillBonus).toInt()
}
