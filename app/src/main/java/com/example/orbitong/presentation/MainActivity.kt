package com.example.orbitong.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.foundation.SwipeToDismissValue
import androidx.wear.compose.foundation.rememberSwipeToDismissBoxState
import androidx.wear.compose.material.SwipeToDismissBox
import androidx.wear.compose.material.Text
import com.example.orbitong.presentation.theme.OrbitongColors
import com.example.orbitong.presentation.theme.WearOSAppTheme
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

// --- V3.5 Orbitong: Futuristic Teal & AMOLED Black Circular UI Overhaul ---
private const val INITIAL_PADDLE_ANGLE = 270f
private const val BASE_SCREEN_SIZE = 390f
private val ACCENT_COLOR = OrbitongColors.OrbitalTeal

enum class Difficulty(val displayName: String, val orbMultiplier: Int) {
    NORMAL("EASY", 1),
    HARD("HARD", 2),
}

sealed class Screen {
    object Menu : Screen()
    object Game : Screen()
    object Leaderboard : Screen()
    object Shop : Screen()
}

object FirestoreManager {
    fun warmUp() {
        runCatching { FirebaseFirestore.getInstance() }
    }

    fun saveScore(difficulty: Difficulty, score: Int) {
        if (score <= 0) return
        runCatching {
            val db = FirebaseFirestore.getInstance()
            val collectionName = if (difficulty == Difficulty.HARD) "scores_hard" else "scores_normal"
            val scoreData = hashMapOf(
                "score" to score,
                "timestamp" to System.currentTimeMillis(),
            )
            db.collection(collectionName).add(scoreData)
        }
    }

    suspend fun getTopScoresSuspend(difficulty: Difficulty): List<Int> =
        suspendCancellableCoroutine { continuation ->
            runCatching {
                val db = FirebaseFirestore.getInstance()
                val collectionName = if (difficulty == Difficulty.HARD) "scores_hard" else "scores_normal"
                db.collection(collectionName)
                    .orderBy("score", Query.Direction.DESCENDING)
                    .limit(5)
                    .get()
                    .addOnSuccessListener { result ->
                        if (continuation.isActive) {
                            val scores = result.documents.mapNotNull { it.getLong("score")?.toInt() }
                            continuation.resume(scores)
                        }
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(emptyList())
                        }
                    }
            }.onFailure {
                if (continuation.isActive) {
                    continuation.resume(emptyList())
                }
            }
        }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            WearOSAppTheme {
                PongGame()
            }
        }
    }
}

// GameState tracks the ball and game metadata.
// Non-UI variables (velocities, cooldown) are plain properties to avoid Compose state churn.
class GameState {
    var difficulty by mutableStateOf(Difficulty.NORMAL)
    var ballX by mutableFloatStateOf(0f)
    var ballY by mutableFloatStateOf(0f)
    var isGameRunning by mutableStateOf(value = false)
    var isPaused by mutableStateOf(false)
    var score by mutableIntStateOf(0)

    var ballVelocityX = 0f
    var ballVelocityY = 0f
    var collisionCooldownMs = 0f
    var hasBankedRunPoints = false

    val trailX = FloatArray(TRAIL_LENGTH)
    val trailY = FloatArray(TRAIL_LENGTH)
    var trailHead = 0
    var trailCount = 0
    var trailSampleAccumMs = 0f

    companion object {
        const val TRAIL_LENGTH = 5
    }
}

fun Float.sq() = this * this

