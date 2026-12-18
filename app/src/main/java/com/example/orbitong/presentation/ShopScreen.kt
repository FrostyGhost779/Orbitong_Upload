package com.example.orbitong.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.BasicSwipeToDismissBox
import androidx.wear.compose.foundation.SwipeToDismissValue
import androidx.wear.compose.foundation.rememberSwipeToDismissBoxState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import com.example.orbitong.presentation.theme.OrbitongColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private enum class ShopTab { BALL, PADDLE }

@Immutable
private sealed interface ShopRowAction {
    data class BallStyle(val option: BallStyleOption) : ShopRowAction
    data class BallShapeItem(val shape: BallShape) : ShopRowAction
    data object CometTrail : ShopRowAction
    data class PaddleStyle(val option: PaddleStyleOption) : ShopRowAction
    data class PaddlePatternItem(val pattern: PaddlePattern) : ShopRowAction
    data class PaddleCapItem(val cap: PaddleCapStyle) : ShopRowAction
}

@Immutable
private sealed interface ShopFeedItem {
    @Immutable
    data class Section(
        val title: String,
        val accentColor: Color,
    ) : ShopFeedItem

    @Immutable
    data class CosmeticRow(
        val title: String,
        val colors: List<Color>,
        val finish: CosmeticFinish,
        val stylePattern: StylePattern,
        val rarity: CosmeticRarity,
        val isMod: Boolean,
        val isUnlocked: Boolean,
        val isEquipped: Boolean,
        val badgeText: String,
        val canAfford: Boolean,
        val action: ShopRowAction,
    ) : ShopFeedItem
}

private sealed interface PendingShopPurchase {
    val title: String
    val price: Int

    data class BuyBallStyle(val option: BallStyleOption) : PendingShopPurchase {
        override val title: String = "${option.name} Ball"
        override val price: Int = option.price
    }

    data class BuyBallShape(val shape: BallShape) : PendingShopPurchase {
        override val title: String = "${shape.label} Ball"
        override val price: Int = shape.price
    }

    data object BuyCometTrail : PendingShopPurchase {
        override val title: String = "Comet Trail"
        override val price: Int = ShopCatalog.COMET_TRAIL_PRICE
    }

    data class BuyPaddleStyle(val option: PaddleStyleOption) : PendingShopPurchase {
        override val title: String = "${option.name} Paddle"
        override val price: Int = option.price
    }

    data class BuyPaddlePattern(val pattern: PaddlePattern) : PendingShopPurchase {
        override val title: String = "${pattern.label} Paddle"
        override val price: Int = pattern.price
    }

    data class BuyPaddleCap(val cap: PaddleCapStyle) : PendingShopPurchase {
        override val title: String = "${cap.label} Ends"
        override val price: Int = cap.price
    }
}

@Immutable
private class ShopPreviewRenderData(
    val previewSizeDp: Float,
    val previewSizePx: Float,
    val previewRadius: Float,
    val courtCenter: Offset,
    val ballRadius: Float,
    val ballPrimaryColor: Color,
    val courtCache: OrbitalCourtCache,
    val ballCache: BallRenderCache,
    val paddleCache: PaddleRenderCache,
    val paddleTopLeft: Offset,
    val paddleArcSize: Size,
    val previewTrailX: FloatArray,
    val previewTrailY: FloatArray,
)

@Immutable
private sealed interface MeasuredFeedNode {
    val topPx: Float
    val bottomPx: Float

    @Immutable
    data class SectionNode(
        override val topPx: Float,
        override val bottomPx: Float,
        val textLayout: TextLayoutResult,
        val textTopLeft: Offset,
        val leftLineStart: Offset,
        val leftLineEnd: Offset,
        val rightLineStart: Offset,
        val rightLineEnd: Offset,
        val lineColor: Color,
    ) : MeasuredFeedNode

    @Immutable
    data class RowNode(
        override val topPx: Float,
        override val bottomPx: Float,
        val leftPx: Float,
        val rightPx: Float,
        val widthPx: Float,
        val heightPx: Float,
        val cornerRadiusPx: Float,
        val bgColor: Color,
        val borderColor: Color,
        val borderStroke: Stroke,
        val swatchCenterX: Float,
        val swatchCenterY: Float,
        val swatchRadiusPx: Float,
        val swatchSolidColor: Color,
        val swatchBrush: Brush?,
        val swatchSheenBrush: Brush?,
        val swatchRimColor: Color,
        val swatchRimStroke: Stroke,
        val hasPatternCue: Boolean,
        val titleLayout: TextLayoutResult,
        val titleTopLeft: Offset,
        val badgeLayout: TextLayoutResult,
        val badgeTopLeft: Offset,
        val action: ShopRowAction,
    ) : MeasuredFeedNode
}

@Immutable
private class ShopViewportLayout(
    val headerTitleLayout: TextLayoutResult,
    val headerTitleTopLeft: Offset,
    val orbsLayout: TextLayoutResult,
    val orbsTopLeft: Offset,
    val headerBottomPx: Float,
    val previewTopLeft: Offset,
    val previewBottomPx: Float,
    val ballTabRect: Rect,
    val paddleTabRect: Rect,
    val tabCornerRadiusPx: Float,
    val ballTabSelected: Boolean,
    val ballTabTextLayout: TextLayoutResult,
    val ballTabTextTopLeft: Offset,
    val paddleTabTextLayout: TextLayoutResult,
    val paddleTabTextTopLeft: Offset,
    val tabBorderStroke: Stroke,
    val sectionLineStrokePx: Float,
    val nodes: List<MeasuredFeedNode>,
    val rowNodes: List<MeasuredFeedNode.RowNode>,
    val maxScrollPx: Float,
)

@Immutable
private class ShopTypographyStyles(
    val headerTitle: TextStyle,
    val headerOrbs: TextStyle,
    val tabSelected: TextStyle,
    val tabUnselected: TextStyle,
    val labelEquipped: TextStyle,
    val labelCommonUnlocked: TextStyle,
    val labelCommonLocked: TextStyle,
    val labelRareUnlocked: TextStyle,
    val labelRareLocked: TextStyle,
    val labelEpicUnlocked: TextStyle,
    val labelEpicLocked: TextStyle,
    val labelLegendaryUnlocked: TextStyle,
    val labelLegendaryLocked: TextStyle,
    val badgeEquipped: TextStyle,
    val badgeUnlocked: TextStyle,
    val badgePriceAfford: TextStyle,
    val badgePriceLocked: TextStyle,
)

