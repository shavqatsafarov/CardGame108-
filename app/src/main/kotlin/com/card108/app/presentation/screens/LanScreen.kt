package com.card108.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.presentation.components.FeltBackground
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.protocol.LanRoomAnnouncement

@Composable
fun LanScreen(
    rooms: List<LanRoomAnnouncement>,
    isScanning: Boolean,
    onHostGame: () -> Unit,
    onJoinRoom: (LanRoomAnnouncement) -> Unit,
    onJoinManualIp: (String) -> Unit,
    onRefreshScan: () -> Unit,
    onBack: () -> Unit
) {
    var manualIp by remember { mutableStateOf("") }

    FeltBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(20.dp)
        ) {
            ScreenHeader(
                title = "Локальная сеть (Wi-Fi)",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = onRefreshScan) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = Card108Colors.GoldLight)
                    }
                }
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onHostGame,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Card108Colors.Gold,
                    contentColor = Color(0xFF1A1405)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Создать игру (Хост)", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Card108Colors.GoldLight, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Найденные столы рядом (NSD + UDP)",
                    color = Card108Colors.GoldLight,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                if (isScanning) {
                    CircularProgressIndicator(
                        color = Card108Colors.GoldLight,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (rooms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Card108Colors.SurfaceGlass)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📡", fontSize = 36.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Поиск игр в вашей Wi-Fi сети...",
                            color = Card108Colors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Подключите все устройства к одному Wi-Fi или точке доступа телефона",
                            color = Card108Colors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(rooms, key = { "${it.hostIp}:${it.port}" }) { room ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Card108Colors.SurfaceCard)
                                .border(1.dp, Card108Colors.Gold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                .clickable(enabled = !room.inProgress && room.playerCount < room.maxPlayers) {
                                    onJoinRoom(room)
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.roomName,
                                    color = Card108Colors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${room.hostIp}:${room.port} • ${room.deckSize.labelRu}",
                                    color = Card108Colors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${room.playerCount}/${room.maxPlayers}",
                                    color = Card108Colors.GoldLight,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (room.inProgress) "Идёт игра" else "Войти",
                                    color = if (room.inProgress) Card108Colors.Warning else Card108Colors.Success,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            SettingsCard(title = "Подключение по IP (если роутер блокирует поиск)") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it },
                        placeholder = { Text("192.168.1.42", color = Card108Colors.TextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Card108Colors.Gold,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedTextColor = Card108Colors.TextPrimary,
                            unfocusedTextColor = Card108Colors.TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onJoinManualIp(manualIp) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Card108Colors.FeltLight,
                            contentColor = Card108Colors.TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Войти", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
