import { useEffect, useRef, type ChangeEvent, type ReactNode } from 'react'
import { AppCard } from '#/core/designsystem/AppCard'
import { Page } from '#/core/designsystem/Page'
import { strings } from '#/generated/strings'
import {
  BALL_PALETTE_SIZE,
  Benchmark,
  BENCHMARKS,
  DEFAULT_ARENA_HEIGHT,
  DEFAULT_ARENA_WIDTH,
  useHomeSelector,
  useHomeViewModel,
  type HomeViewModel,
} from './homeViewModel'

/** Counts HomeScreen renders so AC-home-14 can assert the shell stays still on ticks. */
export let homePageRenderCount = 0

export function resetHomePageRenderCount() {
  homePageRenderCount = 0
}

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

function drawArena(canvas: HTMLCanvasElement, viewModel: HomeViewModel) {
  const context = canvas.getContext('2d')
  if (!context) return
  const state = viewModel.getState()
  const width = canvas.clientWidth || state.arenaWidth
  const height = canvas.clientHeight || state.arenaHeight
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
  const radius = state.radius
  for (const ball of state.balls) {
    const color = ballColor(ball.colorIndex % BALL_PALETTE_SIZE)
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

function HomeArena({ viewModel }: { viewModel: HomeViewModel }) {
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const running = useHomeSelector(viewModel, (state) => state.running)
  const trails = useHomeSelector(viewModel, (state) => state.trails)
  const glow = useHomeSelector(viewModel, (state) => state.glow)
  const radius = useHomeSelector(viewModel, (state) => state.radius)

  useEffect(() => {
    const canvas = canvasRef.current
    if (!canvas) return

    const reportSize = () => {
      viewModel.setArenaSize(canvas.clientWidth, canvas.clientHeight)
      drawArena(canvas, viewModel)
    }
    reportSize()

    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(reportSize)
    observer?.observe(canvas)

    const unsubscribe = viewModel.subscribe(() => {
      if (!viewModel.getState().running) drawArena(canvas, viewModel)
    })

    return () => {
      observer?.disconnect()
      unsubscribe()
    }
  }, [viewModel, trails, glow, radius])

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
      const width = canvas.clientWidth || viewModel.getState().arenaWidth
      const height = canvas.clientHeight || viewModel.getState().arenaHeight
      viewModel.tick(dt, width, height)
      drawArena(canvas, viewModel)
      if (now - lastReport >= 250) {
        const fps = dt > 0 ? 1 / dt : 0
        viewModel.reportFrame(fps, readMemoryMb())
        lastReport = now
      }
      frame = requestAnimationFrame(loop)
    }
    frame = requestAnimationFrame(loop)
    return () => {
      cancelled = true
      cancelAnimationFrame(frame)
    }
  }, [running, viewModel])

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
        width={DEFAULT_ARENA_WIDTH}
        height={DEFAULT_ARENA_HEIGHT}
        className="absolute inset-0 size-full"
      />
    </div>
  )
}

