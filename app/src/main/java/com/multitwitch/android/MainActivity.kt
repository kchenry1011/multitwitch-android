package com.multitwitch.android

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.multitwitch.android.cast.MultiTwitchCastManager
import com.multitwitch.android.model.ChannelParser
import com.multitwitch.android.player.TwitchWebViewPool
import com.multitwitch.android.tv.TvDeviceInfo
import com.multitwitch.android.tv.TvRemoteClient
import com.multitwitch.android.tv.TvRemoteServer
import com.multitwitch.android.ui.MultiTwitchAppScreen
import com.multitwitch.android.ui.MultiTwitchUiState
import com.multitwitch.android.ui.MultiTwitchViewModel
import com.multitwitch.android.ui.PortraitLayoutMode
import com.multitwitch.android.ui.TvReceiverScreen
import com.multitwitch.android.ui.theme.MultiTwitchTheme

class MainActivity : AppCompatActivity() {

    private val viewModel: MultiTwitchViewModel by viewModels()
    private lateinit var webViewPool: TwitchWebViewPool
    private var isTvDevice: Boolean = false
    private var castManager: MultiTwitchCastManager? = null
    private var tvRemoteClient: TvRemoteClient? = null
    private var tvRemoteServer: TvRemoteServer? = null

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PREV -> switchPipStream(-1)
                ACTION_PIP_NEXT -> switchPipStream(+1)
                ACTION_PIP_TOGGLE_MUTE -> toggleActivePipMute()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        isTvDevice = TvDeviceInfo.isTelevision(this)

        webViewPool = TwitchWebViewPool(
            context = this,
            isTvDevice = isTvDevice,
            onLoginRequested = {
                if (!isTvDevice) {
                    viewModel.setAccountDialogVisible(true)
                }
            },
            onAuthStateChanged = { loggedIn -> viewModel.setTwitchLoggedIn(loggedIn) }
        )
        viewModel.setTwitchLoggedIn(webViewPool.hasTwitchSession())