@Composable
private fun rememberShopTypographyStyles(scale: Float): ShopTypographyStyles = remember(scale) {
    val labelSp = (11f * scale).coerceIn(10f, 13f).sp
    val badgeSp = (10f * scale).coerceIn(9f, 12f).sp
    val unlockedSp = (9f * scale).coerceIn(8f, 11f).sp
    val tabSp = (10.5f * scale).coerceIn(9.5f, 12.5f).sp

    ShopTypographyStyles(
        headerTitle = TextStyle(
            color = OrbitongColors.OrbitalTeal,
            fontSize = (15f * scale).coerceIn(13f, 17f).sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.4.sp,
        ),
        headerOrbs = TextStyle(
            color = OrbitongColors.TextSecondaryTeal,
            fontSize = (10.5f * scale).coerceIn(9.5f, 12.5f).sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        ),
        tabSelected = TextStyle(
            color = OrbitongColors.AmoledBlack,
            fontSize = tabSp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        ),
        tabUnselected = TextStyle(
            color = OrbitongColors.TextSecondaryTeal,
            fontSize = tabSp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        ),
        labelEquipped = TextStyle(
            color = Color.White,
            fontSize = labelSp,
            fontWeight = FontWeight.SemiBold,
        ),
        labelCommonUnlocked = TextStyle(
            color = Color.White,
            fontSize = labelSp,
            fontWeight = FontWeight.Normal,
        ),
        labelCommonLocked = TextStyle(
            color = OrbitongColors.TextSecondaryTeal,
            fontSize = labelSp,
            fontWeight = FontWeight.Normal,
        ),
        labelRareUnlocked = TextStyle(
            color = Color.White,
            fontSize = labelSp,
            fontWeight = FontWeight.Medium,
        ),
        labelRareLocked = TextStyle(
            color = OrbitongColors.RarityRare,
            fontSize = labelSp,
            fontWeight = FontWeight.Normal,
        ),
        labelEpicUnlocked = TextStyle(
            color = Color.White,
            fontSize = labelSp,
            fontWeight = FontWeight.Medium,
        ),
        labelEpicLocked = TextStyle(
            color = OrbitongColors.RarityEpic,
            fontSize = labelSp,
            fontWeight = FontWeight.Normal,
        ),
        labelLegendaryUnlocked = TextStyle(
            color = OrbitongColors.RareGold,
            fontSize = labelSp,
            fontWeight = FontWeight.SemiBold,
        ),
        labelLegendaryLocked = TextStyle(
            color = OrbitongColors.RareGold,
            fontSize = labelSp,
            fontWeight = FontWeight.Medium,
        ),
        badgeEquipped = TextStyle(
            color = OrbitongColors.OrbitalTeal,
            fontSize = badgeSp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        ),
        badgeUnlocked = TextStyle(
            color = OrbitongColors.TextMutedTeal,
            fontSize = unlockedSp,
            fontWeight = FontWeight.SemiBold,
        ),
        badgePriceAfford = TextStyle(
            color = OrbitongColors.OrbitalTeal,
            fontSize = badgeSp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        ),
        badgePriceLocked = TextStyle(
            color = OrbitongColors.AlertCoral,
            fontSize = badgeSp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        ),
    )
}

@Composable
private fun rememberShopPreviewRenderData(
    ballStyle: BallStyleOption,
    ballShape: BallShape,
    paddleStyle: PaddleStyleOption,
    paddlePattern: PaddlePattern,
    paddleCap: StrokeCap,
    scale: Float,
    previewSizeDp: Float,
): ShopPreviewRenderData {
    val sizePx = with(LocalDensity.current) { previewSizeDp.dp.toPx() }
    val previewRadius = (sizePx / 2f) - (5f * scale)
    val courtCenter = remember(sizePx) { Offset(sizePx / 2f, sizePx / 2f) }
    val ballRadius = 5f * scale
    val paddleThickness = 6f * scale
    val sweepAngle = 60f

    val courtCache = rememberOrbitalCourtCache(
        courtCenter = courtCenter,
        courtRadius = previewRadius,
        scale = scale,
        ringWidthMultiplier = 1.2f,
    )
    val ballCache = rememberBallRenderCache(
        style = ballStyle,
        shape = ballShape,
        ballRadius = ballRadius,
    )
    val paddleCache = rememberPaddleRenderCache(
        style = paddleStyle,
        pattern = paddlePattern,
        cap = paddleCap,
        paddleThickness = paddleThickness,
        paddleSweepAngle = sweepAngle,
        courtCenter = courtCenter,
        scale = scale,
    )
    val paddleTopLeft = remember(courtCenter, previewRadius) {
        Offset(courtCenter.x - previewRadius, courtCenter.y - previewRadius)
    }
    val paddleArcSize = remember(previewRadius) {
        Size(previewRadius * 2f, previewRadius * 2f)
    }
    val previewTrailX = remember(courtCenter, scale) {
        floatArrayOf(
            courtCenter.x - (15f * scale),
            courtCenter.x - (10f * scale),
            courtCenter.x - (5f * scale),
        )
    }
    val previewTrailY = remember(courtCenter, previewRadius, scale) {
        val baseY = courtCenter.y - (previewRadius * 0.16f)
        floatArrayOf(
            baseY + (6f * scale),
            baseY + (4f * scale),
            baseY + (2f * scale),
        )
    }

    return remember(
        previewSizeDp,
        sizePx,
        previewRadius,
        courtCenter,
        ballRadius,
        ballStyle.primaryColor,
        courtCache,
        ballCache,
        paddleCache,
        paddleTopLeft,
        paddleArcSize,
        previewTrailX,
        previewTrailY,
    ) {
        ShopPreviewRenderData(
            previewSizeDp = previewSizeDp,
            previewSizePx = sizePx,
            previewRadius = previewRadius,
            courtCenter = courtCenter,
            ballRadius = ballRadius,
            ballPrimaryColor = ballStyle.primaryColor,
            courtCache = courtCache,
            ballCache = ballCache,
            paddleCache = paddleCache,
            paddleTopLeft = paddleTopLeft,
            paddleArcSize = paddleArcSize,
            previewTrailX = previewTrailX,
            previewTrailY = previewTrailY,
        )
    }
}

