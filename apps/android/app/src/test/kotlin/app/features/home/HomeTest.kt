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
import app.core.designsystem.AppTheme
import app.core.navigation.AppNavigation
import app.generated.AppIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HomeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    /** The app as it starts: the real navigation, with in-memory dependencies. */
    private fun launch() {
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides AppContainer.preview()) {
                AppTheme(darkTheme = false) { AppNavigation() }
            }
        }
    }

    private fun HomeViewModel.tickUntil(limit: Int = 400, predicate: (HomeUiState) -> Boolean): HomeUiState {
        start()
        repeat(limit) {
            tick(0.05, HomeViewModel.DEFAULT_ARENA_WIDTH, HomeViewModel.DEFAULT_ARENA_HEIGHT)
            val state = uiState.value
            if (predicate(state)) return state
        }
        return uiState.value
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
    fun `AC-home-4 Light is the default benchmark and starts idle with Light's start count`() {
        val viewModel = HomeViewModel()
        val state = viewModel.uiState.value
        assertEquals(Benchmark.LIGHT, state.benchmark)
        assertFalse(state.running)
        assertFalse(state.started)
        assertEquals(HomeViewModel.PRESET_START, state.activeBalls)
        assertEquals(Benchmark.LIGHT.cap, state.maximumBalls)
        assertEquals(0.0, state.elapsed, 0.0)
    }

    @Test
    fun `AC-home-5 Start runs the sim, Pause freezes ball count and collisions, Resume continues the same run`() {
        val viewModel = HomeViewModel()
        viewModel.start()
        assertTrue(viewModel.uiState.value.running)
        assertTrue(viewModel.uiState.value.started)

        viewModel.tickUntil { it.wallCollisions > 0 || it.elapsed > 0.2 }
        val afterStart = viewModel.uiState.value
        assertTrue(afterStart.elapsed > 0.0)

        viewModel.pause()
        val paused = viewModel.uiState.value
        assertFalse(paused.running)
        assertTrue(paused.started)
        repeat(20) { viewModel.tick(0.05, HomeViewModel.DEFAULT_ARENA_WIDTH, HomeViewModel.DEFAULT_ARENA_HEIGHT) }
        val stillPaused = viewModel.uiState.value
        assertEquals(paused.activeBalls, stillPaused.activeBalls)
        assertEquals(paused.wallCollisions, stillPaused.wallCollisions)
        assertEquals(paused.elapsed, stillPaused.elapsed, 0.0)
        assertEquals(paused.balls, stillPaused.balls)

        viewModel.resume()
        assertTrue(viewModel.uiState.value.running)
        viewModel.tick(0.05, HomeViewModel.DEFAULT_ARENA_WIDTH, HomeViewModel.DEFAULT_ARENA_HEIGHT)
        val resumed = viewModel.uiState.value
        assertTrue(resumed.elapsed > paused.elapsed)
        assertEquals(paused.totalCreated, resumed.totalCreated.coerceAtLeast(paused.totalCreated))
        assertTrue(resumed.started)
    }

    @Test
    fun `AC-home-6 a wall hit below the cap increases active balls, total created, and wall collisions`() {
        val viewModel = HomeViewModel()
        val before = viewModel.uiState.value
        val after = viewModel.tickUntil { it.wallCollisions > before.wallCollisions }
        assertTrue(after.wallCollisions > before.wallCollisions)
        assertTrue(after.activeBalls > before.activeBalls)
        assertTrue(after.totalCreated > before.totalCreated)
        assertTrue(after.activeBalls < after.maximumBalls)
    }

    @Test
    fun `AC-home-7 at the cap, wall hits still count and active balls stay at the cap`() {
        val viewModel = HomeViewModel()
        viewModel.setMaximumBalls(HomeViewModel.PRESET_START)
        assertEquals(HomeViewModel.PRESET_START, viewModel.uiState.value.activeBalls)
        assertTrue(viewModel.uiState.value.capReached)

        val after = viewModel.tickUntil { it.wallCollisions > 0 }
        assertTrue(after.wallCollisions > 0)
        assertEquals(after.maximumBalls, after.activeBalls)
        assertEquals(HomeViewModel.PRESET_START, after.totalCreated)
    }

    @Test
    fun `AC-home-8 Reset restores the current preset and zeros the counters`() {
        val viewModel = HomeViewModel()
        viewModel.tickUntil { it.wallCollisions > 0 }
        viewModel.reportFrame(48.0, 32.0)
        assertTrue(viewModel.uiState.value.wallCollisions > 0)

        viewModel.reset()
        val state = viewModel.uiState.value
        assertEquals(Benchmark.LIGHT, state.benchmark)
        assertEquals(HomeViewModel.PRESET_START, state.activeBalls)
        assertEquals(HomeViewModel.PRESET_START, state.totalCreated)
        assertEquals(0, state.wallCollisions)
        assertEquals(0.0, state.elapsed, 0.0)
        assertEquals(0.0, state.minFps, 0.0)
        assertEquals(0.0, state.maxFps, 0.0)
        assertFalse(state.running)
        assertFalse(state.started)
    }

    @Test
    fun `AC-home-9 choosing another benchmark loads that preset`() {
        val viewModel = HomeViewModel()
        viewModel.setSpeed(240.0)
        viewModel.setRadius(16.0)
        viewModel.setMultiplier(4)
        viewModel.setSeed(9)
        viewModel.setTrails(false)
        viewModel.setGlow(false)
        viewModel.setBallCollisions(false)
        viewModel.setWallDuplication(false)
        viewModel.selectBenchmark(Benchmark.HEAVY)
        val state = viewModel.uiState.value
        assertEquals(Benchmark.HEAVY, state.benchmark)
        assertEquals(Benchmark.HEAVY.cap, state.maximumBalls)
        assertEquals(HomeViewModel.PRESET_START, state.initialBalls)
        assertEquals(HomeViewModel.PRESET_START, state.activeBalls)
        assertEquals(HomeViewModel.DEFAULT_SPEED, state.speed, 0.0)
        assertEquals(HomeViewModel.DEFAULT_RADIUS, state.radius, 0.0)
        assertEquals(HomeViewModel.DEFAULT_MULTIPLIER, state.multiplier)
        assertEquals(HomeViewModel.DEFAULT_SEED, state.seed)
        assertFalse(state.trails)
        assertFalse(state.glow)
        assertFalse(state.ballCollisions)
        assertFalse(state.wallDuplication)
        assertFalse(state.running)
        assertEquals(0, state.wallCollisions)
    }

    @Test
    fun `AC-home-10 after a running sample, the HUD shows FPS, min FPS, max FPS, and memory or unavailable`() {
        val viewModel = HomeViewModel()
        viewModel.start()
        viewModel.tick(0.016, HomeViewModel.DEFAULT_ARENA_WIDTH, HomeViewModel.DEFAULT_ARENA_HEIGHT)
        viewModel.reportFrame(60.0, 41.0)
        var state = viewModel.uiState.value
        assertEquals(60.0, state.fps, 0.0)
        assertEquals(60.0, state.minFps, 0.0)
        assertEquals(60.0, state.maxFps, 0.0)
        assertEquals(41.0, state.memoryMb, 0.0)

        viewModel.reportFrame(30.0, -1.0)
        state = viewModel.uiState.value
        assertEquals(30.0, state.fps, 0.0)
        assertEquals(30.0, state.minFps, 0.0)
        assertEquals(60.0, state.maxFps, 0.0)
        assertTrue(state.memoryMb < 0.0)

        viewModel.reportFrame(Double.NaN, 12.0)
        state = viewModel.uiState.value
        assertEquals(0.0, state.fps, 0.0)
        assertEquals(30.0, state.minFps, 0.0)
        assertEquals(60.0, state.maxFps, 0.0)
    }

    @Test
    fun `AC-home-11 changing maximum balls updates the cap and resets the run`() {
        val viewModel = HomeViewModel()
        viewModel.tickUntil { it.wallCollisions > 0 }
        viewModel.setMaximumBalls(250)
        val state = viewModel.uiState.value
        assertEquals(250, state.maximumBalls)
        assertEquals(HomeViewModel.PRESET_START, state.activeBalls)
        assertEquals(0, state.wallCollisions)
        assertEquals(0.0, state.elapsed, 0.0)
        assertFalse(state.running)
        assertFalse(state.started)
    }

    @Test
    fun `AC-home-12 turning wall duplication off stops new balls on wall hits`() {
        val viewModel = HomeViewModel()
        viewModel.setWallDuplication(false)
        val before = viewModel.uiState.value
        assertEquals(HomeViewModel.PRESET_START, before.activeBalls)
        val after = viewModel.tickUntil { it.wallCollisions > 0 }
        assertTrue(after.wallCollisions > 0)
        assertEquals(before.activeBalls, after.activeBalls)
        assertEquals(before.totalCreated, after.totalCreated)
    }

    @Test
    fun `AC-home-13 while Home is idle, elapsed time stays at zero and the start ball count does not change`() {
        val viewModel = HomeViewModel()
        val startCount = viewModel.uiState.value.activeBalls
        repeat(30) {
            viewModel.tick(0.05, HomeViewModel.DEFAULT_ARENA_WIDTH, HomeViewModel.DEFAULT_ARENA_HEIGHT)
        }
        viewModel.setArenaSize(400.0, 640.0)
        viewModel.tick(0.05, 400.0, 640.0)
        val state = viewModel.uiState.value
        assertFalse(state.running)
        assertFalse(state.started)
        assertEquals(0.0, state.elapsed, 0.0)
        assertEquals(startCount, state.activeBalls)
        assertEquals(0, state.wallCollisions)
    }

    @Test
    fun `AC-home-14 while the arena is running, the Home screen shell does not re-render on ball ticks`() {
        val viewModel = HomeViewModel()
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

        repeat(6) {
            viewModel.tick(0.016, viewModel.uiState.value.arenaWidth, viewModel.uiState.value.arenaHeight)
            compose.mainClock.advanceTimeByFrame()
        }
        compose.waitForIdle()

        assertTrue(viewModel.uiState.value.balls != ballsBefore)
        assertEquals(afterStart, HomeShellComposition.count)
    }
}
