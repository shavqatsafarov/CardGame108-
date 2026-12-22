package com.card108.shared.engine

import com.card108.shared.model.*
import kotlin.random.Random

sealed class MoveResult {
    data class Success(val state: GameState) : MoveResult()
    data class Invalid(val reason: String) : MoveResult()
}

object GameEngine {

    const val CARDS_PER_PLAYER = 5
    const val RULE_108_LIMIT = 108

    fun createDeck(deckSize: DeckSize, random: Random = Random.Default): List<Card> {
        val suits = listOf(Suit.SPADES, Suit.CLUBS, Suit.DIAMONDS, Suit.HEARTS)
        val ranks = when (deckSize) {
            DeckSize.DECK_36 -> listOf(
                Rank.SIX, Rank.SEVEN, Rank.EIGHT, Rank.NINE, Rank.TEN,
                Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE
            )
            DeckSize.DECK_54 -> listOf(
                Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE, Rank.SIX, Rank.SEVEN,
                Rank.EIGHT, Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE
            )
        }
        val cards = mutableListOf<Card>()
        var idx = 0
        for (suit in suits) {
            for (rank in ranks) {
                cards.add(Card(id = "${suit.name}_${rank.name}_${idx++}", suit = suit, rank = rank))
            }
        }
        if (deckSize == DeckSize.DECK_54) {
            cards.add(Card(id = "JOKER_RED_${idx++}", suit = Suit.JOKER, rank = Rank.JOKER))
            cards.add(Card(id = "JOKER_BLACK_${idx++}", suit = Suit.JOKER, rank = Rank.JOKER))
        }
        return cards.shuffled(random)
    }

    /**
     * Generates the full toss-for-first sequence (dealing 1 face-up card clockwise until an Ace appears).
     */
    fun generateTossSequence(
        players: List<PlayerInfo>,
        deckSize: DeckSize,
        random: Random = Random.Default
    ): Pair<List<TossStep>, String> {
        val ordered = players.sortedBy { it.seatIndex }
        val deck = createDeck(deckSize, random).toMutableList()
        val steps = mutableListOf<TossStep>()
        var idx = 0
        while (deck.isNotEmpty()) {
            val player = ordered[idx % ordered.size]
            val card = deck.removeAt(0)
            val isAce = card.rank == Rank.ACE
            steps.add(
                TossStep(
                    stepIndex = idx,
                    playerId = player.id,
                    playerName = player.name,
                    card = card,
                    isWinnerAce = isAce
                )
            )
            if (isAce) {
                return steps to player.id
            }
            idx++
        }
        // Fallback (mathematically unreachable with standard deck)
        return steps to ordered.first().id
    }

    /**
     * Starts a brand new round: full shuffled deck, 5 cards per active player, EMPTY discard pile.
     */
    fun startRound(
        state: GameState,
        starterPlayerId: String,
        random: Random = Random.Default
    ): GameState {
        val activePlayers = state.players.filter { !it.isEliminated }.sortedBy { it.seatIndex }
        require(activePlayers.size >= 2) { "Need at least 2 active players to start a round" }

        val validStarter = activePlayers.firstOrNull { it.id == starterPlayerId }?.id
            ?: activePlayers.first().id

        val deck = createDeck(state.settings.deckSize, random).toMutableList()
        val hands = mutableMapOf<String, MutableList<Card>>()
        for (p in state.players) {
            hands[p.id] = mutableListOf()
        }
        repeat(CARDS_PER_PLAYER) {
            for (p in activePlayers) {
                if (deck.isNotEmpty()) {
                    hands[p.id]!!.add(deck.removeAt(0))
                }
            }
        }
        val sortedHands = hands.mapValues { (_, list) -> sortHand(list) }
        val newRound = state.roundNumber + 1
        val starterName = activePlayers.first { it.id == validStarter }.name
        val counter = state.actionCounter + 1

        return state.copy(
            phase = GamePhase.PLAYING,
            hands = sortedHands,
            drawPile = deck,
            discardPile = emptyList(),
            roundNumber = newRound,
            currentTurnPlayerId = validStarter,
            nextRoundStarterId = validStarter,
            isFirstMoveOfRound = true,
            orderedSuit = null,
            awaitingSuitChoice = false,
            penaltyType = PenaltyType.NONE,
            pendingDraw = 0,
            hasDrawnThisTurn = false,
            drawnCardId = null,
            turnSecondsLeft = state.settings.turnTimeoutSeconds,
            tossSteps = emptyList(),
            roundResult = null,
            actionCounter = counter,
            lastAction = LastActionEvent(
                id = counter,
                actorId = validStarter,
                actorName = starterName,
                type = ActionEventType.ROUND_START,
                message = "Раунд $newRound. Первый свободный ход: $starterName"
            )
        )
    }

