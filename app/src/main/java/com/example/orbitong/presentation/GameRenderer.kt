package com.example.orbitong.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.example.orbitong.presentation.theme.OrbitongColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class OrbitalCourtCache(
    val ringStroke: Stroke,
    val tickStrokeWidth: Float,
    val tickStarts: Array<Offset>,
    val tickEnds: Array<Offset>,
)

@Composable
fun rememberOrbitalCourtCache(
    courtCenter: Offset,
    courtRadius: Float,
    scale: Float,
    ringWidthMultiplier: Float = 1.5f,
): OrbitalCourtCache = remember(courtCenter, courtRadius, scale, ringWidthMultiplier) {
    val safeRadius = courtRadius.coerceAtLeast(1f)
    val tickInner = (safeRadius - (2.5f * scale)).coerceAtLeast(1f)
    val tickOuter = safeRadius + (1.5f * scale)
    val starts = Array(4) { i ->
        val rad = i * (PI / 2.0)
        Offset(
            courtCenter.x + (tickInner * cos(rad)).toFloat(),
            courtCenter.y + (tickInner * sin(rad)).toFloat(),
        )
    }
    val ends = Array(4) { i ->
        val rad = i * (PI / 2.0)
        Offset(
            courtCenter.x + (tickOuter * cos(rad)).toFloat(),
            courtCenter.y + (tickOuter * sin(rad)).toFloat(),
        )
    }
    OrbitalCourtCache(
        ringStroke = Stroke(width = ringWidthMultiplier * scale),
        tickStrokeWidth = 1.2f * scale,
        tickStarts = starts,
        tickEnds = ends,
    )
}

