import { useRef, useSyncExternalStore } from "react";

/** Arena palette has eight colors; a ball's colorIndex selects one of them. */
export const BALL_PALETTE_SIZE = 8;

export const DEFAULT_ARENA_WIDTH = 320;
export const DEFAULT_ARENA_HEIGHT = 480;

const LCG_MULTIPLIER = 6364136223846793005n;
const UINT64_MASK = 0xffffffffffffffffn;
const UNIT_DIVISOR = 4294967295;
const TWO_PI = Math.PI * 2;

export const Benchmark = {
  Light: "light",
  Medium: "medium",
  Heavy: "heavy",
  Extreme: "extreme",
  Stress: "stress",
} as const;

export type Benchmark = (typeof Benchmark)[keyof typeof Benchmark];

export const BENCHMARKS: Benchmark[] = [
  Benchmark.Light,
  Benchmark.Medium,
  Benchmark.Heavy,
  Benchmark.Extreme,
  Benchmark.Stress,
];

const PRESET_CAP: Record<Benchmark, number> = {
  light: 100,
  medium: 500,
  heavy: 1000,
  extreme: 5000,
  stress: 10000,
};

const PRESET_DEFAULTS = {
  initialBalls: 2,
  speed: 100,
  radius: 2,
  multiplier: 1,
  seed: 1,
} as const;

export type Ball = {
  id: number;
  x: number;
  y: number;
  vx: number;
  vy: number;
  colorIndex: number;
};

export type HomeState = {
  running: boolean;
  started: boolean;
  balls: Ball[];
  active: number;
  totalCreated: number;
  wallCollisions: number;
  fps: number;
  minFps: number;
  maxFps: number;
  memory: number;
  elapsed: number;
  benchmark: Benchmark;
  initialBalls: number;
  speed: number;
  radius: number;
  cap: number;
  multiplier: number;
  seed: number;
  trails: boolean;
  glow: boolean;
  ballCollisions: boolean;
  wallDuplication: boolean;
  arenaWidth: number;
  arenaHeight: number;
};

function wrap64(value: bigint): bigint {
  return BigInt.asIntN(64, value & UINT64_MASK);
}

function unsigned64(value: bigint): bigint {
  return BigInt.asUintN(64, value);
}

function clamp(value: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, value));
}

function finiteOr(value: number, fallback: number): number {
  return Number.isFinite(value) ? value : fallback;
}

function sign(value: number): number {
  if (value > 0) return 1;
  if (value < 0) return -1;
  return 0;
}

function cloneBall(ball: Ball): Ball {
  return {
    id: ball.id,
    x: ball.x,
    y: ball.y,
    vx: ball.vx,
    vy: ball.vy,
    colorIndex: ball.colorIndex,
  };
}

function clampBall(ball: Ball, width: number, height: number, radius: number) {
  const minX = radius;
  const maxX = Math.max(width - radius, radius);
  const minY = radius;
  const maxY = Math.max(height - radius, radius);
  ball.x = clamp(ball.x, minX, maxX);
  ball.y = clamp(ball.y, minY, maxY);
}

function clampDt(dt: number): number {
  if (!Number.isFinite(dt) || dt <= 0) return 0;
  return Math.min(dt, 0.05);
}

function reportedSizeIsUsable(
  width: number,
  height: number,
  radius: number,
): boolean {
  return (
    Number.isFinite(width) &&
    Number.isFinite(height) &&
    width > radius * 2 &&
    height > radius * 2
  );
}

/** Owns bounce, spawn, counters, presets, and the HUD snapshot. Nothing is persisted. */
export class HomeViewModel {
  private listeners = new Set<() => void>();
  private rng = 1n;
  private nextId = 0;
  private state: HomeState;

  constructor() {
    this.state = this.freshState();
    this.reseed();
  }

