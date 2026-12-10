package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.i18n.AppLanguage
import com.example.data.model.AdventureSave
import com.example.data.model.AdventureStatus
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.Flow

enum class ConflictWinner {
    LOCAL,
    CLOUD,
}

data class SaveConflictResolution(
    val saveId: String,
    val heroName: String,
    val winner: ConflictWinner,
)

data class CloudSyncSummary(
    val syncedSuccessfully: Boolean,
    val uploadedCount: Int = 0,
    val downloadedCount: Int = 0,
    val conflicts: List<SaveConflictResolution> = emptyList(),
)

/**
 * Pure conflict-resolution engine comparing two versions of the same [AdventureSave].
 * Always preserves the save with MORE real adventure progress (never silently discards progress).
 */
object SaveConflictResolver {

    fun hasMeaningfulConflict(local: AdventureSave, remote: AdventureSave): Boolean {
        return local.currentSectionId != remote.currentSectionId ||
            local.resolvedStatus() != remote.resolvedStatus() ||
            local.visitedSectionIds.distinct().size != remote.visitedSectionIds.distinct().size ||
            local.enemiesDefeatedCount != remote.enemiesDefeatedCount ||
            local.items.size != remote.items.size ||
            local.currentStamina != remote.currentStamina
    }

    fun pickMoreAdvanced(local: AdventureSave, remote: AdventureSave): Pair<AdventureSave, ConflictWinner> {
        val localRank = progressTuple(local)
        val remoteRank = progressTuple(remote)
        for (i in localRank.indices) {
            if (localRank[i] != remoteRank[i]) {
                return if (localRank[i] > remoteRank[i]) {
                    local to ConflictWinner.LOCAL
                } else {
                    remote to ConflictWinner.CLOUD
                }
            }
        }
        val localTs = local.updatedAt?.toDate()?.time ?: 0L
        val remoteTs = remote.updatedAt?.toDate()?.time ?: 0L
        return if (localTs >= remoteTs) {
            local to ConflictWinner.LOCAL
        } else {
            remote to ConflictWinner.CLOUD
        }
    }

    private fun progressTuple(save: AdventureSave): LongArray {
        val statusWeight = when (save.resolvedStatus()) {
            AdventureStatus.VICTORY -> 3L
            AdventureStatus.IN_PROGRESS -> 2L
            AdventureStatus.DEFEATED -> 1L
        }
        return longArrayOf(
            statusWeight,
            save.visitedSectionIds.distinct().size.toLong(),
            save.enemiesDefeatedCount,
            save.items.distinct().size.toLong(),
            save.currentStamina,
        )
    }
}

/**
 * Offline-first repository combining instant [LocalAdventureRepository] persistence with
 * optional Google + Firebase Firestore synchronization.
 *
 * - Guest players work 100% offline with zero sign-in or network requirements.
 * - Signed-in players still write locally first, then mirror to Firestore when online.
 * - Signing in never wipes local saves: bidirectional merge keeps the most advanced save
 *   on conflict and returns a [SaveConflictResolution] notice for the UI.
 */
