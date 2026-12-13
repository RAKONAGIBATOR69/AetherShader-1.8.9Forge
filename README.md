# AETHER Renderer (Minecraft Forge 1.8.9)

Lightweight, modular **OpenGL 2.1 / GLSL 1.20** graphics engine for **Minecraft Java Edition 1.8.9** (`Forge 11.15.1.2318`), engineered from the ground up for weak PCs, legacy Intel HD Graphics, and older GPUs — with **zero OptiFine dependency**.

---

## Key Features

- **Hardware-First OpenGL 2.1 / GLSL 1.20 Core**:
  - Automatic runtime probing of `Core GL30`, `ARB_framebuffer_object`, `EXT_framebuffer_object`, `ARB_depth_texture`, `EXT_framebuffer_blit`, `ARB_texture_float`, and `VBO`s.
  - Graceful per-effect fallbacks and explicit disable reasons logged and shown in the Diagnostics tab when optional GL extensions are absent.
  - Zero per-frame Java heap allocations in matrix math, uniforms, particle pools, and frame-time ring buffers.
  - Strict `RenderStateGuard` + `RenderThreadGuard` + `RenderResourceManager` preventing GL state pollution or handle leaks across world unloads, window resizes, and resource reloads.
- **Modular Graphics Systems**:
  - **Lighting & Atmosphere**: Time-of-day color curves (dawn, day, twilight, night), soft wrap directional lighting, half-res golden-angle SSAO, radial sun/moon god rays, distance + height fog.
  - **Directional Shadows**: Single-cascade `256 / 512 / 1024 / 2048` depth shadow map with 1-tap or 4-tap PCF, slope bias, and distance-culled terrain/entity casters.
  - **Sky & Clouds**: Procedural Rayleigh/Mie sky dome, sun/moon glow, twinkling night stars, drifting analytical clouds, and optional multi-slice clouds on `High`.
  - **Water**: World-locked animated wave ripples, Fresnel sky reflection, specular sun glint, and biome water tinting.
  - **Vegetation Wind**: Vertex-shader wind displacement with world-space pseudo-random phase, per-plant amplitude/frequency, and strict alpha-cutout preservation.
  - **Particles & Weather**: Pre-allocated 800-slot particle pool for sunbeam dust motes, wind-angled rain/snow streaks, and night sparks.
  - **Post-Processing**: Optional 2-pass separable half-res bloom, soft-shoulder tone mapping, saturation/contrast/gamma grading, and vignette.
- **Performance Profiles & Dynamic Quality**:
  - Presets: **Potato**, **Low** (safe default), **Balanced**, **High**, plus full **Custom** overrides.
  - Optional **Dynamic Quality Controller** with EMA smoothing, hysteresis thresholds, and cooldown timers.
- **Minimalist In-Game Settings GUI**:
  - Press **`K`** in-game (configurable in Controls) or open **Mods -> AETHER Renderer -> Config**.
  - Built natively on Minecraft `GuiScreen` + OpenGL (avoids LWJGL 3 / NanoVG native conflicts with Minecraft 1.8.9's LWJGL 2).

---

## Build & GitHub CI Setup

### Toolchain
- **Minecraft**: `1.8.9`
- **Forge**: `1.8.9-11.15.1.2318-1.8.9`
- **MCP Mappings**: `de.oceanlabs.mcp:mcp_stable:22-1.8.9`
- **Target Bytecode**: **Java 8** (`1.8`)
- **Gradle Plugin**: `gg.essential.loom` `1.6.21` + Gradle `8.8` *(Gradle runs on JDK 17; Java 8 toolchain compiles and tests the mod bytecode)*

### Pushing to GitHub & Building Automatically
This repository includes `.github/workflows/build.yml`. When you push to `main` or `master` (or open a Pull Request):
1. GitHub Actions installs **Temurin JDK 8** and **Temurin JDK 17** + **Gradle 8.8**.
2. Runs `gradle clean test build --no-daemon --stacktrace`.
3. Uploads JUnit test reports (`build/reports/tests/`) and the compiled Forge 1.8.9 JAR (`build/libs/aether-renderer-1.8.9-1.0.0.jar`).

### Building Locally
Prerequisites:
- **JDK 8** (e.g., Eclipse Temurin 8) installed and detectable by Gradle Java Toolchains
- **JDK 17** installed to run Gradle `8.8`
- **Gradle 8.8** installed (`gradle --version`)

```bash
# 1. Run unit tests (matrix math, time-of-day curves, profiles, dynamic quality, GLSL 1.20 validator)
gradle test

# 2. Build and reobfuscate the Forge 1.8.9 mod JAR
gradle build

# 3. Launch Minecraft 1.8.9 client for live testing
gradle runClient
```

Optional: generate the local Gradle wrapper once if you prefer `./gradlew`:
```bash
gradle wrapper --gradle-version 8.8
./gradlew build
```

---

## Installing the Built Mod

1. Install **Minecraft Forge 1.8.9 (`11.15.1.2318`)**.
2. Copy `build/libs/aether-renderer-1.8.9-1.0.0.jar` into `.minecraft/mods/`.
3. Launch Minecraft 1.8.9 (OptiFine is **not** needed).
4. Press **`K`** in a world to open the AETHER Renderer settings menu and verify your GPU info in the **Performance & GPU** tab.

---

## Architecture & Testing Docs
- Architecture, OpenGL 2.1 fallback matrix, and Forge hook limitations: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- 14-point QA matrix & benchmark methodology: [`docs/TESTING_MATRIX.md`](docs/TESTING_MATRIX.md)
