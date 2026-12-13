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

## Installing the Mod (Standalone Forge 1.8.9)

1. Install **Minecraft Forge 1.8.9 (`11.15.1.2318`)**.
2. Download `aether-renderer-1.8.9-1.0.0.jar` from **GitHub Releases** and place it directly into `.minecraft/mods/`.
3. **No OptiFine and no external shaderpacks are required** — all shaders, shadows, volumetric clouds, sky, water reflections, and particles are built directly into the Forge mod. *(If OptiFine happens to be installed with its own shaders turned OFF, AETHER runs alongside OptiFine's FPS tweaks; if a third-party OptiFine shaderpack is activated, AETHER automatically yields to prevent conflicts.)*
4. Launch Minecraft 1.8.9 and press **`K`** in a world to configure profiles (`Potato`, `Low`, `Balanced`, `High`), individual effects, and GPU diagnostics.
5. Built-in mod features:
   - **Expanded Shadows**: Terrain blocks (via `blocksLight()`), leaves, slabs, fences, crops, entities, and tile entities (chests, signs, banners) with Bayer-rotated 4-tap PCF.
   - **Custom Sky, 3D Volumetric Clouds & Anti-Banding**: Bayer-jittered 3D raymarched clouds with sun silver-lining and early ray exit, night aurora, 4x4 ordered dithering, and seamless horizon-fog blending.
   - **Leaf-Filtered Sun/Moon Rays & Sun Lens Flare**: Jittered radial shafts piercing tree canopies, soft 5-tap occluded sun glare + optical bokeh ghosts.
   - **Animated Water, Wind & Falling Leaf Particles**: World-locked Fresnel water reflections/sparkles, traveling meadow/forest wind gusts on grass & outer leaf crowns, rain puddle sheen, and biome-tinted falling leaf particles.

---

## Architecture & Testing Docs
- Architecture, OpenGL 2.1 fallback matrix, and Forge hook limitations: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- 14-point QA matrix & benchmark methodology: [`docs/TESTING_MATRIX.md`](docs/TESTING_MATRIX.md)
