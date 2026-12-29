package com.example.game.sim

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vectrDataStore by preferencesDataStore(name = "vectr_prefs")

data class PlayerStats(
    val bestScore: Int = 0,
    val bestWave: Int = 1,
    val totalKills: Int = 0,
    val totalHeadshots: Int = 0,
)

class PreferencesRepo(private val context: Context) {
    private object Keys {
        val BEST_SCORE = intPreferencesKey("best_score")
        val BEST_WAVE = intPreferencesKey("best_wave")
        val TOTAL_KILLS = intPreferencesKey("total_kills")
        val TOTAL_HEADSHOTS = intPreferencesKey("total_headshots")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val INVERT_Y = booleanPreferencesKey("invert_y")
        val AUTO_FIRE = booleanPreferencesKey("auto_fire")
        val AIM_ASSIST = booleanPreferencesKey("aim_assist")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val QUALITY = stringPreferencesKey("quality")
        val SELECTED_ARENA = stringPreferencesKey("selected_arena")
    }

    val statsFlow: Flow<PlayerStats> = context.vectrDataStore.data.map { prefs ->
        PlayerStats(
            bestScore = prefs[Keys.BEST_SCORE] ?: 0,
            bestWave = prefs[Keys.BEST_WAVE] ?: 1,
            totalKills = prefs[Keys.TOTAL_KILLS] ?: 0,
            totalHeadshots = prefs[Keys.TOTAL_HEADSHOTS] ?: 0,
        )
    }

    val settingsFlow: Flow<GameSettings> = context.vectrDataStore.data.map { prefs ->
        val qName = prefs[Keys.QUALITY] ?: GraphicsQuality.ULTRA.name
        val quality = runCatching { GraphicsQuality.valueOf(qName) }.getOrDefault(GraphicsQuality.ULTRA)
        GameSettings(
            sensitivity = prefs[Keys.SENSITIVITY] ?: 1.0f,
            invertY = prefs[Keys.INVERT_Y] ?: false,
            autoFire = prefs[Keys.AUTO_FIRE] ?: false,
            aimAssist = prefs[Keys.AIM_ASSIST] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            quality = quality,
        )
    }

    val selectedArenaFlow: Flow<ArenaId> = context.vectrDataStore.data.map { prefs ->
        val aName = prefs[Keys.SELECTED_ARENA] ?: ArenaId.BAZAAR.name
        runCatching { ArenaId.valueOf(aName) }.getOrDefault(ArenaId.BAZAAR)
    }

    suspend fun saveSettings(s: GameSettings) {
        context.vectrDataStore.edit { p ->
            p[Keys.SENSITIVITY] = s.sensitivity
            p[Keys.INVERT_Y] = s.invertY
            p[Keys.AUTO_FIRE] = s.autoFire
            p[Keys.AIM_ASSIST] = s.aimAssist
            p[Keys.SOUND_ENABLED] = s.soundEnabled
            p[Keys.QUALITY] = s.quality.name
        }
    }

    suspend fun saveArena(arena: ArenaId) {
        context.vectrDataStore.edit { p -> p[Keys.SELECTED_ARENA] = arena.name }
    }

    suspend fun recordMatchResult(score: Int, wave: Int, kills: Int, headshots: Int) {
        context.vectrDataStore.edit { p ->
            val prevScore = p[Keys.BEST_SCORE] ?: 0
            val prevWave = p[Keys.BEST_WAVE] ?: 1
            if (score > prevScore) p[Keys.BEST_SCORE] = score
            if (wave > prevWave) p[Keys.BEST_WAVE] = wave
            p[Keys.TOTAL_KILLS] = (p[Keys.TOTAL_KILLS] ?: 0) + kills
            p[Keys.TOTAL_HEADSHOTS] = (p[Keys.TOTAL_HEADSHOTS] ?: 0) + headshots
        }
    }
}