    fun sortHand(hand: List<Card>): List<Card> {
        return hand.sortedWith(
            compareBy<Card> { it.rank.sortOrder }.thenBy { it.suit.ordinal }
        )
    }

    /**
     * Checks if a single card can be played given the current game state.
     * Used for card highlighting and validating single-card plays.
     */
    fun canPlaySingleCard(state: GameState, card: Card): Boolean {
        if (state.phase != GamePhase.PLAYING) return false
        if (state.awaitingSuitChoice) return false

        // First move of the round: ANY card can be played on empty table
        if (state.isFirstMoveOfRound || state.discardPile.isEmpty()) return true

        val topCard = state.discardPile.last()

        return when (state.penaltyType) {
            PenaltyType.SEVEN -> card.rank == Rank.SEVEN
            PenaltyType.SIX -> {
                card.rank == Rank.SIX || (card.rank == Rank.SEVEN && card.suit == topCard.suit)
            }
            PenaltyType.ACE -> card.rank == Rank.ACE
            PenaltyType.KING_SPADES -> false // No transfer allowed!
            PenaltyType.NONE -> {
                if (card.isQueen || card.isJoker) return true
                val activeSuit = state.orderedSuit
                if (activeSuit != null) {
                    card.suit == activeSuit
                } else {
                    card.suit == topCard.suit || card.rank == topCard.rank
                }
            }
        }
    }

    /**
     * Validates playing an ordered list of cards (first selected = bottom, last selected = top).
     */
    fun validatePlay(state: GameState, playerId: String, selectedCards: List<Card>): String? {
        if (state.phase != GamePhase.PLAYING) return "Игра не активна"
        if (state.currentTurnPlayerId != playerId) return "Сейчас не ваш ход"
        if (state.awaitingSuitChoice) return "Сначала выберите масть"
        if (selectedCards.isEmpty()) return "Выберите хотя бы одну карту"

        val hand = state.hands[playerId].orEmpty()
        val handIds = hand.map { it.id }.toSet()
        if (selectedCards.any { it.id !in handIds }) return "Карты отсутствуют в руке"
        if (selectedCards.map { it.id }.toSet().size != selectedCards.size) return "Дублирующиеся карты"

        // All cards in a multi-discard must have the same rank
        val firstRank = selectedCards.first().rank
        if (selectedCards.any { it.rank != firstRank }) {
            return "За один ход можно сбросить только карты одного достоинства"
        }

        // Queens can ONLY be played one at a time!
        if (firstRank == Rank.QUEEN && selectedCards.size > 1) {
            return "Даму можно сбросить только по одной"
        }

        // If player just drew a card, they can only play the drawn card (or pass)
        if (state.hasDrawnThisTurn && state.drawnCardId != null) {
            if (selectedCards.size != 1 || selectedCards.first().id != state.drawnCardId) {
                return "После добора можно сбросить только взятую карту или нажать «Пас»"
            }
        }

        // First card in sequence must legally match the current table state
        val firstCard = selectedCards.first()
        if (!canPlaySingleCard(state, firstCard)) {
            return when (state.penaltyType) {
                PenaltyType.KING_SPADES -> "Король пик нельзя перевести — возьмите 4 карты"
                PenaltyType.SEVEN -> "Активен штраф от 7 — можно ответить только 7"
                PenaltyType.SIX -> "Активен штраф от 6 — можно ответить 6 или 7 той же масти"
                PenaltyType.ACE -> "Активен пропуск от Туза — можно перевести только Тузом"
                PenaltyType.NONE -> {
                    if (state.orderedSuit != null) {
                        "Нужна карта масти ${state.orderedSuit.displayNameRu}, Дама или Джокер"
                    } else {
                        "Карта должна совпадать по масти или номиналу"
                    }
                }
            }
        }

        return null
    }

