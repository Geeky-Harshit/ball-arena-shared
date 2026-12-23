---
id: home
title: Home
status:
  ios: done
  android: done
  web: done
---

# Home

## Summary

The first screen. It runs a ball arena with Start, Pause, Resume, and Reset, editable sim controls, five load presets, and live performance numbers.

## User stories

- As a developer, I want balls that duplicate when they hit a wall so that the load grows while I watch.
- As a developer, I want to set initial balls, speed, radius, cap, multiplier, seed, trails, glow, ball collisions, and wall duplication so that I can shape the run.
- As a developer, I want Light, Medium, Heavy, Extreme, and Stress presets so that I can pick a known cap.
- As a developer, I want active balls, total created, wall collisions, FPS, min FPS, max FPS, and memory so that I can read the cost of the run.

## Screens and states

**Home**

- Title: the app name, from contracts/app.json. The page heading is `home.arenaTitle`.
- An entry point to Settings, labeled `home.openSettings`.
- Content order: run controls, arena, controls panel, presets, HUD.
- Run controls: Start (`home.start`), Pause (`home.pause`), Resume (`home.resume`), Reset (`home.reset`).
- Arena: balls drawn from the current Home state. The arena is labeled `home.arena`.
- Controls panel labeled `home.controlsTitle`: initial balls, ball speed, ball radius, maximum balls, duplication multiplier, random seed, ball trails, ball glow, ball collisions, wall duplication.
- Presets labeled `home.presetsTitle`: Light 100, Medium 500, Heavy 1000, Extreme 5000, Stress 10000.
- HUD: active balls, total created, wall collisions, FPS, max FPS, min FPS, memory, elapsed time, and the current benchmark. When memory cannot be read, the memory value is `home.metricsUnavailable`. When the cap is reached, Home shows `home.capReached`.
- Home starts idle. There is no loading or error state. A preset always places its start balls.

## Behavior and rules

