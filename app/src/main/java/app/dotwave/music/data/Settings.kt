package app.dotwave.music.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "dotwave_settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class StreamQuality(val label: String) { HIGH("High"), DATA_SAVER("Data saver") }

data class AppSettings(
    val loaded: Boolean = false,
    val onboarded: Boolean = false,
    val theme: ThemeMode = ThemeMode.DARK,
    val offlineMode: Boolean = false,
    val phoneMusic: Boolean = true,
    val freeMusic: Boolean = true,
    val audius: Boolean = true,
    val jamendo: Boolean = true,
    val jamendoClientId: String = "",
    val spotify: Boolean = false,
    val quality: StreamQuality = StreamQuality.HIGH,
    val sleepMinutes: Int = 30,
    val glyphSync: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPreset: String = "Flat",
    val eqBands: String = "",
    val userName: String = "",
    /** Playback speed, 0.5–2.0. */
    val speed: Float = 1f,
    /** Pitch shift in semitones, -6..+6. */
    val pitchSemitones: Int = 0,
)

class SettingsStore(private val context: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val theme = stringPreferencesKey("theme")
        val offline = booleanPreferencesKey("offline")
        val phone = booleanPreferencesKey("phone")
        val free = booleanPreferencesKey("free")
        val audius = booleanPreferencesKey("audius")
        val jamendo = booleanPreferencesKey("jamendo")
        val jamendoId = stringPreferencesKey("jamendo_id")
        val spotify = booleanPreferencesKey("spotify")
        val quality = stringPreferencesKey("quality")
        val sleep = intPreferencesKey("sleep")
        val glyph = booleanPreferencesKey("glyph")
        val eqOn = booleanPreferencesKey("eq_on")
        val eqPreset = stringPreferencesKey("eq_preset")
        val eqBands = stringPreferencesKey("eq_bands")
        val name = stringPreferencesKey("name")
        val speed = androidx.datastore.preferences.core.floatPreferencesKey("speed")
        val pitch = intPreferencesKey("pitch")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p: Preferences ->
        AppSettings(
            loaded = true,
            onboarded = p[K.onboarded] ?: false,
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
            offlineMode = p[K.offline] ?: false,
            phoneMusic = p[K.phone] ?: true,
            freeMusic = p[K.free] ?: true,
            audius = p[K.audius] ?: true,
            jamendo = p[K.jamendo] ?: true,
            jamendoClientId = p[K.jamendoId] ?: "",
            spotify = p[K.spotify] ?: false,
            quality = p[K.quality]?.let { runCatching { StreamQuality.valueOf(it) }.getOrNull() } ?: StreamQuality.HIGH,
            sleepMinutes = p[K.sleep] ?: 30,
            glyphSync = p[K.glyph] ?: true,
            eqEnabled = p[K.eqOn] ?: false,
            eqPreset = p[K.eqPreset] ?: "Flat",
            eqBands = p[K.eqBands] ?: "",
            userName = p[K.name] ?: "",
            speed = (p[K.speed] ?: 1f).coerceIn(.5f, 2f),
            pitchSemitones = (p[K.pitch] ?: 0).coerceIn(-6, 6),
        )
    }

    suspend fun setOnboarded(v: Boolean) = context.dataStore.edit { it[K.onboarded] = v }
    suspend fun setTheme(v: ThemeMode) = context.dataStore.edit { it[K.theme] = v.name }
    suspend fun setOffline(v: Boolean) = context.dataStore.edit { it[K.offline] = v }
    suspend fun setPhoneMusic(v: Boolean) = context.dataStore.edit { it[K.phone] = v }
    suspend fun setFreeMusic(v: Boolean) = context.dataStore.edit { it[K.free] = v }
    suspend fun setAudius(v: Boolean) = context.dataStore.edit { it[K.audius] = v }
    suspend fun setJamendo(v: Boolean) = context.dataStore.edit { it[K.jamendo] = v }
    suspend fun setJamendoClientId(v: String) = context.dataStore.edit { it[K.jamendoId] = v.trim() }
    suspend fun setSpotify(v: Boolean) = context.dataStore.edit { it[K.spotify] = v }
    suspend fun setQuality(v: StreamQuality) = context.dataStore.edit { it[K.quality] = v.name }
    suspend fun setSleepMinutes(v: Int) = context.dataStore.edit { it[K.sleep] = v }
    suspend fun setGlyph(v: Boolean) = context.dataStore.edit { it[K.glyph] = v }
    suspend fun setEq(enabled: Boolean, preset: String, bands: String) = context.dataStore.edit {
        it[K.eqOn] = enabled; it[K.eqPreset] = preset; it[K.eqBands] = bands
    }
    suspend fun setSpeed(v: Float) = context.dataStore.edit { it[K.speed] = v.coerceIn(.5f, 2f) }
    suspend fun setPitch(v: Int) = context.dataStore.edit { it[K.pitch] = v.coerceIn(-6, 6) }
    suspend fun setUserName(v: String) = context.dataStore.edit { it[K.name] = v.trim() }
}
