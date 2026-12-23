import Foundation
import Observation

/// A colored circle in the arena. `colorIndex` selects `ball1`…`ball8`.
struct Ball: Equatable, Identifiable, Sendable {
    var id: Int
    var x: Double
    var y: Double
    var vx: Double
    var vy: Double
    var radius: Double
    var colorIndex: Int
}

/// Named load preset. Caps match the Home spec.
enum Benchmark: String, CaseIterable, Hashable, Sendable {
    case light, medium, heavy, extreme, stress

    var startCount: Int { 2 }

    var cap: Int {
        switch self {
        case .light: 100
        case .medium: 500
        case .heavy: 1_000
        case .extreme: 5_000
        case .stress: 10_000
        }
    }
}

/// Owns bounce, spawn, counters, presets, and the HUD snapshot. Nothing persists.
@Observable
final class HomeViewModel {
    static let defaultWidth = 320.0
    static let defaultHeight = 480.0
    static let defaultSpeed = 180.0
    static let defaultRadius = 22.0
    static let defaultMultiplier = 8
    static let defaultSeed: Int64 = 1

    private(set) var balls: [Ball] = []
    private(set) var running = false
    private(set) var started = false
    private(set) var benchmark: Benchmark = .light

    private(set) var initialBalls = Benchmark.light.startCount
    private(set) var speed = HomeViewModel.defaultSpeed
    private(set) var radius = HomeViewModel.defaultRadius
    private(set) var cap = Benchmark.light.cap
    private(set) var multiplier = HomeViewModel.defaultMultiplier
    private(set) var seed = HomeViewModel.defaultSeed
    private(set) var trails = true
    private(set) var glow = true
    private(set) var ballCollisions = true
    private(set) var wallDuplication = true

    private(set) var activeBalls = 0
    private(set) var totalCreated = 0
    private(set) var wallCollisions = 0
    private(set) var fps = 0.0
    private(set) var minFps = 0.0
    private(set) var maxFps = 0.0
    private(set) var memory = -1.0
    private(set) var elapsed = 0.0
    private(set) var arenaWidth = HomeViewModel.defaultWidth
    private(set) var arenaHeight = HomeViewModel.defaultHeight

    var capReached: Bool { activeBalls == cap && cap > 0 }

    @ObservationIgnored private var rng: Int64 = HomeViewModel.defaultSeed
    @ObservationIgnored private var nextId = 0
    @ObservationIgnored private var hits = 0

    init() {
        resetRun()
    }

    func start() {
        guard !started else { return }
        started = true
        running = true
    }

    func pause() {
        guard running else { return }
        running = false
    }

    func resume() {
        guard started, !running else { return }
        running = true
    }

    func reset() {
        resetRun()
    }

    func selectBenchmark(_ next: Benchmark) {
        benchmark = next
        initialBalls = clampStartCount(next.startCount, cap: next.cap)
        cap = next.cap
        speed = Self.defaultSpeed
        radius = Self.defaultRadius
        multiplier = Self.defaultMultiplier
        seed = Self.defaultSeed
        resetRun()
    }

    func setInitialBalls(_ value: Int) {
        initialBalls = clampStartCount(value, cap: cap)
        resetRun()
    }

    func setSpeed(_ value: Double) {
        speed = clampSpeed(value)
        resetRun()
    }

    func setRadius(_ value: Double) {
        radius = clampRadius(value)
        resetRun()
    }

    func setCap(_ value: Int) {
        cap = clamp(value, min: 1, max: 10_000)
        initialBalls = clampStartCount(initialBalls, cap: cap)
        resetRun()
    }

    func setMultiplier(_ value: Int) {
        multiplier = clamp(value, min: 1, max: 16)
        resetRun()
    }

    func setSeed(_ value: Int64) {
        seed = value
        resetRun()
    }

    func setTrails(_ on: Bool) {
        trails = on
    }

    func setGlow(_ on: Bool) {
        glow = on
    }

    func setBallCollisions(_ on: Bool) {
        ballCollisions = on
    }

