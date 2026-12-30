package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.KeystoreCryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "smp_studio_settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class AccentPreset(val label: String) {
    SMP_NEON("SMP Neon"),
    CYAN_VIOLET("Cyber Cyan"),
    EMERALD_TEAL("Aurora Emerald"),
    AMBER_ROSE("Solaris Rose"),
    NEON_BLUE("Electric Cobalt"),
    DYNAMIC("Material Dynamic")
}

enum class AnimationIntensity(val label: String, val speedMultiplier: Float) {
    LOW("Slow", 0.55f),
    MEDIUM("Normal", 1.0f),
    HIGH("Fast", 1.45f)
}

enum class NeonGlowLevel(val label: String, val intensity: Float) {
    LOW("Low", 0.55f),
    MEDIUM("Medium", 1.0f),
    HIGH("High", 1.4f);

    companion object {
        fun fromIntensity(value: Float): NeonGlowLevel = when {
            value < 0.78f -> LOW
            value > 1.2f -> HIGH
            else -> MEDIUM
        }
    }
}

enum class FontSizePreset(val label: String, val scale: Float) {
    SMALL("Compact", 0.90f),
    NORMAL("Default", 1.0f),
    LARGE("Large", 1.15f)
}

data class StudioSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.SMP_NEON,
    val animationsEnabled: Boolean = true,
    val animationIntensity: AnimationIntensity = AnimationIntensity.MEDIUM,
    val backgroundEffectsEnabled: Boolean = true,
    val particleEffectsEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val neonIntensity: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
    val fontSizePreset: FontSizePreset = FontSizePreset.NORMAL,
    val autoScrollEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val appLockEnabled: Boolean = false,
    val appLockPin: String = "",
    val appLanguageTag: String = "en-US",
    val guestModeEnabled: Boolean = false,
    val activeProviderId: String = "firebase_gemini",
    val activeModelId: String = "gemini-4-hydrogen",
    val streamingEnabled: Boolean = true,
    val systemPrompt: String = "You are SMP AI Studio, a brilliant, concise, and helpful AI assistant built by Sanjoy Tech.",
    val voiceLanguageTag: String = "en-US",
    val voiceSpeechRate: Float = 1.0f,
    val voicePitch: Float = 1.0f
)

class AppSettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val ANIMATION_INTENSITY = stringPreferencesKey("animation_intensity")
        val BACKGROUND_EFFECTS = booleanPreferencesKey("background_effects_enabled")
        val PARTICLE_EFFECTS = booleanPreferencesKey("particle_effects_enabled")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val NEON_INTENSITY = floatPreferencesKey("neon_intensity")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val FONT_SIZE_PRESET = stringPreferencesKey("font_size_preset")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_ENC = stringPreferencesKey("app_lock_pin_enc")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val ACTIVE_PROVIDER_ID = stringPreferencesKey("active_provider_id")
        val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
        val STREAMING_ENABLED = booleanPreferencesKey("streaming_enabled")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val VOICE_LANG = stringPreferencesKey("voice_lang")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val encryptedPin = prefs[Keys.APP_LOCK_PIN_ENC].orEmpty()
        val decodedPin = if (encryptedPin.isNotBlank()) KeystoreCryptoManager.decrypt(encryptedPin) else ""
        StudioSettings(
            themeMode = enumSafe(prefs[Keys.THEME_MODE], ThemeMode.DARK),
            accentPreset = enumSafe(prefs[Keys.ACCENT_PRESET], AccentPreset.SMP_NEON),
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            animationIntensity = enumSafe(prefs[Keys.ANIMATION_INTENSITY], AnimationIntensity.MEDIUM),
            backgroundEffectsEnabled = prefs[Keys.BACKGROUND_EFFECTS] ?: true,
            particleEffectsEnabled = prefs[Keys.PARTICLE_EFFECTS] ?: true,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            neonIntensity = (prefs[Keys.NEON_INTENSITY] ?: 1.0f).coerceIn(0.3f, 1.5f),
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            fontSizePreset = enumSafe(prefs[Keys.FONT_SIZE_PRESET], FontSizePreset.NORMAL),
            autoScrollEnabled = prefs[Keys.AUTO_SCROLL] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            appLockEnabled = (prefs[Keys.APP_LOCK_ENABLED] ?: false) && decodedPin.isNotBlank(),
            appLockPin = decodedPin,
            appLanguageTag = prefs[Keys.APP_LANGUAGE] ?: "en-US",
            guestModeEnabled = prefs[Keys.GUEST_MODE] ?: false,
            activeProviderId = prefs[Keys.ACTIVE_PROVIDER_ID] ?: "firebase_gemini",
            activeModelId = prefs[Keys.ACTIVE_MODEL_ID] ?: "gemini-4-hydrogen",
            streamingEnabled = prefs[Keys.STREAMING_ENABLED] ?: true,
            systemPrompt = prefs[Keys.SYSTEM_PROMPT]
                ?: "You are SMP AI Studio, a brilliant, concise, and helpful AI assistant built by Sanjoy Tech.",
            voiceLanguageTag = prefs[Keys.VOICE_LANG] ?: "en-US",
            voiceSpeechRate = prefs[Keys.VOICE_RATE] ?: 1.0f,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f
        )
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateAccentPreset(preset: AccentPreset) {
        context.studioDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun updateAnimationsEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun updateAnimationIntensity(intensity: AnimationIntensity) {
        context.studioDataStore.edit { it[Keys.ANIMATION_INTENSITY] = intensity.name }
    }

    suspend fun updateBackgroundEffectsEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.BACKGROUND_EFFECTS] = enabled }
    }

    suspend fun updateParticleEffectsEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.PARTICLE_EFFECTS] = enabled }
    }

    suspend fun updateReduceMotion(reduce: Boolean) {
        context.studioDataStore.edit { it[Keys.REDUCE_MOTION] = reduce }
    }

    suspend fun updateNeonIntensity(intensity: Float) {
        context.studioDataStore.edit { it[Keys.NEON_INTENSITY] = intensity.coerceIn(0.3f, 1.5f) }
    }

    suspend fun updateHapticsEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun updateFontSizePreset(preset: FontSizePreset) {
        context.studioDataStore.edit { it[Keys.FONT_SIZE_PRESET] = preset.name }
    }

    suspend fun updateAutoScroll(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_SCROLL] = enabled }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun updateAppLock(enabled: Boolean, pin: String? = null) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
            if (pin != null) {
                prefs[Keys.APP_LOCK_PIN_ENC] = if (pin.isBlank()) "" else KeystoreCryptoManager.encrypt(pin)
            }
        }
    }

    suspend fun updateAppLanguage(langTag: String) {
        context.studioDataStore.edit { it[Keys.APP_LANGUAGE] = langTag }
    }

    suspend fun updateGuestMode(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.GUEST_MODE] = enabled }
    }

    suspend fun updateActiveProviderAndModel(providerId: String, modelId: String) {
        context.studioDataStore.edit {
            it[Keys.ACTIVE_PROVIDER_ID] = providerId
            it[Keys.ACTIVE_MODEL_ID] = modelId
        }
    }

    suspend fun updateStreamingEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.STREAMING_ENABLED] = enabled }
    }

    suspend fun updateSystemPrompt(prompt: String) {
        context.studioDataStore.edit { it[Keys.SYSTEM_PROMPT] = prompt }
    }

    suspend fun updateVoiceSettings(langTag: String, rate: Float, pitch: Float) {
        context.studioDataStore.edit {
            it[Keys.VOICE_LANG] = langTag
            it[Keys.VOICE_RATE] = rate
            it[Keys.VOICE_PITCH] = pitch
        }
    }

    private inline fun <reified T : Enum<T>> enumSafe(raw: String?, default: T): T {
        if (raw == null) return default
        return enumValues<T>().firstOrNull { it.name == raw } ?: default
    }
}
