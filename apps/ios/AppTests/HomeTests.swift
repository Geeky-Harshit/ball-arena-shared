import Observation
import SwiftUI
import Testing
import UIKit
@testable import App

@Suite("Home")
struct HomeTests {
    /// Lays out Home inside a navigation stack, as RootView does, so a broken view fails here.
    private func renderHome() {
        let host = UIHostingController(
            rootView: NavigationStack { HomeScreen(viewModel: HomeViewModel(repository: InMemoryHomeRepository())) }
                .environment(AppContainer.preview())
        )
        host.loadViewIfNeeded()
        host.view.frame = CGRect(x: 0, y: 0, width: 390, height: 844)
        host.view.layoutIfNeeded()
    }

    private func makeViewModel() -> HomeViewModel {
        let viewModel = HomeViewModel(repository: InMemoryHomeRepository())
        let loaded = homeLoad()
        viewModel.setArenaSize(width: loaded.arenaWidth, height: loaded.arenaHeight)
        return viewModel
    }

    /// Ticks until a wall collision lands or the step budget runs out.
    @discardableResult
    private func tickUntilWallHit(_ viewModel: HomeViewModel, limit: Int = 400) -> Bool {
        for _ in 0..<limit {
            viewModel.tick(dt: 0.05, width: 320, height: 480)
            if viewModel.wallCollisions > 0 { return true }
        }
        return false
    }

    @Test("AC-home-1: shows the app name as its title")
    func showsAppName() {
        #expect(AppIdentity.name == "Animator")
        #expect(!AppIdentity.name.isEmpty)
        renderHome()
    }

    @Test("AC-home-4: Light is the default benchmark and starts idle with Light's start count")
    func defaultsToIdleLight() {
        let loaded = homeLoad()
        let viewModel = makeViewModel()
        #expect(viewModel.benchmark == loaded.benchmark)
        #expect(viewModel.benchmark == .light)
        #expect(viewModel.running == loaded.running)
        #expect(viewModel.started == loaded.started)
        #expect(viewModel.cap == loaded.cap)
        #expect(viewModel.initialBalls == loaded.initialBalls)
        #expect(viewModel.activeBalls == loaded.activeBalls)
        #expect(viewModel.balls.count == loaded.balls.count)
        #expect(viewModel.elapsed == loaded.elapsed)
        #expect(viewModel.arenaWidth == loaded.arenaWidth)
        #expect(viewModel.arenaHeight == loaded.arenaHeight)
        #expect(HomeStore().state().benchmark == loaded.benchmark)
        #expect(benchmarkOptions().count == 5)
    }

    @Test("AC-home-5: Start runs the sim; Pause freezes ball count and collisions; Resume continues the same run")
    func startPauseResume() {
        let viewModel = makeViewModel()
        let started = homeReduce(state: homeLoad(), action: start())
        viewModel.start()
        #expect(viewModel.running == started.state.running)
        #expect(viewModel.started == started.state.started)
        #expect(tickUntilWallHit(viewModel))

        viewModel.tick(dt: 0.05, width: 320, height: 480)
        #expect(viewModel.elapsed > 0)

        viewModel.pause()
        #expect(viewModel.running == false)
        #expect(viewModel.started)
        let pausedCount = viewModel.activeBalls
        let pausedHits = viewModel.wallCollisions
        let pausedElapsed = viewModel.elapsed
        let pausedBalls = viewModel.balls
        viewModel.tick(dt: 0.05, width: 320, height: 480)
        viewModel.tick(dt: 0.05, width: 320, height: 480)
        #expect(viewModel.activeBalls == pausedCount)
        #expect(viewModel.wallCollisions == pausedHits)
        #expect(viewModel.elapsed == pausedElapsed)
        #expect(viewModel.balls == pausedBalls)

        viewModel.resume()
        #expect(viewModel.running)
        viewModel.tick(dt: 0.05, width: 320, height: 480)
        #expect(viewModel.elapsed > pausedElapsed)
        #expect(viewModel.started)
    }

