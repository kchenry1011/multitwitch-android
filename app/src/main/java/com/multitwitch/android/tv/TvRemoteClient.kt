package com.multitwitch.android.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.multitwitch.android.data.StreamPreferences
import com.multitwitch.android.model.StreamItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class DiscoveredTv(
    val name: String,
    val host: String,
    val port: Int
) {
    val key: String get() = "$host:$port"
}

data class TvRemoteClientState(
    val discoveredTvs: List<DiscoveredTv> = emptyList(),
    val connectedTv: DiscoveredTv? = null,
    val isConnecting: Boolean = false,
    val lastError: String? = null,
    val lastSavedHost: String = ""
) {
    val isConnected: Boolean get() = connectedTv != null
}

/**
 * Discovers MultiTwitch Google TV instances over local Wi-Fi (NSD/mDNS) and sends
 * live stream, audio, and focus state directly over LAN HTTP.
 */
class TvRemoteClient(private val context: Context) {
    private val prefs = StreamPreferences(context)
    private val executor = Executors.newSingleThreadExecutor()
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val _state = MutableStateFlow(
        TvRemoteClientState(lastSavedHost = prefs.getLastTvHost())
    )
    val state: StateFlow<TvRemoteClientState> = _state.asStateFlow()

    fun startDiscovery() {
        if (discoveryListener != null || nsdManager == null) return
        try {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                    stopDiscovery()
                }

                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                override fun onDiscoveryStarted(serviceType: String?) {}
                override fun onDiscoveryStopped(serviceType: String?) {}

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (!serviceInfo.serviceType.contains("multitwitch", ignoreCase = true)) return
                    resolveService(serviceInfo)
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    val lostName = cleanServiceName(serviceInfo.serviceName)
                    _state.update { s ->
                        s.copy(discoveredTvs = s.discoveredTvs.filterNot { it.name == lostName })
                    }
                }
            }
            discoveryListener = listener
            nsdManager.discoverServices(
                TvDeviceInfo.SERVICE_TYPE,
                NsdManager.PROTOCOL_DNS_SD,
                listener
            )
        } catch (e: Exception) {
            Log.w(TAG, "NSD discovery failed to start", e)
        }
    }

    fun stopDiscovery() {
        try {
            discoveryListener?.let { nsdManager?.stopServiceDiscovery(it) }
        } catch (_: Exception) {
        }
        discoveryListener = null
    }

    @Suppress("DEPRECATION")
    private fun resolveService(serviceInfo: NsdServiceInfo) {
        try {
            nsdManager?.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) {}
                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host?.hostAddress ?: return
                    val port = info.port.takeIf { it > 0 } ?: TvDeviceInfo.DEFAULT_PORT
                    val friendly = cleanServiceName(info.serviceName)
                    val tv = DiscoveredTv(name = friendly, host = host, port = port)
                    _state.update { s ->
                        val updated = (s.discoveredTvs.filterNot { it.key == tv.key } + tv)
                        s.copy(discoveredTvs = updated)
                    }
                }
            })
        } catch (_: Exception) {
        }
    }

    fun connectToHost(hostInput: String, port: Int = TvDeviceInfo.DEFAULT_PORT, onConnected: () -> Unit = {}) {
        val cleaned = hostInput.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
        if (cleaned.isEmpty()) return

        val host = cleaned.substringBefore(":")
        val parsedPort = cleaned.substringAfter(":", "").toIntOrNull() ?: port

        _state.update { it.copy(isConnecting = true, lastError = null) }

        executor.execute {
            try {
                val url = URL("http://$host:$parsedPort/ping")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 3500
                }
                val code = conn.responseCode
                val body = if (code == 200) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    ""
                }
                conn.disconnect()

                if (code == 200) {
                    val name = try {
                        JSONObject(body).optString("name", "Google TV").ifBlank { "Google TV" }
                    } catch (_: Exception) {
                        "Google TV"
                    }
                    val tv = DiscoveredTv(name = name, host = host, port = parsedPort)
                    prefs.setLastTvHost(if (parsedPort == TvDeviceInfo.DEFAULT_PORT) host else "$host:$parsedPort")
                    _state.update { s ->
                        s.copy(
                            connectedTv = tv,
                            isConnecting = false,
                            lastError = null,
                            lastSavedHost = prefs.getLastTvHost(),
                            discoveredTvs = (s.discoveredTvs.filterNot { it.key == tv.key } + tv)
                        )
                    }
                    onConnected()
                } else {
                    _state.update {
                        it.copy(
                            isConnecting = false,
                            lastError = "TV didn't respond (HTTP $code). Make sure MultiTwitch is open on your TV."
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to connect to TV $host:$parsedPort", e)
                _state.update {
                    it.copy(
                        isConnecting = false,
                        lastError = "Couldn't reach $host:$parsedPort. Open MultiTwitch on your Google TV first."
                    )
                }
            }
        }
    }

    fun connectToTv(tv: DiscoveredTv, onConnected: () -> Unit = {}) {
        connectToHost(tv.host, tv.port, onConnected)
    }

    fun syncState(streams: List<StreamItem>, focusedStreamId: String?) {
        val tv = _state.value.connectedTv ?: return
        val arr = JSONArray()
        for (stream in streams) {
            arr.put(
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
            put("streams", arr)
            put("focusedStreamId", focusedStreamId ?: JSONObject.NULL)
        }.toString()

        postJson(tv, "/sync", payload)
    }

    fun reloadStream(streamId: String) {
        val tv = _state.value.connectedTv ?: return
        val payload = JSONObject().apply {
            put("streamId", streamId)
        }.toString()
        postJson(tv, "/reload", payload)
    }

    fun disconnect(stopTvPlayback: Boolean = true) {
        val tv = _state.value.connectedTv
        _state.update { it.copy(connectedTv = null, isConnecting = false, lastError = null) }
        if (tv != null && stopTvPlayback) {
            postJson(tv, "/stop", "{}")
        }
    }

    private fun postJson(tv: DiscoveredTv, path: String, json: String) {
        executor.execute {
            try {
                val url = URL("http://${tv.host}:${tv.port}$path")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 3500
                    readTimeout = 3500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                conn.responseCode
                conn.disconnect()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send $path to TV ${tv.host}:${tv.port}", e)
            }
        }
    }

    private fun cleanServiceName(raw: String?): String {
        return raw.orEmpty()
            .removePrefix("MultiTwitch-")
            .trim()
            .ifBlank { "Google TV" }
    }

    companion object {
        private const val TAG = "TvRemoteClient"
    }
}
