package com.metrolist.music.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.music.lyrics.SyncLine
import com.metrolist.music.lyrics.SyncWord

// ─────────────────────────────────────────────────────────────────────────────
// Shared karaoke sweep & line-transition timing constants/helpers
// Used by SyncedLyricsView, MornyeNowPlaying 1-line preview, and LockScreenLyricsActivity.
// ─────────────────────────────────────────────────────────────────────────────

internal const val LYRIC_SWITCH_LEAD_MS = 120L
internal val LyricEasing = FastOutSlowInEasing
internal const val LYRIC_SETTLE_MS = 520
internal const val SCROLL_LEAD_MIN_MS = 520L
internal const val SCROLL_LEAD_MAX_MS = 780L

private val WHITESPACE_REGEX = Regex("\\s+")

/** Scroll duration = the silence between the previous line ending and this line starting. */
internal fun lyricScrollLead(lines: List<SyncLine>, activeIndex: Int): Int {
    val current = lines.getOrNull(activeIndex) ?: return SCROLL_LEAD_MIN_MS.toInt()
    val previous = lines.getOrNull(activeIndex - 1) ?: return SCROLL_LEAD_MIN_MS.toInt()
    return (current.startMs - previous.endMs)
        .coerceIn(SCROLL_LEAD_MIN_MS, SCROLL_LEAD_MAX_MS)
        .toInt()
}

/**
 * Finds the active lyric line at [posMs].
 * Prefers primary (non-background) lines that are still actively singing so overlapping `{bg}`
 * harmonies from TTML providers (lrc.red, BetterLyrics, LyricsPlus) never cut off the main line mid-sweep.
 */
