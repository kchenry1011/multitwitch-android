package com.multitwitch.android.ui

import android.content.res.Configuration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.multitwitch.android.cast.CastUiState
import com.multitwitch.android.layout.GridLayoutCalculator
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.model.StreamSource
import com.multitwitch.android.player.TwitchWebViewPool
import com.multitwitch.android.tv.DiscoveredTv
import com.multitwitch.android.tv.TvRemoteClientState
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchSurfaceHigh
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun MultiTwitchAppScreen(
    uiState: MultiTwitchUiState,
    castState: CastUiState,
    tvRemoteState: TvRemoteClientState,
    webViewPool: TwitchWebViewPool,
    onSetSources: (List<StreamSource>) -> Unit,
    onAppendSource: (StreamSource) -> Unit,
    onResumeLastSession: () -> Unit,
    onStreamReady: (String) -> Unit,
    onStreamOfflineChanged: (String, Boolean) -> Unit,
    onStreamTitleChanged: (String, String) -> Unit,
    onToggleMute: (String) -> Unit,
    onSoloAudio: (String) -> Unit,
    onSelectStreamOnTv: (String) -> Unit,
    onToggleFocus: (String) -> Unit,
    onCycleTvFocus: (Int) -> Unit,
    onToggleFavoriteSource: (StreamSource) -> Unit,
    onToggleFavoriteById: (String) -> Unit,
    onReloadStream: (String) -> Unit,
    onRemoveStream: (String) -> Unit,
    onToggleChat: () -> Unit,
    onToggleLandscapeChatStyle: () -> Unit,
    onCycleLandscapeChatMode: () -> Unit,
    onSetChatOverlayOpacity: (Float) -> Unit,
    onToggleLandscapeChatSide: () -> Unit,
    onSelectChatStream: (String) -> Unit,
    onTogglePortraitLayoutMode: () -> Unit,
    onSelectSingleStream: (String) -> Unit,
    onCycleSingleStream: (Int) -> Unit,
    onToggleOverlays: () -> Unit,
    onToggleImmersive: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenAccount: () -> Unit,
    onDismissAccount: () -> Unit,
    onLoginSuccess: () -> Unit,
    onRefreshChats: () -> Unit,
    onSignOut: () -> Unit,
    onOpenTvConnect: () -> Unit,
    onDismissTvConnect: () -> Unit,
    onConnectDiscoveredTv: (DiscoveredTv) -> Unit,
    onConnectManualTvHost: (String) -> Unit,
    onDisconnectTvRemote: () -> Unit,
    onOpenCastSetup: () -> Unit,
    onDismissCastSetup: () -> Unit,
    onSaveCastAppId: (String) -> Unit,
    onDisconnectCast: () -> Unit,
    onOpenStreamEditor: () -> Unit,
    onDismissStreamEditor: () -> Unit,
    onOpenYouTubePicker: () -> Unit,
    onDismissYouTubePicker: () -> Unit
) {
    val isRemoteTvConnected = tvRemoteState.isConnected || castState.isConnected
    val remoteDeviceName = tvRemoteState.connectedTv?.name ?: castState.deviceName ?: "TV"
    val favoriteIds = remember(uiState.favorites) { uiState.favorites.map { it.id }.toSet() }
    val onDisconnectActiveTv: () -> Unit = {
        if (tvRemoteState.isConnected) onDisconnectTvRemote()
        if (castState.isConnected) onDisconnectCast()
    }
    // Video-only edge-to-edge view when in Android Picture-in-Picture mode
    if (uiState.isInPipMode && uiState.streams.isNotEmpty()) {
        PipVideoOnlyView(
            streams = uiState.streams,
            pipStreamId = uiState.pipStreamId,
            switchToken = uiState.pipSwitchToken,
            webViewPool = webViewPool,
            onStreamReady = onStreamReady,
            onStreamOfflineChanged = onStreamOfflineChanged,
            onStreamTitleChanged = onStreamTitleChanged
        )
        return
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val usePortraitSingleSwipe = !isLandscape &&
        uiState.streams.size > 1 &&
        uiState.portraitLayoutMode == PortraitLayoutMode.SINGLE_SWIPE
    val isLandscapeOverlayChat = isLandscape &&
        uiState.showChat &&
        uiState.landscapeChatStyle == LandscapeChatStyle.OVERLAY

    // Sync transparent CSS mode on chat WebViews whenever entering/leaving landscape overlay chat
    LaunchedEffect(isLandscapeOverlayChat) {
        webViewPool.setChatTransparentMode(isLandscapeOverlayChat)
    }

    // Pause off-screen streams whenever portrait Single/Swipe mode is active;
    // resume all when switching back to Grid or rotating to landscape (unless playing on TV).
    LaunchedEffect(
        isRemoteTvConnected,
        usePortraitSingleSwipe,
        uiState.activeSingleStreamId,
        uiState.focusedStreamId,
        uiState.streams.map { "${it.id}:${it.isMuted}" }
    ) {
        if (uiState.streams.isEmpty()) return@LaunchedEffect
        if (isRemoteTvConnected) {
            webViewPool.pausePlayersOnly()
        } else if (usePortraitSingleSwipe) {
            val active = uiState.activeSingleStreamId
                ?.takeIf { id -> uiState.streams.any { it.id == id } }
                ?: uiState.streams.first().id
            webViewPool.pauseAllExcept(active)
            webViewPool.setQualityMode(active, "auto")
        } else if (uiState.focusedStreamId != null) {
            webViewPool.pauseAllExcept(uiState.focusedStreamId)
            webViewPool.setQualityMode(uiState.focusedStreamId, "auto")
        } else {
            val isMultiGrid = uiState.streams.size > 1
            uiState.streams.forEach { stream ->
                val qualityMode = when {
                    !isMultiGrid -> "auto"
                    stream.isMuted -> "grid_secondary"
                    else -> "grid_primary"
                }
                webViewPool.setQualityMode(stream.id, qualityMode)
            }
            webViewPool.resumeAll()
        }
    }

    // Live tint slider visibility (toggled via droplet icon in overlay mode)
    var showTintSlider by remember { mutableStateOf(false) }
    LaunchedEffect(isLandscapeOverlayChat) {
        if (!isLandscapeOverlayChat) showTintSlider = false
    }

    // Brief status toast when toggling landscape chat mode inside fullscreen
    var fullscreenStatusToast by remember { mutableStateOf<String?>(null) }
    var toastSeq by remember { mutableStateOf(0) }
    LaunchedEffect(toastSeq) {
        if (fullscreenStatusToast != null) {
            delay(1500)
            fullscreenStatusToast = null
        }
    }

    val rootModifier = if (uiState.isImmersive) {
        Modifier
            .fillMaxSize()
            .background(TwitchBg)
    } else {
        Modifier
            .fillMaxSize()
            .background(TwitchBg)
            .safeDrawingPadding()
    }

    Box(modifier = rootModifier) {
        if (uiState.streams.isEmpty()) {
            WelcomeScreen(
                lastSavedSources = uiState.lastSavedSources,
                favorites = uiState.favorites,
                isTwitchLoggedIn = uiState.isTwitchLoggedIn,
                isTvConnected = isRemoteTvConnected,
                connectedTvName = if (isRemoteTvConnected) remoteDeviceName else null,
                onStartWatching = onSetSources,
                onResumeLastSession = onResumeLastSession,
                onToggleFavorite = onToggleFavoriteSource,
                onOpenYouTubePicker = onOpenYouTubePicker,
                onOpenAccount = onOpenAccount,
                onOpenTvConnect = onOpenTvConnect
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!uiState.isImmersive || isRemoteTvConnected) {
                    TopControlBar(
                        streamCount = uiState.streams.size,
                        isLandscape = isLandscape,
                        portraitLayoutMode = uiState.portraitLayoutMode,
                        showChat = uiState.showChat,
                        landscapeChatStyle = uiState.landscapeChatStyle,
                        landscapeChatOnLeft = uiState.landscapeChatOnLeft,
                        showOverlays = uiState.showOverlays,
                        isTwitchLoggedIn = uiState.isTwitchLoggedIn,
                        isTvConnected = isRemoteTvConnected,
                        onOpenStreamEditor = onOpenStreamEditor,
                        onTogglePortraitLayoutMode = onTogglePortraitLayoutMode,
                        onToggleChat = onToggleChat,
                        onToggleLandscapeChatStyle = onToggleLandscapeChatStyle,
                        showTintSlider = showTintSlider,
                        onToggleTintSlider = { showTintSlider = !showTintSlider },
                        onToggleLandscapeChatSide = onToggleLandscapeChatSide,
                        onToggleOverlays = onToggleOverlays,
                        onOpenAccount = onOpenAccount,
                        onOpenTvConnect = onOpenTvConnect,
                        onEnterPip = onEnterPip,
                        onEnterImmersive = onToggleImmersive
                    )
                    HorizontalDivider(color = TwitchBorder, thickness = 1.dp)
                }

                if (isRemoteTvConnected) {
                    // Phone becomes a dedicated TV Remote + Full-Height Chat screen while playing on TV
                    CastRemoteControlPanel(
                        deviceName = remoteDeviceName,
                        streams = uiState.streams,
                        favoriteIds = favoriteIds,
                        focusedStreamId = uiState.focusedStreamId,
                        onSelectStreamOnTv = onSelectStreamOnTv,
                        onToggleFocus = onToggleFocus,
                        onCycleTvFocus = onCycleTvFocus,
                        onToggleMute = onToggleMute,
                        onSoloAudio = onSoloAudio,
                        onToggleFavorite = onToggleFavoriteById,
                        onReloadOnTv = onReloadStream,
                        onDisconnect = onDisconnectActiveTv
                    )
                    MultiTwitchChatPanel(
                        streams = uiState.streams,
                        selectedStreamId = uiState.selectedChatId,
                        webViewPool = webViewPool,
                        onSelectStream = onSelectChatStream,
                        showChannelTabs = true,
                        isTransparentOverlay = false,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    val effectiveGridStreamCount = when {
                        usePortraitSingleSwipe -> 1
                        uiState.focusedStreamId != null -> 1
                        else -> uiState.streams.size
                    }

                    AdaptiveStreamAndChatLayout(
                        isLandscape = isLandscape,
                        showChat = uiState.showChat,
                        landscapeChatStyle = uiState.landscapeChatStyle,
                        landscapeChatOnLeft = uiState.landscapeChatOnLeft,
                        overlayBackgroundAlpha = uiState.chatOverlayAlpha,
                        effectiveStreamCount = effectiveGridStreamCount,
                        hasSwitcherBar = usePortraitSingleSwipe,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        streamContent = {
                            if (usePortraitSingleSwipe) {
                                SingleSwipeStreamView(
                                    streams = uiState.streams,
                                    favoriteIds = favoriteIds,
                                    activeStreamId = uiState.activeSingleStreamId,
                                    showOverlays = uiState.showOverlays,
                                    webViewPool = webViewPool,
                                    onStreamReady = onStreamReady,
                                    onStreamOfflineChanged = onStreamOfflineChanged,
                                    onStreamTitleChanged = onStreamTitleChanged,
                                    onToggleMute = onToggleMute,
                                    onToggleFavorite = onToggleFavoriteById,
                                    onReloadStream = onReloadStream,
                                    onRemoveStream = onRemoveStream,
                                    onSelectStream = onSelectSingleStream,
                                    onPrevStream = { onCycleSingleStream(-1) },
                                    onNextStream = { onCycleSingleStream(+1) }
                                )
                            } else {
                                MultiTwitchStreamGrid(
                                    streams = uiState.streams,
                                    favoriteIds = favoriteIds,
                                    focusedStreamId = uiState.focusedStreamId,
                                    showOverlays = uiState.showOverlays,
                                    webViewPool = webViewPool,
                                    onStreamReady = onStreamReady,
                                    onStreamOfflineChanged = onStreamOfflineChanged,
                                    onStreamTitleChanged = onStreamTitleChanged,
                                    onToggleMute = onToggleMute,
                                    onSoloAudio = onSoloAudio,
                                    onToggleFocus = onToggleFocus,
                                    onToggleFavorite = onToggleFavoriteById,
                                    onReloadStream = onReloadStream,
                                    onRemoveStream = onRemoveStream
                                )
                            }
                        },
                        chatContent = {
                            MultiTwitchChatPanel(
                                streams = uiState.streams,
                                selectedStreamId = if (usePortraitSingleSwipe) {
                                    uiState.activeSingleStreamId ?: uiState.selectedChatId
                                } else {
                                    uiState.selectedChatId
                                },
                                webViewPool = webViewPool,
                                onSelectStream = onSelectChatStream,
                                showChannelTabs = !usePortraitSingleSwipe,
                                isTransparentOverlay = isLandscapeOverlayChat,
                                overlayBackgroundAlpha = uiState.chatOverlayAlpha
                            )
                        }
                    )
                }
            }

            // Floating fullscreen pill controls (anchored bottom-left in landscape so they never block chat's Send button)
            if (uiState.isImmersive) {
                AnimatedVisibility(
                    visible = fullscreenStatusToast != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xCC0E0E10))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = fullscreenStatusToast.orEmpty(),
                            color = TwitchTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                val pillAlignment = when {
                    !isLandscape -> Alignment.BottomEnd
                    uiState.showChat && uiState.landscapeChatOnLeft -> Alignment.BottomEnd
                    else -> Alignment.BottomStart
                }

                Row(
                    modifier = Modifier
                        .align(pillAlignment)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xA618181B))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isLandscape) {
                        // Cycle landscape chat: Off -> Side -> Overlay (transparent) -> Off
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val nextLabel = when {
                                        !uiState.showChat -> if (uiState.landscapeChatOnLeft) "Chat: Side (Left)" else "Chat: Side (Right)"
                                        uiState.landscapeChatStyle == LandscapeChatStyle.SIDE -> "Chat: Transparent Overlay"
                                        else -> "Chat: Off"
                                    }
                                    onCycleLandscapeChatMode()
                                    fullscreenStatusToast = nextLabel
                                    toastSeq++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLandscapeOverlayChat) AppIcons.Layers else AppIcons.Chat,
                                contentDescription = "Cycle landscape chat mode",
                                tint = if (uiState.showChat) TwitchPurple else TwitchTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (uiState.showChat) {
                            // Flip chat Left <-> Right
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        val nextSide = if (uiState.landscapeChatOnLeft) "Right" else "Left"
                                        onToggleLandscapeChatSide()
                                        fullscreenStatusToast = "Chat Side: $nextSide"
                                        toastSeq++
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.SwapHoriz,
                                    contentDescription = "Flip chat side",
                                    tint = TwitchTextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (isLandscapeOverlayChat) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (showTintSlider) TwitchSurfaceHigh else Color.Transparent)
                                    .clickable { showTintSlider = !showTintSlider },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.Opacity,
                                    contentDescription = "Adjust chat tint",
                                    tint = if (showTintSlider) TwitchPurple else TwitchTextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleImmersive),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.FullscreenExit,
                            contentDescription = "Exit fullscreen",
                            tint = TwitchTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Live 0-100% chat tint slider popover (works in both fullscreen & normal landscape overlay)
            if (showTintSlider && isLandscapeOverlayChat) {
                val sliderAlign = when {
                    !uiState.isImmersive -> Alignment.TopEnd
                    uiState.landscapeChatOnLeft -> Alignment.BottomEnd
                    else -> Alignment.BottomStart
                }
                val sliderTopPadding = if (!uiState.isImmersive) 56.dp else 0.dp
                val sliderBottomPadding = if (uiState.isImmersive) 64.dp else 0.dp

                Row(
                    modifier = Modifier
                        .align(sliderAlign)
                        .padding(
                            start = 14.dp,
                            end = 14.dp,
                            top = sliderTopPadding,
                            bottom = sliderBottomPadding
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE618181B))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tint ${(uiState.chatOverlayAlpha * 100).roundToInt()}%",
                        color = TwitchTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(62.dp)
                    )
                    Slider(
                        value = uiState.chatOverlayAlpha,
                        onValueChange = onSetChatOverlayOpacity,
                        valueRange = 0f..1f,
                        modifier = Modifier.width(170.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = TwitchPurple,
                            activeTrackColor = TwitchPurple,
                            inactiveTrackColor = TwitchSurfaceHigh
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { showTintSlider = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = "Close tint slider",
                            tint = TwitchTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        if (uiState.showStreamEditor) {
            ChangeStreamsDialog(
                currentStreams = uiState.streams,
                favorites = uiState.favorites,
                onDismiss = onDismissStreamEditor,
                onToggleFavorite = onToggleFavoriteSource,
                onOpenYouTubePicker = {
                    onDismissStreamEditor()
                    onOpenYouTubePicker()
                },
                onApply = onSetSources
            )
        }

        if (uiState.showYouTubePicker) {
            YouTubePickerDialog(
                onDismiss = onDismissYouTubePicker,
                onVideoPicked = onAppendSource
            )
        }

        if (uiState.showAccountDialog) {
            TwitchAccountDialog(
                isLoggedIn = uiState.isTwitchLoggedIn,
                onDismiss = onDismissAccount,
                onLoginSuccess = onLoginSuccess,
                onRefreshChats = onRefreshChats,
                onSignOut = onSignOut
            )
        }

        if (uiState.showTvConnectDialog) {
            SendToTvDialog(
                tvRemoteState = tvRemoteState,
                castState = castState,
                onDismiss = onDismissTvConnect,
                onConnectDiscoveredTv = onConnectDiscoveredTv,
                onConnectManualHost = onConnectManualTvHost,
                onDisconnectTv = onDisconnectTvRemote,
                onDisconnectCast = onDisconnectCast,
                onOpenCastSetup = onOpenCastSetup
            )
        }

        if (uiState.showCastSetupDialog) {
            CastSetupDialog(
                castState = castState,
                onDismiss = onDismissCastSetup,
                onSaveAppId = onSaveCastAppId
            )
        }
    }
}

@Composable
private fun PipVideoOnlyView(
    streams: List<StreamItem>,
    pipStreamId: String?,
    switchToken: Int,
    webViewPool: TwitchWebViewPool,
    onStreamReady: (String) -> Unit,
    onStreamOfflineChanged: (String, Boolean) -> Unit,
    onStreamTitleChanged: (String, String) -> Unit
) {
    val activeStream = streams.firstOrNull { it.id == pipStreamId } ?: streams.first()
    val streamIndex = streams.indexOfFirst { it.id == activeStream.id }.coerceAtLeast(0)

    var showChannelToast by remember { mutableStateOf(false) }
    LaunchedEffect(activeStream.id, switchToken) {
        showChannelToast = true
        delay(2000)
        showChannelToast = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        key(activeStream.id) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        val webView = webViewPool.getOrCreatePlayer(
                            stream = activeStream,
                            onReady = { onStreamReady(activeStream.id) },
                            onOfflineChanged = { offline ->
                                onStreamOfflineChanged(activeStream.id, offline)
                            },
                            onTitleChanged = { title ->
                                onStreamTitleChanged(activeStream.id, title)
                            }
                        )
                        addView(
                            webView,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                        webView.onResume()
                        webView.post {
                            webViewPool.ensurePlaying(activeStream.id, activeStream.isMuted)
                        }
                    }
                },
                onRelease = { container ->
                    container.removeAllViews()
                }
            )
        }

        AnimatedVisibility(
            visible = showChannelToast,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
        ) {
            val label = if (streams.size > 1) {
                "${activeStream.displayName} (${streamIndex + 1}/${streams.size})"
            } else {
                activeStream.displayName
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC0E0E10))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = label,
                    color = TwitchTextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AdaptiveStreamAndChatLayout(
    isLandscape: Boolean,
    showChat: Boolean,
    landscapeChatStyle: LandscapeChatStyle,
    landscapeChatOnLeft: Boolean,
    overlayBackgroundAlpha: Float,
    effectiveStreamCount: Int,
    hasSwitcherBar: Boolean,
    modifier: Modifier = Modifier,
    streamContent: @Composable () -> Unit,
    chatContent: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val dividerPx = with(density) { 1.dp.roundToPx() }
    val spacingPx = with(density) { 3.dp.roundToPx() }
    val switcherBarPx = with(density) { 41.dp.roundToPx() }
    val targetSideChatPx = with(density) { 270.dp.roundToPx() }
    val targetOverlayChatPx = with(density) { 285.dp.roundToPx() }

    val isOverlay = isLandscape && showChat && landscapeChatStyle == LandscapeChatStyle.OVERLAY

    Layout(
        modifier = modifier.background(TwitchBg),
        content = {
            Box(modifier = Modifier.fillMaxSize()) { streamContent() }
            if (showChat) {
                Box(
                    modifier = Modifier.background(
                        if (isOverlay) {
                            Color.White.copy(alpha = (overlayBackgroundAlpha * 0.24f).coerceIn(0f, 0.16f))
                        } else {
                            TwitchBorder
                        }
                    )
                )
                Box(modifier = Modifier.fillMaxSize()) { chatContent() }
            }
        }
    ) { measurables, constraints ->
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight

        if (!showChat || measurables.size < 3) {
            val streamPlaceable = measurables[0].measure(Constraints.fixed(totalW, totalH))
            layout(totalW, totalH) {
                streamPlaceable.placeRelative(0, 0)
            }
        } else if (isLandscape && landscapeChatStyle == LandscapeChatStyle.OVERLAY) {
            // Full-bleed video across entire screen with translucent chat floating on left or right edge
            val chatW = min(targetOverlayChatPx, (totalW * 0.34f).roundToInt()).coerceAtLeast(1)
            val streamPlaceable = measurables[0].measure(Constraints.fixed(totalW, totalH))
            val dividerPlaceable = measurables[1].measure(Constraints.fixed(dividerPx, totalH))
            val chatPlaceable = measurables[2].measure(Constraints.fixed(chatW, totalH))

            layout(totalW, totalH) {
                streamPlaceable.placeRelative(0, 0)
                if (landscapeChatOnLeft) {
                    chatPlaceable.placeRelative(0, 0)
                    dividerPlaceable.placeRelative(chatW, 0)
                } else {
                    dividerPlaceable.placeRelative((totalW - chatW - dividerPx).coerceAtLeast(0), 0)
                    chatPlaceable.placeRelative((totalW - chatW).coerceAtLeast(0), 0)
                }
            }
        } else if (isLandscape) {
            // Side mode: dock chat on left or right, shifting video cleanly to the opposite side
            val chatW = min(targetSideChatPx, (totalW * 0.32f).roundToInt()).coerceAtLeast(1)
            val streamW = (totalW - chatW - dividerPx).coerceAtLeast(1)

            val streamPlaceable = measurables[0].measure(Constraints.fixed(streamW, totalH))
            val dividerPlaceable = measurables[1].measure(Constraints.fixed(dividerPx, totalH))
            val chatPlaceable = measurables[2].measure(Constraints.fixed(chatW, totalH))

            layout(totalW, totalH) {
                if (landscapeChatOnLeft) {
                    chatPlaceable.placeRelative(0, 0)
                    dividerPlaceable.placeRelative(chatW, 0)
                    streamPlaceable.placeRelative(chatW + dividerPx, 0)
                } else {
                    streamPlaceable.placeRelative(0, 0)
                    dividerPlaceable.placeRelative(streamW, 0)
                    chatPlaceable.placeRelative(streamW + dividerPx, 0)
                }
            }
        } else {
            val maxStreamH = ((totalH - dividerPx) * 0.58f).roundToInt().coerceAtLeast(1)
            val streamH = if (effectiveStreamCount <= 1) {
                val video16by9 = (totalW * 9f / 16f).roundToInt()
                val extra = if (hasSwitcherBar) switcherBarPx else 0
                min(maxStreamH, video16by9 + extra).coerceAtLeast(1)
            } else {
                val grid = GridLayoutCalculator.calculate(
                    streamCount = effectiveStreamCount,
                    containerWidth = totalW,
                    containerHeight = maxStreamH,
                    spacingPx = spacingPx
                )
                val exactGridH = (grid.rows * grid.cellHeight + spacingPx * (grid.rows - 1))
                    .coerceAtLeast(1)
                min(maxStreamH, exactGridH)
            }

            val chatH = (totalH - dividerPx - streamH).coerceAtLeast(1)

            val streamPlaceable = measurables[0].measure(Constraints.fixed(totalW, streamH))
            val dividerPlaceable = measurables[1].measure(Constraints.fixed(totalW, dividerPx))
            val chatPlaceable = measurables[2].measure(Constraints.fixed(totalW, chatH))

            layout(totalW, totalH) {
                streamPlaceable.placeRelative(0, 0)
                dividerPlaceable.placeRelative(0, streamH)
                chatPlaceable.placeRelative(0, streamH + dividerPx)
            }
        }
    }
}

@Composable
private fun TopControlBar(
    streamCount: Int,
    isLandscape: Boolean,
    portraitLayoutMode: PortraitLayoutMode,
    showChat: Boolean,
    landscapeChatStyle: LandscapeChatStyle,
    landscapeChatOnLeft: Boolean,
    showOverlays: Boolean,
    isTwitchLoggedIn: Boolean,
    isTvConnected: Boolean,
    onOpenStreamEditor: () -> Unit,
    onTogglePortraitLayoutMode: () -> Unit,
    onToggleChat: () -> Unit,
    onToggleLandscapeChatStyle: () -> Unit,
    showTintSlider: Boolean,
    onToggleTintSlider: () -> Unit,
    onToggleLandscapeChatSide: () -> Unit,
    onToggleOverlays: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenTvConnect: () -> Unit,
    onEnterPip: () -> Unit,
    onEnterImmersive: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(TwitchSurface)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "MultiTwitch",
                color = TwitchTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(TwitchSurfaceHigh)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$streamCount",
                    color = TwitchPurple,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TwitchPurple)
                    .clickable(onClick = onOpenStreamEditor)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Add,
                    contentDescription = "Change Streams",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Streams",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            if (!isLandscape && streamCount > 1) {
                val isSingle = portraitLayoutMode == PortraitLayoutMode.SINGLE_SWIPE
                TopBarIconButton(
                    icon = if (isSingle) AppIcons.GridView else AppIcons.ViewCarousel,
                    contentDescription = if (isSingle) "Switch to Grid view" else "Switch to Swipe view",
                    active = isSingle,
                    onClick = onTogglePortraitLayoutMode
                )
            }

            TopBarIconButton(
                icon = AppIcons.Tune,
                contentDescription = if (showOverlays) "Hide tile overlays" else "Show tile overlays",
                active = showOverlays,
                onClick = onToggleOverlays
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenAccount),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Person,
                    contentDescription = if (isTwitchLoggedIn) "Twitch Account (Signed In)" else "Sign in to Twitch",
                    tint = if (isTwitchLoggedIn) TwitchTextPrimary else TwitchTextSecondary,
                    modifier = Modifier.size(17.dp)
                )
                if (isTwitchLoggedIn) {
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

            TopBarIconButton(
                icon = AppIcons.Chat,
                contentDescription = if (showChat) "Hide Chat" else "Show Chat",
                active = showChat,
                onClick = onToggleChat
            )

            // Landscape chat style toggle (Side vs Transparent Overlay), Left/Right flip, & Opacity
            if (isLandscape && showChat) {
                val isOverlay = landscapeChatStyle == LandscapeChatStyle.OVERLAY
                TopBarIconButton(
                    icon = AppIcons.Layers,
                    contentDescription = if (isOverlay) "Switch to Side Chat" else "Switch to Transparent Overlay Chat",
                    active = isOverlay,
                    onClick = onToggleLandscapeChatStyle
                )
                TopBarIconButton(
                    icon = AppIcons.SwapHoriz,
                    contentDescription = if (landscapeChatOnLeft) "Move chat to right" else "Move chat to left",
                    active = landscapeChatOnLeft,
                    onClick = onToggleLandscapeChatSide
                )
                if (isOverlay) {
                    TopBarIconButton(
                        icon = AppIcons.Opacity,
                        contentDescription = "Adjust overlay chat tint",
                        active = showTintSlider,
                        onClick = onToggleTintSlider
                    )
                }
            }

            TvConnectTopBarButton(
                isConnected = isTvConnected,
                onClick = onOpenTvConnect
            )

            TopBarIconButton(
                icon = AppIcons.PictureInPicture,
                contentDescription = "Picture-in-Picture",
                active = false,
                onClick = onEnterPip
            )

            TopBarIconButton(
                icon = AppIcons.Fullscreen,
                contentDescription = "Fullscreen",
                active = false,
                onClick = onEnterImmersive
            )
        }
    }
}

@Composable
private fun TopBarIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) TwitchSurfaceHigh else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) TwitchPurple else TwitchTextSecondary,
            modifier = Modifier.size(17.dp)
        )
    }
}
