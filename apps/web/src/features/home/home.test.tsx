// @vitest-environment happy-dom
import { act } from 'react'
import { describe, expect, test } from 'vitest'
import { AppIdentity } from '#/generated/app'
import { strings } from '#/generated/strings'
import { renderApp } from '#/testing/renderApp'
import { homePageRenderCount, resetHomePageRenderCount } from './HomeScreen'
import { Benchmark, HomeViewModel } from './homeViewModel'

function metric(root: ParentNode, id: string) {
  return root.querySelector(`[data-testid="${id}"]`)?.textContent ?? ''
}

async function waitFor(predicate: () => boolean, timeoutMs = 4000) {
  const started = Date.now()
  while (Date.now() - started < timeoutMs) {
    if (predicate()) return
    await new Promise((resolve) => setTimeout(resolve, 40))
  }
  throw new Error('timed out waiting for Home state')
}

function tickUntil(viewModel: HomeViewModel, predicate: () => boolean, limit = 400) {
  const { arenaWidth, arenaHeight } = viewModel.getState()
  for (let i = 0; i < limit; i++) {
    viewModel.tick(0.05, arenaWidth, arenaHeight)
    if (predicate()) return
  }
  throw new Error('timed out ticking the arena')
}

describe('Home', () => {
  test('AC-home-1: shows the app name as its title', async () => {
    const app = await renderApp('/')
    const title = app.element.querySelector('header a.text-title')
    expect(title?.textContent).toBe(AppIdentity.name)
    expect(app.element.querySelector('h1')?.textContent).toBe(strings.homeArenaTitle)
    app.unmount()
  })

  test('AC-home-2: Home shows the five presets, the HUD labels, Start, Pause, Resume, and Reset', async () => {
    const app = await renderApp('/')
    const text = app.element.textContent ?? ''
    expect(text).toContain(strings.homeBenchmarkLight)
    expect(text).toContain(strings.homeBenchmarkMedium)
    expect(text).toContain(strings.homeBenchmarkHeavy)
    expect(text).toContain(strings.homeBenchmarkExtreme)
    expect(text).toContain(strings.homeBenchmarkStress)
    expect(text).toContain(strings.homeMetricsActiveBalls)
    expect(text).toContain(strings.homeMetricsTotalCreated)
    expect(text).toContain(strings.homeMetricsWallCollisions)
    expect(text).toContain(strings.homeMetricsFps)
    expect(text).toContain(strings.homeMetricsMaxFps)
    expect(text).toContain(strings.homeMetricsMinFps)
    expect(text).toContain(strings.homeMetricsMemory)
    expect(text).toContain(strings.homeMetricsElapsed)
    expect(text).toContain(strings.homeMetricsBenchmark)
    expect(app.element.querySelector('[data-testid="home.start"]')?.textContent).toBe(strings.homeStart)
    expect(app.element.querySelector('[data-testid="home.pause"]')?.textContent).toBe(strings.homePause)
    expect(app.element.querySelector('[data-testid="home.resume"]')?.textContent).toBe(strings.homeResume)
    expect(app.element.querySelector('[data-testid="home.reset"]')?.textContent).toBe(strings.homeReset)
    expect(app.element.querySelector('[data-testid="home.arena"]')).not.toBeNull()
    expect(app.element.querySelector('[data-testid="home.controls"]')).not.toBeNull()
    expect(app.element.querySelector('[data-testid="home.hud"]')).not.toBeNull()
    app.unmount()
  })

  test('AC-home-4: Light is the default benchmark and starts idle with Light\'s start count', () => {
    const viewModel = new HomeViewModel()
    const state = viewModel.getState()
    expect(state.benchmark).toBe(Benchmark.Light)
    expect(state.running).toBe(false)
    expect(state.started).toBe(false)
    expect(state.cap).toBe(100)
    expect(state.initialBalls).toBe(2)
    expect(state.active).toBe(2)
    expect(state.balls).toHaveLength(2)
  })

  test('AC-home-5: Start runs the sim; Pause freezes ball count and collisions; Resume continues the same run', () => {
    const viewModel = new HomeViewModel()
    viewModel.start()
    expect(viewModel.getState().running).toBe(true)
    tickUntil(viewModel, () => viewModel.getState().wallCollisions > 0 || viewModel.getState().elapsed > 0.2)
    const beforePause = viewModel.getState()
    expect(beforePause.elapsed).toBeGreaterThan(0)
    viewModel.pause()
    const paused = viewModel.getState()
    expect(paused.running).toBe(false)
    expect(paused.started).toBe(true)
    const { arenaWidth, arenaHeight } = paused
    for (let i = 0; i < 20; i++) viewModel.tick(0.05, arenaWidth, arenaHeight)
    const frozen = viewModel.getState()
    expect(frozen.active).toBe(paused.active)
    expect(frozen.wallCollisions).toBe(paused.wallCollisions)
    expect(frozen.elapsed).toBe(paused.elapsed)
    expect(frozen.balls.map((ball) => ball.x)).toEqual(paused.balls.map((ball) => ball.x))
    viewModel.resume()
    expect(viewModel.getState().running).toBe(true)
    viewModel.tick(0.05, arenaWidth, arenaHeight)
    expect(viewModel.getState().elapsed).toBeGreaterThan(frozen.elapsed)
    expect(viewModel.getState().started).toBe(true)
  })

  test('AC-home-6: A wall hit below the cap increases active balls, total created, and wall collisions', () => {
    const viewModel = new HomeViewModel()
    viewModel.start()
    const start = viewModel.getState()
    tickUntil(viewModel, () => viewModel.getState().wallCollisions > 0)
    const after = viewModel.getState()
    expect(after.wallCollisions).toBeGreaterThan(start.wallCollisions)
    expect(after.active).toBeGreaterThan(start.active)
    expect(after.totalCreated).toBeGreaterThan(start.totalCreated)
  })

  test('AC-home-7: At the cap, wall hits still count and active balls stay at the cap', () => {
    const viewModel = new HomeViewModel()
    viewModel.setCap(2)
    viewModel.start()
    expect(viewModel.getState().active).toBe(2)
    expect(viewModel.getState().cap).toBe(2)
    tickUntil(viewModel, () => viewModel.getState().wallCollisions > 0)
    const after = viewModel.getState()
    expect(after.wallCollisions).toBeGreaterThan(0)
    expect(after.active).toBe(2)
    expect(after.totalCreated).toBe(2)
  })

  test('AC-home-8: Reset restores the current preset and zeros the counters', () => {
    const viewModel = new HomeViewModel()
    viewModel.start()
    tickUntil(viewModel, () => viewModel.getState().wallCollisions > 0)
    viewModel.reportFrame(55, 12)
    viewModel.reset()
    const state = viewModel.getState()
    expect(state.benchmark).toBe(Benchmark.Light)
    expect(state.running).toBe(false)
    expect(state.started).toBe(false)
    expect(state.active).toBe(2)
    expect(state.totalCreated).toBe(2)
    expect(state.wallCollisions).toBe(0)
    expect(state.elapsed).toBe(0)
    expect(state.minFps).toBe(0)
    expect(state.maxFps).toBe(0)
  })

  test('AC-home-9: Choosing another benchmark loads that preset', () => {
    const viewModel = new HomeViewModel()
    viewModel.setSpeed(90)
    viewModel.setRadius(12)
    viewModel.setMultiplier(3)
    viewModel.setSeed(7)
    viewModel.setTrails(false)
    viewModel.setGlow(false)
    viewModel.setBallCollisions(false)
    viewModel.setWallDuplication(false)
    viewModel.start()
    viewModel.chooseBenchmark(Benchmark.Heavy)
    const state = viewModel.getState()
    expect(state.benchmark).toBe(Benchmark.Heavy)
    expect(state.cap).toBe(1000)
    expect(state.initialBalls).toBe(2)
    expect(state.speed).toBe(180)
    expect(state.radius).toBe(22)
    expect(state.multiplier).toBe(8)
    expect(state.seed).toBe(1)
    expect(state.active).toBe(2)
    expect(state.running).toBe(false)
    expect(state.started).toBe(false)
    expect(state.wallCollisions).toBe(0)
    expect(state.trails).toBe(false)
    expect(state.glow).toBe(false)
    expect(state.ballCollisions).toBe(false)
    expect(state.wallDuplication).toBe(false)
  })

  test('AC-home-10: After a running sample, the HUD shows FPS, min FPS, max FPS, and memory (or unavailable)', () => {
    const viewModel = new HomeViewModel()
    viewModel.start()
    viewModel.reportFrame(48, 16)
    let state = viewModel.getState()
    expect(state.fps).toBe(48)
    expect(state.minFps).toBe(48)
    expect(state.maxFps).toBe(48)
    expect(state.memory).toBe(16)
    viewModel.reportFrame(60, -1)
    state = viewModel.getState()
    expect(state.fps).toBe(60)
    expect(state.minFps).toBe(48)
    expect(state.maxFps).toBe(60)
    expect(state.memory).toBe(-1)
    viewModel.reportFrame(Number.NaN, 20)
    state = viewModel.getState()
    expect(state.fps).toBe(0)
    expect(state.minFps).toBe(48)
    expect(state.maxFps).toBe(60)
  })

  test('AC-home-11: Changing maximum balls updates the cap and resets the run', () => {
    const viewModel = new HomeViewModel()
    viewModel.start()
    tickUntil(viewModel, () => viewModel.getState().elapsed > 0)
    viewModel.setCap(40)
    const state = viewModel.getState()
    expect(state.cap).toBe(40)
    expect(state.running).toBe(false)
    expect(state.started).toBe(false)
    expect(state.wallCollisions).toBe(0)
    expect(state.elapsed).toBe(0)
    expect(state.active).toBe(2)
  })

  test('AC-home-12: Turning wall duplication off stops new balls on wall hits', () => {
    const viewModel = new HomeViewModel()
    viewModel.setWallDuplication(false)
    viewModel.start()
    tickUntil(viewModel, () => viewModel.getState().wallCollisions > 0)
    const state = viewModel.getState()
    expect(state.wallCollisions).toBeGreaterThan(0)
    expect(state.active).toBe(2)
    expect(state.totalCreated).toBe(2)
  })

  test('AC-home-13: While Home is idle, elapsed time stays at zero and the start ball count does not change', async () => {
    const viewModel = new HomeViewModel()
    const startCount = viewModel.getState().active
    viewModel.tick(0.05, 320, 480)
    viewModel.tick(0.05, 400, 500)
    expect(viewModel.getState().elapsed).toBe(0)
    expect(viewModel.getState().active).toBe(startCount)

    const app = await renderApp('/')
    expect(metric(app.element, 'home.metrics.elapsed')).toBe('0.0')
    expect(metric(app.element, 'home.metrics.activeBalls')).toBe('2')
    await act(async () => {
      await new Promise((resolve) => setTimeout(resolve, 200))
    })
    expect(metric(app.element, 'home.metrics.elapsed')).toBe('0.0')
    expect(metric(app.element, 'home.metrics.activeBalls')).toBe('2')
    app.unmount()
  })

  test('AC-home-14: While the arena is running, the Home screen shell does not re-render on ball ticks', async () => {
    resetHomePageRenderCount()
    const app = await renderApp('/')
    ;(app.element.querySelector('[data-testid="home.start"]') as HTMLButtonElement | null)?.click()
    await waitFor(() => app.element.querySelector('[data-testid="home.pause"]')?.hasAttribute('disabled') === false)
    const afterStart = homePageRenderCount
    const collisionsBefore = Number(metric(app.element, 'home.metrics.wallCollisions'))
    await waitFor(() => Number(metric(app.element, 'home.metrics.wallCollisions')) > collisionsBefore)
    expect(Number(metric(app.element, 'home.metrics.wallCollisions'))).toBeGreaterThan(collisionsBefore)
    expect(homePageRenderCount).toBe(afterStart)
    ;(app.element.querySelector('[data-testid="home.pause"]') as HTMLButtonElement | null)?.click()
    app.unmount()
  }, 8000)
})