fun DrawScope.drawOrbitalCourt(
    courtCenter: Offset,
    courtRadius: Float,
    cache: OrbitalCourtCache,
) {
    drawCircle(
        color = OrbitongColors.TealCourtRing,
        radius = courtRadius,
        center = courtCenter,
        style = cache.ringStroke,
    )
    for (i in 0 until 4) {
        drawLine(
            color = OrbitongColors.DeepNeonTeal.copy(alpha = 0.35f),
            start = cache.tickStarts[i],
            end = cache.tickEnds[i],
            strokeWidth = cache.tickStrokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

class BallRenderCache(
    val shape: BallShape,
    val finish: CosmeticFinish,
    val stylePattern: StylePattern,
    val radius: Float,
    val brush: Brush,
    val metallicSheenBrush: Brush?,
    val rimColor: Color,
    val rimStroke: Stroke,
    val ringStroke: Stroke,
    val ringRadius: Float,
    val shapePath: Path?,
    val patternPath: Path?,
    val patternStroke: Stroke,
    val patternAccentColor: Color,
    val glintOffset: Offset,
    val glintRadius: Float,
    val sparkPoints: Array<Offset>?,
)

class PaddleRenderCache(
    val pattern: PaddlePattern,
    val brush: Brush,
    val sheenBrush: Brush?,
    val primaryStroke: Stroke,
    val neonCoreStroke: Stroke?,
    val metallicCoreStroke: Stroke?,
    val patternOverlayStroke: Stroke?,
    val patternAccentColor: Color,
    val rimHighlightStroke: Stroke?,
    val rimHighlightColor: Color,
)

@Composable
fun rememberBallRenderCache(
    style: BallStyleOption,
    shape: BallShape,
    ballRadius: Float,
): BallRenderCache = remember(style.id, shape, ballRadius) {
    val safeRadius = ballRadius.coerceAtLeast(1f)
    val brush: Brush = if (style.isGradient) {
        val focal = if (style.finish == CosmeticFinish.MATTE) {
            Offset.Zero
        } else {
            Offset(-safeRadius * 0.28f, -safeRadius * 0.28f)
        }
        Brush.radialGradient(
            colors = style.colors,
            center = focal,
            radius = safeRadius * 1.15f,
        )
    } else {
        SolidColor(style.primaryColor)
    }

    val metallicSheenBrush: Brush? = when (style.finish) {
        CosmeticFinish.MATTE -> null
        CosmeticFinish.BRUSHED_METAL -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.48f),
                Color.Transparent,
                Color(0xFF0D1B1E).copy(alpha = 0.35f),
            ),
            start = Offset(-safeRadius * 0.85f, -safeRadius * 0.85f),
            end = Offset(safeRadius * 0.85f, safeRadius * 0.85f),
        )
        CosmeticFinish.CHROME -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.68f),
                Color.Transparent,
                Color.White.copy(alpha = 0.32f),
            ),
            start = Offset(-safeRadius * 0.9f, -safeRadius * 0.9f),
            end = Offset(safeRadius * 0.9f, safeRadius * 0.9f),
        )
        CosmeticFinish.GOLD -> Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFF8E1).copy(alpha = 0.78f),
                Color(0xFFFFD54F).copy(alpha = 0.12f),
                Color(0xFF4E340E).copy(alpha = 0.38f),
            ),
            start = Offset(-safeRadius * 0.9f, -safeRadius * 0.9f),
            end = Offset(safeRadius * 0.9f, safeRadius * 0.9f),
        )
    }

    val rimColor = when (style.finish) {
        CosmeticFinish.MATTE -> Color.Transparent
        CosmeticFinish.BRUSHED_METAL -> Color(0xFFE0F7FA).copy(alpha = 0.55f)
        CosmeticFinish.CHROME -> Color.White.copy(alpha = 0.72f)
        CosmeticFinish.GOLD -> Color(0xFFFFF8E1).copy(alpha = 0.88f)
    }
    val rimStroke = Stroke(width = (safeRadius * 0.22f).coerceAtLeast(1.1f))

    val ringStrokeWidth = (safeRadius * 0.42f).coerceAtLeast(1.5f)
    val ringStroke = Stroke(width = ringStrokeWidth)
    val ringRadius = (safeRadius - (ringStrokeWidth / 2f)).coerceAtLeast(1f)
    val shapePath = when (shape) {
        BallShape.DIAMOND -> buildDiamondPath(safeRadius)
        BallShape.STAR -> buildFourPointStarPath(outerRadius = safeRadius, innerRadius = safeRadius * 0.44f)
        else -> null
    }

    val patternAccentColor = when (style.pattern) {
        StylePattern.NONE -> Color.Transparent
        StylePattern.FROST_EDGE -> Color.White.copy(alpha = 0.78f)
        StylePattern.WAVE_BAND -> Color(0xFFE0F7FA).copy(alpha = 0.72f)
        StylePattern.CORE_RING -> Color(0xFFFFF8E1).copy(alpha = 0.78f)
        StylePattern.STARDUST -> Color.White.copy(alpha = 0.85f)
        StylePattern.PRISM_SHARD -> Color.White.copy(alpha = 0.70f)
        StylePattern.METALLIC_BAND -> Color.White.copy(alpha = 0.65f)
        StylePattern.RIVETED -> Color(0xFFE3F2FD).copy(alpha = 0.82f)
        StylePattern.CHROME_CORE -> Color.White.copy(alpha = 0.85f)
        StylePattern.GOLD_FILIGREE -> Color(0xFFFFF8E1).copy(alpha = 0.90f)
    }

    val patternStroke = Stroke(
        width = (safeRadius * 0.16f).coerceAtLeast(1.0f),
        cap = StrokeCap.Round,
    )
    val patternPath = buildBallPatternPath(style.pattern, safeRadius)
    val sparkPoints = when (style.pattern) {
        StylePattern.STARDUST -> arrayOf(
            Offset(-safeRadius * 0.36f, -safeRadius * 0.22f),
            Offset(safeRadius * 0.34f, -safeRadius * 0.28f),
            Offset(safeRadius * 0.08f, safeRadius * 0.38f),
        )
        StylePattern.RIVETED -> arrayOf(
            Offset(0f, -safeRadius * 0.56f),
            Offset(safeRadius * 0.56f, 0f),
            Offset(0f, safeRadius * 0.56f),
            Offset(-safeRadius * 0.56f, 0f),
        )
        else -> null
    }

    BallRenderCache(
        shape = shape,
        finish = style.finish,
        stylePattern = style.pattern,
        radius = safeRadius,
        brush = brush,
        metallicSheenBrush = metallicSheenBrush,
        rimColor = rimColor,
        rimStroke = rimStroke,
        ringStroke = ringStroke,
        ringRadius = ringRadius,
        shapePath = shapePath,
        patternPath = patternPath,
        patternStroke = patternStroke,
        patternAccentColor = patternAccentColor,
        glintOffset = Offset(-safeRadius * 0.34f, -safeRadius * 0.34f),
        glintRadius = (safeRadius * 0.20f).coerceAtLeast(1f),
        sparkPoints = sparkPoints,
    )
}

