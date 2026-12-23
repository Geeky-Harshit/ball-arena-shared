import { useEffect, useRef, type ChangeEvent, type ReactNode } from 'react'
import { AppCard } from '#/core/designsystem/AppCard'
import { Page } from '#/core/designsystem/Page'
import { Benchmark, benchmarkOptions, homeLoad, type HomeState } from '#/generated/logic/logic'
import { strings } from '#/generated/strings'
import { HomeViewModelProvider, useHomeActions, useHomeState } from './homeViewModel'

/** Counts Home page-shell renders so AC-home-14 can assert the shell stays still on ticks. */
export let homePageRenderCount = 0

export function resetHomePageRenderCount() {
  homePageRenderCount = 0
}

const BALL_PALETTE_SIZE = 8
const defaultArena = homeLoad()

const buttonClass =
  'inline-flex min-h-touch-target items-center justify-center rounded-md bg-primary px-md text-label text-on-primary disabled:opacity-50'
const secondaryButtonClass =
  'inline-flex min-h-touch-target items-center justify-center rounded-md bg-surface-variant px-md text-label text-on-surface disabled:opacity-50'
const fieldClass = 'mt-xs min-h-touch-target w-full rounded-md border border-outline bg-background px-md text-body'
const ballFillClass = [
  'bg-ball1',
  'bg-ball2',
  'bg-ball3',
  'bg-ball4',
  'bg-ball5',
  'bg-ball6',
  'bg-ball7',
  'bg-ball8',
] as const

function benchmarkLabel(benchmark: Benchmark) {
  switch (benchmark) {
    case Benchmark.Light:
      return strings.homeBenchmarkLight
    case Benchmark.Medium:
      return strings.homeBenchmarkMedium
    case Benchmark.Heavy:
      return strings.homeBenchmarkHeavy
    case Benchmark.Extreme:
      return strings.homeBenchmarkExtreme
    case Benchmark.Stress:
      return strings.homeBenchmarkStress
    default:
      return strings.homeBenchmarkLight
  }
}

function readMemoryMb(): number {
  if (typeof performance === 'undefined') return -1
  const memory = (performance as Performance & { memory?: { usedJSHeapSize: number } }).memory
  if (!memory || !Number.isFinite(memory.usedJSHeapSize)) return -1
  return memory.usedJSHeapSize / (1024 * 1024)
}

function tokenColor(name: string): string {
  if (typeof document === 'undefined') return ''
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim()
}

function ballColor(index: number): string {
  if (typeof document === 'undefined') return ''
  const swatch = document.querySelector(`[data-ball-swatch="${index}"]`)
  if (!swatch) return ''
  return getComputedStyle(swatch).backgroundColor
}

function drawArena(canvas: HTMLCanvasElement, state: HomeState) {
  const context = canvas.getContext('2d')
  if (!context) return
  const width = canvas.clientWidth || state.arena_width
  const height = canvas.clientHeight || state.arena_height
  const ratio = typeof window === 'undefined' ? 1 : window.devicePixelRatio || 1
  const pixelWidth = Math.max(1, Math.round(width * ratio))
  const pixelHeight = Math.max(1, Math.round(height * ratio))
  if (canvas.width !== pixelWidth || canvas.height !== pixelHeight) {
    canvas.width = pixelWidth
    canvas.height = pixelHeight
  }
  context.setTransform(ratio, 0, 0, ratio, 0, 0)
  const background = tokenColor('--color-on-background')
  if (state.trails) {
    context.globalAlpha = 0.28
    context.fillStyle = background
    context.fillRect(0, 0, width, height)
    context.globalAlpha = 1
  } else {
    context.fillStyle = background
    context.fillRect(0, 0, width, height)
  }
  for (const ball of state.balls) {
    const color = ballColor(ball.color_index % BALL_PALETTE_SIZE)
    const radius = ball.radius
    if (state.glow) {
      context.globalAlpha = 0.28
      context.fillStyle = color
      context.beginPath()
      context.arc(ball.x, ball.y, radius * 1.6, 0, Math.PI * 2)
      context.fill()
      context.globalAlpha = 1
    }
    context.fillStyle = color
    context.beginPath()
    context.arc(ball.x, ball.y, radius, 0, Math.PI * 2)
    context.fill()
  }
}

