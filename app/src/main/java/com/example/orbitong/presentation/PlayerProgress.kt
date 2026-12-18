package com.example.orbitong.presentation

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.core.content.edit
import com.example.orbitong.presentation.theme.OrbitongColors

val DEFAULT_CYAN = Color(0xFF64FFDA)

enum class CosmeticRarity(
    val label: String,
    val accentColor: Color,
) {
    COMMON("COMMON", OrbitongColors.TextSecondaryTeal),
    RARE("RARE", OrbitongColors.RarityRare),
    EPIC("EPIC", OrbitongColors.RarityEpic),
    LEGENDARY("LEGENDARY", OrbitongColors.RareGold),
}

enum class CosmeticFinish {
    MATTE,
    BRUSHED_METAL,
    CHROME,
    GOLD,
}

enum class StylePattern {
    NONE,
    FROST_EDGE,
    WAVE_BAND,
    CORE_RING,
    STARDUST,
    PRISM_SHARD,
    METALLIC_BAND,
    RIVETED,
    CHROME_CORE,
    GOLD_FILIGREE,
}

@Immutable
data class CosmeticStyleOption(
    val id: String,
    val name: String,
    val colors: List<Color>,
    val price: Int,
    val rarity: CosmeticRarity,
    val finish: CosmeticFinish = CosmeticFinish.MATTE,
    val pattern: StylePattern = StylePattern.NONE,
) {
    val primaryColor: Color get() = colors.first()
    val isGradient: Boolean get() = colors.size > 1
}

typealias BallStyleOption = CosmeticStyleOption
typealias PaddleStyleOption = CosmeticStyleOption

enum class BallShape(
    val id: String,
    val label: String,
    val price: Int,
    val rarity: CosmeticRarity,
) {
    CIRCLE("circle", "Circle", 0, CosmeticRarity.COMMON),
    RING("ring", "Ring", 32, CosmeticRarity.RARE),
    DIAMOND("diamond", "Diamond", 40, CosmeticRarity.RARE),
    BULLSEYE("bullseye", "Bullseye", 50, CosmeticRarity.RARE),
    STAR("star", "Star", 62, CosmeticRarity.RARE),
}

enum class PaddlePattern(
    val id: String,
    val label: String,
    val price: Int,
    val rarity: CosmeticRarity,
) {
    SOLID("solid", "Solid", 0, CosmeticRarity.COMMON),
    DASHED("dashed", "Dashed", 34, CosmeticRarity.RARE),
    DOTTED("dotted", "Dotted", 44, CosmeticRarity.RARE),
    NEON("neon", "Neon Core", 56, CosmeticRarity.RARE),
}

enum class PaddleCapStyle(
    val id: String,
    val label: String,
    val strokeCap: StrokeCap,
    val price: Int,
    val rarity: CosmeticRarity,
) {
    SHARP("sharp", "Sharp", StrokeCap.Butt, 0, CosmeticRarity.COMMON),
    ROUNDED("rounded", "Rounded", StrokeCap.Round, 12, CosmeticRarity.COMMON),
}

sealed interface PurchaseResult {
    data object Success : PurchaseResult
    data object InsufficientFunds : PurchaseResult
    data object AlreadyOwned : PurchaseResult
}

object ShopCatalog {
    const val COMET_TRAIL_ID = "fx_comet_trail"
    const val COMET_TRAIL_PRICE = 125

