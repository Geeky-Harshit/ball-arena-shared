// @vitest-environment happy-dom
import { act } from 'react'
import { describe, expect, test } from 'vitest'
import { AppIdentity } from '#/generated/app'
import {
  Benchmark,
  HomeStore,
  benchmarkCap,
  chooseBenchmark,
  homeLoad,
  homeReduce,
  pause,
  reportFrame,
  reset,
  resume,
  setCap,
  setGlow,
  setRadius,
  setSeed,
  setSpeed,
  setTrails,
  setBallCollisions,
  setMultiplier,
  setWallDuplication,
  start,
  tick,
  type HomeAction,
} from '#/generated/logic/logic'
import { strings } from '#/generated/strings'
import { renderApp } from '#/testing/renderApp'
import { homePageRenderCount, resetHomePageRenderCount } from './HomeScreen'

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

function dispatch(store: HomeStore, action: HomeAction) {
  store.dispatch(action)
}

function tickUntil(store: HomeStore, predicate: () => boolean, limit = 400) {
  for (let i = 0; i < limit; i++) {
    const { arena_width, arena_height } = store.state()
    dispatch(store, tick(0.05, arena_width, arena_height))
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
    const loaded = homeLoad()
    expect(loaded.benchmark).toBe(Benchmark.Light)
    expect(loaded.running).toBe(false)
    expect(loaded.started).toBe(false)
    expect(loaded.cap).toBe(benchmarkCap(Benchmark.Light))
    expect(loaded.initial_balls).toBe(2)
    expect(loaded.active_balls).toBe(2)
    expect(loaded.balls).toHaveLength(2)
    const store = new HomeStore()
    const state = store.state()
    expect(state.benchmark).toBe(loaded.benchmark)
    expect(state.running).toBe(false)
    expect(state.active_balls).toBe(loaded.active_balls)
    store.free()
    loaded.free()
    state.free()
  })

  test('AC-home-5: Start runs the sim; Pause freezes ball count and collisions; Resume continues the same run', () => {
    const store = new HomeStore()
    dispatch(store, start())
    expect(store.state().running).toBe(true)
    tickUntil(store, () => store.state().wall_collisions > 0 || store.state().elapsed > 0.2)
    const beforePause = store.state()
    expect(beforePause.elapsed).toBeGreaterThan(0)
    dispatch(store, pause())
    const paused = store.state()
    expect(paused.running).toBe(false)
    expect(paused.started).toBe(true)
    const { arena_width, arena_height } = paused
    for (let i = 0; i < 20; i++) dispatch(store, tick(0.05, arena_width, arena_height))
    const frozen = store.state()
    expect(frozen.active_balls).toBe(paused.active_balls)
    expect(frozen.wall_collisions).toBe(paused.wall_collisions)
    expect(frozen.elapsed).toBe(paused.elapsed)
    expect(frozen.balls.map((ball) => ball.x)).toEqual(paused.balls.map((ball) => ball.x))
    dispatch(store, resume())
    expect(store.state().running).toBe(true)
    dispatch(store, tick(0.05, arena_width, arena_height))
    expect(store.state().elapsed).toBeGreaterThan(frozen.elapsed)
    expect(store.state().started).toBe(true)
    store.free()
  })

  test('AC-home-6: A wall hit below the cap increases active balls, total created, and wall collisions', () => {
    const store = new HomeStore()
    dispatch(store, start())
    const started = store.state()
    tickUntil(store, () => store.state().wall_collisions > 0)
    const after = store.state()
    expect(after.wall_collisions).toBeGreaterThan(started.wall_collisions)
    expect(after.active_balls).toBeGreaterThan(started.active_balls)
    expect(after.total_created).toBeGreaterThan(started.total_created)
    store.free()
  })

  test('AC-home-7: At the cap, wall hits still count and active balls stay at the cap', () => {
    const store = new HomeStore()
    dispatch(store, setCap(2))
    dispatch(store, start())
    expect(store.state().active_balls).toBe(2)
    expect(store.state().cap).toBe(2)
    tickUntil(store, () => store.state().wall_collisions > 0)
    const after = store.state()
    expect(after.wall_collisions).toBeGreaterThan(0)
    expect(after.active_balls).toBe(2)
    expect(after.total_created).toBe(2)
    store.free()
  })

  test('AC-home-8: Reset restores the current preset and zeros the counters', () => {
    const store = new HomeStore()
    dispatch(store, start())
    tickUntil(store, () => store.state().wall_collisions > 0)
    dispatch(store, reportFrame(55, 12))
    dispatch(store, reset())
    const state = store.state()
    expect(state.benchmark).toBe(Benchmark.Light)
    expect(state.running).toBe(false)
    expect(state.started).toBe(false)
    expect(state.active_balls).toBe(2)
    expect(state.total_created).toBe(2)
    expect(state.wall_collisions).toBe(0)
    expect(state.elapsed).toBe(0)
    expect(state.min_fps).toBe(0)
    expect(state.max_fps).toBe(0)
    store.free()
  })

  test('AC-home-9: Choosing another benchmark loads that preset', () => {
    let state = homeLoad()
    state = homeReduce(state, setSpeed(90)).state
    state = homeReduce(state, setRadius(12)).state
    state = homeReduce(state, setMultiplier(3)).state
    state = homeReduce(state, setSeed(7n)).state
    state = homeReduce(state, setTrails(false)).state
    state = homeReduce(state, setGlow(false)).state
    state = homeReduce(state, setBallCollisions(false)).state
    state = homeReduce(state, setWallDuplication(false)).state
    state = homeReduce(state, start()).state
    state = homeReduce(state, chooseBenchmark(Benchmark.Heavy)).state
    expect(state.benchmark).toBe(Benchmark.Heavy)
    expect(state.cap).toBe(benchmarkCap(Benchmark.Heavy))
    expect(state.initial_balls).toBe(2)
    expect(state.speed).toBe(180)
    expect(state.radius).toBe(22)
    expect(state.multiplier).toBe(8)
    expect(state.seed).toBe(1n)
    expect(state.active_balls).toBe(2)
    expect(state.running).toBe(false)
    expect(state.started).toBe(false)
    expect(state.wall_collisions).toBe(0)
    expect(state.trails).toBe(false)
    expect(state.glow).toBe(false)
    expect(state.ball_collisions).toBe(false)
    expect(state.wall_duplication).toBe(false)
  })

  test('AC-home-10: After a running sample, the HUD shows FPS, min FPS, max FPS, and memory (or unavailable)', () => {
    const store = new HomeStore()
    dispatch(store, start())
    dispatch(store, reportFrame(48, 16))
    let state = store.state()
    expect(state.fps).toBe(48)
    expect(state.min_fps).toBe(48)
    expect(state.max_fps).toBe(48)
    expect(state.memory).toBe(16)
    dispatch(store, reportFrame(60, -1))
    state = store.state()
    expect(state.fps).toBe(60)
    expect(state.min_fps).toBe(48)
    expect(state.max_fps).toBe(60)
    expect(state.memory).toBe(-1)
    dispatch(store, reportFrame(Number.NaN, 20))
    state = store.state()
    expect(state.fps).toBe(0)
    expect(state.min_fps).toBe(48)
    expect(state.max_fps).toBe(60)
    store.free()
  })

  test('AC-home-11: Changing maximum balls updates the cap and resets the run', () => {
    const store = new HomeStore()
    dispatch(store, start())
    tickUntil(store, () => store.state().elapsed > 0)
    dispatch(store, setCap(40))
    const state = store.state()
    expect(state.cap).toBe(40)
    expect(state.running).toBe(false)
    expect(state.started).toBe(false)
    expect(state.wall_collisions).toBe(0)
    expect(state.elapsed).toBe(0)
    expect(state.active_balls).toBe(2)
    store.free()
  })

  test('AC-home-12: Turning wall duplication off stops new balls on wall hits', () => {
    const store = new HomeStore()
    dispatch(store, setWallDuplication(false))
    dispatch(store, start())
    tickUntil(store, () => store.state().wall_collisions > 0)
    const state = store.state()
    expect(state.wall_collisions).toBeGreaterThan(0)
    expect(state.active_balls).toBe(2)
    expect(state.total_created).toBe(2)
    store.free()
  })

  test('AC-home-13: While Home is idle, elapsed time stays at zero and the start ball count does not change', async () => {
    const store = new HomeStore()
    const startCount = store.state().active_balls
    dispatch(store, tick(0.05, 320, 480))
    dispatch(store, tick(0.05, 400, 500))
    expect(store.state().elapsed).toBe(0)
    expect(store.state().active_balls).toBe(startCount)
    store.free()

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
