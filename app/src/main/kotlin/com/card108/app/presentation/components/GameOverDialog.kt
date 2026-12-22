package com.card108.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import com.card108.shared.model.PlayerViewState

@Composable
fun GameOverDialog(
    view: PlayerViewState,
    isHost: Boolean,
    onPlayAgain: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val winner = view.matchWinnerId?.let { id ->
        view.players.firstOrNull { it.info.id == id }?.info
    }
    val sorted = view.players.map { it.info }.sortedWith(
        compareBy<com.card108.shared.model.PlayerInfo> { it.isEliminated }.thenBy { it.totalScore }
    )

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Card108Colors.SurfaceCard)
                .border(2.5.dp, Card108Colors.GoldLight, RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "🏆", fontSize = 52.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "МАТЧ ОКОНЧЕН!",
                color = Card108Colors.GoldLight,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            if (winner != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Победитель: ${winner.name}",
                    color = Card108Colors.Success,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(16.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                sorted.forEachIndexed { idx, p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (idx == 0) Card108Colors.Gold.copy(alpha = 0.2f)
                                else Color.White.copy(alpha = 0.05f)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            color = Card108Colors.GoldLight,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.width(28.dp)
                        )
                        Text(
                            text = p.name,
                            color = Card108Colors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (p.isEliminated) "Выбыл (${p.totalScore})" else "${p.totalScore}",
                            color = if (p.isEliminated) Card108Colors.Danger else Card108Colors.GoldLight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            if (isHost) {
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Card108Colors.Gold,
                        contentColor = Color(0xFF1A1405)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Играть снова", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(
                onClick = onExitToMenu,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text("В главное меню", color = Card108Colors.TextPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
