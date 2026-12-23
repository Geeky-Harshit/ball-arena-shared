//! Home. The app crate re-exports this crate so `make gen` can see it.
//!
//! `model` is the domain type. `view_models` is the state machine for the arena.
//! `utils` is private to this module.

mod model;
mod utils;
mod view_models;

pub use model::{benchmark_cap, benchmark_options, Ball, Benchmark};
pub use view_models::home::{
    choose_benchmark, home_load, home_reduce, pause, report_frame, reset, resume, set_arena_size,
    set_ball_collisions, set_cap, set_glow, set_initial_balls, set_multiplier, set_radius, set_seed,
    set_speed, set_trails, set_wall_duplication, start, tick, HomeAction, HomeEffect, HomeState,
    HomeStep, HomeStore,
};