    func setWallDuplication(_ on: Bool) {
        wallDuplication = on
    }

    /// Records a canvas size. Invalid sizes keep the 320×480 default.
    func setArenaSize(width: Double, height: Double) {
        applyArenaSize(width: width, height: height, reclampIfIdle: true)
    }

    /// Advances the simulation. Idle and paused ticks leave balls and elapsed time unchanged.
    func tick(dt: Double, width: Double, height: Double) {
        applyArenaSize(width: width, height: height, reclampIfIdle: !running)
        guard running else { return }

        let step = clampedDt(dt)
        var next = balls
        var spawned: [Ball] = []

        for index in next.indices {
            next[index].x += next[index].vx * step
            next[index].y += next[index].vy * step
            let hit = bounceWalls(&next[index])
            if hit {
                hits += 1
                if wallDuplication {
                    spawnClones(from: next[index], into: &spawned, active: next.count + spawned.count)
                }
            }
        }

        next.append(contentsOf: spawned)
        if ballCollisions {
            resolveBallCollisions(&next)
        }
        for index in next.indices {
            clampInside(&next[index])
        }

        balls = next
        publishCounts()
        if wallCollisions != hits {
            wallCollisions = hits
        }
        if step > 0 {
            elapsed += step
        }
    }

    /// Stores a platform FPS and memory sample. Invalid FPS is 0 and does not change min or max.
    func reportFrame(fps sample: Double, memoryMb: Double) {
        let stored = (sample.isFinite && sample > 0) ? sample : 0
        if fps != stored {
            fps = stored
        }
        if memory != memoryMb {
            memory = memoryMb
        }
        guard running, stored > 0 else { return }
        if minFps == 0 || stored < minFps {
            minFps = stored
        }
        if stored > maxFps {
            maxFps = stored
        }
    }

    // MARK: - Run lifecycle

    private func resetRun() {
        running = false
        started = false
        hits = 0
        wallCollisions = 0
        fps = 0
        minFps = 0
        maxFps = 0
        memory = -1
        elapsed = 0
        rng = seed
        nextId = 0
        balls = []
        seedBalls(count: clampStartCount(initialBalls, cap: cap))
        publishCounts()
    }

    private func seedBalls(count: Int) {
        var placed: [Ball] = []
        placed.reserveCapacity(count)
        for index in 0..<count {
            let x = radius + nextUnit() * max(arenaWidth - 2 * radius, 1)
            let y = radius + nextUnit() * max(arenaHeight - 2 * radius, 1)
            let angle = nextUnit() * 2 * Double.pi
            placed.append(
                Ball(
                    id: index,
                    x: x,
                    y: y,
                    vx: cos(angle) * speed,
                    vy: sin(angle) * speed,
                    radius: radius,
                    colorIndex: index
                )
            )
            nextId = index + 1
        }
        balls = placed
        totalCreated = placed.count
    }

    // MARK: - Physics

    private func bounceWalls(_ ball: inout Ball) -> Bool {
        var hit = false
        if ball.x - ball.radius < 0 {
            ball.x = ball.radius
            ball.vx = abs(ball.vx)
            hit = true
        }
        if ball.x + ball.radius > arenaWidth {
            ball.x = arenaWidth - ball.radius
            ball.vx = -abs(ball.vx)
            hit = true
        }
        if ball.y - ball.radius < 0 {
            ball.y = ball.radius
            ball.vy = abs(ball.vy)
            hit = true
        }
        if ball.y + ball.radius > arenaHeight {
            ball.y = arenaHeight - ball.radius
            ball.vy = -abs(ball.vy)
            hit = true
        }
        return hit
    }

