package com.metrolist.music.ui.screens.account

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import com.metrolist.innertube.YouTube
import com.metrolist.music.LocalSyncUtils
import com.metrolist.music.R
import com.metrolist.music.constants.AccountChannelHandleKey
import com.metrolist.music.constants.AccountEmailKey
import com.metrolist.music.constants.AccountImageUrlKey
import com.metrolist.music.constants.AccountNameKey
import com.metrolist.music.constants.DataSyncIdKey
import com.metrolist.music.constants.HasCompletedAuthOnboardingKey
import com.metrolist.music.constants.InnerTubeCookieKey
import com.metrolist.music.constants.VisitorDataKey
import com.metrolist.music.constants.YtmSyncKey
import com.metrolist.music.utils.dataStore
import com.songfy.ui.isSongfyDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginScreen(
    navController: NavController,
    onLoginSuccess: () -> Unit = { navController.navigateUp() },
) {
    val context = LocalContext.current
    val syncUtils = LocalSyncUtils.current
    val scope = rememberCoroutineScope()
    val isDark = isSongfyDarkTheme()
    val chromeBg = if (isDark) Color(0xFF141419) else MaterialTheme.colorScheme.surfaceContainerLow
    val primaryText = MaterialTheme.colorScheme.onSurface

    var webView: WebView? by remember { mutableStateOf(null) }
    var visitorData by remember { mutableStateOf("") }
    var dataSyncId by remember { mutableStateOf("") }
    var completed by remember { mutableStateOf(false) }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(chromeBg)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { navController.navigateUp() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = "Kembali",
                    tint = primaryText,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Masuk dengan Google",
                color = primaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.setSupportZoom(true)
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onRetrieveVisitorData(newVisitorData: String?) {
                                if (!newVisitorData.isNullOrBlank()) visitorData = newVisitorData
                            }

                            @JavascriptInterface
                            fun onRetrieveDataSyncId(newDataSyncId: String?) {
                                if (!newDataSyncId.isNullOrBlank()) {
                                    dataSyncId = newDataSyncId.substringBefore("||")
                                }
                            }
                        },
                        "Android",
                    )

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            if (url != null && url.startsWith("https://music.youtube.com")) {
                                view.loadUrl("javascript:Android.onRetrieveVisitorData(window.yt.config_.VISITOR_DATA)")
                                view.loadUrl("javascript:Android.onRetrieveDataSyncId(window.yt.config_.DATASYNC_ID)")

                                val cookie = CookieManager.getInstance().getCookie(url).orEmpty()
                                if (cookie.contains("SAPISID") && !completed) {
                                    completed = true
                                    scope.launch(Dispatchers.IO) {
                                        YouTube.cookie = cookie
                                        if (visitorData.isNotBlank()) YouTube.visitorData = visitorData
                                        if (dataSyncId.isNotBlank()) YouTube.dataSyncId = dataSyncId
                                        YouTube.useLoginForBrowse = true

                                        val info = YouTube.accountInfo().getOrNull()
                                        context.dataStore.edit { prefs ->
                                            prefs[InnerTubeCookieKey] = cookie
                                            prefs[HasCompletedAuthOnboardingKey] = true
                                            prefs[YtmSyncKey] = true
                                            if (visitorData.isNotBlank()) prefs[VisitorDataKey] = visitorData
                                            if (dataSyncId.isNotBlank()) prefs[DataSyncIdKey] = dataSyncId
                                            info?.name?.let { prefs[AccountNameKey] = it }
                                            info?.email?.let { prefs[AccountEmailKey] = it }
                                            info?.channelHandle?.let { prefs[AccountChannelHandleKey] = it }
                                            info?.thumbnailUrl?.let { prefs[AccountImageUrlKey] = it }
                                        }
                                        syncUtils.syncSavedPlaylists()
                                        syncUtils.syncLikedSongs()
                                        syncUtils.syncLibrarySongs()
                                        syncUtils.syncLikedAlbums()
                                        syncUtils.syncArtistsSubscriptions()
                                        syncUtils.syncAutoSyncPlaylists()
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Akun Google terhubung!", Toast.LENGTH_SHORT).show()
                                            onLoginSuccess()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val loginUrl = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
                    val cm = CookieManager.getInstance()
                    cm.removeAllCookies {
                        cm.flush()
                        loadUrl(loginUrl)
                    }
                    webView = this
                }
            },
        )
    }
}
