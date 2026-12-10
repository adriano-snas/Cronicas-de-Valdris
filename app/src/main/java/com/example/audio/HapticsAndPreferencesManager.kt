package com.example.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ReadingFontSize(val scale: Float, val chipLabel: String) {
    COMPACT(0.90f, "A-"),
    STANDARD(1.00f, "A"),
    LARGE(1.18f, "A+");

    companion object {
        fun fromName(raw: String?): ReadingFontSize =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class GameHaptic {
    DICE_ROLL,
    COMBAT_STRIKE,
    PLAYER_DAMAGED,
    LUCK_SUCCESS,
    VICTORY,
}

data class ReaderExperienceState(
    val fontSize: ReadingFontSize = ReadingFontSize.STANDARD,
    val hapticsEnabled: Boolean = true,
    val fastCombatEnabled: Boolean = false,
    val guestModeActive: Boolean = false,
)

class ExperiencePreferencesManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        ReaderExperienceState(
            fontSize = ReadingFontSize.fromName(prefs.getString(KEY_FONT_SIZE, null)),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
            fastCombatEnabled = prefs.getBoolean(KEY_FAST_COMBAT, false),
            guestModeActive = prefs.getBoolean(KEY_GUEST_MODE, false),
        )
    )
    val state: StateFlow<ReaderExperienceState> = _state.asStateFlow()

    fun setFontSize(size: ReadingFontSize) {
        if (_state.value.fontSize == size) return
        prefs.edit().putString(KEY_FONT_SIZE, size.name).apply()
        _state.update { it.copy(fontSize = size) }
    }

    fun toggleHaptics() {
        val next = !_state.value.hapticsEnabled
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, next).apply()
        _state.update { it.copy(hapticsEnabled = next) }
        if (next) {
            performHaptic(GameHaptic.DICE_ROLL)
        }
    }

    fun toggleFastCombat() {
        val next = !_state.value.fastCombatEnabled
        prefs.edit().putBoolean(KEY_FAST_COMBAT, next).apply()
        _state.update { it.copy(fastCombatEnabled = next) }
    }

    fun setGuestModeActive(active: Boolean) {
        if (_state.value.guestModeActive == active) return
        prefs.edit().putBoolean(KEY_GUEST_MODE, active).apply()
        _state.update { it.copy(guestModeActive = active) }
    }

    fun performHaptic(haptic: GameHaptic) {
        if (!_state.value.hapticsEnabled) return
        runCatching {
            val vibrator = resolveVibrator() ?: return
            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (haptic) {
                    GameHaptic.DICE_ROLL ->
                        VibrationEffect.createOneShot(22L, 90)
                    GameHaptic.COMBAT_STRIKE ->
                        VibrationEffect.createOneShot(42L, 175)
                    GameHaptic.PLAYER_DAMAGED ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 45L, 55L, 65L), intArrayOf(0, 180, 0, 220), -1)
                    GameHaptic.LUCK_SUCCESS ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 24L, 45L, 38L), intArrayOf(0, 110, 0, 170), -1)
                    GameHaptic.VICTORY ->
                        VibrationEffect.createWaveform(longArrayOf(0L, 35L, 60L, 45L, 60L, 95L), intArrayOf(0, 120, 0, 165, 0, 220), -1)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val ms = when (haptic) {
                    GameHaptic.DICE_ROLL -> 22L
                    GameHaptic.COMBAT_STRIKE -> 42L
                    GameHaptic.PLAYER_DAMAGED -> 85L
                    GameHaptic.LUCK_SUCCESS -> 50L
                    GameHaptic.VICTORY -> 110L
                }
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        }
    }

    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    companion object {
        private const val PREFS_NAME = "valdris_reader_prefs"
        private const val KEY_FONT_SIZE = "reading_font_size"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_FAST_COMBAT = "fast_combat_enabled"
        private const val KEY_GUEST_MODE = "guest_mode_active"
    }
}
