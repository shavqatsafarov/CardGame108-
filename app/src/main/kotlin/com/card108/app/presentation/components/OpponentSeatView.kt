package com.card108.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.EmojiEvent
import com.card108.shared.model.PublicPlayerState

@Composable
fun OpponentSeatView(
    playerState: PublicPlayerState,
    timerSecondsLeft: Int,
    maxTimerSeconds: Int,
    activeEmoji: EmojiEvent?,
    modifier: Modifier = Modifier
) {
    val info = playerState.info
    val avatarColor = Card108Colors.AvatarPalette[info.avatarColorIndex % Card108Colors.AvatarPalette.size]
    val isTurn = playerState.isCurrentTurn
    val progress = (timerSecondsLeft.toFloat() / maxTimerSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val scoreColor = when {
        info.isEliminated -> Card108Colors.Danger
        info.totalScore >= 85 -> Card108Colors.Danger
        info.totalScore >= 60 -> Card108Colors.Warning
        info.totalScore < 0 -> Card108Colors.Success
        else -> Card108Colors.TextPrimary
    }

    Box(
        modifier = modifier
            .alpha(if (info.isEliminated) 0.45f else 1f)
            .widthIn(min = 90.dp, max = 114.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (isTurn) Card108Colors.SurfaceElevated.copy(alpha = 0.95f)
                    else Card108Colors.SurfaceGlass
                )
                .border(
                    width = if (isTurn) 1.5.dp else 1.dp,
                    color = if (isTurn) Card108Colors.Gold else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // Avatar with turn timer arc
            Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isTurn) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.2f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawArc(
                            color = if (timerSecondsLeft <= 7) Card108Colors.Danger else Card108Colors.Gold,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(avatarColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = info.name.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
                // Status dot
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                info.isEliminated -> Color.Gray
                                info.isBot -> Card108Colors.Info
                                !info.isConnected || info.isAiTakeover -> Card108Colors.Warning
                                else -> Card108Colors.Success
                            }
                        )
                        .border(1.dp, Card108Colors.FeltDark, CircleShape)
                )
            }

            Spacer(Modifier.height(3.dp))
            Text(
                text = info.name,
                color = Card108Colors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                // Card count pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Card108Colors.CardBackOuter)
                        .border(0.8.dp, Card108Colors.Gold.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "🃏 ${playerState.cardCount}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                // Score pill
                Text(
                    text = if (info.isEliminated) "ВЫБ." else "${info.totalScore}",
                    color = scoreColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (info.isAiTakeover && !info.isBot && !info.isEliminated) {
                Text(
                    text = "ИИ-замена",
                    color = Card108Colors.Warning,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Floating emoji bubble
        AnimatedVisibility(
            visible = activeEmoji != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 10.dp, y = (-10).dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Card108Colors.Gold, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(text = activeEmoji?.emoji.orEmpty(), fontSize = 18.sp)
            }
        }
    }
}
