package com.card108.shared.model

import kotlinx.serialization.Serializable

@Serializable
enum class Suit(val symbol: String, val displayNameRu: String, val isRed: Boolean) {
    SPADES("♠", "Пики", false),
    CLUBS("♣", "Трефы", false),
    DIAMONDS("♦", "Бубны", true),
    HEARTS("♥", "Черви", true),
    JOKER("★", "Джокер", true)
}

@Serializable
enum class Rank(val label: String, val basePoints: Int, val sortOrder: Int) {
    TWO("2", 2, 2),
    THREE("3", 3, 3),
    FOUR("4", 4, 4),
    FIVE("5", 5, 5),
    SIX("6", 6, 6),
    SEVEN("7", 7, 7),
    EIGHT("8", 8, 8),
    NINE("9", 9, 9),
    TEN("10", 10, 10),
    JACK("J", 2, 11),
    QUEEN("Q", 30, 12),
    KING("K", 4, 13),
    ACE("A", 11, 14),
    JOKER("★", 15, 15);

    val labelRu: String
        get() = when (this) {
            JACK -> "В"
            QUEEN -> "Д"
            KING -> "К"
            ACE -> "Т"
            JOKER -> "★"
            else -> label
        }
}

@Serializable
data class Card(
    val id: String,
    val suit: Suit,
    val rank: Rank
) {
    val isKingOfSpades: Boolean
        get() = rank == Rank.KING && suit == Suit.SPADES

    val isQueen: Boolean
        get() = rank == Rank.QUEEN

    val isJoker: Boolean
        get() = rank == Rank.JOKER

    val displayText: String
        get() = if (isJoker) "JOKER" else "${rank.labelRu}${suit.symbol}"
}

@Serializable
enum class DeckSize(val count: Int, val labelRu: String) {
    DECK_36(36, "36 карт"),
    DECK_54(54, "54 карты")
}

@Serializable
data class GameSettings(
    val deckSize: DeckSize = DeckSize.DECK_36,
    val kingOfSpadesEnabled: Boolean = true,
    val maxPlayers: Int = 4,
    val turnTimeoutSeconds: Int = 30
)

@Serializable
enum class GamePhase {
    LOBBY,
    TOSS_FOR_FIRST,
    PLAYING,
    ROUND_OVER,
    GAME_OVER
}

@Serializable
enum class PenaltyType {
    NONE,
    SIX,
    SEVEN,
    ACE,
    KING_SPADES
}

@Serializable
data class PlayerInfo(
    val id: String,
    val name: String,
    val seatIndex: Int,
    val isBot: Boolean = false,
    val isHost: Boolean = false,
    val isConnected: Boolean = true,
    val isAiTakeover: Boolean = false,
    val totalScore: Int = 0,
    val isEliminated: Boolean = false,
    val avatarColorIndex: Int = 0
)

@Serializable
data class PublicPlayerState(
    val info: PlayerInfo,
    val cardCount: Int,
    val isCurrentTurn: Boolean,
    val hasPlayableHighlight: Boolean = false
)

@Serializable
data class TossStep(
    val stepIndex: Int,
    val playerId: String,
    val playerName: String,
    val card: Card,
    val isWinnerAce: Boolean
)

@Serializable
data class PlayerRoundScore(
    val playerId: String,
    val playerName: String,
    val cardsLeft: List<Card>,
    val penaltyCardsDrawnAtEnd: Int = 0,
    val previousTotal: Int,
    val roundDelta: Int,
    val rawNewTotal: Int,
    val finalTotal: Int,
    val halvedBy108: Boolean = false,
    val finishedWithQueen: Boolean = false,
    val eliminatedNow: Boolean = false,
    val isAlreadyEliminated: Boolean = false,
    val isRoundWinner: Boolean = false
)

@Serializable
data class RoundResult(
    val roundNumber: Int,
    val winnerId: String,
    val winnerName: String,
    val scores: List<PlayerRoundScore>,
    val endingPenaltyCards: Int = 0,
    val endingPenaltyTargetName: String? = null,
    val endingPenaltyType: PenaltyType = PenaltyType.NONE
)

@Serializable
data class EmojiEvent(
    val id: String,
    val playerId: String,
    val playerName: String,
    val emoji: String,
    val timestampMs: Long
)

@Serializable
data class LastActionEvent(
    val id: Long,
    val actorId: String,
    val actorName: String,
    val type: ActionEventType,
    val cards: List<Card> = emptyList(),
    val drawCount: Int = 0,
    val orderedSuit: Suit? = null,
    val message: String = ""
)

@Serializable
enum class ActionEventType {
    PLAY_CARDS,
    DRAW_CARD,
    DRAW_PENALTY,
    SKIP_TURN,
    PASS_TURN,
    CHOOSE_SUIT,
    RESHUFFLE_DECK,
    ROUND_START,
    TIMEOUT_AI
}

/**
 * Full authoritative state kept ONLY on the Host/Server.
 */
data class GameState(
    val roomCode: String = "",
    val phase: GamePhase = GamePhase.LOBBY,
    val settings: GameSettings = GameSettings(),
    val players: List<PlayerInfo> = emptyList(),
    val hands: Map<String, List<Card>> = emptyMap(),
    val drawPile: List<Card> = emptyList(),
    val discardPile: List<Card> = emptyList(),
    val roundNumber: Int = 0,
    val currentTurnPlayerId: String? = null,
    val nextRoundStarterId: String? = null,
    val isFirstMoveOfRound: Boolean = true,
    val orderedSuit: Suit? = null,
    val awaitingSuitChoice: Boolean = false,
    val penaltyType: PenaltyType = PenaltyType.NONE,
    val pendingDraw: Int = 0,
    val hasDrawnThisTurn: Boolean = false,
    val drawnCardId: String? = null,
    val turnSecondsLeft: Int = 30,
    val tossSteps: List<TossStep> = emptyList(),
    val tossWinnerId: String? = null,
    val roundResult: RoundResult? = null,
    val matchWinnerId: String? = null,
    val lastAction: LastActionEvent? = null,
    val actionCounter: Long = 0L
)

/**
 * Sanitized state sent to each individual client (only their own hand is exposed!).
 */
@Serializable
data class PlayerViewState(
    val roomCode: String,
    val phase: GamePhase,
    val settings: GameSettings,
    val selfPlayerId: String,
    val players: List<PublicPlayerState>,
    val selfHand: List<Card>,
    val topDiscard: Card?,
    val discardCount: Int,
    val drawPileCount: Int,
    val roundNumber: Int,
    val currentTurnPlayerId: String?,
    val nextRoundStarterId: String?,
    val isFirstMoveOfRound: Boolean,
    val orderedSuit: Suit?,
    val awaitingSuitChoice: Boolean,
    val penaltyType: PenaltyType,
    val pendingDraw: Int,
    val hasDrawnThisTurn: Boolean,
    val drawnCardId: String?,
    val turnSecondsLeft: Int,
    val playableCardIds: Set<String>,
    val canDraw: Boolean,
    val canPass: Boolean,
    val canAcceptPenalty: Boolean,
    val tossSteps: List<TossStep>,
    val tossWinnerId: String?,
    val roundResult: RoundResult?,
    val matchWinnerId: String?,
    val lastAction: LastActionEvent?
)
