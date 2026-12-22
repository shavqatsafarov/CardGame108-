package com.card108.app.presentation.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.domain.repository.SessionConnectionState
import com.card108.app.presentation.components.*
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.*

private val QUICK_EMOJIS = listOf("👍", "😂", "🔥", "😱", "😢", "🎯")

@Composable
fun GameTableScreen(
    view: PlayerViewState?,
    selectedCardIds: List<String>,
    timerSecondsLeft: Int,
    activeEmojis: Map<String, EmojiEvent>,
    connectionState: SessionConnectionState,
    onCardTap: (Card) -> Unit,
    onPlaySelected: () -> Unit,
    onPlayDrawnCard: () -> Unit,
    onClearSelection: () -> Unit,
    onDrawCard: () -> Unit,
    onAcceptPenalty: () -> Unit,
    onPassTurn: () -> Unit,
    onChooseSuit: (Suit) -> Unit,
    onSendEmoji: (String) -> Unit,
    onNextRound: () -> Unit,
    onPlayAgain: () -> Unit,
    onExitToMenu: () -> Unit
) {
    var showEmojiBar by remember { mutableStateOf(false) }

    FeltBackground {
        if (view == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Card108Colors.GoldLight)
            }
            return@FeltBackground
        }

        val selfPublic = view.players.firstOrNull { it.info.id == view.selfPlayerId }
        val isHost = selfPublic?.info?.isHost == true
        val selfSeat = selfPublic?.info?.seatIndex ?: 0
        // Arrange opponents clockwise starting after self
        val orderedPlayers = view.players.sortedBy { it.info.seatIndex }
        val opponents = orderedPlayers
            .filter { it.info.id != view.selfPlayerId }
            .sortedBy { p -> (p.info.seatIndex - selfSeat + orderedPlayers.size) % orderedPlayers.size }

        val isMyTurn = view.phase == GamePhase.PLAYING && view.currentTurnPlayerId == view.selfPlayerId
        val activePlayerName = view.players.firstOrNull { it.info.id == view.currentTurnPlayerId }?.info?.name.orEmpty()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            // Top bar: Exit, Round info, Reconnecting chip, Emoji toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onExitToMenu,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Card108Colors.SurfaceGlass)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = "Выйти",
                        tint = Card108Colors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Раунд ${view.roundNumber.coerceAtLeast(1)} • ${view.settings.deckSize.count} карт",
                        color = Card108Colors.GoldLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val selfScore = selfPublic?.info?.totalScore ?: 0
                    Text(
                        text = "Ваш счёт: $selfScore / 108",
                        color = if (selfScore >= 85) Card108Colors.Danger else Card108Colors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (connectionState is SessionConnectionState.Reconnecting) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Card108Colors.Warning.copy(alpha = 0.25f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Сеть...", color = Card108Colors.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                }

                IconButton(
                    onClick = { showEmojiBar = !showEmojiBar },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (showEmojiBar) Card108Colors.Gold else Card108Colors.SurfaceGlass)
                ) {
                    Icon(
                        Icons.Rounded.Mood,
                        contentDescription = "Эмодзи",
                        tint = if (showEmojiBar) Color.Black else Card108Colors.GoldLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Optional Quick Emoji picker bar
            AnimatedVisibility(visible = showEmojiBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Card108Colors.SurfaceCard)
                        .border(1.dp, Card108Colors.Gold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QUICK_EMOJIS.forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 24.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    onSendEmoji(emoji)
                                    showEmojiBar = false
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Opponents row at the top of the table
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                opponents.forEach { opp ->
                    OpponentSeatView(
                        playerState = opp,
                        timerSecondsLeft = if (opp.isCurrentTurn) timerSecondsLeft else view.settings.turnTimeoutSeconds,
                        maxTimerSeconds = view.settings.turnTimeoutSeconds,
                        activeEmoji = activeEmojis[opp.info.id]
                    )
                }
            }

            // Center Table Area (turn banner + deck + discard + ordered suit + penalty pill)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Turn status & timer banner
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isMyTurn) Card108Colors.Gold.copy(alpha = 0.22f)
                            else Card108Colors.SurfaceGlass
                        )
                        .border(
                            1.dp,
                            if (isMyTurn) Card108Colors.GoldLight else Color.White.copy(alpha = 0.14f),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    val text = when {
                        view.isFirstMoveOfRound && isMyTurn -> "Ваш первый свободный ход! (${timerSecondsLeft}с)"
                        view.awaitingSuitChoice && isMyTurn -> "Выберите заказанную масть!"
                        isMyTurn -> "Ваш ход • ${timerSecondsLeft} сек"
                        activePlayerName.isNotBlank() -> "Ход: $activePlayerName • ${timerSecondsLeft}с"
                        else -> "Ожидание..."
                    }
                    Text(
                        text = text,
                        color = if (isMyTurn) Card108Colors.GoldLight else Card108Colors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Active penalty / ordered suit indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(34.dp)
                ) {
                    if (view.penaltyType != PenaltyType.NONE) {
                        val badgeText = when (view.penaltyType) {
                            PenaltyType.SIX -> "ШТРАФ: +${view.pendingDraw} (6)"
                            PenaltyType.SEVEN -> "ШТРАФ: +${view.pendingDraw} (7)"
                            PenaltyType.ACE -> "ПРОПУСК ХОДА (Т)"
                            PenaltyType.KING_SPADES -> "КОРОЛЬ ПИК: +4"
                            PenaltyType.NONE -> ""
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Card108Colors.Danger)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(badgeText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    if (view.orderedSuit != null) {
                        val suit = view.orderedSuit!!
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Card108Colors.CardIvory)
                                .border(2.dp, Card108Colors.Gold, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Масть: ${suit.symbol} ${suit.displayNameRu}",
                                color = if (suit.isRed) Card108Colors.CardRed else Card108Colors.CardBlack,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Draw deck & Discard pile
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Draw deck stack
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            if (view.drawPileCount > 1) {
                                CardBackView(
                                    width = 82.dp,
                                    height = 118.dp,
                                    modifier = Modifier.offset(x = (-3).dp, y = (-3).dp)
                                )
                            }
                            CardBackView(
                                width = 82.dp,
                                height = 118.dp,
                                glow = view.canDraw || view.canAcceptPenalty,
                                countBadge = view.drawPileCount,
                                onClick = {
                                    when {
                                        view.canAcceptPenalty -> onAcceptPenalty()
                                        view.canDraw -> onDrawCard()
                                    }
                                }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                view.canAcceptPenalty && view.penaltyType == PenaltyType.ACE -> "Нажмите: пропуск"
                                view.canAcceptPenalty -> "Взять +${view.pendingDraw}"
                                view.canDraw -> "Взять карту"
                                else -> "Колода"
                            },
                            color = if (view.canDraw || view.canAcceptPenalty) Card108Colors.GoldLight else Card108Colors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Discard pile
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val topCard = view.topDiscard
                        if (topCard == null) {
                            Box(
                                modifier = Modifier
                                    .width(82.dp)
                                    .height(118.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = 2.dp,
                                        color = Card108Colors.Gold.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .background(Color.White.copy(alpha = 0.05f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Пустой\nстол",
                                    color = Card108Colors.GoldLight.copy(alpha = 0.75f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            AnimatedContent(
                                targetState = topCard,
                                transitionSpec = {
                                    (fadeIn(tween(240)) +
                                        slideInVertically(tween(260)) { it / 2 } +
                                        scaleIn(tween(240), initialScale = 0.72f)) togetherWith
                                        fadeOut(tween(150))
                                },
                                label = "discard_card"
                            ) { card ->
                                PlayingCardView(
                                    card = card,
                                    width = 82.dp,
                                    height = 118.dp,
                                    isPlayable = false,
                                    dimUnplayable = false,
                                    modifier = Modifier.rotate(if (card.id.hashCode() % 2 == 0) 3f else -3f)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Сброс (${view.discardCount})",
                            color = Card108Colors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Last action ticker
                val lastMsg = view.lastAction?.message.orEmpty()
                if (lastMsg.isNotBlank()) {
                    Text(
                        text = lastMsg,
                        color = Card108Colors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Self emoji bubble if active
            activeEmojis[view.selfPlayerId]?.let { ev ->
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 4.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.5.dp, Card108Colors.Gold, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Вы: ${ev.emoji}", fontSize = 16.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            // Action buttons row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedCardIds.isNotEmpty() && isMyTurn) {
                    Button(
                        onClick = onPlaySelected,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Card108Colors.Gold,
                            contentColor = Color(0xFF1A1405)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        val suffix = if (selectedCardIds.size > 1) " (${selectedCardIds.size})" else ""
                        Text("Сбросить$suffix", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                    OutlinedButton(
                        onClick = onClearSelection,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Отмена", color = Card108Colors.TextPrimary)
                    }
                } else if (view.canPass) {
                    val drawnPlayable = view.drawnCardId != null && view.drawnCardId in view.playableCardIds
                    if (drawnPlayable) {
                        Button(
                            onClick = onPlayDrawnCard,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Card108Colors.Success,
                                contentColor = Color(0xFF062010)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text("Сбросить", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = onPassTurn,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Пас", color = Card108Colors.TextPrimary, fontWeight = FontWeight.Bold)
                    }
                } else if (view.canAcceptPenalty) {
                    Button(
                        onClick = onAcceptPenalty,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Card108Colors.Danger,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        val label = if (view.penaltyType == PenaltyType.ACE) {
                            "Пропустить ход"
                        } else {
                            "Взять штраф (+${view.pendingDraw})"
                        }
                        Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                } else if (view.canDraw) {
                    Button(
                        onClick = onDrawCard,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Card108Colors.Info,
                            contentColor = Color(0xFF04162A)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Взять 1 карту", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Player's own hand
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (selfPublic?.info?.isEliminated == true) {
                    Text(
                        text = "Вы выбыли из матча (>108). Наблюдение за партией...",
                        color = Card108Colors.Danger,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy((-14).dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        items(view.selfHand, key = { it.id }) { card ->
                            val selectedIdx = selectedCardIds.indexOf(card.id)
                            val isSelected = selectedIdx >= 0
                            val firstSelectedCard = selectedCardIds.firstOrNull()?.let { id ->
                                view.selfHand.firstOrNull { it.id == id }
                            }
                            val canMultiAdd = firstSelectedCard != null &&
                                !firstSelectedCard.isQueen &&
                                !card.isQueen &&
                                card.rank == firstSelectedCard.rank &&
                                !view.hasDrawnThisTurn
                            val highlightPlayable = isMyTurn && (
                                card.id in view.playableCardIds || canMultiAdd
                                )

                            PlayingCardView(
                                card = card,
                                width = 70.dp,
                                height = 102.dp,
                                isPlayable = highlightPlayable,
                                isSelected = isSelected,
                                selectionOrder = if (isSelected && selectedCardIds.size > 1) selectedIdx + 1 else null,
                                isHighlightedDrawn = view.hasDrawnThisTurn && view.drawnCardId == card.id,
                                dimUnplayable = isMyTurn && !view.awaitingSuitChoice,
                                onClick = { onCardTap(card) }
                            )
                        }
                    }
                }
            }
        }

        // Overlays & Dialogs
        if (view.phase == GamePhase.TOSS_FOR_FIRST) {
            TossForFirstOverlay(view = view)
        }

        if (view.phase == GamePhase.PLAYING && view.awaitingSuitChoice) {
            SuitPickerDialog(onSuitSelected = onChooseSuit)
        }

        if (view.phase == GamePhase.ROUND_OVER && view.roundResult != null) {
            RoundResultDialog(
                result = view.roundResult!!,
                isHost = isHost,
                onNextRound = onNextRound
            )
        }

        if (view.phase == GamePhase.GAME_OVER) {
            GameOverDialog(
                view = view,
                isHost = isHost,
                onPlayAgain = onPlayAgain,
                onExitToMenu = onExitToMenu
            )
        }
    }
}