function HomeRunControls({ viewModel }: { viewModel: HomeViewModel }) {
  const running = useHomeSelector(viewModel, (state) => state.running)
  const started = useHomeSelector(viewModel, (state) => state.started)
  return (
    <div className="flex flex-wrap gap-md">
      <button type="button" data-testid="home.start" className={buttonClass} disabled={started} onClick={() => viewModel.start()}>
        {strings.homeStart}
      </button>
      <button type="button" data-testid="home.pause" className={secondaryButtonClass} disabled={!running} onClick={() => viewModel.pause()}>
        {strings.homePause}
      </button>
      <button
        type="button"
        data-testid="home.resume"
        className={secondaryButtonClass}
        disabled={!started || running}
        onClick={() => viewModel.resume()}
      >
        {strings.homeResume}
      </button>
      <button type="button" data-testid="home.reset" className={secondaryButtonClass} onClick={() => viewModel.reset()}>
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

function HomeControls({ viewModel }: { viewModel: HomeViewModel }) {
  const initialBalls = useHomeSelector(viewModel, (state) => state.initialBalls)
  const speed = useHomeSelector(viewModel, (state) => state.speed)
  const radius = useHomeSelector(viewModel, (state) => state.radius)
  const cap = useHomeSelector(viewModel, (state) => state.cap)
  const multiplier = useHomeSelector(viewModel, (state) => state.multiplier)
  const seed = useHomeSelector(viewModel, (state) => state.seed)
  const trails = useHomeSelector(viewModel, (state) => state.trails)
  const glow = useHomeSelector(viewModel, (state) => state.glow)
  const ballCollisions = useHomeSelector(viewModel, (state) => state.ballCollisions)
  const wallDuplication = useHomeSelector(viewModel, (state) => state.wallDuplication)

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
          onChange={(value) => viewModel.setInitialBalls(value)}
        />
        <NumberField
          testId="home.ballSpeed"
          label={strings.homeBallSpeed}
          value={speed}
          min={20}
          max={600}
          onChange={(value) => viewModel.setSpeed(value)}
        />
        <NumberField
          testId="home.ballRadius"
          label={strings.homeBallRadius}
          value={radius}
          min={4}
          max={48}
          onChange={(value) => viewModel.setRadius(value)}
        />
        <NumberField
          testId="home.maximumBalls"
          label={strings.homeMaximumBalls}
          value={cap}
          min={1}
          max={10000}
          onChange={(value) => viewModel.setCap(value)}
        />
        <NumberField
          testId="home.duplicationMultiplier"
          label={strings.homeDuplicationMultiplier}
          value={multiplier}
          min={1}
          max={16}
          onChange={(value) => viewModel.setMultiplier(value)}
        />
        <NumberField testId="home.randomSeed" label={strings.homeRandomSeed} value={seed} min={0} onChange={(value) => viewModel.setSeed(value)} />
        <ToggleField testId="home.ballTrails" label={strings.homeBallTrails} checked={trails} onChange={(value) => viewModel.setTrails(value)} />
        <ToggleField testId="home.ballGlow" label={strings.homeBallGlow} checked={glow} onChange={(value) => viewModel.setGlow(value)} />
        <ToggleField
          testId="home.ballCollisions"
          label={strings.homeBallCollisions}
          checked={ballCollisions}
          onChange={(value) => viewModel.setBallCollisions(value)}
        />
        <ToggleField
          testId="home.wallDuplication"
          label={strings.homeWallDuplication}
          checked={wallDuplication}
          onChange={(value) => viewModel.setWallDuplication(value)}
        />
      </fieldset>
    </AppCard>
  )
}

function HomePresets({ viewModel }: { viewModel: HomeViewModel }) {
  const benchmark = useHomeSelector(viewModel, (state) => state.benchmark)
  return (
    <AppCard>
      <div data-testid="home.benchmark" className="flex flex-col gap-md">
        <h2 className="text-label text-on-surface-variant">{strings.homePresetsTitle}</h2>
        <div className="flex flex-wrap gap-sm">
          {BENCHMARKS.map((choice) => {
            const selected = choice === benchmark
            return (
              <button
                key={choice}
                type="button"
                className={selected ? buttonClass : secondaryButtonClass}
                aria-pressed={selected}
                onClick={() => viewModel.chooseBenchmark(choice)}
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

function ActiveBallsMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const active = useHomeSelector(viewModel, (state) => state.active)
  return (
    <HudMetric testId="home.metrics.activeBalls" label={strings.homeMetricsActiveBalls}>
      {active}
    </HudMetric>
  )
}

function TotalCreatedMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const totalCreated = useHomeSelector(viewModel, (state) => state.totalCreated)
  return (
    <HudMetric testId="home.metrics.totalCreated" label={strings.homeMetricsTotalCreated}>
      {totalCreated}
    </HudMetric>
  )
}

function WallCollisionsMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const wallCollisions = useHomeSelector(viewModel, (state) => state.wallCollisions)
  return (
    <HudMetric testId="home.metrics.wallCollisions" label={strings.homeMetricsWallCollisions}>
      {wallCollisions}
    </HudMetric>
  )
}

function FpsMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const fps = useHomeSelector(viewModel, (state) => state.fps)
  return (
    <HudMetric testId="home.metrics.fps" label={strings.homeMetricsFps}>
      {Math.round(fps)}
    </HudMetric>
  )
}

function MaxFpsMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const maxFps = useHomeSelector(viewModel, (state) => state.maxFps)
  return (
    <HudMetric testId="home.metrics.maxFps" label={strings.homeMetricsMaxFps}>
      {Math.round(maxFps)}
    </HudMetric>
  )
}

function MinFpsMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const minFps = useHomeSelector(viewModel, (state) => state.minFps)
  return (
    <HudMetric testId="home.metrics.minFps" label={strings.homeMetricsMinFps}>
      {Math.round(minFps)}
    </HudMetric>
  )
}

function MemoryMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const memory = useHomeSelector(viewModel, (state) => state.memory)
  return (
    <HudMetric testId="home.metrics.memory" label={strings.homeMetricsMemory}>
      {memory < 0 ? strings.homeMetricsUnavailable : Math.round(memory)}
    </HudMetric>
  )
}

function ElapsedMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const elapsed = useHomeSelector(viewModel, (state) => state.elapsed)
  return (
    <HudMetric testId="home.metrics.elapsed" label={strings.homeMetricsElapsed}>
      {elapsed.toFixed(1)}
    </HudMetric>
  )
}

function BenchmarkMetric({ viewModel }: { viewModel: HomeViewModel }) {
  const benchmark = useHomeSelector(viewModel, (state) => state.benchmark)
  return (
    <HudMetric testId="home.metrics.benchmark" label={strings.homeMetricsBenchmark}>
      {benchmarkLabel(benchmark)}
    </HudMetric>
  )
}

function CapReached({ viewModel }: { viewModel: HomeViewModel }) {
  const atCap = useHomeSelector(viewModel, (state) => state.active === state.cap)
  if (!atCap) return null
  return (
    <p data-testid="home.capReached" className="mt-md text-label text-on-surface">
      {strings.homeCapReached}
    </p>
  )
}

function HomeHud({ viewModel }: { viewModel: HomeViewModel }) {
  return (
    <AppCard>
      <div data-testid="home.hud" className="flex flex-wrap gap-lg">
        <ActiveBallsMetric viewModel={viewModel} />
        <TotalCreatedMetric viewModel={viewModel} />
        <WallCollisionsMetric viewModel={viewModel} />
        <FpsMetric viewModel={viewModel} />
        <MaxFpsMetric viewModel={viewModel} />
        <MinFpsMetric viewModel={viewModel} />
        <MemoryMetric viewModel={viewModel} />
        <ElapsedMetric viewModel={viewModel} />
        <BenchmarkMetric viewModel={viewModel} />
      </div>
      <CapReached viewModel={viewModel} />
    </AppCard>
  )
}

export function HomeScreen() {
  homePageRenderCount += 1
  const viewModel = useHomeViewModel()

  return (
    <Page width="full">
      <h1 className="text-display">{strings.homeArenaTitle}</h1>
      <HomeRunControls viewModel={viewModel} />
      <div className="flex flex-col gap-xl md:flex-row">
        <div className="min-w-0 flex-1">
          <HomeArena viewModel={viewModel} />
        </div>
        <div className="w-full md:w-xl">
          <HomeControls viewModel={viewModel} />
        </div>
      </div>
      <HomePresets viewModel={viewModel} />
      <HomeHud viewModel={viewModel} />
    </Page>
  )
}
