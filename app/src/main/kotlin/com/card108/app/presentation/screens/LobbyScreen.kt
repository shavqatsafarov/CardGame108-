package com.card108.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.domain.repository.SessionConnectionState
import com.card108.app.presentation.components.FeltBackground
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.DeckSize
import com.card108.shared.model.PlayerViewState

@Composable
fun LobbyScreen(
    view: PlayerViewState?,
    connectionState: SessionConnectionState,
    onUpdateSettings: (DeckSize, Boolean) -> Unit,
    onAddBot: () -> Unit,
    onRemovePlayer: (String) -> Unit,
    onStartMatch: () -> Unit,
    onLeave: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val isHost = view?.players?.firstOrNull { it.info.id == view.selfPlayerId }?.info?.isHost == true

    FeltBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(20.dp)
        ) {
            ScreenHeader(title = "Лобби ожидания", onBack = onLeave)

            Spacer(Modifier.height(14.dp))

            // Room connection banner
            when (connectionState) {
                is SessionConnectionState.Connecting -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Card108Colors.SurfaceGlass)
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = Card108Colors.GoldLight,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text("Подключение к комнате...", color = Card108Colors.TextPrimary)
                        }
                    }
                }
                is SessionConnectionState.Connected -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Card108Colors.SurfaceCard)
                            .border(1.dp, Card108Colors.Gold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val title = if (connectionState.roomCode == "LAN") {
                                "Локальный стол (Wi-Fi)"
                            } else {
                                "Код комнаты: ${connectionState.roomCode}"
                            }
                            Text(
                                text = title,
                                color = Card108Colors.GoldLight,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (!connectionState.hostAddress.isNullOrBlank()) {
                                Text(
                                    text = connectionState.hostAddress,
                                    color = Card108Colors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        if (connectionState.roomCode != "LAN" && connectionState.roomCode != "OFFLINE") {
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(connectionState.roomCode)) }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать", tint = Card108Colors.GoldLight)
                            }
                        }
                    }
                }
                is SessionConnectionState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Card108Colors.Danger.copy(alpha = 0.25f))
                            .border(1.dp, Card108Colors.Danger, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text(connectionState.message, color = Color.White, fontSize = 14.sp)
                    }
                }
                is SessionConnectionState.Reconnecting -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Card108Colors.Warning.copy(alpha = 0.2f))
                            .padding(12.dp)
                    ) {
                        Text(
                            "Переподключение (попытка ${connectionState.attempt})...",
                            color = Card108Colors.GoldLight,
                            fontSize = 13.sp
                        )
                    }
                }
                SessionConnectionState.Disconnected -> Unit
            }

            Spacer(Modifier.height(16.dp))

            if (view != null) {
                SettingsCard(title = "Игроки (${view.players.size}/${view.settings.maxPlayers})") {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 220.dp)
                    ) {
                        items(view.players, key = { it.info.id }) { p ->
                            val info = p.info
                            val avatarColor = Card108Colors.AvatarPalette[info.avatarColorIndex % Card108Colors.AvatarPalette.size]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = info.name + if (info.id == view.selfPlayerId) " (вы)" else "",
                                        color = Card108Colors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val statusText = when {
                                        info.isHost -> "Хост • В сети"
                                        info.isBot -> "ИИ-бот"
                                        info.isConnected -> "В сети"
                                        else -> "Не в сети"
                                    }
                                    Text(
                                        text = statusText,
                                        color = when {
                                            info.isBot -> Card108Colors.Info
                                            info.isConnected -> Card108Colors.Success
                                            else -> Card108Colors.Warning
                                        },
                                        fontSize = 11.sp
                                    )
                                }
                                if (isHost && info.id != view.selfPlayerId) {
                                    IconButton(
                                        onClick = { onRemovePlayer(info.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Убрать", tint = Card108Colors.Danger)
                                    }
                                }
                            }
                        }
                    }

                    if (isHost && view.players.size < view.settings.maxPlayers) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onAddBot,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Card108Colors.GoldLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Добавить бота", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                SettingsCard(title = "Настройки стола") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DeckSize.entries.forEach { size ->
                            SelectableChip(
                                label = size.labelRu,
                                selected = view.settings.deckSize == size,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (isHost) onUpdateSettings(size, view.settings.kingOfSpadesEnabled)
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Король пик (К♠ +4)",
                                color = Card108Colors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Нельзя перевести, следующий берёт 4 карты",
                                color = Card108Colors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = view.settings.kingOfSpadesEnabled,
                            enabled = isHost,
                            onCheckedChange = { enabled ->
                                onUpdateSettings(view.settings.deckSize, enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF1A1405),
                                checkedTrackColor = Card108Colors.Gold
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            if (isHost && view != null) {
                Button(
                    onClick = onStartMatch,
                    enabled = view.players.size >= 2,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Card108Colors.Gold,
                        contentColor = Color(0xFF1A1405),
                        disabledContainerColor = Card108Colors.Gold.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = if (view.players.size < 2) "Добавьте ещё игрока или бота" else "Начать матч",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else if (view != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Card108Colors.SurfaceGlass)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ожидание старта игры хостом...",
                        color = Card108Colors.GoldLight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
