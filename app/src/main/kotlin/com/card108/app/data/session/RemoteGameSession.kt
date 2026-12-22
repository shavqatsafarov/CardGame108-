package com.card108.app.data.session

import com.card108.app.data.network.ClientWsStatus
import com.card108.app.data.network.WebSocketGameClient
import com.card108.app.domain.repository.GameSessionRepository
import com.card108.app.domain.repository.SessionConnectionState
import com.card108.app.domain.repository.SessionMode
import com.card108.shared.model.*
import com.card108.shared.protocol.ClientMessage
import com.card108.shared.protocol.JoinMode
import com.card108.shared.protocol.ServerMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * Used for BOTH LAN Client and Online Multiplayer modes via the unified Ktor WebSocket protocol.
 */
class RemoteGameSession(
    override val mode: SessionMode,
    private val serverUrl: String,
    playerName: String,
    sessionToken: String,
    joinMode: JoinMode,
    roomCode: String? = null
) : GameSessionRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = WebSocketGameClient(
        serverUrl = serverUrl,
        playerName = playerName,
        sessionToken = sessionToken,
        initialMode = joinMode,
        initialRoomCode = roomCode
    )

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

    private var currentRoomCode: String = roomCode.orEmpty()

    init {
        scope.launch {
            client.status.collect { st ->
                when (st) {
                    is ClientWsStatus.Connecting -> _connectionState.value = SessionConnectionState.Connecting
                    is ClientWsStatus.Connected -> {
                        if (currentRoomCode.isNotBlank()) {
                            _connectionState.value = SessionConnectionState.Connected(currentRoomCode, serverUrl)
                        }
                    }
                    is ClientWsStatus.Reconnecting -> {
                        _connectionState.value = SessionConnectionState.Reconnecting(st.attempt)
                    }
                    is ClientWsStatus.Failed -> {
                        _connectionState.value = SessionConnectionState.Error(st.message)
                        _errors.emit(st.message)
                    }
                }
            }
        }

        scope.launch {
            client.incoming.collect { msg ->
                when (msg) {
                    is ServerMessage.Welcome -> {
                        currentRoomCode = msg.roomCode
                        _connectionState.value = SessionConnectionState.Connected(msg.roomCode, serverUrl)
                    }
                    is ServerMessage.StateUpdate -> {
                        _viewState.value = msg.view
                        _timerTick.value = msg.view.currentTurnPlayerId to msg.view.turnSecondsLeft
                    }
                    is ServerMessage.TimerTick -> {
                        _timerTick.value = msg.currentTurnPlayerId to msg.secondsLeft
                    }
                    is ServerMessage.EmojiBroadcast -> _emojis.emit(msg.event)
                    is ServerMessage.ErrorMessage -> _errors.emit(msg.message)
                    is ServerMessage.Kicked -> {
                        _errors.emit(msg.reason)
                        _connectionState.value = SessionConnectionState.Error(msg.reason)
                    }
                    is ServerMessage.MatchmakingStatus -> _errors.emit(msg.message)
                    is ServerMessage.Pong -> Unit
                }
            }
        }

        client.start()
    }

    override suspend fun updateSettings(deckSize: DeckSize, kingOfSpadesEnabled: Boolean) {
        client.send(ClientMessage.UpdateSettings(deckSize, kingOfSpadesEnabled))
    }

    override suspend fun addBot() = client.send(ClientMessage.AddBot)

    override suspend fun removePlayer(playerId: String) =
        client.send(ClientMessage.RemovePlayer(playerId))

    override suspend fun startMatch() = client.send(ClientMessage.StartMatch)

    override suspend fun nextRound() = client.send(ClientMessage.NextRound)

    override suspend fun playCards(cardIds: List<String>) =
        client.send(ClientMessage.PlayCards(cardIds))

    override suspend fun drawCard() = client.send(ClientMessage.DrawCard)

    override suspend fun acceptPenalty() = client.send(ClientMessage.AcceptPenalty)

    override suspend fun passTurn() = client.send(ClientMessage.PassTurn)

    override suspend fun chooseSuit(suit: Suit) = client.send(ClientMessage.ChooseSuit(suit))

    override suspend fun sendEmoji(emoji: String) = client.send(ClientMessage.SendEmoji(emoji))

    override suspend fun leaveAndClose() {
        client.close()
        scope.cancel()
        _connectionState.value = SessionConnectionState.Disconnected
    }
}