function idleDrawKey(state: HomeState) {
  if (state.running) return 'running'
  const balls = state.balls.map((ball) => `${ball.id}:${ball.x}:${ball.y}:${ball.radius}:${ball.color_index}`).join('|')
  return `${state.started}:${state.trails}:${state.glow}:${state.radius}:${state.arena_width}:${state.arena_height}:${balls}`
}

function HomeArena() {
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const snapshotRef = useRef(defaultArena)
  const running = useHomeState((state) => {
    snapshotRef.current = state
    return state.running
  })
  const idleKey = useHomeState(idleDrawKey)
  const { setArenaSize, tick, reportFrame } = useHomeActions()

  useEffect(() => {
    const canvas = canvasRef.current
    if (!canvas) return

    const reportSize = () => {
      void setArenaSize(canvas.clientWidth, canvas.clientHeight)
      drawArena(canvas, snapshotRef.current)
    }
    reportSize()

    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(reportSize)
    observer?.observe(canvas)

    return () => {
      observer?.disconnect()
    }
  }, [setArenaSize, idleKey])

  useEffect(() => {
    const canvas = canvasRef.current
    if (!canvas || running) return
    drawArena(canvas, snapshotRef.current)
  }, [idleKey, running])

  useEffect(() => {
    const canvas = canvasRef.current
    if (!canvas || !running) return
    if (typeof requestAnimationFrame === 'undefined') return

    let frame = 0
    let last = 0
    let lastReport = 0
    let cancelled = false
    const loop = (now: number) => {
      if (cancelled) return
      const dt = last === 0 ? 0 : (now - last) / 1000
      last = now
      const width = canvas.clientWidth || snapshotRef.current.arena_width
      const height = canvas.clientHeight || snapshotRef.current.arena_height
      void tick(dt, width, height)
      drawArena(canvas, snapshotRef.current)
      if (now - lastReport >= 250) {
        const fps = dt > 0 ? 1 / dt : 0
        void reportFrame(fps, readMemoryMb())
        lastReport = now
      }
      frame = requestAnimationFrame(loop)
    }
    frame = requestAnimationFrame(loop)
    return () => {
      cancelled = true
      cancelAnimationFrame(frame)
    }
  }, [running, tick, reportFrame])

  return (
    <div className="relative aspect-video w-full overflow-hidden rounded-lg bg-on-background">
      <div aria-hidden="true" className="hidden">
        {ballFillClass.map((className, index) => (
          <span key={className} data-ball-swatch={index} className={className} />
        ))}
      </div>
      <canvas
        ref={canvasRef}
        data-testid="home.arena"
        aria-label={strings.homeArena}
        width={defaultArena.arena_width}
        height={defaultArena.arena_height}
        className="absolute inset-0 size-full"
      />
    </div>
  )
}

function HomeRunControls() {
  const running = useHomeState((state) => state.running)
  const started = useHomeState((state) => state.started)
  const { start, pause, resume, reset } = useHomeActions()
  return (
    <div className="flex flex-wrap gap-md">
      <button type="button" data-testid="home.start" className={buttonClass} disabled={started} onClick={() => void start()}>
        {strings.homeStart}
      </button>
      <button type="button" data-testid="home.pause" className={secondaryButtonClass} disabled={!running} onClick={() => void pause()}>
        {strings.homePause}
      </button>
      <button
        type="button"
        data-testid="home.resume"
        className={secondaryButtonClass}
        disabled={!started || running}
        onClick={() => void resume()}
      >
        {strings.homeResume}
      </button>
      <button type="button" data-testid="home.reset" className={secondaryButtonClass} onClick={() => void reset()}>
        {strings.homeReset}
      </button>
    </div>
  )
}

function NumberField({
  testId,
  label,
  value,
  min,
  max,
  onChange,
}: {
  testId: string
  label: string
  value: number
  min: number
  max?: number
  onChange: (value: number) => void
}) {
  return (
    <label className="block text-label text-on-surface-variant">
      {label}
      <input
        data-testid={testId}
        type="number"
        inputMode="decimal"
        min={min}
        max={max}
        value={value}
        onChange={(event: ChangeEvent<HTMLInputElement>) => onChange(event.currentTarget.valueAsNumber)}
        className={fieldClass}
      />
    </label>
  )
}

