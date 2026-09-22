package com.voiceshield.app.repository

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object VoiceShieldBackendConfig {
    const val BASE_URL = "http://192.168.7.12:8000"
}

enum class BackendWebSocketState { DISCONNECTED, CONNECTING, CONNECTED, FAILED }

class BackendWebSocketRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()

    private val _connectionState = MutableStateFlow(BackendWebSocketState.DISCONNECTED)
    val connectionState: StateFlow<BackendWebSocketState> = _connectionState.asStateFlow()

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var activeCallId: String? = null

    @Synchronized
    fun connect(callId: String) {
        if (activeCallId == callId && _connectionState.value in setOf(
                BackendWebSocketState.CONNECTING, BackendWebSocketState.CONNECTED
            )) return
        disconnect()
        activeCallId = callId
        _connectionState.value = BackendWebSocketState.CONNECTING
        val wsUrl = VoiceShieldBackendConfig.BASE_URL.replaceFirst("http://", "ws://") + "/ws/call/$callId"
        Log.d(TAG, "BACKEND_WS_CONNECT callId=$callId url=$wsUrl")
        try {
            webSocket = client.newWebSocket(Request.Builder().url(wsUrl).build(), listenerFor(callId))
        } catch (error: Exception) {
            Log.e(TAG, "BACKEND_WS_CONNECT_FAILED callId=$callId", error)
            activeCallId = null
            _connectionState.value = BackendWebSocketState.FAILED
        }
    }

    @Synchronized
    fun disconnect() {
        val socket = webSocket
        webSocket = null
        activeCallId = null
        if (socket != null) {
            Log.d(TAG, "BACKEND_WS_DISCONNECT")
            socket.close(1000, "Call ended")
        }
        _connectionState.value = BackendWebSocketState.DISCONNECTED
    }

    private fun listenerFor(callId: String) = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (activeCallId != callId) {
                webSocket.close(1000, "Call no longer active")
                return
            }
            Log.d(TAG, "BACKEND_WS_CONNECTED callId=$callId")
            _connectionState.value = BackendWebSocketState.CONNECTED
            val message = JSONObject().put("type", "CALL_STARTED").put("call_id", callId).toString()
            if (!webSocket.send(message)) Log.w(TAG, "BACKEND_WS_SEND_FAILED callId=$callId type=CALL_STARTED")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val message = JSONObject(text)
                if (message.optString("type") == "CALL_CONNECTED" && message.optString("call_id") == callId) {
                    Log.d(TAG, "BACKEND_CALL_CONNECTED callId=$callId")
                } else {
                    Log.d(TAG, "BACKEND_WS_MESSAGE callId=$callId message=$text")
                }
            } catch (error: Exception) {
                Log.w(TAG, "BACKEND_WS_INVALID_MESSAGE callId=$callId", error)
            }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            Log.d(TAG, "BACKEND_WS_BINARY_MESSAGE callId=$callId bytes=${bytes.size}")
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "BACKEND_WS_CLOSING callId=$callId code=$code reason=$reason")
            webSocket.close(code, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d(TAG, "BACKEND_WS_CLOSED callId=$callId code=$code reason=$reason")
            if (activeCallId == callId) {
                this@BackendWebSocketRepository.webSocket = null
                activeCallId = null
                _connectionState.value = BackendWebSocketState.DISCONNECTED
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "BACKEND_WS_FAILURE callId=$callId httpCode=${response?.code}", t)
            if (activeCallId == callId) {
                this@BackendWebSocketRepository.webSocket = null
                activeCallId = null
                _connectionState.value = BackendWebSocketState.FAILED
            }
        }
    }

    private companion object { const val TAG = "BackendWebSocket" }
}