    private func spawnClones(from parent: Ball, into spawned: inout [Ball], active: Int) {
        guard totalCreated < cap, active < cap else { return }
        let room = min(cap - totalCreated, cap - active)
        let count = min(multiplier, room)
        guard count > 0 else { return }

        for _ in 0..<count {
            let offset = (nextUnit() - 0.5) * 0.35
            var vx = -parent.vx + offset * speed
            var vy = parent.vy + offset * speed
            let length = hypot(vx, vy)
            if length > 0 {
                vx = vx / length * speed
                vy = vy / length * speed
            } else {
                vx = parent.vx
                vy = parent.vy
            }
            var clone = Ball(
                id: nextId,
                x: parent.x - sign(vx) * radius,
                y: parent.y - sign(vy) * radius,
                vx: vx,
                vy: vy,
                radius: radius,
                colorIndex: (parent.colorIndex + 1) % 8
            )
            nextId += 1
            clampInside(&clone)
            spawned.append(clone)
            totalCreated += 1
        }
    }

    private func resolveBallCollisions(_ balls: inout [Ball]) {
        guard balls.count > 1 else { return }
        for i in 0..<(balls.count - 1) {
            for j in (i + 1)..<balls.count {
                let dx = balls[j].x - balls[i].x
                let dy = balls[j].y - balls[i].y
                let distance = hypot(dx, dy)
                let minDistance = balls[i].radius + balls[j].radius
                guard distance > 0, distance < minDistance else { continue }

                let nx = dx / distance
                let ny = dy / distance
                let overlap = (minDistance - distance) / 2
                balls[i].x -= nx * overlap
                balls[i].y -= ny * overlap
                balls[j].x += nx * overlap
                balls[j].y += ny * overlap

                let vi = balls[i].vx * nx + balls[i].vy * ny
                let vj = balls[j].vx * nx + balls[j].vy * ny
                balls[i].vx += (vj - vi) * nx
                balls[i].vy += (vj - vi) * ny
                balls[j].vx += (vi - vj) * nx
                balls[j].vy += (vi - vj) * ny
            }
        }
    }

    private func clampInside(_ ball: inout Ball) {
        ball.x = min(max(ball.x, ball.radius), max(arenaWidth - ball.radius, ball.radius))
        ball.y = min(max(ball.y, ball.radius), max(arenaHeight - ball.radius, ball.radius))
    }

    // MARK: - Size, RNG, clamps

    private func applyArenaSize(width: Double, height: Double, reclampIfIdle: Bool) {
        let valid = width.isFinite && height.isFinite && width > 2 * radius && height > 2 * radius
        let nextWidth = valid ? width : Self.defaultWidth
        let nextHeight = valid ? height : Self.defaultHeight
        let changed = nextWidth != arenaWidth || nextHeight != arenaHeight
        arenaWidth = nextWidth
        arenaHeight = nextHeight
        guard changed, reclampIfIdle, !running else { return }
        var next = balls
        for index in next.indices {
            clampInside(&next[index])
        }
        balls = next
    }

    private func nextUnit() -> Double {
        rng = rng &* 6_364_136_223_846_793_005 &+ 1
        return Double(UInt64(bitPattern: rng) >> 33) / 4_294_967_295.0
    }

    private func clampedDt(_ dt: Double) -> Double {
        guard dt.isFinite, dt > 0 else { return 0 }
        return min(dt, 0.05)
    }

    private func publishCounts() {
        if activeBalls != balls.count {
            activeBalls = balls.count
        }
        if totalCreated < balls.count {
            totalCreated = balls.count
        }
    }

    private func clampStartCount(_ value: Int, cap: Int) -> Int {
        min(clamp(value, min: 1, max: 500), cap)
    }

    private func clampSpeed(_ value: Double) -> Double {
        guard value.isFinite else { return Self.defaultSpeed }
        return min(max(value, 20), 600)
    }

    private func clampRadius(_ value: Double) -> Double {
        guard value.isFinite else { return Self.defaultRadius }
        return min(max(value, 4), 48)
    }

    private func clamp(_ value: Int, min lower: Int, max upper: Int) -> Int {
        min(max(value, lower), upper)
    }

    private func sign(_ value: Double) -> Double {
        if value > 0 { return 1 }
        if value < 0 { return -1 }
        return 0
    }
}