@Composable
fun PongGame() {
    var screenDimensions by remember { mutableStateOf(Size(0f, 0f)) }
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Menu) }
    // Stored in a state holder and read only in Draw/frame scope to avoid recomposition on bezel/drag input
    val paddleAngleState = remember { mutableFloatStateOf(INITIAL_PADDLE_ANGLE) }

    val context = LocalContext.current
    val progressStore = remember(context) { PlayerProgressStore(context) }
    val gameState = remember { GameState() }
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val windowInfo = LocalWindowInfo.current
    var hadWindowFocus by remember { mutableStateOf(false) }

    val bankRunPoints: () -> Unit = {
        if (!gameState.hasBankedRunPoints) {
            gameState.hasBankedRunPoints = true
            if (gameState.score > 0) {
                val earnedOrbs = (gameState.score.toLong() * gameState.difficulty.orbMultiplier)
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt()
                progressStore.addPoints(earnedOrbs)
            }
        }
    }

    // Pre-warm Firestore off the main thread so first Game Over or Leaderboard never hitches
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            FirestoreManager.warmUp()
        }
    }

    // Keep screen awake ONLY during active unpaused play (essential for bezel-only play on GW4 Classic)
    val keepScreenOn = (currentScreen == Screen.Game) && gameState.isGameRunning && !gameState.isPaused
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    // Auto-pause when One UI Watch 8 backgrounds or pauses the activity (wrist drop, notification, palm cover)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if ((event == Lifecycle.Event.ON_PAUSE) &&
                (currentScreen == Screen.Game) &&
                gameState.isGameRunning
            ) {
                gameState.isPaused = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Auto-pause if window focus is lost after being focused (e.g., quick panel or incoming alert)
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            hadWindowFocus = true
        } else if (hadWindowFocus && currentScreen == Screen.Game && gameState.isGameRunning) {
            gameState.isPaused = true
        }
    }

    // Handle GW4 Classic bottom hardware Back button & predictive back cleanly
    BackHandler(enabled = currentScreen != Screen.Menu) {
        when (currentScreen) {
            Screen.Leaderboard, Screen.Shop -> currentScreen = Screen.Menu
            Screen.Game -> {
                if (gameState.isGameRunning && !gameState.isPaused) {
                    gameState.isPaused = true
                } else {
                    bankRunPoints()
                    gameState.isGameRunning = false
                    gameState.isPaused = false
                    currentScreen = Screen.Menu
                }
            }
            Screen.Menu -> Unit
        }
    }

    // Dynamic parameters based on difficulty
    val paddleSweepAngle = if (gameState.difficulty == Difficulty.HARD) 18.0f else 25.0f
    val bezelSensitivity = if (gameState.difficulty == Difficulty.HARD) 0.15f else 0.2f

    val minDimension = minOf(screenDimensions.width, screenDimensions.height)
    val displayScale = if (minDimension > 0f) (minDimension / BASE_SCREEN_SIZE).coerceIn(0.65f, 1.6f) else 1f

    val startGame: (Difficulty) -> Unit = { selectedDifficulty ->
        val minDim = minOf(screenDimensions.width, screenDimensions.height)
        if (minDim > 0f) {
            gameState.difficulty = selectedDifficulty
            val scale = (minDim / BASE_SCREEN_SIZE).coerceIn(0.65f, 1.6f)

            // Scaled initial velocity in pixels/second
            val activeInitialSpeed = (if (selectedDifficulty == Difficulty.HARD) 240f else 150f) * scale

            // Corrected initial angle: Points strictly towards the paddle (270 deg = 1.5 * PI) with +/- 30 deg spread
            val angleSpread = PI / 6.0
            val initialAngle = Random.nextDouble(1.5 * PI - angleSpread, 1.5 * PI + angleSpread).toFloat()

            val cx = screenDimensions.width / 2f
            val cy = screenDimensions.height / 2f

            paddleAngleState.floatValue = INITIAL_PADDLE_ANGLE
            gameState.ballX = cx
            gameState.ballY = cy
            gameState.ballVelocityX = activeInitialSpeed * cos(initialAngle)
            gameState.ballVelocityY = activeInitialSpeed * sin(initialAngle)
            gameState.score = 0
            gameState.collisionCooldownMs = 0f
            gameState.hasBankedRunPoints = false
            gameState.trailHead = 0
            gameState.trailCount = 0
            gameState.trailSampleAccumMs = 0f
            gameState.isPaused = false
            gameState.isGameRunning = true
            currentScreen = Screen.Game
        }
    }

    val restartGame: () -> Unit = {
        startGame(gameState.difficulty)
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { screenDimensions = Size(it.width.toFloat(), it.height.toFloat()) }
            .onRotaryScrollEvent { event ->
                if (currentScreen == Screen.Game && gameState.isGameRunning && !gameState.isPaused) {
                    val newAngle = paddleAngleState.floatValue + event.verticalScrollPixels * bezelSensitivity
                    paddleAngleState.floatValue = ((newAngle % 360f) + 360f) % 360f
                    true
                } else {
                    false
                }
            }
            .focusRequester(focusRequester)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        // Re-request focus whenever active gameplay resumes or regains window focus so bezel never stops working
        LaunchedEffect(currentScreen, gameState.isGameRunning, gameState.isPaused, windowInfo.isWindowFocused) {
            if (currentScreen == Screen.Game &&
                gameState.isGameRunning &&
                !gameState.isPaused &&
                windowInfo.isWindowFocused
            ) {
                runCatching { focusRequester.requestFocus() }
            }
        }

        when (currentScreen) {
            Screen.Menu -> MenuScreen(
                totalPoints = progressStore.totalPoints,
                onStartGame = { diff -> startGame(diff) },
                onOpenShop = { currentScreen = Screen.Shop },
                onOpenLeaderboard = { currentScreen = Screen.Leaderboard },
                scale = displayScale,
            )
            Screen.Shop -> ShopScreen(
                progressStore = progressStore,
                onBack = { currentScreen = Screen.Menu },
                scale = displayScale
            )
            Screen.Leaderboard -> LeaderboardScreen(
                onBack = { currentScreen = Screen.Menu },
                scale = displayScale
            )
            Screen.Game -> {
                GameContent(
                    screenDimensions = screenDimensions,
                    scale = displayScale,
                    gameState = gameState,
                    ballStyle = progressStore.equippedBallStyle,
                    ballShape = progressStore.equippedBallShape,
                    cometTrailEnabled = progressStore.isCometTrailEnabled,
                    paddleStyle = progressStore.equippedPaddleStyle,
                    paddlePattern = progressStore.equippedPaddlePattern,
                    paddleCap = progressStore.equippedCap.strokeCap,
                    totalPointsProvider = { progressStore.totalPoints },
                    onBankPoints = bankRunPoints,
                    paddleAngleProvider = { paddleAngleState.floatValue },
                    onPaddleAngleChange = { newAngle ->
                        paddleAngleState.floatValue = ((newAngle % 360f) + 360f) % 360f
                    },
                    paddleSweepAngle = paddleSweepAngle,
                    onResume = {
                        gameState.isPaused = false
                        runCatching { focusRequester.requestFocus() }
                    },
                    restartGame = restartGame,
                    goHome = {
                        bankRunPoints()
                        gameState.isGameRunning = false
                        gameState.isPaused = false
                        currentScreen = Screen.Menu
                    }
                )
            }
        }
    }
}