internal fun findActiveLyricIndex(lines: List<SyncLine>, posMs: Long): Int {
    if (lines.isEmpty() || lines.first().startMs < 0) return -1
    if (posMs < lines.first().startMs) return -1

    // Fast O(log N) upper bound: last index with startMs <= posMs
    var low = 0
    var high = lines.lastIndex
    var candidate = 0
    while (low <= high) {
        val mid = (low + high).ushr(1)
        if (lines[mid].startMs <= posMs) {
            candidate = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }

    // If the latest line starting <= posMs is a background harmony, check if a preceding
    // primary line is still being sung so main-line animation & scroll aren't hijacked.
    if (lines[candidate].isBackground) {
        var back = candidate - 1
        while (back >= 0 && candidate - back <= 4) {
            val prev = lines[back]
            if (!prev.isBackground && posMs <= prev.endMs) {
                return back
            }
            back--
        }
    }
    return candidate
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
        if (tokens.isEmpty()) return emptyList()
        val lineSpanMs = (line.endMs - line.startMs).coerceIn(450L, 4200L)
        val totalChars = tokens.sumOf { it.length }.coerceAtLeast(1)
        var accChars = 0
        return tokens.map { wText ->
            val wStart = line.startMs + (lineSpanMs * accChars) / totalChars
            accChars += wText.length
            val wEnd = (line.startMs + (lineSpanMs * accChars) / totalChars)
                .coerceAtLeast(wStart + 140L)
            SyncWord(
                text = wText,
                startMs = wStart,
                endMs = wEnd,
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
 * Uses a real [Text] node for 1:1 pixel-identical sizing with inactive lines (zero subcomposition
 * frame delay and zero vertical shift of translation text below it), while overlaying a Canvas that
 * reads [positionProvider] in the draw phase only.
 */
@Composable
fun KaraokeLine(
    text: String,
    words: List<SyncWord>,
    textStyle: TextStyle,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
    dimAlpha: Float = 0.36f,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    trailingIndicator: String? = null,
    trailingIndicatorAlpha: Float = 0.72f,
) {
    val displayText = if (trailingIndicator.isNullOrEmpty()) text else "$text$trailingIndicator"
    val lyricCharLimit = text.length
    val density = LocalDensity.current
    val dimAlphaAnim = remember(displayText) { Animatable(0.45f) }
    LaunchedEffect(displayText, dimAlpha) {
        dimAlphaAnim.animateTo(dimAlpha, tween(durationMillis = 220, easing = FastOutSlowInEasing))
    }
    val featherTipMaxPx = with(density) { 10.dp.toPx() }
    var textLayoutResult by remember(displayText, textStyle, maxLines, overflow) {
        mutableStateOf<TextLayoutResult?>(null)
    }

    val spansByRow = remember(displayText, lyricCharLimit, words, textLayoutResult) {
        val layoutResult = textLayoutResult ?: return@remember emptyArray<List<KaraokeWordSpan>>()
        val rows = Array(layoutResult.lineCount) { mutableListOf<KaraokeWordSpan>() }
        var cursor = 0
        var lastStartMs = 0L
        val lastVisibleOffset = layoutResult.getLineEnd(layoutResult.lineCount - 1, visibleEnd = true)

        for (word in words) {
            val token = word.text.trim()
            if (token.isEmpty()) continue
            val startChar = text.indexOf(token, startIndex = cursor, ignoreCase = true)
            if (startChar == -1 || startChar >= lyricCharLimit) continue
            val endChar = (startChar + token.length).coerceAtMost(lyricCharLimit)
            cursor = endChar

            val clampedStart = maxOf(word.startMs, lastStartMs)
            lastStartMs = clampedStart
            val safeDuration = (word.endMs - clampedStart).coerceAtLeast(45L)
            val spanStartMs = clampedStart
            val spanEndMs = clampedStart + safeDuration

            if (startChar >= lastVisibleOffset) break
            val visibleEndChar = endChar.coerceAtMost(lastVisibleOffset)
            if (visibleEndChar <= startChar) continue

            val startRow = layoutResult.getLineForOffset(startChar)
            val endRow = layoutResult.getLineForOffset((visibleEndChar - 1).coerceAtLeast(startChar))
            for (r in startRow..endRow) {
                val rowStartOffset = maxOf(startChar, layoutResult.getLineStart(r))
                val rowEndOffset = minOf(visibleEndChar, layoutResult.getLineEnd(r, visibleEnd = true))
                if (rowEndOffset <= rowStartOffset) continue
                val firstGlyphBox = layoutResult.getBoundingBox(rowStartOffset)
                val lastGlyphBox = layoutResult.getBoundingBox(rowEndOffset - 1)
                val sx = minOf(
                    layoutResult.getHorizontalPosition(rowStartOffset, usePrimaryDirection = true),
                    firstGlyphBox.left,
                ).coerceAtLeast(0f)
                val ex = maxOf(sx, lastGlyphBox.right)
                rows.getOrNull(r)?.add(
                    KaraokeWordSpan(
                        rowIndex = r,
                        startX = sx,
                        endX = ex,
                        startMs = spanStartMs,
                        endMs = spanEndMs,
                    ),
                )
            }
        }
        rows
    }

    val indicatorBox = remember(displayText, lyricCharLimit, trailingIndicator, textLayoutResult) {
        val layoutResult = textLayoutResult ?: return@remember null
        if (trailingIndicator.isNullOrEmpty()) {
            null
        } else {
            val lastVisible = layoutResult.getLineEnd(layoutResult.lineCount - 1, visibleEnd = true)
            val indStart = lyricCharLimit.coerceAtMost(lastVisible)
            val indEnd = displayText.length.coerceAtMost(lastVisible)
            if (indEnd > indStart) {
                val row = layoutResult.getLineForOffset(indEnd - 1)
                val firstBox = layoutResult.getBoundingBox(indStart)
                val lastBox = layoutResult.getBoundingBox(indEnd - 1)
                Triple(
                    row,
                    firstBox.left.coerceAtLeast(0f),
                    maxOf(firstBox.left, lastBox.right),
                )
            } else {
                null
            }
        }
    }

    Box(modifier = modifier) {
        // Sizer Text guarantees identical 1:1 height with inactive Text lines from frame 0
        Text(
            text = displayText,
            style = textStyle,
            color = if (textLayoutResult == null) Color.White.copy(alpha = dimAlpha) else Color.Transparent,
            maxLines = maxLines,
            overflow = overflow,
            onTextLayout = { textLayoutResult = it },
            modifier = Modifier.fillMaxWidth(),
        )

        val layoutResult = textLayoutResult
        if (layoutResult != null) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val pos = positionProvider()
                val dimColor = Color.White.copy(alpha = dimAlphaAnim.value)

                for (r in 0 until layoutResult.lineCount) {
                    val rowTop = layoutResult.getLineTop(r)
                    val rowBottom = layoutResult.getLineBottom(r)
                    val rowSpans = spansByRow.getOrNull(r).orEmpty()
                    val hasIndicatorOnRow = indicatorBox != null && indicatorBox.first == r

                    // Draw full dim base for this row first
                    clipRect(left = 0f, top = rowTop - 2f, right = size.width, bottom = rowBottom + 2f) {
                        drawText(textLayoutResult = layoutResult, color = dimColor)
                    }

                    if (rowSpans.isNotEmpty()) {
                        val rowMinStart = rowSpans.minOf { it.startMs }
                        val rowMaxEnd = rowSpans.maxOf { it.endMs }
                        val lyricRightEdge = if (hasIndicatorOnRow) indicatorBox.second else size.width

                        when {
                            pos <= rowMinStart -> { /* base dim already drawn */ }

                            pos >= rowMaxEnd -> {
                                clipRect(left = 0f, top = rowTop - 2f, right = lyricRightEdge, bottom = rowBottom + 2f) {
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
                                        val smoothstep = raw * raw * (3f - 2f * raw)
                                        val glide = 0.78f * raw + 0.22f * smoothstep
                                        val spanWidth = (span.endX - span.startX).coerceAtLeast(1f)
                                        val sweepLocalX = spanWidth * glide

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

                                        // Soft leading feather tip ahead of sweep
                                        val tipW = (spanWidth * 0.24f).coerceAtMost(featherTipMaxPx)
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

                    if (hasIndicatorOnRow) {
                        val (_, indLeft, indRight) = indicatorBox
                        clipRect(left = indLeft, top = rowTop - 2f, right = indRight + 2f, bottom = rowBottom + 2f) {
                            drawText(
                                textLayoutResult = layoutResult,
                                color = Color.White.copy(alpha = trailingIndicatorAlpha),
                            )
                        }
                    }
                }
            }
        }
    }
}
