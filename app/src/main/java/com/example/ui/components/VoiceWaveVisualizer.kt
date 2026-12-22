package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HanaCyan
import com.example.ui.theme.HanaRed
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceWaveVisualizer(
    isActive: Boolean,
    audioLevel: Float,
    isSpeaking: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "voice_wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing)
        ),
        label = "wave_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        val barCount = 28
        val midY = size.height / 2f
        val spacing = size.width / (barCount + 1)

        for (i in 0 until barCount) {
            val x = spacing * (i + 1)
            val norm = i.toFloat() / (barCount - 1)
            val centerFactor = 1f - abs(norm - 0.5f) * 1.85f
            val dynamicAmp = if (isActive) {
                val base = if (isSpeaking) 0.55f else (0.25f + audioLevel * 0.75f)
                val wave = abs(sin(phase * 1.8f + i * 0.55f))
                (midY * 0.88f) * (0.18f + 0.82f * wave * base) * centerFactor.coerceAtLeast(0.18f)
            } else {
                2.5.dp.toPx() * (0.6f + 0.4f * centerFactor)
            }

            val barColor = if (norm < 0.5f) HanaCyan else HanaRed
            drawLine(
                color = barColor.copy(alpha = if (isActive) 0.92f else 0.3f),
                start = Offset(x, midY - dynamicAmp),
                end = Offset(x, midY + dynamicAmp),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
