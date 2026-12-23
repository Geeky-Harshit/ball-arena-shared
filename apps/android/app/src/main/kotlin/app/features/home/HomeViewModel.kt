package app.features.home

import androidx.lifecycle.ViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sign
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A colored circle in the arena. */
data class Ball(
    val id: Int,
    val x: Double,
    val y: Double,
    val vx: Double,
    val vy: Double,
    val radius: Double,
    val colorIndex: Int,
)

/** Named load preset. Caps match the Home spec. */
enum class Benchmark(val cap: Int) {
    LIGHT(100),
    MEDIUM(500),
    HEAVY(1000),
    EXTREME(5000),
    STRESS(10000),
}

/** Full Home snapshot. Screens draw field-level flows so a tick does not refresh every view. */
data class HomeUiState(
    val balls: List<Ball>,
    val running: Boolean,
    val started: Boolean,
    val benchmark: Benchmark,
    val initialBalls: Int,
    val speed: Double,
    val radius: Double,
    val maximumBalls: Int,
    val multiplier: Int,
    val seed: Long,
    val trails: Boolean,
    val glow: Boolean,
    val ballCollisions: Boolean,
    val wallDuplication: Boolean,
    val activeBalls: Int,
    val totalCreated: Int,
    val wallCollisions: Int,
    val fps: Double,
    val minFps: Double,
    val maxFps: Double,
    val memoryMb: Double,
    val elapsed: Double,
    val arenaWidth: Double,
    val arenaHeight: Double,
    val capReached: Boolean,
)

/**
 * Owns bounce, spawn, counters, presets, and the HUD snapshot.
 * Nothing persists. There is no repository.
 */
class HomeViewModel : ViewModel() {
    private val balls = mutableListOf<Ball>()
    private var rng: Long = DEFAULT_SEED
    private var nextId: Int = 0

    private var running = false
    private var started = false
    private var benchmark = Benchmark.LIGHT
    private var initialBalls = PRESET_START
    private var speed = DEFAULT_SPEED
    private var radius = DEFAULT_RADIUS
    private var maximumBalls = Benchmark.LIGHT.cap
    private var multiplier = DEFAULT_MULTIPLIER
    private var seed = DEFAULT_SEED
    private var trails = true
    private var glow = true
    private var ballCollisions = true
    private var wallDuplication = true
    private var totalCreated = 0
    private var wallCollisions = 0
    private var fps = 0.0
    private var minFps = 0.0
    private var maxFps = 0.0
    private var memoryMb = -1.0
    private var elapsed = 0.0
    private var arenaWidth = DEFAULT_ARENA_WIDTH
    private var arenaHeight = DEFAULT_ARENA_HEIGHT

    private val _uiState = MutableStateFlow(snapshot())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _balls = MutableStateFlow<List<Ball>>(emptyList())
    val ballsFlow: StateFlow<List<Ball>> = _balls.asStateFlow()

    private val _running = MutableStateFlow(false)
    val runningFlow: StateFlow<Boolean> = _running.asStateFlow()

    private val _started = MutableStateFlow(false)
    val startedFlow: StateFlow<Boolean> = _started.asStateFlow()

    private val _benchmark = MutableStateFlow(Benchmark.LIGHT)
    val benchmarkFlow: StateFlow<Benchmark> = _benchmark.asStateFlow()

    private val _initialBalls = MutableStateFlow(PRESET_START)
    val initialBallsFlow: StateFlow<Int> = _initialBalls.asStateFlow()

    private val _speed = MutableStateFlow(DEFAULT_SPEED)
    val speedFlow: StateFlow<Double> = _speed.asStateFlow()

    private val _radius = MutableStateFlow(DEFAULT_RADIUS)
    val radiusFlow: StateFlow<Double> = _radius.asStateFlow()

    private val _maximumBalls = MutableStateFlow(Benchmark.LIGHT.cap)
    val maximumBallsFlow: StateFlow<Int> = _maximumBalls.asStateFlow()

    private val _multiplier = MutableStateFlow(DEFAULT_MULTIPLIER)
    val multiplierFlow: StateFlow<Int> = _multiplier.asStateFlow()

    private val _seed = MutableStateFlow(DEFAULT_SEED)
    val seedFlow: StateFlow<Long> = _seed.asStateFlow()

    private val _trails = MutableStateFlow(true)
    val trailsFlow: StateFlow<Boolean> = _trails.asStateFlow()

    private val _glow = MutableStateFlow(true)
    val glowFlow: StateFlow<Boolean> = _glow.asStateFlow()

    private val _ballCollisions = MutableStateFlow(true)
    val ballCollisionsFlow: StateFlow<Boolean> = _ballCollisions.asStateFlow()

