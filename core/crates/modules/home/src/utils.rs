use crate::model::{benchmark_cap, Ball, Benchmark};

pub(crate) const BALL_PALETTE_SIZE: i32 = 8;
pub(crate) const DEFAULT_ARENA_WIDTH: f64 = 320.0;
pub(crate) const DEFAULT_ARENA_HEIGHT: f64 = 480.0;
pub(crate) const DEFAULT_SPEED: f64 = 180.0;
pub(crate) const DEFAULT_RADIUS: f64 = 22.0;
pub(crate) const DEFAULT_MULTIPLIER: i32 = 8;
pub(crate) const DEFAULT_SEED: i64 = 1;
pub(crate) const PRESET_START: i32 = 2;
pub(crate) const MIN_INITIAL: i32 = 1;
pub(crate) const MAX_INITIAL: i32 = 500;
pub(crate) const MIN_SPEED: f64 = 20.0;
pub(crate) const MAX_SPEED: f64 = 600.0;
pub(crate) const MIN_RADIUS: f64 = 4.0;
pub(crate) const MAX_RADIUS: f64 = 48.0;
pub(crate) const MIN_CAP: i32 = 1;
pub(crate) const MAX_CAP: i32 = 10_000;
pub(crate) const MIN_MULTIPLIER: i32 = 1;
pub(crate) const MAX_MULTIPLIER: i32 = 16;
pub(crate) const MAX_DT: f64 = 0.05;

const LCG_MULTIPLIER: i64 = 6_364_136_223_846_793_005;
const UNIT_DIVISOR: f64 = 4_294_967_295.0;

pub(crate) fn clamp_i32(value: i32, min: i32, max: i32) -> i32 {
    value.clamp(min, max)
}

pub(crate) fn clamp_start_count(value: i32, cap: i32) -> i32 {
    clamp_i32(value, MIN_INITIAL, MAX_INITIAL).min(cap.max(MIN_INITIAL))
}

pub(crate) fn clamp_speed(value: f64) -> f64 {
    if !value.is_finite() {
        DEFAULT_SPEED
    } else {
        value.clamp(MIN_SPEED, MAX_SPEED)
    }
}

pub(crate) fn clamp_radius(value: f64) -> f64 {
    if !value.is_finite() {
        DEFAULT_RADIUS
    } else {
        value.clamp(MIN_RADIUS, MAX_RADIUS)
    }
}

pub(crate) fn clamp_dt(dt: f64) -> f64 {
    if !dt.is_finite() || dt <= 0.0 {
        0.0
    } else {
        dt.min(MAX_DT)
    }
}

pub(crate) fn reported_size_is_usable(width: f64, height: f64, radius: f64) -> bool {
    width.is_finite() && height.is_finite() && width > radius * 2.0 && height > radius * 2.0
}

pub(crate) fn next_unit(rng: &mut i64) -> f64 {
    *rng = rng.wrapping_mul(LCG_MULTIPLIER).wrapping_add(1);
    ((*rng as u64) >> 33) as f64 / UNIT_DIVISOR
}

pub(crate) fn sign(value: f64) -> f64 {
    if value > 0.0 {
        1.0
    } else if value < 0.0 {
        -1.0
    } else {
        0.0
    }
}

pub(crate) fn clamp_ball(ball: &mut Ball, width: f64, height: f64, radius: f64) {
    let min_x = radius;
    let max_x = (width - radius).max(radius);
    let min_y = radius;
    let max_y = (height - radius).max(radius);
    ball.x = ball.x.clamp(min_x, max_x);
    ball.y = ball.y.clamp(min_y, max_y);
}

pub(crate) fn seed_balls(
    count: i32,
    width: f64,
    height: f64,
    radius: f64,
    speed: f64,
    rng: &mut i64,
    next_id: &mut i32,
) -> Vec<Ball> {
    let mut balls = Vec::with_capacity(count.max(0) as usize);
    let span_x = (width - 2.0 * radius).max(1.0);
    let span_y = (height - 2.0 * radius).max(1.0);
    for index in 0..count.max(0) {
        let x = radius + next_unit(rng) * span_x;
        let y = radius + next_unit(rng) * span_y;
        let angle = next_unit(rng) * std::f64::consts::TAU;
        balls.push(Ball {
            id: index,
            x,
            y,
            vx: angle.cos() * speed,
            vy: angle.sin() * speed,
            radius,
            color_index: index,
        });
        *next_id = index + 1;
    }
    balls
}

pub(crate) fn spawn_clone(
    parent: &Ball,
    width: f64,
    height: f64,
    radius: f64,
    speed: f64,
    rng: &mut i64,
    next_id: &mut i32,
) -> Ball {
    let offset = (next_unit(rng) - 0.5) * 0.35;
    let mut vx = -parent.vx + offset * speed;
    let mut vy = parent.vy + offset * speed;
    let length = vx.hypot(vy);
    if length > 0.0 {
        vx = vx / length * speed;
        vy = vy / length * speed;
    } else {
        vx = speed;
        vy = 0.0;
    }
    let mut ball = Ball {
        id: *next_id,
        x: parent.x - sign(vx) * radius,
        y: parent.y - sign(vy) * radius,
        vx,
        vy,
        radius,
        color_index: (parent.color_index + 1).rem_euclid(BALL_PALETTE_SIZE),
    };
    *next_id += 1;
    clamp_ball(&mut ball, width, height, radius);
    ball
}

pub(crate) fn bounce_walls(ball: &mut Ball, width: f64, height: f64, radius: f64) -> bool {
    let mut hit = false;
    if ball.x - radius < 0.0 {
        ball.x = radius;
        ball.vx = ball.vx.abs();
        hit = true;
    } else if ball.x + radius > width {
        ball.x = width - radius;
        ball.vx = -ball.vx.abs();
        hit = true;
    }
    if ball.y - radius < 0.0 {
        ball.y = radius;
        ball.vy = ball.vy.abs();
        hit = true;
    } else if ball.y + radius > height {
        ball.y = height - radius;
        ball.vy = -ball.vy.abs();
        hit = true;
    }
    hit
}

pub(crate) fn resolve_ball_collisions(balls: &mut [Ball], radius: f64) {
    let min_dist = radius * 2.0;
    for i in 0..balls.len() {
        for j in (i + 1)..balls.len() {
            let dx = balls[j].x - balls[i].x;
            let dy = balls[j].y - balls[i].y;
            let dist = dx.hypot(dy);
            if dist == 0.0 || dist >= min_dist {
                continue;
            }
            let nx = dx / dist;
            let ny = dy / dist;
            let overlap = (min_dist - dist) / 2.0;
            balls[i].x -= nx * overlap;
            balls[i].y -= ny * overlap;
            balls[j].x += nx * overlap;
            balls[j].y += ny * overlap;
            let relative = (balls[i].vx - balls[j].vx) * nx + (balls[i].vy - balls[j].vy) * ny;
            if relative <= 0.0 {
                continue;
            }
            balls[i].vx -= relative * nx;
            balls[i].vy -= relative * ny;
            balls[j].vx += relative * nx;
            balls[j].vy += relative * ny;
        }
    }
}

pub(crate) fn preset_defaults(benchmark: Benchmark) -> (i32, f64, f64, i32, i32, i64) {
    (
        PRESET_START,
        DEFAULT_SPEED,
        DEFAULT_RADIUS,
        benchmark_cap(benchmark),
        DEFAULT_MULTIPLIER,
        DEFAULT_SEED,
    )
}
