/// A colored circle in the arena. `color_index` selects `ball1`…`ball8`.
#[derive(Clone, Debug, PartialEq)]
pub struct Ball {
    pub id: i32,
    pub x: f64,
    pub y: f64,
    pub vx: f64,
    pub vy: f64,
    pub radius: f64,
    pub color_index: i32,
}

/// Named load preset. Caps match the Home spec.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Benchmark {
    Light,
    Medium,
    Heavy,
    Extreme,
    Stress,
}

/// The presets Home offers, in display order.
pub fn benchmark_options() -> Vec<Benchmark> {
    vec![
        Benchmark::Light,
        Benchmark::Medium,
        Benchmark::Heavy,
        Benchmark::Extreme,
        Benchmark::Stress,
    ]
}

/// The ball cap for a preset.
pub fn benchmark_cap(benchmark: Benchmark) -> i32 {
    match benchmark {
        Benchmark::Light => 100,
        Benchmark::Medium => 500,
        Benchmark::Heavy => 1_000,
        Benchmark::Extreme => 5_000,
        Benchmark::Stress => 10_000,
    }
}
