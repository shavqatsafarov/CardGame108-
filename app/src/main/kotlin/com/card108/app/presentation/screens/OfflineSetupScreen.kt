package com.card108.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.presentation.components.FeltBackground
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.DeckSize

@Composable
fun OfflineSetupScreen(
    botCount: Int,
    deckSize: DeckSize,
    kingOfSpadesEnabled: Boolean,
    onBotCountChange: (Int) -> Unit,
    onDeckSizeChange: (DeckSize) -> Unit,
    onKingOfSpadesChange: (Boolean) -> Unit,
    onStartGame: () -> Unit,
    onBack: () -> Unit
) {
    FeltBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(20.dp)
        ) {
            ScreenHeader(title = "Одиночная игра", onBack = onBack)

            Spacer(Modifier.height(22.dp))

            SettingsCard(title = "Количество ботов") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(1, 2, 3).forEach { count ->
                        SelectableChip(
                            label = "$count ${if (count == 1) "бот" else "бота"}",
                            selected = botCount == count,
                            modifier = Modifier.weight(1f),
                            onClick = { onBotCountChange(count) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Всего за столом: ${botCount + 1} игрока(ов)",
                    color = Card108Colors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            SettingsCard(title = "Колода") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DeckSize.entries.forEach { size ->
                        SelectableChip(
                            label = size.labelRu,
                            selected = deckSize == size,
                            modifier = Modifier.weight(1f),
                            onClick = { onDeckSizeChange(size) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (deckSize == DeckSize.DECK_36) {
                        "Карты от 6 до Туза (классика)"
                    } else {
                        "Карты от 2 до Туза + 2 Джокера"
                    },
                    color = Card108Colors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            SettingsCard(title = "Дополнительные правила") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Король пик (К♠)",
                            color = Card108Colors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Следующий берёт 4 карты без перевода",
                            color = Card108Colors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = kingOfSpadesEnabled,
                        onCheckedChange = onKingOfSpadesChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF1A1405),
                            checkedTrackColor = Card108Colors.Gold
                        )
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = onStartGame,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Card108Colors.Gold,
                    contentColor = Color(0xFF1A1405)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = "Начать игру",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Card108Colors.SurfaceGlass)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Назад",
                tint = Card108Colors.GoldLight
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = Card108Colors.GoldLight,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Card108Colors.SurfaceCard)
            .border(1.dp, Card108Colors.Gold.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Text(
            text = title,
            color = Card108Colors.GoldLight,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
fun SelectableChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Card108Colors.Gold else Card108Colors.SurfaceGlass)
            .border(
                1.dp,
                if (selected) Card108Colors.GoldLight else Color.White.copy(alpha = 0.18f),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF1A1405) else Card108Colors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