class HybridAdventureRepository(
    private val context: Context,
    private val localRepo: LocalAdventureRepository,
    private val cloudRepo: CloudAdventureRepository,
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        localRepo = LocalAdventureRepository(context.applicationContext),
        cloudRepo = CloudAdventureRepository(context.applicationContext),
    )

    val isSignedIn: Boolean
        get() = Firebase.auth.currentUser != null

    fun observeUserProfile(): Flow<UserProfile?> = localRepo.observeUserProfile()

    fun observeSaves(): Flow<List<AdventureSave>> = localRepo.observeSaves()

    fun isNetworkAvailable(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    suspend fun ensureUserProfile(
        defaultTheme: ThemeMode,
        defaultLanguage: AppLanguage,
    ) {
        val displayName = Firebase.auth.currentUser?.displayName.orEmpty()
        localRepo.ensureUserProfile(defaultTheme, defaultLanguage, displayName)
        if (isSignedIn && isNetworkAvailable()) {
            runCatching { cloudRepo.ensureUserProfile(defaultTheme, defaultLanguage) }
        }
    }

    suspend fun updateUserPreferences(
        themeMode: ThemeMode? = null,
        language: AppLanguage? = null,
    ) {
        localRepo.updateUserPreferences(themeMode = themeMode, language = language)
        if (isSignedIn && isNetworkAvailable()) {
            runCatching { cloudRepo.updateUserPreferences(themeMode = themeMode, language = language) }
        }
    }

    suspend fun createNewAdventure(
        heroName: String,
        initialSkill: Int,
        initialStamina: Int,
        initialLuck: Int,
        slotName: String,
        previousActiveIds: List<String>,
        adventureCode: String? = null,
    ): Result<AdventureSave> {
        val created = localRepo.createNewAdventure(
            heroName = heroName,
            initialSkill = initialSkill,
            initialStamina = initialStamina,
            initialLuck = initialLuck,
            slotName = slotName,
            adventureCode = adventureCode,
        )
        if (isSignedIn && isNetworkAvailable()) {
            runCatching {
                cloudRepo.createNewAdventure(
                    heroName = created.heroName,
                    initialSkill = created.initialSkill.toInt(),
                    initialStamina = created.initialStamina.toInt(),
                    initialLuck = created.initialLuck.toInt(),
                    slotName = created.slotName,
                    previousActiveIds = previousActiveIds,
                    customSaveId = created.id,
                )
            }
        }
        return Result.success(created)
    }

    suspend fun updateAdventureProgress(save: AdventureSave) {
        localRepo.upsertSave(save)
        if (isSignedIn && isNetworkAvailable()) {
            runCatching { cloudRepo.upsertSaveFromLocal(save) }
        }
    }

    suspend fun createBookmarkFrom(source: AdventureSave, bookmarkLabel: String): Result<AdventureSave> {
        val created = localRepo.createBookmarkFrom(source, bookmarkLabel)
        if (isSignedIn && isNetworkAvailable()) {
            runCatching {
                cloudRepo.createBookmarkFrom(
                    source = source,
                    bookmarkLabel = bookmarkLabel,
                    customBookmarkId = created.id,
                )
            }
        }
        return Result.success(created)
    }

    suspend fun activateSaveSlot(targetSaveId: String, allSaves: List<AdventureSave>) {
        localRepo.activateSaveSlot(targetSaveId)
        if (isSignedIn && isNetworkAvailable()) {
            runCatching { cloudRepo.activateSaveSlot(targetSaveId, allSaves) }
        }
    }

    suspend fun deleteSaveSlot(saveId: String) {
        localRepo.deleteSaveSlot(saveId)
        if (isSignedIn && isNetworkAvailable()) {
            runCatching { cloudRepo.deleteSaveSlot(saveId) }
        }
    }

    suspend fun incrementVictories() {
        localRepo.incrementVictories()
        if (isSignedIn && isNetworkAvailable()) {
            runCatching { cloudRepo.incrementVictories() }
        }
    }

    /**
     * Bidirectional local <-> cloud synchronization when signed in with Google & online.
     * Preserves all local saves and resolves conflicts in favor of the save with more progress.
     */
    suspend fun syncWithCloudIfSignedIn(
        defaultTheme: ThemeMode,
        defaultLanguage: AppLanguage,
    ): CloudSyncSummary {
        if (!isSignedIn || !isNetworkAvailable()) {
            return CloudSyncSummary(syncedSuccessfully = false)
        }

        cloudRepo.ensureUserProfile(defaultTheme, defaultLanguage)

        val localProfile = localRepo.ensureUserProfile(
            defaultTheme = defaultTheme,
            defaultLanguage = defaultLanguage,
            displayName = Firebase.auth.currentUser?.displayName.orEmpty(),
        )
        val remoteProfile = cloudRepo.fetchRemoteProfile().getOrNull()
        if (remoteProfile != null) {
            val mergedVictories = maxOf(localProfile.victoriesCount, remoteProfile.victoriesCount)
            val mergedRuns = maxOf(localProfile.runsStartedCount, remoteProfile.runsStartedCount)
            localRepo.mergeProfileStats(
                victoriesCount = mergedVictories,
                runsStartedCount = mergedRuns,
                displayName = remoteProfile.displayName,
            )
            if (mergedVictories != remoteProfile.victoriesCount || mergedRuns != remoteProfile.runsStartedCount) {
                cloudRepo.updateProfileCounts(mergedVictories, mergedRuns)
            }
        }

        val remoteSaves = cloudRepo.fetchAllRemoteSaves().getOrElse {
            return CloudSyncSummary(syncedSuccessfully = false)
        }
        val localById = localRepo.getAllRecords().associateBy { it.save.id }
        val remoteById = remoteSaves.associateBy { it.id }

        var uploaded = 0
        var downloaded = 0
        val conflicts = mutableListOf<SaveConflictResolution>()

        // 1. Upload local-only saves (never delete local saves on sign-in!)
        for ((id, rec) in localById) {
            if (id !in remoteById) {
                if (cloudRepo.upsertSaveFromLocal(rec.save).isSuccess) {
                    uploaded++
                }
            }
        }

        // 2. Pull remote-only saves & resolve conflicts when present in both
        for ((id, remote) in remoteById) {
            val localRec = localById[id]
            if (localRec == null) {
                localRepo.upsertSave(remote, remote.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                downloaded++
            } else if (SaveConflictResolver.hasMeaningfulConflict(localRec.save, remote)) {
                val (winnerSave, winner) = SaveConflictResolver.pickMoreAdvanced(localRec.save, remote)
                conflicts += SaveConflictResolution(
                    saveId = id,
                    heroName = winnerSave.heroName,
                    winner = winner,
                )
                if (winner == ConflictWinner.LOCAL) {
                    cloudRepo.upsertSaveFromLocal(winnerSave)
                    uploaded++
                } else {
                    localRepo.upsertSave(winnerSave, winnerSave.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    downloaded++
                }
            }
        }

        return CloudSyncSummary(
            syncedSuccessfully = true,
            uploadedCount = uploaded,
            downloadedCount = downloaded,
            conflicts = conflicts,
        )
    }
}