@Composable
fun ShopScreen(
    progressStore: PlayerProgressStore,
    onBack: () -> Unit,
    scale: Float,
) {
    var activeTab by remember { mutableStateOf(ShopTab.BALL) }
    var pendingPurchase by remember { mutableStateOf<PendingShopPurchase?>(null) }
    var insufficientNotice by remember { mutableStateOf<String?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(enabled = pendingPurchase != null) {
        pendingPurchase = null
    }

    LaunchedEffect(insufficientNotice) {
        if (insufficientNotice != null) {
            delay(1800.milliseconds)
            insufficientNotice = null
        }
    }

    val swipeState = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipeState.currentValue) {
        if (swipeState.currentValue == SwipeToDismissValue.Dismissed) {
            onBack()
        }
    }

    val shopFocusRequester = remember { FocusRequester() }
    LaunchedEffect(pendingPurchase) {
        if (pendingPurchase == null) {
            runCatching { shopFocusRequester.requestFocus() }
        }
    }

    val equippedBall = progressStore.equippedBallStyle
    val equippedShape = progressStore.equippedBallShape
    val isCometTrailEnabled = progressStore.isCometTrailEnabled
    val isCometTrailUnlocked = progressStore.isCometTrailUnlocked
    val unlockedBallIds = progressStore.unlockedBallIds

    val equippedPaddle = progressStore.equippedPaddleStyle
    val equippedPattern = progressStore.equippedPaddlePattern
    val equippedCap = progressStore.equippedCap
    val unlockedPaddleIds = progressStore.unlockedPaddleIds

    val totalPoints = progressStore.totalPoints

    val mainPreviewData = rememberShopPreviewRenderData(
        ballStyle = equippedBall,
        ballShape = equippedShape,
        paddleStyle = equippedPaddle,
        paddlePattern = equippedPattern,
        paddleCap = equippedCap.strokeCap,
        scale = scale,
        previewSizeDp = (58f * scale).coerceIn(50f, 68f),
    )

    val activeFeed = remember(
        activeTab,
        equippedBall.id,
        equippedShape,
        isCometTrailEnabled,
        isCometTrailUnlocked,
        unlockedBallIds,
        equippedPaddle.id,
        equippedPattern,
        equippedCap,
        unlockedPaddleIds,
        totalPoints,
    ) {
        if (activeTab == ShopTab.BALL) {
            buildBallShopFeed(
                progressStore = progressStore,
                equippedBall = equippedBall,
                equippedShape = equippedShape,
                isCometTrailEnabled = isCometTrailEnabled,
                isCometTrailUnlocked = isCometTrailUnlocked,
                totalPoints = totalPoints,
            )
        } else {
            buildPaddleShopFeed(
                progressStore = progressStore,
                equippedPaddle = equippedPaddle,
                equippedPattern = equippedPattern,
                equippedCap = equippedCap,
                totalPoints = totalPoints,
            )
        }
    }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val typography = rememberShopTypographyStyles(scale)

    val layoutSnapshot = remember(
        viewportSize,
        activeTab,
        activeFeed,
        totalPoints,
        mainPreviewData.previewSizePx,
        scale,
        density.density,
    ) {
        if ((viewportSize.width <= 0) || (viewportSize.height <= 0)) {
            null
        } else {
            measureShopViewportLayout(
                viewportWidthPx = viewportSize.width.toFloat(),
                viewportHeightPx = viewportSize.height.toFloat(),
                activeTab = activeTab,
                totalPoints = totalPoints,
                previewSizePx = mainPreviewData.previewSizePx,
                feed = activeFeed,
                typography = typography,
                textMeasurer = textMeasurer,
                density = density,
                scale = scale,
            )
        }
    }

    val scrollOffsetState = remember { mutableFloatStateOf(0f) }
    val maxScrollState = remember { mutableFloatStateOf(0f) }
    val viewportHeightState = remember { mutableFloatStateOf(0f) }

    val currentMaxScroll = layoutSnapshot?.maxScrollPx ?: 0f
    maxScrollState.floatValue = currentMaxScroll
    viewportHeightState.floatValue = viewportSize.height.toFloat()
    if (scrollOffsetState.floatValue > currentMaxScroll) {
        scrollOffsetState.floatValue = currentMaxScroll
    }

    val scrollableState = rememberScrollableState { delta ->
        val current = scrollOffsetState.floatValue
        val max = maxScrollState.floatValue
        if (max <= 0f) {
            0f
        } else {
            val next = (current + delta).coerceIn(0f, max)
            scrollOffsetState.floatValue = next
            next - current
        }
    }

    val onRowAction: (ShopRowAction) -> Unit = remember(progressStore) {
        { action ->
            insufficientNotice = null
            val pts = progressStore.totalPoints
            when (action) {
                is ShopRowAction.BallStyle -> {
                    if (progressStore.isBallStyleUnlocked(action.option)) {
                        progressStore.selectBallStyle(action.option)
                    } else if (pts >= action.option.price) {
                        pendingPurchase = PendingShopPurchase.BuyBallStyle(action.option)
                    } else {
                        val needed = (action.option.price - pts).coerceAtLeast(1)
                        insufficientNotice = "NEED $needed MORE ORBS"
                    }
                }
                is ShopRowAction.BallShapeItem -> {
                    if (progressStore.isBallShapeUnlocked(action.shape)) {
                        progressStore.selectBallShape(action.shape)
                    } else if (pts >= action.shape.price) {
                        pendingPurchase = PendingShopPurchase.BuyBallShape(action.shape)
                    } else {
                        val needed = (action.shape.price - pts).coerceAtLeast(1)
                        insufficientNotice = "NEED $needed MORE ORBS"
                    }
                }
                ShopRowAction.CometTrail -> {
                    if (progressStore.isCometTrailUnlocked) {
                        progressStore.toggleCometTrail()
                    } else if (pts >= ShopCatalog.COMET_TRAIL_PRICE) {
                        pendingPurchase = PendingShopPurchase.BuyCometTrail
                    } else {
                        val needed = (ShopCatalog.COMET_TRAIL_PRICE - pts).coerceAtLeast(1)
                        insufficientNotice = "NEED $needed MORE ORBS"
                    }
                }
                is ShopRowAction.PaddleStyle -> {
                    if (progressStore.isPaddleStyleUnlocked(action.option)) {
                        progressStore.selectPaddleStyle(action.option)
                    } else if (pts >= action.option.price) {
                        pendingPurchase = PendingShopPurchase.BuyPaddleStyle(action.option)
                    } else {
                        val needed = (action.option.price - pts).coerceAtLeast(1)
                        insufficientNotice = "NEED $needed MORE ORBS"
                    }
                }
                is ShopRowAction.PaddlePatternItem -> {
                    if (progressStore.isPaddlePatternUnlocked(action.pattern)) {
                        progressStore.selectPaddlePattern(action.pattern)
                    } else if (pts >= action.pattern.price) {
                        pendingPurchase = PendingShopPurchase.BuyPaddlePattern(action.pattern)
                    } else {
                        val needed = (action.pattern.price - pts).coerceAtLeast(1)
                        insufficientNotice = "NEED $needed MORE ORBS"
                    }
                }
                is ShopRowAction.PaddleCapItem -> {
                    if (progressStore.isPaddleCapUnlocked(action.cap)) {
                        progressStore.selectCap(action.cap)
                    } else if (pts >= action.cap.price) {
                        pendingPurchase = PendingShopPurchase.BuyPaddleCap(action.cap)
                    } else {
                        val needed = (action.cap.price - pts).coerceAtLeast(1)
                        insufficientNotice = "NEED $needed MORE ORBS"
                    }
                }
            }
        }
    }

    val latestSnapshot by rememberUpdatedState(layoutSnapshot)
    val latestOnRowAction by rememberUpdatedState(onRowAction)

    val noticeStyle = remember(scale) {
        TextStyle(
            color = OrbitongColors.AlertCoral,
            fontSize = (9.5f * scale).coerceIn(8.5f, 11f).sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BasicSwipeToDismissBox(
            state = swipeState,
            modifier = Modifier.fillMaxSize(),
        ) { isBackground ->
            if (!isBackground) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(OrbitongColors.AmoledBlack)
                        .onSizeChanged { viewportSize = it },
                ) {
                    // Single virtualized Canvas viewport: 0 subcompositions, 0 LayoutNode churn on scroll
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollable(
                                state = scrollableState,
                                orientation = Orientation.Vertical,
                                reverseDirection = true,
                                flingBehavior = ScrollableDefaults.flingBehavior(),
                            )
                            .rotaryScrollable(
                                behavior = RotaryScrollableDefaults.behavior(
                                    scrollableState = scrollableState,
                                    hapticFeedbackEnabled = false,
                                ),
                                focusRequester = shopFocusRequester,
                            )
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val snap = latestSnapshot ?: return@detectTapGestures
                                    val contentPoint = Offset(
                                        x = offset.x,
                                        y = offset.y + scrollOffsetState.floatValue,
                                    )
                                    when {
                                        snap.ballTabRect.contains(contentPoint) -> {
                                            if (activeTab != ShopTab.BALL) {
                                                activeTab = ShopTab.BALL
                                                insufficientNotice = null
                                            }
                                        }
                                        snap.paddleTabRect.contains(contentPoint) -> {
                                            if (activeTab != ShopTab.PADDLE) {
                                                activeTab = ShopTab.PADDLE
                                                insufficientNotice = null
                                            }
                                        }
                                        else -> {
                                            val rowNodes = snap.rowNodes
                                            for (i in rowNodes.indices) {
                                                val row = rowNodes[i]
                                                if (contentPoint.y < row.topPx) break
                                                if (contentPoint.y <= row.bottomPx &&
                                                    contentPoint.x in row.leftPx..row.rightPx
                                                ) {
                                                    latestOnRowAction(row.action)
                                                    break
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            .orbitalPerimeterRing()
                            .curvedScrollArc(
                                scrollOffsetProvider = { scrollOffsetState.floatValue },
                                maxScrollProvider = { maxScrollState.floatValue },
                                viewportHeightProvider = { viewportHeightState.floatValue },
                            ),
                    ) {
                        val snap = layoutSnapshot ?: return@Canvas
                        val scrollY = scrollOffsetState.floatValue
                        val viewBottom = scrollY + size.height

                        // 1. Header ("SHOP" + "◆ X ORBS")
                        if (snap.headerBottomPx >= scrollY) {
                            drawText(
                                textLayoutResult = snap.headerTitleLayout,
                                topLeft = Offset(
                                    snap.headerTitleTopLeft.x,
                                    snap.headerTitleTopLeft.y - scrollY,
                                ),
                            )
                            drawText(
                                textLayoutResult = snap.orbsLayout,
                                topLeft = Offset(
                                    snap.orbsTopLeft.x,
                                    snap.orbsTopLeft.y - scrollY,
                                ),
                            )
                        }

                        // 2. Live Preview Court
                        if (snap.previewBottomPx >= scrollY && snap.previewTopLeft.y <= viewBottom) {
                            translate(
                                left = snap.previewTopLeft.x,
                                top = snap.previewTopLeft.y - scrollY,
                            ) {
                                drawOrbitalCourt(
                                    courtCenter = mainPreviewData.courtCenter,
                                    courtRadius = mainPreviewData.previewRadius,
                                    cache = mainPreviewData.courtCache,
                                )
                                if (isCometTrailEnabled) {
                                    drawCometTrail(
                                        trailX = mainPreviewData.previewTrailX,
                                        trailY = mainPreviewData.previewTrailY,
                                        trailHead = 0,
                                        trailCount = 3,
                                        ballRadius = mainPreviewData.ballRadius,
                                        trailColor = mainPreviewData.ballPrimaryColor,
                                    )
                                }
                                drawStyledBall(
                                    x = mainPreviewData.courtCenter.x,
                                    y = mainPreviewData.courtCenter.y - (mainPreviewData.previewRadius * 0.16f),
                                    cache = mainPreviewData.ballCache,
                                )
                                drawStyledPaddle(
                                    currentAngle = 270f,
                                    sweepAngle = 60f,
                                    courtCenter = mainPreviewData.courtCenter,
                                    paddleTopLeft = mainPreviewData.paddleTopLeft,
                                    paddleArcSize = mainPreviewData.paddleArcSize,
                                    cache = mainPreviewData.paddleCache,
                                )
                            }
                        }

                        // 3. Tabs ("BALL" | "PADDLE")
                        if (snap.ballTabRect.bottom >= scrollY && snap.ballTabRect.top <= viewBottom) {
                            val corner = CornerRadius(snap.tabCornerRadiusPx, snap.tabCornerRadiusPx)
                            val ballTopLeft = Offset(snap.ballTabRect.left, snap.ballTabRect.top - scrollY)
                            val paddleTopLeft = Offset(snap.paddleTabRect.left, snap.paddleTabRect.top - scrollY)
                            val ballSize = Size(snap.ballTabRect.width, snap.ballTabRect.height)
                            val paddleSize = Size(snap.paddleTabRect.width, snap.paddleTabRect.height)

                            drawRoundRect(
                                color = if (snap.ballTabSelected) OrbitongColors.OrbitalTeal else OrbitongColors.TealSurface,
                                topLeft = ballTopLeft,
                                size = ballSize,
                                cornerRadius = corner,
                            )
                            drawRoundRect(
                                color = if (snap.ballTabSelected) OrbitongColors.OrbitalTeal else OrbitongColors.TealBorderMuted,
                                topLeft = ballTopLeft,
                                size = ballSize,
                                cornerRadius = corner,
                                style = snap.tabBorderStroke,
                            )
                            drawText(
                                textLayoutResult = snap.ballTabTextLayout,
                                topLeft = Offset(snap.ballTabTextTopLeft.x, snap.ballTabTextTopLeft.y - scrollY),
                            )

                            drawRoundRect(
                                color = if (!snap.ballTabSelected) OrbitongColors.OrbitalTeal else OrbitongColors.TealSurface,
                                topLeft = paddleTopLeft,
                                size = paddleSize,
                                cornerRadius = corner,
                            )
                            drawRoundRect(
                                color = if (!snap.ballTabSelected) OrbitongColors.OrbitalTeal else OrbitongColors.TealBorderMuted,
                                topLeft = paddleTopLeft,
                                size = paddleSize,
                                cornerRadius = corner,
                                style = snap.tabBorderStroke,
                            )
                            drawText(
                                textLayoutResult = snap.paddleTabTextLayout,
                                topLeft = Offset(snap.paddleTabTextTopLeft.x, snap.paddleTabTextTopLeft.y - scrollY),
                            )
                        }

                        // 4. Virtualized Section Headers & Cosmetic Rows
                        val nodes = snap.nodes
                        for (i in nodes.indices) {
                            val node = nodes[i]
                            if (node.topPx > viewBottom) break
                            if (node.bottomPx < scrollY) continue

                            when (node) {
                                is MeasuredFeedNode.SectionNode -> {
                                    drawLine(
                                        color = node.lineColor,
                                        start = Offset(node.leftLineStart.x, node.leftLineStart.y - scrollY),
                                        end = Offset(node.leftLineEnd.x, node.leftLineEnd.y - scrollY),
                                        strokeWidth = snap.sectionLineStrokePx,
                                    )
                                    drawLine(
                                        color = node.lineColor,
                                        start = Offset(node.rightLineStart.x, node.rightLineStart.y - scrollY),
                                        end = Offset(node.rightLineEnd.x, node.rightLineEnd.y - scrollY),
                                        strokeWidth = snap.sectionLineStrokePx,
                                    )
                                    drawText(
                                        textLayoutResult = node.textLayout,
                                        topLeft = Offset(node.textTopLeft.x, node.textTopLeft.y - scrollY),
                                    )
                                }
                                is MeasuredFeedNode.RowNode -> {
                                    val rowTopLeft = Offset(node.leftPx, node.topPx - scrollY)
                                    val rowSize = Size(node.widthPx, node.heightPx)
                                    val corner = CornerRadius(node.cornerRadiusPx, node.cornerRadiusPx)

                                    drawRoundRect(
                                        color = node.bgColor,
                                        topLeft = rowTopLeft,
                                        size = rowSize,
                                        cornerRadius = corner,
                                    )
                                    drawRoundRect(
                                        color = node.borderColor,
                                        topLeft = rowTopLeft,
                                        size = rowSize,
                                        cornerRadius = corner,
                                        style = node.borderStroke,
                                    )

                                    // Exact-radius swatch drawn at (0, 0) inside translate
                                    translate(
                                        left = node.swatchCenterX,
                                        top = node.swatchCenterY - scrollY,
                                    ) {
                                        val brush = node.swatchBrush
                                        if (brush != null) {
                                            drawCircle(
                                                brush = brush,
                                                radius = node.swatchRadiusPx,
                                                center = Offset.Zero,
                                            )
                                        } else {
                                            drawCircle(
                                                color = node.swatchSolidColor,
                                                radius = node.swatchRadiusPx,
                                                center = Offset.Zero,
                                            )
                                        }
                                        node.swatchSheenBrush?.let { sheen ->
                                            drawCircle(
                                                brush = sheen,
                                                radius = node.swatchRadiusPx,
                                                center = Offset.Zero,
                                            )
                                        }
                                        if (node.hasPatternCue) {
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.72f),
                                                radius = node.swatchRadiusPx * 0.34f,
                                                center = Offset.Zero,
                                            )
                                        }
                                        if (node.swatchRimColor != Color.Transparent) {
                                            drawCircle(
                                                color = node.swatchRimColor,
                                                radius = (node.swatchRadiusPx - (node.swatchRimStroke.width * 0.5f)).coerceAtLeast(1f),
                                                center = Offset.Zero,
                                                style = node.swatchRimStroke,
                                            )
                                        }
                                    }

                                    drawText(
                                        textLayoutResult = node.titleLayout,
                                        topLeft = Offset(node.titleTopLeft.x, node.titleTopLeft.y - scrollY),
                                    )
                                    drawText(
                                        textLayoutResult = node.badgeLayout,
                                        topLeft = Offset(node.badgeTopLeft.x, node.badgeTopLeft.y - scrollY),
                                    )
                                }
                            }
                        }
                    }

                    // Always-visible floating toast when Orbs are insufficient, even if scrolled down
                    insufficientNotice?.let { notice ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = (14f * scale).coerceIn(10f, 18f).dp)
                                .background(OrbitongColors.AmoledBlack.copy(alpha = 0.94f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            BasicText(text = notice, style = noticeStyle, maxLines = 1)
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize().background(OrbitongColors.AmoledBlack))
            }
        }

        pendingPurchase?.let { currentPurchase ->
            PurchaseConfirmOverlay(
                purchase = currentPurchase,
                progressStore = progressStore,
                scale = scale,
                onConfirm = {
                    when (currentPurchase) {
                        is PendingShopPurchase.BuyBallStyle -> progressStore.buyBallStyle(currentPurchase.option)
                        is PendingShopPurchase.BuyBallShape -> progressStore.buyBallShape(currentPurchase.shape)
                        PendingShopPurchase.BuyCometTrail -> progressStore.buyCometTrail()
                        is PendingShopPurchase.BuyPaddleStyle -> progressStore.buyPaddleStyle(currentPurchase.option)
                        is PendingShopPurchase.BuyPaddlePattern -> progressStore.buyPaddlePattern(currentPurchase.pattern)
                        is PendingShopPurchase.BuyPaddleCap -> progressStore.buyPaddleCap(currentPurchase.cap)
                    }
                    pendingPurchase = null
                },
                onCancel = { pendingPurchase = null },
            )
        }
    }
}

private fun measureShopViewportLayout(
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    activeTab: ShopTab,
    totalPoints: Int,
    previewSizePx: Float,
    feed: List<ShopFeedItem>,
    typography: ShopTypographyStyles,
    textMeasurer: TextMeasurer,
    density: Density,
    scale: Float,
): ShopViewportLayout {
    val cx = viewportWidthPx / 2f
    val topPadPx = with(density) { (22f * scale).coerceIn(18f, 30f).dp.toPx() }
    val bottomPadPx = with(density) { (30f * scale).coerceIn(24f, 38f).dp.toPx() }
    val itemGapPx = with(density) { (4f * scale).coerceIn(3f, 6f).dp.toPx() }
    val tabGapPx = with(density) { 6.dp.toPx() }
    val tabHeightPx = with(density) { (27f * scale).coerceIn(25f, 33f).dp.toPx() }
    val rowHeightPx = with(density) { (33f * scale).coerceIn(29f, 38f).dp.toPx() }
    val rowPadHPx = with(density) { 12.dp.toPx() }
    val titleLeftGapPx = with(density) { 8.dp.toPx() }
    val titleRightGapPx = with(density) { 4.dp.toPx() }
    val swatchDiameterPx = with(density) { (11f * scale).coerceIn(10f, 13f).dp.toPx() }
    val swatchRadiusPx = swatchDiameterPx / 2f
    val sectionTopExtraPx = with(density) { 5.dp.toPx() }
    val sectionBottomPadPx = with(density) { 1.dp.toPx() }
    val sectionTextGapPx = with(density) { 6.dp.toPx() }
    val thinPx = with(density) { 1.dp.toPx() }
    val equippedPx = with(density) { 1.25.dp.toPx() }
    val thinStroke = Stroke(width = thinPx)
    val equippedStroke = Stroke(width = equippedPx)
    val swatchRimStroke = Stroke(width = (swatchRadiusPx * 0.24f).coerceAtLeast(1f))

    var cursorY = topPadPx

    // Header
    val headerTitleLayout = textMeasurer.measure(text = "SHOP", style = typography.headerTitle, maxLines = 1)
    val headerTitleTopLeft = Offset(cx - (headerTitleLayout.size.width / 2f), cursorY)
    cursorY += headerTitleLayout.size.height

    val orbsLayout = textMeasurer.measure(text = "◆ $totalPoints ORBS", style = typography.headerOrbs, maxLines = 1)
    val orbsTopLeft = Offset(cx - (orbsLayout.size.width / 2f), cursorY)
    cursorY += orbsLayout.size.height
    val headerBottomPx = cursorY

    cursorY += itemGapPx

    // Preview
    val previewTopLeft = Offset(cx - (previewSizePx / 2f), cursorY)
    cursorY += previewSizePx
    val previewBottomPx = cursorY

    cursorY += itemGapPx

    // Tabs
    val tabsWidthPx = viewportWidthPx * 0.76f
    val singleTabWidthPx = (tabsWidthPx - tabGapPx) / 2f
    val tabsLeftPx = (viewportWidthPx - tabsWidthPx) / 2f
    val ballTabRect = Rect(tabsLeftPx, cursorY, tabsLeftPx + singleTabWidthPx, cursorY + tabHeightPx)
    val paddleTabLeft = tabsLeftPx + singleTabWidthPx + tabGapPx
    val paddleTabRect = Rect(paddleTabLeft, cursorY, paddleTabLeft + singleTabWidthPx, cursorY + tabHeightPx)
    val ballSelected = activeTab == ShopTab.BALL

    val ballTabTextLayout = textMeasurer.measure(
        text = "BALL",
        style = if (ballSelected) typography.tabSelected else typography.tabUnselected,
        maxLines = 1,
    )
    val ballTabTextTopLeft = Offset(
        ballTabRect.left + ((ballTabRect.width - ballTabTextLayout.size.width) / 2f),
        ballTabRect.top + ((ballTabRect.height - ballTabTextLayout.size.height) / 2f),
    )

    val paddleTabTextLayout = textMeasurer.measure(
        text = "PADDLE",
        style = if (!ballSelected) typography.tabSelected else typography.tabUnselected,
        maxLines = 1,
    )
    val paddleTabTextTopLeft = Offset(
        paddleTabRect.left + ((paddleTabRect.width - paddleTabTextLayout.size.width) / 2f),
        paddleTabRect.top + ((paddleTabRect.height - paddleTabTextLayout.size.height) / 2f),
    )

    cursorY += tabHeightPx

    val sectionWidthPx = viewportWidthPx * 0.78f
    val sectionLeftPx = (viewportWidthPx - sectionWidthPx) / 2f
    val sectionRightPx = sectionLeftPx + sectionWidthPx
    val sectionSp = (9.5f * scale).coerceIn(8.5f, 11.5f).sp

    val rowWidthPx = viewportWidthPx * 0.80f
    val rowLeftPx = (viewportWidthPx - rowWidthPx) / 2f
    val rowRightPx = rowLeftPx + rowWidthPx
    val rowCornerRadiusPx = rowHeightPx / 2f

    val nodes = ArrayList<MeasuredFeedNode>(feed.size)
    val rowNodes = ArrayList<MeasuredFeedNode.RowNode>(feed.size)

    for (i in feed.indices) {
        cursorY += itemGapPx
        when (val item = feed[i]) {
            is ShopFeedItem.Section -> {
                cursorY += sectionTopExtraPx
                val sectionStyle = TextStyle(
                    color = item.accentColor,
                    fontSize = sectionSp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                )
                val textLayout = textMeasurer.measure(text = item.title, style = sectionStyle, maxLines = 1)
                val textW = textLayout.size.width.toFloat()
                val textH = textLayout.size.height.toFloat()
                val textX = cx - (textW / 2f)
                val textY = cursorY
                val midY = textY + (textH / 2f)
                val leftEndX = (textX - sectionTextGapPx).coerceAtLeast(sectionLeftPx)
                val rightStartX = (textX + textW + sectionTextGapPx).coerceAtMost(sectionRightPx)
                val bottomY = textY + textH + sectionBottomPadPx

                nodes.add(
                    MeasuredFeedNode.SectionNode(
                        topPx = textY,
                        bottomPx = bottomY,
                        textLayout = textLayout,
                        textTopLeft = Offset(textX, textY),
                        leftLineStart = Offset(sectionLeftPx, midY),
                        leftLineEnd = Offset(leftEndX, midY),
                        rightLineStart = Offset(rightStartX, midY),
                        rightLineEnd = Offset(sectionRightPx, midY),
                        lineColor = item.accentColor.copy(alpha = 0.40f),
                    ),
                )
                cursorY = bottomY
            }
            is ShopFeedItem.CosmeticRow -> {
                val topY = cursorY
                val bottomY = topY + rowHeightPx

                val bgColor = when {
                    item.isEquipped -> OrbitongColors.TealSurfaceElevated
                    !item.isMod && item.rarity == CosmeticRarity.LEGENDARY -> Color(0xFF1A1506)
                    else -> OrbitongColors.TealSurface
                }
                val borderColor = when {
                    item.isEquipped -> OrbitongColors.OrbitalTeal
                    !item.isMod && item.rarity != CosmeticRarity.COMMON -> item.rarity.accentColor.copy(alpha = 0.55f)
                    else -> OrbitongColors.TealBorderMuted
                }
                val borderStroke = if (item.isEquipped) equippedStroke else thinStroke

                val labelStyle = when {
                    item.isEquipped && item.rarity == CosmeticRarity.LEGENDARY && !item.isMod -> typography.labelLegendaryUnlocked
                    item.isEquipped -> typography.labelEquipped
                    item.isMod -> if (item.isUnlocked) typography.labelCommonUnlocked else typography.labelCommonLocked
                    item.rarity == CosmeticRarity.LEGENDARY -> if (item.isUnlocked) typography.labelLegendaryUnlocked else typography.labelLegendaryLocked
                    item.rarity == CosmeticRarity.EPIC -> if (item.isUnlocked) typography.labelEpicUnlocked else typography.labelEpicLocked
                    item.rarity == CosmeticRarity.RARE -> if (item.isUnlocked) typography.labelRareUnlocked else typography.labelRareLocked
                    else -> if (item.isUnlocked) typography.labelCommonUnlocked else typography.labelCommonLocked
                }

                val badgeStyle = when {
                    item.isEquipped -> typography.badgeEquipped
                    item.isUnlocked -> typography.badgeUnlocked
                    item.canAfford -> typography.badgePriceAfford
                    else -> typography.badgePriceLocked
                }

                val badgeLayout = textMeasurer.measure(text = item.badgeText, style = badgeStyle, maxLines = 1)
                val badgeW = badgeLayout.size.width.toFloat()
                val badgeH = badgeLayout.size.height.toFloat()
                val badgeX = rowRightPx - rowPadHPx - badgeW
                val badgeY = topY + ((rowHeightPx - badgeH) / 2f)

                val swatchCenterX = rowLeftPx + rowPadHPx + swatchRadiusPx
                val swatchCenterY = topY + (rowHeightPx / 2f)
                val titleStartX = swatchCenterX + swatchRadiusPx + titleLeftGapPx
                val maxTitleWidthPx = (badgeX - titleRightGapPx - titleStartX).roundToInt().coerceAtLeast(1)

                val titleLayout = textMeasurer.measure(
                    text = item.title,
                    style = labelStyle,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxTitleWidthPx),
                )
                val titleY = topY + ((rowHeightPx - titleLayout.size.height) / 2f)

                // Exact-radius Brush centered at (0, 0) for Mali-G68 GPU efficiency
                val swatchBrush = if (item.colors.size > 1) {
                    Brush.linearGradient(
                        colors = item.colors,
                        start = Offset(-swatchRadiusPx, -swatchRadiusPx),
                        end = Offset(swatchRadiusPx, swatchRadiusPx),
                    )
                } else {
                    null
                }
                val swatchSheenBrush = when (item.finish) {
                    CosmeticFinish.MATTE -> null
                    CosmeticFinish.BRUSHED_METAL -> Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                        start = Offset(-swatchRadiusPx, -swatchRadiusPx),
                        end = Offset(swatchRadiusPx, swatchRadiusPx),
                    )
                    CosmeticFinish.CHROME -> Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.65f), Color.Transparent, Color.White.copy(alpha = 0.25f)),
                        start = Offset(-swatchRadiusPx, -swatchRadiusPx),
                        end = Offset(swatchRadiusPx, swatchRadiusPx),
                    )
                    CosmeticFinish.GOLD -> Brush.linearGradient(
                        colors = listOf(Color(0xFFFFF8E1).copy(alpha = 0.72f), Color.Transparent),
                        start = Offset(-swatchRadiusPx, -swatchRadiusPx),
                        end = Offset(swatchRadiusPx, swatchRadiusPx),
                    )
                }
                val swatchRimColor = when (item.finish) {
                    CosmeticFinish.MATTE -> Color.Transparent
                    CosmeticFinish.BRUSHED_METAL -> Color(0xFFE0F7FA).copy(alpha = 0.60f)
                    CosmeticFinish.CHROME -> Color.White.copy(alpha = 0.78f)
                    CosmeticFinish.GOLD -> Color(0xFFFFF8E1).copy(alpha = 0.90f)
                }

                val rowNode = MeasuredFeedNode.RowNode(
                    topPx = topY,
                    bottomPx = bottomY,
                    leftPx = rowLeftPx,
                    rightPx = rowRightPx,
                    widthPx = rowWidthPx,
                    heightPx = rowHeightPx,
                    cornerRadiusPx = rowCornerRadiusPx,
                    bgColor = bgColor,
                    borderColor = borderColor,
                    borderStroke = borderStroke,
                    swatchCenterX = swatchCenterX,
                    swatchCenterY = swatchCenterY,
                    swatchRadiusPx = swatchRadiusPx,
                    swatchSolidColor = item.colors.first(),
                    swatchBrush = swatchBrush,
                    swatchSheenBrush = swatchSheenBrush,
                    swatchRimColor = swatchRimColor,
                    swatchRimStroke = swatchRimStroke,
                    hasPatternCue = item.stylePattern != StylePattern.NONE && item.finish == CosmeticFinish.MATTE,
                    titleLayout = titleLayout,
                    titleTopLeft = Offset(titleStartX, titleY),
                    badgeLayout = badgeLayout,
                    badgeTopLeft = Offset(badgeX, badgeY),
                    action = item.action,
                )
                nodes.add(rowNode)
                rowNodes.add(rowNode)
                cursorY = bottomY
            }
        }
    }

    val totalContentHeightPx = cursorY + bottomPadPx
    val maxScrollPx = (totalContentHeightPx - viewportHeightPx).coerceAtLeast(0f)

    return ShopViewportLayout(
        headerTitleLayout = headerTitleLayout,
        headerTitleTopLeft = headerTitleTopLeft,
        orbsLayout = orbsLayout,
        orbsTopLeft = orbsTopLeft,
        headerBottomPx = headerBottomPx,
        previewTopLeft = previewTopLeft,
        previewBottomPx = previewBottomPx,
        ballTabRect = ballTabRect,
        paddleTabRect = paddleTabRect,
        tabCornerRadiusPx = tabHeightPx / 2f,
        ballTabSelected = ballSelected,
        ballTabTextLayout = ballTabTextLayout,
        ballTabTextTopLeft = ballTabTextTopLeft,
        paddleTabTextLayout = paddleTabTextLayout,
        paddleTabTextTopLeft = paddleTabTextTopLeft,
        tabBorderStroke = thinStroke,
        sectionLineStrokePx = thinPx,
        nodes = nodes,
        rowNodes = rowNodes,
        maxScrollPx = maxScrollPx,
    )
}

