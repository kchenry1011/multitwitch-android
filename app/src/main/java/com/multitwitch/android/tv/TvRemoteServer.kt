package com.multitwitch.android.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.multitwitch.android.model.StreamItem
import com.multitwitch.android.model.StreamPlatform
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class TvSyncCommand(
    val streams: List<StreamItem>,
    val focusedStreamId: String?
)

/**
 * Lightweight local Wi-Fi HTTP server that runs ONLY on Google TV / Android TV.
 * Advertises itself over mDNS (NsdManager) so the Pixel app discovers the TV automatically,
 * and receives stream/audio/focus commands in real time over the local LAN.
 */
class TvRemoteServer(
    private val context: Context,
    private val onSyncReceived: (TvSyncCommand) -> Unit,
    private val onReloadReceived: (String) -> Unit,
    private val onStopReceived: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newCachedThreadPool()
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null

    val deviceName: String = TvDeviceInfo.friendlyDeviceName(context)
    var boundPort: Int = TvDeviceInfo.DEFAULT_PORT
        private set

    fun start() {
        if (!running.compareAndSet(false, true)) return

        executor.execute {
            try {
                val sock = ServerSocket().apply {
                    reuseAddress = true
                    try {
                        bind(InetSocketAddress(TvDeviceInfo.DEFAULT_PORT))
                    } catch (_: Exception) {
                        bind(InetSocketAddress(0))
                    }
                }
                serverSocket = sock
                boundPort = sock.localPort
                registerNsdService(boundPort)

                while (running.get() && !sock.isClosed) {
                    val client = try {
                        sock.accept()
                    } catch (_: Exception) {
                        break
                    }
                    executor.execute { handleClient(client) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start TV remote server", e)
            }
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        unregisterNsdService()
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 5000
            val input = BufferedInputStream(s.getInputStream())
            val output = s.getOutputStream()

            val requestLine = readLine(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1].substringBefore("?")

            var contentLength = 0
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            val bodyBytes = if (contentLength > 0 && contentLength <= 262_144) {
                val buf = ByteArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = input.read(buf, read, contentLength - read)
                    if (n <= 0) break
                    read += n
                }
                buf.copyOf(read)
            } else {
                ByteArray(0)
            }
            val body = String(bodyBytes, Charsets.UTF_8)

            when {
                method == "GET" && path == "/ping" -> {
                    val resp = JSONObject().apply {
                        put("ok", true)
                        put("name", deviceName)
                        put("port", boundPort)
                    }.toString()
                    writeJsonResponse(output, 200, resp)
                }
                method == "POST" && path == "/sync" -> {
                    val parsed = parseSyncCommand(body)
                    if (parsed != null) {
                        mainHandler.post { onSyncReceived(parsed) }
                        writeJsonResponse(output, 200, """{"ok":true}""")
                    } else {
                        writeJsonResponse(output, 400, """{"ok":false}""")
                    }
                }
                method == "POST" && path == "/reload" -> {
                    val streamId = try {
                        JSONObject(body).optString("streamId", "")
                    } catch (_: Exception) {
                        ""
                    }
                    if (streamId.isNotBlank()) {
                        mainHandler.post { onReloadReceived(streamId) }
                    }
                    writeJsonResponse(output, 200, """{"ok":true}""")
                }
                method == "POST" && path == "/stop" -> {
                    mainHandler.post { onStopReceived() }
                    writeJsonResponse(output, 200, """{"ok":true}""")
                }
                else -> {
                    writeJsonResponse(output, 404, """{"ok":false}""")
                }
            }
        }
    }

    private fun parseSyncCommand(body: String): TvSyncCommand? {
        return try {
            val json = JSONObject(body)
            val arr = json.optJSONArray("streams")
            val streams = ArrayList<StreamItem>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val sourceId = obj.optString("sourceId", "").trim()
                    if (id.isEmpty() || sourceId.isEmpty()) continue
                    val platform = if (obj.optString("platform").equals("YOUTUBE", ignoreCase = true)) {
                        StreamPlatform.YOUTUBE
                    } else {
                        StreamPlatform.TWITCH
                    }
                    val displayName = obj.optString("displayName", sourceId).ifBlank { sourceId }
                    val isMuted = obj.optBoolean("isMuted", true)
                    streams.add(
                        StreamItem(
                            id = id,
                            platform = platform,
                            sourceId = sourceId,
                            displayName = displayName,
                            isMuted = isMuted
                        )
                    )
                }
            }
            val focusedRaw = if (json.isNull("focusedStreamId")) null else json.optString("focusedStreamId", "")
            val focused = focusedRaw?.takeIf { it.isNotBlank() }
            TvSyncCommand(streams = streams, focusedStreamId = focused)
        } catch (e: Exception) {
            Log.w(TAG, "Invalid sync payload", e)
            null
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (sb.isEmpty()) null else sb.toString()
            }
            if (b == '\n'.code) {
                if (prev == '\r'.code && sb.isNotEmpty()) {
                    sb.deleteCharAt(sb.length - 1)
                }
                return sb.toString()
            }
            sb.append(b.toChar())
            prev = b
        }
    }

    private fun writeJsonResponse(output: OutputStream, status: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        val statusText = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            else -> "Not Found"
        }
        val headers = "HTTP/1.1 $status $statusText\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        output.write(headers.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun registerNsdService(port: Int) {
        try {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            nsdManager = mgr
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = "MultiTwitch-$deviceName"
                serviceType = TvDeviceInfo.SERVICE_TYPE
                setPort(port)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo?) {
                    Log.i(TAG, "TV NSD registered: ${info?.serviceName} on port $port")
                }

                override fun onRegistrationFailed(info: NsdServiceInfo?, errorCode: Int) {
                    Log.w(TAG, "TV NSD registration failed: $errorCode")
                }

                override fun onServiceUnregistered(info: NsdServiceInfo?) {}
                override fun onUnregistrationFailed(info: NsdServiceInfo?, errorCode: Int) {}
            }
            registrationListener = listener
            mgr.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w(TAG, "Could not register NSD service", e)
        }
    }

    private fun unregisterNsdService() {
        try {
            val mgr = nsdManager
            val listener = registrationListener
            if (mgr != null && listener != null) {
                mgr.unregisterService(listener)
            }
        } catch (_: Exception) {
        }
        registrationListener = null
    }

    companion object {
        private const val TAG = "TvRemoteServer"
    }
}
