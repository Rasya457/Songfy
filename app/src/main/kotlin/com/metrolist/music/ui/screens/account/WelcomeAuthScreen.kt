package com.metrolist.music.ui.screens.account

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.music.R
import com.metrolist.music.ui.component.applePressScale
import com.songfy.ui.isSongfyDarkTheme

internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
fun WelcomeAuthScreen(
    onFinished: () -> Unit,
    onOpenYouTubeLogin: () -> Unit,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isDark = isSongfyDarkTheme()

    val pageBg = if (isDark) Color(0xFF0A0A0D) else MaterialTheme.colorScheme.background
    val cardBg = if (isDark) Color(0xFF141419) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val secondaryBg = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val primaryText = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Minimalist editorial header
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(0.75.dp, cardBorder, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.music_note),
                        contentDescription = null,
                        tint = primaryText,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Text(
                    text = "Musik kamu,\ntersimpan aman.",
                    color = primaryText,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.8).sp,
                    fontWeight = FontWeight.Bold,
                )

                Text(
                    text = "Masuk untuk menyimpan lagu dan playlist ke cloud, hubungkan YouTube Music, atau mulai langsung sebagai Guest.",
                    color = secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            }

            // 21st.dev-inspired minimalist auth card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(cardBg)
                    .border(0.75.dp, cardBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.localLikedCount > 0 || state.localPlaylistsCount > 0) {
                    Text(
                        text = "Data lokal terdeteksi: ${state.localLikedCount} lagu disukai & ${state.localPlaylistsCount} playlist akan otomatis tersimpan saat kamu mendaftar.",
                        color = primaryText.copy(alpha = 0.85f),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(secondaryBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }

                state.error?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.5.sp,
                    )
                }

                // 1. Primary CTA: Google Sign-In (Songfy Cloud Account)
                val googleInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        if (activity != null) {
                            viewModel.signInWithGoogle(
                                activity = activity,
                                autoMigrateGuestData = true,
                                onSuccess = onFinished,
                            )
                        }
                    },
                    enabled = !state.isSigningIn && activity != null,
                    interactionSource = googleInteraction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .applePressScale(googleInteraction, pressedScale = 0.96f),
                ) {
                    if (state.isSigningIn) {
                        CircularProgressIndicator(
                            color = onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Menghubungkan Google...", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.login),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Daftar / Masuk dengan Google", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    }
                }

                // 2. Secondary CTA: YouTube Music Login
                val ytmInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .applePressScale(ytmInteraction, pressedScale = 0.96f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(secondaryBg)
                        .border(0.75.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = ytmInteraction,
                            indication = null,
                            onClick = onOpenYouTubeLogin,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.play),
                            contentDescription = null,
                            tint = primaryText,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Login YouTube Music",
                            color = primaryText,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
                    Text(
                        text = "atau",
                        color = secondaryText,
                        fontSize = 12.sp,
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
                }

                // 3. Calm Tertiary CTA: Guest Mode
                val guestInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .applePressScale(guestInteraction, pressedScale = 0.97f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = guestInteraction,
                            indication = null,
                        ) {
                            viewModel.completeOnboardingAsGuest(onFinished)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Lanjut sebagai Guest (tanpa login)",
                        color = primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Text(
                text = "Di mode Guest, lagu & playlist tersimpan lokal di HP. Kamu bisa mendaftar dengan Google kapan saja lewat Settings untuk menyimpan data Guest ke cloud.",
                color = secondaryText,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
        }
    }
}