private fun buildBallShopFeed(
    progressStore: PlayerProgressStore,
    equippedBall: BallStyleOption,
    equippedShape: BallShape,
    isCometTrailEnabled: Boolean,
    isCometTrailUnlocked: Boolean,
    totalPoints: Int,
): List<ShopFeedItem> = buildList(
    capacity = ShopCatalog.styles.size + BallShape.entries.size + 7,
) {
    fun addBallStyleTier(rarity: CosmeticRarity, styles: List<BallStyleOption>) {
        add(ShopFeedItem.Section(rarity.label, rarity.accentColor))
        for (option in styles) {
            val unlocked = progressStore.isBallStyleUnlocked(option)
            val equipped = option.id == equippedBall.id
            add(
                ShopFeedItem.CosmeticRow(
                    title = option.name,
                    colors = option.colors,
                    finish = option.finish,
                    stylePattern = option.pattern,
                    rarity = option.rarity,
                    isMod = false,
                    isUnlocked = unlocked,
                    isEquipped = equipped,
                    badgeText = when {
                        equipped -> "ON"
                        unlocked -> "USE"
                        else -> "◆ ${option.price}"
                    },
                    canAfford = totalPoints >= option.price,
                    action = ShopRowAction.BallStyle(option),
                ),
            )
        }
    }

    addBallStyleTier(CosmeticRarity.COMMON, ShopCatalog.commonStyles)
    addBallStyleTier(CosmeticRarity.RARE, ShopCatalog.rareStyles)
    addBallStyleTier(CosmeticRarity.EPIC, ShopCatalog.epicStyles)
    addBallStyleTier(CosmeticRarity.LEGENDARY, ShopCatalog.legendaryStyles)

    add(ShopFeedItem.Section("MODS", OrbitongColors.TextMutedTeal))
    for (shape in BallShape.entries) {
        val unlocked = progressStore.isBallShapeUnlocked(shape)
        val equipped = shape == equippedShape
        add(
            ShopFeedItem.CosmeticRow(
                title = shape.label,
                colors = equippedBall.colors,
                finish = equippedBall.finish,
                stylePattern = equippedBall.pattern,
                rarity = shape.rarity,
                isMod = true,
                isUnlocked = unlocked,
                isEquipped = equipped,
                badgeText = when {
                    equipped -> "ON"
                    unlocked -> "USE"
                    else -> "◆ ${shape.price}"
                },
                canAfford = totalPoints >= shape.price,
                action = ShopRowAction.BallShapeItem(shape),
            ),
        )
    }

    add(
        ShopFeedItem.CosmeticRow(
            title = "Comet Trail",
            colors = equippedBall.colors,
            finish = equippedBall.finish,
            stylePattern = equippedBall.pattern,
            rarity = CosmeticRarity.EPIC,
            isMod = true,
            isUnlocked = isCometTrailUnlocked,
            isEquipped = isCometTrailEnabled,
            badgeText = when {
                isCometTrailEnabled -> "ON"
                isCometTrailUnlocked -> "OFF"
                else -> "◆ ${ShopCatalog.COMET_TRAIL_PRICE}"
            },
            canAfford = totalPoints >= ShopCatalog.COMET_TRAIL_PRICE,
            action = ShopRowAction.CometTrail,
        ),
    )
}

