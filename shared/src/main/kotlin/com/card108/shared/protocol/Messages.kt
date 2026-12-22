package com.card108.shared.protocol

import com.card108.shared.model.DeckSize
import com.card108.shared.model.EmojiEvent
import com.card108.shared.model.GameSettings
import com.card108.shared.model.PlayerViewState
import com.card108.shared.model.Suit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val GameJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
}

@Serializable
sealed class ClientMessage {

    @Serializable
    @SerialName("hello")
    data class Hello(
        val playerName: String,
        val sessionToken: String,
        val mode: JoinMode = JoinMode.LAN,
        val roomCode: String? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("update_settings")
    data class UpdateSettings(
        val deckSize: DeckSize,
        val kingOfSpadesEnabled: Boolean
    ) : ClientMessage()

    @Serializable
    @SerialName("add_bot")
    data object AddBot : ClientMessage()

    @Serializable
    @SerialName("remove_player")
    data class RemovePlayer(val playerId: String) : ClientMessage()

    @Serializable
    @SerialName("start_match")
    data object StartMatch : ClientMessage()

    @Serializable
    @SerialName("next_round")
    data object NextRound : ClientMessage()

    @Serializable
    @SerialName("play_cards")
    data class PlayCards(val cardIds: List<String>) : ClientMessage()

    @Serializable
    @SerialName("draw_card")
    data object DrawCard : ClientMessage()

    @Serializable
    @SerialName("accept_penalty")
    data object AcceptPenalty : ClientMessage()

    @Serializable
    @SerialName("pass_turn")
    data object PassTurn : ClientMessage()

    @Serializable
    @SerialName("choose_suit")
    data class ChooseSuit(val suit: Suit) : ClientMessage()

    @Serializable
    @SerialName("send_emoji")
    data class SendEmoji(val emoji: String) : ClientMessage()

    @Serializable
    @SerialName("ping")
    data class Ping(val timestampMs: Long) : ClientMessage()

    @Serializable
    @SerialName("leave_room")
    data object LeaveRoom : ClientMessage()
}

@Serializable
enum class JoinMode {
    LAN,
    CREATE_ROOM,
    JOIN_ROOM,
    MATCHMAKING,
    RECONNECT
}

@Serializable
sealed class ServerMessage {

    @Serializable
    @SerialName("welcome")
    data class Welcome(
        val playerId: String,
        val sessionToken: String,
        val roomCode: String
    ) : ServerMessage()

    @Serializable
    @SerialName("state")
    data class StateUpdate(
        val view: PlayerViewState
    ) : ServerMessage()

    @Serializable
    @SerialName("timer")
    data class TimerTick(
        val currentTurnPlayerId: String?,
        val secondsLeft: Int
    ) : ServerMessage()

    @Serializable
    @SerialName("emoji")
    data class EmojiBroadcast(
        val event: EmojiEvent
    ) : ServerMessage()

    @Serializable
    @SerialName("error")
    data class ErrorMessage(
        val message: String,
        val code: String = "ERROR"
    ) : ServerMessage()

    @Serializable
    @SerialName("matchmaking_status")
    data class MatchmakingStatus(
        val waitingCount: Int,
        val message: String
    ) : ServerMessage()

    @Serializable
    @SerialName("pong")
    data class Pong(val timestampMs: Long) : ServerMessage()

    @Serializable
    @SerialName("kicked")
    data class Kicked(val reason: String) : ServerMessage()
}

@Serializable
data class LanRoomAnnouncement(
    val roomName: String,
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val deckSize: DeckSize,
    val inProgress: Boolean,
    val timestampMs: Long = 0L
)
