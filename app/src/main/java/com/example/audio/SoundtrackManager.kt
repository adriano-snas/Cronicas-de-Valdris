package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.annotation.RawRes
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StoryAmbience(@RawRes val rawResId: Int) {
    OAKHAVEN(R.raw.bgm_oakhaven_trail),
    HOWLING_CRAGS(R.raw.bgm_howling_crags),
    CURSED_FORTRESS(R.raw.bgm_cursed_fortress),
    COMBAT(R.raw.bgm_combat_battle),
    VICTORY(R.raw.bgm_victory_dawn),
}

enum class GameSfx {
    DICE_ROLL,
    SWORD_HIT,
    LUCK_CHIME,
    POTION_DRINK,
}

data class AudioSettingsState(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicVolume: Float = 0.65f,
    val currentAmbience: StoryAmbience = StoryAmbience.OAKHAVEN,
)

class SoundtrackManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _audioState = MutableStateFlow(AudioSettingsState())
    val audioState: StateFlow<AudioSettingsState> = _audioState.asStateFlow()

    private var activePlayer: MediaPlayer? = null
    private var activeAmbience: StoryAmbience? = null
    private var transitionJob: Job? = null
    private var isAppInForeground: Boolean = true

    private val soundPool: SoundPool
    private val sfxMap = mutableMapOf<GameSfx, Int>()

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()

        runCatching {
            sfxMap[GameSfx.DICE_ROLL] = soundPool.load(appContext, R.raw.sfx_dice_roll, 1)
            sfxMap[GameSfx.SWORD_HIT] = soundPool.load(appContext, R.raw.sfx_sword_hit, 1)
            sfxMap[GameSfx.LUCK_CHIME] = soundPool.load(appContext, R.raw.sfx_luck_chime, 1)
            sfxMap[GameSfx.POTION_DRINK] = soundPool.load(appContext, R.raw.sfx_potion_drink, 1)
        }.onFailure { e ->
            Log.w("SoundtrackManager", "Failed to preload SFX: ${e.message}")
        }
    }

    fun setAmbience(ambience: StoryAmbience) {
        val state = _audioState.value
        _audioState.update { it.copy(currentAmbience = ambience) }

        if (!state.musicEnabled || !isAppInForeground) {
            return
        }
        if (activeAmbience == ambience && activePlayer?.isPlaying == true) {
            return
        }
        switchTrackWithCrossfade(ambience)
    }

    fun toggleMusic() {
        val nextEnabled = !_audioState.value.musicEnabled
        _audioState.update { it.copy(musicEnabled = nextEnabled) }
        if (nextEnabled) {
            if (isAppInForeground) {
                switchTrackWithCrossfade(_audioState.value.currentAmbience)
            }
        } else {
            fadeOutAndStop()
        }
    }

    fun toggleSfx() {
        _audioState.update { it.copy(sfxEnabled = !it.sfxEnabled) }
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _audioState.update { it.copy(musicVolume = clamped) }
        runCatching {
            activePlayer?.setVolume(clamped, clamped)
        }
    }

    fun playSfx(sfx: GameSfx) {
        if (!_audioState.value.sfxEnabled || !isAppInForeground) return
        val soundId = sfxMap[sfx] ?: return
        runCatching {
            soundPool.play(soundId, 0.85f, 0.85f, 1, 0, 1.0f)
        }
    }

    fun onHostResume() {
        isAppInForeground = true
        val state = _audioState.value
        if (state.musicEnabled) {
            val player = activePlayer
            if (player != null && activeAmbience == state.currentAmbience) {
                runCatching {
                    player.setVolume(state.musicVolume, state.musicVolume)
                    if (!player.isPlaying) player.start()
                }
            } else {
                switchTrackWithCrossfade(state.currentAmbience)
            }
        }
    }

    fun onHostPause() {
        isAppInForeground = false
        transitionJob?.cancel()
        runCatching {
            if (activePlayer?.isPlaying == true) {
                activePlayer?.pause()
            }
        }
    }

    fun release() {
        transitionJob?.cancel()
        releasePlayer(activePlayer)
        activePlayer = null
        activeAmbience = null
        runCatching { soundPool.release() }
    }

    private fun switchTrackWithCrossfade(target: StoryAmbience) {
        transitionJob?.cancel()
        transitionJob = scope.launch {
            val oldPlayer = activePlayer
            val targetVol = _audioState.value.musicVolume

            val newPlayer = createLoopingPlayer(target) ?: return@launch
            activePlayer = newPlayer
            activeAmbience = target

            runCatching {
                newPlayer.setVolume(0f, 0f)
                newPlayer.start()
            }.onFailure {
                releasePlayer(newPlayer)
                activePlayer = null
                activeAmbience = null
                return@launch
            }

            val steps = 20
            val stepMs = 50L
            for (i in 1..steps) {
                val frac = i / steps.toFloat()
                val fadeInGain = kotlin.math.sin(frac * (Math.PI / 2.0)).toFloat()
                val fadeOutGain = kotlin.math.cos(frac * (Math.PI / 2.0)).toFloat()
                val curTargetVol = _audioState.value.musicVolume
                runCatching {
                    newPlayer.setVolume(curTargetVol * fadeInGain, curTargetVol * fadeInGain)
                    oldPlayer?.setVolume(targetVol * fadeOutGain, targetVol * fadeOutGain)
                }
                delay(stepMs)
            }
            releasePlayer(oldPlayer)
        }
    }

    private fun fadeOutAndStop() {
        transitionJob?.cancel()
        transitionJob = scope.launch {
            val player = activePlayer ?: return@launch
            val startVol = _audioState.value.musicVolume
            val steps = 8
            for (i in 1..steps) {
                val frac = 1f - (i / steps.toFloat())
                runCatching { player.setVolume(startVol * frac, startVol * frac) }
                delay(30L)
            }
            releasePlayer(player)
            if (activePlayer === player) {
                activePlayer = null
                activeAmbience = null
            }
        }
    }

    private fun createLoopingPlayer(ambience: StoryAmbience): MediaPlayer? {
        return runCatching {
            val afd = appContext.resources.openRawResourceFd(ambience.rawResId)
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            afd.use {
                mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            mp.isLooping = true
            mp.prepare()
            mp
        }.onFailure { e ->
            Log.w("SoundtrackManager", "Could not prepare ${ambience.name}: ${e.message}")
        }.getOrNull()
    }

    private fun releasePlayer(player: MediaPlayer?) {
        if (player == null) return
        runCatching {
            if (player.isPlaying) player.stop()
            player.release()
        }
    }
}
