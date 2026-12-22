package com.card108.app.data.session

import com.card108.shared.engine.AiDecision
import com.card108.shared.engine.AiPlayer
import com.card108.shared.engine.GameEngine
import com.card108.shared.engine.MoveResult
import com.card108.shared.model.*
import com.card108.shared.protocol.ClientMessage
import com.card108.shared.protocol.ServerMessage
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Authoritative in-app game host room used by BOTH Offline mode and LAN Host mode.
 * Validates every move on the host and delivers sanitized PlayerViewState per player.
 */
class LocalAuthorityRoom(
    val roomCode: String,
    private val hostName: String,
    private val isOffline: Boolean,
    private val scope: CoroutineScope,
    private val onStateForPlayer: suspend (playerId: String, view: PlayerViewState) -> Unit,
    private val onTimerTick: suspend (currentTurnPlayerId: String?, secondsLeft: Int) -> Unit,
    private val onEmoji: suspend (EmojiEvent) -> Unit,
    private val onErrorForPlayer: suspend (playerId: String, message: String) -> Unit
) {
    private val mutex = Mutex()
    private val tokenToPlayerId = ConcurrentHashMap<String, String>()
    private val botNames = listOf("Бот Алекс", "Бот Анна", "Бот Макс", "Бот Лиза")

    val hostPlayerId: String = "host_${UUID.randomUUID()}"

    @Volatile
    var currentSettings: GameSettings = GameSettings()
        private set

    @Volatile
    var currentPlayerCount: Int = 1
        private set

    @Volatile
    var isInProgress: Boolean = false
        private set

    private var state = GameState(
        roomCode = roomCode,
        players = listOf(
            PlayerInfo(
                id = hostPlayerId,
                name = hostName.trim().take(18).ifBlank { "Хост" },
                seatIndex = 0,
                isBot = false,
                isHost = true,
                isConnected = true,
                avatarColorIndex = 0
            )
        )
    )

    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var tossJob: Job? = null
    private var botCounter = 0

    init {
        scope.launch {
            mutex.withLock { broadcastViewsLocked() }
        }
    }

    suspend fun joinOrReconnectClient(playerName: String, sessionToken: String): Result<String> = mutex.withLock {
        val existingId = tokenToPlayerId[sessionToken]
        if (existingId != null) {
            val idx = state.players.indexOfFirst { it.id == existingId }
            if (idx >= 0) {
                val updated = state.players.toMutableList()
                updated[idx] = updated[idx].copy(isConnected = true, isAiTakeover = false)
                state = state.copy(players = updated)
                broadcastViewsLocked()
                return Result.success(existingId)
            }
        }
        if (state.phase != GamePhase.LOBBY) {
            return Result.failure(IllegalStateException("Игра уже началась"))
        }
        if (state.players.size >= state.settings.maxPlayers) {
            return Result.failure(IllegalStateException("Комната заполнена"))
        }

        val pid = "cli_${UUID.randomUUID()}"
        val seat = findNextSeatIndex()
        val p = PlayerInfo(
            id = pid,
            name = playerName.trim().take(18).ifBlank { "Игрок ${seat + 1}" },
            seatIndex = seat,
            isBot = false,
            isHost = false,
            isConnected = true,
            avatarColorIndex = seat % 6
        )
        state = state.copy(players = state.players + p)
        tokenToPlayerId[sessionToken] = pid
        syncVolatileMeta()
        broadcastViewsLocked()
        return Result.success(pid)
    }

    suspend fun onClientDisconnected(playerId: String) = mutex.withLock {
        val idx = state.players.indexOfFirst { it.id == playerId }
        if (idx < 0) return@withLock
        if (state.phase == GamePhase.LOBBY) {
            state = state.copy(players = state.players.filterNot { it.id == playerId })
            tokenToPlayerId.entries.removeIf { it.value == playerId }
        } else {
            val updated = state.players.toMutableList()
            updated[idx] = updated[idx].copy(isConnected = false, isAiTakeover = true)
            state = state.copy(players = updated)
            scheduleTurnLoopLocked()
        }
        syncVolatileMeta()
        broadcastViewsLocked()
    }

    suspend fun setupOfflineAndStart(botCount: Int, deckSize: DeckSize, kingOfSpadesEnabled: Boolean) = mutex.withLock {
        val players = mutableListOf(state.players.first { it.id == hostPlayerId })
        val count = botCount.coerceIn(1, 3)
        repeat(count) { i ->
            players.add(
                PlayerInfo(
                    id = "bot_${UUID.randomUUID()}",
                    name = botNames[i % botNames.size],
                    seatIndex = i + 1,
                    isBot = true,
                    isHost = false,
                    isConnected = true,
                    avatarColorIndex = (i + 2) % 6
                )
            )
        }
        state = state.copy(
            settings = state.settings.copy(
                deckSize = deckSize,
                kingOfSpadesEnabled = kingOfSpadesEnabled
            ),
            players = players
        )
        syncVolatileMeta()
        startMatchWithTossLocked()
    }

    suspend fun handleAction(playerId: String, message: ClientMessage) = mutex.withLock {
        when (message) {
            is ClientMessage.UpdateSettings -> {
                if (playerId != hostPlayerId || state.phase != GamePhase.LOBBY) return@withLock
                state = state.copy(
                    settings = state.settings.copy(
                        deckSize = message.deckSize,
                        kingOfSpadesEnabled = message.kingOfSpadesEnabled
                    )
                )
                syncVolatileMeta()
                broadcastViewsLocked()
            }

            is ClientMessage.AddBot -> {
                if (playerId != hostPlayerId || state.phase != GamePhase.LOBBY) return@withLock
                if (state.players.size >= state.settings.maxPlayers) return@withLock
                val seat = findNextSeatIndex()
                val bot = PlayerInfo(
                    id = "bot_${UUID.randomUUID()}",
                    name = botNames[botCounter++ % botNames.size],
                    seatIndex = seat,
                    isBot = true,
                    isHost = false,
                    isConnected = true,
                    avatarColorIndex = (seat + 2) % 6
                )
                state = state.copy(players = state.players + bot)
                syncVolatileMeta()
                broadcastViewsLocked()
            }

            is ClientMessage.RemovePlayer -> {
                if (playerId != hostPlayerId || state.phase != GamePhase.LOBBY) return@withLock
                if (message.playerId == hostPlayerId) return@withLock
                state = state.copy(players = state.players.filterNot { it.id == message.playerId })
                syncVolatileMeta()
                broadcastViewsLocked()
            }

            is ClientMessage.StartMatch -> {
                if (playerId != hostPlayerId) return@withLock
                if (state.phase != GamePhase.LOBBY && state.phase != GamePhase.GAME_OVER) return@withLock
                if (state.players.size < 2) {
                    onErrorForPlayer(playerId, "Нужно минимум 2 игрока (добавьте бота)")
                    return@withLock
                }
                startMatchWithTossLocked()
            }

            is ClientMessage.NextRound -> {
                if (playerId != hostPlayerId || state.phase != GamePhase.ROUND_OVER) return@withLock
                val starter = state.nextRoundStarterId ?: state.players.first { !it.isEliminated }.id
                state = GameEngine.startRound(state, starter)
                broadcastViewsLocked()
                scheduleTurnLoopLocked()
            }

            is ClientMessage.PlayCards -> {
                when (val res = GameEngine.playCards(state, playerId, message.cardIds)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastViewsLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> onErrorForPlayer(playerId, res.reason)
                }
            }

            is ClientMessage.DrawCard -> {
                when (val res = GameEngine.drawCard(state, playerId)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastViewsLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> onErrorForPlayer(playerId, res.reason)
                }
            }

            is ClientMessage.AcceptPenalty -> {
                when (val res = GameEngine.acceptPenalty(state, playerId)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastViewsLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> onErrorForPlayer(playerId, res.reason)
                }
            }

            is ClientMessage.PassTurn -> {
                when (val res = GameEngine.passTurn(state, playerId)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastViewsLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> onErrorForPlayer(playerId, res.reason)
                }
            }

            is ClientMessage.ChooseSuit -> {
                when (val res = GameEngine.chooseSuit(state, playerId, message.suit)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastViewsLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> onErrorForPlayer(playerId, res.reason)
                }
            }

            is ClientMessage.SendEmoji -> {
                val p = state.players.firstOrNull { it.id == playerId } ?: return@withLock
                onEmoji(
                    EmojiEvent(
                        id = UUID.randomUUID().toString(),
                        playerId = playerId,
                        playerName = p.name,
                        emoji = message.emoji.take(4),
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }

            else -> Unit
        }
    }

    fun getServerSnapshotMessage(playerId: String): ServerMessage.StateUpdate {
        return ServerMessage.StateUpdate(GameEngine.createPlayerView(state, playerId))
    }

    private suspend fun startMatchWithTossLocked() {
        timerJob?.cancel()
        botJob?.cancel()
        tossJob?.cancel()

        val resetPlayers = state.players.map { it.copy(totalScore = 0, isEliminated = false) }
        val (fullSteps, winnerId) = GameEngine.generateTossSequence(resetPlayers, state.settings.deckSize)

        state = state.copy(
            phase = GamePhase.TOSS_FOR_FIRST,
            players = resetPlayers,
            roundNumber = 0,
            tossSteps = emptyList(),
            tossWinnerId = null,
            roundResult = null,
            matchWinnerId = null
        )
        syncVolatileMeta()
        broadcastViewsLocked()

        tossJob = scope.launch {
            val revealed = mutableListOf<TossStep>()
            for (step in fullSteps) {
                delay(550L)
                mutex.withLock {
                    if (state.phase != GamePhase.TOSS_FOR_FIRST) return@launch
                    revealed.add(step)
                    state = state.copy(
                        tossSteps = revealed.toList(),
                        tossWinnerId = if (step.isWinnerAce) winnerId else null
                    )
                    broadcastViewsLocked()
                }
            }
            delay(2000L)
            mutex.withLock {
                if (state.phase != GamePhase.TOSS_FOR_FIRST) return@launch
                state = GameEngine.startRound(state, winnerId)
                broadcastViewsLocked()
                scheduleTurnLoopLocked()
            }
        }
    }

    private fun scheduleTurnLoopLocked() {
        timerJob?.cancel()
        botJob?.cancel()

        if (state.phase != GamePhase.PLAYING) return
        val currentId = state.currentTurnPlayerId ?: return
        val currentPlayer = state.players.firstOrNull { it.id == currentId } ?: return

        if (currentPlayer.isBot || currentPlayer.isAiTakeover || !currentPlayer.isConnected) {
            botJob = scope.launch {
                delay(if (currentPlayer.isBot) 850L else 1200L)
                mutex.withLock {
                    if (state.phase != GamePhase.PLAYING || state.currentTurnPlayerId != currentId) return@launch
                    executeAiStepLocked(currentId)
                }
            }
            return
        }

        // Turn timer (30s) for multiplayer; in offline mode timer is visual/gentle or still works!
        if (!isOffline) {
            timerJob = scope.launch {
                while (isActive) {
                    delay(1000L)
                    mutex.withLock {
                        if (state.phase != GamePhase.PLAYING || state.currentTurnPlayerId != currentId) return@launch
                        val nextSec = (state.turnSecondsLeft - 1).coerceAtLeast(0)
                        state = state.copy(turnSecondsLeft = nextSec)
                        onTimerTick(currentId, nextSec)
                        if (nextSec == 0) {
                            executeAiStepLocked(currentId, isTimeout = true)
                            return@launch
                        }
                    }
                }
            }
        }
    }

    private suspend fun executeAiStepLocked(playerId: String, isTimeout: Boolean = false) {
        val decision = AiPlayer.decide(state, playerId)
        val result = when (decision) {
            is AiDecision.Play -> GameEngine.playCards(state, playerId, decision.cardIds)
            is AiDecision.ChooseSuit -> GameEngine.chooseSuit(state, playerId, decision.suit)
            is AiDecision.Draw -> GameEngine.drawCard(state, playerId)
            is AiDecision.AcceptPenalty -> GameEngine.acceptPenalty(state, playerId)
            is AiDecision.Pass -> GameEngine.passTurn(state, playerId)
        }
        if (result is MoveResult.Success) {
            var nextState = result.state
            if (isTimeout) {
                val name = state.players.firstOrNull { it.id == playerId }?.name ?: "Игрок"
                val c = nextState.actionCounter + 1
                nextState = nextState.copy(
                    actionCounter = c,
                    lastAction = LastActionEvent(
                        id = c,
                        actorId = playerId,
                        actorName = name,
                        type = ActionEventType.TIMEOUT_AI,
                        message = "Время вышло — ИИ сходил за $name"
                    )
                )
            }
            state = nextState
            broadcastViewsLocked()
            scheduleTurnLoopLocked()
        }
    }

    private fun findNextSeatIndex(): Int {
        val used = state.players.map { it.seatIndex }.toSet()
        for (i in 0 until state.settings.maxPlayers) {
            if (i !in used) return i
        }
        return state.players.size
    }

    private fun syncVolatileMeta() {
        currentSettings = state.settings
        currentPlayerCount = state.players.size
        isInProgress = state.phase != GamePhase.LOBBY
    }

    private suspend fun broadcastViewsLocked() {
        for (p in state.players) {
            if (!p.isBot) {
                val view = GameEngine.createPlayerView(state, p.id)
                onStateForPlayer(p.id, view)
            }
        }
    }

    fun close() {
        timerJob?.cancel()
        botJob?.cancel()
        tossJob?.cancel()
    }
}
