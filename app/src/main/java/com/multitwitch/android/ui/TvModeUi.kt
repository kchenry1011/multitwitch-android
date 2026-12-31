package com.multitwitch.android.ui

import android.view.ContextThemeWrapper
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.multitwitch.android.R
import com.multitwitch.android.cast.CastUiState
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.player.TwitchWebViewPool
import com.multitwitch.android.tv.DiscoveredTv
import com.multitwitch.android.tv.TvDeviceInfo
import com.multitwitch.android.tv.TvRemoteClientState
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchSurfaceHigh
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import kotlinx.coroutines.delay

/**
 * Full-screen Google TV receiver mode. Displays a clean "Ready for your phone" splash screen
 * when idle, and edge-to-edge 16:9 multi-stream video (Twitch + YouTube) with zero clutter
 * once controlled from the Pixel app over local Wi-Fi.
 */
@Composable
fun TvReceiverScreen(
    deviceName: String,
    serverPort: Int,
    streams: List<StreamItem>,
    focusedStreamId: String?,
    webViewPool: TwitchWebViewPool,
    onStreamReady: (String) -> Unit,
    onStreamOfflineChanged: (String, Boolean) -> Unit,
    onStreamTitleChanged: (String, String) -> Unit
) {
    var localIp by remember { mutableStateOf(TvDeviceInfo.getLocalIpv4Address()) }
    LaunchedEffect(streams.isEmpty()) {
        while (streams.isEmpty()) {
            localIp = TvDeviceInfo.getLocalIpv4Address()
            delay(5000)
        }
    }

    // Pause unfocused streams on TV when Focus mode is active; when in Grid, mute first,
    // unmute second, and re-kick playback so Android Chromium audio-focus handoff never leaves
    // the newly muted sibling stream paused.
    LaunchedEffect(
        streams.map { "${it.id}:${it.isMuted}" },
        focusedStreamId
    ) {
        if (streams.isEmpty()) return@LaunchedEffect
        if (focusedStreamId != null && streams.any { it.id == focusedStreamId }) {
            val focused = streams.first { it.id == focusedStreamId }
            webViewPool.pauseAllExcept(focusedStreamId)
            webViewPool.setQualityMode(focusedStreamId, "auto")
            delay(100)
            webViewPool.ensurePlaying(focusedStreamId, focused.isMuted)
        } else {
            val isMultiGrid = streams.size > 1
            // Cap multi-stream tiles so TV hardware decoders stay buttery smooth across all tiles:
            // audible tile up to 720p, muted sibling tiles at 480p30; single stream gets full Auto (1080p60).
            streams.forEach { stream ->
                val qualityMode = when {
                    !isMultiGrid -> "auto"
                    stream.isMuted -> "grid_secondary"
                    else -> "grid_primary"
                }
                webViewPool.setQualityMode(stream.id, qualityMode)
            }
            // 1. Mute all muted tiles first so their WebViews release Android audio focus cleanly
            streams.filter { it.isMuted }.forEach { stream ->
                webViewPool.setMuted(stream.id, true)
            }
            delay(120)
            // 2. Unmute audible tile(s) and ensure every tile in the grid is actively playing
            streams.filter { !it.isMuted }.forEach { stream ->
                webViewPool.ensurePlaying(stream.id, false)
            }
            delay(250)
            streams.forEach { stream ->
                webViewPool.ensurePlaying(stream.id, stream.isMuted)
            }
        }
    }

    // Brief auto-fading OSD toast whenever audio/focus/lineup updates from the phone
    val unmutedName = streams.firstOrNull { !it.isMuted }?.displayName
    val focusedName = streams.firstOrNull { it.id == focusedStreamId }?.displayName
    var osdText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(streams.map { "${it.id}:${it.isMuted}" }, focusedStreamId) {
        if (streams.isEmpty()) {
            osdText = null
            return@LaunchedEffect
        }
        osdText = when {
            focusedName != null -> "Focus: $focusedName"
            unmutedName != null -> "Audio: $unmutedName"
            else -> "Grid • ${streams.size} stream${if (streams.size == 1) "" else "s"} (Muted)"
        }
        delay(2200)
        osdText = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (streams.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(TwitchPurple),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.GridView,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "MultiTwitch TV",
                        color = TwitchTextPrimary,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Open MultiTwitch on your phone and tap the TV icon to play Twitch & YouTube streams here.",
                    color = TwitchTextSecondary,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(TwitchSurface)
                        .border(BorderStroke(1.dp, TwitchBorder), RoundedCornerShape(14.dp))
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4ADE80))
                        )
                        Text(
                            text = deviceName,
                            color = TwitchTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = if (localIp != null) {
                            "Wi-Fi address: $localIp:$serverPort"
                        } else {
                            "Waiting for Wi-Fi network..."
                        },
                        color = TwitchPurple,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            MultiTwitchStreamGrid(
                streams = streams,
                focusedStreamId = focusedStreamId,
                showOverlays = false,
                webViewPool = webViewPool,
                onStreamReady = onStreamReady,
                onStreamOfflineChanged = onStreamOfflineChanged,
                onStreamTitleChanged = onStreamTitleChanged,
                onToggleMute = {},
                onSoloAudio = {},
                onToggleFocus = {},
                onReloadStream = {},
                onRemoveStream = {},
                modifier = Modifier.fillMaxSize()
            )

            AnimatedVisibility(
                visible = osdText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC0E0E10))
                        .border(BorderStroke(1.dp, TwitchBorder), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = osdText.orEmpty(),
                        color = TwitchTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Top bar TV/Cast icon button on phones. Always visible; turns purple with a green indicator
 * dot when connected to either MultiTwitch Google TV (Wi-Fi) or Chromecast.
 */
@Composable
fun TvConnectTopBarButton(
    isConnected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isConnected) TwitchSurfaceHigh else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = AppIcons.Cast,
            contentDescription = if (isConnected) "Connected to TV" else "Send to TV",
            tint = if (isConnected) TwitchPurple else TwitchTextSecondary,
            modifier = Modifier.size(17.dp)
        )
        if (isConnected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4ADE80))
            )
        }
    }
}