function ToggleField({
  testId,
  label,
  checked,
  onChange,
}: {
  testId: string
  label: string
  checked: boolean
  onChange: (value: boolean) => void
}) {
  return (
    <label className="flex min-h-touch-target cursor-pointer items-center gap-md">
      <input
        data-testid={testId}
        type="checkbox"
        checked={checked}
        onChange={(event: ChangeEvent<HTMLInputElement>) => onChange(event.currentTarget.checked)}
        className="size-4 accent-primary"
      />
      <span className="text-body text-on-surface">{label}</span>
    </label>
  )
}

function HomeControls() {
  const initialBalls = useHomeState((state) => state.initial_balls)
  const speed = useHomeState((state) => state.speed)
  const radius = useHomeState((state) => state.radius)
  const cap = useHomeState((state) => state.cap)
  const multiplier = useHomeState((state) => state.multiplier)
  const seed = useHomeState((state) => state.seed)
  const trails = useHomeState((state) => state.trails)
  const glow = useHomeState((state) => state.glow)
  const ballCollisions = useHomeState((state) => state.ball_collisions)
  const wallDuplication = useHomeState((state) => state.wall_duplication)
  const { setInitialBalls, setSpeed, setRadius, setCap, setMultiplier, setSeed, setTrails, setGlow, setBallCollisions, setWallDuplication } =
    useHomeActions()

  return (
    <AppCard>
      <fieldset data-testid="home.controls" className="flex flex-col gap-md">
        <legend className="text-label text-on-surface-variant">{strings.homeControlsTitle}</legend>
        <NumberField
          testId="home.initialBalls"
          label={strings.homeInitialBalls}
          value={initialBalls}
          min={1}
          max={500}
          onChange={(value) => void setInitialBalls(value)}
        />
        <NumberField
          testId="home.ballSpeed"
          label={strings.homeBallSpeed}
          value={speed}
          min={20}
          max={600}
          onChange={(value) => void setSpeed(value)}
        />
        <NumberField
          testId="home.ballRadius"
          label={strings.homeBallRadius}
          value={radius}
          min={4}
          max={48}
          onChange={(value) => void setRadius(value)}
        />
        <NumberField
          testId="home.maximumBalls"
          label={strings.homeMaximumBalls}
          value={cap}
          min={1}
          max={10000}
          onChange={(value) => void setCap(value)}
        />
        <NumberField
          testId="home.duplicationMultiplier"
          label={strings.homeDuplicationMultiplier}
          value={multiplier}
          min={1}
          max={16}
          onChange={(value) => void setMultiplier(value)}
        />
        <NumberField
          testId="home.randomSeed"
          label={strings.homeRandomSeed}
          value={Number(seed)}
          min={0}
          onChange={(value) => {
            if (!Number.isFinite(value)) return
            void setSeed(BigInt(Math.trunc(value)))
          }}
        />
        <ToggleField testId="home.ballTrails" label={strings.homeBallTrails} checked={trails} onChange={(value) => void setTrails(value)} />
        <ToggleField testId="home.ballGlow" label={strings.homeBallGlow} checked={glow} onChange={(value) => void setGlow(value)} />
        <ToggleField
          testId="home.ballCollisions"
          label={strings.homeBallCollisions}
          checked={ballCollisions}
          onChange={(value) => void setBallCollisions(value)}
        />
        <ToggleField
          testId="home.wallDuplication"
          label={strings.homeWallDuplication}
          checked={wallDuplication}
          onChange={(value) => void setWallDuplication(value)}
        />
      </fieldset>
    </AppCard>
  )
}

function HomePresets() {
  const benchmark = useHomeState((state) => state.benchmark)
  const { chooseBenchmark } = useHomeActions()
  return (
    <AppCard>
      <div data-testid="home.benchmark" className="flex flex-col gap-md">
        <h2 className="text-label text-on-surface-variant">{strings.homePresetsTitle}</h2>
        <div className="flex flex-wrap gap-sm">
          {benchmarkOptions().map((choice) => {
            const selected = choice === benchmark
            return (
              <button
                key={choice}
                type="button"
                className={selected ? buttonClass : secondaryButtonClass}
                aria-pressed={selected}
                onClick={() => void chooseBenchmark(choice)}
              >
                {benchmarkLabel(choice)}
              </button>
            )
          })}
        </div>
      </div>
    </AppCard>
  )
}

