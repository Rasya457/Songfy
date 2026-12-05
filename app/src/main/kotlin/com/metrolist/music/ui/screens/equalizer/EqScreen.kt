package com.metrolist.music.ui.screens.equalizer

import android.annotation.SuppressLint
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.metrolist.music.ui.component.SongfyIosSwitch as Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.music.LocalNavController
import com.metrolist.music.R
import com.metrolist.music.eq.data.FilterType
import com.metrolist.music.eq.data.ParametricEQBand
import com.metrolist.music.eq.data.SavedEQProfile
import com.metrolist.music.ui.component.LiquidGlassAlertDialog
import com.metrolist.music.ui.component.SettingsCardDark
import com.metrolist.music.ui.component.SettingsSectionLabel
import com.metrolist.music.ui.component.SettingsSubScreenScaffold
import com.metrolist.music.ui.component.SettingsTextPrimary
import com.metrolist.music.ui.component.SettingsTextSecondary
import timber.log.Timber
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Songfy Parametric EQ, 10-Band Equalizer & AutoEQ Screen.
 */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun EqScreen(
    viewModel: EQViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showError by remember { mutableStateOf<String?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 10-Band, 1 = AutoEQ, 2 = Profiles

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            try {
                val contentResolver = context.contentResolver
                var fileName = "custom_eq.txt"
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val displayNameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (displayNameIndex >= 0) {
                            val name = cursor.getString(displayNameIndex)
                            if (!name.isNullOrBlank()) fileName = name
                        }
                    }
                }
                val inputStream = contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    viewModel.importCustomProfile(
                        fileName = fileName,
                        inputStream = inputStream,
                        onSuccess = {
                            Timber.d("Custom EQ profile imported successfully: $fileName")
                        },
                        onError = { error ->
                            showError = context.getString(R.string.import_error_title) + ": " + error.message
                        },
                    )
                } else {
                    showError = context.getString(R.string.error_file_read)
                }
            } catch (e: Exception) {
                showError = context.getString(R.string.error_file_open, e.message)
            }
        }
    }

    val activeProfile = state.profiles.find { it.id == state.activeProfileId }
    val graphBands = remember(state.activeBands, state.bandGains, state.eqEnabled) {
        if (!state.eqEnabled) {
            emptyList()
        } else if (state.activeBands.isNotEmpty()) {
            state.activeBands
        } else {
            EQViewModel.TEN_BAND_FREQUENCIES.mapIndexed { idx, freq ->
                ParametricEQBand(
                    frequency = freq,
                    gain = state.bandGains.getOrElse(idx) { 0f }.toDouble(),
                    q = 1.41,
                    filterType = FilterType.PK,
                )
            }
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    val subtleSurface = MaterialTheme.colorScheme.surfaceContainerHigh

    SettingsSubScreenScaffold(
        title = stringResource(R.string.equalizer_header),
        navController = navController,
    ) {
        // ── 1. Master Parametric EQ + Frequency Response Card ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(SettingsCardDark)
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Switch(
                    checked = state.eqEnabled,
                    onCheckedChange = { viewModel.toggleEq(it) },
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Parametric EQ",
                        color = SettingsTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (state.eqEnabled) {
                            "Active: ${activeProfile?.name ?: state.selectedPreset.label} (Biquad DSP)"
                        } else {
                            "Off · Flat audio output"
                        },
                        color = SettingsTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { viewModel.resetTenBand() },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.refresh),
                        contentDescription = "Reset",
                        tint = SettingsTextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            EqFrequencyResponseGraph(
                bands = graphBands,
                preamp = if (state.eqEnabled) state.preampDb.toDouble() else 0.0,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)),
            )

            Spacer(Modifier.height(12.dp))

            // Biquad Preamp header + -, value, +, Auto
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Biquad Preamp",
                    color = SettingsTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(subtleSurface)
                            .clickable { viewModel.updatePreamp(state.preampDb - 0.5f) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("−", color = SettingsTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = String.format(Locale.US, "%+.1f dB", state.preampDb),
                        color = SettingsTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(subtleSurface)
                            .clickable { viewModel.updatePreamp(state.preampDb + 0.5f) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+", color = SettingsTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.22f))
                            .clickable { viewModel.autoPreamp() }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Auto",
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Slider(
                value = state.preampDb,
                onValueChange = { viewModel.updatePreamp(it) },
                valueRange = -12f..6f,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = SettingsTextSecondary.copy(alpha = 0.25f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(14.dp))

        // ── 2. Segmented Mode Tabs: 10-Band EQ | AutoEQ | Profiles ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SettingsCardDark)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val tabs = listOf("10-Band EQ", "AutoEQ", "Profiles")
            tabs.forEachIndexed { idx, title ->
                val active = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { selectedTab = idx }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        color = if (active) accent else SettingsTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (selectedTab) {
            // ── TAB 0: 10-Band Interactive Equalizer + Presets + Tone Control ──
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SettingsCardDark)
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "10-Band Equalizer",
                                color = SettingsTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Drag bands to tune frequency response",
                                color = SettingsTextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    TenBandEqualizerSliders(
                        gains = state.bandGains,
                        accent = accent,
                        onBandChange = { idx, gain -> viewModel.updateBandGain(idx, gain) },
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Presets Card (3x2 grid)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SettingsCardDark)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "Presets",
                        color = SettingsTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))

                    val presetRows = listOf(
                        listOf(EqPreset.BASS_BOOST, EqPreset.VOCAL_BOOST, EqPreset.TREBLE_BOOST),
                        listOf(EqPreset.FLAT, EqPreset.BASS_AND_TREBLE, EqPreset.CUSTOM),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presetRows.forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowPresets.forEach { preset ->
                                    val selected = state.selectedPreset == preset &&
                                        (state.activeProfileId == EQViewModel.TEN_BAND_PROFILE_ID || !state.eqEnabled)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (selected) accent.copy(alpha = 0.24f) else subtleSurface,
                                            )
                                            .border(
                                                width = if (selected) 1.dp else 0.dp,
                                                color = if (selected) accent else Color.Transparent,
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                            .clickable { viewModel.applyPreset(preset) }
                                            .padding(vertical = 10.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = preset.label,
                                            color = if (selected) accent else SettingsTextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Tone Control Card (Bass / Vocal / Treble)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SettingsCardDark)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "Tone Control",
                        color = SettingsTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))

                    ToneControlRow(
                        label = "Bass",
                        value = state.bassTone,
                        accent = accent,
                        onValueChange = { viewModel.updateTone(bass = it) },
                    )
                    ToneControlRow(
                        label = "Vocal",
                        value = state.vocalTone,
                        accent = accent,
                        onValueChange = { viewModel.updateTone(vocal = it) },
                    )
                    ToneControlRow(
                        label = "Treble",
                        value = state.trebleTone,
                        accent = accent,
                        onValueChange = { viewModel.updateTone(treble = it) },
                    )
                }
            }

            // ── TAB 1: AutoEQ (Headphone / IEM target curves) ──
            1 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SettingsCardDark)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "AutoEQ & Headphone Profiles",
                        color = SettingsTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Search IEM & headphone measurements from AutoEQ and apply precision Parametric EQ curves.",
                        color = SettingsTextSecondary,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { navController.navigate("eq_wizard") },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.discover_tune),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.eq_wizard),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                }

                val autoEqProfiles = state.profiles.filter { !it.isCustom && it.id != EQViewModel.TEN_BAND_PROFILE_ID }
                if (autoEqProfiles.isNotEmpty()) {
                    SettingsSectionLabel("Saved AutoEQ Profiles")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(SettingsCardDark),
                    ) {
                        autoEqProfiles.forEachIndexed { idx, profile ->
                            SavedEqProfileRow(
                                profile = profile,
                                isSelected = state.activeProfileId == profile.id,
                                accent = accent,
                                showDivider = idx < autoEqProfiles.lastIndex,
                                onSelect = { viewModel.selectProfile(profile.id) },
                                onDelete = { viewModel.deleteProfile(profile.id) },
                            )
                        }
                    }
                }
            }

            // ── TAB 2: Profiles & Import (.txt ParametricEQ) ──
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SettingsCardDark)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "Import Parametric EQ",
                        color = SettingsTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Import Equalizer APO / Squiglink ParametricEQ (.txt) files directly.",
                        color = SettingsTextSecondary,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { filePickerLauncher.launch("text/plain") },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.upload),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.import_from_file),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                }

                val customProfiles = state.profiles.filter { it.isCustom }
                if (customProfiles.isNotEmpty()) {
                    SettingsSectionLabel("Imported Profiles")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(SettingsCardDark),
                    ) {
                        customProfiles.forEachIndexed { idx, profile ->
                            SavedEqProfileRow(
                                profile = profile,
                                isSelected = state.activeProfileId == profile.id,
                                accent = accent,
                                showDivider = idx < customProfiles.lastIndex,
                                onSelect = { viewModel.selectProfile(profile.id) },
                                onDelete = { viewModel.deleteProfile(profile.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showError != null) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showError = null },
            title = { Text(stringResource(R.string.import_error_title)) },
            text = { Text(showError ?: "") },
            confirmButton = {
                TextButton(onClick = { showError = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    if (state.error != null) {
        LiquidGlassAlertDialog(
            onDismissRequest = { viewModel.clearError() },
            title = { Text(stringResource(R.string.error_title)) },
            text = { Text(stringResource(R.string.error_eq_apply_failed, state.error ?: "")) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearError() }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}

@Composable
private fun TenBandEqualizerSliders(
    gains: List<Float>,
    accent: Color,
    onBandChange: (Int, Float) -> Unit,
) {
    val sliderHeight = 148.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(sliderHeight),
    ) {
        // Connecting spline curve + shaded area behind the 10 band rails
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 10.dp),
        ) {
            val count = gains.size.coerceAtLeast(1)
            val colWidth = size.width / count
            val midY = size.height / 2f

            // Zero dB center reference line
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx(),
            )

            val points = gains.mapIndexed { i, db ->
                val x = colWidth * (i + 0.5f)
                val norm = ((12f - db.coerceIn(-12f, 12f)) / 24f).coerceIn(0f, 1f)
                Offset(x, norm * size.height)
            }

            if (points.size >= 2) {
                val strokePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(points.last().x, midY)
                    lineTo(points.first().x, midY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.04f)),
                    ),
                )
                drawPath(
                    path = strokePath,
                    color = accent.copy(alpha = 0.85f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        // 10 draggable vertical band tracks
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            gains.forEachIndexed { index, db ->
                var trackHeightPx by remember { mutableIntStateOf(1) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onSizeChanged { if (it.height > 0) trackHeightPx = it.height }
                        .pointerInput(index) {
                            detectTapGestures { offset ->
                                val frac = (offset.y / trackHeightPx.toFloat()).coerceIn(0f, 1f)
                                onBandChange(index, 12f - frac * 24f)
                            }
                        }
                        .pointerInput(index) {
                            detectVerticalDragGestures { change, _ ->
                                change.consume()
                                val frac = (change.position.y / trackHeightPx.toFloat()).coerceIn(0f, 1f)
                                onBandChange(index, 12f - frac * 24f)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    // Subtle vertical rail
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .padding(vertical = 10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f)),
                    )

                    // Pill handle positioned by dB
                    val norm = ((12f - db.coerceIn(-12f, 12f)) / 24f).coerceIn(0f, 1f)
                    val thumbOffsetFraction = (norm - 0.5f) * 0.84f
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cy = size.height / 2f + thumbOffsetFraction * size.height
                            val w = 18.dp.toPx()
                            val h = 11.dp.toPx()
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(size.width / 2f - w / 2f, cy - h / 2f),
                                size = androidx.compose.ui.geometry.Size(w, h),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f),
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(size.width / 2f - 3.5.dp.toPx(), cy),
                                end = Offset(size.width / 2f + 3.5.dp.toPx(), cy),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(6.dp))

    // Frequency labels + dB readout
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        EQViewModel.TEN_BAND_LABELS.forEachIndexed { idx, label ->
            val db = gains.getOrElse(idx) { 0f }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    color = SettingsTextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (db == 0f) "0" else String.format(Locale.US, "%+.0f", db),
                    color = if (db != 0f) accent else SettingsTextSecondary,
                    fontSize = 9.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ToneControlRow(
    label: String,
    value: Float,
    accent: Color,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = SettingsTextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(50.dp),
        )
        Slider(
            value = value,
            onValueChange = { onValueChange((it * 2f).roundToInt() / 2f) },
            valueRange = -6f..6f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SettingsTextSecondary.copy(alpha = 0.25f),
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = String.format(Locale.US, "%+.1f dB", value),
            color = SettingsTextPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(54.dp),
        )
    }
}

@Composable
private fun SavedEqProfileRow(
    profile: SavedEQProfile,
    isSelected: Boolean,
    accent: Color,
    showDivider: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (isSelected) accent else SettingsTextSecondary.copy(alpha = 0.3f)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.name,
                color = if (isSelected) accent else SettingsTextPrimary,
                fontSize = 14.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.band_count,
                    profile.bands.size,
                    profile.bands.size,
                ) + " · " + String.format(Locale.US, "Preamp %+.1f dB", profile.preamp),
                color = SettingsTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = { showDeleteConfirm = true },
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.delete),
                contentDescription = stringResource(R.string.delete_profile_desc),
                tint = SettingsTextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    if (showDivider) {
        HorizontalDivider(
            color = Color.White.copy(alpha = 0.08f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_profile_desc)) },
            text = { Text(stringResource(R.string.delete_profile_confirmation, profile.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
