/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.music.constants.SliderStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSliderTrack(
    sliderState: SliderState,
    modifier: Modifier = Modifier,
    colors: SliderColors = SliderDefaults.colors(),
    trackHeight: Dp = 10.dp
) {
    val inactiveTrackColor = colors.inactiveTrackColor
    val activeTrackColor = colors.activeTrackColor
    val inactiveTickColor = colors.inactiveTickColor
    val activeTickColor = colors.activeTickColor
    val valueRange = sliderState.trackRange
    Canvas(
        modifier
            .fillMaxWidth()
            .height(trackHeight)
    ) {
        drawTrack(
            stepsToTickFractions(sliderState.steps),
            0f,
            calcFraction(
                valueRange.start,
                valueRange.endInclusive,
                sliderState.value.coerceIn(valueRange.start, valueRange.endInclusive)
            ),
            inactiveTrackColor,
            activeTrackColor,
            inactiveTickColor,
            activeTickColor,
            trackHeight
        )
    }
}

private fun DrawScope.drawTrack(
    tickFractions: FloatArray,
    activeRangeStart: Float,
    activeRangeEnd: Float,
    inactiveTrackColor: Color,
    activeTrackColor: Color,
    inactiveTickColor: Color,
    activeTickColor: Color,
    trackHeight: Dp = 2.dp
) {
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val sliderLeft = Offset(0f, center.y)
    val sliderRight = Offset(size.width, center.y)
    val sliderStart = if (isRtl) sliderRight else sliderLeft
    val sliderEnd = if (isRtl) sliderLeft else sliderRight
    val tickSize = 2.0.dp.toPx()
    val trackStrokeWidth = trackHeight.toPx()
    drawLine(
        inactiveTrackColor,
        sliderStart,
        sliderEnd,
        trackStrokeWidth,
        StrokeCap.Round
    )
    val sliderValueEnd = Offset(
        sliderStart.x +
                (sliderEnd.x - sliderStart.x) * activeRangeEnd,
        center.y
    )
    val sliderValueStart = Offset(
        sliderStart.x +
                (sliderEnd.x - sliderStart.x) * activeRangeStart,
        center.y
    )
    drawLine(
        activeTrackColor,
        sliderValueStart,
        sliderValueEnd,
        trackStrokeWidth,
        StrokeCap.Round
    )
    for (tick in tickFractions) {
        val outsideFraction = tick > activeRangeEnd || tick < activeRangeStart
        drawCircle(
            color = if (outsideFraction) inactiveTickColor else activeTickColor,
            center = Offset(lerp(sliderStart, sliderEnd, tick).x, center.y),
            radius = tickSize / 2f
        )
    }
}

private fun stepsToTickFractions(steps: Int): FloatArray {
    return if (steps == 0) floatArrayOf() else FloatArray(steps + 2) { it.toFloat() / (steps + 1) }
}

private fun calcFraction(a: Float, b: Float, pos: Float) =
    (if (b - a == 0f) 0f else (pos - a) / (b - a)).coerceIn(0f, 1f)

/**
 * Renders the additional seekbar styles (Capsule, Line, Waveform, New Bar) using Material 3's
 * Slider gesture/accessibility handling with custom track and thumb rendering.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongfyStyledSlider(
    style: SliderStyle,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SliderColors = SliderDefaults.colors(),
) {
    val coerced = value.coerceIn(valueRange.start, valueRange.endInclusive.coerceAtLeast(valueRange.start))
    val sliderState = remember(valueRange) {
        SliderState(value = coerced, trackRange = valueRange)
    }
    sliderState.value = coerced

    Slider(
        state = sliderState,
        enabled = enabled,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        modifier = modifier,
        thumb = {
            when (style) {
                SliderStyle.CAPSULE -> Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.thumbColor),
                )
                SliderStyle.LINE -> Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colors.thumbColor),
                )
                else -> Spacer(modifier = Modifier.size(0.dp))
            }
        },
        track = { state ->
            when (style) {
                SliderStyle.CAPSULE -> PlayerSliderTrack(
                    sliderState = state,
                    colors = colors,
                    trackHeight = 3.dp,
                )
                SliderStyle.LINE -> PlayerSliderTrack(
                    sliderState = state,
                    colors = colors,
                    trackHeight = 2.5.dp,
                )
                SliderStyle.NEW_BAR -> PlayerSliderTrack(
                    sliderState = state,
                    colors = colors,
                    trackHeight = 4.dp,
                )
                SliderStyle.WAVEFORM -> WaveformSliderTrack(
                    sliderState = state,
                    colors = colors,
                )
                else -> PlayerSliderTrack(
                    sliderState = state,
                    colors = colors,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WaveformSliderTrack(
    sliderState: SliderState,
    colors: SliderColors,
    modifier: Modifier = Modifier,
    trackHeight: Dp = 30.dp,
) {
    val activeColor = colors.activeTrackColor
    val inactiveColor = colors.inactiveTrackColor
    val valueRange = sliderState.trackRange
    val fraction = calcFraction(
        valueRange.start,
        valueRange.endInclusive,
        sliderState.value.coerceIn(valueRange.start, valueRange.endInclusive),
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight),
    ) {
        val barWidth = 2.2.dp.toPx()
        val gap = 1.8.dp.toPx()
        val step = barWidth + gap
        val count = ((size.width + gap) / step).toInt().coerceAtLeast(1)
        val totalUsed = count * step - gap
        val startX = (size.width - totalUsed) / 2f + barWidth / 2f
        val maxHalfHeight = (size.height - barWidth) / 2f
        val minHalfHeight = 1.5.dp.toPx()
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val playheadX = if (isRtl) size.width * (1f - fraction) else size.width * fraction

        fun drawBars(color: Color) {
            for (i in 0 until count) {
                val t = if (count <= 1) 0.5f else i.toFloat() / (count - 1)
                val x = startX + i * step
                val edgeEnvelope = sin(t * PI).toFloat()
                val wave = 0.28f +
                    0.34f * abs(sin(t * 19f + 0.5f)) +
                    0.24f * abs(cos(t * 43f + 1.3f)) +
                    0.14f * abs(sin(t * 71f + 2.1f))
                val amplitude = (0.14f + 0.86f * edgeEnvelope * wave).coerceIn(0.12f, 1f)
                val halfH = minHalfHeight + (maxHalfHeight - minHalfHeight) * amplitude
                drawLine(
                    color = color,
                    start = Offset(x, center.y - halfH),
                    end = Offset(x, center.y + halfH),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Draw inactive waveform first, then clip exact playhead pixel for silky-smooth sub-bar progress
        drawBars(inactiveColor)
        if (isRtl) {
            clipRect(left = playheadX, top = 0f, right = size.width, bottom = size.height) {
                drawBars(activeColor)
            }
        } else {
            clipRect(left = 0f, top = 0f, right = playheadX, bottom = size.height) {
                drawBars(activeColor)
            }
        }
    }
}
