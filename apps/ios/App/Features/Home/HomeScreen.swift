import Darwin
import SwiftUI

struct HomeScreen: View {
    let viewModel: HomeViewModel
    @ObserveInjection private var injection

    var body: some View {
        // The shell does not read balls or HUD numbers, so ticks do not rebuild this tree.
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            Text(Strings.homeArenaTitle)
                .font(AppTypography.title)
                .foregroundStyle(AppColors.onBackground)
            HomeRunControls(viewModel: viewModel)
            HomeArenaView(viewModel: viewModel)
                .frame(maxWidth: .infinity, minHeight: AppSize.touchTarget * 4)
            ScrollView {
                VStack(alignment: .leading, spacing: AppSpacing.lg) {
                    HomeControlsPanel(viewModel: viewModel)
                    HomePresetsPanel(viewModel: viewModel)
                    HomeHudPanel(viewModel: viewModel)
                }
            }
        }
        .padding(AppSpacing.lg)
        .background(AppColors.background)
        .navigationTitle(AppIdentity.name)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                NavigationLink(value: Route.settings) {
                    Image(AppIcon.settings)
                        .frame(width: AppIconSize.md, height: AppIconSize.md)
                }
                .accessibilityLabel(Strings.homeOpenSettings)
                .accessibilityIdentifier("home.openSettings")
            }
        }
        .enableInjection()
    }
}

// MARK: - Run controls

private struct HomeRunControls: View {
    let viewModel: HomeViewModel
    @ObserveInjection private var injection

    var body: some View {
        HStack(spacing: AppSpacing.sm) {
            Button(Strings.homeStart) { viewModel.start() }
                .buttonStyle(.primary)
                .disabled(viewModel.started)
                .accessibilityIdentifier("home.start")
            Button(Strings.homePause) { viewModel.pause() }
                .buttonStyle(.bordered)
                .disabled(!viewModel.running)
                .frame(minHeight: AppSize.touchTarget)
                .accessibilityIdentifier("home.pause")
            Button(Strings.homeResume) { viewModel.resume() }
                .buttonStyle(.bordered)
                .disabled(!viewModel.started || viewModel.running)
                .frame(minHeight: AppSize.touchTarget)
                .accessibilityIdentifier("home.resume")
            Button(Strings.homeReset) { viewModel.reset() }
                .buttonStyle(.bordered)
                .frame(minHeight: AppSize.touchTarget)
                .accessibilityIdentifier("home.reset")
        }
        .enableInjection()
    }
}

// MARK: - Arena

private struct HomeArenaView: View {
    let viewModel: HomeViewModel
    @State private var lastFrame: Date?
    @State private var lastReport: Date?
    @State private var trailFrames: [[Ball]] = []
    @ObserveInjection private var injection

    var body: some View {
        Group {
            if viewModel.running {
                TimelineView(.animation) { context in
                    arenaCanvas
                        .onAppear { advance(to: context.date) }
                        .onChange(of: context.date) { _, date in
                            advance(to: date)
                        }
                }
            } else {
                arenaCanvas
            }
        }
        .background(AppColors.surface)
        .clipShape(.rect(cornerRadius: AppRadius.lg))
        .overlay {
            RoundedRectangle(cornerRadius: AppRadius.lg)
                .stroke(AppColors.outline, lineWidth: AppSpacing.xs / 4)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Strings.homeArena)
        .accessibilityIdentifier("home.arena")
        .onChange(of: viewModel.running) { _, running in
            if !running {
                lastFrame = nil
            }
        }
        .onChange(of: viewModel.trails) { _, trails in
            if !trails { trailFrames = [] }
        }
        .enableInjection()
    }

    private var arenaCanvas: some View {
        let balls = viewModel.balls
        let trails = viewModel.trails
        let glow = viewModel.glow
        let trailSnapshot = trailFrames
        return Canvas { context, size in
            drawArena(
                context: context,
                size: size,
                balls: balls,
                trails: trails,
                glow: glow,
                trailFrames: trailSnapshot
            )
        }
        .background {
            GeometryReader { proxy in
                Color.clear
                    .onAppear { reportSize(proxy.size) }
                    .onChange(of: proxy.size) { _, size in
                        reportSize(size)
                    }
            }
        }
    }

    private func reportSize(_ size: CGSize) {
        viewModel.setArenaSize(width: size.width, height: size.height)
    }

