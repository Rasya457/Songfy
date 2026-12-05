/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.music.constants.ArtworkStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Smooth 6-lobe organic scalloped shape matching Material 3 expressive artwork styling.
 */
val OrganicArtworkShape: Shape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = minOf(cx, cy)
    val steps = 120
    val lobes = 6.0
    for (i in 0..steps) {
        val theta = (2.0 * PI * i) / steps
        val r = maxR * (0.87 + 0.13 * cos(lobes * (theta + PI / 2.0))).toFloat()
        val x = cx + r * cos(theta).toFloat()
        val y = cy + r * sin(theta).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

fun artworkShapeFor(
    style: ArtworkStyle,
    defaultCornerRadius: Dp = 24.dp,
): Shape = when (style) {
    ArtworkStyle.DEFAULT -> RoundedCornerShape(defaultCornerRadius)
    ArtworkStyle.CIRCLE -> CircleShape
    ArtworkStyle.FULL -> RoundedCornerShape(0.dp)
    ArtworkStyle.SHAPE -> OrganicArtworkShape
}
