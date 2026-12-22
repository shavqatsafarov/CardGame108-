package com.card108.app.domain.repository

import com.card108.shared.model.DeckSize
import com.card108.shared.model.EmojiEvent
import com.card108.shared.model.PlayerViewState
import com.card108.shared.model.Suit
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

enum class SessionMode {
    OFFLINE,
    LAN_HOST,
    LAN_CLIENT,
    ONLINE
}

sealed class SessionConnectionState {
    data object Disconnected : SessionConnectionState()
    data object Connecting : SessionConnectionState()
    data class Connected(val roomCode: String, val hostAddress: String? = null) : SessionConnectionState()
    data class Reconnecting(val attempt: Int) : SessionConnectionState()
    data class Error(val message: String) : SessionConnectionState()
}

interface GameSessionRepository {
    val mode: SessionMode
    val connectionState: StateFlow<SessionConnectionState>
    val viewState: StateFlow<PlayerViewState?>
    val emojis: SharedFlow<EmojiEvent>
    val errors: SharedFlow<String>
    val timerTick: StateFlow<Pair<String?, Int>?>

    suspend fun updateSettings(deckSize: DeckSize, kingOfSpadesEnabled: Boolean)
    suspend fun addBot()
    suspend fun removePlayer(playerId: String)
    suspend fun startMatch()
    suspend fun nextRound()
    suspend fun playCards(cardIds: List<String>)
    suspend fun drawCard()
    suspend fun acceptPenalty()
    suspend fun passTurn()
    suspend fun chooseSuit(suit: Suit)
    suspend fun sendEmoji(emoji: String)
    suspend fun leaveAndClose()
}
