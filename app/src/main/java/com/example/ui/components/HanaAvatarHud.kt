package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AnimationIntensity
import com.example.domain.HanaAvatarState
import com.example.ui.theme.HanaCyan
import com.example.ui.theme.HanaGold
import com.example.ui.theme.HanaRed
import com.example.ui.theme.HanaVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HanaAvatarHud(
    state: HanaAvatarState,
    audioLevel: Float,
    animationIntensity: AnimationIntensity,
    onAvatarTap: () -> Unit,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 228.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "avatar_press_scale"
    )

    val intensity = animationIntensity.multiplier
    val infinite = rememberInfiniteTransition(label = "hana_hud_anim")

    val slowPulse by infinite.animateFloat(
        initialValue = 0.0f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    HanaAvatarState.EXCITED -> 700
                    HanaAvatarState.LISTENING -> 1100
                    HanaAvatarState.THINKING -> 1000
                    HanaAvatarState.SPEAKING -> 650
                    HanaAvatarState.ERROR -> 550
                    HanaAvatarState.SLEEPING -> 3800
                    else -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hud_pulse"
    )

    val rotationCw by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    HanaAvatarState.EXCITED -> 3200
                    HanaAvatarState.THINKING -> 3600
                    HanaAvatarState.LISTENING -> 6000
                    HanaAvatarState.SLEEPING -> 22000
                    else -> 12000
                },
                easing = LinearEasing
            )
        ),
        label = "hud_rot_cw"
    )

    val scanProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hud_scan"
    )

    val primaryGlow by animateColorAsState(
        targetValue = when (state) {
            HanaAvatarState.LISTENING -> HanaCyan
            HanaAvatarState.THINKING -> HanaCyan
            HanaAvatarState.SPEAKING -> HanaCyan
            HanaAvatarState.HAPPY -> HanaGold
            HanaAvatarState.EXCITED -> HanaCyan
            HanaAvatarState.SLEEPING -> Color(0xFF28557A)
            HanaAvatarState.ERROR -> HanaRed
            HanaAvatarState.IDLE -> HanaCyan
        },
        animationSpec = tween(420),
        label = "primary_glow"
    )

    val secondaryGlow by animateColorAsState(
        targetValue = when (state) {
            HanaAvatarState.LISTENING -> Color(0xFF0091FF)
            HanaAvatarState.THINKING -> HanaRed
            HanaAvatarState.SPEAKING -> HanaRed
            HanaAvatarState.HAPPY -> HanaCyan
            HanaAvatarState.EXCITED -> HanaRed
            HanaAvatarState.SLEEPING -> Color(0xFF421C2F)
            HanaAvatarState.ERROR -> Color(0xFFFF6B6B)
            HanaAvatarState.IDLE -> HanaRed
        },
        animationSpec = tween(420),
        label = "secondary_glow"
    )

    val targetAvatarAlpha by animateFloatAsState(
        targetValue = if (state == HanaAvatarState.SLEEPING) 0.52f else 1.0f,
        animationSpec = tween(550),
        label = "avatar_alpha"
    )

    val breathScale = 1f + (slowPulse - 0.5f) * (
        when (state) {
            HanaAvatarState.EXCITED -> 0.06f
            HanaAvatarState.SPEAKING -> 0.03f + audioLevel * 0.04f
            HanaAvatarState.LISTENING -> 0.02f + audioLevel * 0.05f
            HanaAvatarState.SLEEPING -> 0.025f
            else -> 0.015f
        } * intensity
    )

    Box(
        modifier = modifier
            .size(avatarSize)
            .scale(pressScale)
            .testTag("hana_avatar_hud")
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onAvatarTap
            ),
        contentAlignment = Alignment.Center
    ) {
        // Outer Holographic Energy Rings & State VFX Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            val baseRingR = maxR * 0.87f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = (0.28f + 0.18f * slowPulse) * intensity),
                        secondaryGlow.copy(alpha = 0.14f * intensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // Listening sonar ripple waves
            if (state == HanaAvatarState.LISTENING || state == HanaAvatarState.EXCITED) {
                val waveCount = if (state == HanaAvatarState.EXCITED) 3 else 2
                for (i in 0 until waveCount) {
                    val phase = ((slowPulse + i * (1f / waveCount)) % 1f)
                    val radius = baseRingR + (maxR - baseRingR) * phase + (audioLevel * 12f * intensity)
                    drawCircle(
                        color = (if (i % 2 == 0) primaryGlow else secondaryGlow).copy(
                            alpha = (1f - phase) * 0.55f * intensity
                        ),
                        radius = radius,
                        center = center,
                        style = Stroke(width = (2.5f - phase * 1.5f).dp.toPx())
                    )
                }
            }

            // Counter-rotating dual segmented energy rings
            rotate(degrees = rotationCw) {
                val arcSize = Size(baseRingR * 2f, baseRingR * 2f)
                val topLeft = Offset(center.x - baseRingR, center.y - baseRingR)
                val strokeW = (if (state == HanaAvatarState.THINKING || state == HanaAvatarState.EXCITED) 3.4.dp else 2.2.dp).toPx()
                drawArc(
                    color = primaryGlow.copy(alpha = 0.85f),
                    startAngle = 0f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    color = secondaryGlow.copy(alpha = 0.85f),
                    startAngle = 180f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            // Inner counter-rotating reticle ticks
            val innerR = maxR * 0.79f
            rotate(degrees = -rotationCw * 1.4f) {
                val arcSize = Size(innerR * 2f, innerR * 2f)
                val topLeft = Offset(center.x - innerR, center.y - innerR)
                val tickCount = if (state == HanaAvatarState.THINKING) 24 else 16
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360f / tickCount)) * (PI / 180f)
                    val len = if (i % 4 == 0) 8.dp.toPx() else 4.dp.toPx()
                    val rStart = innerR - len * 0.4f
                    val rEnd = innerR + len * 0.6f
                    val color = if (i < tickCount / 2) primaryGlow else secondaryGlow
                    drawLine(
                        color = color.copy(alpha = (0.35f + 0.3f * slowPulse) * (if (state == HanaAvatarState.SLEEPING) 0.4f else 1f)),
                        start = Offset(
                            center.x + (rStart * cos(angleRad)).toFloat(),
                            center.y + (rStart * sin(angleRad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (rEnd * cos(angleRad)).toFloat(),
                            center.y + (rEnd * sin(angleRad)).toFloat()
                        ),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                if (state == HanaAvatarState.ERROR) {
                    drawArc(
                        color = HanaRed.copy(alpha = 0.5f + 0.4f * slowPulse),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }

            // Happy / Excited orbital spark nodes
            if (state == HanaAvatarState.HAPPY || state == HanaAvatarState.EXCITED) {
                val orbs = 6
                for (i in 0 until orbs) {
                    val ang = ((rotationCw * (if (state == HanaAvatarState.EXCITED) 1.6f else 0.7f)) + i * (360f / orbs)) * (PI / 180f)
                    val dist = baseRingR + 6.dp.toPx()
                    drawCircle(
                        color = if (i % 2 == 0) primaryGlow else secondaryGlow,
                        radius = (3.dp + 1.8.dp * slowPulse).toPx(),
                        center = Offset(
                            center.x + (dist * cos(ang)).toFloat(),
                            center.y + (dist * sin(ang)).toFloat()
                        )
                    )
                }
            }
        }

        // Core Robotic Face Avatar Portrait
        Box(
            modifier = Modifier
                .size(avatarSize * 0.72f)
                .scale(breathScale)
                .clip(CircleShape)
                .background(HanaVoid)
                .border(
                    width = 1.8.dp,
                    brush = Brush.sweepGradient(
                        listOf(primaryGlow, secondaryGlow, primaryGlow)
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hana_avatar),
                contentDescription = stringResource(R.string.cd_hana_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(targetAvatarAlpha)
            )

            // Holographic VFX Overlay inside the circular portrait
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Listening horizontal scanning laser
                if (state == HanaAvatarState.LISTENING || state == HanaAvatarState.THINKING) {
                    val yPos = size.height * scanProgress
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, primaryGlow.copy(alpha = 0.85f), Color.Transparent)
                        ),
                        start = Offset(0f, yPos),
                        end = Offset(size.width, yPos),
                        strokeWidth = 2.5.dp.toPx()
                    )
                }

                // Speaking glowing mouth/voice energy wave overlay
                if (state == HanaAvatarState.SPEAKING) {
                    val waveY = size.height * 0.67f
                    val amp = (6.dp.toPx() + 10.dp.toPx() * (slowPulse * 0.6f + audioLevel * 0.4f)) * intensity
                    val bars = 9
                    val totalW = size.width * 0.34f
                    val startX = (size.width - totalW) / 2f
                    val step = totalW / (bars - 1)
                    for (i in 0 until bars) {
                        val centerWeight = 1f - kotlin.math.abs((i - (bars - 1) / 2f) / ((bars - 1) / 2f))
                        val h = amp * (0.35f + 0.65f * centerWeight) * (0.5f + 0.5f * kotlin.math.abs(sin(rotationCw * 0.12f + i)))
                        drawLine(
                            color = if (i < bars / 2) HanaCyan.copy(alpha = 0.9f) else HanaRed.copy(alpha = 0.9f),
                            start = Offset(startX + i * step, waveY - h),
                            end = Offset(startX + i * step, waveY + h),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Error subtle red vignette pulse
                if (state == HanaAvatarState.ERROR) {
                    drawRect(
                        color = HanaRed.copy(alpha = (0.14f + 0.16f * slowPulse))
                    )
                }

                // Happy golden luminous sheen
                if (state == HanaAvatarState.HAPPY) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(HanaGold.copy(alpha = 0.16f * slowPulse), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.45f),
                            radius = size.minDimension * 0.55f
                        )
                    )
                }
            }
        }

        // State Status Pill overlapping bottom rim
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                Brush.horizontalGradient(listOf(primaryGlow, secondaryGlow))
            ),
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(primaryGlow)
                )
                Text(
                    text = state.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
