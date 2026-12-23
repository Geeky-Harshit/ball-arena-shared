# Product

## In one sentence

Animator is a cross-platform ball-multiplication arena: colored balls bounce, duplicate on wall hits, and report live performance numbers while a developer tunes the load.

## Who it's for

Developers who want to see how an iOS device, an Android device, or a browser holds up as the number of moving balls grows.

## Features

| Feature | Spec | Summary |
|---|---|---|
| Home | [spec/features/home.md](spec/features/home.md) | Arena, run controls, sim settings, presets, and a live performance HUD |
| Settings | [spec/features/settings.md](spec/features/settings.md) | Appearance (System, Light, Dark) and app version |

## Platforms

| Platform | Built with | Minimum |
|---|---|---|
| iOS | SwiftUI | iOS 17 |
| Android | Kotlin, Jetpack Compose | Android 7.0 (API 24) |
| Web | React, TanStack Start | Safari 16.4, Chrome 111, Firefox 128 |

**Consistency:** `strict` in `contracts/app.json`. Same features, screens and behavior on every platform, with native controls.

## Glossary

Domain terms, defined once. Code uses these exact names on every platform.

| Term | Meaning |
|---|---|
| Arena | The rectangular play area where balls move and bounce |
| Ball | A colored circle with a position, velocity, radius, and palette index |
| Wall collision | A ball touching an arena edge, which reverses that axis and may duplicate the ball |
| Benchmark | A named load preset: Light, Medium, Heavy, Extreme, or Stress |
| Cap | The maximum number of active balls |
| Multiplier | How many new balls a wall hit may add |
| HUD | The on-screen readout of simulation counters and device meters |

## Out of scope

- Gravity
- Sound
- Saved run history
- A backend