private fun buildPaddleShopFeed(
    progressStore: PlayerProgressStore,
    equippedPaddle: PaddleStyleOption,
    equippedPattern: PaddlePattern,
    equippedCap: PaddleCapStyle,
    totalPoints: Int,
): List<ShopFeedItem> = buildList(
    capacity = ShopCatalog.styles.size + PaddlePattern.entries.size + PaddleCapStyle.entries.size + 6,
) {
    fun addPaddleStyleTier(rarity: CosmeticRarity, styles: List<PaddleStyleOption>) {
        add(ShopFeedItem.Section(rarity.label, rarity.accentColor))
        for (option in styles) {
            val unlocked = progressStore.isPaddleStyleUnlocked(option)
            val equipped = option.id == equippedPaddle.id
            add(
                ShopFeedItem.CosmeticRow(
                    title = option.name,
                    colors = option.colors,
                    finish = option.finish,
                    stylePattern = option.pattern,
                    rarity = option.rarity,
                    isMod = false,
                    isUnlocked = unlocked,
                    isEquipped = equipped,
                    badgeText = when {
                        equipped -> "ON"
                        unlocked -> "USE"
                        else -> "◆ ${option.price}"
                    },
                    canAfford = totalPoints >= option.price,
                    action = ShopRowAction.PaddleStyle(option),
                ),
            )
        }
    }

    addPaddleStyleTier(CosmeticRarity.COMMON, ShopCatalog.commonStyles)
    addPaddleStyleTier(CosmeticRarity.RARE, ShopCatalog.rareStyles)
    addPaddleStyleTier(CosmeticRarity.EPIC, ShopCatalog.epicStyles)
    addPaddleStyleTier(CosmeticRarity.LEGENDARY, ShopCatalog.legendaryStyles)

    add(ShopFeedItem.Section("MODS", OrbitongColors.TextMutedTeal))
    for (pattern in PaddlePattern.entries) {
        val unlocked = progressStore.isPaddlePatternUnlocked(pattern)
        val equipped = pattern == equippedPattern
        add(
            ShopFeedItem.CosmeticRow(
                title = pattern.label,
                colors = equippedPaddle.colors,
                finish = equippedPaddle.finish,
                stylePattern = equippedPaddle.pattern,
                rarity = pattern.rarity,
                isMod = true,
                isUnlocked = unlocked,
                isEquipped = equipped,
                badgeText = when {
                    equipped -> "ON"
                    unlocked -> "USE"
                    else -> "◆ ${pattern.price}"
                },
                canAfford = totalPoints >= pattern.price,
                action = ShopRowAction.PaddlePatternItem(pattern),
            ),
        )
    }

    for (cap in PaddleCapStyle.entries) {
        val unlocked = progressStore.isPaddleCapUnlocked(cap)
        val equipped = cap == equippedCap
        add(
            ShopFeedItem.CosmeticRow(
                title = "${cap.label} Ends",
                colors = equippedPaddle.colors,
                finish = equippedPaddle.finish,
                stylePattern = equippedPaddle.pattern,
                rarity = cap.rarity,
                isMod = true,
                isUnlocked = unlocked,
                isEquipped = equipped,
                badgeText = when {
                    equipped -> "ON"
                    unlocked -> "USE"
                    else -> "◆ ${cap.price}"
                },
                canAfford = totalPoints >= cap.price,
                action = ShopRowAction.PaddleCapItem(cap),
            ),
        )
    }
}

