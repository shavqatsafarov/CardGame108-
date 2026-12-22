package com.card108.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.card108.app.presentation.theme.Card108Colors

@Composable
fun FeltBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Card108Colors.FeltLight,
                        Card108Colors.FeltMid,
                        Card108Colors.FeltDark
                    ),
                    radius = 1200f
                )
            ),
        content = content
    )
}
