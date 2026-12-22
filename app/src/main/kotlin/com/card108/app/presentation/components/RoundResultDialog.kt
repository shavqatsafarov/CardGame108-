package com.card108.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.PenaltyType
import com.card108.shared.model.RoundResult

@Composable
fun RoundResultDialog(
    result: RoundResult,
    isHost: Boolean,
    onNextRound: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Card108Colors.SurfaceCard)
                .border(2.dp, Card108Colors.Gold, RoundedCornerShape(22.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ИТОГИ РАУНДА ${result.roundNumber}",
                color = Card108Colors.GoldLight,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "👑 Победитель: ${result.winnerName} (ходит первым дальше)",
                color = Card108Colors.Success,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            if (result.endingPenaltyCards > 0 && result.endingPenaltyTargetName != null) {
                Spacer(Modifier.height(8.dp))
                val label = when (result.endingPenaltyType) {
                    PenaltyType.SIX -> "6"
                    PenaltyType.SEVEN -> "7"
                    PenaltyType.KING_SPADES -> "Король пик"
                    else -> "штраф"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Card108Colors.Danger.copy(alpha = 0.2f))
                        .border(1.dp, Card108Colors.Danger.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Добор в конце ($label): ${result.endingPenaltyTargetName} получил(а) +${result.endingPenaltyCards} карт(ы)",
                        color = Color(0xFFFFB4B4),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp)
            ) {
                items(result.scores) { sc ->
                    val bg = if (sc.isRoundWinner) {
                        Card108Colors.Gold.copy(alpha = 0.16f)
                    } else if (sc.eliminatedNow || sc.isAlreadyEliminated) {
                        Card108Colors.Danger.copy(alpha = 0.12f)
                    } else {
                        Color.White.copy(alpha = 0.05f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .border(
                                1.dp,
                                if (sc.isRoundWinner) Card108Colors.Gold.copy(alpha = 0.6f)
                                else Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (sc.isRoundWinner) {
                                    Text("👑 ", fontSize = 14.sp)
                                }
                                Text(
                                    text = sc.playerName,
                                    color = Card108Colors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val note = when {
                                sc.isAlreadyEliminated -> "Выбыл ранее"
                                sc.finishedWithQueen -> "Финиш Дамой: -30 очков!"
                                sc.isRoundWinner -> "0 карт на руках"
                                sc.cardsLeft.isEmpty() -> ""
                                else -> "Карты: " + sc.cardsLeft.joinToString(" ") { it.displayText }
                            }
                            if (note.isNotBlank()) {
                                Text(
                                    text = note,
                                    color = if (sc.finishedWithQueen) Card108Colors.Success else Card108Colors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (sc.halvedBy108) {
                                Text(
                                    text = "⚡ Правило «108»: ${sc.rawNewTotal} → ${sc.finalTotal}!",
                                    color = Card108Colors.GoldLight,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (sc.eliminatedNow) {
                                Text(
                                    text = "✖ Превышено 108 — выбывает!",
                                    color = Card108Colors.Danger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Column(horizontalAlignment = Alignment.End) {
                            val deltaStr = when {
                                sc.isAlreadyEliminated -> "—"
                                sc.roundDelta > 0 -> "+${sc.roundDelta}"
                                else -> "${sc.roundDelta}"
                            }
                            Text(
                                text = deltaStr,
                                color = when {
                                    sc.roundDelta < 0 -> Card108Colors.Success
                                    sc.roundDelta == 0 -> Card108Colors.GoldLight
                                    else -> Color(0xFFFFB4B4)
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Всего: ${sc.finalTotal}",
                                color = Card108Colors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (isHost) {
                Button(
                    onClick = onNextRound,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Card108Colors.Gold,
                        contentColor = Color(0xFF1A1405)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Следующий раунд",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Text(
                    text = "Ожидание запуска следующего раунда хостом...",
                    color = Card108Colors.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