@Composable
fun rememberPaddleRenderCache(
    style: PaddleStyleOption,
    pattern: PaddlePattern,
    cap: StrokeCap,
    paddleThickness: Float,
    paddleSweepAngle: Float,
    courtCenter: Offset,
    scale: Float,
): PaddleRenderCache = remember(
    style.id,
    pattern,
    cap,
    paddleThickness,
    paddleSweepAngle,
    courtCenter,
    scale,
) {
    val safeThickness = paddleThickness.coerceAtLeast(1f)
    val span = (paddleSweepAngle / 360f).coerceIn(0.02f, 0.5f)
    val brush: Brush = if (style.isGradient) {
        val count = style.colors.size
        val stops = Array(count + 1) { index ->
            if (index < count) {
                val fraction = if (count <= 1) 0f else (index.toFloat() / (count - 1).toFloat()) * span
                fraction to style.colors[index]
            } else {
                1f to style.colors.last()
            }
        }
        Brush.sweepGradient(*stops, center = courtCenter)
    } else {
        SolidColor(style.primaryColor)
    }

    val sheenBrush: Brush? = when (style.finish) {
        CosmeticFinish.MATTE -> null
        CosmeticFinish.BRUSHED_METAL -> Brush.sweepGradient(
            0f to Color.Transparent,
            (span * 0.25f) to Color.White.copy(alpha = 0.28f),
            (span * 0.55f) to Color.White.copy(alpha = 0.62f),
            (span * 0.85f) to Color.White.copy(alpha = 0.20f),
            1f to Color.Transparent,
            center = courtCenter,
        )
        CosmeticFinish.CHROME -> Brush.sweepGradient(
            0f to Color.White.copy(alpha = 0.35f),
            span * 0.35f to Color.White.copy(alpha = 0.85f),
            span * 0.70f to Color.Transparent,
            span to Color.White.copy(alpha = 0.55f),
            1f to Color.Transparent,
            center = courtCenter,
        )
        CosmeticFinish.GOLD -> Brush.sweepGradient(
            0f to Color(0xFFFFD54F).copy(alpha = 0.30f),
            span * 0.32f to Color(0xFFFFF8E1).copy(alpha = 0.92f),
            span * 0.68f to Color(0xFFFFB300).copy(alpha = 0.45f),
            span to Color(0xFFFFF8E1).copy(alpha = 0.72f),
            1f to Color.Transparent,
            center = courtCenter,
        )
    }

    val primaryStroke = when (pattern) {
        PaddlePattern.SOLID, PaddlePattern.NEON -> Stroke(width = safeThickness, cap = cap)
        PaddlePattern.DASHED -> Stroke(
            width = safeThickness,
            cap = cap,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f * scale, 5f * scale), 0f),
        )
        PaddlePattern.DOTTED -> Stroke(
            width = safeThickness,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(1f, (safeThickness * 1.2f).coerceAtLeast(6f)),
                0f,
            ),
        )
    }

    val neonCoreStroke = if (pattern == PaddlePattern.NEON) {
        Stroke(width = (safeThickness * 0.42f).coerceAtLeast(2f), cap = cap)
    } else {
        null
    }

    val metallicCoreStroke = if (style.finish != CosmeticFinish.MATTE) {
        Stroke(width = (safeThickness * 0.36f).coerceAtLeast(1.4f), cap = cap)
    } else {
        null
    }

    val patternAccentColor = when (style.pattern) {
        StylePattern.NONE -> Color.Transparent
        StylePattern.FROST_EDGE -> Color.White.copy(alpha = 0.72f)
        StylePattern.WAVE_BAND -> Color(0xFFE0F7FA).copy(alpha = 0.65f)
        StylePattern.CORE_RING -> Color(0xFFFFF8E1).copy(alpha = 0.72f)
        StylePattern.STARDUST -> Color.White.copy(alpha = 0.80f)
        StylePattern.PRISM_SHARD -> Color.White.copy(alpha = 0.65f)
        StylePattern.METALLIC_BAND -> Color.White.copy(alpha = 0.70f)
        StylePattern.RIVETED -> Color(0xFFE3F2FD).copy(alpha = 0.85f)
        StylePattern.CHROME_CORE -> Color.White.copy(alpha = 0.82f)
        StylePattern.GOLD_FILIGREE -> Color(0xFFFFF8E1).copy(alpha = 0.90f)
    }

    val patternOverlayStroke: Stroke? = when (style.pattern) {
        StylePattern.NONE -> null
        StylePattern.FROST_EDGE, StylePattern.PRISM_SHARD -> Stroke(
            width = (safeThickness * 0.24f).coerceAtLeast(1.2f),
            cap = StrokeCap.Butt,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * scale, 5f * scale), 0f),
        )
        StylePattern.STARDUST, StylePattern.RIVETED -> Stroke(
            width = (safeThickness * 0.28f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 7f * scale), 2f * scale),
        )
        StylePattern.METALLIC_BAND -> Stroke(
            width = (safeThickness * 0.26f).coerceAtLeast(1.3f),
            cap = cap,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * scale, 3f * scale), 0f),
        )
        StylePattern.GOLD_FILIGREE -> Stroke(
            width = (safeThickness * 0.30f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * scale, 3f * scale, 1.5f * scale, 3f * scale), 0f),
        )
        StylePattern.WAVE_BAND, StylePattern.CORE_RING, StylePattern.CHROME_CORE -> Stroke(
            width = (safeThickness * 0.24f).coerceAtLeast(1.2f),
            cap = cap,
        )
    }

    val rimHighlightColor = when (style.finish) {
        CosmeticFinish.GOLD -> Color(0xFFFFF8E1).copy(alpha = 0.72f)
        CosmeticFinish.CHROME -> Color.White.copy(alpha = 0.52f)
        else -> Color.Transparent
    }
    val rimHighlightStroke = if (rimHighlightColor != Color.Transparent) {
        Stroke(width = (1.1f * scale).coerceAtLeast(1f), cap = cap)
    } else {
        null
    }

    PaddleRenderCache(
        pattern = pattern,
        brush = brush,
        sheenBrush = sheenBrush,
        primaryStroke = primaryStroke,
        neonCoreStroke = neonCoreStroke,
        metallicCoreStroke = metallicCoreStroke,
        patternOverlayStroke = patternOverlayStroke,
        patternAccentColor = patternAccentColor,
        rimHighlightStroke = rimHighlightStroke,
        rimHighlightColor = rimHighlightColor,
    )
}

