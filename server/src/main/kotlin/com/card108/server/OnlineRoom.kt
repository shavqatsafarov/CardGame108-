package com.card108.server

import com.card108.shared.engine.AiDecision
import com.card108.shared.engine.AiPlayer
import com.card108.shared.engine.GameEngine
import com.card108.shared.engine.MoveResult
import com.card108.shared.model.*
import com.card108.shared.protocol.ClientMessage
import com.card108.shared.protocol.GameJson
import com.card108.shared.protocol.ServerMessage
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class OnlineRoom(
    val roomCode: String,
    private val scope: CoroutineScope,
    private val onEmpty: (String) -> Unit
) {
    private val mutex = Mutex()
    private val sessions = ConcurrentHashMap<String, WebSocketSession>() // playerId -> ws
    private val tokenToPlayerId = ConcurrentHashMap<String, String>()
    private val botNames = listOf("Бот Алекс", "Бот Анна", "Бот Макс", "Бот Лиза")

    private var state = GameState(roomCode = roomCode)
    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var tossJob: Job? = null
    private var botCounter = 0

    suspend fun joinOrReconnect(
        playerName: String,
        sessionToken: String,
        ws: WebSocketSession
    ): Result<Triple<String, String, String>> = mutex.withLock {
        val existingPlayerId = tokenToPlayerId[sessionToken]
        if (existingPlayerId != null) {
            val idx = state.players.indexOfFirst { it.id == existingPlayerId }
            if (idx >= 0) {
                val updated = state.players.toMutableList()
                updated[idx] = updated[idx].copy(isConnected = true, isAiTakeover = false)
                state = state.copy(players = updated)
                sessions[existingPlayerId] = ws
                sendDirect(ws, ServerMessage.Welcome(existingPlayerId, sessionToken, roomCode))
                broadcastStateLocked()
                return Result.success(Triple(existingPlayerId, sessionToken, roomCode))
            }
        }

        if (state.phase != GamePhase.LOBBY) {
            return Result.failure(IllegalStateException("Игра в комнате $roomCode уже началась"))
        }
        if (state.players.size >= state.settings.maxPlayers) {
            return Result.failure(IllegalStateException("Комната заполнена"))
        }

        val playerId = UUID.randomUUID().toString()
        val token = sessionToken.ifBlank { UUID.randomUUID().toString() }
        val isHost = state.players.none { !it.isBot }
        val seatIndex = findNextSeatIndex()
        val cleanName = playerName.trim().take(18).ifBlank { "Игрок ${seatIndex + 1}" }

        val newPlayer = PlayerInfo(
            id = playerId,
            name = cleanName,
            seatIndex = seatIndex,
            isBot = false,
            isHost = isHost,
            isConnected = true,
            avatarColorIndex = seatIndex % 6
        )
        state = state.copy(players = state.players + newPlayer)
        tokenToPlayerId[token] = playerId
        sessions[playerId] = ws

        sendDirect(ws, ServerMessage.Welcome(playerId, token, roomCode))
        broadcastStateLocked()
        return Result.success(Triple(playerId, token, roomCode))
    }

    suspend fun handleMessage(playerId: String, message: ClientMessage) = mutex.withLock {
        when (message) {
            is ClientMessage.UpdateSettings -> {
                if (!isHost(playerId) || state.phase != GamePhase.LOBBY) return@withLock
                state = state.copy(
                    settings = state.settings.copy(
                        deckSize = message.deckSize,
                        kingOfSpadesEnabled = message.kingOfSpadesEnabled
                    )
                )
                broadcastStateLocked()
            }

            is ClientMessage.AddBot -> {
                if (!isHost(playerId) || state.phase != GamePhase.LOBBY) return@withLock
                if (state.players.size >= state.settings.maxPlayers) return@withLock
                val seatIndex = findNextSeatIndex()
                val botId = "bot_${UUID.randomUUID()}"
                val name = botNames[botCounter++ % botNames.size]
                val bot = PlayerInfo(
                    id = botId,
                    name = name,
                    seatIndex = seatIndex,
                    isBot = true,
                    isHost = false,
                    isConnected = true,
                    avatarColorIndex = (seatIndex + 2) % 6
                )
                state = state.copy(players = state.players + bot)
                broadcastStateLocked()
            }

            is ClientMessage.RemovePlayer -> {
                if (!isHost(playerId) || state.phase != GamePhase.LOBBY) return@withLock
                if (message.playerId == playerId) return@withLock
                val target = state.players.firstOrNull { it.id == message.playerId } ?: return@withLock
                state = state.copy(players = state.players.filterNot { it.id == target.id })
                sessions.remove(target.id)?.let { ws ->
                    sendDirect(ws, ServerMessage.Kicked("Хост исключил вас из комнаты"))
                }
                broadcastStateLocked()
            }

            is ClientMessage.StartMatch -> {
                if (!isHost(playerId)) return@withLock
                if (state.phase != GamePhase.LOBBY && state.phase != GamePhase.GAME_OVER) return@withLock
                if (state.players.size < 2) {
                    sendError(playerId, "Нужно минимум 2 игрока (добавьте бота)")
                    return@withLock
                }
                startMatchWithTossLocked()
            }

            is ClientMessage.NextRound -> {
                if (!isHost(playerId) || state.phase != GamePhase.ROUND_OVER) return@withLock
                val starter = state.nextRoundStarterId ?: state.players.first { !it.isEliminated }.id
                state = GameEngine.startRound(state, starter)
                broadcastStateLocked()
                scheduleTurnLoopLocked()
            }

            is ClientMessage.PlayCards -> {
                when (val res = GameEngine.playCards(state, playerId, message.cardIds)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastStateLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> sendError(playerId, res.reason)
                }
            }

            is ClientMessage.DrawCard -> {
                when (val res = GameEngine.drawCard(state, playerId)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastStateLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> sendError(playerId, res.reason)
                }
            }

            is ClientMessage.AcceptPenalty -> {
                when (val res = GameEngine.acceptPenalty(state, playerId)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastStateLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> sendError(playerId, res.reason)
                }
            }

            is ClientMessage.PassTurn -> {
                when (val res = GameEngine.passTurn(state, playerId)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastStateLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> sendError(playerId, res.reason)
                }
            }

            is ClientMessage.ChooseSuit -> {
                when (val res = GameEngine.chooseSuit(state, playerId, message.suit)) {
                    is MoveResult.Success -> {
                        state = res.state
                        broadcastStateLocked()
                        scheduleTurnLoopLocked()
                    }
                    is MoveResult.Invalid -> sendError(playerId, res.reason)
                }
            }

            is ClientMessage.SendEmoji -> {
                val player = state.players.firstOrNull { it.id == playerId } ?: return@withLock
                val event = EmojiEvent(
                    id = UUID.randomUUID().toString(),
                    playerId = playerId,
                    playerName = player.name,
                    emoji = message.emoji.take(4),
                    timestampMs = System.currentTimeMillis()
                )
                broadcastMessageLocked(ServerMessage.EmojiBroadcast(event))
            }

            is ClientMessage.Ping -> {
                sessions[playerId]?.let { sendDirect(it, ServerMessage.Pong(message.timestampMs)) }
            }

            is ClientMessage.LeaveRoom -> {
                handleLeaveLocked(playerId)
            }

            is ClientMessage.Hello -> Unit
        }
    }

    suspend fun onDisconnected(playerId: String) = mutex.withLock {
        sessions.remove(playerId)
        val idx = state.players.indexOfFirst { it.id == playerId }
        if (idx >= 0) {
            if (state.phase == GamePhase.LOBBY) {
                val wasHost = state.players[idx].isHost
                var remaining = state.players.filterNot { it.id == playerId }
                if (wasHost && remaining.any { !it.isBot }) {
                    val newHostId = remaining.first { !it.isBot }.id
                    remaining = remaining.map { it.copy(isHost = it.id == newHostId) }
                }
                state = state.copy(players = remaining)
                broadcastStateLocked()
            } else {
                // Keep player in match with AI takeover so they can reconnect!
                val updated = state.players.toMutableList()
                updated[idx] = updated[idx].copy(isConnected = false, isAiTakeover = true)
                state = state.copy(players = updated)
                broadcastStateLocked()
                scheduleTurnLoopLocked()
            }
        }
        cleanupIfEmptyLocked()
    }

    private suspend fun handleLeaveLocked(playerId: String) {
        sessions.remove(playerId)
        if (state.phase == GamePhase.LOBBY) {
            val idx = state.players.indexOfFirst { it.id == playerId }
            if (idx >= 0) {
                val wasHost = state.players[idx].isHost
                var remaining = state.players.filterNot { it.id == playerId }
                if (wasHost && remaining.any { !it.isBot }) {
                    val newHostId = remaining.first { !it.isBot }.id
                    remaining = remaining.map { it.copy(isHost = it.id == newHostId) }
                }
                state = state.copy(players = remaining)
                tokenToPlayerId.entries.removeIf { it.value == playerId }
                broadcastStateLocked()
            }
        } else {
            val idx = state.players.indexOfFirst { it.id == playerId }
            if (idx >= 0) {
                val updated = state.players.toMutableList()
                updated[idx] = updated[idx].copy(isConnected = false, isAiTakeover = true)
                state = state.copy(players = updated)
                broadcastStateLocked()
                scheduleTurnLoopLocked()
            }
        }
        cleanupIfEmptyLocked()
    }

    private fun cleanupIfEmptyLocked() {
        val anyHumanConnected = state.players.any { !it.isBot && it.isConnected }
        if (!anyHumanConnected) {
            timerJob?.cancel()
            botJob?.cancel()
            tossJob?.cancel()
            onEmpty(roomCode)
        }
    }

    fun startMatchFromMatchmaking() {
        scope.launch {
            mutex.withLock {
                if (state.phase == GamePhase.LOBBY && state.players.size >= 2) {
                    startMatchWithTossLocked()
                }
            }
        }
    }

    fun isInLobbyWithSpace(): Boolean =
        state.phase == GamePhase.LOBBY && state.players.size < state.settings.maxPlayers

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
        broadcastStateLocked()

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
                    broadcastStateLocked()
                }
            }
            delay(2000L)
            mutex.withLock {
                if (state.phase != GamePhase.TOSS_FOR_FIRST) return@launch
                state = GameEngine.startRound(state, winnerId)
                broadcastStateLocked()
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

        // Start 30-second countdown timer for human player
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                mutex.withLock {
                    if (state.phase != GamePhase.PLAYING || state.currentTurnPlayerId != currentId) return@launch
                    val nextSec = (state.turnSecondsLeft - 1).coerceAtLeast(0)
                    state = state.copy(turnSecondsLeft = nextSec)
                    broadcastMessageLocked(ServerMessage.TimerTick(currentId, nextSec))
                    if (nextSec == 0) {
                        executeAiStepLocked(currentId, isTimeout = true)
                        return@launch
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
                val pName = state.players.firstOrNull { it.id == playerId }?.name ?: "Игрок"
                val c = nextState.actionCounter + 1
                nextState = nextState.copy(
                    actionCounter = c,
                    lastAction = LastActionEvent(
                        id = c,
                        actorId = playerId,
                        actorName = pName,
                        type = ActionEventType.TIMEOUT_AI,
                        message = "Время вышло — ИИ сделал ход за $pName"
                    )
                )
            }
            state = nextState
            broadcastStateLocked()
            scheduleTurnLoopLocked()
        }
    }

    private fun isHost(playerId: String): Boolean =
        state.players.firstOrNull { it.id == playerId }?.isHost == true

    private fun findNextSeatIndex(): Int {
        val used = state.players.map { it.seatIndex }.toSet()
        for (i in 0 until state.settings.maxPlayers) {
            if (i !in used) return i
        }
        return state.players.size
    }

    private suspend fun broadcastStateLocked() {
        for ((playerId, ws) in sessions) {
            val view = GameEngine.createPlayerView(state, playerId)
            sendDirect(ws, ServerMessage.StateUpdate(view))
        }
    }

    private suspend fun broadcastMessageLocked(message: ServerMessage) {
        val text = GameJson.encodeToString<ServerMessage>(message)
        for (ws in sessions.values) {
            runCatching { ws.send(Frame.Text(text)) }
        }
    }

    private suspend fun sendError(playerId: String, message: String) {
        sessions[playerId]?.let { sendDirect(it, ServerMessage.ErrorMessage(message)) }
    }

    private suspend fun sendDirect(ws: WebSocketSession, message: ServerMessage) {
        val text = GameJson.encodeToString<ServerMessage>(message)
        runCatching { ws.send(Frame.Text(text)) }
    }

    fun getPlayerCount(): Int = state.players.size
}
