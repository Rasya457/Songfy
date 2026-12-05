package com.metrolist.music.ui.screens.equalizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.music.eq.EqualizerService
import com.metrolist.music.eq.data.EQProfileRepository
import com.metrolist.music.eq.data.FilterType
import com.metrolist.music.eq.data.ParametricEQBand
import com.metrolist.music.eq.data.ParametricEQParser
import com.metrolist.music.eq.data.SavedEQProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * ViewModel for EQ Screen.
 * Supports real-time 10-Band EQ, Presets, Tone Control, Preamp, and Parametric/AutoEQ profiles
 * powered by Songfy's Biquad DSP EqualizerService.
 */
@HiltViewModel
class EQViewModel @Inject constructor(
    private val eqProfileRepository: EQProfileRepository,
    private val equalizerService: EqualizerService,
) : ViewModel() {

    companion object {
        const val TEN_BAND_PROFILE_ID = "songfy_10band_custom"
        val TEN_BAND_FREQUENCIES = listOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
        val TEN_BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    }

    private val _state = MutableStateFlow(EQState())
    val state: StateFlow<EQState> = _state.asStateFlow()
    private var persistJob: Job? = null
    private var hasHydratedInitialTenBand = false

    init {
        loadProfiles()
    }

    private fun loadProfiles() {
        viewModelScope.launch {
            eqProfileRepository.profiles.collect { _ ->
                val sortedProfiles = eqProfileRepository.getSortedProfiles()
                val saved10Band = sortedProfiles.find { it.id == TEN_BAND_PROFILE_ID }
                _state.update { current ->
                    val gains = if (!hasHydratedInitialTenBand && saved10Band != null && saved10Band.bands.size == 10) {
                        hasHydratedInitialTenBand = true
                        saved10Band.bands.map { it.gain.toFloat().coerceIn(-12f, 12f) }
                    } else {
                        current.bandGains
                    }
                    current.copy(
                        profiles = sortedProfiles,
                        bandGains = gains,
                    )
                }
            }
        }

        viewModelScope.launch {
            eqProfileRepository.activeProfile.collect { activeProfile ->
                _state.update { current ->
                    if (activeProfile == null) {
                        current.copy(
                            activeProfileId = null,
                            eqEnabled = false,
                            activeBands = emptyList(),
                        )
                    } else if (activeProfile.id == TEN_BAND_PROFILE_ID && activeProfile.bands.size == 10) {
                        // Ignore echo from our own debounced save so rapid preset/slider taps are never reverted
                        if (hasHydratedInitialTenBand && current.activeProfileId == TEN_BAND_PROFILE_ID) {
                            current
                        } else {
                            hasHydratedInitialTenBand = true
                            val loadedGains = activeProfile.bands.map { it.gain.toFloat().coerceIn(-12f, 12f) }
                            current.copy(
                                activeProfileId = activeProfile.id,
                                eqEnabled = true,
                                bandGains = loadedGains,
                                preampDb = activeProfile.preamp.toFloat().coerceIn(-12f, 6f),
                                selectedPreset = detectPreset(loadedGains),
                                activeBands = activeProfile.bands,
                            )
                        }
                    } else {
                        current.copy(
                            activeProfileId = activeProfile.id,
                            eqEnabled = true,
                            preampDb = activeProfile.preamp.toFloat().coerceIn(-12f, 6f),
                            activeBands = activeProfile.bands,
                        )
                    }
                }
            }
        }
    }

    private fun detectPreset(gains: List<Float>): EqPreset {
        return EqPreset.entries.firstOrNull { preset ->
            preset != EqPreset.CUSTOM && preset.gains.size == gains.size &&
                preset.gains.zip(gains).all { (a, b) -> kotlin.math.abs(a - b) < 0.25f }
        } ?: EqPreset.CUSTOM
    }

    private fun buildTenBandProfile(gains: List<Float>, preampDb: Float): SavedEQProfile {
        val bands = TEN_BAND_FREQUENCIES.mapIndexed { idx, freq ->
            ParametricEQBand(
                frequency = freq,
                gain = gains.getOrElse(idx) { 0f }.toDouble(),
                q = 1.41,
                filterType = FilterType.PK,
                enabled = true,
            )
        }
        return SavedEQProfile(
            id = TEN_BAND_PROFILE_ID,
            name = "10-Band EQ",
            deviceModel = "Songfy Biquad DSP",
            bands = bands,
            preamp = preampDb.toDouble(),
            source = "10-Band",
            isCustom = false,
            isActive = true,
        )
    }

    fun toggleEq(enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                equalizerService.disable()
                eqProfileRepository.setActiveProfile(null)
                _state.update { it.copy(eqEnabled = false, activeProfileId = null) }
            } else {
                val s = _state.value
                val existingExternal = s.profiles.find { it.id == s.activeProfileId && it.id != TEN_BAND_PROFILE_ID }
                if (existingExternal != null) {
                    applyAndActivate(existingExternal)
                } else {
                    val profile = buildTenBandProfile(s.bandGains, s.preampDb)
                    applyAndSaveTenBand(profile)
                }
            }
        }
    }

    fun updateBandGain(index: Int, gainDb: Float) {
        val clamped = ((gainDb.coerceIn(-12f, 12f) * 2f).roundToInt()) / 2f
        val newGains = _state.value.bandGains.toMutableList().apply {
            if (index in indices) this[index] = clamped
        }
        val profile = buildTenBandProfile(newGains, _state.value.preampDb)
        _state.update {
            it.copy(
                eqEnabled = true,
                bandGains = newGains,
                selectedPreset = detectPreset(newGains),
                activeProfileId = TEN_BAND_PROFILE_ID,
                activeBands = profile.bands,
            )
        }
        applyTenBandImmediately(profile)
    }

    fun applyPreset(preset: EqPreset) {
        hasHydratedInitialTenBand = true
        val newGains = if (preset == EqPreset.CUSTOM) _state.value.bandGains else preset.gains
        val profile = buildTenBandProfile(newGains, _state.value.preampDb)
        _state.update {
            it.copy(
                eqEnabled = true,
                bandGains = newGains,
                selectedPreset = preset,
                bassTone = 0f,
                vocalTone = 0f,
                trebleTone = 0f,
                activeProfileId = TEN_BAND_PROFILE_ID,
                activeBands = profile.bands,
            )
        }
        applyTenBandImmediately(profile)
    }

    fun updateTone(bass: Float = _state.value.bassTone, vocal: Float = _state.value.vocalTone, treble: Float = _state.value.trebleTone) {
        val b = bass.coerceIn(-6f, 6f)
        val v = vocal.coerceIn(-6f, 6f)
        val t = treble.coerceIn(-6f, 6f)
        // Smoothly map Bass (31-125 Hz), Vocal (250-2k Hz), and Treble (4k-16k Hz) into 10-band gains
        val newGains = listOf(
            (b * 1.0f),
            (b * 0.9f),
            (b * 0.6f),
            (v * 0.5f),
            (v * 0.9f),
            (v * 1.0f),
            (v * 0.6f),
            (t * 0.7f),
            (t * 0.95f),
            (t * 1.0f),
        ).map { ((it.coerceIn(-12f, 12f) * 2f).roundToInt()) / 2f }

        val profile = buildTenBandProfile(newGains, _state.value.preampDb)
        _state.update {
            it.copy(
                eqEnabled = true,
                bassTone = b,
                vocalTone = v,
                trebleTone = t,
                bandGains = newGains,
                selectedPreset = detectPreset(newGains),
                activeProfileId = TEN_BAND_PROFILE_ID,
                activeBands = profile.bands,
            )
        }
        applyTenBandImmediately(profile)
    }

    fun updatePreamp(preampDb: Float) {
        val clamped = ((preampDb.coerceIn(-12f, 6f) * 10f).roundToInt()) / 10f
        val s = _state.value
        val activeExternal = s.profiles.find { it.id == s.activeProfileId && it.id != TEN_BAND_PROFILE_ID }
        if (activeExternal != null) {
            val updated = activeExternal.copy(preamp = clamped.toDouble())
            _state.update { it.copy(preampDb = clamped, eqEnabled = true) }
            applyTenBandImmediately(updated)
        } else {
            val profile = buildTenBandProfile(s.bandGains, clamped)
            _state.update {
                it.copy(
                    preampDb = clamped,
                    eqEnabled = true,
                    activeProfileId = TEN_BAND_PROFILE_ID,
                    activeBands = profile.bands,
                )
            }
            applyTenBandImmediately(profile)
        }
    }

    fun autoPreamp() {
        val bands = _state.value.activeBands.ifEmpty {
            buildTenBandProfile(_state.value.bandGains, 0f).bands
        }
        val maxBoost = bands.filter { it.enabled }.maxOfOrNull { it.gain } ?: 0.0
        val recommended = (-maxBoost.coerceAtLeast(0.0)).coerceIn(-12.0, 0.0).toFloat()
        updatePreamp(recommended)
    }

    fun resetTenBand() {
        val profile = buildTenBandProfile(EqPreset.FLAT.gains, 0f)
        _state.update {
            it.copy(
                bandGains = EqPreset.FLAT.gains,
                preampDb = 0f,
                selectedPreset = EqPreset.FLAT,
                bassTone = 0f,
                vocalTone = 0f,
                trebleTone = 0f,
                activeBands = profile.bands,
            )
        }
        if (_state.value.eqEnabled) {
            viewModelScope.launch { applyAndSaveTenBand(profile) }
        }
    }

    private fun applyTenBandImmediately(profile: SavedEQProfile) {
        hasHydratedInitialTenBand = true
        // Apply to audio DSP synchronously FIRST so preset/slider taps have zero disk-I/O latency
        val result = equalizerService.applyProfile(profile)
        result.onFailure { e ->
            _state.update { it.copy(error = e.message ?: "Unknown error") }
        }
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(250)
            // Always persist the latest state so an older coroutine can never overwrite a newer preset
            val latest = _state.value
            val latestProfile = if (profile.id == TEN_BAND_PROFILE_ID) {
                buildTenBandProfile(latest.bandGains, latest.preampDb)
            } else {
                profile
            }
            eqProfileRepository.saveProfile(latestProfile)
            eqProfileRepository.setActiveProfile(latestProfile.id)
        }
    }

    private suspend fun applyAndSaveTenBand(profile: SavedEQProfile) {
        applyTenBandImmediately(profile)
    }

    private suspend fun applyAndActivate(profile: SavedEQProfile) {
        val result = equalizerService.applyProfile(profile)
        result.onSuccess {
            eqProfileRepository.setActiveProfile(profile.id)
        }.onFailure { e ->
            _state.update { it.copy(error = e.message ?: "Unknown error") }
        }
    }

    /**
     * Select and apply an EQ profile
     * Pass null to disable EQ
     */
    fun selectProfile(profileId: String?) {
        viewModelScope.launch {
            if (profileId == null) {
                equalizerService.disable()
                eqProfileRepository.setActiveProfile(null)
            } else {
                val profile = _state.value.profiles.find { it.id == profileId }
                if (profile != null) {
                    applyAndActivate(profile)
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            eqProfileRepository.deleteProfile(profileId)
        }
    }

    fun importCustomProfile(
        fileName: String,
        inputStream: InputStream,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val content = inputStream.bufferedReader().use { it.readText() }
                inputStream.close()

                val parametricEQ = ParametricEQParser.parseText(content)
                val validationErrors = ParametricEQParser.validate(parametricEQ)
                if (validationErrors.isNotEmpty()) {
                    onError(Exception("Invalid EQ file: ${validationErrors.first()}"))
                    return@launch
                }

                val profileName = fileName.removeSuffix(".txt")
                eqProfileRepository.importCustomProfile(profileName, parametricEQ)

                _state.update { it.copy(importStatus = "Successfully imported $profileName") }
                onSuccess()
            } catch (e: Exception) {
                onError(Exception("Failed to import EQ profile: ${e.message}"))
            }
        }
    }
}