    /**
     * Returns true if the player has at least one legal move in hand.
     */
    fun getPlayableCardIds(state: GameState, playerId: String): Set<String> {
        if (state.phase != GamePhase.PLAYING || state.currentTurnPlayerId != playerId || state.awaitingSuitChoice) {
            return emptySet()
        }
        val hand = state.hands[playerId].orEmpty()
        if (state.hasDrawnThisTurn && state.drawnCardId != null) {
            val drawn = hand.firstOrNull { it.id == state.drawnCardId } ?: return emptySet()
            return if (canPlaySingleCard(state, drawn)) setOf(drawn.id) else emptySet()
        }
        return hand.filter { canPlaySingleCard(state, it) }.map { it.id }.toSet()
    }

    fun playCards(state: GameState, playerId: String, cardIds: List<String>): MoveResult {
        val hand = state.hands[playerId] ?: return MoveResult.Invalid("Игрок не найден")
        val selectedCards = cardIds.mapNotNull { id -> hand.firstOrNull { it.id == id } }
        if (selectedCards.size != cardIds.size) return MoveResult.Invalid("Некорректные карты")

        val error = validatePlay(state, playerId, selectedCards)
        if (error != null) return MoveResult.Invalid(error)

        val player = state.players.first { it.id == playerId }
        val newHand = hand.filterNot { it.id in cardIds.toSet() }
        val newHands = state.hands.toMutableMap().apply { put(playerId, sortHand(newHand)) }
        val newDiscard = state.discardPile + selectedCards
        val topCard = selectedCards.last()
        val count = selectedCards.size

        // Determine new penalty state
        var newPenaltyType = PenaltyType.NONE
        var newPendingDraw = 0
        when (topCard.rank) {
            Rank.SEVEN -> {
                newPenaltyType = PenaltyType.SEVEN
                val base = if (state.penaltyType == PenaltyType.SEVEN || state.penaltyType == PenaltyType.SIX) {
                    state.pendingDraw
                } else 0
                newPendingDraw = base + 3 * count
            }
            Rank.SIX -> {
                newPenaltyType = PenaltyType.SIX
                val base = if (state.penaltyType == PenaltyType.SIX) state.pendingDraw else 0
                newPendingDraw = base + 1 * count
            }
            Rank.ACE -> {
                newPenaltyType = PenaltyType.ACE
                newPendingDraw = 0
            }
            Rank.KING -> {
                if (state.settings.kingOfSpadesEnabled && topCard.isKingOfSpades) {
                    newPenaltyType = PenaltyType.KING_SPADES
                    newPendingDraw = 4
                }
            }
            else -> {
                newPenaltyType = PenaltyType.NONE
                newPendingDraw = 0
            }
        }

        val counter = state.actionCounter + 1
        val intermediate = state.copy(
            hands = newHands,
            discardPile = newDiscard,
            isFirstMoveOfRound = false,
            orderedSuit = null,
            awaitingSuitChoice = false,
            penaltyType = newPenaltyType,
            pendingDraw = newPendingDraw,
            hasDrawnThisTurn = false,
            drawnCardId = null,
            actionCounter = counter,
            lastAction = LastActionEvent(
                id = counter,
                actorId = playerId,
                actorName = player.name,
                type = ActionEventType.PLAY_CARDS,
                cards = selectedCards,
                drawCount = newPendingDraw,
                message = buildPlayMessage(player.name, selectedCards, newPenaltyType, newPendingDraw)
            )
        )

        // Did the player win the round (0 cards left)?
        if (newHand.isEmpty()) {
            val finishedWithQueen = topCard.isQueen
            return MoveResult.Success(
                finishRound(
                    state = intermediate,
                    winnerId = playerId,
                    finishedWithQueen = finishedWithQueen
                )
            )
        }

        // Did the player play a Queen or Joker? Ask them to pick a suit!
        if (topCard.isQueen || topCard.isJoker) {
            return MoveResult.Success(
                intermediate.copy(
                    awaitingSuitChoice = true,
                    turnSecondsLeft = state.settings.turnTimeoutSeconds
                )
            )
        }

        // Otherwise advance turn clockwise to the next active player
        val nextId = nextActivePlayerId(intermediate, playerId)
        return MoveResult.Success(
            intermediate.copy(
                currentTurnPlayerId = nextId,
                turnSecondsLeft = state.settings.turnTimeoutSeconds
            )
        )
    }

