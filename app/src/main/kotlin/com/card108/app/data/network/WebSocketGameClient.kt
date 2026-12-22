package com.card108.app.data.network

import com.card108.shared.protocol.ClientMessage
import com.card108.shared.protocol.GameJson
import com.card108.shared.protocol.JoinMode
import com.card108.shared.protocol.ServerMessage
import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString
import java.util.concurrent.TimeUnit

class WebSocketGameClient(
    private val serverUrl: String,
    private val playerName: String,
    private val sessionToken: String,
    private val initialMode: JoinMode,
    private val initialRoomCode: String? = null
) {
    private val client = HttpClient(OkHttp) {
        engine {
            config {
                pingInterval(15, TimeUnit.SECONDS)
                connectTimeout(8, TimeUnit.SECONDS)
                readTimeout(0, TimeUnit.SECONDS)
            }
        }
        install(WebSockets)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val outgoing = Channel<ClientMessage>(capacity = Channel.BUFFERED)

    private val _incoming = MutableSharedFlow<ServerMessage>(extraBufferCapacity = 64)
    val incoming: SharedFlow<ServerMessage> = _incoming.asSharedFlow()

    private val _status = MutableStateFlow<ClientWsStatus>(ClientWsStatus.Connecting)
    val status: StateFlow<ClientWsStatus> = _status.asStateFlow()

    @Volatile
    private var lastJoinedRoomCode: String? = initialRoomCode

    @Volatile
    private var closedByUser = false

    private var connectionJob: Job? = null

    fun start() {
        closedByUser = false
        connectionJob?.cancel()
        connectionJob = scope.launch {
            var attempt = 0
            while (isActive && !closedByUser) {
                if (attempt == 0) {
                    _status.value = ClientWsStatus.Connecting
                } else {
                    _status.value = ClientWsStatus.Reconnecting(attempt)
                    delay((attempt.coerceAtMost(5) * 1500L))
                }
                if (closedByUser) break

                try {
                    client.webSocket(urlString = serverUrl) {
                        val isReconnect = lastJoinedRoomCode != null && attempt > 0
                        attempt = 0
                        _status.value = ClientWsStatus.Connected

                        val modeToSend = when {
                            isReconnect -> JoinMode.RECONNECT
                            lastJoinedRoomCode != null && initialMode == JoinMode.CREATE_ROOM -> JoinMode.RECONNECT
                            else -> initialMode
                        }

                        val hello = ClientMessage.Hello(
                            playerName = playerName,
                            sessionToken = sessionToken,
                            mode = modeToSend,
                            roomCode = lastJoinedRoomCode
                        )
                        send(Frame.Text(GameJson.encodeToString<ClientMessage>(hello)))

                        val sender = launch {
                            for (msg in outgoing) {
                                val text = GameJson.encodeToString<ClientMessage>(msg)
                                send(Frame.Text(text))
                            }
                        }

                        try {
                            for (frame in this@webSocket.incoming) {
                                if (frame !is Frame.Text) continue
                                val raw = frame.readText()
                                val decoded = runCatching {
                                    GameJson.decodeFromString<ServerMessage>(raw)
                                }.getOrNull() ?: continue
                                if (decoded is ServerMessage.Welcome) {
                                    lastJoinedRoomCode = decoded.roomCode
                                }
                                _incoming.emit(decoded)
                            }
                        } finally {
                            sender.cancel()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (closedByUser) break
                    if (lastJoinedRoomCode == null && attempt >= 1) {
                        _status.value = ClientWsStatus.Failed(
                            e.localizedMessage ?: "Не удалось подключиться к серверу"
                        )
                        return@launch
                    }
                }
                attempt++
            }
        }
    }

    suspend fun send(message: ClientMessage) {
        outgoing.trySend(message)
    }

    fun close() {
        closedByUser = true
        outgoing.trySend(ClientMessage.LeaveRoom)
        connectionJob?.cancel()
        scope.cancel()
        runCatching { client.close() }
    }
}

sealed class ClientWsStatus {
    data object Connecting : ClientWsStatus()
    data object Connected : ClientWsStatus()
    data class Reconnecting(val attempt: Int) : ClientWsStatus()
    data class Failed(val message: String) : ClientWsStatus()
}
