/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.BuildConfig
import com.metrolist.music.R
import com.metrolist.music.ui.component.SettingsCardDark
import com.metrolist.music.ui.component.SettingsGroupCard
import com.metrolist.music.ui.component.SettingsRowItem
import com.metrolist.music.ui.component.SettingsSectionLabel
import com.metrolist.music.ui.component.SettingsSubScreenScaffold
import com.metrolist.music.ui.component.SettingsTextPrimary
import com.metrolist.music.ui.component.SettingsTextSecondary
import com.metrolist.music.ui.component.SoftwareUpdateDialog
import com.metrolist.music.utils.AppReleaseInfo
import com.metrolist.music.utils.AppUpdater
import kotlinx.coroutines.launch
import java.util.Locale

private const val DEVELOPER_NAME = "Rasya"
private const val GITHUB_HANDLE = "Rasya457"
private const val TELEGRAM_HANDLE = "Ryousuka"
private const val GITHUB_URL = "https://github.com/$GITHUB_HANDLE"
private const val GITHUB_AVATAR_URL = "https://github.com/$GITHUB_HANDLE.png"
private const val TELEGRAM_URL = "https://t.me/$TELEGRAM_HANDLE"

@Composable
private fun AboutHeroVideo(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            trackSelectionParameters = trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            setMediaItem(
                MediaItem.fromUri(
                    Uri.parse("android.resource://${context.packageName}/${R.raw.about_developer_hero}"),
                ),
            )
            prepare()
            playWhenReady = true
        }
    }

    var videoWidth by remember { mutableStateOf(0) }
    var videoHeight by remember { mutableStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    fun updateCenterCropTransform(view: TextureView?, vw: Int, vh: Int) {
        if (view == null || vw <= 0 || vh <= 0 || view.width <= 0 || view.height <= 0) return
        val videoAspect = vw.toFloat() / vh.toFloat()
        val viewAspect = view.width.toFloat() / view.height.toFloat()
        val scaleX: Float
        val scaleY: Float
        if (videoAspect > viewAspect) {
            scaleX = videoAspect / viewAspect
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewAspect / videoAspect
        }
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, view.width / 2f, view.height / 2f)
        }
        view.setTransform(matrix)
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val playerListener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                updateCenterCropTransform(textureViewRef, videoWidth, videoHeight)
            }
        }
        exoPlayer.addListener(playerListener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> exoPlayer.play()
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(playerListener)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = true
                addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                    updateCenterCropTransform(view as TextureView, videoWidth, videoHeight)
                }
                exoPlayer.setVideoTextureView(this)
                textureViewRef = this
            }
        },
        update = { view ->
            textureViewRef = view
            updateCenterCropTransform(view, videoWidth, videoHeight)
        },
        modifier = modifier,
    )
}

@Composable
fun AboutScreen(
    navController: NavController,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }

    availableUpdate?.let { release ->
        SoftwareUpdateDialog(
            release = release,
            onDismiss = { availableUpdate = null },
        )
    }

    SettingsSubScreenScaffold(
        title = stringResource(R.string.about),
        navController = navController,
    ) {
        // 1. App Header Card
        val appName = stringResource(R.string.app_name)
            .lowercase(Locale.getDefault())
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        val versionSubtitle = buildString {
            append(BuildConfig.VERSION_NAME)
            append(" • ")
            append(BuildConfig.ARCHITECTURE)
            if (BuildConfig.DEBUG) append(" • debug")
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(SettingsCardDark)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
            )

            Spacer(Modifier.width(18.dp))

            Column {
                Text(
                    text = appName,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SettingsTextPrimary,
                    letterSpacing = (-0.4).sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = versionSubtitle,
                    fontSize = 13.sp,
                    color = SettingsTextSecondary,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 2. Check for Updates Row
        SettingsGroupCard(modifier = Modifier.clip(RoundedCornerShape(20.dp))) {
            SettingsRowItem(
                title = if (checkingUpdate) {
                    stringResource(R.string.checking_for_updates)
                } else {
                    stringResource(R.string.check_for_updates_button)
                },
                icon = painterResource(R.drawable.update),
                showDivider = false,
                enabled = !checkingUpdate,
                onClick = {
                    checkingUpdate = true
                    coroutineScope.launch {
                        val release = AppUpdater.fetchLatestRelease()
                        checkingUpdate = false
                        if (release != null && AppUpdater.isNewerVersion(release.versionName)) {
                            availableUpdate = release
                        } else if (release != null) {
                            Toast.makeText(
                                context,
                                "Songfy sudah versi terbaru (${BuildConfig.VERSION_NAME})",
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                "Gagal memeriksa pembaruan.",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                },
                trailingContent = if (checkingUpdate) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    null
                },
            )
        }

        Spacer(Modifier.height(16.dp))

        // 3. Developer Hero Card (Looping Video + Name + Circular GitHub Avatar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141416)),
        ) {
            AboutHeroVideo(modifier = Modifier.fillMaxSize())

            // Bottom contrast gradient scrim for legible white text
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to Color.Transparent,
                            0.75f to Color.Black.copy(alpha = 0.58f),
                            1.0f to Color.Black.copy(alpha = 0.90f),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DEVELOPER_NAME,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.credits_lead_developer),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Spacer(Modifier.width(14.dp))

                val fallback = painterResource(R.drawable.small_icon)
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF202024),
                    modifier = Modifier
                        .size(68.dp)
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        .clip(CircleShape)
                        .clickable { uriHandler.openUri(GITHUB_URL) },
                ) {
                    AsyncImage(
                        model = GITHUB_AVATAR_URL,
                        contentDescription = DEVELOPER_NAME,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        placeholder = fallback,
                        fallback = fallback,
                        error = fallback,
                    )
                }
            }
        }

        // 4. Social Media (2 platforms: GitHub & Telegram)
        SettingsSectionLabel(text = stringResource(R.string.social_media))

        SettingsGroupCard(modifier = Modifier.clip(RoundedCornerShape(20.dp))) {
            SettingsRowItem(
                title = "GitHub",
                icon = painterResource(R.drawable.github),
                trailingText = "@$GITHUB_HANDLE",
                showDivider = true,
                onClick = { uriHandler.openUri(GITHUB_URL) },
            )
            SettingsRowItem(
                title = "Telegram",
                icon = painterResource(R.drawable.telegram),
                trailingText = "@$TELEGRAM_HANDLE",
                showDivider = false,
                onClick = { uriHandler.openUri(TELEGRAM_URL) },
            )
        }

        Spacer(Modifier.height(18.dp))

        // 5. Support Button Pill
        Button(
            onClick = { uriHandler.openUri("https://sociabuzz.com/fuyura/tribe") },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = SettingsTextPrimary,
                contentColor = MaterialTheme.colorScheme.background,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.buymeacoffee),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.buy_mo_a_coffee),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
            )
        }
    }
}