    private fun buildPlayMessage(
        playerName: String,
        cards: List<Card>,
        penaltyType: PenaltyType,
        pendingDraw: Int
    ): String {
        val cardsText = cards.joinToString(", ") { it.displayText }
        return when (penaltyType) {
            PenaltyType.SEVEN -> "$playerName: $cardsText (штраф +$pendingDraw)"
            PenaltyType.SIX -> "$playerName: $cardsText (штраф +$pendingDraw)"
            PenaltyType.ACE -> "$playerName: $cardsText (пропуск хода)"
            PenaltyType.KING_SPADES -> "$playerName: $cardsText (Король пик: +4)"
            PenaltyType.NONE -> "$playerName: $cardsText"
        }
    }

    fun chooseSuit(state: GameState, playerId: String, suit: Suit): MoveResult {
        if (state.phase != GamePhase.PLAYING) return MoveResult.Invalid("Игра не активна")
        if (state.currentTurnPlayerId != playerId) return MoveResult.Invalid("Сейчас не ваш ход")
        if (!state.awaitingSuitChoice) return MoveResult.Invalid("Выбор масти не требуется")
        if (suit == Suit.JOKER) return MoveResult.Invalid("Выберите одну из 4 мастей")

        val player = state.players.first { it.id == playerId }
        val nextId = nextActivePlayerId(state, playerId)
        val counter = state.actionCounter + 1

        return MoveResult.Success(
            state.copy(
                orderedSuit = suit,
                awaitingSuitChoice = false,
                currentTurnPlayerId = nextId,
                turnSecondsLeft = state.settings.turnTimeoutSeconds,
                actionCounter = counter,
                lastAction = LastActionEvent(
                    id = counter,
                    actorId = playerId,
                    actorName = player.name,
                    type = ActionEventType.CHOOSE_SUIT,
                    orderedSuit = suit,
                    message = "${player.name} заказал(а) масть: ${suit.displayNameRu} ${suit.symbol}"
                )
            )
        )
    }

