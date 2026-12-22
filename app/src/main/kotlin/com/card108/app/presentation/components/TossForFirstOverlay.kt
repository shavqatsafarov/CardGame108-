package com.card108.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.PlayerViewState

@Composable
fun TossForFirstOverlay(
    view: PlayerViewState,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val steps = view.tossSteps
    val winner = view.tossWinnerId?.let { id ->
        view.players.firstOrNull { it.info.id == id }?.info
    }

    LaunchedEffect(steps.size) {
        if (steps.isNotEmpty()) {
            listState.animateScrollToItem(steps.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Card108Colors.SurfaceCard)
                .border(2.dp, Card108Colors.Gold, RoundedCornerShape(24.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ЖЕРЕБЬЁВКА ПЕРВОГО ХОДА",
                color = Card108Colors.GoldLight,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Открываем по одной карте по кругу до первого Туза (Т)",
                color = Card108Colors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            if (steps.isEmpty()) {
                CardBackView(width = 72.dp, height = 104.dp, glow = true)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Перетасовываем колоду...",
                    color = Card108Colors.TextPrimary,
                    fontSize = 14.sp
                )
            } else {
                LazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(steps, key = { it.stepIndex }) { step ->
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + scaleIn(spring(dampingRatio = 0.6f))
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (step.isWinnerAce) Card108Colors.Gold.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = 0.05f)
                                    )
                                    .border(
                                        width = if (step.isWinnerAce) 2.dp else 1.dp,
                                        color = if (step.isWinnerAce) Card108Colors.GoldLight else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = step.playerName,
                                    color = if (step.isWinnerAce) Card108Colors.GoldLight else Card108Colors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Spacer(Modifier.height(6.dp))
                                PlayingCardView(
                                    card = step.card,
                                    width = 66.dp,
                                    height = 94.dp,
                                    isPlayable = step.isWinnerAce,
                                    dimUnplayable = false
                                )
                            }
                        }
                    }
                }
            }

            if (winner != null) {
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Card108Colors.Gold)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "👑 Первым ходит: ${winner.name}!",
                        color = Color(0xFF1A1405),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Карты возвращаются в колоду и сдаётся по 5 карт...",
                    color = Card108Colors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}