@Composable
fun MenuScreen(
    totalPoints: Int,
    onStartGame: (Difficulty) -> Unit,
    onOpenShop: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    scale: Float,
) {
    // Clockwise orbital traversal: 0 = Easy (TL), 1 = Hard (TR), 2 = Scores (BR), 3 = Shop (BL)
    var focusedIndex by remember { mutableIntStateOf(0) }
    var rotaryAccum by remember { mutableFloatStateOf(0f) }
    val menuFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { menuFocusRequester.requestFocus() }
    }

    val activateFocused: () -> Unit = {
        when (focusedIndex) {
            0 -> onStartGame(Difficulty.NORMAL)
            1 -> onStartGame(Difficulty.HARD)
            2 -> onOpenLeaderboard()
            else -> onOpenShop()
        }
    }

    val highlightStartAngle = when (focusedIndex) {
        0 -> 200f
        1 -> 290f
        2 -> 20f
        else -> 110f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitongColors.AmoledBlack)
            .orbitalPerimeterRing(
                highlightStartAngle = highlightStartAngle,
                highlightSweepAngle = 50f,
            )
            .onRotaryScrollEvent { event ->
                rotaryAccum += event.verticalScrollPixels
                val threshold = 24f
                if (rotaryAccum >= threshold) {
                    rotaryAccum = 0f
                    focusedIndex = (focusedIndex + 1) % 4
                } else if (rotaryAccum <= -threshold) {
                    rotaryAccum = 0f
                    focusedIndex = (focusedIndex + 3) % 4
                }
                true
            }
            .onKeyEvent { keyEvent ->
                if ((keyEvent.type == KeyEventType.KeyUp) &&
                    ((keyEvent.key == Key.DirectionCenter) || (keyEvent.key == Key.Enter))
                ) {
                    activateFocused()
                    true
                } else {
                    false
                }
            }
            .focusRequester(menuFocusRequester)
            .focusable(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "ORBITONG",
                color = Color.White,
                fontSize = (16.5f * scale).coerceIn(14.5f, 19f).sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.6.sp,
            )
            Spacer(modifier = Modifier.height((3f * scale).coerceIn(2f, 5f).dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .background(OrbitongColors.TealSurface, CircleShape)
                    .border(1.dp, OrbitongColors.TealBorderMuted, CircleShape)
                    .clickable(onClick = onOpenShop)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "◆ $totalPoints ORBS",
                    color = ACCENT_COLOR,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = (10f * scale).coerceIn(9f, 12f).sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height((8f * scale).coerceIn(6f, 11f).dp))

            // Upper equator (widest chord): 1-tap Easy & Hard launch tiles
            Row(
                horizontalArrangement = Arrangement.spacedBy((6f * scale).coerceIn(4f, 8f).dp),
                modifier = Modifier.fillMaxWidth(0.84f),
            ) {
                OrbitalPillButton(
                    label = Difficulty.NORMAL.displayName,
                    scale = scale,
                    focused = focusedIndex == 0,
                    fontSizeSp = 11.5f,
                    onClick = { onStartGame(Difficulty.NORMAL) },
                    modifier = Modifier
                        .weight(1f)
                        .height((38f * scale).coerceIn(34f, 44f).dp),
                )
                OrbitalPillButton(
                    label = Difficulty.HARD.displayName,
                    scale = scale,
                    focused = focusedIndex == 1,
                    accentColor = OrbitongColors.DeepNeonTeal,
                    fontSizeSp = 11.5f,
                    onClick = { onStartGame(Difficulty.HARD) },
                    modifier = Modifier
                        .weight(1f)
                        .height((38f * scale).coerceIn(34f, 44f).dp),
                )
            }

            Spacer(modifier = Modifier.height((6f * scale).coerceIn(4f, 8f).dp))

            // Lower equator: Shop & Leaderboard tiles
            Row(
                horizontalArrangement = Arrangement.spacedBy((6f * scale).coerceIn(4f, 8f).dp),
                modifier = Modifier.fillMaxWidth(0.78f),
            ) {
                OrbitalPillButton(
                    label = "SHOP",
                    scale = scale,
                    focused = focusedIndex == 3,
                    fontSizeSp = 10.5f,
                    onClick = onOpenShop,
                    modifier = Modifier
                        .weight(1f)
                        .height((34f * scale).coerceIn(30f, 40f).dp),
                )
                OrbitalPillButton(
                    label = "SCORES",
                    scale = scale,
                    focused = focusedIndex == 2,
                    fontSizeSp = 10.5f,
                    onClick = onOpenLeaderboard,
                    modifier = Modifier
                        .weight(1f)
                        .height((34f * scale).coerceIn(30f, 40f).dp),
                )
            }
        }
    }
}

