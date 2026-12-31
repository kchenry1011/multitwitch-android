package com.multitwitch.android.cast

import android.content.Context
import android.util.Log
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.multitwitch.android.BuildConfig
import com.multitwitch.android.data.StreamPreferences
import com.multitwitch.android.model.StreamItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

data class CastUiState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val deviceName: String? = null,
    val configuredAppId: String = "",
    val needsRestartForNewAppId: Boolean = false
) {
    val hasCustomAppId: Boolean get() = configuredAppId.isNotBlank()
}

class MultiTwitchCastManager(private val context: Context) {
    private val prefs = StreamPreferences(context)
    private var castContext: CastContext? = null
    private var castSession: CastSession? = null

    private val initialAppId = prefs.getCastAppId().ifBlank { BuildConfig.CAST_APP_ID.trim() }

    private val _castState = MutableStateFlow(
        CastUiState(configuredAppId = initialAppId)
    )
    val castState: StateFlow<CastUiState> = _castState.asStateFlow()

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) {
            _castState.update { it.copy(isConnecting = true) }
        }

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            castSession = session
            _castState.update {
                it.copy(
                    isConnected = true,
                    isConnecting = false,
                    deviceName = session.castDevice?.friendlyName ?: "Chromecast"
                )
            }
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            castSession = null
            _castState.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
        }

        override fun onSessionEnding(session: CastSession) {
            // No-op
        }

        override fun onSessionEnded(session: CastSession, error: Int) {
            castSession = null
            _castState.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) {
            _castState.update { it.copy(isConnecting = true) }
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            castSession = session
            _castState.update {
                it.copy(
                    isConnected = true,
                    isConnecting = false,
                    deviceName = session.castDevice?.friendlyName ?: "Chromecast"
                )
            }
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            castSession = null
            _castState.update { it.copy(isConnected = false, isConnecting = false, deviceName = null) }
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            _castState.update { it.copy(isConnecting = true) }
        }
    }

    fun initialize() {
        try {
            val ctx = CastContext.getSharedInstance(context)
            castContext = ctx
            val current = ctx.sessionManager.currentCastSession
            if (current != null && current.isConnected) {
                castSession = current
                _castState.update {
                    it.copy(
                        isConnected = true,
                        isConnecting = false,
                        deviceName = current.castDevice?.friendlyName ?: "Chromecast"
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "CastContext unavailable on this device", e)
        }
    }

    fun startListening() {
        castContext?.sessionManager?.addSessionManagerListener(
            sessionListener,
            CastSession::class.java
        )
    }

    fun stopListening() {
        castContext?.sessionManager?.removeSessionManagerListener(
            sessionListener,
            CastSession::class.java
        )
    }

    fun saveCustomAppId(appId: String) {
        val cleaned = appId.trim().uppercase()
        prefs.setCastAppId(cleaned)
        _castState.update {
            it.copy(
                configuredAppId = cleaned,
                needsRestartForNewAppId = cleaned != initialAppId
            )
        }
    }

    fun syncState(
        streams: List<StreamItem>,
        focusedStreamId: String?,
        toast: String? = null
    ) {
        val session = castSession ?: castContext?.sessionManager?.currentCastSession
        if (session == null || !session.isConnected) return

        val streamsArray = JSONArray()
        for (stream in streams) {
            streamsArray.put(
                JSONObject().apply {
                    put("id", stream.id)
                    put("platform", stream.platform.name)
                    put("sourceId", stream.sourceId)
                    put("displayName", stream.displayName)
                    put("isMuted", stream.isMuted)
                }
            )
        }

        val payload = JSONObject().apply {
            put("type", "SYNC_STATE")
            put("streams", streamsArray)
            put("focusedStreamId", focusedStreamId ?: JSONObject.NULL)
            if (toast != null) put("toast", toast)
        }

        sendRaw(session, payload.toString())
    }

    fun reloadStream(streamId: String) {
        val session = castSession ?: castContext?.sessionManager?.currentCastSession
        if (session == null || !session.isConnected) return

        val payload = JSONObject().apply {
            put("type", "RELOAD")
            put("streamId", streamId)
        }
        sendRaw(session, payload.toString())
    }

    fun disconnect() {
        try {
            castContext?.sessionManager?.endCurrentSession(true)
        } catch (e: Exception) {
            Log.w(TAG, "Error ending Cast session", e)
        }
    }

    private fun sendRaw(session: CastSession, json: String) {
        try {
            session.sendMessage(MultiTwitchCastOptionsProvider.CAST_NAMESPACE, json)
                .setResultCallback { status ->
                    if (!status.isSuccess) {
                        Log.w(TAG, "Cast message failed: ${status.statusMessage}")
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "Error sending Cast message", e)
        }
    }

    companion object {
        private const val TAG = "MultiTwitchCast"
    }
}
