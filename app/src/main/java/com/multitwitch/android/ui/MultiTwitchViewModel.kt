package com.multitwitch.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.multitwitch.android.data.StreamPreferences
import com.multitwitch.android.model.ChannelParser
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.model.StreamSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PortraitLayoutMode {
    GRID,
    SINGLE_SWIPE
}

enum class LandscapeChatStyle {
    SIDE,
    OVERLAY
}

data class MultiTwitchUiState(
    val streams: List<StreamItem> = emptyList(),
    val showChat: Boolean = true,
    val landscapeChatStyle: LandscapeChatStyle = LandscapeChatStyle.SIDE,
    val landscapeChatOnLeft: Boolean = false,
    val chatOverlayAlpha: Float = 0.45f,
    val selectedChatId: String? = null,
    val focusedStreamId: String? = null,
    val portraitLayoutMode: PortraitLayoutMode = PortraitLayoutMode.GRID,
    val activeSingleStreamId: String? = null,
    val showOverlays: Boolean = true,
    val isImmersive: Boolean = false,
    val isInPipMode: Boolean = false,
    val pipStreamId: String? = null,
    val pipSwitchToken: Int = 0,
    val showStreamEditor: Boolean = false,
    val showYouTubePicker: Boolean = false,
    val showAccountDialog: Boolean = false,
    val showCastSetupDialog: Boolean = false,
    val showTvConnectDialog: Boolean = false,
    val isTwitchLoggedIn: Boolean = false,
    val lastSavedSources: List<StreamSource> = emptyList(),
    val favorites: List<StreamSource> = emptyList()
)

class MultiTwitchViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = StreamPreferences(application)

    private val _uiState = MutableStateFlow(
        MultiTwitchUiState(
            showChat = prefs.isChatVisible(),
            landscapeChatStyle = if (prefs.isLandscapeChatOverlay()) {
                LandscapeChatStyle.OVERLAY
            } else {
                LandscapeChatStyle.SIDE
            },
            landscapeChatOnLeft = prefs.isLandscapeChatOnLeft(),
            chatOverlayAlpha = prefs.getChatOverlayAlpha(),
            portraitLayoutMode = if (prefs.isPortraitSingleMode()) {
                PortraitLayoutMode.SINGLE_SWIPE
            } else {
                PortraitLayoutMode.GRID
            },
            lastSavedSources = prefs.getLastSources(),
            favorites = prefs.getFavorites()
        )
    )
    val uiState: StateFlow<MultiTwitchUiState> = _uiState.asStateFlow()

    fun setSources(sources: List<StreamSource>) {
        val unique = sources.distinctBy { it.id }

        _uiState.update { state ->
            val existingById = state.streams.associateBy { it.id }
            val hadAnyUnmuted = unique.any { existingById[it.id]?.isMuted == false }

            val updatedStreams = unique.mapIndexed { index, src ->
                existingById[src.id] ?: StreamItem.fromSource(
                    source = src,
                    // Unmute the first stream by default; mute additional ones to avoid audio chaos
                    isMuted = if (!hadAnyUnmuted && index == 0) false else true
                )
            }

            if (unique.isNotEmpty()) {
                prefs.saveLastSources(unique)
            }

            val ids = updatedStreams.map { it.id }
            val nextChat = when {
                state.selectedChatId in ids -> state.selectedChatId
                else -> updatedStreams.firstOrNull { it.isTwitch }?.id ?: ids.firstOrNull()
            }
            val nextFocus = if (state.focusedStreamId in ids) state.focusedStreamId else null
            val nextPip = if (state.pipStreamId in ids) state.pipStreamId else ids.firstOrNull()
            val nextSingle = if (state.activeSingleStreamId in ids) {
                state.activeSingleStreamId
            } else {
                ids.firstOrNull()
            }

            state.copy(
                streams = updatedStreams,
                selectedChatId = nextChat,
                focusedStreamId = nextFocus,
                pipStreamId = nextPip,
                activeSingleStreamId = nextSingle,
                showStreamEditor = false,
                showYouTubePicker = false,
                lastSavedSources = if (unique.isNotEmpty()) unique else state.lastSavedSources
            )
        }
    }

    fun appendSources(newSources: List<StreamSource>) {
        if (newSources.isEmpty()) return
        val currentSources = _uiState.value.streams.map {
            StreamSource(it.platform, it.sourceId, initialTitle = it.displayName)
        }
        val merged = (currentSources + newSources).distinctBy { it.id }
        setSources(merged)
    }

    fun addFromInput(rawInput: String, fallbackTitle: String? = null) {
        val parsed = ChannelParser.parseSources(rawInput, fallbackTitle)
        if (parsed.isEmpty()) return
        appendSources(parsed)
    }

    fun removeStream(streamId: String) {
        val remaining = _uiState.value.streams
            .filterNot { it.id == streamId }
            .map { StreamSource(it.platform, it.sourceId, initialTitle = it.displayName) }
        setSources(remaining)
    }

    fun resumeLastSession() {
        val saved = _uiState.value.lastSavedSources
        if (saved.isNotEmpty()) {
            setSources(saved)
        }
    }

    fun toggleMute(streamId: String): Boolean {
        var resultingMuted = true
        _uiState.update { state ->
            val updated = state.streams.map { item ->
                if (item.id == streamId) {
                    resultingMuted = !item.isMuted
                    item.copy(isMuted = resultingMuted)
                } else {
                    item
                }
            }
            state.copy(streams = updated)
        }
        return resultingMuted
    }

    /**
     * Unmutes only [streamId] and mutes all other active streams.
     */
    fun soloAudio(streamId: String): Map<String, Boolean> {
        val muteMap = LinkedHashMap<String, Boolean>()
        _uiState.update { state ->
            val updated = state.streams.map { item ->
                val muted = item.id != streamId
                muteMap[item.id] = muted
                item.copy(isMuted = muted)
            }
            state.copy(streams = updated)
        }
        return muteMap
    }

    fun markAllMuted() {
        _uiState.update { state ->
            state.copy(streams = state.streams.map { it.copy(isMuted = true) })
        }
    }

    fun setPipMode(inPip: Boolean): String? {
        var chosenId: String? = null
        _uiState.update { state ->
            if (inPip) {
                chosenId = state.focusedStreamId?.takeIf { id -> state.streams.any { it.id == id } }
                    ?: if (state.portraitLayoutMode == PortraitLayoutMode.SINGLE_SWIPE) {
                        state.activeSingleStreamId?.takeIf { id -> state.streams.any { it.id == id } }
                    } else {
                        null
                    }
                    ?: state.streams.firstOrNull { !it.isMuted }?.id
                    ?: state.pipStreamId?.takeIf { id -> state.streams.any { it.id == id } }
                    ?: state.streams.firstOrNull()?.id
                state.copy(
                    isInPipMode = true,
                    pipStreamId = chosenId,
                    pipSwitchToken = state.pipSwitchToken + 1
                )
            } else {
                chosenId = state.pipStreamId
                state.copy(isInPipMode = false)
            }
        }
        return chosenId
    }

    fun cyclePipStream(delta: Int): String? {
        val streams = _uiState.value.streams
        if (streams.size <= 1) return streams.firstOrNull()?.id

        val currentIdx = streams.indexOfFirst { it.id == _uiState.value.pipStreamId }
            .takeIf { it >= 0 } ?: 0
        val nextIdx = (currentIdx + delta).mod(streams.size)
        val nextId = streams[nextIdx].id

        _uiState.update { state ->
            state.copy(
                pipStreamId = nextId,
                pipSwitchToken = state.pipSwitchToken + 1
            )
        }
        return nextId
    }

    fun onStreamReady(streamId: String) {
        _uiState.update { state ->
            state.copy(
                streams = state.streams.map {
                    if (it.id == streamId) it.copy(isReady = true) else it
                }
            )
        }
    }

    fun onStreamOfflineChanged(streamId: String, isOffline: Boolean) {
        _uiState.update { state ->
            state.copy(
                streams = state.streams.map {
                    if (it.id == streamId) it.copy(isOffline = isOffline) else it
                }
            )
        }
    }

    fun onStreamTitleChanged(streamId: String, title: String) {
        if (title.isBlank()) return
        _uiState.update { state ->
            val updatedFavorites = if (state.favorites.any { it.id == streamId }) {
                state.favorites.map { fav ->
                    if (fav.id == streamId) fav.copy(initialTitle = title) else fav
                }.also { prefs.saveFavorites(it) }
            } else {
                state.favorites
            }
            state.copy(
                streams = state.streams.map {
                    if (it.id == streamId) it.copy(displayName = title) else it
                },
                favorites = updatedFavorites
            )
        }
    }

    fun toggleFavorite(source: StreamSource) {
        _uiState.update { state ->
            val exists = state.favorites.any { it.id == source.id }
            val updated = if (exists) {
                state.favorites.filterNot { it.id == source.id }
            } else {
                state.favorites + source
            }
            prefs.saveFavorites(updated)
            state.copy(favorites = updated)
        }
    }

    fun toggleFavoriteById(streamId: String) {
        val state = _uiState.value
        val existingFav = state.favorites.firstOrNull { it.id == streamId }
        if (existingFav != null) {
            toggleFavorite(existingFav)
            return
        }
        val activeStream = state.streams.firstOrNull { it.id == streamId } ?: return
        toggleFavorite(
            StreamSource(
                platform = activeStream.platform,
                sourceId = activeStream.sourceId,
                initialTitle = activeStream.displayName
            )
        )
    }

    fun toggleChat() {
        _uiState.update { state ->
            val next = !state.showChat
            prefs.setChatVisible(next)
            state.copy(showChat = next)
        }
    }

    fun toggleLandscapeChatStyle() {
        _uiState.update { state ->
            val nextStyle = if (state.landscapeChatStyle == LandscapeChatStyle.SIDE) {
                LandscapeChatStyle.OVERLAY
            } else {
                LandscapeChatStyle.SIDE
            }
            prefs.setLandscapeChatOverlay(nextStyle == LandscapeChatStyle.OVERLAY)
            prefs.setChatVisible(true)
            state.copy(
                showChat = true,
                landscapeChatStyle = nextStyle
            )
        }
    }

    /**
     * Cycles landscape chat cleanly right from fullscreen:
     * Off -> Side (video shifted left) -> Overlay (transparent) -> Off
     */
    fun cycleLandscapeChatMode() {
        _uiState.update { state ->
            when {
                !state.showChat -> {
                    prefs.setChatVisible(true)
                    prefs.setLandscapeChatOverlay(false)
                    state.copy(showChat = true, landscapeChatStyle = LandscapeChatStyle.SIDE)
                }
                state.landscapeChatStyle == LandscapeChatStyle.SIDE -> {
                    prefs.setLandscapeChatOverlay(true)
                    state.copy(showChat = true, landscapeChatStyle = LandscapeChatStyle.OVERLAY)
                }
                else -> {
                    prefs.setChatVisible(false)
                    state.copy(showChat = false)
                }
            }
        }
    }

    fun setChatOverlayOpacity(alpha: Float) {
        val clamped = alpha.coerceIn(0f, 1f)
        prefs.setChatOverlayAlpha(clamped)
        _uiState.update { state ->
            state.copy(chatOverlayAlpha = clamped)
        }
    }

    fun toggleLandscapeChatSide() {
        _uiState.update { state ->
            val nextLeft = !state.landscapeChatOnLeft
            prefs.setLandscapeChatOnLeft(nextLeft)
            state.copy(landscapeChatOnLeft = nextLeft)
        }
    }

    fun selectChatStream(streamId: String) {
        _uiState.update { it.copy(selectedChatId = streamId) }
    }

    fun toggleFocus(streamId: String) {
        _uiState.update { state ->
            val next = if (state.focusedStreamId == streamId) null else streamId
            state.copy(
                focusedStreamId = next,
                selectedChatId = next ?: state.selectedChatId
            )
        }
    }

    fun cycleFocusedStream(delta: Int): String? {
        val streams = _uiState.value.streams
        if (streams.size <= 1) return streams.firstOrNull()?.id
        val currentIdx = streams.indexOfFirst { it.id == _uiState.value.focusedStreamId }
            .takeIf { it >= 0 } ?: 0
        val nextIdx = (currentIdx + delta).mod(streams.size)
        val nextId = streams[nextIdx].id
        _uiState.update { state ->
            state.copy(
                focusedStreamId = nextId,
                selectedChatId = nextId
            )
        }
        return nextId
    }

    fun togglePortraitLayoutMode(): PortraitLayoutMode {
        var nextMode = PortraitLayoutMode.GRID
        _uiState.update { state ->
            nextMode = if (state.portraitLayoutMode == PortraitLayoutMode.GRID) {
                PortraitLayoutMode.SINGLE_SWIPE
            } else {
                PortraitLayoutMode.GRID
            }
            prefs.setPortraitSingleMode(nextMode == PortraitLayoutMode.SINGLE_SWIPE)
            val chosenSingle = if (nextMode == PortraitLayoutMode.SINGLE_SWIPE) {
                state.focusedStreamId?.takeIf { id -> state.streams.any { it.id == id } }
                    ?: state.streams.firstOrNull { !it.isMuted }?.id
                    ?: state.activeSingleStreamId?.takeIf { id -> state.streams.any { it.id == id } }
                    ?: state.streams.firstOrNull()?.id
            } else {
                state.activeSingleStreamId
            }
            state.copy(
                portraitLayoutMode = nextMode,
                activeSingleStreamId = chosenSingle,
                selectedChatId = chosenSingle ?: state.selectedChatId
            )
        }
        return nextMode
    }

    fun selectSingleStream(streamId: String): String? {
        if (_uiState.value.streams.none { it.id == streamId }) return null
        _uiState.update { state ->
            state.copy(
                activeSingleStreamId = streamId,
                selectedChatId = streamId,
                pipStreamId = streamId
            )
        }
        return streamId
    }

    fun cycleSingleStream(delta: Int): String? {
        val streams = _uiState.value.streams
        if (streams.size <= 1) return streams.firstOrNull()?.id
        val currentIdx = streams.indexOfFirst { it.id == _uiState.value.activeSingleStreamId }
            .takeIf { it >= 0 } ?: 0
        val nextIdx = (currentIdx + delta).mod(streams.size)
        return selectSingleStream(streams[nextIdx].id)
    }

    fun toggleOverlays() {
        _uiState.update { it.copy(showOverlays = !it.showOverlays) }
    }

    fun toggleImmersive() {
        _uiState.update { it.copy(isImmersive = !it.isImmersive) }
    }

    fun setStreamEditorVisible(visible: Boolean) {
        _uiState.update { it.copy(showStreamEditor = visible) }
    }

    fun setYouTubePickerVisible(visible: Boolean) {
        _uiState.update { it.copy(showYouTubePicker = visible) }
    }

    fun setAccountDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showAccountDialog = visible) }
    }

    fun setCastSetupDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showCastSetupDialog = visible) }
    }

    fun setTvConnectDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showTvConnectDialog = visible) }
    }

    fun applyRemoteTvSync(remoteStreams: List<StreamItem>, focusedStreamId: String?) {
        _uiState.update { state ->
            val existingById = state.streams.associateBy { it.id }
            val merged = remoteStreams.map { incoming ->
                val prev = existingById[incoming.id]
                if (prev != null) {
                    incoming.copy(
                        isReady = prev.isReady,
                        isOffline = prev.isOffline
                    )
                } else {
                    incoming
                }
            }
            val ids = merged.map { it.id }
            state.copy(
                streams = merged,
                focusedStreamId = focusedStreamId?.takeIf { it in ids }
            )
        }
    }

    fun clearStreams() {
        _uiState.update { state ->
            state.copy(
                streams = emptyList(),
                focusedStreamId = null,
                selectedChatId = null
            )
        }
    }

    fun setTwitchLoggedIn(loggedIn: Boolean) {
        _uiState.update { it.copy(isTwitchLoggedIn = loggedIn) }
    }
}
