package com.metrolist.music.ui.component

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.ColorUtils
import androidx.media3.exoplayer.offline.Download
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.music.R
import com.songfy.ui.LocalSongfyBackdrop
import com.songfy.ui.LocalSongfyLiquidGlassEnabled
import com.songfy.ui.backdrop.drawBackdrop
import com.songfy.ui.backdrop.effects.blur
import com.songfy.ui.rememberIsLowTierDevice
import com.songfy.ui.rememberReducedTransparency
import com.songfy.ui.songfyLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDateTime

@Composable
fun Modifier.applePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.94f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
        label = "applePressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Immutable
data class PlaylistCoverPalette(
    val topColor: Color,
    val midColor: Color,
    val bottomColor: Color,
)

private val playlistPaletteCache = android.util.LruCache<String, PlaylistCoverPalette>(32)

@Composable
fun rememberPlaylistCoverColors(coverUrl: String?): PlaylistCoverPalette {
    val context = LocalContext.current
    val defaultPalette = remember {
        PlaylistCoverPalette(
            topColor = Color(0xFF4A535C),
            midColor = Color(0xFF2B3137),
            bottomColor = Color(0xFF101215),
        )
    }
    var rawPalette by remember(coverUrl) {
        mutableStateOf(coverUrl?.let { playlistPaletteCache.get(it) } ?: defaultPalette)
    }

    LaunchedEffect(coverUrl) {
        if (coverUrl.isNullOrBlank()) return@LaunchedEffect
        playlistPaletteCache.get(coverUrl)?.let { cached ->
            rawPalette = cached
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(coverUrl)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val bmp = context.imageLoader.execute(req).image?.toBitmap() ?: return@runCatching
                val palette = Palette.from(bmp).maximumColorCount(12).generate()
                val baseRgb = palette.dominantSwatch?.rgb
                    ?: palette.mutedSwatch?.rgb
                    ?: palette.vibrantSwatch?.rgb
                    ?: 0xFF4A535C.toInt()
                val darkRgb = palette.darkMutedSwatch?.rgb
                    ?: palette.darkVibrantSwatch?.rgb
                    ?: ColorUtils.blendARGB(baseRgb, android.graphics.Color.BLACK, 0.55f)
                val top = Color(ColorUtils.blendARGB(baseRgb, android.graphics.Color.BLACK, 0.25f))
                val mid = Color(ColorUtils.blendARGB(darkRgb, android.graphics.Color.BLACK, 0.35f))
                val bottom = Color(ColorUtils.blendARGB(darkRgb, android.graphics.Color.BLACK, 0.78f))
                val computed = PlaylistCoverPalette(top, mid, bottom)
                playlistPaletteCache.put(coverUrl, computed)
                withContext(Dispatchers.Main) {
                    rawPalette = computed
                }
            }
        }
    }

    val topAnim by animateColorAsState(rawPalette.topColor, tween(450), label = "plTopColor")
    val midAnim by animateColorAsState(rawPalette.midColor, tween(450), label = "plMidColor")
    val bottomAnim by animateColorAsState(rawPalette.bottomColor, tween(450), label = "plBottomColor")
    return PlaylistCoverPalette(topAnim, midAnim, bottomAnim)
}

@Composable
fun PlaylistDynamicBackground(
    coverUrl: String?,
    palette: PlaylistCoverPalette,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isLowTier = com.songfy.ui.rememberIsLowTierDevice()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to palette.topColor,
                    0.45f to palette.midColor,
                    1.0f to palette.bottomColor,
                ),
            ),
    ) {
        if (!coverUrl.isNullOrBlank() && !isLowTier && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val downsampledRequest = remember(coverUrl) {
                ImageRequest.Builder(context)
                    .data(coverUrl)
                    .size(120)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = downsampledRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .alpha(0.32f)
                    .blur(48.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.topColor.copy(alpha = 0.25f),
                            Color.Transparent,
                        ),
                        center = Offset(500f, 380f),
                        radius = 900f,
                    ),
                )
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.14f),
                        0.45f to Color.Black.copy(alpha = 0.28f),
                        1.0f to Color.Black.copy(alpha = 0.62f),
                    ),
                ),
        )
    }
}

