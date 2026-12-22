package com.example.hokm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.HokmPlayMode
import com.example.hokm.engine.ScoreManager
import com.example.ui.theme.CardBackTheme
import com.example.ui.theme.CardTheme
import com.example.ui.theme.TableTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.hokmSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hokm_royale_settings"
)

data class AppSettings(
    val playerName: String = "",
    val avatarId: Int = 0,
    val customAvatarPath: String? = null,
    val difficultyName: String = Difficulty.MEDIUM.name,
    val targetMatchPoints: Int = ScoreManager.DEFAULT_TARGET_MATCH_POINTS,
    val tableThemeId: String = TableTheme.EMERALD_VELVET.name,
    val cardThemeId: String = CardTheme.CLASSIC_STANDARD.name,
    val cardBackThemeId: String = CardBackTheme.DEFAULT.name,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val singleTapPlay: Boolean = false,
    val animationSpeed: Float = 1.0f,
    val trumpCutEffectEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val trumpCutSoundEnabled: Boolean = true,
    val animationIntensity: Float = 1.0f,
    val reducedMotionEnabled: Boolean = false,
    val enableNers: Boolean = false,
    val enableAceNers: Boolean = false,
    val enableSers: Boolean = false
) {
    val difficulty: Difficulty
        get() = runCatching { Difficulty.valueOf(difficultyName) }.getOrDefault(Difficulty.MEDIUM)

    fun enabledSpecialModes(): Set<HokmPlayMode> = buildSet {
        if (enableNers) add(HokmPlayMode.NERS)
        if (enableAceNers) add(HokmPlayMode.ACE_NERS)
        if (enableSers) add(HokmPlayMode.SERS)
    }
}

/**
 * Preferences DataStore backing all HOKM ROYALE user settings, appearance themes,
 * profile display name, preset avatar ID, and saved personal photo path.
 */
class SettingsDataStore(private val context: Context) {
    private object Keys {
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val AVATAR_ID = intPreferencesKey("avatar_id")
        val CUSTOM_AVATAR_PATH = stringPreferencesKey("custom_avatar_path")
        val DIFFICULTY = stringPreferencesKey("difficulty_name")
        val TARGET_POINTS = intPreferencesKey("target_match_points")
        val TABLE_THEME = stringPreferencesKey("table_theme_id")
        val CARD_THEME = stringPreferencesKey("card_theme_id")
        val CARD_BACK_THEME = stringPreferencesKey("card_back_theme_id")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val SINGLE_TAP_PLAY = booleanPreferencesKey("single_tap_play")
        val ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        val TRUMP_CUT_EFFECT = booleanPreferencesKey("trump_cut_effect_enabled")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback_enabled")
        val TRUMP_CUT_SOUND = booleanPreferencesKey("trump_cut_sound_enabled")
        val ANIMATION_INTENSITY = floatPreferencesKey("animation_intensity")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion_enabled")
        val ENABLE_NERS = booleanPreferencesKey("enable_ners")
        val ENABLE_ACE_NERS = booleanPreferencesKey("enable_ace_ners")
        val ENABLE_SERS = booleanPreferencesKey("enable_sers")
    }

