package com.example.orbitong.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Text
import com.example.orbitong.presentation.theme.OrbitongColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OrbitalPillButton(
    label: String,
    scale: Float,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    primary: Boolean = false,
    focused: Boolean = false,
    accentColor: Color = OrbitongColors.OrbitalTeal,
    fontSizeSp: Float = 12f,
    onClick: () -> Unit,
) {
    val bgColor = when {
        primary -> accentColor
        focused -> OrbitongColors.TealSurfaceElevated
        else -> OrbitongColors.TealSurface
    }
    val borderColor = when {
        primary -> accentColor
        focused -> accentColor
        else -> OrbitongColors.TealBorderMuted
    }
    val borderWidth = if (focused && !primary) 1.5.dp else 1.dp
    val titleColor = if (primary) OrbitongColors.AmoledBlack else Color.White
    val subtitleColor = when {
        primary -> OrbitongColors.AmoledBlack.copy(alpha = 0.78f)
        focused -> accentColor
        else -> OrbitongColors.TextSecondaryTeal
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .background(bgColor, CircleShape)
            .border(borderWidth, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
    ) {
        Text(
            text = label,
            color = titleColor,
            fontSize = (fontSizeSp * scale).coerceIn(9.5f, 15f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            letterSpacing = 0.5.sp,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = subtitleColor,
                fontSize = (8.5f * scale).coerceIn(7.5f, 10f).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun Modifier.orbitalPerimeterRing(
    ringColor: Color = OrbitongColors.TealBorderMuted.copy(alpha = 0.75f),
    tickColor: Color = OrbitongColors.DeepNeonTeal.copy(alpha = 0.45f),
    highlightStartAngle: Float? = null,
    highlightSweepAngle: Float = 52f,
    highlightColor: Color = OrbitongColors.OrbitalTeal,
    insetDp: Dp = 3.dp,
): Modifier = drawBehind {
    val inset = insetDp.toPx()
    val radius = ((minOf(size.width, size.height) / 2f) - inset).coerceAtLeast(1f)
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseStroke = 1.dp.toPx()

    drawCircle(
        color = ringColor,
        radius = radius,
        center = center,
        style = Stroke(width = baseStroke)
    )

    // Cardinal micro-ticks at 12, 3, 6, 9 o'clock hugging the circular watch bezel
    val tickInner = (radius - 3.dp.toPx()).coerceAtLeast(1f)
    val tickOuter = (radius + 1.dp.toPx())
    val tickStroke = 1.2.dp.toPx()
    for (deg in 0 until 360 step 90) {
        val rad = deg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        drawLine(
            color = tickColor,
            start = Offset(center.x + tickInner * cosA, center.y + tickInner * sinA),
            end = Offset(center.x + tickOuter * cosA, center.y + tickOuter * sinA),
            strokeWidth = tickStroke,
            cap = StrokeCap.Round
        )
    }

    if (highlightStartAngle != null) {
        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        drawArc(
            color = highlightColor,
            startAngle = highlightStartAngle,
            sweepAngle = highlightSweepAngle,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

fun Modifier.curvedScrollArc(
    scrollOffsetProvider: () -> Float,
    maxScrollProvider: () -> Float,
    viewportHeightProvider: () -> Float,
    trackColor: Color = OrbitongColors.TealBorderMuted.copy(alpha = 0.5f),
    thumbColor: Color = OrbitongColors.OrbitalTeal,
    insetDp: Dp = 4.dp,
): Modifier = drawWithContent {
    drawContent()
    val maxScroll = maxScrollProvider()
    val viewportHeight = viewportHeightProvider()
    if (maxScroll > 1f && viewportHeight > 1f) {
        val totalHeight = viewportHeight + maxScroll
        val fraction = (scrollOffsetProvider() / maxScroll).coerceIn(0f, 1f)

        val trackSweep = 60f
        val trackStart = -trackSweep / 2f
        val thumbSweep = ((viewportHeight / totalHeight) * trackSweep).coerceIn(10f, trackSweep * 0.72f)
        val thumbStart = trackStart + (fraction * (trackSweep - thumbSweep))

        val inset = insetDp.toPx()
        val diameter = (minOf(size.width, size.height) - (inset * 2f)).coerceAtLeast(2f)
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)
        val strokeWidth = 2.dp.toPx()

        drawArc(
            color = trackColor,
            startAngle = trackStart,
            sweepAngle = trackSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
        drawArc(
            color = thumbColor,
            startAngle = thumbStart,
            sweepAngle = thumbSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}