    private func advance(to date: Date) {
        let dt: Double
        if let lastFrame {
            dt = date.timeIntervalSince(lastFrame)
        } else {
            dt = 1.0 / 60.0
        }
        lastFrame = date
        viewModel.tick(dt: dt, width: viewModel.arenaWidth, height: viewModel.arenaHeight)
        if viewModel.trails {
            trailFrames.append(viewModel.balls)
            if trailFrames.count > 6 {
                trailFrames.removeFirst(trailFrames.count - 6)
            }
        }
        let shouldReport = lastReport.map { date.timeIntervalSince($0) >= 0.25 } ?? true
        if shouldReport {
            lastReport = date
            let fps = dt > 0 ? 1.0 / dt : 0
            viewModel.reportFrame(fps: fps, memoryMb: residentMemoryMegabytes())
        }
    }

    private func drawArena(
        context: GraphicsContext,
        size: CGSize,
        balls: [Ball],
        trails: Bool,
        glow: Bool,
        trailFrames: [[Ball]]
    ) {
        if trails {
            for (frameIndex, frame) in trailFrames.enumerated() {
                let fade = Double(frameIndex + 1) / Double(trailFrames.count + 1)
                for ball in frame {
                    fillBall(ball, in: context, canvas: size, opacity: fade * 0.35, scale: 1)
                }
            }
        }
        for ball in balls {
            if glow {
                fillBall(ball, in: context, canvas: size, opacity: 0.28, scale: 1.55)
            }
            fillBall(ball, in: context, canvas: size, opacity: 1, scale: 1)
        }
    }

    private func fillBall(
        _ ball: Ball,
        in context: GraphicsContext,
        canvas: CGSize,
        opacity: Double,
        scale: Double
    ) {
        let radius = ball.radius * scale
        let rect = CGRect(
            x: ball.x - radius,
            y: ball.y - radius,
            width: radius * 2,
            height: radius * 2
        )
        context.fill(Path(ellipseIn: rect), with: .color(ballColor(Int(ball.colorIndex)).opacity(opacity)))
        _ = canvas
    }
}

private func ballColor(_ index: Int) -> Color {
    switch ((index % 8) + 8) % 8 {
    case 0: AppColors.ball1
    case 1: AppColors.ball2
    case 2: AppColors.ball3
    case 3: AppColors.ball4
    case 4: AppColors.ball5
    case 5: AppColors.ball6
    case 6: AppColors.ball7
    default: AppColors.ball8
    }
}

private func residentMemoryMegabytes() -> Double {
    var info = mach_task_basic_info()
    var count = mach_msg_type_number_t(MemoryLayout<mach_task_basic_info>.size / MemoryLayout<natural_t>.size)
    let result = withUnsafeMutablePointer(to: &info) { pointer in
        pointer.withMemoryRebound(to: integer_t.self, capacity: Int(count)) { rebound in
            task_info(mach_task_self_, task_flavor_t(MACH_TASK_BASIC_INFO), rebound, &count)
        }
    }
    guard result == KERN_SUCCESS else { return -1 }
    return Double(info.resident_size) / 1_048_576.0
}

// MARK: - Controls

private struct HomeControlsPanel: View {
    let viewModel: HomeViewModel
    @State private var initialBallsText = ""
    @State private var speedText = ""
    @State private var radiusText = ""
    @State private var capText = ""
    @State private var multiplierText = ""
    @State private var seedText = ""
    @FocusState private var focused: Field?
    @ObserveInjection private var injection