    private val _wallDuplication = MutableStateFlow(true)
    val wallDuplicationFlow: StateFlow<Boolean> = _wallDuplication.asStateFlow()

    private val _activeBalls = MutableStateFlow(0)
    val activeBallsFlow: StateFlow<Int> = _activeBalls.asStateFlow()

    private val _totalCreated = MutableStateFlow(0)
    val totalCreatedFlow: StateFlow<Int> = _totalCreated.asStateFlow()

    private val _wallCollisions = MutableStateFlow(0)
    val wallCollisionsFlow: StateFlow<Int> = _wallCollisions.asStateFlow()

    private val _fps = MutableStateFlow(0.0)
    val fpsFlow: StateFlow<Double> = _fps.asStateFlow()

    private val _minFps = MutableStateFlow(0.0)
    val minFpsFlow: StateFlow<Double> = _minFps.asStateFlow()

    private val _maxFps = MutableStateFlow(0.0)
    val maxFpsFlow: StateFlow<Double> = _maxFps.asStateFlow()

    private val _memoryMb = MutableStateFlow(-1.0)
    val memoryMbFlow: StateFlow<Double> = _memoryMb.asStateFlow()

    private val _elapsed = MutableStateFlow(0.0)
    val elapsedFlow: StateFlow<Double> = _elapsed.asStateFlow()

    private val _capReached = MutableStateFlow(false)
    val capReachedFlow: StateFlow<Boolean> = _capReached.asStateFlow()

    private val _arenaWidth = MutableStateFlow(DEFAULT_ARENA_WIDTH)
    val arenaWidthFlow: StateFlow<Double> = _arenaWidth.asStateFlow()

    private val _arenaHeight = MutableStateFlow(DEFAULT_ARENA_HEIGHT)
    val arenaHeightFlow: StateFlow<Double> = _arenaHeight.asStateFlow()

    init {
        resetRun()
    }

    fun start() {
        if (started) return
        started = true
        running = true
        publish()
    }

    fun pause() {
        if (!running) return
        running = false
        publish()
    }

    fun resume() {
        if (!started || running) return
        running = true
        publish()
    }

    fun reset() {
        resetRun()
    }

    fun selectBenchmark(next: Benchmark) {
        benchmark = next
        initialBalls = PRESET_START
        speed = DEFAULT_SPEED
        radius = DEFAULT_RADIUS
        maximumBalls = next.cap
        multiplier = DEFAULT_MULTIPLIER
        seed = DEFAULT_SEED
        resetRun()
    }

    fun setInitialBalls(value: Int) {
        initialBalls = value.coerceIn(MIN_INITIAL, MAX_INITIAL)
        resetRun()
    }

    fun setSpeed(value: Double) {
        speed = if (!value.isFinite()) DEFAULT_SPEED else value.coerceIn(MIN_SPEED, MAX_SPEED)
        resetRun()
    }

    fun setRadius(value: Double) {
        radius = if (!value.isFinite()) DEFAULT_RADIUS else value.coerceIn(MIN_RADIUS, MAX_RADIUS)
        resetRun()
    }

    fun setMaximumBalls(value: Int) {
        maximumBalls = value.coerceIn(MIN_CAP, MAX_CAP)
        resetRun()
    }

    fun setMultiplier(value: Int) {
        multiplier = value.coerceIn(MIN_MULTIPLIER, MAX_MULTIPLIER)
        resetRun()
    }

    fun setSeed(value: Long) {
        seed = value
        resetRun()
    }

    fun setTrails(value: Boolean) {
        if (trails == value) return
        trails = value
        publish()
    }

    fun setGlow(value: Boolean) {
        if (glow == value) return
        glow = value
        publish()
    }

    fun setBallCollisions(value: Boolean) {
        if (ballCollisions == value) return
        ballCollisions = value
        publish()
    }

    fun setWallDuplication(value: Boolean) {
        if (wallDuplication == value) return
        wallDuplication = value
        publish()
    }

    fun setArenaSize(width: Double, height: Double) {
        if (!acceptArenaSize(width, height)) return
        if (arenaWidth == width && arenaHeight == height) return
        arenaWidth = width
        arenaHeight = height
        if (!running) reclampBalls()
        publish()
    }

    fun tick(dt: Double, width: Double, height: Double) {
        if (acceptArenaSize(width, height) && (arenaWidth != width || arenaHeight != height)) {
            arenaWidth = width
            arenaHeight = height
            if (!running) reclampBalls()
        }
        if (!running) {
            publish()
            return
        }
        val step = clampedDt(dt)
        if (step > 0.0) {
            advance(step)
            elapsed += step
        }
        publish()
    }

