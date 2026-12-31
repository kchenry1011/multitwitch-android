package com.multitwitch.android.ui

import android.view.ContextThemeWrapper
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.multitwitch.android.R
import com.multitwitch.android.cast.CastUiState
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchSurfaceHigh
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import com.multitwitch.android.ui.theme.YouTubeRed

@Composable
fun CastTopBarButton(
    castState: CastUiState,
    onOpenCastSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (castState.hasCustomAppId && !castState.needsRestartForNewAppId) {
        Box(
            modifier = modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (castState.isConnected) TwitchSurfaceHigh else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                modifier = Modifier.size(28.dp),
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
    } else {
        Box(
            modifier = modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenCastSetup),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.Cast,
                contentDescription = "Set up Chromecast",
                tint = TwitchTextSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
fun CastRemoteControlPanel(
    deviceName: String,
    streams: List<StreamItem>,
    favoriteIds: Set<String>,
    focusedStreamId: String?,
    onSelectStreamOnTv: (String) -> Unit,
    onToggleFocus: (String) -> Unit,
    onCycleTvFocus: (Int) -> Unit,
    onToggleMute: (String) -> Unit,
    onSoloAudio: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onReloadOnTv: (String) -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TwitchSurface)
    ) {
        // Status & TV mode header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(TwitchPurple.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Cast,
                        contentDescription = null,
                        tint = TwitchPurple,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = "Playing on $deviceName",
                        color = TwitchTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (focusedStreamId != null) {
                            "TV Focus Mode • Local video paused"
                        } else {
                            "TV Grid (${streams.size}) • Local video paused"
                        },
                        color = TwitchTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (streams.size > 1 && focusedStreamId != null) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(TwitchSurfaceHigh)
                            .clickable { onCycleTvFocus(-1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.ChevronLeft,
                            contentDescription = "Previous on TV",
                            tint = TwitchTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(TwitchSurfaceHigh)
                            .clickable { onCycleTvFocus(+1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = "Next on TV",
                            tint = TwitchTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x33FF5252))
                        .clickable(onClick = onDisconnect)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Stop",
                        color = Color(0xFFFF8A80),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Per-stream TV controls strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (stream in streams) {
                val isFocused = focusedStreamId == stream.id
                val accent = if (stream.isYouTube) YouTubeRed else TwitchPurple
                val borderColor = when {
                    isFocused -> accent
                    !stream.isMuted -> accent.copy(alpha = 0.65f)
                    else -> TwitchBorder
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (!stream.isMuted) accent.copy(alpha = 0.18f) else TwitchBg)
                        .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(10.dp))
                        .clickable { onSelectStreamOnTv(stream.id) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = stream.displayName,
                        color = TwitchTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 110.dp)
                    )
                    CastMiniBtn(
                        icon = if (stream.isMuted) AppIcons.VolumeOff else AppIcons.VolumeUp,
                        desc = if (stream.isMuted) "Unmute on TV" else "Mute on TV",
                        tint = if (stream.isMuted) TwitchTextSecondary else accent,
                        onClick = { onToggleMute(stream.id) }
                    )
                    if (streams.size > 1) {
                        CastMiniBtn(
                            icon = AppIcons.Headphones,
                            desc = "Solo audio on TV",
                            tint = if (!stream.isMuted) TwitchTextPrimary else TwitchTextSecondary,
                            onClick = { onSoloAudio(stream.id) }
                        )
                        CastMiniBtn(
                            icon = if (isFocused) AppIcons.FullscreenExit else AppIcons.Fullscreen,
                            desc = if (isFocused) "Show Grid on TV" else "Focus on TV",
                            tint = if (isFocused) accent else TwitchTextSecondary,
                            onClick = { onToggleFocus(stream.id) }
                        )
                    }
                    val isFavorite = stream.id in favoriteIds
                    CastMiniBtn(
                        icon = if (isFavorite) AppIcons.Star else AppIcons.StarOutline,
                        desc = if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) Color(0xFFFACC15) else TwitchTextSecondary,
                        onClick = { onToggleFavorite(stream.id) }
                    )
                    CastMiniBtn(
                        icon = AppIcons.Refresh,
                        desc = "Reload on TV",
                        tint = TwitchTextSecondary,
                        onClick = { onReloadOnTv(stream.id) }
                    )
                }
            }
        }

        HorizontalDivider(color = TwitchBorder, thickness = 1.dp)
    }
}

@Composable
private fun CastMiniBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
fun CastSetupDialog(
    castState: CastUiState,
    onDismiss: () -> Unit,
    onSaveAppId: (String) -> Unit
) {
    var appIdInput by remember(castState.configuredAppId) {
        mutableStateOf(castState.configuredAppId)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TwitchSurface,
        titleContentColor = TwitchTextPrimary,
        textContentColor = TwitchTextSecondary,
        title = {
            Text(
                text = "Chromecast Receiver Setup",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "1. Host cast-receiver/receiver.html over HTTPS (GitHub Pages, Cloudflare, or Render — free).\n" +
                        "2. Register a Custom Receiver at cast.google.com/publish and add your Chromecast serial number.\n" +
                        "3. Paste your 8-character Cast App ID below, then force-close & reopen the app once.",
                    fontSize = 13.sp,
                    color = TwitchTextSecondary
                )

                OutlinedTextField(
                    value = appIdInput,
                    onValueChange = { appIdInput = it.uppercase().take(12) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Google Cast Application ID") },
                    placeholder = { Text("e.g. A1B2C3D4") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TwitchPurple,
                        unfocusedBorderColor = TwitchBorder,
                        focusedTextColor = TwitchTextPrimary,
                        unfocusedTextColor = TwitchTextPrimary
                    )
                )

                if (castState.needsRestartForNewAppId) {
                    Text(
                        text = "Saved! Close and reopen MultiTwitch once to activate the new Cast App ID.",
                        color = Color(0xFF4ADE80),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (castState.configuredAppId.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            appIdInput = ""
                            onSaveAppId("")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Clear Saved App ID", color = TwitchTextSecondary, fontSize = 12.sp)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TwitchTextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveAppId(appIdInput.trim())
                },
                enabled = appIdInput.trim().length >= 6,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TwitchPurple,
                    contentColor = Color.White
                )
            ) {
                Text("Save")
            }
        }
    )
}
