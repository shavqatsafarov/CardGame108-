package com.card108.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card108.app.presentation.components.FeltBackground
import com.card108.app.presentation.theme.Card108Colors

@Composable
fun OnlineScreen(
    serverUrl: String,
    roomCodeInput: String,
    onServerUrlChange: (String) -> Unit,
    onRoomCodeChange: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinByCode: () -> Unit,
    onQuickMatch: () -> Unit,
    onBack: () -> Unit
) {
    var showServerSettings by remember { mutableStateOf(serverUrl.contains("YOUR_VPS_IP")) }

    FeltBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(20.dp)
        ) {
            ScreenHeader(
                title = "Игра по интернету",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { showServerSettings = !showServerSettings }) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Сервер",
                            tint = Card108Colors.GoldLight
                        )
                    }
                }
            )

            Spacer(Modifier.height(16.dp))

            if (showServerSettings) {
                SettingsCard(title = "Адрес сервера (Ktor WebSockets VPS)") {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = onServerUrlChange,
                        placeholder = { Text("ws://1.2.3.4:8080/ws", color = Card108Colors.TextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Card108Colors.Gold,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedTextColor = Card108Colors.TextPrimary,
                            unfocusedTextColor = Card108Colors.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Укажите адрес вашего VPS (инструкция в файле SERVER_DEPLOY.md). Можно указать wss://домен/ws.",
                        color = Card108Colors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            Button(
                onClick = onQuickMatch,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Card108Colors.Gold,
                    contentColor = Color(0xFF1A1405)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Быстрый матч (Matchmaking)", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onCreateRoom,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Card108Colors.GoldLight),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Создать приватную комнату", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(20.dp))

            SettingsCard(title = "Войти по 6-значному коду") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = onRoomCodeChange,
                        placeholder = { Text("482910", color = Card108Colors.TextSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        leadingIcon = {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = Card108Colors.Gold)
                        },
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
                        onClick = onJoinByCode,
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

            Spacer(Modifier.weight(1f))
            Text(
                text = "Таймер хода 30 сек. При отключении ИИ временно заменит вас до переподключения.",
                color = Card108Colors.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}