/**
 * Unified "Send to TV" picker dialog on phones:
 * 1) MultiTwitch Google TV over Wi-Fi (auto-discovered via mDNS + manual/saved IP — plays Twitch & YouTube)
 * 2) Chromecast receiver fallback (for YouTube) + Cast App ID setup
 */
@Composable
fun SendToTvDialog(
    tvRemoteState: TvRemoteClientState,
    castState: CastUiState,
    onDismiss: () -> Unit,
    onConnectDiscoveredTv: (DiscoveredTv) -> Unit,
    onConnectManualHost: (String) -> Unit,
    onDisconnectTv: () -> Unit,
    onDisconnectCast: () -> Unit,
    onOpenCastSetup: () -> Unit
) {
    var ipInput by remember(tvRemoteState.lastSavedHost) {
        mutableStateOf(tvRemoteState.lastSavedHost)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TwitchSurface,
        titleContentColor = TwitchTextPrimary,
        textContentColor = TwitchTextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Tv,
                    contentDescription = null,
                    tint = TwitchPurple,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Send to TV",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Active connection status banner
                val activeTv = tvRemoteState.connectedTv
                if (activeTv != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TwitchPurple.copy(alpha = 0.16f))
                            .border(BorderStroke(1.dp, TwitchPurple), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connected to ${activeTv.name}",
                                color = TwitchTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${activeTv.host}:${activeTv.port} • Twitch & YouTube",
                                color = TwitchTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        TextButton(onClick = {
                            onDisconnectTv()
                            onDismiss()
                        }) {
                            Text("Stop", color = Color(0xFFFF8A80), fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else if (castState.isConnected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TwitchPurple.copy(alpha = 0.16f))
                            .border(BorderStroke(1.dp, TwitchPurple), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Casting to ${castState.deviceName ?: "Chromecast"}",
                                color = TwitchTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Chromecast Web Receiver",
                                color = TwitchTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        TextButton(onClick = {
                            onDisconnectCast()
                            onDismiss()
                        }) {
                            Text("Stop", color = Color(0xFFFF8A80), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Section 1: Native MultiTwitch Google TV over Wi-Fi
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "MultiTwitch Google TV (Twitch & YouTube)",
                        color = TwitchTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Open MultiTwitch on your Google TV, then tap it below or enter its Wi-Fi IP.",
                        color = TwitchTextSecondary,
                        fontSize = 12.sp
                    )

                    if (tvRemoteState.discoveredTvs.isNotEmpty()) {
                        for (tv in tvRemoteState.discoveredTvs) {
                            val isCurrent = tvRemoteState.connectedTv?.key == tv.key
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isCurrent) TwitchSurfaceHigh else TwitchBg)
                                    .border(
                                        BorderStroke(1.dp, if (isCurrent) TwitchPurple else TwitchBorder),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = !tvRemoteState.isConnecting) {
                                        onConnectDiscoveredTv(tv)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Tv,
                                        contentDescription = null,
                                        tint = TwitchPurple,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = tv.name,
                                            color = TwitchTextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${tv.host}:${tv.port}",
                                            color = TwitchTextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Text(
                                    text = if (isCurrent) "Active" else "Connect",
                                    color = if (isCurrent) Color(0xFF4ADE80) else TwitchPurple,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Scanning Wi-Fi for MultiTwitch TV...",
                            color = TwitchTextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = ipInput,
                            onValueChange = { ipInput = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("TV IP address", fontSize = 12.sp) },
                            placeholder = { Text("192.168.1.50", fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (ipInput.isNotBlank() && !tvRemoteState.isConnecting) {
                                    onConnectManualHost(ipInput)
                                }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TwitchPurple,
                                unfocusedBorderColor = TwitchBorder,
                                focusedTextColor = TwitchTextPrimary,
                                unfocusedTextColor = TwitchTextPrimary
                            )
                        )
                        Button(
                            onClick = { onConnectManualHost(ipInput) },
                            enabled = ipInput.isNotBlank() && !tvRemoteState.isConnecting,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TwitchPurple,
                                contentColor = Color.White
                            )
                        ) {
                            if (tvRemoteState.isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Connect", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (!tvRemoteState.lastError.isNullOrBlank()) {
                        Text(
                            text = tvRemoteState.lastError,
                            color = Color(0xFFFF8A80),
                            fontSize = 12.sp
                        )
                    }
                }

                HorizontalDivider(color = TwitchBorder, thickness = 1.dp)

                // Section 2: Chromecast fallback (YouTube)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Chromecast (YouTube)",
                        color = TwitchTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (castState.hasCustomAppId && !castState.needsRestartForNewAppId) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(TwitchSurfaceHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AndroidView(
                                        modifier = Modifier.size(32.dp),
                                        factory = { ctx ->
                                            val themedCtx = ContextThemeWrapper(ctx, R.style.Theme_MultiTwitch)
                                            MediaRouteButton(themedCtx).apply {
                                                layoutParams = ViewGroup.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT
                                                )
                                                setAlwaysVisible(true)
                                                try {
                                                    CastButtonFactory.setUpMediaRouteButton(ctx.applicationContext, this)
                                                } catch (_: Exception) {
                                                }
                                            }
                                        }
                                    )
                                }
                                Text(
                                    text = "Tap icon to pick Cast device",
                                    color = TwitchTextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenCastSetup()
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Set up Chromecast", color = TwitchTextPrimary, fontSize = 12.sp)
                            }
                        }

                        TextButton(onClick = {
                            onDismiss()
                            onOpenCastSetup()
                        }) {
                            Text("App ID", color = TwitchTextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TwitchTextSecondary)
            }
        }
    )
}