    /**
     * Player draws 1 card when there is no active penalty.
     */
    fun drawCard(state: GameState, playerId: String, random: Random = Random.Default): MoveResult {
        if (state.phase != GamePhase.PLAYING) return MoveResult.Invalid("Игра не активна")
        if (state.currentTurnPlayerId != playerId) return MoveResult.Invalid("Сейчас не ваш ход")
        if (state.awaitingSuitChoice) return MoveResult.Invalid("Сначала выберите масть")
        if (state.penaltyType != PenaltyType.NONE) {
            return MoveResult.Invalid("Активен штраф — нажмите кнопку принятия штрафа")
        }
        if (state.hasDrawnThisTurn) return MoveResult.Invalid("Вы уже взяли карту в этом ходе")

        // Ensure player can't cheat-draw if they actually have to play?
        // Actually per rules: "Если ходить нечем, игрок обязан нажать на колоду и взять 1 карту."
        // We allow drawing if they have no playable card.
        val playable = getPlayableCardIds(state, playerId)
        if (playable.isNotEmpty()) {
            return MoveResult.Invalid("У вас есть подходящая карта — нужно сходить")
        }

        val player = state.players.first { it.id == playerId }
        val (drawn, newDrawPile, newDiscardPile) = drawCardsFromDeck(state.drawPile, state.discardPile, 1, random)
        if (drawn.isEmpty()) {
            // No cards left anywhere — pass turn
            val nextId = nextActivePlayerId(state, playerId)
            val counter = state.actionCounter + 1
            return MoveResult.Success(
                state.copy(
                    currentTurnPlayerId = nextId,
                    turnSecondsLeft = state.settings.turnTimeoutSeconds,
                    actionCounter = counter,
                    lastAction = LastActionEvent(
                        id = counter,
                        actorId = playerId,
                        actorName = player.name,
                        type = ActionEventType.PASS_TURN,
                        message = "Колода пуста — ${player.name} пропускает ход"
                    )
                )
            )
        }

        val card = drawn.first()
        val updatedHand = sortHand(state.hands[playerId].orEmpty() + card)
        val newHands = state.hands.toMutableMap().apply { put(playerId, updatedHand) }
        val drawnPlayable = canPlaySingleCard(
            state.copy(drawPile = newDrawPile, discardPile = newDiscardPile),
            card
        )
        val counter = state.actionCounter + 1

        return if (drawnPlayable) {
            // Give player choice: Play the drawn card OR Pass
            MoveResult.Success(
                state.copy(
                    hands = newHands,
                    drawPile = newDrawPile,
                    discardPile = newDiscardPile,
                    hasDrawnThisTurn = true,
                    drawnCardId = card.id,
                    turnSecondsLeft = state.settings.turnTimeoutSeconds,
                    actionCounter = counter,
                    lastAction = LastActionEvent(
                        id = counter,
                        actorId = playerId,
                        actorName = player.name,
                        type = ActionEventType.DRAW_CARD,
                        drawCount = 1,
                        message = "${player.name} взял(а) карту"
                    )
                )
            )
        } else {
            // Drawn card doesn't fit — automatically pass turn to next player
            val nextId = nextActivePlayerId(state, playerId)
            MoveResult.Success(
                state.copy(
                    hands = newHands,
                    drawPile = newDrawPile,
                    discardPile = newDiscardPile,
                    hasDrawnThisTurn = false,
                    drawnCardId = null,
                    currentTurnPlayerId = nextId,
                    turnSecondsLeft = state.settings.turnTimeoutSeconds,
                    actionCounter = counter,
                    lastAction = LastActionEvent(
                        id = counter,
                        actorId = playerId,
                        actorName = player.name,
                        type = ActionEventType.DRAW_CARD,
                        drawCount = 1,
                        message = "${player.name} взял(а) карту и передал(а) ход"
                    )
                )
            )
        }
    }

    /**
     * Player chooses to pass after drawing a playable card.
     */
    fun passTurn(state: GameState, playerId: String): MoveResult {
        if (state.phase != GamePhase.PLAYING) return MoveResult.Invalid("Игра не активна")
        if (state.currentTurnPlayerId != playerId) return MoveResult.Invalid("Сейчас не ваш ход")
        if (!state.hasDrawnThisTurn) return MoveResult.Invalid("Сначала возьмите карту")

        val player = state.players.first { it.id == playerId }
        val nextId = nextActivePlayerId(state, playerId)
        val counter = state.actionCounter + 1

        return MoveResult.Success(
            state.copy(
                hasDrawnThisTurn = false,
                drawnCardId = null,
                currentTurnPlayerId = nextId,
                turnSecondsLeft = state.settings.turnTimeoutSeconds,
                actionCounter = counter,
                lastAction = LastActionEvent(
                    id = counter,
                    actorId = playerId,
                    actorName = player.name,
                    type = ActionEventType.PASS_TURN,
                    message = "${player.name}: пас"
                )
            )
        )
    }

