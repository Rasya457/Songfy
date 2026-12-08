/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import android.os.Build
import android.view.WindowManager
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import com.metrolist.music.LocalIsPlayerExpanded
import com.songfy.ui.LocalSongfyBackdrop
import com.songfy.ui.LocalSongfyLiquidGlassEnabled
import com.songfy.ui.backdrop.drawBackdrop
import com.songfy.ui.backdrop.effects.blur
import com.songfy.ui.isSongfyDarkTheme
import com.songfy.ui.rememberIsLowTierDevice
import com.songfy.ui.rememberReducedTransparency
import kotlinx.coroutines.launch

object MenuAnchorTracker {
    @Volatile
    var lastDownOffset: Offset? = null
        private set

    fun recordTouchDown(x: Float, y: Float) {
        lastDownOffset = Offset(x, y)
    }
}

val LocalMenuState = compositionLocalOf { MenuState() }

@Stable
class MenuState(
    isVisible: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    var isVisible by mutableStateOf(isVisible)
    var content by mutableStateOf(content)
    var anchorPosition by mutableStateOf<Offset?>(null)

    fun show(content: @Composable ColumnScope.() -> Unit) {
        this.anchorPosition = MenuAnchorTracker.lastDownOffset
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
    anchorPosition: Offset? = null,
    centered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var renderDialog by remember { mutableStateOf(isVisible) }
    val progressAnim = remember { Animatable(0f) }
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }
    var popupWidthPx by remember { mutableFloatStateOf(0f) }
    var popupHeightPx by remember { mutableFloatStateOf(0f) }
    val reducedMotion = rememberReducedMotion()

    if (isVisible && !renderDialog) {
        renderDialog = true
    }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = if (reducedMotion) {
                    tween(140)
                } else {
                    spring(dampingRatio = 0.84f, stiffness = 540f)
                },
            )
        } else if (renderDialog) {
            progressAnim.animateTo(
                targetValue = 0f,
                animationSpec = if (reducedMotion) {
                    tween(110)
                } else {
                    spring(dampingRatio = 1f, stiffness = 640f)
                },
            )
            renderDialog = false
        }
    }

    if (!renderDialog) return

    val isDark = isSongfyDarkTheme()
    val liquidGlassEnabled = LocalSongfyLiquidGlassEnabled.current
    val isPlayerExpanded = LocalIsPlayerExpanded.current
    val backdrop = LocalSongfyBackdrop.current
    val useWindowBlurDialog = centered && isPlayerExpanded
    val canBackdropBlur = !useWindowBlurDialog &&
        liquidGlassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null &&
        !rememberIsLowTierDevice() &&
        !rememberReducedTransparency()
    val allowWindowBlur = useWindowBlurDialog &&
        liquidGlassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !rememberIsLowTierDevice() &&
        !rememberReducedTransparency()
    val density = LocalDensity.current
    val blurPx = with(density) { (if (centered) 30.dp else 26.dp).toPx() } * 0.25f

    val glassShape = RoundedCornerShape(if (centered) 28.dp else 24.dp)
    val glassContainerColor = when {
        !liquidGlassEnabled && isDark -> if (centered) Color(0xFF15161A) else Color(0xFF18181D)
        !liquidGlassEnabled && !isDark -> Color(0xFFF6F7FA)
        isDark -> if (centered) {
            if (allowWindowBlur) Color(0x9612141C) else Color(0xCC12141C)
        } else {
            Color(0xCC101116)
        }
        else -> if (centered) {
            if (allowWindowBlur) Color(0xB8FAFBFD) else Color(0xDCFAFBFD)
        } else {
            Color(0xDCFAFBFD)
        }
    }
    val blurOverlayTint = if (isDark) {
        Color(0xFF0E1016).copy(alpha = if (centered) 0.44f else 0.34f)
    } else {
        Color(0xFFFAFBFD).copy(alpha = if (centered) 0.56f else 0.56f)
    }
    val ambientHighlightBrush = remember(isDark) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (isDark) 0.14f else 0.42f),
            0.32f to Color.Transparent,
            1.0f to Color.White.copy(alpha = if (isDark) 0.04f else 0.14f),
        )
    }
    val glassContentColor = if (isDark) Color.White else Color(0xFF111318)
    val flatCenteredBorderColor = when {
        !liquidGlassEnabled && isDark -> Color.White.copy(alpha = 0.12f)
        !liquidGlassEnabled && !isDark -> Color.Black.copy(alpha = 0.09f)
        isDark -> Color.White.copy(alpha = 0.22f)
        else -> Color.Black.copy(alpha = 0.12f)
    }
    val glassBorderBrush = remember(isDark, liquidGlassEnabled) {
        Brush.verticalGradient(
            colors = when {
                !liquidGlassEnabled && isDark -> listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.06f))
                !liquidGlassEnabled && !isDark -> listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.05f))
                isDark -> listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.10f))
                else -> listOf(Color.White.copy(alpha = 0.88f), Color.Black.copy(alpha = 0.10f))
            },
        )
    }

    val screenConfig = LocalConfiguration.current
    val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val navBarBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    val topBarClearancePx = with(density) { 58.dp.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }
    val anchorGapPx = with(density) { 8.dp.toPx() }
    val maxPopupHeight = (screenConfig.screenHeightDp * if (centered) 0.72f else 0.66f).dp
    val compactPopupWidth = if (centered) {
        (screenConfig.screenWidthDp * 0.78f).dp.coerceIn(280.dp, 336.dp)
    } else {
        (screenConfig.screenWidthDp * 0.64f).dp.coerceIn(238.dp, 270.dp)
    }

    val sheetOverlay: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalSongfyBackdrop provides null,
            LocalContentColor provides glassContentColor,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(50f)
                    .onSizeChanged { size ->
                        if (size.width > 0) rootWidthPx = size.width.toFloat()
                        if (size.height > 0) rootHeightPx = size.height.toFloat()
                    },
            ) {
                // Click outside to dismiss; very subtle scrim keeps context visible
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val maxScrim = when {
                                centered && (canBackdropBlur || allowWindowBlur) -> 0.26f
                                centered -> 0.42f
                                canBackdropBlur -> 0.16f
                                else -> 0.34f
                            }
                            alpha = maxScrim * progressAnim.value
                        }
                        .background(Color.Black)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (isVisible) onDismissRequest() },
                        ),
                )

                val effectiveRootW = if (rootWidthPx > 0f) rootWidthPx else with(density) { screenConfig.screenWidthDp.dp.toPx() }
                val effectiveRootH = if (rootHeightPx > 0f) rootHeightPx else with(density) { screenConfig.screenHeightDp.dp.toPx() }
                val effectivePopW = if (popupWidthPx > 0f) popupWidthPx else with(density) { compactPopupWidth.toPx() }
                val effectivePopH = if (popupHeightPx > 0f) popupHeightPx else with(density) { 300.dp.toPx() }

                val minX = marginPx
                val maxX = (effectiveRootW - effectivePopW - marginPx).coerceAtLeast(minX)
                val minY = statusBarTopPx + if (centered) marginPx else topBarClearancePx
                val maxY = (effectiveRootH - navBarBottomPx - effectivePopH - marginPx).coerceAtLeast(minY)

                val anchor = anchorPosition
                val targetX: Float
                val targetY: Float
                val pivotX: Float
                val pivotY: Float
                if (centered) {
                    targetX = ((effectiveRootW - effectivePopW) / 2f).coerceIn(minX, maxX)
                    targetY = ((effectiveRootH - effectivePopH) / 2f).coerceIn(minY, maxY)
                    pivotX = 0.5f
                    pivotY = 0.5f
                } else if (anchor != null) {
                    val preferRightAligned = anchor.x > effectiveRootW * 0.42f
                    val desiredX = if (preferRightAligned) {
                        anchor.x - effectivePopW + with(density) { 16.dp.toPx() }
                    } else {
                        anchor.x - with(density) { 16.dp.toPx() }
                    }
                    targetX = desiredX.coerceIn(minX, maxX)

                    val yRatio = (anchor.y / effectiveRootH.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    when {
                        // Top zone: open below the tapped button
                        yRatio < 0.34f -> {
                            targetY = (anchor.y + anchorGapPx).coerceIn(minY, maxY)
                            pivotY = 0.06f
                        }
                        // Middle zone: align proportionally beside the tapped button
                        yRatio <= 0.66f -> {
                            targetY = (anchor.y - effectivePopH * 0.44f).coerceIn(minY, maxY)
                            pivotY = ((anchor.y - targetY) / effectivePopH.coerceAtLeast(1f)).coerceIn(0.18f, 0.82f)
                        }
                        // Bottom zone: anchor cleanly near the bottom edge (BitChord style)
                        else -> {
                            targetY = maxY
                            pivotY = 0.92f
                        }
                    }
                    pivotX = if (effectivePopW > 0f) {
                        ((anchor.x - targetX) / effectivePopW).coerceIn(0.15f, 0.92f)
                    } else {
                        0.92f
                    }
                } else {
                    targetX = maxX
                    targetY = maxY
                    pivotX = 0.92f
                    pivotY = 0.92f
                }

                val surfaceModifier =
                    if (canBackdropBlur) {
                        Modifier
                            .shadow(
                                elevation = 20.dp,
                                shape = glassShape,
                                ambientColor = Color.Black.copy(alpha = 0.36f),
                                spotColor = Color.Black.copy(alpha = 0.36f),
                            )
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { glassShape },
                                backdropScale = 0.25f,
                                effects = { blur(blurPx) },
                                onDrawSurface = {
                                    drawRect(color = blurOverlayTint, size = size)
                                    if (!centered) {
                                        drawRect(brush = ambientHighlightBrush, size = size)
                                    }
                                },
                            )
                            .then(
                                if (centered) {
                                    Modifier.border(width = 0.85.dp, color = flatCenteredBorderColor, shape = glassShape)
                                } else {
                                    Modifier.border(width = 0.85.dp, brush = glassBorderBrush, shape = glassShape)
                                },
                            )
                    } else {
                        Modifier
                            .shadow(
                                elevation = 16.dp,
                                shape = glassShape,
                                ambientColor = Color.Black.copy(alpha = 0.32f),
                                spotColor = Color.Black.copy(alpha = 0.32f),
                            )
                            .clip(glassShape)
                            .background(glassContainerColor)
                            .then(if (centered) Modifier else Modifier.background(ambientHighlightBrush))
                            .then(
                                if (centered) {
                                    Modifier.border(width = 0.85.dp, color = flatCenteredBorderColor, shape = glassShape)
                                } else {
                                    Modifier.border(width = 0.75.dp, brush = glassBorderBrush, shape = glassShape)
                                },
                            )
                    }

                Column(
                    modifier = Modifier
                        .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
                        .widthIn(min = if (centered) 280.dp else 236.dp, max = compactPopupWidth)
                        .heightIn(max = maxPopupHeight)
                        .onSizeChanged { size ->
                            if (size.width > 0) popupWidthPx = size.width.toFloat()
                            if (size.height > 0) popupHeightPx = size.height.toFloat()
                        }
                        .graphicsLayer {
                            val p = progressAnim.value
                            alpha = if (reducedMotion) p else (p * 1.35f).coerceIn(0f, 1f)
                            val s = if (reducedMotion) 1f else if (centered) 0.92f + 0.08f * p else 0.86f + 0.14f * p
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(pivotX, pivotY)
                        }
                        .then(surfaceModifier)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(vertical = if (centered) 0.dp else 6.dp),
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val dialogView = LocalView.current
                androidx.compose.runtime.SideEffect {
                    val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
                    runCatching {
                        if (allowWindowBlur) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                            window.attributes = window.attributes.apply { blurBehindRadius = 40 }
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                            window.attributes = window.attributes.apply { blurBehindRadius = 0 }
                        }
                    }
                }
            }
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
        dragHandle = null,
        anchorPosition = state.anchorPosition,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        ) {
            state.content(this)
        }
    }
}