    // Unified style catalog shared identically between Ball and Paddle (unlocked/equipped separately)
    // 8 Common (matte solid), 5 Rare (gradient + subtle pattern),
    // 3 Epic (gradient + pattern + metallic finish), 1 Legendary (specialized gold finish + filigree)
    val styles: List<CosmeticStyleOption> = listOf(
        // --- COMMON (8 total) ---
        CosmeticStyleOption("cyan", "Cyan", listOf(DEFAULT_CYAN), 0, CosmeticRarity.COMMON),
        CosmeticStyleOption("white", "White", listOf(Color.White), 0, CosmeticRarity.COMMON),
        CosmeticStyleOption("sky", "Sky Blue", listOf(Color(0xFF00E5FF)), 5, CosmeticRarity.COMMON),
        CosmeticStyleOption("mint", "Mint", listOf(Color(0xFF69F0AE)), 9, CosmeticRarity.COMMON),
        CosmeticStyleOption("lime", "Lime", listOf(Color(0xFFB2FF59)), 14, CosmeticRarity.COMMON),
        CosmeticStyleOption("amber", "Amber", listOf(Color(0xFFFFB300)), 19, CosmeticRarity.COMMON),
        CosmeticStyleOption("coral", "Coral", listOf(Color(0xFFFF5252)), 24, CosmeticRarity.COMMON),
        CosmeticStyleOption("pink", "Neon Pink", listOf(Color(0xFFFF4081)), 30, CosmeticRarity.COMMON),

        // --- RARE (5 gradient + pattern choices) ---
        CosmeticStyleOption(
            id = "frost",
            name = "Frost",
            colors = listOf(Color.White, Color(0xFF00E5FF), DEFAULT_CYAN),
            price = 45,
            rarity = CosmeticRarity.RARE,
            finish = CosmeticFinish.MATTE,
            pattern = StylePattern.FROST_EDGE,
        ),
        CosmeticStyleOption(
            id = "tidal",
            name = "Tidal",
            colors = listOf(Color(0xFF2979FF), Color(0xFF00E5FF), Color(0xFF69F0AE)),
            price = 55,
            rarity = CosmeticRarity.RARE,
            finish = CosmeticFinish.MATTE,
            pattern = StylePattern.WAVE_BAND,
        ),
        CosmeticStyleOption(
            id = "solar",
            name = "Solar",
            colors = listOf(Color(0xFFFFF59D), Color(0xFFFFB300), Color(0xFFFF5252)),
            price = 65,
            rarity = CosmeticRarity.RARE,
            finish = CosmeticFinish.MATTE,
            pattern = StylePattern.CORE_RING,
        ),
        CosmeticStyleOption(
            id = "plasma",
            name = "Plasma",
            colors = listOf(Color.White, Color(0xFFFF4081), Color(0xFF7C4DFF)),
            price = 75,
            rarity = CosmeticRarity.RARE,
            finish = CosmeticFinish.MATTE,
            pattern = StylePattern.STARDUST,
        ),
        CosmeticStyleOption(
            id = "nebula",
            name = "Nebula",
            colors = listOf(Color(0xFF7C4DFF), Color(0xFF00E5FF), DEFAULT_CYAN),
            price = 90,
            rarity = CosmeticRarity.RARE,
            finish = CosmeticFinish.MATTE,
            pattern = StylePattern.PRISM_SHARD,
        ),

        // --- EPIC (3 gradient + pattern + metallic finish choices) ---
        CosmeticStyleOption(
            id = "titanium",
            name = "Titanium",
            colors = listOf(Color(0xFFECEFF1), Color(0xFF90A4AE), DEFAULT_CYAN),
            price = 120,
            rarity = CosmeticRarity.EPIC,
            finish = CosmeticFinish.BRUSHED_METAL,
            pattern = StylePattern.METALLIC_BAND,
        ),
        CosmeticStyleOption(
            id = "cobalt_alloy",
            name = "Cobalt Alloy",
            colors = listOf(Color(0xFFE3F2FD), Color(0xFF448AFF), Color(0xFF263238)),
            price = 145,
            rarity = CosmeticRarity.EPIC,
            finish = CosmeticFinish.CHROME,
            pattern = StylePattern.RIVETED,
        ),
        CosmeticStyleOption(
            id = "rose_chrome",
            name = "Rose Chrome",
            colors = listOf(Color(0xFFFFEBEE), Color(0xFFFF4081), Color(0xFF8E24AA)),
            price = 175,
            rarity = CosmeticRarity.EPIC,
            finish = CosmeticFinish.CHROME,
            pattern = StylePattern.CHROME_CORE,
        ),

        // --- LEGENDARY (1 distinct specialized gold gradient + filigree pattern + gold metallic finish) ---
        CosmeticStyleOption(
            id = "aureate_gold",
            name = "Aureate Gold",
            colors = listOf(
                Color(0xFFFFF8E1),
                Color(0xFFFFD54F),
                Color(0xFFFFB300),
                Color(0xFF8D6E1F),
            ),
            price = 275,
            rarity = CosmeticRarity.LEGENDARY,
            finish = CosmeticFinish.GOLD,
            pattern = StylePattern.GOLD_FILIGREE,
        ),
    )

