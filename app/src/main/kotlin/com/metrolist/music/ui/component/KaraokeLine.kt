package com.metrolist.music.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.metrolist.music.lyrics.SyncLine
import com.metrolist.music.lyrics.SyncWord

// ─────────────────────────────────────────────────────────────────────────────
// Shared karaoke sweep & line-transition timing constants/helpers
// Used by both SyncedLyricsView (in-app) and LockScreenLyricsActivity.
// ─────────────────────────────────────────────────────────────────────────────

internal const val LYRIC_SWITCH_LEAD_MS = 140L
internal val LyricEasing = FastOutSlowInEasing
internal const val LYRIC_SETTLE_MS = 550
internal const val SCROLL_LEAD_MIN_MS = 620L
internal const val SCROLL_LEAD_MAX_MS = 840L

private val WHITESPACE_REGEX = Regex("\\s+")

/** Scroll duration = the silence between the previous line ending and this line starting. */
internal fun lyricScrollLead(lines: List<SyncLine>, activeIndex: Int): Int {
    val current = lines.getOrNull(activeIndex) ?: return SCROLL_LEAD_MIN_MS.toInt()
    val previous = lines.getOrNull(activeIndex - 1) ?: return SCROLL_LEAD_MIN_MS.toInt()
    return (current.startMs - previous.endMs)
        .coerceIn(SCROLL_LEAD_MIN_MS, SCROLL_LEAD_MAX_MS)
        .toInt()
}

/** Fast O(log N) binary search for the active lyric line at [posMs]. */
internal fun findActiveLyricIndex(lines: List<SyncLine>, posMs: Long): Int {
    if (lines.isEmpty() || lines.first().startMs < 0) return -1
    if (posMs < lines.first().startMs) return -1
    if (posMs >= lines.last().startMs) return lines.lastIndex

    var low = 0
    var high = lines.lastIndex
    while (low <= high) {
        val mid = (low + high).ushr(1)
        val line = lines[mid]
        val nextStart = lines.getOrNull(mid + 1)?.startMs ?: Long.MAX_VALUE

        when {
            posMs < line.startMs -> high = mid - 1
            posMs >= nextStart -> low = mid + 1
            else -> return mid
        }
    }
    return low.coerceIn(0, lines.lastIndex)
}

/** True for RTL / joined Indic scripts that cannot be word-split by whitespace. */
internal fun hasRtlOrJoinedIndic(text: String): Boolean {
    for (c in text) {
        val dir = Character.getDirectionality(c).toInt()
        if (dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT.toInt() ||
            dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC.toInt() ||
            c in '\u0900'..'\u0DFF'
        ) return true
    }
    return false
}

/** Builds effective karaoke word spans (word-synced directly, or gentle stagger for line-synced LRC). */
internal fun buildEffectiveKaraokeWords(line: SyncLine): List<SyncWord> {
    if (hasRtlOrJoinedIndic(line.text)) return emptyList()
    if (line.isWordSynced) return line.words
    if (line.startMs >= 0L && line.text.isNotBlank()) {
        val tokens = line.text.split(WHITESPACE_REGEX).filter { it.isNotBlank() }
        val wordDurationMs = 190L
        val wordStaggerMs = 36L
        return tokens.mapIndexed { wi, wText ->
            val wStart = line.startMs + wi * wordStaggerMs
            SyncWord(
                text = wText,
                startMs = wStart,
                endMs = wStart + wordDurationMs,
            )
        }
    }
    return emptyList()
}

private data class KaraokeWordSpan(
    val rowIndex: Int,
    val startX: Float,
    val endX: Float,
    val startMs: Long,
    val endMs: Long,
)

/**
 * Karaoke sweep Canvas for a single active lyric line.
 * Reads [positionProvider] inside the draw phase only — zero recomposition on ticks.
 * [dimAlpha] controls the base color of unsung text (default 0.28f matches in-app view).
 */