    /**
     * Player accepts an active penalty (draws pending cards from 6/7/K♠ or skips on Ace).
     */
    fun acceptPenalty(state: GameState, playerId: String, random: Random = Random.Default): MoveResult {
        if (state.phase != GamePhase.PLAYING) return MoveResult.Invalid("Игра не активна")
        if (state.currentTurnPlayerId != playerId) return MoveResult.Invalid("Сейчас не ваш ход")
        if (state.penaltyType == PenaltyType.NONE) return MoveResult.Invalid("Активного штрафа нет")

        val player = state.players.first { it.id == playerId }
        val nextId = nextActivePlayerId(state, playerId)
        val counter = state.actionCounter + 1

        if (state.penaltyType == PenaltyType.ACE) {
            return MoveResult.Success(
                state.copy(
                    penaltyType = PenaltyType.NONE,
                    pendingDraw = 0,
                    currentTurnPlayerId = nextId,
                    turnSecondsLeft = state.settings.turnTimeoutSeconds,
                    actionCounter = counter,
                    lastAction = LastActionEvent(
                        id = counter,
                        actorId = playerId,
                        actorName = player.name,
                        type = ActionEventType.SKIP_TURN,
                        message = "${player.name} пропускает ход (Туз)"
                    )
                )
            )
        }

        val drawCount = state.pendingDraw
        val (drawn, newDrawPile, newDiscardPile) = drawCardsFromDeck(
            state.drawPile, state.discardPile, drawCount, random
        )
        val updatedHand = sortHand(state.hands[playerId].orEmpty() + drawn)
        val newHands = state.hands.toMutableMap().apply { put(playerId, updatedHand) }

        return MoveResult.Success(
            state.copy(
                hands = newHands,
                drawPile = newDrawPile,
                discardPile = newDiscardPile,
                penaltyType = PenaltyType.NONE,
                pendingDraw = 0,
                hasDrawnThisTurn = false,
                drawnCardId = null,
                currentTurnPlayerId = nextId,
                turnSecondsLeft = state.settings.turnTimeoutSeconds,
                actionCounter = counter,
                lastAction = LastActionEvent(
                    id = counter,
                    actorId = playerId,
                    actorName = player.name,
                    type = ActionEventType.DRAW_PENALTY,
                    drawCount = drawn.size,
                    message = "${player.name} берёт штраф: ${drawn.size} карт(ы) и пропускает ход"
                )
            )
        )
    }

    /**
     * Draws up to `count` cards, automatically reshuffling discard pile (except top card) if needed.
     */
    fun drawCardsFromDeck(
        drawPile: List<Card>,
        discardPile: List<Card>,
        count: Int,
        random: Random = Random.Default
    ): Triple<List<Card>, List<Card>, List<Card>> {
        val currentDraw = drawPile.toMutableList()
        var currentDiscard = discardPile
        val result = mutableListOf<Card>()

        repeat(count) {
            if (currentDraw.isEmpty()) {
                if (currentDiscard.size > 1) {
                    val top = currentDiscard.last()
                    val toShuffle = currentDiscard.dropLast(1).shuffled(random)
                    currentDraw.addAll(toShuffle)
                    currentDiscard = listOf(top)
                } else {
                    return Triple(result, currentDraw, currentDiscard)
                }
            }
            if (currentDraw.isNotEmpty()) {
                result.add(currentDraw.removeAt(0))
            }
        }
        return Triple(result, currentDraw, currentDiscard)
    }

