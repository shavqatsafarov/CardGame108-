package com.card108.shared.engine

import com.card108.shared.model.*

sealed class AiDecision {
    data class Play(val cardIds: List<String>) : AiDecision()
    data class ChooseSuit(val suit: Suit) : AiDecision()
    data object Draw : AiDecision()
    data object AcceptPenalty : AiDecision()
    data object Pass : AiDecision()
}

object AiPlayer {

    fun decide(state: GameState, botId: String): AiDecision {
        val hand = state.hands[botId].orEmpty()
        if (hand.isEmpty()) return AiDecision.Pass

        // 1. If bot needs to choose a suit after Queen or Joker
        if (state.awaitingSuitChoice) {
            return AiDecision.ChooseSuit(chooseBestSuit(hand))
        }

        // 2. If bot just drew a playable card, play it (unless it wants to save Queen? Playing it is usually better)
        if (state.hasDrawnThisTurn && state.drawnCardId != null) {
            val drawn = hand.firstOrNull { it.id == state.drawnCardId }
            return if (drawn != null && GameEngine.canPlaySingleCard(state, drawn)) {
                AiDecision.Play(listOf(drawn.id))
            } else {
                AiDecision.Pass
            }
        }

        // 3. Find all playable cards
        val playable = hand.filter { GameEngine.canPlaySingleCard(state, it) }

        if (playable.isEmpty()) {
            return if (state.penaltyType != PenaltyType.NONE) {
                AiDecision.AcceptPenalty
            } else {
                AiDecision.Draw
            }
        }

        // 4. Smart move selection
        // Instant win check: can we finish with a Queen for -30?!
        if (hand.size == 1 && playable.size == 1) {
            return AiDecision.Play(listOf(playable.first().id))
        }

        // Can we finish with a multi-discard of all remaining same-rank cards (not Queens)?
        val byRank = hand.groupBy { it.rank }
        if (byRank.size == 1) {
            val onlyRank = byRank.keys.first()
            if (onlyRank != Rank.QUEEN && playable.isNotEmpty()) {
                val ordered = orderForBestTopCard(playable, hand)
                return AiDecision.Play(ordered.map { it.id })
            }
        }

        // Group playable cards by rank for multi-discard opportunities
        val playableGroups = playable.groupBy { it.rank }

        // If under penalty, prioritize transferring with multi-discard of matching penalty cards
        if (state.penaltyType != PenaltyType.NONE) {
            val bestPenalty = playableGroups.entries
                .maxByOrNull { (rank, cards) ->
                    val countScore = cards.size * 10
                    val typeScore = if (rank == Rank.SEVEN) 20 else if (rank == Rank.ACE) 15 else 10
                    countScore + typeScore
                }
            if (bestPenalty != null) {
                return AiDecision.Play(bestPenalty.value.map { it.id })
            }
        }

        // Normal play heuristics:
        // - Prefer King of Spades if enabled and next player has few cards
        // - Prefer playing multiple cards of same rank at once (shedding hand quickly!)
        // - Prefer shedding high-point non-Queen cards (Ace, King, 10, 9...)
        // - Hold Queen until either no other choice or hand is small (to finish with -30!)
        val nextId = GameEngine.nextActivePlayerId(state, botId)
        val nextCardCount = state.hands[nextId]?.size ?: 5
        val bestGroup = playableGroups.entries
            .maxByOrNull { (rank, cards) ->
                var score = 0
                if (rank == Rank.QUEEN) {
                    // Save queen if we have other options (unless we have 2 cards and want -30 next!)
                    score += if (hand.size <= 2) 5 else -40
                } else if (rank == Rank.JOKER) {
                    score -= 10
                } else {
                    score += cards.size * 15
                    score += rank.basePoints
                }

                // Aggressive attack when next opponent is close to winning
                if (nextCardCount <= 2) {
                    if (rank == Rank.SEVEN) score += 35
                    if (rank == Rank.SIX) score += 25
                    if (rank == Rank.ACE) score += 28
                    if (state.settings.kingOfSpadesEnabled && cards.any { it.isKingOfSpades }) score += 45
                }
                score
            }

        if (bestGroup != null) {
            val cardsToPlay = if (bestGroup.key == Rank.QUEEN) {
                listOf(bestGroup.value.first())
            } else {
                // Include ALL cards of that rank from hand (only the FIRST needs to match!)
                val allOfRank = hand.filter { it.rank == bestGroup.key }
                val firstValid = bestGroup.value.first()
                val rest = allOfRank.filter { it.id != firstValid.id }
                val remainingHand = hand.filter { it.rank != bestGroup.key }
                // Put the card matching our most abundant remaining suit on top!
                val orderedRest = rest.sortedBy { card ->
                    val suitCount = remainingHand.count { it.suit == card.suit }
                    var bonus = suitCount * 10
                    if (state.settings.kingOfSpadesEnabled && card.isKingOfSpades) bonus += 100
                    bonus
                }
                listOf(firstValid) + orderedRest
            }
            return AiDecision.Play(cardsToPlay.map { it.id })
        }

        return AiDecision.Play(listOf(playable.first().id))
    }

    private fun orderForBestTopCard(cards: List<Card>, hand: List<Card>): List<Card> {
        // Put K♠ last if King of Spades rule is active to hit next opponent!
        return cards.sortedBy { card -> if (card.isKingOfSpades) 10 else 0 }
    }

    fun chooseBestSuit(hand: List<Card>): Suit {
        val suits = listOf(Suit.SPADES, Suit.CLUBS, Suit.DIAMONDS, Suit.HEARTS)
        val counts = suits.associateWith { suit ->
            hand.count { it.suit == suit && !it.isQueen && !it.isJoker }
        }
        return counts.maxByOrNull { it.value }?.key ?: Suit.SPADES
    }
}
