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
import com.multitwitch.android.ui.MultiTwitchAppScreen
import com.multitwitch.android.ui.MultiTwitchUiState
import com.multitwitch.android.ui.MultiTwitchViewModel
import com.multitwitch.android.ui.PortraitLayoutMode
import com.multitwitch.android.ui.theme.MultiTwitchTheme

class MainActivity : AppCompatActivity() {

    private val viewModel: MultiTwitchViewModel by viewModels()
    private lateinit var webViewPool: TwitchWebViewPool
    private lateinit var castManager: MultiTwitchCastManager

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

        webViewPool = TwitchWebViewPool(
            context = this,
            onLoginRequested = { viewModel.setAccountDialogVisible(true) },
            onAuthStateChanged = { loggedIn -> viewModel.setTwitchLoggedIn(loggedIn) }
        )
        viewModel.setTwitchLoggedIn(webViewPool.hasTwitchSession())

        castManager = MultiTwitchCastManager(this)
        castManager.initialize()

        registerPipReceiver()
        handleIncomingIntent(intent)

        setContent {
            MultiTwitchTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val castState by castManager.castState.collectAsStateWithLifecycle()

                LaunchedEffect(
                    uiState.streams,
                    uiState.pipStreamId,
                    uiState.focusedStreamId,
                    uiState.isInPipMode,
                    castState.isConnected
                ) {
                    val activeIds = uiState.streams.map { it.id }.toSet()
                    webViewPool.retainOnly(activeIds)
                    updatePipParams(uiState, castState.isConnected)

                    if (castState.isConnected) {
                        castManager.syncState(
                            streams = uiState.streams,
                            focusedStreamId = uiState.focusedStreamId
                        )
                    }

                    if (activeIds.isNotEmpty() && !castState.isConnected) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                LaunchedEffect(uiState.isImmersive, uiState.isInPipMode, castState.isConnected) {
                    applyImmersiveMode(uiState.isImmersive && !uiState.isInPipMode && !castState.isConnected)
                }

                MultiTwitchAppScreen(
                    uiState = uiState,
                    castState = castState,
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
                        if (!castState.isConnected) {
                            webViewPool.setMuted(id, muted)
                        }
                    },
                    onSoloAudio = { id ->
                        val muteStates = viewModel.soloAudio(id)
                        viewModel.selectChatStream(id)
                        if (!castState.isConnected) {
                            muteStates.forEach { (streamId, muted) ->
                                webViewPool.setMuted(streamId, muted)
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
                        if (castState.isConnected && viewModel.uiState.value.focusedStreamId != null) {
                            // Solo audio on TV when focusing a specific stream
                            viewModel.soloAudio(id)
                        }
                    },
                    onCycleTvFocus = { delta ->
                        val nextId = viewModel.cycleFocusedStream(delta)
                        if (nextId != null && castState.isConnected) {
                            viewModel.soloAudio(nextId)
                        }
                    },
                    onReloadStream = { id ->
                        if (castState.isConnected) {
                            castManager.reloadStream(id)
                        } else {
                            val stream = uiState.streams.firstOrNull { it.id == id }
                            if (stream != null) {
                                webViewPool.reloadPlayer(stream)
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
                        } else if (!castState.isConnected) {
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
                    onOpenCastSetup = { viewModel.setCastSetupDialogVisible(true) },
                    onDismissCastSetup = { viewModel.setCastSetupDialogVisible(false) },
                    onSaveCastAppId = { appId -> castManager.saveCustomAppId(appId) },
                    onDisconnectCast = { castManager.disconnect() },
                    onOpenStreamEditor = { viewModel.setStreamEditorVisible(true) },
                    onDismissStreamEditor = { viewModel.setStreamEditorVisible(false) },
                    onOpenYouTubePicker = { viewModel.setYouTubePickerVisible(true) },
                    onDismissYouTubePicker = { viewModel.setYouTubePickerVisible(false) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !castManager.castState.value.isConnected) {
            enterPipIfPossible()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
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
            updatePipParams(viewModel.uiState.value, castManager.castState.value.isConnected)
        } else if (!isInPictureInPictureMode) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                resumeVisibleStreams()
            }
            updatePipParams(viewModel.uiState.value, castManager.castState.value.isConnected)
        }
    }

    override fun onStart() {
        super.onStart()
        castManager.startListening()
        if (!isInPictureInPictureMode && !castManager.castState.value.isConnected) {
            resumeVisibleStreams()
        }
    }

    override fun onStop() {
        castManager.stopListening()
        webViewPool.pauseAll()
        super.onStop()
    }

    override fun onDestroy() {
        unregisterReceiver(pipActionReceiver)
        webViewPool.destroyAll()
        super.onDestroy()
    }

    private fun enterPipIfPossible() {
        val state = viewModel.uiState.value
        if (state.streams.isEmpty() || castManager.castState.value.isConnected) return
        enterPictureInPictureMode(buildPipParams(state, isCasting = false))
    }

    private fun resumeVisibleStreams() {
        if (castManager.castState.value.isConnected) {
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
        updatePipParams(viewModel.uiState.value, castManager.castState.value.isConnected)
    }

    private fun toggleActivePipMute() {
        val state = viewModel.uiState.value
        val activeId = resolveActivePipStreamId(state) ?: return
        val muted = viewModel.toggleMute(activeId)
        webViewPool.ensurePlaying(activeId, muted)
        updatePipParams(viewModel.uiState.value, castManager.castState.value.isConnected)
    }

    private fun resolveActivePipStreamId(state: MultiTwitchUiState): String? {
        return state.pipStreamId?.takeIf { id -> state.streams.any { it.id == id } }
            ?: state.focusedStreamId?.takeIf { id -> state.streams.any { it.id == id } }
            ?: state.streams.firstOrNull { !it.isMuted }?.id
            ?: state.streams.firstOrNull()?.id
    }

    private fun updatePipParams(state: MultiTwitchUiState, isCasting: Boolean) {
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
