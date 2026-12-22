package com.card108.app.data.session

import com.card108.app.data.network.LanDiscoveryManager
import com.card108.app.data.network.LanEmbeddedServer
import com.card108.app.domain.repository.GameSessionRepository
import com.card108.app.domain.repository.SessionConnectionState
import com.card108.app.domain.repository.SessionMode
import com.card108.shared.model.*
import com.card108.shared.protocol.ClientMessage
import com.card108.shared.protocol.LanRoomAnnouncement
import com.card108.shared.protocol.ServerMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class LanHostGameSession(
    private val hostName: String,
    private val discoveryManager: LanDiscoveryManager,
    private val port: Int = LanDiscoveryManager.DEFAULT_WS_PORT
) : GameSessionRepository {

    override val mode = SessionMode.LAN_HOST
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow<SessionConnectionState>(SessionConnectionState.Connecting)
    override val connectionState = _connectionState.asStateFlow()

    private val _viewState = MutableStateFlow<PlayerViewState?>(null)
    override val viewState = _viewState.asStateFlow()

    private val _emojis = MutableSharedFlow<EmojiEvent>(extraBufferCapacity = 32)
    override val emojis = _emojis.asSharedFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val errors = _errors.asSharedFlow()

    private val _timerTick = MutableStateFlow<Pair<String?, Int>?>(null)
    override val timerTick = _timerTick.asStateFlow()

    private var server: LanEmbeddedServer? = null

    private val room: LocalAuthorityRoom = LocalAuthorityRoom(
        roomCode = "LAN",
        hostName = hostName,
        isOffline = false,
        scope = scope,
        onStateForPlayer = { pid, view ->
            if (pid == room.hostPlayerId) {
                _viewState.value = view
            } else {
                server?.sendToClient(pid, ServerMessage.StateUpdate(view))
            }
        },
        onTimerTick = { pid, sec ->
            _timerTick.value = pid to sec
            server?.broadcastToClients(ServerMessage.TimerTick(pid, sec))
        },
        onEmoji = { event ->
            _emojis.emit(event)
            server?.broadcastToClients(ServerMessage.EmojiBroadcast(event))
        },
        onErrorForPlayer = { pid, msg ->
            if (pid == room.hostPlayerId) {
                _errors.emit(msg)
            } else {
                server?.sendToClient(pid, ServerMessage.ErrorMessage(msg))
            }
        }
    )

    init {
        scope.launch {
            runCatching {
                val srv = LanEmbeddedServer(port, room)
                srv.start()
                server = srv
                val ip = discoveryManager.getLocalIpAddress()
                _connectionState.value = SessionConnectionState.Connected(
                    roomCode = "LAN",
                    hostAddress = "$ip:$port"
                )
                discoveryManager.startAdvertising {
                    LanRoomAnnouncement(
                        roomName = "Стол: $hostName",
                        hostName = hostName,
                        hostIp = discoveryManager.getLocalIpAddress(),
                        port = port,
                        playerCount = room.currentPlayerCount,
                        maxPlayers = room.currentSettings.maxPlayers,
                        deckSize = room.currentSettings.deckSize,
                        inProgress = room.isInProgress
                    )
                }
            }.onFailure { ex ->
                _connectionState.value = SessionConnectionState.Error(
                    ex.localizedMessage ?: "Не удалось запустить локальный сервер"
                )
            }
        }
    }

    override suspend fun updateSettings(deckSize: DeckSize, kingOfSpadesEnabled: Boolean) {
        room.handleAction(room.hostPlayerId, ClientMessage.UpdateSettings(deckSize, kingOfSpadesEnabled))
    }

    override suspend fun addBot() {
        room.handleAction(room.hostPlayerId, ClientMessage.AddBot)
    }

    override suspend fun removePlayer(playerId: String) {
        room.handleAction(room.hostPlayerId, ClientMessage.RemovePlayer(playerId))
    }

    override suspend fun startMatch() {
        room.handleAction(room.hostPlayerId, ClientMessage.StartMatch)
    }

    override suspend fun nextRound() {
        room.handleAction(room.hostPlayerId, ClientMessage.NextRound)
    }

    override suspend fun playCards(cardIds: List<String>) {
        room.handleAction(room.hostPlayerId, ClientMessage.PlayCards(cardIds))
    }

    override suspend fun drawCard() {
        room.handleAction(room.hostPlayerId, ClientMessage.DrawCard)
    }

    override suspend fun acceptPenalty() {
        room.handleAction(room.hostPlayerId, ClientMessage.AcceptPenalty)
    }

    override suspend fun passTurn() {
        room.handleAction(room.hostPlayerId, ClientMessage.PassTurn)
    }

    override suspend fun chooseSuit(suit: Suit) {
        room.handleAction(room.hostPlayerId, ClientMessage.ChooseSuit(suit))
    }

    override suspend fun sendEmoji(emoji: String) {
        room.handleAction(room.hostPlayerId, ClientMessage.SendEmoji(emoji))
    }

    override suspend fun leaveAndClose() {
        discoveryManager.stopAdvertising()
        server?.stop()
        server = null
        room.close()
        scope.cancel()
        _connectionState.value = SessionConnectionState.Disconnected
    }
}