@Composable
private fun ShopPreviewCanvas(
    data: ShopPreviewRenderData,
    showTrail: Boolean,
) {
    Canvas(modifier = Modifier.size(data.previewSizeDp.dp)) {
        drawOrbitalCourt(
            courtCenter = data.courtCenter,
            courtRadius = data.previewRadius,
            cache = data.courtCache,
        )
        if (showTrail) {
            drawCometTrail(
                trailX = data.previewTrailX,
                trailY = data.previewTrailY,
                trailHead = 0,
                trailCount = 3,
                ballRadius = data.ballRadius,
                trailColor = data.ballPrimaryColor,
            )
        }
        drawStyledBall(
            x = data.courtCenter.x,
            y = data.courtCenter.y - (data.previewRadius * 0.16f),
            cache = data.ballCache,
        )
        drawStyledPaddle(
            currentAngle = 270f,
            sweepAngle = 60f,
            courtCenter = data.courtCenter,
            paddleTopLeft = data.paddleTopLeft,
            paddleArcSize = data.paddleArcSize,
            cache = data.paddleCache,
        )
    }
}

@Composable
private fun PurchaseConfirmOverlay(
    purchase: PendingShopPurchase,
    progressStore: PlayerProgressStore,
    scale: Float,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val previewBallStyle = when (purchase) {
        is PendingShopPurchase.BuyBallStyle -> purchase.option
        else -> progressStore.equippedBallStyle
    }
    val previewBallShape = when (purchase) {
        is PendingShopPurchase.BuyBallShape -> purchase.shape
        else -> progressStore.equippedBallShape
    }
    val previewPaddleStyle = when (purchase) {
        is PendingShopPurchase.BuyPaddleStyle -> purchase.option
        else -> progressStore.equippedPaddleStyle
    }
    val previewPaddlePattern = when (purchase) {
        is PendingShopPurchase.BuyPaddlePattern -> purchase.pattern
        else -> progressStore.equippedPaddlePattern
    }
    val previewPaddleCap = when (purchase) {
        is PendingShopPurchase.BuyPaddleCap -> purchase.cap.strokeCap
        else -> progressStore.equippedCap.strokeCap
    }
    val previewTrail = (purchase is PendingShopPurchase.BuyCometTrail) || progressStore.isCometTrailEnabled
    val remaining = (progressStore.totalPoints - purchase.price).coerceAtLeast(0)

    val previewData = rememberShopPreviewRenderData(
        ballStyle = previewBallStyle,
        ballShape = previewBallShape,
        paddleStyle = previewPaddleStyle,
        paddlePattern = previewPaddlePattern,
        paddleCap = previewPaddleCap,
        scale = scale,
        previewSizeDp = (46f * scale).coerceIn(40f, 54f),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitongColors.AmoledBlack)
            .orbitalPerimeterRing(highlightStartAngle = 225f, highlightSweepAngle = 90f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ShopPreviewCanvas(
            data = previewData,
            showTrail = previewTrail,
        )
        Spacer(modifier = Modifier.height(4.dp))
        BasicText(
            text = "Buy ${purchase.title}?",
            style = TextStyle(
                color = Color.White,
                fontSize = (13f * scale).coerceIn(11.5f, 15f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(
            text = "${purchase.price} ORBS • BAL $remaining",
            style = TextStyle(
                color = OrbitongColors.OrbitalTeal,
                fontFeatureSettings = "tnum",
                fontSize = (10.5f * scale).coerceIn(9.5f, 12.5f).sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OrbitalPillButton(
            label = "BUY",
            scale = scale,
            primary = true,
            fontSizeSp = 11.5f,
            onClick = onConfirm,
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .height((32f * scale).coerceIn(28f, 38f).dp),
        )
        Spacer(modifier = Modifier.height(5.dp))
        OrbitalPillButton(
            label = "CANCEL",
            scale = scale,
            fontSizeSp = 10.5f,
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .height((30f * scale).coerceIn(26f, 36f).dp),
        )
    }
}