    fun reportFrame(fpsSample: Double, memorySample: Double) {
        fps = if (!fpsSample.isFinite() || fpsSample <= 0.0) 0.0 else fpsSample
        memoryMb = memorySample
        if (running && fpsSample.isFinite() && fpsSample > 0.0) {
            minFps = if (minFps <= 0.0) fpsSample else min(minFps, fpsSample)
            maxFps = max(maxFps, fpsSample)
        }
        publish()
    }

    private fun resetRun() {
        running = false
        started = false
        totalCreated = 0
        wallCollisions = 0
        fps = 0.0
        minFps = 0.0
        maxFps = 0.0
        elapsed = 0.0
        seedBalls()
        publish()
    }

    private fun seedBalls() {
        balls.clear()
        rng = seed
        nextId = 0
        val count = min(initialBalls, maximumBalls).coerceAtLeast(0)
        repeat(count) { index ->
            val x = radius + nextUnit() * max(arenaWidth - 2.0 * radius, 1.0)
            val y = radius + nextUnit() * max(arenaHeight - 2.0 * radius, 1.0)
            val angle = nextUnit() * 2.0 * PI
            balls += Ball(
                id = index,
                x = x,
                y = y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                radius = radius,
                colorIndex = index,
            )
            nextId = index + 1
        }
        totalCreated = balls.size
    }

    private fun advance(dt: Double) {
        val spawned = mutableListOf<Ball>()
        for (index in balls.indices) {
            val moved = moveAndBounce(balls[index], dt)
            balls[index] = moved.ball
            if (moved.hitWall) {
                wallCollisions += 1
                if (wallDuplication) spawnFromWall(moved.ball, spawned)
            }
        }
        if (spawned.isNotEmpty()) balls.addAll(spawned)
        if (ballCollisions) resolveBallCollisions()
        reclampBalls()
    }

    private fun moveAndBounce(ball: Ball, dt: Double): MoveResult {
        var x = ball.x + ball.vx * dt
        var y = ball.y + ball.vy * dt
        var vx = ball.vx
        var vy = ball.vy
        var hit = false
        val r = ball.radius
        if (x - r < 0.0) {
            x = r
            vx = abs(vx)
            hit = true
        }
        if (x + r > arenaWidth) {
            x = arenaWidth - r
            vx = -abs(vx)
            hit = true
        }
        if (y - r < 0.0) {
            y = r
            vy = abs(vy)
            hit = true
        }
        if (y + r > arenaHeight) {
            y = arenaHeight - r
            vy = -abs(vy)
            hit = true
        }
        return MoveResult(ball.copy(x = x, y = y, vx = vx, vy = vy), hit)
    }

    private fun spawnFromWall(parent: Ball, spawned: MutableList<Ball>) {
        var added = 0
        while (added < multiplier && totalCreated < maximumBalls && balls.size + spawned.size < maximumBalls) {
            spawned += cloneBall(parent)
            totalCreated += 1
            added += 1
        }
    }

    private fun cloneBall(parent: Ball): Ball {
        val offset = (nextUnit() - 0.5) * 0.35
        var vx = -parent.vx + offset * speed
        var vy = parent.vy + offset * speed
        val length = hypot(vx, vy)
        if (length > 0.0) {
            vx = vx / length * speed
            vy = vy / length * speed
        } else {
            vx = speed
            vy = 0.0
        }
        var x = parent.x - sign(vx) * parent.radius
        var y = parent.y - sign(vy) * parent.radius
        x = x.coerceIn(parent.radius, max(arenaWidth - parent.radius, parent.radius))
        y = y.coerceIn(parent.radius, max(arenaHeight - parent.radius, parent.radius))
        val id = nextId
        nextId += 1
        return Ball(
            id = id,
            x = x,
            y = y,
            vx = vx,
            vy = vy,
            radius = parent.radius,
            colorIndex = (parent.colorIndex + 1) % PALETTE_SIZE,
        )
    }