@Composable
fun LeaderboardScreen(onBack: () -> Unit, scale: Float) {
    var selectedDifficulty by remember { mutableStateOf(Difficulty.NORMAL) }
    var normalScores by remember { mutableStateOf<List<Int>>(emptyList()) }
    var hardScores by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var rotaryAccum by remember { mutableFloatStateOf(0f) }
    val boardFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { boardFocusRequester.requestFocus() }
    }

    val swipeState = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipeState.currentValue) {
        if (swipeState.currentValue == SwipeToDismissValue.Dismissed) {
            onBack()
        }
    }

    LaunchedEffect(Unit) {
        val result = withTimeoutOrNull(5.seconds) {
            coroutineScope {
                val normalDeferred = async { FirestoreManager.getTopScoresSuspend(Difficulty.NORMAL) }
                val hardDeferred = async { FirestoreManager.getTopScoresSuspend(Difficulty.HARD) }
                normalDeferred.await() to hardDeferred.await()
            }
        }
        if (result != null) {
            normalScores = result.first
            hardScores = result.second
        }
        isLoading = false
    }

    SwipeToDismissBox(
        state = swipeState,
        modifier = Modifier.fillMaxSize(),
    ) { isBackground ->
        if (!isBackground) {
            val activeScores = if (selectedDifficulty == Difficulty.NORMAL) normalScores else hardScores
            val highlightAngle = if (selectedDifficulty == Difficulty.NORMAL) 205f else 285f

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OrbitongColors.AmoledBlack)
                    .orbitalPerimeterRing(
                        highlightStartAngle = highlightAngle,
                        highlightSweepAngle = 50f,
                    )
                    .onRotaryScrollEvent { event ->
                        rotaryAccum += event.verticalScrollPixels
                        if (rotaryAccum >= 24f) {
                            rotaryAccum = 0f
                            selectedDifficulty = Difficulty.HARD
                        } else if (rotaryAccum <= -24f) {
                            rotaryAccum = 0f
                            selectedDifficulty = Difficulty.NORMAL
                        }
                        true
                    }
                    .focusRequester(boardFocusRequester)
                    .focusable()
                    .padding(horizontal = 18.dp, vertical = (14f * scale).coerceIn(10f, 20f).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "LEADERBOARD",
                    fontSize = (13.5f * scale).coerceIn(12f, 16f).sp,
                    fontWeight = FontWeight.Black,
                    color = ACCENT_COLOR,
                    letterSpacing = 1.2.sp,
                )
                Spacer(modifier = Modifier.height((4f * scale).coerceIn(3f, 6f).dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(0.74f),
                ) {
                    OrbitalPillButton(
                        label = Difficulty.NORMAL.displayName,
                        scale = scale,
                        primary = selectedDifficulty == Difficulty.NORMAL,
                        fontSizeSp = 10f,
                        onClick = { selectedDifficulty = Difficulty.NORMAL },
                        modifier = Modifier
                            .weight(1f)
                            .height((24f * scale).coerceIn(22f, 28f).dp),
                    )
                    OrbitalPillButton(
                        label = Difficulty.HARD.displayName,
                        scale = scale,
                        primary = selectedDifficulty == Difficulty.HARD,
                        fontSizeSp = 10f,
                        onClick = { selectedDifficulty = Difficulty.HARD },
                        modifier = Modifier
                            .weight(1f)
                            .height((24f * scale).coerceIn(22f, 28f).dp),
                    )
                }

                Spacer(modifier = Modifier.height((5f * scale).coerceIn(4f, 8f).dp))

                when {
                    isLoading -> Text(
                        text = "SYNCING...",
                        fontSize = (10.5f * scale).coerceIn(9.5f, 12.5f).sp,
                        color = OrbitongColors.TextSecondaryTeal,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    activeScores.isEmpty() -> Text(
                        text = "NO SCORES YET",
                        fontSize = (10.5f * scale).coerceIn(9.5f, 12.5f).sp,
                        color = OrbitongColors.TextMutedTeal,
                        fontWeight = FontWeight.SemiBold,
                    )
                    else -> Column(
                        verticalArrangement = Arrangement.spacedBy((2.5f * scale).coerceIn(2f, 4f).dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        activeScores.take(5).forEachIndexed { index, entryScore ->
                            val isFirst = index == 0
                            val rowBg = if (isFirst) OrbitongColors.TealSurfaceElevated else OrbitongColors.TealSurface
                            val rowBorder = if (isFirst) ACCENT_COLOR else OrbitongColors.TealBorderMuted
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .height((19.5f * scale).coerceIn(17.5f, 23f).dp)
                                    .background(rowBg, CircleShape)
                                    .border(1.dp, rowBorder, CircleShape)
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    color = if (isFirst) ACCENT_COLOR else OrbitongColors.TextMutedTeal,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = (9.5f * scale).coerceIn(8.5f, 11f).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = entryScore.toString(),
                                    color = Color.White,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = (10.5f * scale).coerceIn(9.5f, 12.5f).sp,
                                    fontWeight = if (isFirst) FontWeight.ExtraBold else FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().background(OrbitongColors.AmoledBlack))
        }
    }
}

@Composable
fun GameContent(
    screenDimensions: Size,
    scale: Float,
    gameState: GameState,
    ballStyle: BallStyleOption,
    ballShape: BallShape,
    cometTrailEnabled: Boolean,
    paddleStyle: PaddleStyleOption,
    paddlePattern: PaddlePattern,
    paddleCap: StrokeCap,
    totalPointsProvider: () -> Int,
    onBankPoints: () -> Unit,
    paddleAngleProvider: () -> Float,
    onPaddleAngleChange: (Float) -> Unit,
    paddleSweepAngle: Float,
    onResume: () -> Unit,
    restartGame: () -> Unit,
    goHome: () -> Unit
) {
    val minDimension = minOf(screenDimensions.width, screenDimensions.height)
    val centerX = screenDimensions.width / 2f
    val centerY = screenDimensions.height / 2f

    // Proportional display scaling for paddle, ball, and court
    val paddleThickness = 8.5f * scale
    val ballRadius = 5.5f * scale
    val halfPaddleThickness = paddleThickness / 2f
    val paddleCenterRadius = (minDimension / 2f) - halfPaddleThickness - (2f * scale)
    val courtBoundaryRadius = paddleCenterRadius + halfPaddleThickness
    val outerCollisionRadius = paddleCenterRadius + halfPaddleThickness + ballRadius
    val innerCollisionRadius = paddleCenterRadius - halfPaddleThickness - ballRadius

    // Hoist DrawScope objects & cosmetic shaders once per style/size (zero per-frame allocations at 60Hz)
    val courtCenter = remember(centerX, centerY) { Offset(centerX, centerY) }
    val courtCache = rememberOrbitalCourtCache(
        courtCenter = courtCenter,
        courtRadius = courtBoundaryRadius,
        scale = scale,
        ringWidthMultiplier = 1.5f,
    )
    val paddleTopLeft = remember(centerX, centerY, paddleCenterRadius) {
        Offset(centerX - paddleCenterRadius, centerY - paddleCenterRadius)
    }
    val paddleArcSize = remember(paddleCenterRadius) {
        Size(paddleCenterRadius * 2f, paddleCenterRadius * 2f)
    }
    val ballCache = rememberBallRenderCache(
        style = ballStyle,
        shape = ballShape,
        ballRadius = ballRadius
    )
    val paddleCache = rememberPaddleRenderCache(
        style = paddleStyle,
        pattern = paddlePattern,
        cap = paddleCap,
        paddleThickness = paddleThickness,
        paddleSweepAngle = paddleSweepAngle,
        courtCenter = courtCenter,
        scale = scale
    )

    val maxSpeed = (if (gameState.difficulty == Difficulty.HARD) 1200f else 900f) * scale
    val speedIncreasePerHit = 1.05f
    val collisionCooldownDuration = 250f // ms

    // --- VSYNC Game Loop (Runs only while actively playing and unpaused) ---
    LaunchedEffect(gameState.isGameRunning, gameState.isPaused, minDimension, cometTrailEnabled) {
        if (!gameState.isGameRunning || gameState.isPaused || minDimension <= 0f) return@LaunchedEffect

        var lastFrameNanos = 0L

        while (gameState.isGameRunning && !gameState.isPaused) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    return@withFrameNanos
                }

                val deltaNanos = frameNanos - lastFrameNanos
                lastFrameNanos = frameNanos
                val dtSeconds = (deltaNanos / 1_000_000_000f).coerceIn(0.001f, 0.05f)

                if (cometTrailEnabled) {
                    gameState.trailSampleAccumMs += dtSeconds * 1000f
                    if (gameState.trailSampleAccumMs >= 16f) {
                        gameState.trailSampleAccumMs = 0f
                        gameState.trailX[gameState.trailHead] = gameState.ballX
                        gameState.trailY[gameState.trailHead] = gameState.ballY
                        gameState.trailHead = (gameState.trailHead + 1) % GameState.TRAIL_LENGTH
                        if (gameState.trailCount < GameState.TRAIL_LENGTH) {
                            gameState.trailCount++
                        }
                    }
                }

                // Sub-step physics so high-speed Hard mode never tunnels across the collision band on frame drops
                val frameDist = hypot(
                    gameState.ballVelocityX * dtSeconds,
                    gameState.ballVelocityY * dtSeconds
                )
                val maxStepDist = (ballRadius * 0.8f).coerceAtLeast(1f)
                val subSteps = ceil(frameDist / maxStepDist).toInt().coerceIn(1, 8)
                val subDt = dtSeconds / subSteps

                var currentBallX = gameState.ballX
                var currentBallY = gameState.ballY
                val targetCenter = ((paddleAngleProvider() % 360f) + 360f) % 360f
                val halfSweep = paddleSweepAngle / 2f

                var step = 0
                while (step < subSteps && gameState.isGameRunning) {
                    step++
                    if (gameState.collisionCooldownMs > 0f) {
                        gameState.collisionCooldownMs =
                            (gameState.collisionCooldownMs - subDt * 1000f).coerceAtLeast(0f)
                    }

                    currentBallX += gameState.ballVelocityX * subDt
                    currentBallY += gameState.ballVelocityY * subDt

                    // Collision Check
                    if (gameState.collisionCooldownMs <= 0f) {
                        val dxToCenter = currentBallX - centerX
                        val dyToCenter = currentBallY - centerY
                        val ballDistanceToCenter = sqrt(dxToCenter.sq() + dyToCenter.sq())

                        if (ballDistanceToCenter in innerCollisionRadius..outerCollisionRadius) {
                            val normalAngleRadians = atan2(dyToCenter.toDouble(), dxToCenter.toDouble())
                            var normalAngleDegrees = normalAngleRadians * 180.0 / PI
                            if (normalAngleDegrees < 0) normalAngleDegrees += 360.0

                            var relativeAngle = (normalAngleDegrees - targetCenter).toFloat()
                            if (relativeAngle > 180f) relativeAngle -= 360f
                            if (relativeAngle < -180f) relativeAngle += 360f

                            if (relativeAngle in -halfSweep..halfSweep) {
                                gameState.score += 1
                                gameState.collisionCooldownMs = collisionCooldownDuration

                                // Reflection physics
                                val normalX = cos(normalAngleRadians).toFloat()
                                val normalY = sin(normalAngleRadians).toFloat()
                                val tangentialX = -normalY

                                val velocityDotNormal = gameState.ballVelocityX * normalX + gameState.ballVelocityY * normalY
                                val velocityDotTangent = gameState.ballVelocityX * tangentialX + gameState.ballVelocityY * normalX

                                // Guaranteed inward deflection
                                val newVelocityNormal = -abs(velocityDotNormal)

                                var newVx = newVelocityNormal * normalX + velocityDotTangent * tangentialX
                                var newVy = newVelocityNormal * normalY + velocityDotTangent * normalX

                                val hitFactor = (relativeAngle / halfSweep).coerceIn(-1f, 1f)

                                // Dynamic deflection angle based on hit position
                                val maxDeflectionAngle = 30f
                                val deflectionAngleDegrees = -hitFactor * maxDeflectionAngle
                                val varianceDegrees = Random.nextFloat() * 6f - 3f

                                val totalRotationDegrees = deflectionAngleDegrees + varianceDegrees
                                val totalRotationRadians = totalRotationDegrees * PI / 180.0

                                val cosR = cos(totalRotationRadians).toFloat()
                                val sinR = sin(totalRotationRadians).toFloat()
                                val rotatedVx = newVx * cosR - newVy * sinR
                                val rotatedVy = newVx * sinR + newVy * cosR
                                newVx = rotatedVx
                                newVy = rotatedVy

                                // Risk-reward speed increase
                                var currentSpeed = sqrt(newVx.sq() + newVy.sq())
                                val edgeSpeedBonus = 1f + abs(hitFactor) * 0.05f

                                if (currentSpeed < maxSpeed) {
                                    currentSpeed *= (speedIncreasePerHit * edgeSpeedBonus)
                                }
                                currentSpeed = currentSpeed.coerceAtMost(maxSpeed)

                                val curMag = sqrt(newVx.sq() + newVy.sq())
                                if (curMag > 0.0001f) {
                                    val ratio = currentSpeed / curMag
                                    newVx *= ratio
                                    newVy *= ratio
                                }

                                // Eject inward to cleanly avoid re-triggering penetration
                                val ejectionMargin = 2.0f * scale
                                val ejectionDistance = innerCollisionRadius - ejectionMargin
                                currentBallX = centerX + ejectionDistance * normalX
                                currentBallY = centerY + ejectionDistance * normalY

                                gameState.ballVelocityX = newVx
                                gameState.ballVelocityY = newVy
                            }
                        }
                    }

                    // Game Over Check
                    val finalDist = sqrt((currentBallX - centerX).sq() + (currentBallY - centerY).sq())
                    if (finalDist > outerCollisionRadius + (10f * scale)) {
                        if (gameState.isGameRunning) {
                            gameState.isGameRunning = false
                            gameState.isPaused = false
                            onBankPoints()
                            if (gameState.score > 0) {
                                FirestoreManager.saveScore(gameState.difficulty, gameState.score)
                            }
                        }
                    }
                }

                if (gameState.isGameRunning) {
                    gameState.ballX = currentBallX
                    gameState.ballY = currentBallY
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Court Canvas: Supports both rotary scrolling and circular touch drag on the screen
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(gameState.isGameRunning, gameState.isPaused, centerX, centerY) {
                    if (!gameState.isGameRunning || gameState.isPaused) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            val dx = offset.x - centerX
                            val dy = offset.y - centerY
                            var angle = atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI
                            if (angle < 0) angle += 360.0
                            onPaddleAngleChange(angle.toFloat())
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val dx = change.position.x - centerX
                            val dy = change.position.y - centerY
                            var angle = atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI
                            if (angle < 0) angle += 360.0
                            onPaddleAngleChange(angle.toFloat())
                        }
                    )
                }
        ) {
            // Draw orbital circular court boundary
            drawOrbitalCourt(
                courtCenter = courtCenter,
                courtRadius = courtBoundaryRadius,
                cache = courtCache,
            )

            // Draw optional comet trail + active styled ball
            if (gameState.isGameRunning) {
                if (cometTrailEnabled) {
                    drawCometTrail(
                        trailX = gameState.trailX,
                        trailY = gameState.trailY,
                        trailHead = gameState.trailHead,
                        trailCount = gameState.trailCount,
                        ballRadius = ballRadius,
                        trailColor = ballStyle.primaryColor
                    )
                }
                drawStyledBall(
                    x = gameState.ballX,
                    y = gameState.ballY,
                    cache = ballCache
                )
            }

            // Draw styled paddle (reads state in Draw phase only)
            drawStyledPaddle(
                currentAngle = paddleAngleProvider(),
                sweepAngle = paddleSweepAngle,
                courtCenter = courtCenter,
                paddleTopLeft = paddleTopLeft,
                paddleArcSize = paddleArcSize,
                cache = paddleCache
            )
        }

        // Isolated Running Score HUD so score increments only recompose the Text
        if (gameState.isGameRunning) {
            ScoreHud(
                scoreProvider = { gameState.score },
                scale = scale,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Pause Overlay when interrupted by wrist drop, notification, or hardware Back
        if (gameState.isGameRunning && gameState.isPaused) {
            PausedOverlay(
                score = gameState.score,
                difficulty = gameState.difficulty,
                scale = scale,
                onResume = onResume,
                onHome = goHome,
            )
        }

        // Game Over Overlay: stable composable structure without early return
        if (!gameState.isGameRunning && minDimension > 0f) {
            GameOverOverlay(
                score = gameState.score,
                difficulty = gameState.difficulty,
                totalPoints = totalPointsProvider(),
                scale = scale,
                onRestart = restartGame,
                onHome = goHome,
            )
        }
    }
}

@Composable
private fun ScoreHud(
    scoreProvider: () -> Int,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    Text(
        text = scoreProvider().toString(),
        color = ACCENT_COLOR.copy(alpha = 0.88f),
        style = TextStyle(fontFeatureSettings = "tnum"),
        fontSize = (36f * scale).coerceIn(26f, 44f).sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier.padding(top = (9f * scale).coerceIn(6f, 14f).dp),
    )
}

@Composable
fun PausedOverlay(
    score: Int,
    difficulty: Difficulty,
    scale: Float,
    onResume: () -> Unit,
    onHome: () -> Unit,
) {
    var focusedIndex by remember { mutableIntStateOf(0) }
    var rotaryAccum by remember { mutableFloatStateOf(0f) }
    val pauseFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { pauseFocusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitongColors.AmoledBlack.copy(alpha = 0.90f))
            .orbitalPerimeterRing(
                highlightStartAngle = if (focusedIndex == 0) 225f else 45f,
                highlightSweepAngle = 90f,
            )
            .onRotaryScrollEvent { event ->
                rotaryAccum += event.verticalScrollPixels
                if (rotaryAccum >= 24f) {
                    rotaryAccum = 0f
                    focusedIndex = 1
                } else if (rotaryAccum <= -24f) {
                    rotaryAccum = 0f
                    focusedIndex = 0
                }
                true
            }
            .onKeyEvent { keyEvent ->
                if ((keyEvent.type == KeyEventType.KeyUp) &&
                    ((keyEvent.key == Key.DirectionCenter) || (keyEvent.key == Key.Enter))
                ) {
                    if (focusedIndex == 0) onResume() else onHome()
                    true
                } else {
                    false
                }
            }
            .focusRequester(pauseFocusRequester)
            .focusable()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "PAUSED",
            color = ACCENT_COLOR,
            fontSize = (18f * scale).coerceIn(15f, 22f).sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp,
        )
        Spacer(modifier = Modifier.height((3f * scale).coerceIn(2f, 5f).dp))
        Text(
            text = "SCORE $score • ${difficulty.displayName}",
            color = OrbitongColors.TextSecondaryTeal,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontSize = (11.5f * scale).coerceIn(10f, 14f).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height((10f * scale).coerceIn(8f, 14f).dp))
        OrbitalPillButton(
            label = "RESUME",
            scale = scale,
            primary = focusedIndex == 0,
            focused = focusedIndex == 0,
            fontSizeSp = 12f,
            onClick = onResume,
            modifier = Modifier
                .fillMaxWidth(0.66f)
                .height((34f * scale).coerceIn(30f, 42f).dp),
        )
        Spacer(modifier = Modifier.height((5f * scale).coerceIn(4f, 7f).dp))
        OrbitalPillButton(
            label = "HOME",
            scale = scale,
            primary = focusedIndex == 1,
            focused = focusedIndex == 1,
            fontSizeSp = 11.5f,
            onClick = onHome,
            modifier = Modifier
                .fillMaxWidth(0.66f)
                .height((32f * scale).coerceIn(28f, 40f).dp),
        )
    }
}

