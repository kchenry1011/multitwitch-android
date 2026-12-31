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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.multitwitch.android.player.TwitchHtmlBuilder
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary

@Composable
fun TwitchAccountDialog(
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onLoginSuccess: () -> Unit,
    onRefreshChats: () -> Unit,
    onSignOut: () -> Unit
) {
    var showLoginWebView by remember(isLoggedIn) { mutableStateOf(!isLoggedIn) }

    if (!showLoginWebView && isLoggedIn) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = TwitchSurface,
            titleContentColor = TwitchTextPrimary,
            textContentColor = TwitchTextSecondary,
            title = {
                Text(
                    text = "Twitch Account",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You are signed in to Twitch. Your session is saved locally so chat, channel points, and predictions stay logged in.",
                        fontSize = 14.sp,
                        color = TwitchTextSecondary
                    )
                    OutlinedButton(
                        onClick = {
                            onRefreshChats()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Refresh Open Chats", color = TwitchTextPrimary)
                    }
                    OutlinedButton(
                        onClick = { showLoginWebView = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Open Twitch Login Page", color = TwitchTextPrimary)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onSignOut) {
                    Text("Sign Out", color = Color(0xFFFF6B6B))
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TwitchPurple,
                        contentColor = Color.White
                    )
                ) {
                    Text("Done")
                }
            }
        )
        return
    }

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
                Text(
                    text = "Sign in to Twitch",
                    color = TwitchTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            CookieManager.getInstance().flush()
                            val cookies = CookieManager.getInstance()
                                .getCookie("https://www.twitch.tv").orEmpty()
                            if (cookies.contains("auth-token=")) {
                                onLoginSuccess()
                            } else {
                                onDismiss()
                            }
                        }
                    ) {
                        Text("Done", color = TwitchPurple, fontWeight = FontWeight.SemiBold)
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
                            contentDescription = "Close login",
                            tint = TwitchTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = TwitchBorder, thickness = 1.dp)

            TwitchLoginWebView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                onLoginDetected = onLoginSuccess
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TwitchLoginWebView(
    modifier: Modifier = Modifier,
    onLoginDetected: () -> Unit
) {
    var notified by remember { mutableStateOf(false) }

    AndroidView(
        modifier = modifier,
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

                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val scheme = request?.url?.scheme?.lowercase().orEmpty()
                        return scheme != "http" && scheme != "https"
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        cookieManager.flush()
                        val currentUrl = url.orEmpty().lowercase()
                        val cookies = cookieManager.getCookie("https://www.twitch.tv").orEmpty()
                        val hasAuth = cookies.contains("auth-token=")
                        val leftLoginPage = currentUrl.contains("twitch.tv") &&
                            !currentUrl.contains("/login") &&
                            !currentUrl.contains("/signup") &&
                            !currentUrl.contains("passport.twitch.tv")
                        if (hasAuth && leftLoginPage && !notified) {
                            notified = true
                            onLoginDetected()
                        }
                    }
                }

                loadUrl(TwitchHtmlBuilder.LOGIN_URL)
            }
        },
        onRelease = { webView ->
            CookieManager.getInstance().flush()
            webView.stopLoading()
            webView.destroy()
        }
    )
}