    private fun finishRound(
        state: GameState,
        winnerId: String,
        finishedWithQueen: Boolean,
        random: Random = Random.Default
    ): GameState {
        val newHands = state.hands.toMutableMap()
        var newDrawPile = state.drawPile
        var newDiscardPile = state.discardPile
        var endingPenaltyTargetId: String? = null
        var endingPenaltyDrawn = 0
        val endingPenaltyType = state.penaltyType

        // Ending round on 6, 7, or King of Spades forces next active player to draw penalty BEFORE scoring!
        if (state.pendingDraw > 0 && (
                state.penaltyType == PenaltyType.SIX ||
                state.penaltyType == PenaltyType.SEVEN ||
                state.penaltyType == PenaltyType.KING_SPADES
            )
        ) {
            val victimId = nextActivePlayerId(state, winnerId)
            val (drawn, dp, disp) = drawCardsFromDeck(newDrawPile, newDiscardPile, state.pendingDraw, random)
            newDrawPile = dp
            newDiscardPile = disp
            newHands[victimId] = sortHand(newHands[victimId].orEmpty() + drawn)
            endingPenaltyTargetId = victimId
            endingPenaltyDrawn = drawn.size
        }

        val updatedPlayers = mutableListOf<PlayerInfo>()
        val roundScores = mutableListOf<PlayerRoundScore>()
        val winnerName = state.players.first { it.id == winnerId }.name

        for (player in state.players.sortedBy { it.seatIndex }) {
            if (player.isEliminated) {
                updatedPlayers.add(player)
                roundScores.add(
                    PlayerRoundScore(
                        playerId = player.id,
                        playerName = player.name,
                        cardsLeft = emptyList(),
                        previousTotal = player.totalScore,
                        roundDelta = 0,
                        rawNewTotal = player.totalScore,
                        finalTotal = player.totalScore,
                        isAlreadyEliminated = true
                    )
                )
                continue
            }

            val hand = newHands[player.id].orEmpty()
            val isWinner = player.id == winnerId
            val delta = when {
                isWinner && finishedWithQueen -> -30
                isWinner -> 0
                else -> hand.sumOf { it.rank.basePoints }
            }
            val rawNew = player.totalScore + delta
            var finalTotal = rawNew
            var halved = false
            if (rawNew == RULE_108_LIMIT) {
                finalTotal = 54
                halved = true
            } else if (rawNew == -RULE_108_LIMIT) {
                finalTotal = -54
                halved = true
            }
            val eliminatedNow = finalTotal > RULE_108_LIMIT

            updatedPlayers.add(
                player.copy(
                    totalScore = finalTotal,
                    isEliminated = eliminatedNow
                )
            )
            roundScores.add(
                PlayerRoundScore(
                    playerId = player.id,
                    playerName = player.name,
                    cardsLeft = hand,
                    penaltyCardsDrawnAtEnd = if (player.id == endingPenaltyTargetId) endingPenaltyDrawn else 0,
                    previousTotal = player.totalScore,
                    roundDelta = delta,
                    rawNewTotal = rawNew,
                    finalTotal = finalTotal,
                    halvedBy108 = halved,
                    finishedWithQueen = isWinner && finishedWithQueen,
                    eliminatedNow = eliminatedNow,
                    isRoundWinner = isWinner
                )
            )
        }

        val activeRemaining = updatedPlayers.filter { !it.isEliminated }
        val isGameOver = activeRemaining.size <= 1
        val matchWinnerId = if (isGameOver) activeRemaining.firstOrNull()?.id ?: winnerId else null

        val result = RoundResult(
            roundNumber = state.roundNumber,
            winnerId = winnerId,
            winnerName = winnerName,
            scores = roundScores,
            endingPenaltyCards = endingPenaltyDrawn,
            endingPenaltyTargetName = endingPenaltyTargetId?.let { id ->
                state.players.firstOrNull { it.id == id }?.name
            },
            endingPenaltyType = if (endingPenaltyDrawn > 0) endingPenaltyType else PenaltyType.NONE
        )

        return state.copy(
            phase = if (isGameOver) GamePhase.GAME_OVER else GamePhase.ROUND_OVER,
            players = updatedPlayers,
            hands = newHands,
            drawPile = newDrawPile,
            discardPile = newDiscardPile,
            nextRoundStarterId = winnerId,
            currentTurnPlayerId = null,
            awaitingSuitChoice = false,
            penaltyType = PenaltyType.NONE,
            pendingDraw = 0,
            hasDrawnThisTurn = false,
            drawnCardId = null,
            roundResult = result,
            matchWinnerId = matchWinnerId
        )
    }