@Composable
fun PlaylistFloatingTopBar(
    title: String,
    showTitle: Boolean,
    inSelectMode: Boolean,
    selectedCount: Int,
    allSelected: Boolean,
    isSearching: Boolean,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    focusRequester: FocusRequester,
    onBackClick: () -> Unit,
    onSelectAllChange: () -> Unit,
    onSelectionMoreClick: () -> Unit,
    onSearchClick: (() -> Unit)?,
    onShareClick: (() -> Unit)?,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val backInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .zIndex(10f)
            .fillMaxWidth()
            .padding(top = topInset + 8.dp, start = 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left circular Liquid Glass Back / Close button
        Box(
            modifier = Modifier
                .size(44.dp)
                .applePressScale(backInteraction, pressedScale = 0.91f)
                .songfyLiquidGlass(
                    dark = true,
                    shadowElevation = 10.dp,
                    shape = CircleShape,
                )
                .clickable(
                    interactionSource = backInteraction,
                    indication = null,
                    onClick = onBackClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    if (inSelectMode || isSearching) R.drawable.close else R.drawable.arrow_back,
                ),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }

        // Center title / search field / selection count
        if (isSearching) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search),
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 16.sp,
                    )
                },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    cursorColor = Color.White,
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .focusRequester(focusRequester),
            )
        } else if (inSelectMode) {
            Text(
                text = "$selectedCount selected",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showTitle,
                    enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 1f, stiffness = 420f)) { it / 3 },
                    exit = fadeOut(tween(120)),
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Right Liquid Glass action pill
        if (inSelectMode) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .songfyLiquidGlass(
                        dark = true,
                        shadowElevation = 10.dp,
                        shape = CircleShape,
                    )
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = allSelected,
                    onCheckedChange = { onSelectAllChange() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color.White,
                        uncheckedColor = Color.White.copy(alpha = 0.7f),
                        checkmarkColor = Color.Black,
                    ),
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(enabled = selectedCount > 0, onClick = onSelectionMoreClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = com.songfy.ui.icons.SongfyIcons.Ellipsis,
                        contentDescription = null,
                        tint = if (selectedCount > 0) Color.White else Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else if (!isSearching) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .songfyLiquidGlass(
                        dark = true,
                        shadowElevation = 10.dp,
                        shape = CircleShape,
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onSearchClick != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onSearchClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.search),
                            contentDescription = stringResource(R.string.search),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (onShareClick != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onShareClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.share),
                            contentDescription = stringResource(R.string.share),
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMoreClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = com.songfy.ui.icons.SongfyIcons.Ellipsis,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistActionRow(
    onShuffleClick: () -> Unit,
    onPlayClick: () -> Unit,
    downloadState: Int,
    onDownloadClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val shuffleInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val downloadInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Shuffle circular translucent button
        Surface(
            onClick = onShuffleClick,
            enabled = enabled,
            interactionSource = shuffleInteraction,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier
                .size(48.dp)
                .applePressScale(shuffleInteraction, pressedScale = 0.91f)
                .border(0.5.dp, Color.White.copy(alpha = 0.20f), CircleShape),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.shuffle),
                    contentDescription = stringResource(R.string.shuffle),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // Play wide white pill button (Apple Music style)
        Surface(
            onClick = onPlayClick,
            enabled = enabled,
            interactionSource = playInteraction,
            shape = CircleShape,
            color = Color.White,
            modifier = Modifier
                .height(48.dp)
                .widthIn(min = 148.dp)
                .applePressScale(playInteraction, pressedScale = 0.95f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.play),
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.play),
                    color = Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Download circular translucent button
        Surface(
            onClick = onDownloadClick,
            enabled = enabled,
            interactionSource = downloadInteraction,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier
                .size(48.dp)
                .applePressScale(downloadInteraction, pressedScale = 0.91f)
                .border(0.5.dp, Color.White.copy(alpha = 0.20f), CircleShape),
        ) {
            Box(contentAlignment = Alignment.Center) {
                when (downloadState) {
                    Download.STATE_DOWNLOADING -> {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Download.STATE_COMPLETED -> {
                        Icon(
                            painter = painterResource(R.drawable.offline),
                            contentDescription = stringResource(R.string.remove_download),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = com.songfy.ui.icons.SongfyIcons.Download,
                            contentDescription = "Download",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

fun formatPlaylistUpdatedText(lastUpdateTime: LocalDateTime?): String? {
    lastUpdateTime ?: return null
    val duration = Duration.between(lastUpdateTime, LocalDateTime.now())
    val minutes = duration.toMinutes().coerceAtLeast(0L)
    val hours = duration.toHours()
    val days = duration.toDays()
    return when {
        minutes < 1 -> "Updated just now"
        minutes < 60 -> "Updated ${minutes}m ago"
        hours < 24 -> "Updated ${hours}hr ago"
        days < 30 -> "Updated ${days}d ago"
        else -> "Updated ${days / 30}mo ago"
    }
}

@Immutable
data class GlassPopupMenuAction(
    val iconRes: Int,
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * In-window floating Liquid Glass popup menu anchored below the top-right action pill.
 * Reuses the screen's existing [com.songfy.ui.LocalSongfyBackdrop] for zero extra backdrop cost,
 * and falls back cleanly to an opaque elevated card when Liquid Glass is disabled.
 */
@Composable
fun PlaylistGlassPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<GlassPopupMenuAction>,
    modifier: Modifier = Modifier,
    dark: Boolean = true,
) {
    if (expanded) {
        BackHandler(onBack = onDismissRequest)
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val popupShape = remember { RoundedCornerShape(24.dp) }
    val dismissInteraction = remember { MutableInteractionSource() }
    val liquidGlassEnabled = LocalSongfyLiquidGlassEnabled.current
    val backdrop = LocalSongfyBackdrop.current
    val canBlur = liquidGlassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null &&
        !rememberIsLowTierDevice() &&
        !rememberReducedTransparency()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val blurPx = with(density) { 22.dp.toPx() } * 0.25f
    val primaryItemColor = if (dark) Color.White else Color(0xFF111318)
    val blurOverlay = if (dark) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.45f)
    val borderColor = if (dark) {
        Color.White.copy(alpha = if (canBlur) 0.24f else if (liquidGlassEnabled) 0.18f else 0.12f)
    } else {
        Color.Black.copy(alpha = if (canBlur) 0.12f else 0.09f)
    }
    val fallbackBg = when {
        !liquidGlassEnabled && dark -> Color(0xFF18181D)
        !liquidGlassEnabled && !dark -> Color(0xFFF6F7FA)
        dark -> Color(0xCC121216)
        else -> Color(0xD8FAFBFD)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(20f),
    ) {
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = dismissInteraction,
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = scaleIn(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
                initialScale = 0.86f,
                transformOrigin = TransformOrigin(1f, 0f),
            ) + fadeIn(tween(140)),
            exit = scaleOut(
                animationSpec = tween(110),
                targetScale = 0.90f,
                transformOrigin = TransformOrigin(1f, 0f),
            ) + fadeOut(tween(110)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = topInset + 58.dp, end = 16.dp),
        ) {
            val popupSurfaceModifier =
                if (canBlur) {
                    Modifier
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { popupShape },
                            backdropScale = 0.25f,
                            effects = { blur(blurPx) },
                            onDrawSurface = { drawRect(blurOverlay, size = size) },
                        )
                        .border(0.85.dp, borderColor, popupShape)
                } else {
                    Modifier
                        .clip(popupShape)
                        .background(fallbackBg)
                        .border(0.75.dp, borderColor, popupShape)
                }

            Column(
                modifier = Modifier
                    .widthIn(min = 216.dp, max = 256.dp)
                    .then(popupSurfaceModifier)
                    .padding(vertical = 8.dp),
            ) {
                actions.forEach { action ->
                    val itemInteraction = remember { MutableInteractionSource() }
                    val contentColor = if (action.isDestructive) {
                        Color(0xFFFF6B6B)
                    } else {
                        primaryItemColor
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .applePressScale(itemInteraction, pressedScale = 0.96f)
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = null,
                            ) {
                                onDismissRequest()
                                action.onClick()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(action.iconRes),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = action.label,
                            color = contentColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
