package com.card108.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.card108.app.presentation.theme.Card108Colors
import com.card108.shared.model.Suit

@Composable
fun SuitPickerDialog(
    onSuitSelected: (Suit) -> Unit
) {
    val suits = listOf(Suit.SPADES, Suit.CLUBS, Suit.DIAMONDS, Suit.HEARTS)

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
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ВЫБЕРИТЕ МАСТЬ",
                color = Card108Colors.GoldLight,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (suit in suits.take(2)) {
                    SuitOptionButton(suit, Modifier.weight(1f)) { onSuitSelected(suit) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (suit in suits.drop(2)) {
                    SuitOptionButton(suit, Modifier.weight(1f)) { onSuitSelected(suit) }
                }
            }
        }
    }
}

@Composable
private fun SuitOptionButton(
    suit: Suit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val color = if (suit.isRed) Card108Colors.CardRed else Card108Colors.CardBlack
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Card108Colors.CardIvory)
            .border(2.dp, Card108Colors.Gold.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = suit.symbol, color = color, fontSize = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(text = suit.displayNameRu, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
