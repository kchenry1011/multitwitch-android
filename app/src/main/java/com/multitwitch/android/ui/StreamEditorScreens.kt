package com.multitwitch.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.multitwitch.android.model.ChannelParser
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.model.StreamPlatform
import com.multitwitch.android.model.StreamSource
import com.multitwitch.android.ui.theme.TwitchBg
import com.multitwitch.android.ui.theme.TwitchBorder
import com.multitwitch.android.ui.theme.TwitchPurple
import com.multitwitch.android.ui.theme.TwitchSurface
import com.multitwitch.android.ui.theme.TwitchSurfaceHigh
import com.multitwitch.android.ui.theme.TwitchTextPrimary
import com.multitwitch.android.ui.theme.TwitchTextSecondary
import com.multitwitch.android.ui.theme.YouTubeRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(
    lastSavedSources: List<StreamSource>,
    favorites: List<StreamSource>,
    isTwitchLoggedIn: Boolean,
    isTvConnected: Boolean,
    connectedTvName: String?,
    onStartWatching: (List<StreamSource>) -> Unit,
    onResumeLastSession: () -> Unit,
    onToggleFavorite: (StreamSource) -> Unit,
    onOpenYouTubePicker: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenTvConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val pendingSources = remember { mutableStateListOf<StreamSource>() }

    fun addParsedFromInput() {
        val parsed = ChannelParser.parseSources(inputText)
        for (src in parsed) {
            if (pendingSources.none { it.id == src.id }) {
                pendingSources.add(src)
            }
        }
        inputText = ""
    }

    fun launchStreams() {
        val combined = (pendingSources + ChannelParser.parseSources(inputText)).distinctBy { it.id }
        if (combined.isNotEmpty()) {
            onStartWatching(combined)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwitchBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TwitchPurple),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.GridView,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "MultiTwitch",
                    color = TwitchTextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Watch Twitch streams and YouTube videos side by side in an auto-optimized 16:9 grid with chat and PiP.",
                color = TwitchTextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Twitch channels or YouTube links") },
                placeholder = { Text("e.g. saltydolphin  or  youtu.be/...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addParsedFromInput() }),
                trailingIcon = {
                    if (inputText.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(TwitchPurple)
                                .clickable { addParsedFromInput() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Add", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TwitchPurple,
                    unfocusedBorderColor = TwitchBorder,
                    focusedTextColor = TwitchTextPrimary,
                    unfocusedTextColor = TwitchTextPrimary,
                    focusedLabelColor = TwitchPurple,
                    unfocusedLabelColor = TwitchTextSecondary
                )
            )

            val favoriteIds = favorites.map { it.id }.toSet()

            if (pendingSources.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (source in pendingSources) {
                        StreamSourceChip(
                            label = source.defaultDisplayName,
                            platform = source.platform,
                            isFavorite = source.id in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(source) },
                            onRemove = { pendingSources.remove(source) }
                        )
                    }
                }
            }

            if (favorites.isNotEmpty()) {
                FavoritesQuickPickSection(
                    favorites = favorites,
                    selectedIds = pendingSources.map { it.id }.toSet(),
                    onToggleSelect = { fav ->
                        val existing = pendingSources.firstOrNull { it.id == fav.id }
                        if (existing != null) {
                            pendingSources.remove(existing)
                        } else {
                            pendingSources.add(fav)
                        }
                    },
                    onUnfavorite = onToggleFavorite
                )
            }

            val combinedCount = (pendingSources + ChannelParser.parseSources(inputText)).distinctBy { it.id }.size
            Button(
                onClick = { launchStreams() },
                enabled = combinedCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TwitchPurple,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (combinedCount > 0) {
                        "Watch $combinedCount Stream${if (combinedCount == 1) "" else "s"}"
                    } else {
                        "Watch Streams"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(
                onClick = onOpenYouTubePicker,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, YouTubeRed.copy(alpha = 0.6f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(YouTubeRed)
                    )
                    Text(
                        text = "Browse & Add from YouTube",
                        color = TwitchTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (lastSavedSources.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onResumeLastSession,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Resume: ${lastSavedSources.joinToString(" / ") { it.defaultDisplayName }}",
                        color = TwitchTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            TextButton(onClick = onOpenAccount) {
                Text(
                    text = if (isTwitchLoggedIn) "Twitch Account (Signed In)" else "Sign in to Twitch for Chat & Predictions",
                    color = if (isTwitchLoggedIn) Color(0xFF4ADE80) else TwitchTextSecondary,
                    fontSize = 13.sp
                )
            }

            TextButton(onClick = onOpenTvConnect) {
                Text(
                    text = if (isTvConnected) {
                        "Connected to ${connectedTvName ?: "TV"}"
                    } else {
                        "Connect to Google TV / Chromecast"
                    },
                    color = if (isTvConnected) Color(0xFF4ADE80) else TwitchTextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangeStreamsDialog(
    currentStreams: List<StreamItem>,
    favorites: List<StreamSource>,
    onDismiss: () -> Unit,
    onToggleFavorite: (StreamSource) -> Unit,
    onOpenYouTubePicker: () -> Unit,
    onApply: (List<StreamSource>) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val editableSources = remember(currentStreams) {
        mutableStateListOf<StreamSource>().apply {
            addAll(currentStreams.map { StreamSource(it.platform, it.sourceId, it.displayName) })
        }
    }
    val favoriteIds = favorites.map { it.id }.toSet()

    fun addFromInput() {
        val parsed = ChannelParser.parseSources(inputText)
        for (src in parsed) {
            if (editableSources.none { it.id == src.id }) {
                editableSources.add(src)
            }
        }
        inputText = ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TwitchSurface,
        titleContentColor = TwitchTextPrimary,
        textContentColor = TwitchTextPrimary,
        title = {
            Text(
                text = "Change Streams",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Twitch channel or YouTube URL") },
                    placeholder = { Text("channel1, youtu.be/...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addFromInput() }),
                    trailingIcon = {
                        if (inputText.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TwitchPurple)
                                    .clickable { addFromInput() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Add", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TwitchPurple,
                        unfocusedBorderColor = TwitchBorder,
                        focusedTextColor = TwitchTextPrimary,
                        unfocusedTextColor = TwitchTextPrimary
                    )
                )

                OutlinedButton(
                    onClick = onOpenYouTubePicker,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, YouTubeRed.copy(alpha = 0.6f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(YouTubeRed)
                        )
                        Text(
                            text = "Browse & Add from YouTube",
                            color = TwitchTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (editableSources.isEmpty()) {
                    Text(
                        text = "No streams selected. Add Twitch channels or YouTube videos above.",
                        color = TwitchTextSecondary,
                        fontSize = 13.sp
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (source in editableSources) {
                            StreamSourceChip(
                                label = source.defaultDisplayName,
                                platform = source.platform,
                                isFavorite = source.id in favoriteIds,
                                onToggleFavorite = { onToggleFavorite(source) },
                                onRemove = { editableSources.remove(source) }
                            )
                        }
                    }
                }

                if (favorites.isNotEmpty()) {
                    FavoritesQuickPickSection(
                        favorites = favorites,
                        selectedIds = editableSources.map { it.id }.toSet(),
                        onToggleSelect = { fav ->
                            val existing = editableSources.firstOrNull { it.id == fav.id }
                            if (existing != null) {
                                editableSources.remove(existing)
                            } else {
                                editableSources.add(fav)
                            }
                        },
                        onUnfavorite = onToggleFavorite
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TwitchTextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val combined = (editableSources + ChannelParser.parseSources(inputText))
                        .distinctBy { it.id }
                    onApply(combined)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TwitchPurple,
                    contentColor = Color.White
                )
            ) {
                Text("Apply")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoritesQuickPickSection(
    favorites: List<StreamSource>,
    selectedIds: Set<String>,
    onToggleSelect: (StreamSource) -> Unit,
    onUnfavorite: (StreamSource) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = AppIcons.Star,
                contentDescription = null,
                tint = Color(0xFFFACC15),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Favorites",
                color = TwitchTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (fav in favorites) {
                val isSelected = fav.id in selectedIds
                val accent = if (fav.platform == StreamPlatform.YOUTUBE) YouTubeRed else TwitchPurple
                Row(
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) accent.copy(alpha = 0.22f) else TwitchSurface)
                        .border(
                            BorderStroke(1.dp, if (isSelected) accent else TwitchBorder),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onToggleSelect(fav) }
                        .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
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
                        text = fav.defaultDisplayName,
                        color = TwitchTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .clickable { onUnfavorite(fav) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Star,
                            contentDescription = "Remove ${fav.defaultDisplayName} from favorites",
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamSourceChip(
    label: String,
    platform: StreamPlatform,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRemove: () -> Unit
) {
    val dotColor = if (platform == StreamPlatform.YOUTUBE) YouTubeRed else TwitchPurple
    Row(
        modifier = Modifier
            .widthIn(max = 240.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TwitchSurfaceHigh)
            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            color = TwitchTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleFavorite),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) AppIcons.Star else AppIcons.StarOutline,
                contentDescription = if (isFavorite) "Remove $label from favorites" else "Favorite $label",
                tint = if (isFavorite) Color(0xFFFACC15) else TwitchTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.Close,
                contentDescription = "Remove $label",
                tint = TwitchTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