    private enum Field: Hashable {
        case initialBalls, speed, radius, cap, multiplier, seed
    }

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            Text(Strings.homeControlsTitle)
                .font(AppTypography.label)
                .foregroundStyle(AppColors.onSurface)
            numericField(Strings.homeInitialBalls, text: $initialBallsText, id: "home.initialBalls", field: .initialBalls, decimal: false)
            numericField(Strings.homeBallSpeed, text: $speedText, id: "home.ballSpeed", field: .speed, decimal: true)
            numericField(Strings.homeBallRadius, text: $radiusText, id: "home.ballRadius", field: .radius, decimal: true)
            numericField(Strings.homeMaximumBalls, text: $capText, id: "home.maximumBalls", field: .cap, decimal: false)
            numericField(Strings.homeDuplicationMultiplier, text: $multiplierText, id: "home.duplicationMultiplier", field: .multiplier, decimal: false)
            numericField(Strings.homeRandomSeed, text: $seedText, id: "home.randomSeed", field: .seed, decimal: false)
            Toggle(Strings.homeBallTrails, isOn: Binding(
                get: { viewModel.trails },
                set: { viewModel.setTrails(trails: $0) }
            ))
            .accessibilityIdentifier("home.ballTrails")
            Toggle(Strings.homeBallGlow, isOn: Binding(
                get: { viewModel.glow },
                set: { viewModel.setGlow(glow: $0) }
            ))
            .accessibilityIdentifier("home.ballGlow")
            Toggle(Strings.homeBallCollisions, isOn: Binding(
                get: { viewModel.ballCollisions },
                set: { viewModel.setBallCollisions(ballCollisions: $0) }
            ))
            .accessibilityIdentifier("home.ballCollisions")
            Toggle(Strings.homeWallDuplication, isOn: Binding(
                get: { viewModel.wallDuplication },
                set: { viewModel.setWallDuplication(wallDuplication: $0) }
            ))
            .accessibilityIdentifier("home.wallDuplication")
        }
        .padding(AppSpacing.md)
        .background(AppColors.surface, in: .rect(cornerRadius: AppRadius.lg))
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("home.controls")
        .onAppear { syncDrafts() }
        .onChange(of: viewModel.initialBalls) { _, _ in syncDrafts() }
        .onChange(of: viewModel.speed) { _, _ in syncDrafts() }
        .onChange(of: viewModel.radius) { _, _ in syncDrafts() }
        .onChange(of: viewModel.cap) { _, _ in syncDrafts() }
        .onChange(of: viewModel.multiplier) { _, _ in syncDrafts() }
        .onChange(of: viewModel.seed) { _, _ in syncDrafts() }
        .onChange(of: focused) { previous, _ in
            if let previous { commit(previous) }
        }
        .enableInjection()
    }

    private func numericField(
        _ title: String,
        text: Binding<String>,
        id: String,
        field: Field,
        decimal: Bool
    ) -> some View {
        HStack {
            Text(title)
                .font(AppTypography.body)
                .foregroundStyle(AppColors.onSurface)
            Spacer()
            TextField(title, text: text)
                .keyboardType(decimal ? .decimalPad : .numbersAndPunctuation)
                .multilineTextAlignment(.trailing)
                .font(AppTypography.body)
                .foregroundStyle(AppColors.onSurface)
                .focused($focused, equals: field)
                .frame(minWidth: AppSize.touchTarget * 2, minHeight: AppSize.touchTarget)
                .accessibilityIdentifier(id)
                .onSubmit { commit(field) }
        }
    }

    private func syncDrafts() {
        initialBallsText = String(viewModel.initialBalls)
        speedText = formatNumber(viewModel.speed)
        radiusText = formatNumber(viewModel.radius)
        capText = String(viewModel.cap)
        multiplierText = String(viewModel.multiplier)
        seedText = String(viewModel.seed)
    }

    private func commit(_ field: Field) {
        switch field {
        case .initialBalls:
            if let value = Int32(initialBallsText) { viewModel.setInitialBalls(initialBalls: value) }
        case .speed:
            if let value = Double(speedText) { viewModel.setSpeed(speed: value) }
        case .radius:
            if let value = Double(radiusText) { viewModel.setRadius(radius: value) }
        case .cap:
            if let value = Int32(capText) { viewModel.setCap(cap: value) }
        case .multiplier:
            if let value = Int32(multiplierText) { viewModel.setMultiplier(multiplier: value) }
        case .seed:
            if let value = Int64(seedText) { viewModel.setSeed(seed: value) }
        }
        syncDrafts()
    }

    private func formatNumber(_ value: Double) -> String {
        value.rounded() == value ? String(Int(value)) : String(value)
    }
}

// MARK: - Presets

private struct HomePresetsPanel: View {
    let viewModel: HomeViewModel
    @ObserveInjection private var injection

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            Text(Strings.homePresetsTitle)
                .font(AppTypography.label)
                .foregroundStyle(AppColors.onSurface)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: AppSpacing.sm) {
                    ForEach(benchmarkOptions(), id: \.self) { preset in
                        Button(benchmarkLabel(preset)) {
                            viewModel.chooseBenchmark(benchmark: preset)
                        }
                        .buttonStyle(.bordered)
                        .tint(viewModel.benchmark == preset ? AppColors.primary : AppColors.onSurfaceVariant)
                        .frame(minHeight: AppSize.touchTarget)
                        .accessibilityIdentifier("home.benchmark")
                    }
                }
            }
        }
        .enableInjection()
    }
}