    @Test("AC-home-6: A wall hit below the cap increases active balls, total created, and wall collisions")
    func wallHitDuplicatesBelowCap() {
        let viewModel = makeViewModel()
        viewModel.setBallCollisions(ballCollisions: false)
        viewModel.start()
        let startActive = viewModel.activeBalls
        let startCreated = viewModel.totalCreated
        #expect(tickUntilWallHit(viewModel))
        #expect(viewModel.wallCollisions >= 1)
        #expect(viewModel.activeBalls > startActive)
        #expect(viewModel.totalCreated > startCreated)
        #expect(viewModel.activeBalls < viewModel.cap)
    }

    @Test("AC-home-7: At the cap, wall hits still count and active balls stay at the cap")
    func capStopsSpawning() {
        let viewModel = makeViewModel()
        viewModel.setCap(cap: 4)
        viewModel.setBallCollisions(ballCollisions: false)
        viewModel.start()
        for _ in 0..<800 {
            viewModel.tick(dt: 0.05, width: 320, height: 480)
            if viewModel.activeBalls == viewModel.cap { break }
        }
        #expect(viewModel.activeBalls == 4)
        #expect(viewModel.capReached)
        let hitsAtCap = viewModel.wallCollisions
        for _ in 0..<80 {
            viewModel.tick(dt: 0.05, width: 320, height: 480)
        }
        #expect(viewModel.activeBalls == 4)
        #expect(viewModel.totalCreated == 4)
        #expect(viewModel.wallCollisions > hitsAtCap)
    }

    @Test("AC-home-8: Reset restores the current preset and zeros the counters")
    func resetRestoresPreset() {
        let viewModel = makeViewModel()
        viewModel.start()
        #expect(tickUntilWallHit(viewModel))
        viewModel.reportFrame(fps: 60, memoryMb: 32)
        #expect(viewModel.wallCollisions > 0)
        viewModel.reset()
        let loaded = homeLoad()
        #expect(viewModel.benchmark == loaded.benchmark)
        #expect(viewModel.running == loaded.running)
        #expect(viewModel.started == loaded.started)
        #expect(viewModel.activeBalls == loaded.activeBalls)
        #expect(viewModel.totalCreated == loaded.totalCreated)
        #expect(viewModel.wallCollisions == loaded.wallCollisions)
        #expect(viewModel.elapsed == loaded.elapsed)
        #expect(viewModel.minFps == loaded.minFps)
        #expect(viewModel.maxFps == loaded.maxFps)
        #expect(viewModel.cap == loaded.cap)
    }

    @Test("AC-home-9: Choosing another benchmark loads that preset")
    func choosingBenchmarkLoadsPreset() {
        let viewModel = makeViewModel()
        viewModel.start()
        viewModel.tick(dt: 0.05, width: 320, height: 480)
        let medium = homeReduce(state: homeLoad(), action: chooseBenchmark(benchmark: .medium))
        viewModel.chooseBenchmark(benchmark: .medium)
        #expect(viewModel.benchmark == medium.state.benchmark)
        #expect(viewModel.cap == medium.state.cap)
        #expect(viewModel.initialBalls == medium.state.initialBalls)
        #expect(viewModel.activeBalls == medium.state.activeBalls)
        #expect(viewModel.running == medium.state.running)
        #expect(viewModel.wallCollisions == medium.state.wallCollisions)
        #expect(viewModel.elapsed == medium.state.elapsed)

        let stress = homeReduce(state: medium.state, action: chooseBenchmark(benchmark: .stress))
        viewModel.chooseBenchmark(benchmark: .stress)
        #expect(viewModel.benchmark == stress.state.benchmark)
        #expect(viewModel.cap == stress.state.cap)
        #expect(viewModel.activeBalls == stress.state.activeBalls)
    }

    @Test("AC-home-10: After a running sample, the HUD shows FPS, min FPS, max FPS, and memory (or unavailable)")
    func runningSampleUpdatesHudMeters() {
        let viewModel = makeViewModel()
        viewModel.start()
        viewModel.tick(dt: 0.016, width: 320, height: 480)
        viewModel.reportFrame(fps: 58, memoryMb: 41.5)
        #expect(viewModel.fps == 58)
        #expect(viewModel.minFps == 58)
        #expect(viewModel.maxFps == 58)
        #expect(viewModel.memory == 41.5)

        viewModel.reportFrame(fps: 40, memoryMb: -1)
        #expect(viewModel.fps == 40)
        #expect(viewModel.minFps == 40)
        #expect(viewModel.maxFps == 58)
        #expect(viewModel.memory < 0)

        viewModel.reportFrame(fps: .nan, memoryMb: 12)
        #expect(viewModel.fps == 0)
        #expect(viewModel.minFps == 40)
        #expect(viewModel.maxFps == 58)
    }