    val settingsFlow: Flow<AppSettings> = context.hokmSettingsDataStore.data.map { prefs ->
        AppSettings(
            playerName = prefs[Keys.PLAYER_NAME] ?: "",
            avatarId = prefs[Keys.AVATAR_ID] ?: 0,
            customAvatarPath = prefs[Keys.CUSTOM_AVATAR_PATH]?.takeIf { it.isNotBlank() },
            difficultyName = prefs[Keys.DIFFICULTY] ?: Difficulty.MEDIUM.name,
            targetMatchPoints = prefs[Keys.TARGET_POINTS] ?: ScoreManager.DEFAULT_TARGET_MATCH_POINTS,
            tableThemeId = prefs[Keys.TABLE_THEME] ?: TableTheme.EMERALD_VELVET.name,
            cardThemeId = prefs[Keys.CARD_THEME] ?: CardTheme.CLASSIC_STANDARD.name,
            cardBackThemeId = prefs[Keys.CARD_BACK_THEME] ?: CardBackTheme.DEFAULT.name,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            singleTapPlay = prefs[Keys.SINGLE_TAP_PLAY] ?: false,
            animationSpeed = prefs[Keys.ANIMATION_SPEED] ?: 1.0f,
            trumpCutEffectEnabled = prefs[Keys.TRUMP_CUT_EFFECT] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            trumpCutSoundEnabled = prefs[Keys.TRUMP_CUT_SOUND] ?: true,
            animationIntensity = prefs[Keys.ANIMATION_INTENSITY] ?: 1.0f,
            reducedMotionEnabled = prefs[Keys.REDUCED_MOTION] ?: false,
            enableNers = prefs[Keys.ENABLE_NERS] ?: false,
            enableAceNers = prefs[Keys.ENABLE_ACE_NERS] ?: false,
            enableSers = prefs[Keys.ENABLE_SERS] ?: false
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun updatePlayerName(name: String) {
        val clean = name.take(20)
        context.hokmSettingsDataStore.edit { it[Keys.PLAYER_NAME] = if (clean.isBlank()) "" else clean }
    }

    suspend fun updateAvatarId(id: Int) {
        context.hokmSettingsDataStore.edit { it[Keys.AVATAR_ID] = id }
    }

    suspend fun updateCustomAvatarPath(path: String?) {
        context.hokmSettingsDataStore.edit {
            if (path.isNullOrBlank()) it.remove(Keys.CUSTOM_AVATAR_PATH)
            else it[Keys.CUSTOM_AVATAR_PATH] = path
        }
    }

    suspend fun updateDifficulty(difficulty: Difficulty) {
        context.hokmSettingsDataStore.edit { it[Keys.DIFFICULTY] = difficulty.name }
    }

    suspend fun updateTargetMatchPoints(points: Int) {
        context.hokmSettingsDataStore.edit { it[Keys.TARGET_POINTS] = points.coerceIn(3, 11) }
    }

    suspend fun updateTableTheme(theme: TableTheme) {
        context.hokmSettingsDataStore.edit { it[Keys.TABLE_THEME] = theme.name }
    }

    suspend fun updateCardTheme(theme: CardTheme) {
        context.hokmSettingsDataStore.edit { it[Keys.CARD_THEME] = theme.name }
    }

    suspend fun updateCardBackTheme(theme: CardBackTheme) {
        context.hokmSettingsDataStore.edit { it[Keys.CARD_BACK_THEME] = theme.name }
    }

    suspend fun resetAppearanceDefaults() {
        context.hokmSettingsDataStore.edit {
            it[Keys.TABLE_THEME] = TableTheme.EMERALD_VELVET.name
            it[Keys.CARD_THEME] = CardTheme.CLASSIC_STANDARD.name
            it[Keys.CARD_BACK_THEME] = CardBackTheme.DEFAULT.name
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setSingleTapPlay(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.SINGLE_TAP_PLAY] = enabled }
    }

    suspend fun updateAnimationSpeed(speed: Float) {
        context.hokmSettingsDataStore.edit { it[Keys.ANIMATION_SPEED] = speed.coerceIn(0.7f, 1.5f) }
    }

    suspend fun setTrumpCutEffectEnabled(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.TRUMP_CUT_EFFECT] = enabled }
    }

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setTrumpCutSoundEnabled(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.TRUMP_CUT_SOUND] = enabled }
    }

    suspend fun updateAnimationIntensity(intensity: Float) {
        context.hokmSettingsDataStore.edit { it[Keys.ANIMATION_INTENSITY] = intensity.coerceIn(0.4f, 1.5f) }
    }

    suspend fun setReducedMotionEnabled(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setEnableNers(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.ENABLE_NERS] = enabled }
    }

    suspend fun setEnableAceNers(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.ENABLE_ACE_NERS] = enabled }
    }

    suspend fun setEnableSers(enabled: Boolean) {
        context.hokmSettingsDataStore.edit { it[Keys.ENABLE_SERS] = enabled }
    }
}
