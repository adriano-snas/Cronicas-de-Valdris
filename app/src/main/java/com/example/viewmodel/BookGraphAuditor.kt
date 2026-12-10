package com.example.viewmodel

import com.example.data.model.EndingType
import com.example.data.model.StorySection
import java.util.ArrayDeque

data class BookGraphAuditReport(
    val totalSections: Int,
    val deadEndSectionIds: List<Int>,
    val unreachableSectionIds: List<Int>,
    val brokenTargetLinks: List<Pair<Int, Int>>,
    val unobtainableRequiredItems: List<String>,
    val missableMandatoryItems: List<String>,
    val impossibleRelicGateSections: List<Int>,
) {
    val totalIssues: Int
        get() = deadEndSectionIds.size +
            unreachableSectionIds.size +
            brokenTargetLinks.size +
            unobtainableRequiredItems.size +
            missableMandatoryItems.size +
            impossibleRelicGateSections.size
}

/**
 * Performs a full structural and relic-reachability audit of a Gamebook graph.
 */
object BookGraphAuditor {

    private val startingItems = setOf("basic_sword", "health_potion")

    fun audit(
        sections: Map<Int, StorySection>,
        startSectionId: Int = 1,
        victorySectionId: Int = 400,
    ): BookGraphAuditReport {
        val deadEnds = mutableListOf<Int>()
        val brokenLinks = mutableListOf<Pair<Int, Int>>()
        val adj = mutableMapOf<Int, MutableSet<Int>>()
        val grants = mutableMapOf<String, MutableSet<Int>>()
        val reqs = mutableMapOf<String, MutableList<Int>>()
        val impossibleGates = mutableListOf<Int>()

        for ((sid, sec) in sections) {
            sec.effects.addItems.forEach { itemId ->
                grants.getOrPut(itemId) { mutableSetOf() }.add(sid)
            }
            val outgoing = mutableListOf<Int>()
            sec.choices.forEach { c ->
                outgoing += c.targetSection
                if (c.targetSection !in sections) brokenLinks += sid to c.targetSection
                c.requiredItemId?.let { itemId ->
                    reqs.getOrPut(itemId) { mutableListOf() }.add(sid)
                }
            }
            sec.combat?.let { cb ->
                outgoing += cb.winNextSection
                if (cb.winNextSection !in sections) brokenLinks += sid to cb.winNextSection
                if (cb.canFleeAfterRound > 0) {
                    outgoing += cb.fleeNextSection
                    if (cb.fleeNextSection !in sections) brokenLinks += sid to cb.fleeNextSection
                }
            }
            sec.luckTest?.let { lt ->
                outgoing += lt.luckySection
                outgoing += lt.unluckySection
                if (lt.luckySection !in sections) brokenLinks += sid to lt.luckySection
                if (lt.unluckySection !in sections) brokenLinks += sid to lt.unluckySection
            }
            adj[sid] = outgoing.filter { it in sections }.toMutableSet()

            if (sec.endingType == EndingType.NONE && outgoing.isEmpty()) {
                deadEnds += sid
            }
            if (sec.endingType == EndingType.NONE && sec.combat == null && sec.luckTest == null && sec.choices.isNotEmpty()) {
                val allGated = sec.choices.all { it.requiredItemId != null || it.requiredGold > 0 }
                if (allGated) impossibleGates += sid
            }
        }

        // BFS from startSectionId
        val visited = mutableSetOf<Int>()
        if (startSectionId in sections) {
            val queue = ArrayDeque<Int>()
            visited += startSectionId
            queue.add(startSectionId)
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                for (next in adj[cur].orEmpty()) {
                    if (visited.add(next)) queue.add(next)
                }
            }
        }
        val unreachable = sections.keys.filter { it !in visited }.sorted()

        // Unobtainable items
        val unobtainable = reqs.keys.filter { it !in grants && it !in startingItems }.sorted()

        // Check mandatory climax relic bottleneck (§196 in Book I: amulet_of_dawn / starlight_prism / obsidian_seal)
        val missableMandatory = mutableListOf<String>()
        val sanctumGateId = 196
        if (sanctumGateId in sections && victorySectionId in sections) {
            val winningRelics = setOf("amulet_of_dawn", "starlight_prism", "obsidian_seal")
            val winningRelicGrantNodes = winningRelics.flatMap { grants[it].orEmpty() }.toSet()
            // Check whether ANY path from §1 reaches §196 while avoiding ALL winning relic grant nodes
            val visNoRelic = mutableSetOf<Int>()
            val q = ArrayDeque<Int>()
            if (startSectionId !in winningRelicGrantNodes) {
                visNoRelic += startSectionId
                q.add(startSectionId)
            }
            while (q.isNotEmpty()) {
                val cur = q.removeFirst()
                for (next in adj[cur].orEmpty()) {
                    if (next !in winningRelicGrantNodes && visNoRelic.add(next)) {
                        q.add(next)
                    }
                }
            }
            if (sanctumGateId in visNoRelic) {
                missableMandatory += "Sanctum Relic Gate (§196) reachable without any winning relic"
            }
        }

        return BookGraphAuditReport(
            totalSections = sections.size,
            deadEndSectionIds = deadEnds.sorted(),
            unreachableSectionIds = unreachable,
            brokenTargetLinks = brokenLinks,
            unobtainableRequiredItems = unobtainable,
            missableMandatoryItems = missableMandatory,
            impossibleRelicGateSections = impossibleGates.sorted(),
        )
    }
}