@Composable
fun GameOverOverlay(
    score: Int,
    difficulty: Difficulty,
    totalPoints: Int,
    scale: Float,
    onRestart: () -> Unit,
    onHome: () -> Unit,
) {
    val earnedOrbs = score * difficulty.orbMultiplier
    var focusedIndex by remember { mutableIntStateOf(0) }
    var rotaryAccum by remember { mutableFloatStateOf(0f) }
    val overFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { overFocusRequester.requestFocus() }
    }

    val swipeState = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipeState.currentValue) {
        if (swipeState.currentValue == SwipeToDismissValue.Dismissed) {
            onHome()
        }
    }

    SwipeToDismissBox(
        state = swipeState,
        modifier = Modifier.fillMaxSize(),
    ) { isBackground ->
        if (!isBackground) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OrbitongColors.AmoledBlack.copy(alpha = 0.92f))
                    .orbitalPerimeterRing(
                        ringColor = OrbitongColors.AlertCoral.copy(alpha = 0.35f),
                        tickColor = OrbitongColors.AlertCoral.copy(alpha = 0.45f),
                        highlightStartAngle = if (focusedIndex == 0) 225f else 45f,
                        highlightSweepAngle = 90f,
                        highlightColor = ACCENT_COLOR,
                    )
                    .onRotaryScrollEvent { event ->
                        rotaryAccum += event.verticalScrollPixels
                        if (rotaryAccum >= 24f) {
                            rotaryAccum = 0f
                            focusedIndex = 1
                        } else if (rotaryAccum <= -24f) {
                            rotaryAccum = 0f
                            focusedIndex = 0
                        }
                        true
                    }
                    .onKeyEvent { keyEvent ->
                        if ((keyEvent.type == KeyEventType.KeyUp) &&
                            ((keyEvent.key == Key.DirectionCenter) || (keyEvent.key == Key.Enter))
                        ) {
                            if (focusedIndex == 0) onRestart() else onHome()
                            true
                        } else {
                            false
                        }
                    }
                    .focusRequester(overFocusRequester)
                    .focusable()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "GAME OVER",
                    color = OrbitongColors.AlertCoral,
                    fontSize = (17.5f * scale).coerceIn(15f, 21f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.3.sp,
                )
                Spacer(modifier = Modifier.height((3f * scale).coerceIn(2f, 5f).dp))
                Text(
                    text = "SCORE $score",
                    color = Color.White,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = (14.5f * scale).coerceIn(12.5f, 17f).sp,
                    fontWeight = FontWeight.Bold,
                )
                if (score > 0) {
                    val orbText = if (difficulty == Difficulty.HARD) {
                        "+$earnedOrbs ORBS (2X)"
                    } else {
                        "+$earnedOrbs ORBS"
                    }
                    Text(
                        text = orbText,
                        color = ACCENT_COLOR,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontSize = (11f * scale).coerceIn(9.5f, 13f).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "TOTAL $totalPoints ORBS",
                    color = OrbitongColors.TextSecondaryTeal,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = (9.5f * scale).coerceIn(8.5f, 11.5f).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height((8f * scale).coerceIn(6f, 11f).dp))
                OrbitalPillButton(
                    label = "RESTART",
                    scale = scale,
                    primary = focusedIndex == 0,
                    focused = focusedIndex == 0,
                    fontSizeSp = 12f,
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth(0.66f)
                        .height((33f * scale).coerceIn(29f, 40f).dp),
                )
                Spacer(modifier = Modifier.height((5f * scale).coerceIn(3f, 6f).dp))
                OrbitalPillButton(
                    label = "HOME",
                    scale = scale,
                    primary = focusedIndex == 1,
                    focused = focusedIndex == 1,
                    fontSizeSp = 11f,
                    onClick = onHome,
                    modifier = Modifier
                        .fillMaxWidth(0.66f)
                        .height((31f * scale).coerceIn(27f, 38f).dp),
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().background(OrbitongColors.AmoledBlack))
        }
    }
}
