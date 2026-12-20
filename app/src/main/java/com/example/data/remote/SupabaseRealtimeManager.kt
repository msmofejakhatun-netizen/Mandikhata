package com.example.data.remote

import android.net.Uri
import com.example.data.SupabaseConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight Supabase Realtime Phoenix WebSocket client.
 * Subscribes to INSERT events on public.online_orders filtered to wholesaler_id=eq.<userId>.
 */
class SupabaseRealtimeManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // Keep open for WebSocket
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refCounter = AtomicInteger(1)

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var activeWholesalerId: String? = null
    private var activeAccessToken: String? = null
    private var shouldStayConnected: Boolean = false
    private var reconnectAttempt: Int = 0

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _newOrderIds = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val newOrderIds: SharedFlow<String> = _newOrderIds.asSharedFlow()

    fun connect(wholesalerId: String, accessToken: String) {
        if (!SupabaseConfig.isConfigured || wholesalerId.isBlank() || accessToken.isBlank()) return
        val sameTarget = shouldStayConnected && activeWholesalerId == wholesalerId && webSocket != null
        activeWholesalerId = wholesalerId
        activeAccessToken = accessToken
        shouldStayConnected = true

        if (sameTarget) {
            // Refresh JWT on existing live socket
            sendAccessTokenUpdate(accessToken)
            return
        }

        reconnectAttempt = 0
        openSocket()
    }

    fun updateAccessToken(accessToken: String) {
        if (accessToken.isBlank()) return
        activeAccessToken = accessToken
        if (_isConnected.value) {
            sendAccessTokenUpdate(accessToken)
        }
    }

    fun disconnect() {
        shouldStayConnected = false
        activeWholesalerId = null
        activeAccessToken = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        runCatching { webSocket?.close(1000, "Signed out") }
        webSocket = null
        _isConnected.value = false
    }

    private fun openSocket() {
        val wholesalerId = activeWholesalerId ?: return
        val accessToken = activeAccessToken ?: return
        val baseUrl = SupabaseConfig.rawUrl
        val anonKey = SupabaseConfig.anonKey
        if (baseUrl.isBlank() || anonKey.isBlank()) return

        runCatching { webSocket?.close(1000, "Reconnecting") }
        webSocket = null

        val wsScheme = if (baseUrl.startsWith("https://", ignoreCase = true)) "wss" else "ws"
        val host = baseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
        val wsUrl = "$wsScheme://$host/realtime/v1/websocket?apikey=${Uri.encode(anonKey)}&vsn=1.0.0"

        val request = Request.Builder().url(wsUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                sendJoinOnlineOrders(webSocket, wholesalerId, accessToken)
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                _isConnected.value = false
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _isConnected.value = false
                heartbeatJob?.cancel()
                if (this@SupabaseRealtimeManager.webSocket === webSocket) {
                    this@SupabaseRealtimeManager.webSocket = null
                }
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _isConnected.value = false
                heartbeatJob?.cancel()
                if (this@SupabaseRealtimeManager.webSocket === webSocket) {
                    this@SupabaseRealtimeManager.webSocket = null
                }
                scheduleReconnect()
            }
        })
    }

    private fun sendJoinOnlineOrders(ws: WebSocket, wholesalerId: String, accessToken: String) {
        val pgChange = JSONObject().apply {
            put("event", "INSERT")
            put("schema", "public")
            put("table", "online_orders")
            put("filter", "wholesaler_id=eq.$wholesalerId")
        }
        val config = JSONObject().apply {
            put("broadcast", JSONObject().apply { put("self", false) })
            put("presence", JSONObject().apply { put("key", "") })
            put("postgres_changes", JSONArray().put(pgChange))
        }
        val payload = JSONObject().apply {
            put("config", config)
            put("access_token", accessToken)
        }
        val joinMsg = JSONObject().apply {
            put("topic", TOPIC_ONLINE_ORDERS)
            put("event", "phx_join")
            put("payload", payload)
            put("ref", refCounter.getAndIncrement().toString())
        }
        ws.send(joinMsg.toString())
    }

    private fun sendAccessTokenUpdate(accessToken: String) {
        val ws = webSocket ?: return
        val msg = JSONObject().apply {
            put("topic", TOPIC_ONLINE_ORDERS)
            put("event", "access_token")
            put("payload", JSONObject().apply { put("access_token", accessToken) })
            put("ref", refCounter.getAndIncrement().toString())
        }
        ws.send(msg.toString())
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && shouldStayConnected && webSocket === ws) {
                delay(25_000L)
                val beat = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }
                runCatching { ws.send(beat.toString()) }
            }
        }
    }

    private fun scheduleReconnect() {
        if (!shouldStayConnected) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(5)
            val delayMs = (2_000L * (1L shl (reconnectAttempt - 1))).coerceAtMost(30_000L)
            delay(delayMs)
            if (shouldStayConnected) {
                openSocket()
            }
        }
    }

    private fun handleIncomingMessage(raw: String) {
        runCatching {
            val json = JSONObject(raw)
            val event = json.optString("event")
            val topic = json.optString("topic")
            if (event == "phx_reply" && topic == TOPIC_ONLINE_ORDERS) {
                val status = json.optJSONObject("payload")?.optString("status")
                _isConnected.value = status.equals("ok", ignoreCase = true)
                return
            }
            if (event == "postgres_changes") {
                val dataObj = json.optJSONObject("payload")?.optJSONObject("data") ?: return
                val type = dataObj.optString("type")
                val table = dataObj.optString("table")
                if (!type.equals("INSERT", ignoreCase = true) || table != "online_orders") return
                val record = dataObj.optJSONObject("record") ?: return
                val status = record.optString("status", "NEW")
                val orderId = record.optString("id")
                if (orderId.isNotBlank() && status.equals("NEW", ignoreCase = true)) {
                    _newOrderIds.tryEmit(orderId)
                }
            }
        }
    }

    companion object {
        private const val TOPIC_ONLINE_ORDERS = "realtime:public:online_orders"
    }
}