@Composable
fun KaraokeLine(
    text: String,
    words: List<SyncWord>,
    textStyle: TextStyle,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
    dimAlpha: Float = 0.28f,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Smoothly settle unsung dim alpha from adjacent line (0.45f) to focused dim (0.28f)
    // without dimming the active pure-white sweep.
    val dimAlphaAnim = remember(text) { Animatable(0.45f) }
    LaunchedEffect(text) {
        dimAlphaAnim.animateTo(dimAlpha, tween(durationMillis = 260, easing = FastOutSlowInEasing))
    }
    val featherTipMaxPx = with(density) { 6.dp.toPx() }

    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = constraints.maxWidth.coerceAtLeast(1)
        val layoutResult = remember(text, maxWidthPx, textStyle) {
            textMeasurer.measure(
                text = text,
                style = textStyle,
                constraints = Constraints(minWidth = maxWidthPx, maxWidth = maxWidthPx),
                softWrap = true,
            )
        }

        // Precompute word -> visual row X spans once whenever text/layout changes
        val spansByRow = remember(text, words, layoutResult) {
            val rows = Array(layoutResult.lineCount) { mutableListOf<KaraokeWordSpan>() }
            var cursor = 0
            for (word in words) {
                val token = word.text.trim()
                if (token.isEmpty()) continue
                val startChar = text.indexOf(token, startIndex = cursor, ignoreCase = true)
                if (startChar == -1) continue
                val endChar = (startChar + token.length).coerceAtMost(text.length)
                cursor = endChar

                val startRow = layoutResult.getLineForOffset(startChar)
                val endRow = layoutResult.getLineForOffset((endChar - 1).coerceAtLeast(startChar))
                for (r in startRow..endRow) {
                    val rowStartOffset = maxOf(startChar, layoutResult.getLineStart(r))
                    val rowEndOffset = minOf(endChar, layoutResult.getLineEnd(r, visibleEnd = true))
                    if (rowEndOffset <= rowStartOffset) continue
                    val sx = layoutResult.getHorizontalPosition(rowStartOffset, usePrimaryDirection = true)
                    val lastGlyphBox = layoutResult.getBoundingBox(rowEndOffset - 1)
                    val ex = maxOf(sx, lastGlyphBox.right)
                    val safeDuration = (word.endMs - word.startMs).coerceAtLeast(50L)
                    rows.getOrNull(r)?.add(
                        KaraokeWordSpan(
                            rowIndex = r,
                            startX = sx,
                            endX = ex,
                            startMs = word.startMs,
                            endMs = word.startMs + safeDuration,
                        )
                    )
                }
            }
            rows
        }

        val heightDp = with(density) { layoutResult.size.height.toDp() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp),
        ) {
            val pos = positionProvider()
            val dimColor = Color.White.copy(alpha = dimAlphaAnim.value)

            for (r in 0 until layoutResult.lineCount) {
                val rowTop = layoutResult.getLineTop(r)
                val rowBottom = layoutResult.getLineBottom(r)
                val rowSpans = spansByRow[r]

                // Draw full dim base for this row first
                clipRect(left = 0f, top = rowTop - 2f, right = size.width, bottom = rowBottom + 2f) {
                    drawText(textLayoutResult = layoutResult, color = dimColor)
                }

                if (rowSpans.isEmpty()) continue

                val firstSpan = rowSpans.first()
                val lastSpan = rowSpans.last()

                when {
                    pos <= firstSpan.startMs -> { /* base dim already drawn */ }

                    pos >= lastSpan.endMs -> {
                        clipRect(left = 0f, top = rowTop - 2f, right = size.width, bottom = rowBottom + 2f) {
                            drawText(textLayoutResult = layoutResult, color = Color.White)
                        }
                    }

                    else -> {
                        for (span in rowSpans) {
                            if (pos >= span.endMs) {
                                clipRect(left = span.startX, top = rowTop - 2f, right = span.endX, bottom = rowBottom + 2f) {
                                    drawText(textLayoutResult = layoutResult, color = Color.White)
                                }
                            } else if (pos > span.startMs) {
                                val raw = ((pos - span.startMs).toFloat() / (span.endMs - span.startMs).toFloat())
                                    .coerceIn(0f, 1f)
                                val smooth = raw * raw * (3f - 2f * raw)
                                val spanWidth = (span.endX - span.startX).coerceAtLeast(1f)
                                val sweepLocalX = spanWidth * smooth

                                if (sweepLocalX > 0f) {
                                    clipRect(
                                        left = span.startX,
                                        top = rowTop - 2f,
                                        right = span.startX + sweepLocalX,
                                        bottom = rowBottom + 2f,
                                    ) {
                                        drawText(textLayoutResult = layoutResult, color = Color.White)
                                    }
                                }

                                // Narrow soft leading tip ahead of sweep
                                val tipW = (spanWidth * 0.20f).coerceAtMost(featherTipMaxPx)
                                val tipEnd = (sweepLocalX + tipW).coerceAtMost(spanWidth)
                                if (tipEnd > sweepLocalX) {
                                    for (j in 0 until 6) {
                                        val start = sweepLocalX + (j * (tipEnd - sweepLocalX) / 6f)
                                        val end = (sweepLocalX + ((j + 1) * (tipEnd - sweepLocalX) / 6f) + 0.5f).coerceAtMost(tipEnd)
                                        if (end > start) {
                                            val alpha = (1f - (j + 0.5f) / 6f) * 0.85f
                                            clipRect(
                                                left = span.startX + start,
                                                top = rowTop - 2f,
                                                right = span.startX + end,
                                                bottom = rowBottom + 2f,
                                            ) {
                                                drawText(textLayoutResult = layoutResult, color = Color.White.copy(alpha = alpha))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