    val commonStyles: List<CosmeticStyleOption> = styles.filter { (_, _, _, _, rarity) -> rarity == CosmeticRarity.COMMON }
    val rareStyles: List<CosmeticStyleOption> = styles.filter { (_, _, _, _, rarity) -> rarity == CosmeticRarity.RARE }
    val epicStyles: List<CosmeticStyleOption> = styles.filter { (_, _, _, _, rarity) -> rarity == CosmeticRarity.EPIC }
    val legendaryStyles: List<CosmeticStyleOption> = styles.filter { (_, _, _, _, rarity) -> rarity == CosmeticRarity.LEGENDARY }

    val defaultUnlockedBallIds: Set<String> = setOf("cyan", "white", "shape_circle")
    val defaultUnlockedPaddleIds: Set<String> = setOf("cyan", "white", "pattern_solid", "cap_sharp")

    fun ballStyleById(id: String): BallStyleOption =
        styles.firstOrNull { it.id == id } ?: styles.first()

    fun ballShapeById(id: String): BallShape =
        BallShape.entries.firstOrNull { it.id == id } ?: BallShape.CIRCLE

    fun paddleStyleById(id: String): PaddleStyleOption =
        styles.firstOrNull { it.id == id } ?: styles.first()

    fun paddlePatternById(id: String): PaddlePattern =
        PaddlePattern.entries.firstOrNull { it.id == id } ?: PaddlePattern.SOLID

    fun capById(id: String): PaddleCapStyle =
        PaddleCapStyle.entries.firstOrNull { it.id == id } ?: PaddleCapStyle.SHARP

    fun shapeUnlockKey(shape: BallShape): String = "shape_${shape.id}"
    fun patternUnlockKey(pattern: PaddlePattern): String = "pattern_${pattern.id}"
    fun capUnlockKey(cap: PaddleCapStyle): String = "cap_${cap.id}"
}

class PlayerProgressStore(context: Context) {
    private val prefs: SharedPreferences = openAndMigratePrefs(context)

    var totalPoints by mutableIntStateOf(prefs.getInt(KEY_TOTAL_POINTS, 0).coerceAtLeast(0))
        private set

