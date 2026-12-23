package app.features.home

import android.os.Debug
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import app.R
import app.core.designsystem.AppCard
import app.core.designsystem.AppTheme
import app.core.designsystem.ControlContentPadding
import app.core.designsystem.scaledToHeight
import app.generated.AppIconSize
import app.generated.AppIcons
import app.generated.AppIdentity
import app.generated.AppSize
import app.generated.AppSpacing
import app.generated.AppTypography
import app.generated.Benchmark
import app.generated.HomeState
import app.generated.homeLoad

/** Counts Home shell compositions so AC-home-14 can assert ticks do not redraw the shell. */
internal object HomeShellComposition {
    var count: Int = 0
}

@Composable
fun HomeScreen(viewModel: HomeViewModel, onOpenSettings: () -> Unit) {
    val running by viewModel.running.collectAsStateWithLifecycle()
    val started by viewModel.started.collectAsStateWithLifecycle()
    HomeShell(
        viewModel = viewModel,
        running = running,
        started = started,
        onOpenSettings = onOpenSettings,
        onStart = viewModel::start,
        onPause = viewModel::pause,
        onResume = viewModel::resume,
        onReset = viewModel::reset,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeShell(
    viewModel: HomeViewModel,
    running: Boolean,
    started: Boolean,
    onOpenSettings: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
) {
    SideEffect { HomeShellComposition.count += 1 }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(AppIdentity.NAME) },
                actions = {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("home.openSettings")) {
                        Icon(
                            AppIcons.settings,
                            contentDescription = stringResource(R.string.home_open_settings),
                            modifier = Modifier.size(AppIconSize.md),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Text(stringResource(R.string.home_arena_title), style = AppTypography.title)
            HomeRunControls(
                running = running,
                started = started,
                onStart = onStart,
                onPause = onPause,
                onResume = onResume,
                onReset = onReset,
            )
            HomeArena(viewModel = viewModel, running = running, modifier = Modifier.weight(1f).fillMaxWidth())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                HomeControls(viewModel)
                HomePresets(viewModel)
                HomeHud(viewModel)
                HomeCapBanner(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeHud(viewModel: HomeViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("home.hud"),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            HudIntMetric(stringResource(R.string.home_metrics_active_balls), "home.metrics.activeBalls", viewModel.activeBalls)
            HudIntMetric(stringResource(R.string.home_metrics_total_created), "home.metrics.totalCreated", viewModel.totalCreated)
            HudIntMetric(stringResource(R.string.home_metrics_wall_collisions), "home.metrics.wallCollisions", viewModel.wallCollisions)
            HudFpsMetric(stringResource(R.string.home_metrics_fps), "home.metrics.fps", viewModel.fps)
            HudFpsMetric(stringResource(R.string.home_metrics_max_fps), "home.metrics.maxFps", viewModel.maxFps)
            HudFpsMetric(stringResource(R.string.home_metrics_min_fps), "home.metrics.minFps", viewModel.minFps)
            HudMemoryMetric(viewModel)
            HudElapsedMetric(viewModel)
            HudBenchmarkMetric(viewModel)
        }
    }
}

@Composable
private fun HudIntMetric(label: String, tag: String, flow: StateFlow<Int>) {
    val value by flow.collectAsStateWithLifecycle()
    HudMetric(label = label, value = value.toString(), tag = tag)
}

@Composable
private fun HudFpsMetric(label: String, tag: String, flow: StateFlow<Double>) {
    val value by flow.collectAsStateWithLifecycle()
    HudMetric(label = label, value = value.toInt().toString(), tag = tag)
}

@Composable
private fun HudMemoryMetric(viewModel: HomeViewModel) {
    val memory by viewModel.memory.collectAsStateWithLifecycle()
    val text = if (memory < 0.0) stringResource(R.string.home_metrics_unavailable) else memory.toInt().toString()
    HudMetric(label = stringResource(R.string.home_metrics_memory), value = text, tag = "home.metrics.memory")
}

@Composable
private fun HudElapsedMetric(viewModel: HomeViewModel) {
    val elapsed by viewModel.elapsed.collectAsStateWithLifecycle()
    HudMetric(
        label = stringResource(R.string.home_metrics_elapsed),
        value = elapsed.toString(),
        tag = "home.metrics.elapsed",
    )
}

@Composable
private fun HudBenchmarkMetric(viewModel: HomeViewModel) {
    val benchmark by viewModel.benchmark.collectAsStateWithLifecycle()
    HudMetric(
        label = stringResource(R.string.home_metrics_benchmark),
        value = stringResource(benchmarkLabel(benchmark)),
        tag = "home.metrics.benchmark",
    )
}

@Composable
private fun HudMetric(label: String, value: String, tag: String) {
    Column(modifier = Modifier.testTag(tag)) {
        Text(label, style = AppTypography.caption, color = AppTheme.colors.onSurfaceVariant)
        Text(value, style = AppTypography.body)
    }
}

@Composable
private fun HomeCapBanner(viewModel: HomeViewModel) {
    val capReached by viewModel.capReached.collectAsStateWithLifecycle()
    if (capReached) {
        Text(
            stringResource(R.string.home_cap_reached),
            style = AppTypography.label,
            color = AppTheme.colors.primary,
            modifier = Modifier.testTag("home.capReached"),
        )
    }
}

@Composable
private fun HomeArena(viewModel: HomeViewModel, running: Boolean, modifier: Modifier = Modifier) {
    val balls by viewModel.balls.collectAsStateWithLifecycle()
    val trails by viewModel.trails.collectAsStateWithLifecycle()
    val glow by viewModel.glow.collectAsStateWithLifecycle()
    val arenaWidth by viewModel.arenaWidth.collectAsStateWithLifecycle()
    val arenaHeight by viewModel.arenaHeight.collectAsStateWithLifecycle()
    val colors = AppTheme.colors
    val palette = remember(colors) {
        listOf(colors.ball1, colors.ball2, colors.ball3, colors.ball4, colors.ball5, colors.ball6, colors.ball7, colors.ball8)
    }
    val arenaFill = colors.surfaceVariant
    val trailFade = colors.surfaceVariant.copy(alpha = 0.28f)
    val arenaLabel = stringResource(R.string.home_arena)
    val defaultArena = remember { homeLoad() }
    var canvasWidth by remember { mutableDoubleStateOf(defaultArena.arenaWidth) }
    var canvasHeight by remember { mutableDoubleStateOf(defaultArena.arenaHeight) }
    val latestWidth = rememberUpdatedState(canvasWidth)
    val latestHeight = rememberUpdatedState(canvasHeight)

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var lastNanos = 0L
        var reportElapsed = 0.0
        var frames = 0
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000.0
                    viewModel.tick(dt, latestWidth.value, latestHeight.value)
                    reportElapsed += dt
                    frames += 1
                    if (reportElapsed >= 0.25) {
                        val fps = if (reportElapsed > 0.0) frames / reportElapsed else 0.0
                        viewModel.reportFrame(fps, processMemoryMb())
                        reportElapsed = 0.0
                        frames = 0
                    }
                }
                lastNanos = now
            }
        }
    }

    Canvas(
        modifier = modifier
            .testTag("home.arena")
            .semantics { contentDescription = arenaLabel }
            .onSizeChanged { size ->
                canvasWidth = size.width.toDouble()
                canvasHeight = size.height.toDouble()
                viewModel.setArenaSize(canvasWidth, canvasHeight)
            },
    ) {
        if (trails) {
            drawRect(trailFade)
        } else {
            drawRect(arenaFill)
        }
        val scaleX = if (arenaWidth > 0.0) size.width / arenaWidth.toFloat() else 1f
        val scaleY = if (arenaHeight > 0.0) size.height / arenaHeight.toFloat() else 1f
        balls.forEach { ball ->
            val color = palette[ball.colorIndex.mod(palette.size)]
            val center = Offset((ball.x * scaleX).toFloat(), (ball.y * scaleY).toFloat())
            val radius = (ball.radius * ((scaleX + scaleY) / 2f)).toFloat()
            if (glow) {
                drawCircle(color = color.copy(alpha = 0.28f), radius = radius * 1.7f, center = center)
            }
            drawCircle(color = color, radius = radius, center = center)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeRunControls(
    running: Boolean,
    started: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        HomeActionButton(stringResource(R.string.home_start), "home.start", enabled = !started, onClick = onStart)
        HomeActionButton(stringResource(R.string.home_pause), "home.pause", enabled = running, onClick = onPause)
        HomeActionButton(stringResource(R.string.home_resume), "home.resume", enabled = started && !running, onClick = onResume)
        HomeActionButton(stringResource(R.string.home_reset), "home.reset", enabled = true, onClick = onReset)
    }
}

@Composable
private fun HomeActionButton(label: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.height(AppSize.touchTarget).testTag(tag),
        contentPadding = ControlContentPadding,
    ) {
        Text(label, style = AppTypography.label)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomePresets(viewModel: HomeViewModel) {
    val selected by viewModel.benchmark.collectAsStateWithLifecycle()
    AppCard {
        Text(stringResource(R.string.home_presets_title), style = AppTypography.label, color = AppTheme.colors.onSurfaceVariant)
        FlowRow(
            modifier = Modifier.fillMaxWidth().testTag("home.benchmark"),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Benchmark.entries.forEach { preset ->
                Button(
                    onClick = { viewModel.chooseBenchmark(preset) },
                    enabled = preset != selected,
                    modifier = Modifier.height(AppSize.touchTarget),
                    contentPadding = ControlContentPadding,
                ) {
                    Text(stringResource(benchmarkLabel(preset)), style = AppTypography.label)
                }
            }
        }
    }
}

@Composable
private fun HomeControls(viewModel: HomeViewModel) {
    val initialBalls by viewModel.initialBalls.collectAsStateWithLifecycle()
    val speed by viewModel.speed.collectAsStateWithLifecycle()
    val radius by viewModel.radius.collectAsStateWithLifecycle()
    val cap by viewModel.cap.collectAsStateWithLifecycle()
    val multiplier by viewModel.multiplier.collectAsStateWithLifecycle()
    val seed by viewModel.seed.collectAsStateWithLifecycle()
    val trails by viewModel.trails.collectAsStateWithLifecycle()
    val glow by viewModel.glow.collectAsStateWithLifecycle()
    val collisions by viewModel.ballCollisions.collectAsStateWithLifecycle()
    val duplication by viewModel.wallDuplication.collectAsStateWithLifecycle()

    AppCard(modifier = Modifier.testTag("home.controls")) {
        Text(stringResource(R.string.home_controls_title), style = AppTypography.label, color = AppTheme.colors.onSurfaceVariant)
        HomeIntField(stringResource(R.string.home_initial_balls), "home.initialBalls", initialBalls, viewModel::setInitialBalls)
        HomeDoubleField(stringResource(R.string.home_ball_speed), "home.ballSpeed", speed, viewModel::setSpeed)
        HomeDoubleField(stringResource(R.string.home_ball_radius), "home.ballRadius", radius, viewModel::setRadius)
        HomeIntField(stringResource(R.string.home_maximum_balls), "home.maximumBalls", cap, viewModel::setCap)
        HomeIntField(stringResource(R.string.home_duplication_multiplier), "home.duplicationMultiplier", multiplier, viewModel::setMultiplier)
        HomeLongField(stringResource(R.string.home_random_seed), "home.randomSeed", seed, viewModel::setSeed)
        HomeToggle(stringResource(R.string.home_ball_trails), "home.ballTrails", trails, viewModel::setTrails)
        HomeToggle(stringResource(R.string.home_ball_glow), "home.ballGlow", glow, viewModel::setGlow)
        HomeToggle(stringResource(R.string.home_ball_collisions), "home.ballCollisions", collisions, viewModel::setBallCollisions)
        HomeToggle(stringResource(R.string.home_wall_duplication), "home.wallDuplication", duplication, viewModel::setWallDuplication)
    }
}

@Composable
private fun HomeIntField(label: String, tag: String, value: Int, onChange: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { next ->
            text = next
            next.toIntOrNull()?.let(onChange)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
private fun HomeDoubleField(label: String, tag: String, value: Double, onChange: (Double) -> Unit) {
    var text by remember(value) { mutableStateOf(formatControlNumber(value)) }
    OutlinedTextField(
        value = text,
        onValueChange = { next ->
            text = next
            next.toDoubleOrNull()?.let(onChange)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
private fun HomeLongField(label: String, tag: String, value: Long, onChange: (Long) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { next ->
            text = next
            next.toLongOrNull()?.let(onChange)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
private fun HomeToggle(label: String, tag: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppSize.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        Text(label, style = AppTypography.body, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.scaledToHeight(AppSize.touchTarget),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    onOpenSettings: () -> Unit,
    onStart: () -> Unit = {},
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onReset: () -> Unit = {},
    onSelectBenchmark: (Benchmark) -> Unit = {},
    onInitialBalls: (Int) -> Unit = {},
    onSpeed: (Double) -> Unit = {},
    onRadius: (Double) -> Unit = {},
    onCap: (Int) -> Unit = {},
    onMultiplier: (Int) -> Unit = {},
    onSeed: (Long) -> Unit = {},
    onTrails: (Boolean) -> Unit = {},
    onGlow: (Boolean) -> Unit = {},
    onBallCollisions: (Boolean) -> Unit = {},
    onWallDuplication: (Boolean) -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(AppIdentity.NAME) },
                actions = {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("home.openSettings")) {
                        Icon(
                            AppIcons.settings,
                            contentDescription = stringResource(R.string.home_open_settings),
                            modifier = Modifier.size(AppIconSize.md),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            Text(stringResource(R.string.home_arena_title), style = AppTypography.title)
            HomeRunControls(
                running = state.running,
                started = state.started,
                onStart = onStart,
                onPause = onPause,
                onResume = onResume,
                onReset = onReset,
            )
            StaticArena(state = state, modifier = Modifier.weight(1f).fillMaxWidth())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                StaticControls(
                    state = state,
                    onInitialBalls = onInitialBalls,
                    onSpeed = onSpeed,
                    onRadius = onRadius,
                    onMaximumBalls = onCap,
                    onMultiplier = onMultiplier,
                    onSeed = onSeed,
                    onTrails = onTrails,
                    onGlow = onGlow,
                    onBallCollisions = onBallCollisions,
                    onWallDuplication = onWallDuplication,
                )
                StaticPresets(selected = state.benchmark, onSelectBenchmark = onSelectBenchmark)
                StaticHud(state)
                if (state.capReached) {
                    Text(
                        stringResource(R.string.home_cap_reached),
                        style = AppTypography.label,
                        color = AppTheme.colors.primary,
                        modifier = Modifier.testTag("home.capReached"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaticHud(state: HomeUiState) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("home.hud"),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            HudMetric(stringResource(R.string.home_metrics_active_balls), state.activeBalls.toString(), "home.metrics.activeBalls")
            HudMetric(stringResource(R.string.home_metrics_total_created), state.totalCreated.toString(), "home.metrics.totalCreated")
            HudMetric(stringResource(R.string.home_metrics_wall_collisions), state.wallCollisions.toString(), "home.metrics.wallCollisions")
            HudMetric(stringResource(R.string.home_metrics_fps), state.fps.toInt().toString(), "home.metrics.fps")
            HudMetric(stringResource(R.string.home_metrics_max_fps), state.maxFps.toInt().toString(), "home.metrics.maxFps")
            HudMetric(stringResource(R.string.home_metrics_min_fps), state.minFps.toInt().toString(), "home.metrics.minFps")
            val memory = if (state.memory < 0.0) stringResource(R.string.home_metrics_unavailable) else state.memory.toInt().toString()
            HudMetric(stringResource(R.string.home_metrics_memory), memory, "home.metrics.memory")
            HudMetric(stringResource(R.string.home_metrics_elapsed), state.elapsed.toString(), "home.metrics.elapsed")
            HudMetric(stringResource(R.string.home_metrics_benchmark), stringResource(benchmarkLabel(state.benchmark)), "home.metrics.benchmark")
        }
    }
}

@Composable
private fun StaticArena(state: HomeUiState, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val palette = listOf(colors.ball1, colors.ball2, colors.ball3, colors.ball4, colors.ball5, colors.ball6, colors.ball7, colors.ball8)
    val arenaLabel = stringResource(R.string.home_arena)
    Canvas(
        modifier = modifier
            .testTag("home.arena")
            .semantics { contentDescription = arenaLabel },
    ) {
        drawRect(colors.surfaceVariant)
        val scaleX = if (state.arenaWidth > 0.0) size.width / state.arenaWidth.toFloat() else 1f
        val scaleY = if (state.arenaHeight > 0.0) size.height / state.arenaHeight.toFloat() else 1f
        state.balls.forEach { ball ->
            val color = palette[ball.colorIndex.mod(palette.size)]
            val center = Offset((ball.x * scaleX).toFloat(), (ball.y * scaleY).toFloat())
            val radius = (ball.radius * ((scaleX + scaleY) / 2f)).toFloat()
            if (state.glow) {
                drawCircle(color = color.copy(alpha = 0.28f), radius = radius * 1.7f, center = center)
            }
            drawCircle(color = color, radius = radius, center = center)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaticPresets(selected: Benchmark, onSelectBenchmark: (Benchmark) -> Unit) {
    AppCard {
        Text(stringResource(R.string.home_presets_title), style = AppTypography.label, color = AppTheme.colors.onSurfaceVariant)
        FlowRow(
            modifier = Modifier.fillMaxWidth().testTag("home.benchmark"),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Benchmark.entries.forEach { preset ->
                Button(
                    onClick = { onSelectBenchmark(preset) },
                    enabled = preset != selected,
                    modifier = Modifier.height(AppSize.touchTarget),
                    contentPadding = ControlContentPadding,
                ) {
                    Text(stringResource(benchmarkLabel(preset)), style = AppTypography.label)
                }
            }
        }
    }
}

@Composable
private fun StaticControls(
    state: HomeUiState,
    onInitialBalls: (Int) -> Unit,
    onSpeed: (Double) -> Unit,
    onRadius: (Double) -> Unit,
    onMaximumBalls: (Int) -> Unit,
    onMultiplier: (Int) -> Unit,
    onSeed: (Long) -> Unit,
    onTrails: (Boolean) -> Unit,
    onGlow: (Boolean) -> Unit,
    onBallCollisions: (Boolean) -> Unit,
    onWallDuplication: (Boolean) -> Unit,
) {
    AppCard(modifier = Modifier.testTag("home.controls")) {
        Text(stringResource(R.string.home_controls_title), style = AppTypography.label, color = AppTheme.colors.onSurfaceVariant)
        HomeIntField(stringResource(R.string.home_initial_balls), "home.initialBalls", state.initialBalls, onInitialBalls)
        HomeDoubleField(stringResource(R.string.home_ball_speed), "home.ballSpeed", state.speed, onSpeed)
        HomeDoubleField(stringResource(R.string.home_ball_radius), "home.ballRadius", state.radius, onRadius)
        HomeIntField(stringResource(R.string.home_maximum_balls), "home.maximumBalls", state.cap, onMaximumBalls)
        HomeIntField(stringResource(R.string.home_duplication_multiplier), "home.duplicationMultiplier", state.multiplier, onMultiplier)
        HomeLongField(stringResource(R.string.home_random_seed), "home.randomSeed", state.seed, onSeed)
        HomeToggle(stringResource(R.string.home_ball_trails), "home.ballTrails", state.trails, onTrails)
        HomeToggle(stringResource(R.string.home_ball_glow), "home.ballGlow", state.glow, onGlow)
        HomeToggle(stringResource(R.string.home_ball_collisions), "home.ballCollisions", state.ballCollisions, onBallCollisions)
        HomeToggle(stringResource(R.string.home_wall_duplication), "home.wallDuplication", state.wallDuplication, onWallDuplication)
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    AppTheme(darkTheme = false) {
        HomeContent(state = homeUiState(homeLoad()), onOpenSettings = {})
    }
}

private fun homeUiState(state: HomeState) = HomeUiState(
    running = state.running,
    started = state.started,
    balls = state.balls,
    activeBalls = state.activeBalls,
    totalCreated = state.totalCreated,
    wallCollisions = state.wallCollisions,
    fps = state.fps,
    minFps = state.minFps,
    maxFps = state.maxFps,
    memory = state.memory,
    elapsed = state.elapsed,
    benchmark = state.benchmark,
    initialBalls = state.initialBalls,
    speed = state.speed,
    radius = state.radius,
    cap = state.cap,
    multiplier = state.multiplier,
    seed = state.seed,
    trails = state.trails,
    glow = state.glow,
    ballCollisions = state.ballCollisions,
    wallDuplication = state.wallDuplication,
    arenaWidth = state.arenaWidth,
    arenaHeight = state.arenaHeight,
    capReached = state.capReached,
    rng = state.rng,
    nextId = state.nextId,
)

private fun benchmarkLabel(benchmark: Benchmark): Int = when (benchmark) {
    Benchmark.LIGHT -> R.string.home_benchmark_light
    Benchmark.MEDIUM -> R.string.home_benchmark_medium
    Benchmark.HEAVY -> R.string.home_benchmark_heavy
    Benchmark.EXTREME -> R.string.home_benchmark_extreme
    Benchmark.STRESS -> R.string.home_benchmark_stress
}

private fun formatControlNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

private fun processMemoryMb(): Double = try {
    val info = Debug.MemoryInfo()
    Debug.getMemoryInfo(info)
    val pssKb = info.totalPss
    if (pssKb <= 0) -1.0 else pssKb / 1024.0
} catch (_: Throwable) {
    -1.0
}
