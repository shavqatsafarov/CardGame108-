package com.card108.app.presentation.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.presentation.components.FeltBackground
import com.card108.app.presentation.components.PlayingCardView
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.Card
import com.card108.shared.model.Rank
import com.card108.shared.model.Suit

@Composable
fun MainMenuScreen(
    playerName: String,
    onPlayerNameChange: (String) -> Unit,
    onOfflineClick: () -> Unit,
    onLanClick: () -> Unit,
    onOnlineClick: () -> Unit,
    onRulesClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "float")
    val sway by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway"
    )

    FeltBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // Animated fanned hero cards
            Box(
                modifier = Modifier.height(124.dp),
                contentAlignment = Alignment.Center
            ) {
                PlayingCardView(
                    card = Card("m1", Suit.SPADES, Rank.ACE),
                    width = 64.dp,
                    height = 92.dp,
                    isPlayable = false,
                    modifier = Modifier
                        .offset(x = (-42).dp, y = 6.dp)
                        .rotate(-18f + sway * 0.4f)
                )
                PlayingCardView(
                    card = Card("m2", Suit.HEARTS, Rank.QUEEN),
                    width = 70.dp,
                    height = 100.dp,
                    isPlayable = true,
                    modifier = Modifier
                        .offset(y = (-4).dp)
                        .rotate(sway * 0.35f)
                )
                PlayingCardView(
                    card = Card("m3", Suit.DIAMONDS, Rank.SEVEN),
                    width = 64.dp,
                    height = 92.dp,
                    isPlayable = false,
                    modifier = Modifier
                        .offset(x = 42.dp, y = 6.dp)
                        .rotate(18f - sway * 0.4f)
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "108",
                color = Card108Colors.GoldLight,
                fontSize = 62.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp
            )
            Text(
                text = "КЛАССИЧЕСКАЯ КАРТОЧНАЯ ИГРА",
                color = Card108Colors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )

            Spacer(Modifier.height(24.dp))

            // Editable player nickname
            OutlinedTextField(
                value = playerName,
                onValueChange = onPlayerNameChange,
                label = { Text("Ваше имя", color = Card108Colors.TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Card108Colors.Gold,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    focusedTextColor = Card108Colors.TextPrimary,
                    unfocusedTextColor = Card108Colors.TextPrimary,
                    cursorColor = Card108Colors.GoldLight,
                    focusedContainerColor = Card108Colors.SurfaceGlass,
                    unfocusedContainerColor = Card108Colors.SurfaceGlass
                ),
                leadingIcon = {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = Card108Colors.Gold)
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))

            MenuButton(
                title = "Одиночная игра",
                subtitle = "Против 1–3 ИИ-ботов без интернета",
                icon = Icons.Rounded.Person,
                isPrimary = true,
                onClick = onOfflineClick
            )
            Spacer(Modifier.height(12.dp))
            MenuButton(
                title = "Локальная сеть (Wi-Fi)",
                subtitle = "Автопоиск столов по Wi-Fi и точке доступа",
                icon = Icons.Rounded.Wifi,
                isPrimary = false,
                onClick = onLanClick
            )
            Spacer(Modifier.height(12.dp))
            MenuButton(
                title = "Игра по интернету",
                subtitle = "Комнаты по коду и быстрый матч",
                icon = Icons.Rounded.Public,
                isPrimary = false,
                onClick = onOnlineClick
            )
            Spacer(Modifier.height(12.dp))
            MenuButton(
                title = "Правила",
                subtitle = "Спецкарты, подсчёт очков и правило «108»",
                icon = Icons.Rounded.Book,
                isPrimary = false,
                onClick = onRulesClick
            )

            Spacer(Modifier.weight(1f))
            Text(
                text = "Версия 1.0 • Ktor WebSockets + Jetpack Compose",
                color = Card108Colors.TextSecondary.copy(alpha = 0.6f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun MenuButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val bgBrush = if (isPrimary) {
        Brush.horizontalGradient(listOf(Card108Colors.Gold, Card108Colors.GoldLight))
    } else {
        Brush.horizontalGradient(listOf(Card108Colors.SurfaceCard, Card108Colors.SurfaceElevated))
    }
    val textColor = if (isPrimary) Color(0xFF1B1404) else Card108Colors.TextPrimary
    val subColor = if (isPrimary) Color(0xFF3E300B) else Card108Colors.TextSecondary

    Surface(
        onClick = onClick,
        shape = shape,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (isPrimary) Card108Colors.GoldLight else Card108Colors.Gold.copy(alpha = 0.35f),
                shape = shape
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isPrimary) Color.Black.copy(alpha = 0.12f)
                        else Card108Colors.Gold.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isPrimary) Color(0xFF1B1404) else Card108Colors.GoldLight
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = textColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = subtitle,
                    color = subColor,
                    fontSize = 12.sp
                )
            }
        }
    }
}
