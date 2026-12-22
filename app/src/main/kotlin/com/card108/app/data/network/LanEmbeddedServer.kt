package com.card108.app.data.network

import com.card108.app.data.session.LocalAuthorityRoom
import com.card108.shared.protocol.ClientMessage
import com.card108.shared.protocol.GameJson
import com.card108.shared.protocol.ServerMessage
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * Embedded Ktor CIO WebSocket server running inside the Host's Android device for LAN multiplayer!
 */
class LanEmbeddedServer(
    val port: Int,
    private val room: LocalAuthorityRoom
) {
    private val clientSockets = ConcurrentHashMap<String, WebSocketSession>()
    private var engine: ApplicationEngine? = null

    suspend fun start() = withContext(Dispatchers.IO) {
        val srv = embeddedServer(CIO, port = port, host = "0.0.0.0") {
            install(WebSockets) {
                pingPeriod = Duration.ofSeconds(15)
                timeout = Duration.ofSeconds(40)
                maxFrameSize = Long.MAX_VALUE
                masking = false
            }

            routing {
                webSocket("/ws") {
                    var playerId: String? = null
                    try {
                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val raw = frame.readText()
                            val msg = runCatching {
                                GameJson.decodeFromString<ClientMessage>(raw)
                            }.getOrNull() ?: continue

                            if (msg is ClientMessage.Hello) {
                                val res = room.joinOrReconnectClient(msg.playerName, msg.sessionToken)
                                res.onSuccess { pid ->
                                    playerId = pid
                                    clientSockets[pid] = this
                                    val welcome = ServerMessage.Welcome(
                                        playerId = pid,
                                        sessionToken = msg.sessionToken,
                                        roomCode = room.roomCode
                                    )
                                    send(Frame.Text(GameJson.encodeToString<ServerMessage>(welcome)))
                                    send(Frame.Text(GameJson.encodeToString<ServerMessage>(room.getServerSnapshotMessage(pid))))
                                }.onFailure { ex ->
                                    val err = ServerMessage.ErrorMessage(ex.message ?: "Ошибка подключения")
                                    send(Frame.Text(GameJson.encodeToString<ServerMessage>(err)))
                                }
                            } else {
                                val pid = playerId ?: continue
                                room.handleAction(pid, msg)
                            }
                        }
                    } finally {
                        playerId?.let { pid ->
                            clientSockets.remove(pid)
                            room.onClientDisconnected(pid)
                        }
                    }
                }
            }
        }
        engine = srv
        srv.start(wait = false)
    }

    suspend fun sendToClient(playerId: String, message: ServerMessage) {
        val ws = clientSockets[playerId] ?: return
        val json = GameJson.encodeToString<ServerMessage>(message)
        runCatching { ws.send(Frame.Text(json)) }
    }

    suspend fun broadcastToClients(message: ServerMessage) {
        val json = GameJson.encodeToString<ServerMessage>(message)
        for (ws in clientSockets.values) {
            runCatching { ws.send(Frame.Text(json)) }
        }
    }

    fun stop() {
        clientSockets.clear()
        runCatching { engine?.stop(500, 1000) }
        engine = null
    }
}
