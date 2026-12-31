package com.multitwitch.android.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.multitwitch.android.model.ChannelParser
import com.multitwitch.android.model.StreamPlatform
import com.multitwitch.android.model.StreamSource
import com.multitwitch.android.player.TwitchHtmlBuilder
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import com.multitwitch.android.ui.theme.YouTubeRed

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePickerDialog(
    onDismiss: () -> Unit,
    onVideoPicked: (StreamSource) -> Unit
) {
    var detectedVideoId by remember { mutableStateOf<String?>(null) }
    var detectedTitle by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TwitchBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(TwitchSurface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(YouTubeRed)
                    )
                    Text(
                        text = "Browse YouTube",
                        color = TwitchTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Close YouTube browser",
                        tint = TwitchTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = TwitchBorder, thickness = 1.dp)

            AndroidView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(AndroidColor.parseColor("#0E0E10"))
                        isFocusable = true
                        isFocusableInTouchMode = true

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            loadsImagesAutomatically = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            useWideViewPort = true
                            loadWithOverviewMode = true
                        }

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                super.onReceivedTitle(view, title)
                                val cleaned = cleanYouTubePageTitle(title)
                                if (cleaned != null) {
                                    detectedTitle = cleaned
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                // Block vnd.youtube:// / intent:// redirects to native YouTube app
                                if (scheme != "http" && scheme != "https") {
                                    return true
                                }
                                ChannelParser.extractYouTubeVideoId(uri.toString())?.let { id ->
                                    detectedVideoId = id
                                }
                                return false
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView?,
                                url: String?,
                                isReload: Boolean
                            ) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                val vid = url?.let { ChannelParser.extractYouTubeVideoId(it) }
                                detectedVideoId = vid
                                if (vid != null) {
                                    cleanYouTubePageTitle(view?.title)?.let { detectedTitle = it }
                                }
                            }
                        }

                        loadUrl(TwitchHtmlBuilder.YOUTUBE_BROWSE_URL)
                    }
                },
                onRelease = { webView ->
                    CookieManager.getInstance().flush()
                    webView.stopLoading()
                    webView.destroy()
                }
            )

            HorizontalDivider(color = TwitchBorder, thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TwitchSurface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val vid = detectedVideoId
                if (vid != null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Text(
                            text = detectedTitle ?: "YouTube Video",
                            color = TwitchTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ID: $vid",
                            color = TwitchTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = {
                            onVideoPicked(
                                StreamSource(
                                    platform = StreamPlatform.YOUTUBE,
                                    sourceId = vid,
                                    initialTitle = detectedTitle
                                )
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = YouTubeRed,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Add Video", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "Search and open any YouTube video or livestream, then tap Add Video.",
                        color = TwitchTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

private fun cleanYouTubePageTitle(rawTitle: String?): String? {
    val trimmed = rawTitle?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.equals("YouTube", ignoreCase = true)) return null
    return trimmed.removeSuffix(" - YouTube").trim().takeIf { it.isNotEmpty() }
}
