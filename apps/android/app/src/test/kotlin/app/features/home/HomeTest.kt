package app.features.home

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import app.R
import app.core.AppContainer
import app.core.LocalAppContainer
import app.core.LogicSdk
import app.core.designsystem.AppTheme
import app.core.navigation.AppNavigation
import app.generated.AppIdentity
import app.generated.Benchmark
import app.generated.HomeState
import app.generated.HomeStore
import app.generated.benchmarkCap
import app.generated.chooseBenchmark as chooseBenchmarkAction
import app.generated.homeLoad
import app.generated.homeReduce
import app.generated.pause as pauseAction
import app.generated.reportFrame as reportFrameAction
import app.generated.reset as resetAction
import app.generated.resume as resumeAction
import app.generated.setCap as setCapAction
import app.generated.setGlow as setGlowAction
import app.generated.setBallCollisions as setBallCollisionsAction
import app.generated.setRadius as setRadiusAction
import app.generated.setSeed as setSeedAction
import app.generated.setSpeed as setSpeedAction
import app.generated.setTrails as setTrailsAction
import app.generated.setWallDuplication as setWallDuplicationAction
import app.generated.start as startAction
import app.generated.tick as tickAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HomeTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        LogicSdk.configurePreview()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun string(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    /** The app as it starts: the real navigation, with in-memory dependencies. */
    private fun launch() {
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides AppContainer.preview()) {
                AppTheme(darkTheme = false) { AppNavigation() }
            }
        }
    }

    private fun homeViewModel() = HomeViewModel(NoOpHomeRepository())

    private fun TestScope.observe(viewModel: HomeViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    private fun HomeViewModel.tickUntil(limit: Int = 400, predicate: (HomeUiState) -> Boolean): HomeUiState {
        val loaded = homeLoad()
        start()
        repeat(limit) {
            tick(0.05, loaded.arenaWidth, loaded.arenaHeight)
            val state = uiState.value
            if (predicate(state)) return state
        }
        return uiState.value
    }

    private fun assertPublished(expected: HomeState, actual: HomeUiState) {
        assertEquals(expected.running, actual.running)
        assertEquals(expected.started, actual.started)
        assertEquals(expected.balls, actual.balls)
        assertEquals(expected.activeBalls, actual.activeBalls)
        assertEquals(expected.totalCreated, actual.totalCreated)
        assertEquals(expected.wallCollisions, actual.wallCollisions)
        assertEquals(expected.fps, actual.fps, 0.0)
        assertEquals(expected.minFps, actual.minFps, 0.0)
        assertEquals(expected.maxFps, actual.maxFps, 0.0)
        assertEquals(expected.memory, actual.memory, 0.0)
        assertEquals(expected.elapsed, actual.elapsed, 0.0)
        assertEquals(expected.benchmark, actual.benchmark)
        assertEquals(expected.initialBalls, actual.initialBalls)
        assertEquals(expected.speed, actual.speed, 0.0)
        assertEquals(expected.radius, actual.radius, 0.0)
        assertEquals(expected.cap, actual.cap)
        assertEquals(expected.multiplier, actual.multiplier)
        assertEquals(expected.seed, actual.seed)
        assertEquals(expected.trails, actual.trails)
        assertEquals(expected.glow, actual.glow)
        assertEquals(expected.ballCollisions, actual.ballCollisions)
        assertEquals(expected.wallDuplication, actual.wallDuplication)
        assertEquals(expected.arenaWidth, actual.arenaWidth, 0.0)
        assertEquals(expected.arenaHeight, actual.arenaHeight, 0.0)
        assertEquals(expected.capReached, actual.capReached)
    }

    @Test
    fun `AC-home-1 shows the app name as its title`() {
        launch()
        compose.onNodeWithText(AppIdentity.NAME).assertIsDisplayed()
    }

    @Test
    fun `AC-home-2 shows the five presets, the HUD labels, Start, Pause, Resume, and Reset`() {
        launch()
        compose.onNodeWithTag("home.start").assertIsDisplayed()
        compose.onNodeWithTag("home.pause").assertIsDisplayed()
        compose.onNodeWithTag("home.resume").assertIsDisplayed()
        compose.onNodeWithTag("home.reset").assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_start)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_pause)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_resume)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_reset)).assertIsDisplayed()

        compose.onNodeWithTag("home.benchmark").performScrollTo()
        compose.onAllNodesWithText(string(R.string.home_benchmark_light))[0].assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_benchmark_medium)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_benchmark_heavy)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_benchmark_extreme)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_benchmark_stress)).performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag("home.hud").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_active_balls)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_total_created)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_wall_collisions)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_fps)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_max_fps)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_min_fps)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_memory)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_elapsed)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_metrics_benchmark)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `AC-home-3 the Settings entry point opens Settings`() {
        launch()
        compose.onNodeWithContentDescription(string(R.string.home_open_settings)).assertIsDisplayed()
        compose.onNodeWithTag("home.openSettings").performClick()
        compose.onNodeWithText(string(R.string.settings_title)).assertIsDisplayed()

        compose.onNodeWithContentDescription(string(R.string.common_back)).performClick()
        compose.onNodeWithText(AppIdentity.NAME).assertIsDisplayed()
        compose.onNodeWithTag("home.start").assertIsDisplayed()
    }

    @Test
    fun `AC-home-4 Light is the default benchmark and starts idle with Light's start count`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        val loaded = homeLoad()
        val state = viewModel.uiState.value
        assertPublished(loaded, state)
        assertEquals(Benchmark.LIGHT, state.benchmark)
        assertFalse(state.running)
        assertFalse(state.started)
        assertEquals(loaded.initialBalls, state.activeBalls)
        assertEquals(benchmarkCap(Benchmark.LIGHT), state.cap)
        assertEquals(0.0, state.elapsed, 0.0)
    }

    @Test
    fun `AC-home-5 Start runs the sim, Pause freezes ball count and collisions, Resume continues the same run`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        val loaded = homeLoad()
        val started = homeReduce(loaded, startAction())
        viewModel.start()
        assertPublished(started.state, viewModel.uiState.value)
        assertTrue(viewModel.uiState.value.running)
        assertTrue(viewModel.uiState.value.started)

        viewModel.tickUntil { it.wallCollisions > 0 || it.elapsed > 0.2 }
        val afterStart = viewModel.uiState.value
        assertTrue(afterStart.elapsed > 0.0)

        val pausedStep = homeReduce(
            HomeState(
                running = afterStart.running,
                started = afterStart.started,
                balls = afterStart.balls,
                activeBalls = afterStart.activeBalls,
                totalCreated = afterStart.totalCreated,
                wallCollisions = afterStart.wallCollisions,
                fps = afterStart.fps,
                minFps = afterStart.minFps,
                maxFps = afterStart.maxFps,
                memory = afterStart.memory,
                elapsed = afterStart.elapsed,
                benchmark = afterStart.benchmark,
                initialBalls = afterStart.initialBalls,
                speed = afterStart.speed,
                radius = afterStart.radius,
                cap = afterStart.cap,
                multiplier = afterStart.multiplier,
                seed = afterStart.seed,
                trails = afterStart.trails,
                glow = afterStart.glow,
                ballCollisions = afterStart.ballCollisions,
                wallDuplication = afterStart.wallDuplication,
                arenaWidth = afterStart.arenaWidth,
                arenaHeight = afterStart.arenaHeight,
                capReached = afterStart.capReached,
                rng = afterStart.rng,
                nextId = afterStart.nextId,
            ),
            pauseAction(),
        )
        viewModel.pause()
        val paused = viewModel.uiState.value
        assertPublished(pausedStep.state, paused)
        assertFalse(paused.running)
        assertTrue(paused.started)
        repeat(20) { viewModel.tick(0.05, loaded.arenaWidth, loaded.arenaHeight) }
        val stillPaused = viewModel.uiState.value
        assertEquals(paused.activeBalls, stillPaused.activeBalls)
        assertEquals(paused.wallCollisions, stillPaused.wallCollisions)
        assertEquals(paused.elapsed, stillPaused.elapsed, 0.0)
        assertEquals(paused.balls, stillPaused.balls)

        viewModel.resume()
        assertTrue(viewModel.uiState.value.running)
        viewModel.tick(0.05, loaded.arenaWidth, loaded.arenaHeight)
        val resumed = viewModel.uiState.value
        assertTrue(resumed.elapsed > paused.elapsed)
        assertEquals(paused.totalCreated, resumed.totalCreated.coerceAtLeast(paused.totalCreated))
        assertTrue(resumed.started)
    }

    @Test
    fun `AC-home-6 a wall hit below the cap increases active balls, total created, and wall collisions`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        val before = viewModel.uiState.value
        val after = viewModel.tickUntil { it.wallCollisions > before.wallCollisions }
        assertTrue(after.wallCollisions > before.wallCollisions)
        assertTrue(after.activeBalls > before.activeBalls)
        assertTrue(after.totalCreated > before.totalCreated)
        assertTrue(after.activeBalls < after.cap)

        HomeStore().use { store ->
            val loaded = homeLoad()
            store.dispatch(startAction())
            repeat(400) {
                store.dispatch(tickAction(0.05, loaded.arenaWidth, loaded.arenaHeight))
                if (store.state().wallCollisions > 0) return@repeat
            }
            val rust = store.state()
            assertTrue(rust.wallCollisions > 0)
            assertTrue(rust.activeBalls > loaded.activeBalls)
            assertTrue(rust.totalCreated > loaded.totalCreated)
        }
    }

    @Test
    fun `AC-home-7 at the cap, wall hits still count and active balls stay at the cap`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        val startCount = homeLoad().initialBalls
        val capped = homeReduce(homeLoad(), setCapAction(startCount))
        viewModel.setCap(startCount)
        assertPublished(capped.state, viewModel.uiState.value)
        assertEquals(startCount, viewModel.uiState.value.activeBalls)
        assertTrue(viewModel.uiState.value.capReached)

        val after = viewModel.tickUntil { it.wallCollisions > 0 }
        assertTrue(after.wallCollisions > 0)
        assertEquals(after.cap, after.activeBalls)
        assertEquals(startCount, after.totalCreated)
    }

    @Test
    fun `AC-home-8 Reset restores the current preset and zeros the counters`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        viewModel.tickUntil { it.wallCollisions > 0 }
        viewModel.reportFrame(48.0, 32.0)
        assertTrue(viewModel.uiState.value.wallCollisions > 0)

        viewModel.reset()
        val loaded = homeLoad()
        val state = viewModel.uiState.value
        val resetFromLoaded = homeReduce(loaded, resetAction())
        assertEquals(Benchmark.LIGHT, state.benchmark)
        assertEquals(loaded.initialBalls, state.activeBalls)
        assertEquals(loaded.initialBalls, state.totalCreated)
        assertEquals(0, state.wallCollisions)
        assertEquals(0.0, state.elapsed, 0.0)
        assertEquals(0.0, state.minFps, 0.0)
        assertEquals(0.0, state.maxFps, 0.0)
        assertFalse(state.running)
        assertFalse(state.started)
        assertEquals(resetFromLoaded.state.activeBalls, state.activeBalls)
        assertEquals(resetFromLoaded.state.wallCollisions, state.wallCollisions)
    }

    @Test
    fun `AC-home-9 choosing another benchmark loads that preset`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        viewModel.setSpeed(240.0)
        viewModel.setRadius(16.0)
        viewModel.setMultiplier(4)
        viewModel.setSeed(9)
        viewModel.setTrails(false)
        viewModel.setGlow(false)
        viewModel.setBallCollisions(false)
        viewModel.setWallDuplication(false)

        var expected = homeLoad()
        expected = homeReduce(expected, setSpeedAction(240.0)).state
        expected = homeReduce(expected, setRadiusAction(16.0)).state
        expected = homeReduce(expected, app.generated.setMultiplier(4)).state
        expected = homeReduce(expected, setSeedAction(9)).state
        expected = homeReduce(expected, setTrailsAction(false)).state
        expected = homeReduce(expected, setGlowAction(false)).state
        expected = homeReduce(expected, setBallCollisionsAction(false)).state
        expected = homeReduce(expected, setWallDuplicationAction(false)).state
        val heavy = homeReduce(expected, chooseBenchmarkAction(Benchmark.HEAVY))

        viewModel.chooseBenchmark(Benchmark.HEAVY)
        val state = viewModel.uiState.value
        assertPublished(heavy.state, state)
        assertEquals(Benchmark.HEAVY, state.benchmark)
        assertEquals(benchmarkCap(Benchmark.HEAVY), state.cap)
        assertEquals(homeLoad().initialBalls, state.initialBalls)
        assertEquals(homeLoad().initialBalls, state.activeBalls)
        assertEquals(homeLoad().speed, state.speed, 0.0)
        assertEquals(homeLoad().radius, state.radius, 0.0)
        assertEquals(homeLoad().multiplier, state.multiplier)
        assertEquals(homeLoad().seed, state.seed)
        assertFalse(state.trails)
        assertFalse(state.glow)
        assertFalse(state.ballCollisions)
        assertFalse(state.wallDuplication)
        assertFalse(state.running)
        assertEquals(0, state.wallCollisions)
    }

    @Test
    fun `AC-home-10 after a running sample, the HUD shows FPS, min FPS, max FPS, and memory or unavailable`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        val loaded = homeLoad()
        viewModel.start()
        viewModel.tick(0.016, loaded.arenaWidth, loaded.arenaHeight)
        viewModel.reportFrame(60.0, 41.0)
        var state = viewModel.uiState.value
        assertEquals(60.0, state.fps, 0.0)
        assertEquals(60.0, state.minFps, 0.0)
        assertEquals(60.0, state.maxFps, 0.0)
        assertEquals(41.0, state.memory, 0.0)

        viewModel.reportFrame(30.0, -1.0)
        state = viewModel.uiState.value
        assertEquals(30.0, state.fps, 0.0)
        assertEquals(30.0, state.minFps, 0.0)
        assertEquals(60.0, state.maxFps, 0.0)
        assertTrue(state.memory < 0.0)

        val nanSample = homeReduce(
            HomeState(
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
            ),
            reportFrameAction(Double.NaN, 12.0),
        )
        viewModel.reportFrame(Double.NaN, 12.0)
        state = viewModel.uiState.value
        assertPublished(nanSample.state, state)
        assertEquals(0.0, state.fps, 0.0)
        assertEquals(30.0, state.minFps, 0.0)
        assertEquals(60.0, state.maxFps, 0.0)
    }

    @Test
    fun `AC-home-11 changing maximum balls updates the cap and resets the run`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        viewModel.tickUntil { it.wallCollisions > 0 }
        viewModel.setCap(250)
        val state = viewModel.uiState.value
        assertEquals(250, state.cap)
        assertEquals(homeLoad().initialBalls, state.activeBalls)
        assertEquals(0, state.wallCollisions)
        assertEquals(0.0, state.elapsed, 0.0)
        assertFalse(state.running)
        assertFalse(state.started)
        val fromIdle = homeReduce(homeLoad(), setCapAction(250))
        assertEquals(fromIdle.state.cap, state.cap)
        assertEquals(fromIdle.state.activeBalls, state.activeBalls)
        assertEquals(fromIdle.state.wallCollisions, state.wallCollisions)
    }

    @Test
    fun `AC-home-12 turning wall duplication off stops new balls on wall hits`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        val toggled = homeReduce(homeLoad(), setWallDuplicationAction(false))
        viewModel.setWallDuplication(false)
        assertPublished(toggled.state, viewModel.uiState.value)
        val before = viewModel.uiState.value
        assertEquals(homeLoad().initialBalls, before.activeBalls)
        val after = viewModel.tickUntil { it.wallCollisions > 0 }
        assertTrue(after.wallCollisions > 0)
        assertEquals(before.activeBalls, after.activeBalls)
        assertEquals(before.totalCreated, after.totalCreated)
    }

    @Test
    fun `AC-home-13 while Home is idle, elapsed time stays at zero and the start ball count does not change`() = runTest {
        val viewModel = homeViewModel()
        observe(viewModel)
        val loaded = homeLoad()
        val startCount = viewModel.uiState.value.activeBalls
        repeat(30) {
            viewModel.tick(0.05, loaded.arenaWidth, loaded.arenaHeight)
        }
        viewModel.setArenaSize(400.0, 640.0)
        viewModel.tick(0.05, 400.0, 640.0)
        val state = viewModel.uiState.value
        assertFalse(state.running)
        assertFalse(state.started)
        assertEquals(0.0, state.elapsed, 0.0)
        assertEquals(startCount, state.activeBalls)
        assertEquals(0, state.wallCollisions)
        assertEquals(loaded.elapsed, state.elapsed, 0.0)
    }

    @Test
    fun `AC-home-14 while the arena is running, the Home screen shell does not re-render on ball ticks`() {
        val viewModel = homeViewModel()
        HomeShellComposition.count = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AppTheme(darkTheme = false) {
                HomeScreen(viewModel = viewModel, onOpenSettings = {})
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()

        viewModel.start()
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        val afterStart = HomeShellComposition.count
        val ballsBefore = viewModel.uiState.value.balls
        val loaded = homeLoad()

        repeat(6) {
            viewModel.tick(0.016, viewModel.uiState.value.arenaWidth, viewModel.uiState.value.arenaHeight)
            compose.mainClock.advanceTimeByFrame()
        }
        compose.waitForIdle()

        assertTrue(viewModel.uiState.value.balls != ballsBefore)
        assertEquals(afterStart, HomeShellComposition.count)
        assertTrue(loaded.arenaWidth > 0.0)
    }
}