- `contracts/app.json` `logic` is `shared`. Bounce, spawn, counters, presets, and the HUD snapshot live in the shared Home store. Each app's generated `HomeViewModel` (`HomeViewModelProvider` on web) copies that snapshot. Screens draw it and send actions.
- Nothing is stored across launches. Home has no stored ids. The generated view model still takes a no-op `HomeRepository` because every shared store is generated with a repository; `HomeEffect.None` is never emitted.
- Default benchmark is Light. Home starts idle: `running` is false and `started` is false.
- Light: 2 start balls, cap 100. Medium: cap 500. Heavy: cap 1000. Extreme: cap 5000. Stress: cap 10000. Every preset uses start count 2, speed 180, radius 22, multiplier 8, seed 1. Trails, glow, ball collisions, and wall duplication start on.
- Numeric controls clamp: initial balls 1…500, speed 20…600, radius 4…48, cap 1…10000, multiplier 1…16. A non-finite speed or radius falls back to 180 or 22. Start count is also capped by the current cap.
- Start begins the run. Pause freezes motion and spawn. Resume continues a paused run. Reset restores the current controls and zeros counters, FPS min/max, and elapsed time.
- Choosing a preset loads that preset's start count, cap, speed 180, radius 22, multiplier 8, and seed 1, then resets the run. Toggles stay as the user left them.
- Changing a numeric control or seed resets the run with the new value. Toggles apply immediately and do not reset the run.
- Arena size defaults to 320×480 until the canvas reports a size. A reported size that is not finite or not larger than twice the radius keeps the default. `dt` is clamped to 0…0.05 seconds; a non-finite or non-positive `dt` is 0.
- The RNG is a signed 64-bit linear congruential generator: `rng = rng * 6364136223846793005 + 1` with wrapping overflow. The next unit interval value is `((rng as unsigned 64-bit) >> 33) / 4294967295`.
- Seeding places `count` balls. Ball `i` gets id `i` and palette index `i`. Position is `radius + unit * max(size - 2*radius, 1)` on each axis. Velocity is `(cos(angle), sin(angle)) * speed` with `angle = unit * 2π`.
- Each tick, every existing ball moves by `velocity * dt`. A left or top hit clamps the ball inside and makes that velocity component positive; a right or bottom hit clamps and makes it negative. A ball that hits any wall in that tick counts as one wall collision.
- A wall hit increments `hits`. If wall duplication is on and both `total created` and `active` are below the cap, the ball adds up to `multi` new balls. Each new ball gets the next id, palette index `(parent + 1) mod 8`, and velocity `normalize((-parent.vx + offset*speed, parent.vy + offset*speed)) * speed` where `offset = (unit - 0.5) * 0.35`. The clone is nudged by `-sign(velocity) * radius` and clamped inside the arena.
- At the cap, balls still bounce and collisions still count. No new balls spawn.
- When ball collisions are on, every pair of overlapping balls (distance > 0 and < sum of radii) is separated equally along the contact normal and exchanges velocity along that normal. Balls are then clamped inside the arena. A zero distance skips the pair.
- While idle, a size change reclamps existing balls and does not advance elapsed time. While idle or paused, ticks do not move balls, spawn, or advance elapsed time. The HUD keeps the last snapshot.
- While running, each frame the app ticks with `dt` and the arena width and height, then redraws. About four times a second it reports FPS and memory MB.
- FPS, min FPS, and max FPS come from the platform frame clock. A reported FPS that is not finite or not positive is stored as 0 and does not change min or max. Memory MB comes from the OS. When memory cannot be read, `memory` is negative and the HUD shows `home.metricsUnavailable`. Min and max FPS update only while running and only from a positive sample.
- A view updates only when a value it shows has changed. Controls, presets, and a metric whose number is unchanged stay as last drawn when another metric or the ball positions change.
- The Home screen shell does not re-render when ball positions, collision counts, or other HUD numbers change. On web, that shell is `Page`. The arena redraws from the latest ball snapshot, and the HUD updates only the metrics whose numbers changed.
- Colors are `ball1`…`ball8`. Trails and glow are drawing options only. Trails fade the previous frame; glow draws a halo around each ball.
- Reduce-motion does not freeze a running arena.

## Acceptance criteria

- AC-home-1: Home shows the app name as its title.
- AC-home-2 (ui): Home shows the five presets, the HUD labels, Start, Pause, Resume, and Reset.
- AC-home-3 (ui): Home has an entry point that opens Settings.
- AC-home-4: Light is the default benchmark and starts idle with Light's start count.
- AC-home-5: Start runs the sim; Pause freezes ball count and collisions; Resume continues the same run.
- AC-home-6: A wall hit below the cap increases active balls, total created, and wall collisions.
- AC-home-7: At the cap, wall hits still count and active balls stay at the cap.
- AC-home-8: Reset restores the current preset and zeros the counters.
- AC-home-9: Choosing another benchmark loads that preset.
- AC-home-10: After a running sample, the HUD shows FPS, min FPS, max FPS, and memory (or unavailable).
- AC-home-11: Changing maximum balls updates the cap and resets the run.
- AC-home-12: Turning wall duplication off stops new balls on wall hits.
- AC-home-13: While Home is idle, elapsed time stays at zero and the start ball count does not change.
- AC-home-14: While the arena is running, the Home screen shell does not re-render on ball ticks.

## Copy

- `home.openSettings`
- `home.arenaTitle`
- `home.presetsTitle`
- `home.controlsTitle`
- `home.benchmarkLight`
- `home.benchmarkMedium`
- `home.benchmarkHeavy`
- `home.benchmarkExtreme`
- `home.benchmarkStress`
- `home.start`
- `home.pause`
- `home.resume`
- `home.reset`
- `home.arena`
- `home.capReached`
- `home.initialBalls`
- `home.ballSpeed`
- `home.ballRadius`
- `home.maximumBalls`
- `home.duplicationMultiplier`
- `home.randomSeed`
- `home.ballTrails`
- `home.ballGlow`
- `home.ballCollisions`
- `home.wallDuplication`
- `home.metricsActiveBalls`
- `home.metricsTotalCreated`
- `home.metricsWallCollisions`
- `home.metricsFps`
- `home.metricsMaxFps`
- `home.metricsMinFps`
- `home.metricsMemory`
- `home.metricsElapsed`
- `home.metricsBenchmark`
- `home.metricsUnavailable`

