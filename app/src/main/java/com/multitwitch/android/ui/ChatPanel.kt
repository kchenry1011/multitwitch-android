package com.multitwitch.android.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.player.TwitchWebViewPool
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchSurfaceHigh
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import com.multitwitch.android.ui.theme.YouTubeRed

@Composable
fun MultiTwitchChatPanel(
    streams: List<StreamItem>,
    selectedStreamId: String?,
    webViewPool: TwitchWebViewPool,
    onSelectStream: (String) -> Unit,
    showChannelTabs: Boolean = true,
    isTransparentOverlay: Boolean = false,
    overlayBackgroundAlpha: Float = 0.45f,
    modifier: Modifier = Modifier
) {
    val activeStream = streams.firstOrNull { it.id == selectedStreamId } ?: streams.firstOrNull()

    val containerBg = if (isTransparentOverlay) {
        Color(0xFF0E0E10).copy(alpha = overlayBackgroundAlpha.coerceIn(0f, 1f))
    } else {
        TwitchSurface
    }
    val feedBg = if (isTransparentOverlay) Color.Transparent else TwitchBg
    val dividerColor = if (isTransparentOverlay) {
        Color.White.copy(alpha = (overlayBackgroundAlpha * 0.24f).coerceIn(0f, 0.16f))
    } else {
        TwitchBorder
    }
    val webViewAlpha = 1f

    Column(
        modifier = modifier.background(containerBg)
    ) {
        if (showChannelTabs && streams.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (stream in streams) {
                    val isSelected = stream.id == activeStream?.id
                    val accent = if (stream.isYouTube) YouTubeRed else TwitchPurple
                    val chipBg = when {
                        isSelected && isTransparentOverlay -> accent.copy(alpha = 0.82f)
                        isSelected -> accent
                        isTransparentOverlay -> Color(0x6618181B)
                        else -> TwitchSurfaceHigh
                    }
                    Row(
                        modifier = Modifier
                            .widthIn(max = 150.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(chipBg)
                            .clickable { onSelectStream(stream.id) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color.White else accent)
                        )
                        Text(
                            text = stream.displayName,
                            color = if (isSelected) Color.White else TwitchTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor, thickness = 1.dp)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(feedBg)
        ) {
            if (activeStream != null) {
                key(activeStream.id) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = webViewAlpha },
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                val webView = webViewPool.getOrCreateChat(activeStream)
                                addView(
                                    webView,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        onRelease = { container ->
                            container.removeAllViews()
                        }
                    )
                }
            }
        }
    }
}
