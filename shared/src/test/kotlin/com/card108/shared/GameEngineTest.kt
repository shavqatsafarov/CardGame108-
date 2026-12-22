package com.card108.shared

import com.card108.shared.engine.GameEngine
import com.card108.shared.engine.MoveResult
import com.card108.shared.model.*
import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {

    private fun twoPlayers() = listOf(
        PlayerInfo(id = "p1", name = "Alice", seatIndex = 0, isHost = true),
        PlayerInfo(id = "p2", name = "Bob", seatIndex = 1)
    )

    private fun baseState(
        p1Hand: List<Card>,
        p2Hand: List<Card>,
        discard: List<Card> = emptyList(),
        drawPile: List<Card> = listOf(
            Card("d1", Suit.CLUBS, Rank.EIGHT),
            Card("d2", Suit.DIAMONDS, Rank.NINE),
            Card("d3", Suit.HEARTS, Rank.TEN),
            Card("d4", Suit.SPADES, Rank.JACK),
            Card("d5", Suit.CLUBS, Rank.NINE)
        ),
        penaltyType: PenaltyType = PenaltyType.NONE,
        pendingDraw: Int = 0,
        isFirstMove: Boolean = discard.isEmpty(),
        kingOfSpadesEnabled: Boolean = true,
        p1Score: Int = 0,
        p2Score: Int = 0
    ): GameState {
        return GameState(
            phase = GamePhase.PLAYING,
            settings = GameSettings(kingOfSpadesEnabled = kingOfSpadesEnabled),
            players = listOf(
                PlayerInfo("p1", "Alice", 0, isHost = true, totalScore = p1Score),
                PlayerInfo("p2", "Bob", 1, totalScore = p2Score)
            ),
            hands = mapOf("p1" to p1Hand, "p2" to p2Hand),
            drawPile = drawPile,
            discardPile = discard,
            roundNumber = 1,
            currentTurnPlayerId = "p1",
            isFirstMoveOfRound = isFirstMove,
            penaltyType = penaltyType,
            pendingDraw = pendingDraw
        )
    }

    @Test
    fun `first move allows any card on empty table`() {
        val c1 = Card("c1", Suit.DIAMONDS, Rank.NINE)
        val c2 = Card("c2", Suit.SPADES, Rank.KING)
        val state = baseState(listOf(c1, c2), listOf(Card("b1", Suit.CLUBS, Rank.EIGHT)))

        val res = GameEngine.playCards(state, "p1", listOf("c1"))
        assertTrue(res is MoveResult.Success)
        val next = (res as MoveResult.Success).state
        assertEquals(c1, next.discardPile.last())
        assertFalse(next.isFirstMoveOfRound)
        assertEquals("p2", next.currentTurnPlayerId)
    }

    @Test
    fun `multi discard prohibited for queens`() {
        val q1 = Card("q1", Suit.SPADES, Rank.QUEEN)
        val q2 = Card("q2", Suit.HEARTS, Rank.QUEEN)
        val state = baseState(listOf(q1, q2), listOf(Card("b1", Suit.CLUBS, Rank.EIGHT)))

        val res = GameEngine.playCards(state, "p1", listOf("q1", "q2"))
        assertTrue(res is MoveResult.Invalid)
    }

    @Test
    fun `multi discard allowed for other ranks and last sets top suit`() {
        val e1 = Card("e1", Suit.SPADES, Rank.EIGHT)
        val e2 = Card("e2", Suit.HEARTS, Rank.EIGHT)
        val top = Card("t1", Suit.SPADES, Rank.TEN)
        val state = baseState(listOf(e1, e2, Card("k1", Suit.CLUBS, Rank.KING)), listOf(Card("b1", Suit.CLUBS, Rank.NINE)), discard = listOf(top))

        val res = GameEngine.playCards(state, "p1", listOf("e1", "e2"))
        assertTrue(res is MoveResult.Success)
        val next = (res as MoveResult.Success).state
        assertEquals(Suit.HEARTS, next.discardPile.last().suit)
    }

    @Test
    fun `six penalty can be transferred by seven of same suit only`() {
        val sixH = Card("s6", Suit.HEARTS, Rank.SIX)
        val sevenC = Card("s7c", Suit.CLUBS, Rank.SEVEN)
        val sevenH = Card("s7h", Suit.HEARTS, Rank.SEVEN)
        val state = baseState(
            p1Hand = listOf(sevenC, sevenH, Card("x1", Suit.HEARTS, Rank.NINE)),
            p2Hand = listOf(Card("b1", Suit.CLUBS, Rank.EIGHT)),
            discard = listOf(sixH),
            penaltyType = PenaltyType.SIX,
            pendingDraw = 1
        )

        assertTrue(GameEngine.playCards(state, "p1", listOf("s7c")) is MoveResult.Invalid)
        val ok = GameEngine.playCards(state, "p1", listOf("s7h"))
        assertTrue(ok is MoveResult.Success)
        val next = (ok as MoveResult.Success).state
        assertEquals(PenaltyType.SEVEN, next.penaltyType)
        assertEquals(4, next.pendingDraw) // 1 + 3
    }

    @Test
    fun `finishing on queen subtracts 30 points and halves minus 108`() {
        val q = Card("q1", Suit.HEARTS, Rank.QUEEN)
        val state = baseState(
            p1Hand = listOf(q),
            p2Hand = listOf(Card("b1", Suit.CLUBS, Rank.TEN)),
            p1Score = -78,
            p2Score = 98
        )
        val res = GameEngine.playCards(state, "p1", listOf("q1"))
        assertTrue(res is MoveResult.Success)
        val next = (res as MoveResult.Success).state
        assertEquals(GamePhase.ROUND_OVER, next.phase)
        val p1 = next.players.first { it.id == "p1" }
        val p2 = next.players.first { it.id == "p2" }
        // -78 + (-30) = -108 -> halved to -54!
        assertEquals(-54, p1.totalScore)
        // 98 + 10 = 108 -> halved to 54!
        assertEquals(54, p2.totalScore)
        assertFalse(p2.isEliminated)
    }

    @Test
    fun `ending round on seven forces next player to draw 3 cards before scoring`() {
        val seven = Card("s7", Suit.CLUBS, Rank.SEVEN)
        val state = baseState(
            p1Hand = listOf(seven),
            p2Hand = listOf(Card("b1", Suit.CLUBS, Rank.EIGHT)),
            discard = listOf(Card("top", Suit.CLUBS, Rank.TEN))
        )
        val res = GameEngine.playCards(state, "p1", listOf("s7"))
        assertTrue(res is MoveResult.Success)
        val next = (res as MoveResult.Success).state
        assertEquals(GamePhase.ROUND_OVER, next.phase)
        val p2Score = next.roundResult!!.scores.first { it.playerId == "p2" }
        assertEquals(3, p2Score.penaltyCardsDrawnAtEnd)
        assertEquals(4, p2Score.cardsLeft.size)
        assertEquals(3, next.roundResult!!.endingPenaltyCards)
    }

    @Test
    fun `king of spades cannot be transferred when enabled`() {
        val ks = Card("ks", Suit.SPADES, Rank.KING)
        val q = Card("q", Suit.HEARTS, Rank.QUEEN)
        val state = baseState(
            p1Hand = listOf(q, Card("k2", Suit.HEARTS, Rank.KING)),
            p2Hand = listOf(Card("b1", Suit.CLUBS, Rank.EIGHT)),
            discard = listOf(ks),
            penaltyType = PenaltyType.KING_SPADES,
            pendingDraw = 4,
            kingOfSpadesEnabled = true
        )
        assertTrue(GameEngine.getPlayableCardIds(state, "p1").isEmpty())
        assertTrue(GameEngine.playCards(state, "p1", listOf("q")) is MoveResult.Invalid)
        val acc = GameEngine.acceptPenalty(state, "p1")
        assertTrue(acc is MoveResult.Success)
        assertEquals(6, (acc as MoveResult.Success).state.hands["p1"]!!.size)
    }

    @Test
    fun `toss for first always ends on an ace`() {
        val (steps, winnerId) = GameEngine.generateTossSequence(twoPlayers(), DeckSize.DECK_36)
        assertTrue(steps.isNotEmpty())
        assertEquals(Rank.ACE, steps.last().card.rank)
        assertTrue(steps.last().isWinnerAce)
        assertEquals(steps.last().playerId, winnerId)
        assertTrue(steps.dropLast(1).none { it.isWinnerAce })
    }

    @Test
    fun `client view hides opponents cards`() {
        val state = baseState(
            p1Hand = listOf(Card("a1", Suit.SPADES, Rank.ACE)),
            p2Hand = listOf(Card("b1", Suit.HEARTS, Rank.KING), Card("b2", Suit.DIAMONDS, Rank.SEVEN))
        )
        val view = GameEngine.createPlayerView(state, "p1")
        assertEquals(1, view.selfHand.size)
        val p2 = view.players.first { it.info.id == "p2" }
        assertEquals(2, p2.cardCount)
    }
}
