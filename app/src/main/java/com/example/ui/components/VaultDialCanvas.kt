package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.MidnightClock
import com.example.ui.theme.AmberFlare
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ShieldCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VaultDialCanvas(
    isArmed: Boolean,
    isOpenWindow: Boolean,
    countdownMillis: Long,
    progressFraction: Float,
    subtitleText: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "vault_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val activeAccent = when {
        isArmed -> AmberFlare
        isOpenWindow -> ShieldCyan
        else -> EmeraldReady
    }
    val badgeText = when {
        isArmed -> "LOCKED"
        isOpenWindow -> "OPEN WINDOW"
        else -> "READY"
    }
    val badgeIcon = when {
        isArmed -> Icons.Filled.Lock
        isOpenWindow -> Icons.Filled.Schedule
        else -> Icons.Filled.LockOpen
    }

    val formattedTime = MidnightClock.formatCountdown(countdownMillis)
    val dialDescription = "$badgeText, $formattedTime, $subtitleText"

    Box(
        modifier = modifier
            .widthIn(max = 280.dp)
            .aspectRatio(1f)
            .semantics { contentDescription = dialDescription },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = minDim * 0.46f
            val ringStroke = minDim * 0.042f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = if (isArmed || isOpenWindow) pulseAlpha else 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.50f
                ),
                radius = minDim * 0.50f,
                center = center
            )

            drawCircle(
                color = ObsidianSurface,
                radius = outerRadius - ringStroke * 0.9f,
                center = center
            )

            for (i in 0 until 24) {
                val angleRad = ((i * 15.0) - 90.0) * (PI / 180.0)
                val isQuarter = i % 6 == 0
                val isMidnightZenith = i == 0
                val tickOuter = outerRadius + ringStroke * 0.72f
                val tickInner = tickOuter - if (isMidnightZenith) 12.dp.toPx() else if (isQuarter) 8.dp.toPx() else 4.dp.toPx()

                val start = Offset(
                    x = center.x + (tickInner * cos(angleRad)).toFloat(),
                    y = center.y + (tickInner * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (tickOuter * cos(angleRad)).toFloat(),
                    y = center.y + (tickOuter * sin(angleRad)).toFloat()
                )

                drawLine(
                    color = when {
                        isMidnightZenith -> activeAccent
                        isQuarter -> ObsidianBorder.copy(alpha = 0.95f)
                        else -> ObsidianBorder.copy(alpha = 0.45f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = if (isMidnightZenith) 3.dp.toPx() else if (isQuarter) 2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val arcTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
            val arcSize = Size(outerRadius * 2f, outerRadius * 2f)
            drawArc(
                color = ObsidianBorder.copy(alpha = 0.55f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = ringStroke, cap = StrokeCap.Round)
            )

            val sweepAngle = if (isArmed || isOpenWindow) {
                ((1f - progressFraction).coerceIn(0.04f, 1f)) * 360f
            } else {
                360f
            }
            val arcBrush = when {
                isArmed -> Brush.sweepGradient(
                    colors = listOf(AmberGlow, AmberFlare, CrimsonLock, AmberGlow),
                    center = center
                )
                isOpenWindow -> Brush.sweepGradient(
                    colors = listOf(ShieldCyan.copy(alpha = 0.35f), ShieldCyan, EmeraldReady, ShieldCyan.copy(alpha = 0.35f)),
                    center = center
                )
                else -> Brush.sweepGradient(
                    colors = listOf(
                        EmeraldReady.copy(alpha = 0.25f),
                        EmeraldReady.copy(alpha = 0.75f),
                        EmeraldReady.copy(alpha = 0.25f)
                    ),
                    center = center
                )
            }

            drawArc(
                brush = arcBrush,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = ringStroke, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Surface(
                color = activeAccent.copy(alpha = 0.16f),
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = activeAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = formattedTime,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitleText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