    @Test("AC-home-11: Changing maximum balls updates the cap and resets the run")
    func changingCapResetsRun() {
        let viewModel = makeViewModel()
        viewModel.start()
        #expect(tickUntilWallHit(viewModel))
        #expect(viewModel.activeBalls > 2)
        let capped = homeReduce(state: homeLoad(), action: setCap(cap: 50))
        viewModel.setCap(cap: 50)
        #expect(viewModel.cap == capped.state.cap)
        #expect(viewModel.running == capped.state.running)
        #expect(viewModel.started == capped.state.started)
        #expect(viewModel.activeBalls == capped.state.activeBalls)
        #expect(viewModel.wallCollisions == capped.state.wallCollisions)
        #expect(viewModel.elapsed == capped.state.elapsed)
    }

    @Test("AC-home-12: Turning wall duplication off stops new balls on wall hits")
    func wallDuplicationOffStopsSpawns() {
        let viewModel = makeViewModel()
        viewModel.setBallCollisions(ballCollisions: false)
        viewModel.setWallDuplication(wallDuplication: false)
        viewModel.start()
        #expect(tickUntilWallHit(viewModel))
        let hits = viewModel.wallCollisions
        for _ in 0..<40 {
            viewModel.tick(dt: 0.05, width: 320, height: 480)
        }
        #expect(viewModel.wallCollisions >= hits)
        #expect(viewModel.activeBalls == 2)
        #expect(viewModel.totalCreated == 2)
    }

    @Test("AC-home-13: While Home is idle, elapsed time stays at zero and the start ball count does not change")
    func idleKeepsElapsedAtZero() {
        let viewModel = makeViewModel()
        #expect(viewModel.started == false)
        #expect(viewModel.elapsed == 0)
        let startCount = viewModel.activeBalls
        let startBalls = viewModel.balls
        viewModel.tick(dt: 0.05, width: 320, height: 480)
        viewModel.tick(dt: 0.05, width: 400, height: 600)
        viewModel.setArenaSize(width: 360, height: 520)
        #expect(viewModel.elapsed == 0)
        #expect(viewModel.activeBalls == startCount)
        #expect(viewModel.balls.count == startBalls.count)
        #expect(viewModel.wallCollisions == 0)
        #expect(viewModel.running == false)
    }

    @Test("AC-home-14: While the arena is running, the Home screen shell does not re-render on ball ticks")
    func shellDoesNotTrackBallTicks() {
        let viewModel = makeViewModel()
        viewModel.start()

        let shellChanged = ObservationFlag()
        withObservationTracking {
            // HomeScreen reads none of the tick-driven values. These are the shell-facing controls.
            _ = viewModel.running
            _ = viewModel.started
            _ = viewModel.benchmark
            _ = viewModel.initialBalls
            _ = viewModel.speed
            _ = viewModel.radius
            _ = viewModel.cap
            _ = viewModel.multiplier
            _ = viewModel.seed
            _ = viewModel.trails
            _ = viewModel.glow
            _ = viewModel.ballCollisions
            _ = viewModel.wallDuplication
        } onChange: {
            shellChanged.value = true
        }

        let arenaChanged = ObservationFlag()
        withObservationTracking {
            _ = viewModel.balls
        } onChange: {
            arenaChanged.value = true
        }

        let before = viewModel.balls
        viewModel.tick(dt: 0.05, width: 320, height: 480)
        #expect(viewModel.balls != before)
        #expect(shellChanged.value == false)
        #expect(arenaChanged.value)
        renderHome()
    }
}

/// Lets an observation callback flip a flag without capturing a mutable local.
nonisolated private final class ObservationFlag: @unchecked Sendable {
    var value = false
}
