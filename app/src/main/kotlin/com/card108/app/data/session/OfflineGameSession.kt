package com.card108.app.data.session

import com.card108.app.domain.repository.GameSessionRepository
import com.card108.app.domain.repository.SessionConnectionState
import com.card108.app.domain.repository.SessionMode
import com.card108.shared.model.*
import com.card108.shared.protocol.ClientMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class OfflineGameSession(
    playerName: String,
    botCount: Int,
    deckSize: DeckSize,
    kingOfSpadesEnabled: Boolean
) : GameSessionRepository {

    override val mode = SessionMode.OFFLINE
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _connectionState = MutableStateFlow<SessionConnectionState>(
        SessionConnectionState.Connected(roomCode = "OFFLINE")
    )
    override val connectionState = _connectionState.asStateFlow()

    private val _viewState = MutableStateFlow<PlayerViewState?>(null)
    override val viewState = _viewState.asStateFlow()

    private val _emojis = MutableSharedFlow<EmojiEvent>(extraBufferCapacity = 16)
    override val emojis = _emojis.asSharedFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val errors = _errors.asSharedFlow()

    private val _timerTick = MutableStateFlow<Pair<String?, Int>?>(null)
    override val timerTick = _timerTick.asStateFlow()

    private val room = LocalAuthorityRoom(
        roomCode = "OFFLINE",
        hostName = playerName,
        isOffline = true,
        scope = scope,
        onStateForPlayer = { pid, view ->
            if (pid == view.selfPlayerId) _viewState.value = view
        },
        onTimerTick = { pid, sec -> _timerTick.value = pid to sec },
        onEmoji = { _emojis.emit(it) },
        onErrorForPlayer = { _, msg -> _errors.emit(msg) }
    )

    init {
        scope.launch {
            room.setupOfflineAndStart(botCount, deckSize, kingOfSpadesEnabled)
        }
    }

    override suspend fun updateSettings(deckSize: DeckSize, kingOfSpadesEnabled: Boolean) {
        room.handleAction(room.hostPlayerId, ClientMessage.UpdateSettings(deckSize, kingOfSpadesEnabled))
    }

    override suspend fun addBot() = Unit
    override suspend fun removePlayer(playerId: String) = Unit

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
        room.close()
        scope.cancel()
        _connectionState.value = SessionConnectionState.Disconnected
    }
}
