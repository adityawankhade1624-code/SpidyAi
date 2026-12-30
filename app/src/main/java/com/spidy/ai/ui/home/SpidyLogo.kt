package com.spidy.ai.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spidy.ai.ui.theme.NeonBlue
import com.spidy.ai.ui.theme.NeonPurple

@Composable
fun SpidyLogo(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "spidy_glow")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(modifier = modifier.size(180.dp).scale(pulse), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(180.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonBlue.copy(alpha = 0.45f), NeonPurple.copy(alpha = 0.2f), Color.Transparent)
                ),
                radius = size.minDimension / 2
            )
            drawCircle(
                color = NeonBlue,
                radius = size.minDimension / 3,
                style = Stroke(width = 4.dp.toPx())
            )
        }
        Text(
            text = "SPIDY",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = NeonBlue
        )
    }
}