    var unlockedBallIds by mutableStateOf(
        (prefs.getStringSet(KEY_UNLOCKED_BALL_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedBallIds,
    )
        private set

    var unlockedPaddleIds by mutableStateOf(
        (prefs.getStringSet(KEY_UNLOCKED_PADDLE_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedPaddleIds,
    )
        private set

    var equippedBallId by mutableStateOf(resolveInitialBallStyleId())
        private set

    var equippedBallShapeId by mutableStateOf(resolveInitialBallShapeId())
        private set

    var isCometTrailEnabled by mutableStateOf(resolveInitialCometTrailEnabled())
        private set

    var equippedPaddleId by mutableStateOf(resolveInitialPaddleStyleId())
        private set

    var equippedPaddlePatternId by mutableStateOf(resolveInitialPaddlePatternId())
        private set

    var equippedCapId by mutableStateOf(resolveInitialCapId())
        private set

    val equippedBallStyle: BallStyleOption
        get() = ShopCatalog.ballStyleById(equippedBallId)

    val equippedBallShape: BallShape
        get() = ShopCatalog.ballShapeById(equippedBallShapeId)

    val isCometTrailUnlocked: Boolean
        get() = unlockedBallIds.contains(ShopCatalog.COMET_TRAIL_ID)

    val equippedPaddleStyle: PaddleStyleOption
        get() = ShopCatalog.paddleStyleById(equippedPaddleId)

    val equippedPaddlePattern: PaddlePattern
        get() = ShopCatalog.paddlePatternById(equippedPaddlePatternId)

    val equippedCap: PaddleCapStyle
        get() = ShopCatalog.capById(equippedCapId)

    private fun resolveInitialBallStyleId(): String {
        val saved = ShopCatalog.ballStyleById(prefs.getString(KEY_BALL_ID, "cyan") ?: "cyan")
        val unlocked = (prefs.getStringSet(KEY_UNLOCKED_BALL_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedBallIds
        return if (unlocked.contains(saved.id) || (saved.price == 0)) saved.id else "cyan"
    }

    private fun resolveInitialBallShapeId(): String {
        val saved = ShopCatalog.ballShapeById(prefs.getString(KEY_BALL_SHAPE_ID, BallShape.CIRCLE.id) ?: BallShape.CIRCLE.id)
        val unlocked = (prefs.getStringSet(KEY_UNLOCKED_BALL_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedBallIds
        return if (unlocked.contains(ShopCatalog.shapeUnlockKey(saved)) || (saved.price == 0)) saved.id else BallShape.CIRCLE.id
    }

    private fun resolveInitialCometTrailEnabled(): Boolean {
        val unlocked = (prefs.getStringSet(KEY_UNLOCKED_BALL_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedBallIds
        return unlocked.contains(ShopCatalog.COMET_TRAIL_ID) && prefs.getBoolean(KEY_COMET_TRAIL_ENABLED, false)
    }

    private fun resolveInitialPaddleStyleId(): String {
        val saved = ShopCatalog.paddleStyleById(prefs.getString(KEY_PADDLE_ID, "cyan") ?: "cyan")
        val unlocked = (prefs.getStringSet(KEY_UNLOCKED_PADDLE_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedPaddleIds
        return if (unlocked.contains(saved.id) || (saved.price == 0)) saved.id else "cyan"
    }

    private fun resolveInitialPaddlePatternId(): String {
        val saved = ShopCatalog.paddlePatternById(prefs.getString(KEY_PADDLE_PATTERN_ID, PaddlePattern.SOLID.id) ?: PaddlePattern.SOLID.id)
        val unlocked = (prefs.getStringSet(KEY_UNLOCKED_PADDLE_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedPaddleIds
        return if (unlocked.contains(ShopCatalog.patternUnlockKey(saved)) || saved.price == 0) saved.id else PaddlePattern.SOLID.id
    }

    private fun resolveInitialCapId(): String {
        val saved = ShopCatalog.capById(prefs.getString(KEY_PADDLE_CAP_ID, PaddleCapStyle.SHARP.id) ?: PaddleCapStyle.SHARP.id)
        val unlocked = (prefs.getStringSet(KEY_UNLOCKED_PADDLE_IDS, null) ?: emptySet()) + ShopCatalog.defaultUnlockedPaddleIds
        return if (unlocked.contains(ShopCatalog.capUnlockKey(saved)) || saved.price == 0) saved.id else PaddleCapStyle.SHARP.id
    }

    fun isBallStyleUnlocked(option: BallStyleOption): Boolean =
        option.price == 0 || unlockedBallIds.contains(option.id)

    fun isBallShapeUnlocked(shape: BallShape): Boolean =
        shape.price == 0 || unlockedBallIds.contains(ShopCatalog.shapeUnlockKey(shape))

    fun isPaddleStyleUnlocked(option: PaddleStyleOption): Boolean =
        option.price == 0 || unlockedPaddleIds.contains(option.id)

    fun isPaddlePatternUnlocked(pattern: PaddlePattern): Boolean =
        pattern.price == 0 || unlockedPaddleIds.contains(ShopCatalog.patternUnlockKey(pattern))

    fun isPaddleCapUnlocked(cap: PaddleCapStyle): Boolean =
        cap.price == 0 || unlockedPaddleIds.contains(ShopCatalog.capUnlockKey(cap))

    fun addPoints(earned: Int) {
        if (earned <= 0) return
        val updated = (totalPoints.toLong() + earned.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        totalPoints = updated
        prefs.edit { putInt(KEY_TOTAL_POINTS, updated) }
    }

    fun selectBallStyle(option: BallStyleOption) {
        if (!isBallStyleUnlocked(option)) return
        equippedBallId = option.id
        prefs.edit { putString(KEY_BALL_ID, option.id) }
    }

    fun selectBallShape(shape: BallShape) {
        if (!isBallShapeUnlocked(shape)) return
        equippedBallShapeId = shape.id
        prefs.edit { putString(KEY_BALL_SHAPE_ID, shape.id) }
    }

    fun toggleCometTrail() {
        if (!isCometTrailUnlocked) return
        val next = !isCometTrailEnabled
        isCometTrailEnabled = next
        prefs.edit { putBoolean(KEY_COMET_TRAIL_ENABLED, next) }
    }

    fun selectPaddleStyle(option: PaddleStyleOption) {
        if (!isPaddleStyleUnlocked(option)) return
        equippedPaddleId = option.id
        prefs.edit { putString(KEY_PADDLE_ID, option.id) }
    }

    fun selectPaddlePattern(pattern: PaddlePattern) {
        if (!isPaddlePatternUnlocked(pattern)) return
        equippedPaddlePatternId = pattern.id
        prefs.edit { putString(KEY_PADDLE_PATTERN_ID, pattern.id) }
    }

    fun selectCap(style: PaddleCapStyle) {
        if (!isPaddleCapUnlocked(style)) return
        equippedCapId = style.id
        prefs.edit { putString(KEY_PADDLE_CAP_ID, style.id) }
    }

    fun buyBallStyle(option: BallStyleOption): PurchaseResult {
        if (isBallStyleUnlocked(option)) return PurchaseResult.AlreadyOwned
        if (totalPoints < option.price) return PurchaseResult.InsufficientFunds

        val updatedPoints = totalPoints - option.price
        val updatedUnlocks = unlockedBallIds + option.id
        totalPoints = updatedPoints
        unlockedBallIds = updatedUnlocks
        equippedBallId = option.id
        prefs.edit {
            putInt(KEY_TOTAL_POINTS, updatedPoints)
            putStringSet(KEY_UNLOCKED_BALL_IDS, updatedUnlocks)
            putString(KEY_BALL_ID, option.id)
        }
        return PurchaseResult.Success
    }

    fun buyBallShape(shape: BallShape): PurchaseResult {
        if (isBallShapeUnlocked(shape)) return PurchaseResult.AlreadyOwned
        if (totalPoints < shape.price) return PurchaseResult.InsufficientFunds

        val unlockKey = ShopCatalog.shapeUnlockKey(shape)
        val updatedPoints = totalPoints - shape.price
        val updatedUnlocks = unlockedBallIds + unlockKey
        totalPoints = updatedPoints
        unlockedBallIds = updatedUnlocks
        equippedBallShapeId = shape.id
        prefs.edit {
            putInt(KEY_TOTAL_POINTS, updatedPoints)
            putStringSet(KEY_UNLOCKED_BALL_IDS, updatedUnlocks)
            putString(KEY_BALL_SHAPE_ID, shape.id)
        }
        return PurchaseResult.Success
    }

    fun buyCometTrail(): PurchaseResult {
        if (isCometTrailUnlocked) return PurchaseResult.AlreadyOwned
        if (totalPoints < ShopCatalog.COMET_TRAIL_PRICE) return PurchaseResult.InsufficientFunds

        val updatedPoints = totalPoints - ShopCatalog.COMET_TRAIL_PRICE
        val updatedUnlocks = unlockedBallIds + ShopCatalog.COMET_TRAIL_ID
        totalPoints = updatedPoints
        unlockedBallIds = updatedUnlocks
        isCometTrailEnabled = true
        prefs.edit {
            putInt(KEY_TOTAL_POINTS, updatedPoints)
            putStringSet(KEY_UNLOCKED_BALL_IDS, updatedUnlocks)
            putBoolean(KEY_COMET_TRAIL_ENABLED, true)
        }
        return PurchaseResult.Success
    }

    fun buyPaddleStyle(option: PaddleStyleOption): PurchaseResult {
        if (isPaddleStyleUnlocked(option)) return PurchaseResult.AlreadyOwned
        if (totalPoints < option.price) return PurchaseResult.InsufficientFunds

        val updatedPoints = totalPoints - option.price
        val updatedUnlocks = unlockedPaddleIds + option.id
        totalPoints = updatedPoints
        unlockedPaddleIds = updatedUnlocks
        equippedPaddleId = option.id
        prefs.edit {
            putInt(KEY_TOTAL_POINTS, updatedPoints)
            putStringSet(KEY_UNLOCKED_PADDLE_IDS, updatedUnlocks)
            putString(KEY_PADDLE_ID, option.id)
        }
        return PurchaseResult.Success
    }

    fun buyPaddlePattern(pattern: PaddlePattern): PurchaseResult {
        if (isPaddlePatternUnlocked(pattern)) return PurchaseResult.AlreadyOwned
        if (totalPoints < pattern.price) return PurchaseResult.InsufficientFunds

        val unlockKey = ShopCatalog.patternUnlockKey(pattern)
        val updatedPoints = totalPoints - pattern.price
        val updatedUnlocks = unlockedPaddleIds + unlockKey
        totalPoints = updatedPoints
        unlockedPaddleIds = updatedUnlocks
        equippedPaddlePatternId = pattern.id
        prefs.edit {
            putInt(KEY_TOTAL_POINTS, updatedPoints)
            putStringSet(KEY_UNLOCKED_PADDLE_IDS, updatedUnlocks)
            putString(KEY_PADDLE_PATTERN_ID, pattern.id)
        }
        return PurchaseResult.Success
    }

    fun buyPaddleCap(cap: PaddleCapStyle): PurchaseResult {
        if (isPaddleCapUnlocked(cap)) return PurchaseResult.AlreadyOwned
        if (totalPoints < cap.price) return PurchaseResult.InsufficientFunds

        val unlockKey = ShopCatalog.capUnlockKey(cap)
        val updatedPoints = totalPoints - cap.price
        val updatedUnlocks = unlockedPaddleIds + unlockKey
        totalPoints = updatedPoints
        unlockedPaddleIds = updatedUnlocks
        equippedCapId = cap.id
        prefs.edit {
            putInt(KEY_TOTAL_POINTS, updatedPoints)
            putStringSet(KEY_UNLOCKED_PADDLE_IDS, updatedUnlocks)
            putString(KEY_PADDLE_CAP_ID, cap.id)
        }
        return PurchaseResult.Success
    }

    private companion object {
        const val PREFS_NAME = "orbitong_prefs"
        const val KEY_PREFS_VERSION = "prefs_version"
        const val CURRENT_PREFS_VERSION = 36
        const val KEY_TOTAL_POINTS = "total_points"
        const val KEY_UNLOCKED_BALL_IDS = "unlocked_ball_ids"
        const val KEY_UNLOCKED_PADDLE_IDS = "unlocked_paddle_ids"
        const val KEY_BALL_ID = "equipped_ball_id"
        const val KEY_BALL_SHAPE_ID = "equipped_ball_shape_id"
        const val KEY_COMET_TRAIL_ENABLED = "comet_trail_enabled"
        const val KEY_PADDLE_ID = "equipped_paddle_id"
        const val KEY_PADDLE_PATTERN_ID = "equipped_paddle_pattern_id"
        const val KEY_PADDLE_CAP_ID = "equipped_paddle_cap_id"

        fun openAndMigratePrefs(context: Context): SharedPreferences {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getInt(KEY_PREFS_VERSION, 0) < CURRENT_PREFS_VERSION) {
                val rawBalls = prefs.getStringSet(KEY_UNLOCKED_BALL_IDS, null) ?: emptySet()
                val migratedBalls = rawBalls.mapTo(HashSet(rawBalls.size + 4)) { id ->
                    if (id == "gold") "amber" else id
                }
                val rawBallEquipped = prefs.getString(KEY_BALL_ID, "cyan") ?: "cyan"
                val migratedBallEquipped = if (rawBallEquipped == "gold") "amber" else rawBallEquipped

                val rawPaddles = prefs.getStringSet(KEY_UNLOCKED_PADDLE_IDS, null) ?: emptySet()
                val migratedPaddles = rawPaddles.mapTo(HashSet(rawPaddles.size + 4)) { id ->
                    mapLegacyPaddleId(id)
                }
                val rawPaddleEquipped = prefs.getString(KEY_PADDLE_ID, "cyan") ?: "cyan"
                val migratedPaddleEquipped = mapLegacyPaddleId(rawPaddleEquipped)

                prefs.edit {
                    putStringSet(KEY_UNLOCKED_BALL_IDS, migratedBalls)
                    putString(KEY_BALL_ID, migratedBallEquipped)
                    putStringSet(KEY_UNLOCKED_PADDLE_IDS, migratedPaddles)
                    putString(KEY_PADDLE_ID, migratedPaddleEquipped)
                    putInt(KEY_PREFS_VERSION, CURRENT_PREFS_VERSION)
                }
            }
            return prefs
        }

        private fun mapLegacyPaddleId(id: String): String = when (id) {
            "gold" -> "amber"
            "blue" -> "sky"
            "cyber" -> "tidal"
            "sunset" -> "solar"
            "prism" -> "nebula"
            else -> id
        }
    }
}
