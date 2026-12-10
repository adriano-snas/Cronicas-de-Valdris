package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.i18n.AppLanguage
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudAdventureRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSaves(): Flow<List<AdventureSave>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/saves"
        emitAll(
            db.collection("users").document(uid).collection("saves")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AdventureSave::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        defaultTheme: ThemeMode,
        defaultLanguage: AppLanguage,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeDisplayName = (auth.currentUser?.displayName ?: "").take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeDisplayName,
                    "themeMode" to defaultTheme.name,
                    "languageCode" to defaultLanguage.code,
                    "victoriesCount" to 0L,
                    "runsStartedCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        themeMode: ThemeMode? = null,
        language: AppLanguage? = null,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (themeMode != null) updates["themeMode"] = themeMode.name
            if (language != null) updates["languageCode"] = language.code
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createNewAdventure(
        heroName: String,
        initialSkill: Int,
        initialStamina: Int,
        initialLuck: Int,
        slotName: String,
        previousActiveIds: List<String>,
        customSaveId: String? = null,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves"
        return try {
            val uid = requireUserId()
            val savesCol = db.collection("users").document(uid).collection("saves")

            // Deactivate previously active slots safely (Action 2 in firestore.rules)
            for (prevId in previousActiveIds) {
                if (prevId.isNotBlank()) {
                    runCatching {
                        savesCol.document(prevId).update(
                            mapOf(
                                "activeSlot" to false,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            }

            val newId = customSaveId?.takeIf { it.isNotBlank() }
                ?: "run_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = savesCol.document(newId)
            docPath = docRef.path

            val cleanHero = heroName.trim().ifBlank { "Aldric" }.take(40)
            val cleanSlot = slotName.trim().ifBlank { "Active Quest" }.take(60)

            val payload = mapOf(
                "userId" to uid,
                "slotName" to cleanSlot,
                "heroName" to cleanHero,
                "activeSlot" to true,
                "status" to AdventureStatus.IN_PROGRESS.name,
                "currentSectionId" to 1L,
                "initialSkill" to initialSkill.coerceIn(7, 15).toLong(),
                "currentSkill" to initialSkill.coerceIn(0, 20).toLong(),
                "initialStamina" to initialStamina.coerceIn(14, 30).toLong(),
                "currentStamina" to initialStamina.coerceIn(0, 30).toLong(),
                "initialLuck" to initialLuck.coerceIn(7, 20).toLong(),
                "currentLuck" to initialLuck.coerceIn(0, 20).toLong(),
                "gold" to 10L,
                "provisions" to 4L,
                "items" to listOf("basic_sword", "health_potion"),
                "equippedWeaponId" to "basic_sword",
                "weaponSkillBonus" to 0L,
                "visitedSectionIds" to listOf(1L),
                "claimedSectionIds" to emptyList<Long>(),
                "defeatedCombatSectionIds" to emptyList<Long>(),
                "resolvedLuckSectionIds" to emptyList<Long>(),
                "enemiesDefeatedCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()

            // Increment runsStartedCount on user profile
            db.collection("users").document(uid).update(
                mapOf(
                    "runsStartedCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAdventureProgress(save: AdventureSave): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves/${save.id}"
        return try {
            val uid = requireUserId()
            require(save.id.isNotBlank()) { "Save ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("saves").document(save.id)
            docPath = docRef.path

            val updates = mapOf(
                "slotName" to save.slotName.trim().ifBlank { "Active Quest" }.take(60),
                "activeSlot" to save.activeSlot,
                "status" to save.resolvedStatus().name,
                "currentSectionId" to save.currentSectionId.coerceIn(1L, 400L),
                "currentSkill" to save.currentSkill.coerceIn(0L, 20L),
                "currentStamina" to save.currentStamina.coerceIn(0L, 30L),
                "initialLuck" to save.initialLuck.coerceIn(7L, 20L),
                "currentLuck" to save.currentLuck.coerceIn(0L, 20L),
                "gold" to save.gold.coerceIn(0L, 10000L),
                "provisions" to save.provisions.coerceIn(0L, 50L),
                "items" to save.items.take(60),
                "equippedWeaponId" to save.equippedWeaponId.ifBlank { "basic_sword" }.take(50),
                "weaponSkillBonus" to save.weaponSkillBonus.coerceIn(0L, 5L),
                "visitedSectionIds" to save.visitedSectionIds.distinct().takeLast(400),
                "claimedSectionIds" to save.claimedSectionIds.distinct().takeLast(400),
                "defeatedCombatSectionIds" to save.defeatedCombatSectionIds.distinct().takeLast(400),
                "resolvedLuckSectionIds" to save.resolvedLuckSectionIds.distinct().takeLast(400),
                "enemiesDefeatedCount" to save.enemiesDefeatedCount.coerceIn(0L, 200L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createBookmarkFrom(
        source: AdventureSave,
        bookmarkLabel: String,
        customBookmarkId: String? = null,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves"
        return try {
            val uid = requireUserId()
            val newId = customBookmarkId?.takeIf { it.isNotBlank() }
                ?: "bmk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("saves").document(newId)
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "slotName" to bookmarkLabel.trim().ifBlank { "Bookmark §${source.sectionIdInt}" }.take(60),
                "heroName" to source.heroName.trim().ifBlank { "Aldric" }.take(40),
                "activeSlot" to false,
                "status" to AdventureStatus.IN_PROGRESS.name,
                "currentSectionId" to source.currentSectionId.coerceIn(1L, 400L),
                "initialSkill" to source.initialSkill.coerceIn(7L, 15L),
                "currentSkill" to source.currentSkill.coerceIn(0L, 20L),
                "initialStamina" to source.initialStamina.coerceIn(14L, 30L),
                "currentStamina" to source.currentStamina.coerceIn(0L, 30L),
                "initialLuck" to source.initialLuck.coerceIn(7L, 20L),
                "currentLuck" to source.currentLuck.coerceIn(0L, 20L),
                "gold" to source.gold.coerceIn(0L, 10000L),
                "provisions" to source.provisions.coerceIn(0L, 50L),
                "items" to source.items.take(60),
                "equippedWeaponId" to source.equippedWeaponId.ifBlank { "basic_sword" }.take(50),
                "weaponSkillBonus" to source.weaponSkillBonus.coerceIn(0L, 5L),
                "visitedSectionIds" to source.visitedSectionIds.distinct().takeLast(400),
                "claimedSectionIds" to source.claimedSectionIds.distinct().takeLast(400),
                "defeatedCombatSectionIds" to source.defeatedCombatSectionIds.distinct().takeLast(400),
                "resolvedLuckSectionIds" to source.resolvedLuckSectionIds.distinct().takeLast(400),
                "enemiesDefeatedCount" to source.enemiesDefeatedCount.coerceIn(0L, 200L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun activateSaveSlot(targetSaveId: String, allSaves: List<AdventureSave>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves/$targetSaveId"
        return try {
            val uid = requireUserId()
            val savesCol = db.collection("users").document(uid).collection("saves")
            for (s in allSaves) {
                if (s.id != targetSaveId && s.activeSlot) {
                    savesCol.document(s.id).update(
                        mapOf("activeSlot" to false, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            val targetRef = savesCol.document(targetSaveId)
            docPath = targetRef.path
            targetRef.update(
                mapOf("activeSlot" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSaveSlot(saveId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves/$saveId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("saves").document(saveId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementVictories(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "victoriesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteProfile(): Result<UserProfile?> {
        return try {
            val uid = requireUserId()
            val snap = db.collection("users").document(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllRemoteSaves(): Result<List<AdventureSave>> {
        return try {
            val uid = requireUserId()
            val snap = db.collection("users").document(uid).collection("saves").get().await()
            val saves = snap.toObjects(AdventureSave::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(saves)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertSaveFromLocal(save: AdventureSave): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saves/${save.id}"
        return try {
            val uid = requireUserId()
            require(save.id.isNotBlank()) { "Save ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("saves").document(save.id)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "slotName" to save.slotName.trim().ifBlank { "Active Quest" }.take(60),
                    "heroName" to save.heroName.trim().ifBlank { "Aldric" }.take(40),
                    "activeSlot" to save.activeSlot,
                    "status" to save.resolvedStatus().name,
                    "currentSectionId" to save.currentSectionId.coerceIn(1L, 400L),
                    "initialSkill" to save.initialSkill.coerceIn(7L, 15L),
                    "currentSkill" to save.currentSkill.coerceIn(0L, 20L),
                    "initialStamina" to save.initialStamina.coerceIn(14L, 30L),
                    "currentStamina" to save.currentStamina.coerceIn(0L, 30L),
                    "initialLuck" to save.initialLuck.coerceIn(7L, 20L),
                    "currentLuck" to save.currentLuck.coerceIn(0L, 20L),
                    "gold" to save.gold.coerceIn(0L, 10000L),
                    "provisions" to save.provisions.coerceIn(0L, 50L),
                    "items" to save.items.take(60),
                    "equippedWeaponId" to save.equippedWeaponId.ifBlank { "basic_sword" }.take(50),
                    "weaponSkillBonus" to save.weaponSkillBonus.coerceIn(0L, 5L),
                    "visitedSectionIds" to save.visitedSectionIds.distinct().takeLast(400),
                    "claimedSectionIds" to save.claimedSectionIds.distinct().takeLast(400),
                    "defeatedCombatSectionIds" to save.defeatedCombatSectionIds.distinct().takeLast(400),
                    "resolvedLuckSectionIds" to save.resolvedLuckSectionIds.distinct().takeLast(400),
                    "enemiesDefeatedCount" to save.enemiesDefeatedCount.coerceIn(0L, 200L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val existingStatus = snap.getString("status") ?: AdventureStatus.IN_PROGRESS.name
                if (existingStatus == AdventureStatus.IN_PROGRESS.name) {
                    updateAdventureProgress(save)
                } else {
                    docRef.update(
                        mapOf(
                            "slotName" to save.slotName.trim().ifBlank { "Active Quest" }.take(60),
                            "activeSlot" to save.activeSlot,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileCounts(victoriesCount: Long, runsStartedCount: Long): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "victoriesCount" to victoriesCount.coerceIn(0L, 10000L),
                    "runsStartedCount" to runsStartedCount.coerceIn(0L, 10000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
