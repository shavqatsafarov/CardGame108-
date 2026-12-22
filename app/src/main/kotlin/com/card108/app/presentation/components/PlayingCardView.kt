package com.card108.app.presentation.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.Card
import com.card108.shared.model.Rank

@Composable
fun PlayingCardView(
    card: Card,
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 96.dp,
    isPlayable: Boolean = true,
    isSelected: Boolean = false,
    selectionOrder: Int? = null,
    isHighlightedDrawn: Boolean = false,
    dimUnplayable: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val lift by animateDpAsState(
        targetValue = if (isSelected) (-16).dp else if (isHighlightedDrawn) (-6).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "card_lift"
    )
    val inkColor = when {
        card.isJoker -> Color(0xFF7C3AED)
        card.suit.isRed -> Card108Colors.CardRed
        else -> Card108Colors.CardBlack
    }
    val borderColor = when {
        isSelected -> Card108Colors.GoldLight
        isHighlightedDrawn -> Card108Colors.Info
        isPlayable && !dimUnplayable -> Card108Colors.Success
        else -> Card108Colors.CardBorder
    }
    val borderWidth = when {
        isSelected -> 2.5.dp
        isHighlightedDrawn -> 2.5.dp
        isPlayable && !dimUnplayable -> 2.dp
        else -> 1.dp
    }

    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .offset(y = lift)
            .width(width)
            .height(height)
            .alpha(if (dimUnplayable && !isPlayable && !isSelected) 0.58f else 1f)
            .shadow(
                elevation = if (isSelected) 12.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = if (isSelected) Card108Colors.Gold else Color.Black
            )
            .clip(shape)
            .background(Card108Colors.CardIvory)
            .border(borderWidth, borderColor, shape)
            .let { mod ->
                if (onClick != null) mod.clickable(onClick = onClick) else mod
            }
            .padding(5.dp)
    ) {
        // Subtle crown tint for special cards
        if (card.isQueen || card.isKingOfSpades || card.isJoker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                if (card.isQueen) Card108Colors.Gold.copy(alpha = 0.14f)
                                else if (card.isKingOfSpades) Card108Colors.Danger.copy(alpha = 0.12f)
                                else Color(0xFF8B5CF6).copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Top-left index
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (card.isJoker) "J" else card.rank.labelRu,
                color = inkColor,
                fontSize = (width.value * 0.22f).sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = (width.value * 0.23f).sp
            )
            Text(
                text = card.suit.symbol,
                color = inkColor,
                fontSize = (width.value * 0.18f).sp,
                lineHeight = (width.value * 0.18f).sp
            )
        }

        // Center big emblem
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = card.suit.symbol,
                color = inkColor,
                fontSize = (width.value * 0.42f).sp,
                fontWeight = FontWeight.Bold
            )
            if (card.rank == Rank.QUEEN || card.isKingOfSpades || card.isJoker) {
                Text(
                    text = when {
                        card.isQueen -> "-30"
                        card.isKingOfSpades -> "+4"
                        else -> "WILD"
                    },
                    color = inkColor.copy(alpha = 0.85f),
                    fontSize = (width.value * 0.13f).sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Bottom-right index (mirrored small)
        Text(
            text = if (card.isJoker) "★" else card.rank.labelRu,
            color = inkColor.copy(alpha = 0.7f),
            fontSize = (width.value * 0.17f).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomEnd)
        )

        // Multi-discard selection order badge
        if (selectionOrder != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Card108Colors.Gold)
                    .border(1.dp, Color.Black, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = selectionOrder.toString(),
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 96.dp,
    glow: Boolean = false,
    countBadge: Int? = null,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(if (glow) 12.dp else 4.dp, shape, spotColor = Card108Colors.Gold)
            .clip(shape)
            .background(Card108Colors.CardIvory)
            .border(
                width = if (glow) 2.5.dp else 1.dp,
                color = if (glow) Card108Colors.GoldLight else Card108Colors.CardBorder,
                shape = shape
            )
            .let { mod -> if (onClick != null) mod.clickable(onClick = onClick) else mod }
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = Card108Colors.CardBackOuter,
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = Card108Colors.Gold.copy(alpha = 0.65f),
                topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )
            // Center diamond motif
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawCircle(
                color = Card108Colors.CardBackInner,
                radius = size.minDimension * 0.28f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Card108Colors.Gold.copy(alpha = 0.55f),
                radius = size.minDimension * 0.28f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        if (countBadge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Card108Colors.Gold, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = countBadge.toString(),
                    color = Card108Colors.GoldLight,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