function HudMetric({ testId, label, children }: { testId: string; label: string; children: ReactNode }) {
  return (
    <div className="flex min-w-0 flex-col gap-xs">
      <span className="text-caption text-on-surface-variant">{label}</span>
      <span data-testid={testId} className="text-body">
        {children}
      </span>
    </div>
  )
}

function ActiveBallsMetric() {
  const active = useHomeState((state) => state.active_balls)
  return (
    <HudMetric testId="home.metrics.activeBalls" label={strings.homeMetricsActiveBalls}>
      {active}
    </HudMetric>
  )
}

function TotalCreatedMetric() {
  const totalCreated = useHomeState((state) => state.total_created)
  return (
    <HudMetric testId="home.metrics.totalCreated" label={strings.homeMetricsTotalCreated}>
      {totalCreated}
    </HudMetric>
  )
}

function WallCollisionsMetric() {
  const wallCollisions = useHomeState((state) => state.wall_collisions)
  return (
    <HudMetric testId="home.metrics.wallCollisions" label={strings.homeMetricsWallCollisions}>
      {wallCollisions}
    </HudMetric>
  )
}

function FpsMetric() {
  const fps = useHomeState((state) => state.fps)
  return (
    <HudMetric testId="home.metrics.fps" label={strings.homeMetricsFps}>
      {Math.round(fps)}
    </HudMetric>
  )
}

function MaxFpsMetric() {
  const maxFps = useHomeState((state) => state.max_fps)
  return (
    <HudMetric testId="home.metrics.maxFps" label={strings.homeMetricsMaxFps}>
      {Math.round(maxFps)}
    </HudMetric>
  )
}

function MinFpsMetric() {
  const minFps = useHomeState((state) => state.min_fps)
  return (
    <HudMetric testId="home.metrics.minFps" label={strings.homeMetricsMinFps}>
      {Math.round(minFps)}
    </HudMetric>
  )
}

function MemoryMetric() {
  const memory = useHomeState((state) => state.memory)
  return (
    <HudMetric testId="home.metrics.memory" label={strings.homeMetricsMemory}>
      {memory < 0 ? strings.homeMetricsUnavailable : Math.round(memory)}
    </HudMetric>
  )
}

function ElapsedMetric() {
  const elapsed = useHomeState((state) => state.elapsed)
  return (
    <HudMetric testId="home.metrics.elapsed" label={strings.homeMetricsElapsed}>
      {elapsed.toFixed(1)}
    </HudMetric>
  )
}

function BenchmarkMetric() {
  const benchmark = useHomeState((state) => state.benchmark)
  return (
    <HudMetric testId="home.metrics.benchmark" label={strings.homeMetricsBenchmark}>
      {benchmarkLabel(benchmark)}
    </HudMetric>
  )
}

function CapReached() {
  const atCap = useHomeState((state) => state.cap_reached)
  if (!atCap) return null
  return (
    <p data-testid="home.capReached" className="mt-md text-label text-on-surface">
      {strings.homeCapReached}
    </p>
  )
}

function HomeHud() {
  return (
    <AppCard>
      <div data-testid="home.hud" className="flex flex-wrap gap-lg">
        <ActiveBallsMetric />
        <TotalCreatedMetric />
        <WallCollisionsMetric />
        <FpsMetric />
        <MaxFpsMetric />
        <MinFpsMetric />
        <MemoryMetric />
        <ElapsedMetric />
        <BenchmarkMetric />
      </div>
      <CapReached />
    </AppCard>
  )
}

function HomePage() {
  homePageRenderCount += 1
  return (
    <Page width="full">
      <h1 className="text-display">{strings.homeArenaTitle}</h1>
      <HomeRunControls />
      <div className="flex flex-col gap-xl md:flex-row">
        <div className="min-w-0 flex-1">
          <HomeArena />
        </div>
        <div className="w-full md:w-xl">
          <HomeControls />
        </div>
      </div>
      <HomePresets />
      <HomeHud />
    </Page>
  )
}

export function HomeScreen() {
  return (
    <HomeViewModelProvider>
      <HomePage />
    </HomeViewModelProvider>
  )
}