## Platform notes

- iOS: large navigation title; the Settings entry is a gear button in the toolbar. Numeric controls are text fields. Toggles are switches. Presets are buttons. The arena is a SwiftUI `Canvas` driven by `TimelineView` only while running. FPS comes from the display link interval. Memory is the process resident size in MB.
- Android: top app bar with the app name; the Settings entry is a gear action in the app bar. Numeric controls are text fields. Toggles are switches. Presets are buttons. The arena is a Compose `Canvas` driven by `withFrameNanos` only while running. FPS comes from frame intervals. Memory is the process PSS in MB.
- Web: the site header shows the app name as a link to Home. Home uses `<Page width="full">` and starts with `home.arenaTitle`. Settings is a gear link in that header. Numeric controls are number inputs. Toggles are checkboxes. Presets are buttons. The arena is a `<canvas>` driven by `requestAnimationFrame` only while running. The canvas fills a landscape frame (`aspect-video`) so a wide window does not stretch the 320×480 default into a tall portrait. On a wide window the arena and controls sit side by side; below `md` they stack in the same order as the other platforms. Presets and the HUD follow that row. FPS comes from animation-frame intervals. Memory is `performance.memory.usedJSHeapSize` in MB when the browser exposes it; otherwise the HUD shows `home.metricsUnavailable`.
- `home.title` is not on iOS or Android: those platforms show the app name in native navigation chrome. Web shows the app name in the site header.

## Test IDs

- `home.openSettings`: the Settings entry point.
- `home.benchmark`: the preset buttons.
- `home.controls`: the controls panel.
- `home.arena`: the arena canvas.
- `home.hud`: the metrics readout.
- `home.start`: Start.
- `home.pause`: Pause.
- `home.resume`: Resume.
- `home.reset`: Reset.
- `home.initialBalls`: initial balls field.
- `home.ballSpeed`: ball speed field.
- `home.ballRadius`: ball radius field.
- `home.maximumBalls`: maximum balls field.
- `home.duplicationMultiplier`: duplication multiplier field.
- `home.randomSeed`: random seed field.
- `home.ballTrails`: ball trails toggle.
- `home.ballGlow`: ball glow toggle.
- `home.ballCollisions`: ball collisions toggle.
- `home.wallDuplication`: wall duplication toggle.
- `home.metrics.activeBalls`: active ball count.
- `home.metrics.totalCreated`: total balls created.
- `home.metrics.wallCollisions`: wall collision count.
- `home.metrics.fps`: current FPS.
- `home.metrics.maxFps`: maximum FPS.
- `home.metrics.minFps`: minimum FPS.
- `home.metrics.memory`: memory in MB, or unavailable.
- `home.metrics.elapsed`: elapsed seconds.
- `home.metrics.benchmark`: current benchmark name.
- `home.capReached`: shown when the active count equals the cap.
- `nav.menuToggle` (not on iOS, Android): leading hamburger that opens the compact web left drawer when there is a destination besides Home
- `nav.menu` (not on iOS, Android): the left drawer on compact viewports
- `nav.menuClose` (not on iOS, Android): closes the left drawer

## Assumptions and open questions

- Assumption: a wall hit adds up to the duplication multiplier in new balls.
- Assumption: preset numbers are caps. Start count stays at the Initial balls control unless a preset also sets it; every preset starts with 2.
- Assumption: last benchmark and controls are not stored across launches.
- Assumption: Home simulation lives in the shared Home store, matching `logic: shared`.
- AC-home-2 and AC-home-3 are `(ui)` criteria, so each platform covers them with a test that drives the real UI.
