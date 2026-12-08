/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState as rememberMaterialBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.songfy.ui.LocalSongfyBackdrop
import com.songfy.ui.LocalSongfyLiquidGlassEnabled
import com.songfy.ui.backdrop.drawBackdrop
import com.songfy.ui.backdrop.effects.blur
import com.songfy.ui.isSongfyDarkTheme
import com.songfy.ui.rememberIsLowTierDevice
import com.songfy.ui.rememberReducedTransparency
import kotlinx.coroutines.launch

val LocalMenuState = compositionLocalOf { MenuState() }

@Stable
class MenuState(
    isVisible: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    var isVisible by mutableStateOf(isVisible)
    var content by mutableStateOf(content)

    fun show(content: @Composable ColumnScope.() -> Unit) {
        this.content = content
        isVisible = true
    }

    fun dismiss() {
        isVisible = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimatedBottomSheet(
    isVisible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberMaterialBottomSheetState(initialValue = SheetValue.Hidden),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit,
) {
    var renderDialog by remember { mutableStateOf(isVisible) }
    val progressAnim = remember { Animatable(0f) }
    val dragOffsetAnim = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    if (isVisible && !renderDialog) {
        renderDialog = true
    }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            dragOffsetAnim.snapTo(0f)
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = if (reducedMotion) {
                    tween(160)
                } else {
                    spring(dampingRatio = 1f, stiffness = 420f)
                },
            )
        } else if (renderDialog) {
            val height = sheetHeightPx.coerceAtLeast(400f)
            if (dragOffsetAnim.value >= height * 0.95f) {
                progressAnim.snapTo(0f)
            } else {
                progressAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = if (reducedMotion) {
                        tween(130)
                    } else {
                        spring(dampingRatio = 1f, stiffness = 540f)
                    },
                )
            }
            dragOffsetAnim.snapTo(0f)
            renderDialog = false
        }
    }

    if (!renderDialog) return

    val isDark = isSongfyDarkTheme()
    val liquidGlassEnabled = LocalSongfyLiquidGlassEnabled.current
    val backdrop = LocalSongfyBackdrop.current
    val canBackdropBlur = liquidGlassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null &&
        !rememberIsLowTierDevice() &&
        !rememberReducedTransparency()
    val density = LocalDensity.current
    val blurPx = with(density) { 22.dp.toPx() } * 0.25f

    val glassShape = RoundedCornerShape(28.dp)
    val glassContainerColor = when {
        !liquidGlassEnabled && isDark -> Color(0xFF18181D)
        !liquidGlassEnabled && !isDark -> Color(0xFFF6F7FA)
        isDark -> Color(0xCC121216)
        else -> Color(0xD8FAFBFD)
    }
    val blurOverlayTint = if (isDark) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.45f)
    val glassContentColor = if (isDark) Color.White else Color(0xFF111318)
    val glassBorderBrush = remember(isDark, liquidGlassEnabled) {
        Brush.verticalGradient(
            colors = when {
                !liquidGlassEnabled && isDark -> listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.06f))
                !liquidGlassEnabled && !isDark -> listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.05f))
                isDark -> listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.10f))
                else -> listOf(Color.White.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.10f))
            },
        )
    }
    val screenConfig = LocalConfiguration.current
    val maxSheetHeight = (screenConfig.screenHeightDp * 0.78f).dp
    val popupWidth = (screenConfig.screenWidthDp * 0.68f).dp.coerceIn(248.dp, 296.dp)

    val sheetOverlay: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalSongfyBackdrop provides null,
            LocalContentColor provides glassContentColor,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(50f),
                contentAlignment = Alignment.BottomEnd,
            ) {
                // Subtle dim scrim so blurred songs/controls remain visible on the left
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val height = sheetHeightPx.coerceAtLeast(400f)
                            val dragFraction = (dragOffsetAnim.value / height).coerceIn(0f, 1f)
                            val maxScrim = if (canBackdropBlur) 0.22f else 0.42f
                            alpha = maxScrim * progressAnim.value * (1f - dragFraction)
                        }
                        .background(Color.Black)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (isVisible) onDismissRequest() },
                        ),
                )

                val surfaceModifier =
                    if (canBackdropBlur) {
                        Modifier
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { glassShape },
                                backdropScale = 0.25f,
                                effects = { blur(blurPx) },
                                onDrawSurface = { drawRect(color = blurOverlayTint, size = size) },
                            )
                            .border(width = 0.85.dp, brush = glassBorderBrush, shape = glassShape)
                    } else {
                        Modifier
                            .clip(glassShape)
                            .background(glassContainerColor)
                            .border(width = 0.75.dp, brush = glassBorderBrush, shape = glassShape)
                    }

                Column(
                    modifier = Modifier
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(end = 14.dp, bottom = 14.dp)
                        .widthIn(min = 248.dp, max = popupWidth)
                        .heightIn(max = maxSheetHeight)
                        .onSizeChanged { size ->
                            if (size.height > 0) sheetHeightPx = size.height.toFloat()
                        }
                        .graphicsLayer {
                            val p = progressAnim.value
                            val height = sheetHeightPx.coerceAtLeast(400f)
                            val slideY = (1f - p) * (height * 0.16f)
                            translationY = if (reducedMotion) 0f else slideY + dragOffsetAnim.value
                            alpha = if (reducedMotion) p else (p * 1.45f).coerceIn(0f, 1f)
                            val s = if (reducedMotion) 1f else 0.88f + 0.12f * p
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(0.92f, 0.90f)
                        }
                        .then(surfaceModifier)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .pointerInput(Unit) {
                            val velocityTracker = VelocityTracker()
                            var rawDragY = 0f

                            detectVerticalDragGestures(
                                onDragStart = {
                                    velocityTracker.resetTracking()
                                    rawDragY = dragOffsetAnim.value
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    rawDragY += dragAmount
                                    velocityTracker.addPosition(change.uptimeMillis, Offset(0f, rawDragY))
                                    val dim = sheetHeightPx.coerceAtLeast(360f)
                                    val nextY = if (rawDragY < 0f) {
                                        val overshoot = -rawDragY
                                        -(overshoot * dim * 0.55f) / (dim + 0.55f * overshoot)
                                    } else {
                                        rawDragY
                                    }
                                    scope.launch { dragOffsetAnim.snapTo(nextY) }
                                },
                                onDragEnd = {
                                    val velocityY = velocityTracker.calculateVelocity().y
                                    velocityTracker.resetTracking()
                                    val height = sheetHeightPx.coerceAtLeast(400f)
                                    val projectedY = dragOffsetAnim.value + velocityY * 0.099f
                                    val dismissThreshold = (height * 0.30f).coerceIn(140f, 320f)
                                    if (projectedY > dismissThreshold || velocityY > 900f) {
                                        scope.launch {
                                            dragOffsetAnim.animateTo(
                                                targetValue = height,
                                                initialVelocity = velocityY.coerceAtLeast(0f),
                                                animationSpec = spring(dampingRatio = 1f, stiffness = 460f),
                                            )
                                            if (isVisible) onDismissRequest()
                                        }
                                    } else {
                                        scope.launch {
                                            dragOffsetAnim.animateTo(
                                                targetValue = 0f,
                                                initialVelocity = velocityY,
                                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    velocityTracker.resetTracking()
                                    scope.launch {
                                        dragOffsetAnim.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
                                        )
                                    }
                                },
                            )
                        }
                        .padding(vertical = 8.dp),
                ) {
                    content()
                }
            }
        }
    }

    if (canBackdropBlur) {
        BackHandler(enabled = isVisible) { onDismissRequest() }
        sheetOverlay()
    } else {
        Dialog(
            onDismissRequest = { if (isVisible) onDismissRequest() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
        ) {
            sheetOverlay()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetMenu(
    modifier: Modifier = Modifier,
    state: MenuState,
    background: Color = MaterialTheme.colorScheme.surface,
) {
    val focusManager = LocalFocusManager.current
    val sheetState = rememberMaterialBottomSheetState(initialValue = SheetValue.Hidden)

    AnimatedBottomSheet(
        isVisible = state.isVisible,
        onDismissRequest = {
            focusManager.clearFocus()
            state.isVisible = false
        },
        sheetState = sheetState,
        containerColor = background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
            )
        },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            state.content(this)
        }
    }
}