    private fun resolveBallCollisions() {
        for (i in 0 until balls.size) {
            for (j in i + 1 until balls.size) {
                val a = balls[i]
                val b = balls[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = sqrt(dx * dx + dy * dy)
                val minDist = a.radius + b.radius
                if (dist <= 0.0 || dist >= minDist) continue
                val nx = dx / dist
                val ny = dy / dist
                val overlap = (minDist - dist) / 2.0
                var ax = a.x - nx * overlap
                var ay = a.y - ny * overlap
                var bx = b.x + nx * overlap
                var by = b.y + ny * overlap
                val aNorm = a.vx * nx + a.vy * ny
                val bNorm = b.vx * nx + b.vy * ny
                val avx = a.vx - aNorm * nx + bNorm * nx
                val avy = a.vy - aNorm * ny + bNorm * ny
                val bvx = b.vx - bNorm * nx + aNorm * nx
                val bvy = b.vy - bNorm * ny + aNorm * ny
                ax = ax.coerceIn(a.radius, max(arenaWidth - a.radius, a.radius))
                ay = ay.coerceIn(a.radius, max(arenaHeight - a.radius, a.radius))
                bx = bx.coerceIn(b.radius, max(arenaWidth - b.radius, b.radius))
                by = by.coerceIn(b.radius, max(arenaHeight - b.radius, b.radius))
                balls[i] = a.copy(x = ax, y = ay, vx = avx, vy = avy)
                balls[j] = b.copy(x = bx, y = by, vx = bvx, vy = bvy)
            }
        }
    }

    private fun reclampBalls() {
        for (index in balls.indices) {
            val ball = balls[index]
            balls[index] = ball.copy(
                x = ball.x.coerceIn(ball.radius, max(arenaWidth - ball.radius, ball.radius)),
                y = ball.y.coerceIn(ball.radius, max(arenaHeight - ball.radius, ball.radius)),
            )
        }
    }

    private fun acceptArenaSize(width: Double, height: Double): Boolean {
        if (!width.isFinite() || !height.isFinite()) return false
        return width > 2.0 * radius && height > 2.0 * radius
    }

    private fun clampedDt(dt: Double): Double {
        if (!dt.isFinite() || dt <= 0.0) return 0.0
        return min(dt, MAX_DT)
    }

    private fun nextUnit(): Double {
        rng = rng * LCG_MULTIPLIER + 1L
        return (rng.toULong() shr 33).toDouble() / UNIT_DIVISOR
    }

    private fun snapshot(): HomeUiState = HomeUiState(
        balls = balls.toList(),
        running = running,
        started = started,
        benchmark = benchmark,
        initialBalls = initialBalls,
        speed = speed,
        radius = radius,
        maximumBalls = maximumBalls,
        multiplier = multiplier,
        seed = seed,
        trails = trails,
        glow = glow,
        ballCollisions = ballCollisions,
        wallDuplication = wallDuplication,
        activeBalls = balls.size,
        totalCreated = totalCreated,
        wallCollisions = wallCollisions,
        fps = fps,
        minFps = minFps,
        maxFps = maxFps,
        memoryMb = memoryMb,
        elapsed = elapsed,
        arenaWidth = arenaWidth,
        arenaHeight = arenaHeight,
        capReached = balls.size == maximumBalls,
    )

    private fun publish() {
        val state = snapshot()
        _uiState.value = state
        emit(_balls, state.balls)
        emit(_running, state.running)
        emit(_started, state.started)
        emit(_benchmark, state.benchmark)
        emit(_initialBalls, state.initialBalls)
        emit(_speed, state.speed)
        emit(_radius, state.radius)
        emit(_maximumBalls, state.maximumBalls)
        emit(_multiplier, state.multiplier)
        emit(_seed, state.seed)
        emit(_trails, state.trails)
        emit(_glow, state.glow)
        emit(_ballCollisions, state.ballCollisions)
        emit(_wallDuplication, state.wallDuplication)
        emit(_activeBalls, state.activeBalls)
        emit(_totalCreated, state.totalCreated)
        emit(_wallCollisions, state.wallCollisions)
        emit(_fps, state.fps)
        emit(_minFps, state.minFps)
        emit(_maxFps, state.maxFps)
        emit(_memoryMb, state.memoryMb)
        emit(_elapsed, state.elapsed)
        emit(_capReached, state.capReached)
        emit(_arenaWidth, state.arenaWidth)
        emit(_arenaHeight, state.arenaHeight)
    }

    private fun <T> emit(flow: MutableStateFlow<T>, value: T) {
        if (flow.value != value) flow.value = value
    }

    private data class MoveResult(val ball: Ball, val hitWall: Boolean)

    companion object {
        const val DEFAULT_ARENA_WIDTH = 320.0
        const val DEFAULT_ARENA_HEIGHT = 480.0
        const val DEFAULT_SPEED = 180.0
        const val DEFAULT_RADIUS = 22.0
        const val DEFAULT_MULTIPLIER = 8
        const val DEFAULT_SEED = 1L
        const val PRESET_START = 2
        private const val MIN_INITIAL = 1
        private const val MAX_INITIAL = 500
        private const val MIN_SPEED = 20.0
        private const val MAX_SPEED = 600.0
        private const val MIN_RADIUS = 4.0
        private const val MAX_RADIUS = 48.0
        private const val MIN_CAP = 1
        private const val MAX_CAP = 10000
        private const val MIN_MULTIPLIER = 1
        private const val MAX_MULTIPLIER = 16
        private const val MAX_DT = 0.05
        private const val PALETTE_SIZE = 8
        private const val LCG_MULTIPLIER = 6364136223846793005L
        private const val UNIT_DIVISOR = 4294967295.0
    }
}