    fun nextActivePlayerId(state: GameState, fromPlayerId: String): String {
        val ordered = state.players.sortedBy { it.seatIndex }
        val startIdx = ordered.indexOfFirst { it.id == fromPlayerId }.coerceAtLeast(0)
        for (offset in 1..ordered.size) {
            val candidate = ordered[(startIdx + offset) % ordered.size]
            if (!candidate.isEliminated) return candidate.id
        }
        return fromPlayerId
    }

    /**
     * Produces a cheat-proof view containing ONLY `viewerId`'s hand.
     */
    fun createPlayerView(state: GameState, viewerId: String): PlayerViewState {
        val selfHand = state.hands[viewerId].orEmpty()
        val playableIds = getPlayableCardIds(state, viewerId)
        val isMyTurn = state.phase == GamePhase.PLAYING &&
            state.currentTurnPlayerId == viewerId &&
            !state.awaitingSuitChoice

        val canAcceptPenalty = isMyTurn && state.penaltyType != PenaltyType.NONE
        val canDraw = isMyTurn &&
            state.penaltyType == PenaltyType.NONE &&
            !state.hasDrawnThisTurn &&
            playableIds.isEmpty()
        val canPass = isMyTurn && state.hasDrawnThisTurn

        val publicPlayers = state.players.sortedBy { it.seatIndex }.map { p ->
            PublicPlayerState(
                info = p,
                cardCount = state.hands[p.id]?.size ?: 0,
                isCurrentTurn = state.phase == GamePhase.PLAYING && state.currentTurnPlayerId == p.id,
                hasPlayableHighlight = p.id == viewerId && playableIds.isNotEmpty()
            )
        }

        return PlayerViewState(
            roomCode = state.roomCode,
            phase = state.phase,
            settings = state.settings,
            selfPlayerId = viewerId,
            players = publicPlayers,
            selfHand = selfHand,
            topDiscard = state.discardPile.lastOrNull(),
            discardCount = state.discardPile.size,
            drawPileCount = state.drawPile.size,
            roundNumber = state.roundNumber,
            currentTurnPlayerId = state.currentTurnPlayerId,
            nextRoundStarterId = state.nextRoundStarterId,
            isFirstMoveOfRound = state.isFirstMoveOfRound,
            orderedSuit = state.orderedSuit,
            awaitingSuitChoice = state.awaitingSuitChoice && state.currentTurnPlayerId == viewerId,
            penaltyType = state.penaltyType,
            pendingDraw = state.pendingDraw,
            hasDrawnThisTurn = state.hasDrawnThisTurn && state.currentTurnPlayerId == viewerId,
            drawnCardId = if (state.currentTurnPlayerId == viewerId) state.drawnCardId else null,
            turnSecondsLeft = state.turnSecondsLeft,
            playableCardIds = playableIds,
            canDraw = canDraw,
            canPass = canPass,
            canAcceptPenalty = canAcceptPenalty,
            tossSteps = state.tossSteps,
            tossWinnerId = state.tossWinnerId,
            roundResult = state.roundResult,
            matchWinnerId = state.matchWinnerId,
            lastAction = state.lastAction
        )
    }
}
