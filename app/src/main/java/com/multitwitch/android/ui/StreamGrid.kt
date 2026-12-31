package com.multitwitch.android.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.multitwitch.android.layout.GridLayoutCalculator
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.player.TwitchWebViewPool
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchLiveRed
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import com.multitwitch.android.ui.theme.YouTubeRed

@Composable
fun MultiTwitchStreamGrid(
    streams: List<StreamItem>,
    favoriteIds: Set<String> = emptySet(),
    focusedStreamId: String?,
    showOverlays: Boolean,
    webViewPool: TwitchWebViewPool,
    onStreamReady: (String) -> Unit,
    onStreamOfflineChanged: (String, Boolean) -> Unit,
    onStreamTitleChanged: (String, String) -> Unit,
    onToggleMute: (String) -> Unit,
    onSoloAudio: (String) -> Unit,
    onToggleFocus: (String) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onReloadStream: (String) -> Unit,
    onRemoveStream: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleStreams = if (focusedStreamId != null) {
        streams.filter { it.id == focusedStreamId }.ifEmpty { streams }
    } else {
        streams
    }

    val spacingPx = with(LocalDensity.current) { 3.dp.roundToPx() }

    Layout(
        modifier = modifier
            .fillMaxSize()
            .background(TwitchBg),
        content = {
            for (stream in visibleStreams) {
                key(stream.id) {
                    StreamTile(
                        stream = stream,
                        isFavorite = stream.id in favoriteIds,
                        isFocused = focusedStreamId == stream.id,
                        hasMultipleStreams = streams.size > 1,
                        showOverlay = showOverlays,
                        webViewPool = webViewPool,
                        onReady = { onStreamReady(stream.id) },
                        onOfflineChanged = { offline -> onStreamOfflineChanged(stream.id, offline) },
                        onTitleChanged = { title -> onStreamTitleChanged(stream.id, title) },
                        onToggleMute = { onToggleMute(stream.id) },
                        onSoloAudio = { onSoloAudio(stream.id) },
                        onToggleFocus = { onToggleFocus(stream.id) },
                        onToggleFavorite = { onToggleFavorite(stream.id) },
                        onReload = { onReloadStream(stream.id) },
                        onRemove = { onRemoveStream(stream.id) }
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val grid = GridLayoutCalculator.calculate(
            streamCount = measurables.size,
            containerWidth = width,
            containerHeight = height,
            spacingPx = spacingPx
        )

        val placeables = measurables.mapIndexed { index, measurable ->
            val rect = grid.rects[index]
            measurable.measure(Constraints.fixed(rect.width, rect.height))
        }

        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val rect = grid.rects[index]
                placeable.placeRelative(rect.left, rect.top)
            }
        }
    }
}

@Composable
private fun StreamTile(
    stream: StreamItem,
    isFavorite: Boolean,
    isFocused: Boolean,
    hasMultipleStreams: Boolean,
    showOverlay: Boolean,
    webViewPool: TwitchWebViewPool,
    onReady: () -> Unit,
    onOfflineChanged: (Boolean) -> Unit,
    onTitleChanged: (String) -> Unit,
    onToggleMute: () -> Unit,
    onSoloAudio: () -> Unit,
    onToggleFocus: () -> Unit,
    onToggleFavorite: () -> Unit,
    onReload: () -> Unit,
    onRemove: () -> Unit
) {
    val platformAccent = if (stream.isYouTube) YouTubeRed else TwitchPurple
    val borderColor = if (!stream.isMuted) platformAccent else Color(0xFF26262C)
    val borderWidth = if (!stream.isMuted) 1.5.dp else 0.5.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TwitchBg)
            .border(BorderStroke(borderWidth, borderColor))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    val webView = webViewPool.getOrCreatePlayer(
                        stream = stream,
                        onReady = onReady,
                        onOfflineChanged = onOfflineChanged,
                        onTitleChanged = onTitleChanged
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
                        webViewPool.ensurePlaying(stream.id, stream.isMuted)
                    }
                }
            },
            onRelease = { container ->
                container.removeAllViews()
            }
        )

        if (showOverlay) {
            // Top-left platform + title/channel badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .widthIn(max = 170.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xB80E0E10))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                stream.isOffline -> TwitchTextSecondary
                                stream.isYouTube -> YouTubeRed
                                stream.isReady -> TwitchLiveRed
                                else -> TwitchPurple
                            }
                        )
                )
                Text(
                    text = stream.displayName,
                    color = TwitchTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Top-right quick controls
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB80E0E10))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TileIconButton(
                    icon = if (stream.isMuted) AppIcons.VolumeOff else AppIcons.VolumeUp,
                    contentDescription = if (stream.isMuted) "Unmute" else "Mute",
                    tint = if (stream.isMuted) TwitchTextSecondary else platformAccent,
                    onClick = onToggleMute
                )

                if (hasMultipleStreams) {
                    TileIconButton(
                        icon = AppIcons.Headphones,
                        contentDescription = "Solo audio",
                        tint = if (!stream.isMuted) TwitchTextPrimary else TwitchTextSecondary,
                        onClick = onSoloAudio
                    )

                    TileIconButton(
                        icon = if (isFocused) AppIcons.FullscreenExit else AppIcons.Fullscreen,
                        contentDescription = if (isFocused) "Return to grid" else "Focus",
                        tint = TwitchTextPrimary,
                        onClick = onToggleFocus
                    )
                }

                TileIconButton(
                    icon = if (isFavorite) AppIcons.Star else AppIcons.StarOutline,
                    contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (isFavorite) Color(0xFFFACC15) else TwitchTextSecondary,
                    onClick = onToggleFavorite
                )

                TileIconButton(
                    icon = AppIcons.Refresh,
                    contentDescription = "Reload",
                    tint = TwitchTextSecondary,
                    onClick = onReload
                )

                TileIconButton(
                    icon = AppIcons.Close,
                    contentDescription = "Remove",
                    tint = TwitchTextSecondary,
                    onClick = onRemove
                )
            }
        }
    }
}

@Composable
private fun TileIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}