fun DrawScope.drawCometTrail(
    trailX: FloatArray,
    trailY: FloatArray,
    trailHead: Int,
    trailCount: Int,
    ballRadius: Float,
    trailColor: Color,
) {
    if (trailCount <= 0) return
    val maxSamples = trailX.size
    for (age in 0 until trailCount) {
        val idx = (((trailHead - 1 - age) % maxSamples) + maxSamples) % maxSamples
        val progress = (age + 1).toFloat() / (trailCount + 1).toFloat()
        val factor = 1f - progress
        drawCircle(
            color = trailColor.copy(alpha = 0.30f * factor),
            radius = (ballRadius * (0.28f + 0.55f * factor)).coerceAtLeast(1f),
            center = Offset(trailX[idx], trailY[idx]),
        )
    }
}

fun DrawScope.drawStyledBall(
    x: Float,
    y: Float,
    cache: BallRenderCache,
) {
    translate(left = x, top = y) {
        when (cache.shape) {
            BallShape.CIRCLE -> {
                drawCircle(
                    brush = cache.brush,
                    radius = cache.radius,
                    center = Offset.Zero,
                )
                cache.metallicSheenBrush?.let { sheen ->
                    drawCircle(
                        brush = sheen,
                        radius = cache.radius,
                        center = Offset.Zero,
                    )
                }
                drawBallPatternOverlay(cache, allowInner = true)
                if (cache.rimColor != Color.Transparent) {
                    drawCircle(
                        color = cache.rimColor,
                        radius = (cache.radius - (cache.rimStroke.width * 0.5f)).coerceAtLeast(1f),
                        center = Offset.Zero,
                        style = cache.rimStroke,
                    )
                }
            }
            BallShape.RING -> {
                drawCircle(
                    brush = cache.brush,
                    radius = cache.ringRadius,
                    center = Offset.Zero,
                    style = cache.ringStroke,
                )
                cache.metallicSheenBrush?.let { sheen ->
                    drawCircle(
                        brush = sheen,
                        radius = cache.ringRadius,
                        center = Offset.Zero,
                        style = cache.ringStroke,
                    )
                }
                if (cache.rimColor != Color.Transparent) {
                    drawCircle(
                        color = cache.rimColor,
                        radius = (cache.radius - (cache.rimStroke.width * 0.5f)).coerceAtLeast(1f),
                        center = Offset.Zero,
                        style = cache.rimStroke,
                    )
                }
            }
            BallShape.BULLSEYE -> {
                drawCircle(
                    brush = cache.brush,
                    radius = cache.radius,
                    center = Offset.Zero,
                )
                cache.metallicSheenBrush?.let { sheen ->
                    drawCircle(
                        brush = sheen,
                        radius = cache.radius,
                        center = Offset.Zero,
                    )
                }
                drawCircle(
                    color = Color.Black,
                    radius = cache.radius * 0.56f,
                    center = Offset.Zero,
                )
                drawCircle(
                    brush = cache.brush,
                    radius = cache.radius * 0.28f,
                    center = Offset.Zero,
                )
                if (cache.rimColor != Color.Transparent) {
                    drawCircle(
                        color = cache.rimColor,
                        radius = (cache.radius - (cache.rimStroke.width * 0.5f)).coerceAtLeast(1f),
                        center = Offset.Zero,
                        style = cache.rimStroke,
                    )
                }
            }
            BallShape.DIAMOND, BallShape.STAR -> {
                cache.shapePath?.let { path ->
                    drawPath(path = path, brush = cache.brush)
                    cache.metallicSheenBrush?.let { sheen ->
                        drawPath(path = path, brush = sheen)
                    }
                    drawBallPatternOverlay(cache, allowInner = cache.shape == BallShape.DIAMOND)
                    if (cache.rimColor != Color.Transparent) {
                        drawPath(
                            path = path,
                            color = cache.rimColor,
                            style = cache.rimStroke,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBallPatternOverlay(
    cache: BallRenderCache,
    allowInner: Boolean,
) {
    if (!allowInner || cache.stylePattern == StylePattern.NONE) return
    when (cache.stylePattern) {
        StylePattern.CORE_RING, StylePattern.CHROME_CORE -> {
            drawCircle(
                color = cache.patternAccentColor,
                radius = cache.radius * 0.46f,
                center = Offset.Zero,
                style = cache.patternStroke,
            )
            if (cache.finish != CosmeticFinish.MATTE) {
                drawCircle(
                    color = cache.patternAccentColor,
                    radius = cache.glintRadius,
                    center = cache.glintOffset,
                )
            }
        }
        StylePattern.STARDUST, StylePattern.RIVETED -> {
            cache.sparkPoints?.let { points ->
                val dotRadius = (cache.radius * 0.14f).coerceAtLeast(0.8f)
                for (i in points.indices) {
                    drawCircle(
                        color = cache.patternAccentColor,
                        radius = dotRadius,
                        center = points[i],
                    )
                }
            }
        }
        StylePattern.GOLD_FILIGREE -> {
            cache.patternPath?.let { path ->
                drawPath(
                    path = path,
                    color = cache.patternAccentColor,
                    style = cache.patternStroke,
                )
            }
            drawCircle(
                color = cache.patternAccentColor,
                radius = cache.glintRadius,
                center = cache.glintOffset,
            )
        }
        else -> {
            cache.patternPath?.let { path ->
                drawPath(
                    path = path,
                    color = cache.patternAccentColor,
                    style = cache.patternStroke,
                )
            }
        }
    }
}

fun DrawScope.drawStyledPaddle(
    currentAngle: Float,
    sweepAngle: Float,
    courtCenter: Offset,
    paddleTopLeft: Offset,
    paddleArcSize: Size,
    cache: PaddleRenderCache,
) {
    rotate(degrees = currentAngle - sweepAngle / 2f, pivot = courtCenter) {
        drawArc(
            brush = cache.brush,
            startAngle = 0f,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = paddleTopLeft,
            size = paddleArcSize,
            alpha = if (cache.pattern == PaddlePattern.NEON) 0.42f else 1f,
            style = cache.primaryStroke,
        )
        if (cache.sheenBrush != null && cache.metallicCoreStroke != null) {
            drawArc(
                brush = cache.sheenBrush,
                startAngle = 0f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = paddleTopLeft,
                size = paddleArcSize,
                style = cache.metallicCoreStroke,
            )
        }
        if (cache.patternOverlayStroke != null && cache.pattern != PaddlePattern.DOTTED) {
            drawArc(
                color = cache.patternAccentColor,
                startAngle = 0f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = paddleTopLeft,
                size = paddleArcSize,
                style = cache.patternOverlayStroke,
            )
        }
        if (cache.rimHighlightStroke != null && cache.rimHighlightColor != Color.Transparent) {
            drawArc(
                color = cache.rimHighlightColor,
                startAngle = 0f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = paddleTopLeft,
                size = paddleArcSize,
                style = cache.rimHighlightStroke,
            )
        }
        cache.neonCoreStroke?.let { coreStroke ->
            drawArc(
                color = Color.White.copy(alpha = 0.92f),
                startAngle = 0f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = paddleTopLeft,
                size = paddleArcSize,
                style = coreStroke,
            )
        }
    }
}

private fun buildBallPatternPath(pattern: StylePattern, radius: Float): Path? = when (pattern) {
    StylePattern.FROST_EDGE -> Path().apply {
        val r = radius * 0.62f
        moveTo(-r * 0.65f, -r * 0.45f)
        lineTo(0f, -r * 0.85f)
        lineTo(r * 0.65f, -r * 0.45f)
        moveTo(-r * 0.65f, r * 0.45f)
        lineTo(0f, r * 0.85f)
        lineTo(r * 0.65f, r * 0.45f)
    }
    StylePattern.WAVE_BAND -> Path().apply {
        val r = radius * 0.70f
        moveTo(-r, 0f)
        quadraticTo(-r * 0.45f, -r * 0.55f, 0f, 0f)
        quadraticTo(r * 0.45f, r * 0.55f, r, 0f)
    }
    StylePattern.PRISM_SHARD -> Path().apply {
        val r = radius * 0.68f
        moveTo(-r * 0.8f, r * 0.5f)
        lineTo(r * 0.15f, -r * 0.8f)
        lineTo(r * 0.7f, r * 0.4f)
        close()
    }
    StylePattern.METALLIC_BAND -> Path().apply {
        val r = radius * 0.66f
        moveTo(-r, -r * 0.25f)
        lineTo(r, -r * 0.25f)
        moveTo(-r, r * 0.25f)
        lineTo(r, r * 0.25f)
    }
    StylePattern.GOLD_FILIGREE -> buildFourPointStarPath(
        outerRadius = radius * 0.68f,
        innerRadius = radius * 0.24f,
    )
    else -> null
}

private fun buildDiamondPath(radius: Float): Path = Path().apply {
    moveTo(0f, -radius)
    lineTo(radius, 0f)
    lineTo(0f, radius)
    lineTo(-radius, 0f)
    close()
}

private fun buildFourPointStarPath(outerRadius: Float, innerRadius: Float): Path = Path().apply {
    val totalVertices = 8
    val angleStep = (2.0 * PI) / totalVertices
    for (i in 0 until totalVertices) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = -PI / 2.0 + i * angleStep
        val px = (r * cos(angle)).toFloat()
        val py = (r * sin(angle)).toFloat()
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}
