package com.multitwitch.android.ui

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.player.TwitchWebViewPool
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchLiveRed
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchSurfaceHigh
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import com.multitwitch.android.ui.theme.YouTubeRed
import kotlin.math.abs

class SwipeInterceptFrameLayout(
    context: Context,
    var onSwipeLeft: () -> Unit = {},
    var onSwipeRight: () -> Unit = {}
) : FrameLayout(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val minSwipeDistancePx = (56f * resources.displayMetrics.density)
    private var downX = 0f
    private var downY = 0f
    private var isHorizontalDrag = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                isHorizontalDrag = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(ev.x - downX)
                val dy = abs(ev.y - downY)
                if (dx > touchSlop * 1.5f && dx > dy * 1.5f) {
                    isHorizontalDrag = true
                    return true
                }
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_UP -> {
                if (isHorizontalDrag) {
                    val deltaX = event.x - downX
                    if (abs(deltaX) >= minSwipeDistancePx) {
                        if (deltaX < 0) onSwipeLeft() else onSwipeRight()
                    }
                    isHorizontalDrag = false
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                isHorizontalDrag = false
            }
        }
        return isHorizontalDrag || super.onTouchEvent(event)
    }
}

@Composable
fun SingleSwipeStreamView(
    streams: List<StreamItem>,
    favoriteIds: Set<String> = emptySet(),
    activeStreamId: String?,
    showOverlays: Boolean,
    webViewPool: TwitchWebViewPool,
    onStreamReady: (String) -> Unit,
    onStreamOfflineChanged: (String, Boolean) -> Unit,
    onStreamTitleChanged: (String, String) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onReloadStream: (String) -> Unit,
    onRemoveStream: (String) -> Unit,
    onSelectStream: (String) -> Unit,
    onPrevStream: () -> Unit,
    onNextStream: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeStream = streams.firstOrNull { it.id == activeStreamId } ?: streams.firstOrNull() ?: return
    val platformAccent = if (activeStream.isYouTube) YouTubeRed else TwitchPurple

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TwitchBg)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(TwitchBg)
        ) {
            key(activeStream.id) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        SwipeInterceptFrameLayout(
                            context = ctx,
                            onSwipeLeft = { if (streams.size > 1) onNextStream() },
                            onSwipeRight = { if (streams.size > 1) onPrevStream() }
                        ).apply {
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
                    update = { container ->
                        container.onSwipeLeft = { if (streams.size > 1) onNextStream() }
                        container.onSwipeRight = { if (streams.size > 1) onPrevStream() }
                    },
                    onRelease = { container ->
                        container.removeAllViews()
                    }
                )
            }

            if (showOverlays) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .widthIn(max = 200.dp)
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
                                    activeStream.isOffline -> TwitchTextSecondary
                                    activeStream.isYouTube -> YouTubeRed
                                    activeStream.isReady -> TwitchLiveRed
                                    else -> TwitchPurple
                                }
                            )
                    )
                    Text(
                        text = activeStream.displayName,
                        color = TwitchTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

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
                    SingleOverlayButton(
                        icon = if (activeStream.isMuted) AppIcons.VolumeOff else AppIcons.VolumeUp,
                        contentDescription = if (activeStream.isMuted) "Unmute" else "Mute",
                        tint = if (activeStream.isMuted) TwitchTextSecondary else platformAccent,
                        onClick = { onToggleMute(activeStream.id) }
                    )
                    val isFavorite = activeStream.id in favoriteIds
                    SingleOverlayButton(
                        icon = if (isFavorite) AppIcons.Star else AppIcons.StarOutline,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) Color(0xFFFACC15) else TwitchTextSecondary,
                        onClick = { onToggleFavorite(activeStream.id) }
                    )
                    SingleOverlayButton(
                        icon = AppIcons.Refresh,
                        contentDescription = "Reload",
                        tint = TwitchTextSecondary,
                        onClick = { onReloadStream(activeStream.id) }
                    )
                    SingleOverlayButton(
                        icon = AppIcons.Close,
                        contentDescription = "Remove",
                        tint = TwitchTextSecondary,
                        onClick = { onRemoveStream(activeStream.id) }
                    )
                }
            }
        }

        if (streams.size > 1) {
            HorizontalDivider(color = TwitchBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(TwitchSurface)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onPrevStream),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronLeft,
                        contentDescription = "Previous stream",
                        tint = TwitchTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (stream in streams) {
                        val isActive = stream.id == activeStream.id
                        val pillAccent = if (stream.isYouTube) YouTubeRed else TwitchPurple
                        Row(
                            modifier = Modifier
                                .widthIn(max = 150.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isActive) pillAccent else TwitchSurfaceHigh)
                                .clickable { onSelectStream(stream.id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            stream.isOffline -> TwitchTextSecondary
                                            isActive -> Color.White
                                            stream.isYouTube -> YouTubeRed
                                            else -> TwitchLiveRed
                                        }
                                    )
                            )
                            Text(
                                text = stream.displayName,
                                color = if (isActive) Color.White else TwitchTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onNextStream),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = "Next stream",
                        tint = TwitchTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleOverlayButton(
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