        if (isTvDevice) {
            setupGoogleTvReceiverMode()
        } else {
            setupPhoneMode(intent)
        }
    }

    private fun setupGoogleTvReceiverMode() {
        val server = TvRemoteServer(
            context = this,
            onSyncReceived = { cmd ->
                viewModel.applyRemoteTvSync(cmd.streams, cmd.focusedStreamId)
                // Mute first so the old audio tile releases Android audio focus before the new one unmutes
                cmd.streams.filter { it.isMuted }.forEach { stream ->
                    webViewPool.setMuted(stream.id, true)
                }
            },
            onReloadReceived = { streamId ->
                val stream = viewModel.uiState.value.streams.firstOrNull { it.id == streamId }
                if (stream != null) {
                    webViewPool.reloadPlayer(stream)
                }
            },
            onStopReceived = {
                viewModel.clearStreams()
                webViewPool.retainOnly(emptySet())
            }
        )
        tvRemoteServer = server
        server.start()

        setContent {
            MultiTwitchTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(uiState.streams) {
                    val activeIds = uiState.streams.map { it.id }.toSet()
                    webViewPool.retainOnly(activeIds)
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }

                LaunchedEffect(Unit) {
                    applyImmersiveMode(true)
                }

                TvReceiverScreen(
                    deviceName = server.deviceName,
                    serverPort = server.boundPort,
                    streams = uiState.streams,
                    focusedStreamId = uiState.focusedStreamId,
                    webViewPool = webViewPool,
                    onStreamReady = { id ->
                        viewModel.onStreamReady(id)
                        val state = viewModel.uiState.value
                        val stream = state.streams.firstOrNull { it.id == id }
                        if (stream != null) {
                            val isMultiGrid = state.streams.size > 1 && state.focusedStreamId == null
                            val qualityMode = when {
                                !isMultiGrid -> "auto"
                                stream.isMuted -> "grid_secondary"
                                else -> "grid_primary"
                            }
                            webViewPool.setQualityMode(stream.id, qualityMode)
                            webViewPool.ensurePlaying(stream.id, stream.isMuted)
                        }
                    },
                    onStreamOfflineChanged = { id, offline ->
                        viewModel.onStreamOfflineChanged(id, offline)
                    },
                    onStreamTitleChanged = { id, title ->
                        viewModel.onStreamTitleChanged(id, title)
                    }
                )
            }
        }
    }

    private fun setupPhoneMode(initialIntent: Intent?) {
        val cast = MultiTwitchCastManager(this).also { it.initialize() }
        castManager = cast

        val remote = TvRemoteClient(this)
        tvRemoteClient = remote

        registerPipReceiver()
        handleIncomingIntent(initialIntent)

        setContent {
            MultiTwitchTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val castState by cast.castState.collectAsStateWithLifecycle()
                val tvRemoteState by remote.state.collectAsStateWithLifecycle()
                val isRemoteTvConnected = tvRemoteState.isConnected || castState.isConnected

                LaunchedEffect(
                    uiState.streams,
                    uiState.pipStreamId,
                    uiState.focusedStreamId,
                    uiState.isInPipMode,
                    castState.isConnected,
                    tvRemoteState.isConnected,
                    tvRemoteState.connectedTv
                ) {
                    val activeIds = uiState.streams.map { it.id }.toSet()
                    webViewPool.retainOnly(activeIds)
                    updatePipParams(uiState, isRemoteTvConnected)

                    if (tvRemoteState.isConnected) {
                        remote.syncState(
                            streams = uiState.streams,
                            focusedStreamId = uiState.focusedStreamId
                        )
                    }
                    if (castState.isConnected) {
                        cast.syncState(
                            streams = uiState.streams,
                            focusedStreamId = uiState.focusedStreamId
                        )
                    }

                    if (activeIds.isNotEmpty() && !isRemoteTvConnected) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                LaunchedEffect(uiState.isImmersive, uiState.isInPipMode, isRemoteTvConnected) {
                    applyImmersiveMode(uiState.isImmersive && !uiState.isInPipMode && !isRemoteTvConnected)
                }

                MultiTwitchAppScreen(
                    uiState = uiState,
                    castState = castState,
                    tvRemoteState = tvRemoteState,
                    webViewPool = webViewPool,
                    onSetSources = { sources -> viewModel.setSources(sources) },
                    onAppendSource = { source -> viewModel.appendSources(listOf(source)) },
                    onResumeLastSession = { viewModel.resumeLastSession() },
                    onStreamReady = { id -> viewModel.onStreamReady(id) },
                    onStreamOfflineChanged = { id, offline ->
                        viewModel.onStreamOfflineChanged(id, offline)
                    },
                    onStreamTitleChanged = { id, title ->
                        viewModel.onStreamTitleChanged(id, title)
                    },
                    onToggleMute = { id ->
                        val muted = viewModel.toggleMute(id)
                        if (!isRemoteTvConnected) {
                            webViewPool.setMuted(id, muted)
                        }
                    },
                    onSoloAudio = { id ->
                        val muteStates = viewModel.soloAudio(id)
                        viewModel.selectChatStream(id)
                        if (!isRemoteTvConnected) {
                            muteStates.filter { it.value }.forEach { (streamId, _) ->
                                webViewPool.setMuted(streamId, true)
                            }
                            muteStates.filter { !it.value }.forEach { (streamId, _) ->
                                webViewPool.setMuted(streamId, false)
                            }
                        }
                    },
                    onSelectStreamOnTv = { id ->
                        // Switch TV audio + phone chat to this stream without zooming out of Grid.
                        // If TV is already in Focus mode, switch the focused stream too.
                        viewModel.soloAudio(id)
                        viewModel.selectChatStream(id)
                        if (viewModel.uiState.value.focusedStreamId != null &&
                            viewModel.uiState.value.focusedStreamId != id
                        ) {
                            viewModel.toggleFocus(id)
                        }
                    },
                    onToggleFocus = { id ->
                        viewModel.toggleFocus(id)
                        if (isRemoteTvConnected && viewModel.uiState.value.focusedStreamId != null) {
                            viewModel.soloAudio(id)
                        }
                    },
                    onCycleTvFocus = { delta ->
                        val nextId = viewModel.cycleFocusedStream(delta)
                        if (nextId != null && isRemoteTvConnected) {
                            viewModel.soloAudio(nextId)
                        }
                    },
                    onToggleFavoriteSource = { source -> viewModel.toggleFavorite(source) },
                    onToggleFavoriteById = { id -> viewModel.toggleFavoriteById(id) },
                    onReloadStream = { id ->
                        when {
                            tvRemoteState.isConnected -> remote.reloadStream(id)
                            castState.isConnected -> cast.reloadStream(id)
                            else -> {
                                val stream = uiState.streams.firstOrNull { it.id == id }
                                if (stream != null) {
                                    webViewPool.reloadPlayer(stream)
                                }
                            }
                        }
                    },
                    onRemoveStream = { id -> viewModel.removeStream(id) },
                    onToggleChat = { viewModel.toggleChat() },
                    onToggleLandscapeChatStyle = { viewModel.toggleLandscapeChatStyle() },
                    onCycleLandscapeChatMode = { viewModel.cycleLandscapeChatMode() },
                    onSetChatOverlayOpacity = { alpha -> viewModel.setChatOverlayOpacity(alpha) },
                    onToggleLandscapeChatSide = { viewModel.toggleLandscapeChatSide() },
                    onSelectChatStream = { id -> viewModel.selectChatStream(id) },
                    onTogglePortraitLayoutMode = {
                        val hadAnyUnmuted = viewModel.uiState.value.streams.any { !it.isMuted }
                        val nextMode = viewModel.togglePortraitLayoutMode()
                        if (nextMode == PortraitLayoutMode.SINGLE_SWIPE) {
                            val active = viewModel.uiState.value.activeSingleStreamId
                            if (active != null) {
                                webViewPool.pauseAllExcept(active)
                                if (hadAnyUnmuted) {
                                    val muteStates = viewModel.soloAudio(active)
                                    muteStates.forEach { (streamId, muted) ->
                                        webViewPool.setMuted(streamId, muted)
                                    }
                                }
                            }
                        } else if (!isRemoteTvConnected) {
                            webViewPool.resumeAll()
                        }
                    },
                    onSelectSingleStream = { id ->
                        switchSingleStream(id)
                    },
                    onCycleSingleStream = { delta ->
                        val next = viewModel.cycleSingleStream(delta)
                        if (next != null) {
                            applySingleStreamAudioAndPauseOthers(next)
                        }
                    },
                    onToggleOverlays = { viewModel.toggleOverlays() },
                    onToggleImmersive = { viewModel.toggleImmersive() },
                    onEnterPip = { enterPipIfPossible() },
                    onOpenAccount = {
                        viewModel.setTwitchLoggedIn(webViewPool.hasTwitchSession())
                        viewModel.setAccountDialogVisible(true)
                    },
                    onDismissAccount = { viewModel.setAccountDialogVisible(false) },
                    onLoginSuccess = {
                        webViewPool.flushCookies()
                        viewModel.setTwitchLoggedIn(true)
                        viewModel.setAccountDialogVisible(false)
                        webViewPool.reloadAllChats()
                    },
                    onRefreshChats = { webViewPool.reloadAllChats() },
                    onSignOut = {
                        webViewPool.clearTwitchCookies {
                            viewModel.setAccountDialogVisible(false)
                        }
                    },
                    onOpenTvConnect = {
                        remote.startDiscovery()
                        viewModel.setTvConnectDialogVisible(true)
                    },
                    onDismissTvConnect = { viewModel.setTvConnectDialogVisible(false) },
                    onConnectDiscoveredTv = { tv ->
                        if (cast.castState.value.isConnected) cast.disconnect()
                        remote.connectToTv(tv) {
                            runOnUiThread { viewModel.setTvConnectDialogVisible(false) }
                        }
                    },
                    onConnectManualTvHost = { host ->
                        if (cast.castState.value.isConnected) cast.disconnect()
                        remote.connectToHost(host) {
                            runOnUiThread { viewModel.setTvConnectDialogVisible(false) }
                        }
                    },
                    onDisconnectTvRemote = { remote.disconnect(stopTvPlayback = true) },
                    onOpenCastSetup = { viewModel.setCastSetupDialogVisible(true) },
                    onDismissCastSetup = { viewModel.setCastSetupDialogVisible(false) },
                    onSaveCastAppId = { appId -> cast.saveCustomAppId(appId) },
                    onDisconnectCast = { cast.disconnect() },
                    onOpenStreamEditor = { viewModel.setStreamEditorVisible(true) },
                    onDismissStreamEditor = { viewModel.setStreamEditorVisible(false) },
                    onOpenYouTubePicker = { viewModel.setYouTubePickerVisible(true) },
                    onDismissYouTubePicker = { viewModel.setYouTubePickerVisible(false) }
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isTvDevice && event.action == KeyEvent.ACTION_DOWN) {
            val state = viewModel.uiState.value
            if (state.streams.isNotEmpty()) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        val delta = if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) +1 else -1
                        if (state.focusedStreamId != null) {
                            val nextId = viewModel.cycleFocusedStream(delta)
                            if (nextId != null) {
                                viewModel.soloAudio(nextId)
                            }
                        } else if (state.streams.size > 1) {
                            val currentIdx = state.streams.indexOfFirst { !it.isMuted }.coerceAtLeast(0)
                            val nextIdx = (currentIdx + delta).mod(state.streams.size)
                            val nextId = state.streams[nextIdx].id
                            val muteStates = viewModel.soloAudio(nextId)
                            muteStates.filter { it.value }.forEach { (id, _) ->
                                webViewPool.setMuted(id, true)
                            }
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (state.streams.size > 1) {
                            val targetId = state.focusedStreamId
                                ?: state.streams.firstOrNull { !it.isMuted }?.id
                                ?: state.streams.first().id
                            viewModel.toggleFocus(targetId)
                            return true
                        }
                    }
                    KeyEvent.KEYCODE_BACK -> {
                        if (state.focusedStreamId != null) {
                            viewModel.toggleFocus(state.focusedStreamId)
                            return true
                        } else {
                            viewModel.clearStreams()
                            webViewPool.retainOnly(emptySet())
                            return true
                        }
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isPhoneConnectedToTv(): Boolean {
        return (tvRemoteClient?.state?.value?.isConnected == true) ||
            (castManager?.castState?.value?.isConnected == true)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!isTvDevice) {
            handleIncomingIntent(intent)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isTvDevice && Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !isPhoneConnectedToTv()) {
            enterPipIfPossible()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isTvDevice) return
        val hadAnyUnmuted = viewModel.uiState.value.streams.any { !it.isMuted }
        val activeId = viewModel.setPipMode(isInPictureInPictureMode)

        if (isInPictureInPictureMode && activeId != null) {
            if (hadAnyUnmuted) {
                val muteStates = viewModel.soloAudio(activeId)
                muteStates.forEach { (id, muted) ->
                    webViewPool.setMuted(id, muted)
                }
            }
            webViewPool.playChannel(activeId)
            updatePipParams(viewModel.uiState.value, isPhoneConnectedToTv())
        } else if (!isInPictureInPictureMode) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                resumeVisibleStreams()
            }
            updatePipParams(viewModel.uiState.value, isPhoneConnectedToTv())
        }
    }

    override fun onStart() {
        super.onStart()
        if (isTvDevice) {
            tvRemoteServer?.start()
            webViewPool.resumeAll()
            return
        }
        castManager?.startListening()
        tvRemoteClient?.startDiscovery()
        if (!isInPictureInPictureMode && !isPhoneConnectedToTv()) {
            resumeVisibleStreams()
        }
    }

    override fun onStop() {
        if (isTvDevice) {
            webViewPool.pauseAll()
            super.onStop()
            return
        }
        castManager?.stopListening()
        tvRemoteClient?.stopDiscovery()
        webViewPool.pauseAll()
        super.onStop()
    }

    override fun onDestroy() {
        if (isTvDevice) {
            tvRemoteServer?.stop()
        } else {
            try {
                unregisterReceiver(pipActionReceiver)
            } catch (_: Exception) {
            }
            tvRemoteClient?.stopDiscovery()
        }
        webViewPool.destroyAll()
        super.onDestroy()
    }

    private fun enterPipIfPossible() {
        if (isTvDevice) return
        val state = viewModel.uiState.value
        if (state.streams.isEmpty() || isPhoneConnectedToTv()) return
        enterPictureInPictureMode(buildPipParams(state, isCasting = false))
    }

    private fun resumeVisibleStreams() {
        if (isPhoneConnectedToTv()) {
            webViewPool.pausePlayersOnly()
            return
        }
        val state = viewModel.uiState.value
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val isSingleSwipe = !isLandscape &&
            state.streams.size > 1 &&
            state.portraitLayoutMode == PortraitLayoutMode.SINGLE_SWIPE
        if (isSingleSwipe) {
            val active = state.activeSingleStreamId
                ?.takeIf { id -> state.streams.any { it.id == id } }
                ?: state.streams.first().id
            val isMuted = state.streams.firstOrNull { it.id == active }?.isMuted ?: false
            webViewPool.pauseAllExcept(active)
            webViewPool.ensurePlaying(active, isMuted)
        } else {
            webViewPool.resumeAll()
        }
    }

    private fun switchSingleStream(streamId: String) {
        val selected = viewModel.selectSingleStream(streamId) ?: return
        applySingleStreamAudioAndPauseOthers(selected)
    }

    private fun applySingleStreamAudioAndPauseOthers(activeId: String) {
        val hadAnyUnmuted = viewModel.uiState.value.streams.any { !it.isMuted }
        webViewPool.pauseAllExcept(activeId)
        if (hadAnyUnmuted) {
            val muteStates = viewModel.soloAudio(activeId)
            muteStates.forEach { (id, muted) ->
                webViewPool.setMuted(id, muted)
            }
        }
    }

    private fun switchPipStream(delta: Int) {
        val hadAnyUnmuted = viewModel.uiState.value.streams.any { !it.isMuted }
        val nextId = viewModel.cyclePipStream(delta) ?: return
        if (hadAnyUnmuted) {
            val muteStates = viewModel.soloAudio(nextId)
            muteStates.forEach { (id, muted) ->
                webViewPool.setMuted(id, muted)
            }
        }
        webViewPool.playChannel(nextId)
        updatePipParams(viewModel.uiState.value, isPhoneConnectedToTv())
    }

    private fun toggleActivePipMute() {
        val state = viewModel.uiState.value
        val activeId = resolveActivePipStreamId(state) ?: return
        val muted = viewModel.toggleMute(activeId)
        webViewPool.ensurePlaying(activeId, muted)
        updatePipParams(viewModel.uiState.value, isPhoneConnectedToTv())
    }

    private fun resolveActivePipStreamId(state: MultiTwitchUiState): String? {
        return state.pipStreamId?.takeIf { id -> state.streams.any { it.id == id } }
            ?: state.focusedStreamId?.takeIf { id -> state.streams.any { it.id == id } }
            ?: state.streams.firstOrNull { !it.isMuted }?.id
            ?: state.streams.firstOrNull()?.id
    }

    private fun updatePipParams(state: MultiTwitchUiState, isCasting: Boolean) {
        if (isTvDevice) return
        try {
            setPictureInPictureParams(buildPipParams(state, isCasting))
        } catch (_: Exception) {
        }
    }

    private fun buildPipParams(state: MultiTwitchUiState, isCasting: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))

        val hasStreams = state.streams.isNotEmpty()
        val activeId = resolveActivePipStreamId(state)
        val activeStream = state.streams.firstOrNull { it.id == activeId }
        val isMuted = activeStream?.isMuted ?: false

        val actions = ArrayList<RemoteAction>(3)
        if (state.streams.size > 1) {
            actions.add(
                createPipAction(
                    action = ACTION_PIP_PREV,
                    requestCode = REQ_PIP_PREV,
                    iconRes = R.drawable.ic_pip_prev,
                    title = "Previous Stream"
                )
            )
        }
        if (hasStreams) {
            actions.add(
                createPipAction(
                    action = ACTION_PIP_TOGGLE_MUTE,
                    requestCode = REQ_PIP_MUTE,
                    iconRes = if (isMuted) R.drawable.ic_pip_volume_off else R.drawable.ic_pip_volume_on,
                    title = if (isMuted) "Unmute" else "Mute"
                )
            )
        }
        if (state.streams.size > 1) {
            actions.add(
                createPipAction(
                    action = ACTION_PIP_NEXT,
                    requestCode = REQ_PIP_NEXT,
                    iconRes = R.drawable.ic_pip_next,
                    title = "Next Stream"
                )
            )
        }
        builder.setActions(actions)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(hasStreams && !isCasting)
            builder.setSeamlessResizeEnabled(true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activeStream != null) {
            builder.setTitle(activeStream.displayName)
            if (state.streams.size > 1) {
                val idx = state.streams.indexOfFirst { it.id == activeStream.id }.coerceAtLeast(0)
                builder.setSubtitle("Stream ${idx + 1} of ${state.streams.size}")
            }
        }

        return builder.build()
    }

    private fun createPipAction(
        action: String,
        requestCode: Int,
        iconRes: Int,
        title: String
    ): RemoteAction {
        val intent = Intent(action).setPackage(packageName)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(
            Icon.createWithResource(this, iconRes),
            title,
            title,
            pendingIntent
        )
    }

    private fun registerPipReceiver() {
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PREV)
            addAction(ACTION_PIP_NEXT)
            addAction(ACTION_PIP_TOGGLE_MUTE)
        }
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val sources = ChannelParser.parseUri(intent.data)
                if (sources.isNotEmpty()) {
                    viewModel.setSources(sources)
                }
            }
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                    ?.removeSuffix(" - YouTube")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                val sources = ChannelParser.parseSources(sharedText, fallbackTitle = subject)
                if (sources.isNotEmpty()) {
                    viewModel.appendSources(sources)
                }
            }
        }
    }

    private fun applyImmersiveMode(immersive: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    companion object {
        private const val ACTION_PIP_PREV = "com.multitwitch.android.PIP_PREV"
        private const val ACTION_PIP_NEXT = "com.multitwitch.android.PIP_NEXT"
        private const val ACTION_PIP_TOGGLE_MUTE = "com.multitwitch.android.PIP_TOGGLE_MUTE"
        private const val REQ_PIP_PREV = 1001
        private const val REQ_PIP_MUTE = 1002
        private const val REQ_PIP_NEXT = 1003
    }
}
