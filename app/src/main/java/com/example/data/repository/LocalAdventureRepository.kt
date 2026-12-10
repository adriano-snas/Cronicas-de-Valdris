package com.example.data.repository

import android.content.Context
import com.example.data.i18n.AppLanguage
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.viewmodel.RunMutationEngine
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

data class LocalSaveRecord(
    val save: AdventureSave,
    val updatedAtMillis: Long,
)

/**
 * 100% offline-capable local persistence store using atomic JSON file writes.
 * Serves as the primary local-first source of truth for Guest mode and offline play.
 */
class LocalAdventureRepository(
    private val storeFile: File,
) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, STORE_FILE_NAME))

    private val lock = Any()
    private val _profile = MutableStateFlow<UserProfile?>(null)
    private val _records = MutableStateFlow<Map<String, LocalSaveRecord>>(emptyMap())

    init {
        loadFromDisk()
    }

    fun observeUserProfile(): Flow<UserProfile?> = _profile

    fun observeSaves(): Flow<List<AdventureSave>> = _records.map { map ->
        map.values
            .sortedByDescending { it.updatedAtMillis }
            .map { it.save }
    }

    fun getCurrentProfile(): UserProfile? = _profile.value

    fun getAllRecords(): List<LocalSaveRecord> = _records.value.values.sortedByDescending { it.updatedAtMillis }

    fun ensureUserProfile(
        defaultTheme: ThemeMode,
        defaultLanguage: AppLanguage,
        displayName: String = "",
    ): UserProfile = synchronized(lock) {
        val existing = _profile.value
        if (existing != null) return existing
        val now = System.currentTimeMillis()
        val created = UserProfile(
            id = "local_profile",
            userId = "local_guest",
            displayName = displayName,
            themeMode = defaultTheme.name,
            languageCode = defaultLanguage.code,
            victoriesCount = 0L,
            runsStartedCount = 0L,
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now)),
        )
        _profile.value = created
        persistToDiskLocked()
        created
    }

    fun updateUserPreferences(
        themeMode: ThemeMode? = null,
        language: AppLanguage? = null,
        displayName: String? = null,
    ) = synchronized(lock) {
        val cur = _profile.value ?: ensureUserProfile(
            themeMode ?: ThemeMode.TORCHLIGHT_DARK,
            language ?: AppLanguage.defaultFromDevice(),
        )
        val now = System.currentTimeMillis()
        _profile.value = cur.copy(
            themeMode = themeMode?.name ?: cur.themeMode,
            languageCode = language?.code ?: cur.languageCode,
            displayName = displayName ?: cur.displayName,
            updatedAt = Timestamp(Date(now)),
        )
        persistToDiskLocked()
    }

    fun mergeProfileStats(
        victoriesCount: Long,
        runsStartedCount: Long,
        themeMode: String? = null,
        languageCode: String? = null,
        displayName: String? = null,
    ) = synchronized(lock) {
        val cur = _profile.value ?: ensureUserProfile(ThemeMode.TORCHLIGHT_DARK, AppLanguage.defaultFromDevice())
        val now = System.currentTimeMillis()
        _profile.value = cur.copy(
            victoriesCount = maxOf(cur.victoriesCount, victoriesCount),
            runsStartedCount = maxOf(cur.runsStartedCount, runsStartedCount),
            themeMode = themeMode ?: cur.themeMode,
            languageCode = languageCode ?: cur.languageCode,
            displayName = displayName?.ifBlank { cur.displayName } ?: cur.displayName,
            updatedAt = Timestamp(Date(now)),
        )
        persistToDiskLocked()
    }

    fun createNewAdventure(
        heroName: String,
        initialSkill: Int,
        initialStamina: Int,
        initialLuck: Int,
        slotName: String,
        adventureCode: String? = null,
    ): AdventureSave = synchronized(lock) {
        val now = System.currentTimeMillis()
        val code8 = adventureCode?.let { RunMutationEngine.normalizeCode(it) }
            ?: RunMutationEngine.generateRandomCode()
        val newId = RunMutationEngine.buildSaveIdForCode("run", code8)

        val updatedMap = _records.value.mapValues { (_, rec) ->
            if (rec.save.activeSlot) {
                rec.copy(
                    save = rec.save.copy(activeSlot = false, updatedAt = Timestamp(Date(now))),
                    updatedAtMillis = now,
                )
            } else {
                rec
            }
        }.toMutableMap()

        val cleanHero = heroName.trim().ifBlank { "Aldric" }.take(40)
        val cleanSlot = slotName.trim().ifBlank { "Active Quest" }.take(60)
        val fresh = AdventureSave(
            id = newId,
            userId = _profile.value?.userId ?: "local_guest",
            slotName = cleanSlot,
            heroName = cleanHero,
            activeSlot = true,
            status = AdventureStatus.IN_PROGRESS.name,
            currentSectionId = 1L,
            initialSkill = initialSkill.coerceIn(7, 15).toLong(),
            currentSkill = initialSkill.coerceIn(0, 20).toLong(),
            initialStamina = initialStamina.coerceIn(14, 30).toLong(),
            currentStamina = initialStamina.coerceIn(0, 30).toLong(),
            initialLuck = initialLuck.coerceIn(7, 20).toLong(),
            currentLuck = initialLuck.coerceIn(0, 20).toLong(),
            gold = 10L,
            provisions = 4L,
            items = listOf("basic_sword", "health_potion"),
            equippedWeaponId = "basic_sword",
            weaponSkillBonus = 0L,
            visitedSectionIds = listOf(1L),
            claimedSectionIds = emptyList(),
            defeatedCombatSectionIds = emptyList(),
            resolvedLuckSectionIds = emptyList(),
            enemiesDefeatedCount = 0L,
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now)),
        )
        updatedMap[newId] = LocalSaveRecord(fresh, now)
        _records.value = updatedMap

        val prof = _profile.value ?: ensureUserProfile(ThemeMode.TORCHLIGHT_DARK, AppLanguage.defaultFromDevice())
        _profile.value = prof.copy(
            runsStartedCount = prof.runsStartedCount + 1L,
            updatedAt = Timestamp(Date(now)),
        )
        persistToDiskLocked()
        fresh
    }

    fun upsertSave(save: AdventureSave, timestampMillis: Long = System.currentTimeMillis()) = synchronized(lock) {
        if (save.id.isBlank()) return
        val map = _records.value.toMutableMap()
        val withTs = save.copy(
            createdAt = save.createdAt ?: Timestamp(Date(timestampMillis)),
            updatedAt = Timestamp(Date(timestampMillis)),
        )
        map[save.id] = LocalSaveRecord(withTs, timestampMillis)
        _records.value = map
        persistToDiskLocked()
    }

    fun createBookmarkFrom(source: AdventureSave, bookmarkLabel: String): AdventureSave = synchronized(lock) {
        val now = System.currentTimeMillis()
        val sourceCode = RunMutationEngine.adventureCodeForSave(source)
        val newId = RunMutationEngine.buildSaveIdForCode("bmk", sourceCode)
        val bookmark = source.copy(
            id = newId,
            slotName = bookmarkLabel.trim().ifBlank { "Bookmark §${source.sectionIdInt}" }.take(60),
            activeSlot = false,
            status = AdventureStatus.IN_PROGRESS.name,
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now)),
        )
        val map = _records.value.toMutableMap()
        map[newId] = LocalSaveRecord(bookmark, now)
        _records.value = map
        persistToDiskLocked()
        bookmark
    }

    fun activateSaveSlot(targetSaveId: String) = synchronized(lock) {
        val now = System.currentTimeMillis()
        val updated = _records.value.mapValues { (id, rec) ->
            val shouldBeActive = id == targetSaveId
            if (rec.save.activeSlot != shouldBeActive) {
                rec.copy(
                    save = rec.save.copy(activeSlot = shouldBeActive, updatedAt = Timestamp(Date(now))),
                    updatedAtMillis = now,
                )
            } else {
                rec
            }
        }
        _records.value = updated
        persistToDiskLocked()
    }

    fun deleteSaveSlot(saveId: String) = synchronized(lock) {
        val map = _records.value.toMutableMap()
        if (map.remove(saveId) != null) {
            _records.value = map
            persistToDiskLocked()
        }
    }

    fun incrementVictories() = synchronized(lock) {
        val cur = _profile.value ?: ensureUserProfile(ThemeMode.TORCHLIGHT_DARK, AppLanguage.defaultFromDevice())
        val now = System.currentTimeMillis()
        _profile.value = cur.copy(
            victoriesCount = cur.victoriesCount + 1L,
            updatedAt = Timestamp(Date(now)),
        )
        persistToDiskLocked()
    }

    private fun loadFromDisk() {
        synchronized(lock) {
            if (!storeFile.exists()) return
            runCatching {
            val root = JSONObject(storeFile.readText())
            root.optJSONObject("profile")?.let { p ->
                val created = p.optLong("createdAtMillis", System.currentTimeMillis())
                val updated = p.optLong("updatedAtMillis", created)
                _profile.value = UserProfile(
                    id = p.optString("id", "local_profile"),
                    userId = p.optString("userId", "local_guest"),
                    displayName = p.optString("displayName", ""),
                    themeMode = p.optString("themeMode", ThemeMode.TORCHLIGHT_DARK.name),
                    languageCode = p.optString("languageCode", AppLanguage.defaultFromDevice().code),
                    victoriesCount = p.optLong("victoriesCount", 0L),
                    runsStartedCount = p.optLong("runsStartedCount", 0L),
                    createdAt = Timestamp(Date(created)),
                    updatedAt = Timestamp(Date(updated)),
                )
            }
            val arr = root.optJSONArray("saves") ?: JSONArray()
            val map = LinkedHashMap<String, LocalSaveRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "")
                if (id.isBlank()) continue
                val updated = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                val created = obj.optLong("createdAtMillis", updated)
                val save = AdventureSave(
                    id = id,
                    userId = obj.optString("userId", "local_guest"),
                    slotName = obj.optString("slotName", "Active Quest"),
                    heroName = obj.optString("heroName", "Aldric"),
                    activeSlot = obj.optBoolean("activeSlot", false),
                    status = obj.optString("status", AdventureStatus.IN_PROGRESS.name),
                    currentSectionId = obj.optLong("currentSectionId", 1L),
                    initialSkill = obj.optLong("initialSkill", 9L),
                    currentSkill = obj.optLong("currentSkill", 9L),
                    initialStamina = obj.optLong("initialStamina", 18L),
                    currentStamina = obj.optLong("currentStamina", 18L),
                    initialLuck = obj.optLong("initialLuck", 9L),
                    currentLuck = obj.optLong("currentLuck", 9L),
                    gold = obj.optLong("gold", 10L),
                    provisions = obj.optLong("provisions", 4L),
                    items = obj.optJSONArray("items").toStringList(),
                    equippedWeaponId = obj.optString("equippedWeaponId", "basic_sword"),
                    weaponSkillBonus = obj.optLong("weaponSkillBonus", 0L),
                    visitedSectionIds = obj.optJSONArray("visitedSectionIds").toLongList(),
                    claimedSectionIds = obj.optJSONArray("claimedSectionIds").toLongList(),
                    defeatedCombatSectionIds = obj.optJSONArray("defeatedCombatSectionIds").toLongList(),
                    resolvedLuckSectionIds = obj.optJSONArray("resolvedLuckSectionIds").toLongList(),
                    enemiesDefeatedCount = obj.optLong("enemiesDefeatedCount", 0L),
                    createdAt = Timestamp(Date(created)),
                    updatedAt = Timestamp(Date(updated)),
                )
                map[id] = LocalSaveRecord(save, updated)
            }
            _records.value = map
            }
        }
    }

    private fun persistToDiskLocked() {
        runCatching {
            val root = JSONObject()
            _profile.value?.let { p ->
                root.put(
                    "profile",
                    JSONObject().apply {
                        put("id", p.id)
                        put("userId", p.userId)
                        put("displayName", p.displayName)
                        put("themeMode", p.themeMode)
                        put("languageCode", p.languageCode)
                        put("victoriesCount", p.victoriesCount)
                        put("runsStartedCount", p.runsStartedCount)
                        put("createdAtMillis", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        put("updatedAtMillis", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    }
                )
            }
            val arr = JSONArray()
            for (rec in _records.value.values) {
                val s = rec.save
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("userId", s.userId)
                        put("slotName", s.slotName)
                        put("heroName", s.heroName)
                        put("activeSlot", s.activeSlot)
                        put("status", s.status)
                        put("currentSectionId", s.currentSectionId)
                        put("initialSkill", s.initialSkill)
                        put("currentSkill", s.currentSkill)
                        put("initialStamina", s.initialStamina)
                        put("currentStamina", s.currentStamina)
                        put("initialLuck", s.initialLuck)
                        put("currentLuck", s.currentLuck)
                        put("gold", s.gold)
                        put("provisions", s.provisions)
                        put("items", JSONArray(s.items))
                        put("equippedWeaponId", s.equippedWeaponId)
                        put("weaponSkillBonus", s.weaponSkillBonus)
                        put("visitedSectionIds", JSONArray(s.visitedSectionIds))
                        put("claimedSectionIds", JSONArray(s.claimedSectionIds))
                        put("defeatedCombatSectionIds", JSONArray(s.defeatedCombatSectionIds))
                        put("resolvedLuckSectionIds", JSONArray(s.resolvedLuckSectionIds))
                        put("enemiesDefeatedCount", s.enemiesDefeatedCount)
                        put("createdAtMillis", s.createdAt?.toDate()?.time ?: rec.updatedAtMillis)
                        put("updatedAtMillis", rec.updatedAtMillis)
                    }
                )
            }
            root.put("saves", arr)

            storeFile.parentFile?.mkdirs()
            val tmp = File(storeFile.parentFile, "${storeFile.name}.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(storeFile)) {
                storeFile.writeText(root.toString())
                tmp.delete()
            }
        }
    }

    companion object {
        private const val STORE_FILE_NAME = "valdris_local_chronicles.json"

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return List(length()) { optString(it) }.filter { it.isNotEmpty() }
        }

        private fun JSONArray?.toLongList(): List<Long> {
            if (this == null) return emptyList()
            return List(length()) { optLong(it) }
        }
    }
}