private func benchmarkLabel(_ benchmark: Benchmark) -> String {
    switch benchmark {
    case .light: Strings.homeBenchmarkLight
    case .medium: Strings.homeBenchmarkMedium
    case .heavy: Strings.homeBenchmarkHeavy
    case .extreme: Strings.homeBenchmarkExtreme
    case .stress: Strings.homeBenchmarkStress
    }
}

// MARK: - HUD

private struct HomeHudPanel: View {
    let viewModel: HomeViewModel
    @ObserveInjection private var injection

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            HomeCapReachedBanner(viewModel: viewModel)
            Grid(alignment: .leading, horizontalSpacing: AppSpacing.sm, verticalSpacing: AppSpacing.sm) {
                GridRow {
                    HomeHudActiveBalls(viewModel: viewModel)
                    HomeHudTotalCreated(viewModel: viewModel)
                    HomeHudWallCollisions(viewModel: viewModel)
                }
                GridRow {
                    HomeHudFps(viewModel: viewModel)
                    HomeHudMaxFps(viewModel: viewModel)
                    HomeHudMinFps(viewModel: viewModel)
                }
                GridRow {
                    HomeHudMemory(viewModel: viewModel)
                    HomeHudElapsed(viewModel: viewModel)
                    HomeHudBenchmark(viewModel: viewModel)
                }
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("home.hud")
        .enableInjection()
    }
}

private struct HomeCapReachedBanner: View {
    let viewModel: HomeViewModel

    var body: some View {
        if viewModel.capReached {
            Text(Strings.homeCapReached)
                .font(AppTypography.label)
                .foregroundStyle(AppColors.onSurface)
                .accessibilityIdentifier("home.capReached")
        }
    }
}

private struct HomeHudMetric: View {
    let label: String
    let value: String
    let id: String

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.xs) {
            Text(label)
                .font(AppTypography.caption)
                .foregroundStyle(AppColors.onSurfaceVariant)
            Text(value)
                .font(AppTypography.body)
                .foregroundStyle(AppColors.onSurface)
        }
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier(id)
    }
}

private struct HomeHudActiveBalls: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsActiveBalls, value: String(viewModel.activeBalls), id: "home.metrics.activeBalls")
    }
}

private struct HomeHudTotalCreated: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsTotalCreated, value: String(viewModel.totalCreated), id: "home.metrics.totalCreated")
    }
}

private struct HomeHudWallCollisions: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsWallCollisions, value: String(viewModel.wallCollisions), id: "home.metrics.wallCollisions")
    }
}

private struct HomeHudFps: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsFps, value: formatMetric(viewModel.fps), id: "home.metrics.fps")
    }
}

private struct HomeHudMaxFps: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsMaxFps, value: formatMetric(viewModel.maxFps), id: "home.metrics.maxFps")
    }
}

private struct HomeHudMinFps: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsMinFps, value: formatMetric(viewModel.minFps), id: "home.metrics.minFps")
    }
}

private struct HomeHudMemory: View {
    let viewModel: HomeViewModel
    var body: some View {
        let value = viewModel.memory < 0 ? Strings.homeMetricsUnavailable : formatMetric(viewModel.memory)
        HomeHudMetric(label: Strings.homeMetricsMemory, value: value, id: "home.metrics.memory")
    }
}

private struct HomeHudElapsed: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsElapsed, value: formatMetric(viewModel.elapsed), id: "home.metrics.elapsed")
    }
}

private struct HomeHudBenchmark: View {
    let viewModel: HomeViewModel
    var body: some View {
        HomeHudMetric(label: Strings.homeMetricsBenchmark, value: benchmarkLabel(viewModel.benchmark), id: "home.metrics.benchmark")
    }
}

private func formatMetric(_ value: Double) -> String {
    String(format: "%.1f", value)
}

#Preview {
    NavigationStack {
        HomeScreen(viewModel: HomeViewModel(repository: InMemoryHomeRepository()))
    }
    .environment(AppContainer.preview())
}
