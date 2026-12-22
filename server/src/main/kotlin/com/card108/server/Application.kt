package com.card108.server

import com.card108.shared.protocol.ClientMessage
import com.card108.shared.protocol.GameJson
import com.card108.shared.protocol.JoinMode
import com.card108.shared.protocol.ServerMessage
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.serialization.encodeToString
import java.time.Duration

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val host = System.getenv("HOST") ?: "0.0.0.0"
    println("Starting Card108 Online Server on $host:$port")
    embeddedServer(Netty, port = port, host = host, module = Application::card108Module)
        .start(wait = true)
}

fun Application.card108Module() {
    val roomManager = OnlineRoomManager()

    install(WebSockets) {
        pingPeriod = Duration.ofSeconds(15)
        timeout = Duration.ofSeconds(45)
        maxFrameSize = Long.MAX_VALUE
        masking = false
    }

    routing {
        get("/") {
            call.respondText(
                "Card108 Game Server is running. Active rooms: ${roomManager.activeRoomsCount()}",
                ContentType.Text.Plain
            )
        }

        get("/health") {
            call.respondText(
                """{"status":"ok","rooms":${roomManager.activeRoomsCount()}}""",
                ContentType.Application.Json
            )
        }

        webSocket("/ws") {
            var currentRoom: OnlineRoom? = null
            var currentPlayerId: String? = null

            try {
                for (frame in incoming) {
                    if (frame !is Frame.Text) continue
                    val raw = frame.readText()
                    val message = runCatching {
                        GameJson.decodeFromString<ClientMessage>(raw)
                    }.getOrNull() ?: continue

                    if (message is ClientMessage.Hello) {
                        val targetRoom = when (message.mode) {
                            JoinMode.CREATE_ROOM -> roomManager.createPrivateRoom()
                            JoinMode.JOIN_ROOM, JoinMode.RECONNECT -> {
                                val code = message.roomCode?.trim().orEmpty()
                                roomManager.getRoom(code)
                            }
                            JoinMode.MATCHMAKING -> roomManager.findOrCreateMatchmakingRoom()
                            JoinMode.LAN -> roomManager.createPrivateRoom()
                        }

                        if (targetRoom == null) {
                            val err = GameJson.encodeToString<ServerMessage>(
                                ServerMessage.ErrorMessage(
                                    message = "Комната ${message.roomCode.orEmpty()} не найдена",
                                    code = "ROOM_NOT_FOUND"
                                )
                            )
                            send(Frame.Text(err))
                            continue
                        }

                        val joined = targetRoom.joinOrReconnect(
                            playerName = message.playerName,
                            sessionToken = message.sessionToken,
                            ws = this
                        )
                        joined.onSuccess { (playerId, _, _) ->
                            currentRoom = targetRoom
                            currentPlayerId = playerId
                        }.onFailure { ex ->
                            val err = GameJson.encodeToString<ServerMessage>(
                                ServerMessage.ErrorMessage(
                                    message = ex.message ?: "Не удалось подключиться",
                                    code = "JOIN_FAILED"
                                )
                            )
                            send(Frame.Text(err))
                        }
                    } else {
                        val room = currentRoom ?: continue
                        val pid = currentPlayerId ?: continue
                        room.handleMessage(pid, message)
                    }
                }
            } finally {
                val room = currentRoom
                val pid = currentPlayerId
                if (room != null && pid != null) {
                    room.onDisconnected(pid)
                }
            }
        }
    }
}