  subscribe = (listener: () => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  getState = (): HomeState => this.state;

  start() {
    if (this.state.started) return;
    this.patch({ running: true, started: true });
  }

  pause() {
    if (!this.state.running) return;
    this.patch({ running: false });
  }

  resume() {
    if (!this.state.started || this.state.running) return;
    this.patch({ running: true });
  }

  reset() {
    this.reseed();
    this.patch({
      running: false,
      started: false,
      wallCollisions: 0,
      fps: 0,
      minFps: 0,
      maxFps: 0,
      memory: this.state.memory,
      elapsed: 0,
    });
  }

  chooseBenchmark(benchmark: Benchmark) {
    const cap = PRESET_CAP[benchmark];
    this.state = {
      ...this.state,
      benchmark,
      initialBalls: PRESET_DEFAULTS.initialBalls,
      speed: PRESET_DEFAULTS.speed,
      radius: PRESET_DEFAULTS.radius,
      cap,
      multiplier: PRESET_DEFAULTS.multiplier,
      seed: PRESET_DEFAULTS.seed,
    };
    this.reset();
  }

  setInitialBalls(value: number) {
    const initialBalls = clamp(
      Math.round(finiteOr(value, this.state.initialBalls)),
      1,
      500,
    );
    this.state = { ...this.state, initialBalls };
    this.reset();
  }

  setSpeed(value: number) {
    const speed = clamp(finiteOr(value, 180), 20, 600);
    this.state = { ...this.state, speed };
    this.reset();
  }

  setRadius(value: number) {
    const radius = clamp(finiteOr(value, 22), 4, 48);
    this.state = { ...this.state, radius };
    this.reset();
  }

  setCap(value: number) {
    const cap = clamp(Math.round(finiteOr(value, this.state.cap)), 1, 10000);
    this.state = { ...this.state, cap };
    this.reset();
  }

  setMultiplier(value: number) {
    const multiplier = clamp(
      Math.round(finiteOr(value, this.state.multiplier)),
      1,
      16,
    );
    this.state = { ...this.state, multiplier };
    this.reset();
  }

  setSeed(value: number) {
    const seed = Math.round(finiteOr(value, this.state.seed));
    this.state = { ...this.state, seed };
    this.reset();
  }

  setTrails(trails: boolean) {
    this.patch({ trails });
  }

  setGlow(glow: boolean) {
    this.patch({ glow });
  }

  setBallCollisions(ballCollisions: boolean) {
    this.patch({ ballCollisions });
  }

  setWallDuplication(wallDuplication: boolean) {
    this.patch({ wallDuplication });
  }

  setArenaSize(width: number, height: number) {
    const radius = this.state.radius;
    if (!reportedSizeIsUsable(width, height, radius)) return;
    if (width === this.state.arenaWidth && height === this.state.arenaHeight)
      return;
    const balls = this.state.balls.map(cloneBall);
    if (!this.state.running) {
      for (const ball of balls) clampBall(ball, width, height, radius);
    }
    this.patch({ arenaWidth: width, arenaHeight: height, balls });
  }

  tick(dt: number, width: number, height: number) {
    this.setArenaSize(width, height);
    if (!this.state.running) return;

    const step = clampDt(dt);
    const arenaWidth = this.state.arenaWidth;
    const arenaHeight = this.state.arenaHeight;
    const radius = this.state.radius;
    const balls = this.state.balls.map(cloneBall);
    let wallCollisions = this.state.wallCollisions;
    let totalCreated = this.state.totalCreated;
    const existing = balls.length;

    for (let i = 0; i < existing; i++) {
      const ball = balls[i];
      ball.x += ball.vx * step;
      ball.y += ball.vy * step;
      let hit = false;
      if (ball.x - radius < 0) {
        ball.x = radius;
        ball.vx = Math.abs(ball.vx);
        hit = true;
      } else if (ball.x + radius > arenaWidth) {
        ball.x = arenaWidth - radius;
        ball.vx = -Math.abs(ball.vx);
        hit = true;
      }
      if (ball.y - radius < 0) {
        ball.y = radius;
        ball.vy = Math.abs(ball.vy);
        hit = true;
      } else if (ball.y + radius > arenaHeight) {
        ball.y = arenaHeight - radius;
        ball.vy = -Math.abs(ball.vy);
        hit = true;
      }
      if (!hit) continue;
      wallCollisions += 1;
      if (!this.state.wallDuplication) continue;
      for (let n = 0; n < this.state.multiplier; n++) {
        if (totalCreated >= this.state.cap || balls.length >= this.state.cap)
          break;
        balls.push(this.spawnClone(ball, arenaWidth, arenaHeight, radius));
        totalCreated += 1;
      }
    }

    if (this.state.ballCollisions) {
      this.resolveBallCollisions(balls, radius);
      for (const ball of balls)
        clampBall(ball, arenaWidth, arenaHeight, radius);
    }

    this.patch({
      balls,
      active: balls.length,
      totalCreated,
      wallCollisions,
      elapsed: this.state.elapsed + step,
    });
  }

  reportFrame(fps: number, memoryMb: number) {
    const memory = Number.isFinite(memoryMb) ? memoryMb : -1;
    if (!Number.isFinite(fps) || fps <= 0) {
      this.patch({ fps: 0, memory });
      return;
    }
    if (!this.state.running) {
      this.patch({ fps, memory });
      return;
    }
    const minFps =
      this.state.minFps === 0 ? fps : Math.min(this.state.minFps, fps);
    const maxFps = Math.max(this.state.maxFps, fps);
    this.patch({ fps, minFps, maxFps, memory });
  }

  private freshState(): HomeState {
    return {
      running: false,
      started: false,
      balls: [],
      active: 0,
      totalCreated: 0,
      wallCollisions: 0,
      fps: 0,
      minFps: 0,
      maxFps: 0,
      memory: -1,
      elapsed: 0,
      benchmark: Benchmark.Light,
      initialBalls: PRESET_DEFAULTS.initialBalls,
      speed: PRESET_DEFAULTS.speed,
      radius: PRESET_DEFAULTS.radius,
      cap: PRESET_CAP.light,
      multiplier: PRESET_DEFAULTS.multiplier,
      seed: PRESET_DEFAULTS.seed,
      trails: true,
      glow: true,
      ballCollisions: true,
      wallDuplication: true,
      arenaWidth: DEFAULT_ARENA_WIDTH,
      arenaHeight: DEFAULT_ARENA_HEIGHT,
    };
  }

  private reseed() {
    this.rng = wrap64(BigInt(this.state.seed));
    this.nextId = 0;
    const count = Math.min(this.state.initialBalls, this.state.cap);
    const balls: Ball[] = [];
    const width = this.state.arenaWidth;
    const height = this.state.arenaHeight;
    const radius = this.state.radius;
    const spanX = Math.max(width - 2 * radius, 1);
    const spanY = Math.max(height - 2 * radius, 1);
    for (let i = 0; i < count; i++) {
      const x = radius + this.nextUnit() * spanX;
      const y = radius + this.nextUnit() * spanY;
      const angle = this.nextUnit() * TWO_PI;
      balls.push({
        id: i,
        x,
        y,
        vx: Math.cos(angle) * this.state.speed,
        vy: Math.sin(angle) * this.state.speed,
        colorIndex: i,
      });
      this.nextId = i + 1;
    }
    this.state = {
      ...this.state,
      balls,
      active: balls.length,
      totalCreated: balls.length,
    };
  }

  private nextUnit(): number {
    this.rng = wrap64(this.rng * LCG_MULTIPLIER + 1n);
    const bits = unsigned64(this.rng) >> 33n;
    return Number(bits) / UNIT_DIVISOR;
  }

  private spawnClone(
    parent: Ball,
    width: number,
    height: number,
    radius: number,
  ): Ball {
    const offset = (this.nextUnit() - 0.5) * 0.35;
    let vx = -parent.vx + offset * this.state.speed;
    let vy = parent.vy + offset * this.state.speed;
    const length = Math.hypot(vx, vy);
    if (length > 0) {
      vx = (vx / length) * this.state.speed;
      vy = (vy / length) * this.state.speed;
    } else {
      vx = this.state.speed;
      vy = 0;
    }
    const ball: Ball = {
      id: this.nextId,
      x: parent.x - sign(vx) * radius,
      y: parent.y - sign(vy) * radius,
      vx,
      vy,
      colorIndex: (parent.colorIndex + 1) % BALL_PALETTE_SIZE,
    };
    this.nextId += 1;
    clampBall(ball, width, height, radius);
    return ball;
  }

  private resolveBallCollisions(balls: Ball[], radius: number) {
    const minDist = radius * 2;
    for (let i = 0; i < balls.length; i++) {
      for (let j = i + 1; j < balls.length; j++) {
        const a = balls[i];
        const b = balls[j];
        const dx = b.x - a.x;
        const dy = b.y - a.y;
        const dist = Math.hypot(dx, dy);
        if (dist === 0 || dist >= minDist) continue;
        const nx = dx / dist;
        const ny = dy / dist;
        const overlap = (minDist - dist) / 2;
        a.x -= nx * overlap;
        a.y -= ny * overlap;
        b.x += nx * overlap;
        b.y += ny * overlap;
        const relative = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny;
        if (relative <= 0) continue;
        a.vx -= relative * nx;
        a.vy -= relative * ny;
        b.vx += relative * nx;
        b.vy += relative * ny;
      }
    }
  }

  private patch(partial: Partial<HomeState>) {
    this.state = { ...this.state, ...partial };
    for (const listener of this.listeners) listener();
  }
}

/** Creates the Home store once. The hook does not subscribe, so the screen shell stays still on ticks. */
export function useHomeViewModel(): HomeViewModel {
  const store = useRef<HomeViewModel | null>(null);
  if (store.current === null) store.current = new HomeViewModel();
  return store.current;
}

/** Subscribes to one field so a view updates only when that value changes. */
export function useHomeSelector<T>(
  viewModel: HomeViewModel,
  selector: (state: HomeState) => T,
): T {
  return useSyncExternalStore(
    viewModel.subscribe,
    () => selector(viewModel.getState()),
    () => selector(viewModel.getState()),
  );
}
