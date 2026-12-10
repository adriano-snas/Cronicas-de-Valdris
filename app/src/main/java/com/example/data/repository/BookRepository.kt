package com.example.data.repository

import android.content.Context
import com.example.data.i18n.AppLanguage
import com.example.data.model.CombatSpec
import com.example.data.model.EndingType
import com.example.data.model.EnemySpec
import com.example.data.model.LuckTestSpec
import com.example.data.model.SectionEffects
import com.example.data.model.StoryChoice
import com.example.data.model.StorySection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class BookRepository(private val appContext: Context) {

    private val cache = ConcurrentHashMap<AppLanguage, Map<Int, StorySection>>()
    private val prologueCache = ConcurrentHashMap<AppLanguage, Map<Int, StorySection>>()

    suspend fun loadBook(language: AppLanguage): Map<Int, StorySection> {
        cache[language]?.let { return it }
        return withContext(Dispatchers.IO) {
            cache[language]?.let { return@withContext it }
            val rawJson = appContext.assets.open(language.assetFile).bufferedReader().use { it.readText() }
            val parsed = parseBookJson(rawJson)
            cache[language] = parsed
            parsed
        }
    }

    suspend fun loadBookTwoPrologue(language: AppLanguage): Map<Int, StorySection> {
        prologueCache[language]?.let { return it }
        return withContext(Dispatchers.IO) {
            prologueCache[language]?.let { return@withContext it }
            val assetName = when (language) {
                AppLanguage.EN -> "book2_prologue_en.json"
                AppLanguage.ES -> "book2_prologue_es.json"
                AppLanguage.PT_BR -> "book2_prologue_pt_br.json"
            }
            val rawJson = appContext.assets.open(assetName).bufferedReader().use { it.readText() }
            val parsed = parseBookJson(rawJson)
            prologueCache[language] = parsed
            parsed
        }
    }

    private fun parseBookJson(rawJson: String): Map<Int, StorySection> {
        val root = JSONObject(rawJson)
        val sectionsArray = root.getJSONArray("sections")
        val map = HashMap<Int, StorySection>(sectionsArray.length())

        for (i in 0 until sectionsArray.length()) {
            val obj = sectionsArray.getJSONObject(i)
            val id = obj.getInt("id")
            val act = obj.optInt("act", 1)
            val location = obj.optString("location", "")
            val title = obj.optString("title", "")
            val narrative = obj.optString("narrative", "")
            val endingType = EndingType.fromRaw(obj.optString("endingType", "NONE"))

            val effectsObj = obj.optJSONObject("effects")
            val effects = if (effectsObj != null) {
                SectionEffects(
                    addItems = effectsObj.optJSONArray("addItems").toStringList(),
                    goldDelta = effectsObj.optInt("goldDelta", 0),
                    staminaDelta = effectsObj.optInt("staminaDelta", 0),
                    skillDelta = effectsObj.optInt("skillDelta", 0),
                    luckDelta = effectsObj.optInt("luckDelta", 0),
                    provisionsDelta = effectsObj.optInt("provisionsDelta", 0),
                )
            } else {
                SectionEffects()
            }

            val combatObj = obj.optJSONObject("combat")
            val combat = if (combatObj != null) {
                val enemiesArr = combatObj.getJSONArray("enemies")
                val enemies = buildList {
                    for (eIdx in 0 until enemiesArr.length()) {
                        val e = enemiesArr.getJSONObject(eIdx)
                        add(
                            EnemySpec(
                                name = e.getString("name"),
                                title = e.optString("title", ""),
                                skill = e.getInt("skill"),
                                stamina = e.getInt("stamina"),
                            )
                        )
                    }
                }
                CombatSpec(
                    enemies = enemies,
                    canFleeAfterRound = combatObj.optInt("canFleeAfterRound", 0),
                    fleeNextSection = combatObj.optInt("fleeNextSection", 1),
                    winNextSection = combatObj.getInt("winNextSection"),
                )
            } else {
                null
            }

            val luckObj = obj.optJSONObject("luckTest")
            val luckTest = if (luckObj != null) {
                LuckTestSpec(
                    prompt = luckObj.getString("prompt"),
                    luckySection = luckObj.getInt("luckySection"),
                    unluckySection = luckObj.getInt("unluckySection"),
                )
            } else {
                null
            }

            val choicesArr = obj.optJSONArray("choices")
            val choices = buildList {
                if (choicesArr != null) {
                    for (cIdx in 0 until choicesArr.length()) {
                        val c = choicesArr.getJSONObject(cIdx)
                        val reqItemRaw = c.optString("requiredItemId", "")
                        add(
                            StoryChoice(
                                label = c.getString("label"),
                                targetSection = c.getInt("targetSection"),
                                requiredItemId = if (reqItemRaw.isBlank() || reqItemRaw == "null") null else reqItemRaw,
                                requiredGold = c.optInt("requiredGold", 0),
                                consumeItem = c.optBoolean("consumeItem", false),
                            )
                        )
                    }
                }
            }

            map[id] = StorySection(
                id = id,
                act = act,
                location = location,
                title = title,
                narrative = narrative,
                effects = effects,
                combat = combat,
                luckTest = luckTest,
                choices = choices,
                endingType = endingType,
            )
        }
        return map
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { idx -> getString(idx) }
    }
}
