package com.example.viewmodel

import com.example.data.model.AdventureSave
import com.example.data.model.CombatSpec
import com.example.data.model.EnemySpec
import com.example.data.model.StorySection
import java.util.UUID
import kotlin.random.Random

/**
 * Deterministic per-campaign ("Crônica Mutável") mutation profile backed by a
 * shareable 8-character Adventure Code (formatted XXXX-XXXX).
 *
 * Keeps canonical section IDs (1..400) intact in saves and anchors §1 & §400:
 *  1. Interior section numbers (§2..§399) are bijectively remapped per code.
 *  2. Branching choice order is deterministically shuffled per (seed, sectionId).
 *  3. Non-boss combat encounters gain subtle seeded SKILL (±1) and STAMINA (±2) variance.
 */
class RunMutationProfile(
    val seed: Long,
    val rawAdventureCode: String,
    private val canonicalToDisplay: IntArray,
) {
    val adventureCode: String
        get() = RunMutationEngine.formatCode(rawAdventureCode)

    fun displayNumber(canonicalId: Int): Int {
        return if (canonicalId in 1..MAX_SECTION_ID && canonicalId < canonicalToDisplay.size) {
            canonicalToDisplay[canonicalId]
        } else {
            canonicalId
        }
    }

    fun mutateSection(section: StorySection): StorySection {
        val mutatedChoices = if (section.choices.size > 1) {
            val choiceRng = Random(mixSeed(seed, section.id, CHOICE_SALT))
            section.choices.shuffled(choiceRng)
        } else {
            section.choices
        }

        val mutatedCombat = section.combat?.let { spec ->
            mutateCombatSpec(spec, section.id)
        }

        return section.copy(
            choices = mutatedChoices,
            combat = mutatedCombat,
        )
    }

    private fun mutateCombatSpec(spec: CombatSpec, sectionId: Int): CombatSpec {
        val combatRng = Random(mixSeed(seed, sectionId, COMBAT_SALT))
        val adjustedEnemies = spec.enemies.map { enemy ->
            if (isMajorBoss(enemy)) {
                enemy
            } else {
                val skillDelta = combatRng.nextInt(-1, 2) // -1, 0, +1
                val staminaDelta = combatRng.nextInt(-2, 3) // -2..+2
                enemy.copy(
                    skill = (enemy.skill + skillDelta).coerceIn(5, 11),
                    stamina = (enemy.stamina + staminaDelta).coerceIn(4, 16),
                )
            }
        }
        return spec.copy(enemies = adjustedEnemies)
    }

    companion object {
        const val MIN_SECTION_ID = 1
        const val MAX_SECTION_ID = 400
        private const val CHOICE_SALT = 0x51A7_9E37_79B9_7F4AL
        private const val COMBAT_SALT = 0x2C1B_3C6D_A4F3_9121L

        fun isMajorBoss(enemy: EnemySpec): Boolean {
            val lower = enemy.name.lowercase()
            return lower.contains("malakor") ||
                lower.contains("general") ||
                lower.contains("troll")
        }

        private fun mixSeed(baseSeed: Long, sectionId: Int, salt: Long): Long {
            var z = baseSeed xor (sectionId.toLong() * -7046029254386353131L) xor salt
            z = (z xor (z ushr 30)) * -4658895280553007687L
            z = (z xor (z ushr 27)) * -7723592293110705685L
            return z xor (z ushr 31)
        }
    }
}

object RunMutationEngine {

    private const val CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val CODE_LENGTH = 8
    private val EMBEDDED_CODE_REGEX = Regex("""(?:^|_)c_([2-9A-HJ-NP-Z]{8})(?:_|$)""")

    fun formatCode(rawCode8: String): String {
        val clean = normalizeCode(rawCode8) ?: return rawCode8.uppercase()
        return "${clean.substring(0, 4)}-${clean.substring(4, 8)}"
    }

    /**
     * Normalizes user-typed Adventure Code (e.g. "v4k8-m2rp" or "V4K8 M2RP") into
     * its canonical 8-character uppercase form, or returns null if invalid.
     */
    fun normalizeCode(input: String): String? {
        val stripped = input
            .trim()
            .uppercase()
            .replace("-", "")
            .replace(" ", "")
        if (stripped.length != CODE_LENGTH) return null
        if (stripped.any { it !in CODE_ALPHABET }) return null
        return stripped
    }

    fun generateRandomCode(random: Random = Random): String {
        return buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    /**
     * Encodes an Adventure Code directly inside a Firestore-safe document ID
     * (`^[a-zA-Z0-9_\-]+$`), preserving exact schema compatibility without changing saves.
     */
    fun buildSaveIdForCode(prefix: String, rawCode8: String): String {
        val cleanPrefix = prefix.ifBlank { "run" }
        val normalized = normalizeCode(rawCode8) ?: generateRandomCode()
        val uniqueTail = UUID.randomUUID().toString().replace("-", "").take(8)
        return "${cleanPrefix}_c_${normalized}_${uniqueTail}"
    }

    fun extractEmbeddedCode(saveId: String): String? {
        return EMBEDDED_CODE_REGEX.find(saveId)?.groupValues?.getOrNull(1)
    }

    fun adventureCodeForSave(save: AdventureSave): String {
        val embedded = extractEmbeddedCode(save.id)
        if (embedded != null) return embedded

        val legacyKey = if (save.id.isNotBlank()) {
            save.id
        } else {
            "${save.heroName}|${save.initialSkill}|${save.initialStamina}|${save.initialLuck}"
        }
        return encode40BitsToCode(fnv1a64Avalanche(legacyKey))
    }

    fun seedFromAdventureCode(rawCode8: String): Long {
        val clean = normalizeCode(rawCode8) ?: rawCode8.uppercase()
        return fnv1a64Avalanche("VALDRIS_CODE_V1:$clean")
    }

    fun seedForSave(save: AdventureSave): Long {
        return seedFromAdventureCode(adventureCodeForSave(save))
    }

    fun forSave(save: AdventureSave): RunMutationProfile {
        val code = adventureCodeForSave(save)
        return forAdventureCode(code)
    }

    fun forAdventureCode(codeInput: String): RunMutationProfile {
        val normalized = normalizeCode(codeInput) ?: generateRandomCode()
        val seed = seedFromAdventureCode(normalized)
        return forSeed(seed, normalized)
    }

    fun forSeed(seed: Long, rawCode8: String = encode40BitsToCode(seed)): RunMutationProfile {
        val mapping = IntArray(RunMutationProfile.MAX_SECTION_ID + 1) { it }
        val interior = IntArray(RunMutationProfile.MAX_SECTION_ID - 2) { it + 2 } // 2..399
        val rng = Random(seed)
        for (i in interior.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = interior[i]
            interior[i] = interior[j]
            interior[j] = tmp
        }
        for (idx in interior.indices) {
            mapping[idx + 2] = interior[idx]
        }
        mapping[1] = 1
        mapping[RunMutationProfile.MAX_SECTION_ID] = RunMutationProfile.MAX_SECTION_ID
        return RunMutationProfile(
            seed = seed,
            rawAdventureCode = rawCode8,
            canonicalToDisplay = mapping,
        )
    }

    private fun encode40BitsToCode(hash: Long): String {
        var bits = hash
        return buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                val idx = (bits and 0x1FL).toInt()
                append(CODE_ALPHABET[idx])
                bits = bits ushr 5
            }
        }
    }

    private fun fnv1a64Avalanche(input: String): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L // 0x100000001b3
        }
        var z = hash + -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }
}
