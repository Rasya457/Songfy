package com.metrolist.music.ui.screens.equalizer

import com.metrolist.music.eq.data.ParametricEQBand
import com.metrolist.music.eq.data.SavedEQProfile

enum class EqPreset(val label: String, val gains: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("Bass Boost", listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f)),
    VOCAL_BOOST("Vocal Boost", listOf(-1f, -1f, 0f, 2f, 4f, 4.5f, 3f, 1f, 0f, -1f)),
    TREBLE_BOOST("Treble Boost", listOf(0f, 0f, 0f, 0f, 0f, 1f, 2.5f, 4f, 5f, 5.5f)),
    BASS_AND_TREBLE("Bass & Treble", listOf(5f, 4f, 2f, 0f, -1.5f, -1f, 1f, 3f, 4.5f, 5f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
}

/**
 * UI State for EQ Screen
 */
data class EQState(
    val profiles: List<SavedEQProfile> = emptyList(),
    val activeProfileId: String? = null,
    val eqEnabled: Boolean = false,
    val bandGains: List<Float> = EqPreset.FLAT.gains,
    val preampDb: Float = 0f,
    val selectedPreset: EqPreset = EqPreset.FLAT,
    val bassTone: Float = 0f,
    val vocalTone: Float = 0f,
    val trebleTone: Float = 0f,
    val activeBands: List<ParametricEQBand> = emptyList(),
    val importStatus: String? = null,
    val error: String? = null,
)
