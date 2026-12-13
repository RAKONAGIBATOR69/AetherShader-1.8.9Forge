# AETHER Renderer — QA & Testing Matrix (Milestone 6)

## Important Verification Disclosure

- **Automated container environment note**: The build container used during source authoring does not bundle a JDK or Gradle/Minecraft Forge cache, so `gradle test`, `gradle build`, and live Minecraft client execution **must** be executed on GitHub Actions (`.github/workflows/build.yml`) or a local machine with JDK 8 + JDK 17 + Gradle 8.8.
- No runtime FPS numbers or live GPU driver benchmarks are claimed without actual execution.

---

## 1. Automated Unit Tests (`gradle test`)

| Test Suite | Coverage |
|---|---|
| `MatrixMathTest` | 4x4 column-major multiplication, Laplace inversion accuracy, singular matrix safety |
| `TimeOfDayMathTest` | Noon/midnight solar direction vectors, twilight weight, storm fog desaturation |
| `QualityProfileTest` | `POTATO` / `HIGH` preset guarantees, shadow resolution sanitization |
| `DynamicQualityControllerTest` | Sustained over-budget downgrade, hysteresis deadzone, cooldown anti-oscillation |
| `FrameTimeMonitorTest` | Smoothed FPS, 1% low calculation, reset behavior |
| `GlslShaderSyntaxTest` | Validates all `.vsh` and `.fsh` assets strictly conform to `#version 120` (OpenGL 2.1) |

---

## 2. Live Forge 1.8.9 Verification Checklist (14 Required Scenarios)

1. **JDK 8 Bytecode Compilation**: `gradle build` produces Java 8 classfiles (major version 52) via `java.toolchain`.
2. **Forge 1.8.9 Client Launch**: `gradle runClient` boots to main menu and loads a Singleplayer world with `AetherMod` active.
3. **Standalone Without OptiFine**: Verify mod operates cleanly with only Forge `11.15.1.2318` installed.
4. **Missing Optional GL Extensions**: Test on legacy Intel HD / software GL or simulated capability flags (`depthCopySupported = false`, `floatTextureSupported = false`): SSAO, god rays, and shadows disable cleanly with logged reason; game does not crash.
5. **Master & Per-Effect Toggles**: Toggle `AETHER: OFF` and every individual effect toggle in `AetherGuiScreen`; verify instant visual and timing response.
6. **World Unload / Dimension Switch Leak Check**: Enter/leave worlds and Nether/End 5+ times; check **Performance & GPU -> Tracked GL Handles** does not grow monotonically.
7. **Window Resize & Fullscreen Toggle**: Resize window and press `F11`; check FBOs recreate cleanly with zero `0x8CD6` incomplete errors in `latest.log`.
8. **GUI / Inventory State Isolation**: Open Inventory (`E`), Pause Menu (`Esc`), Chat (`T`), and AETHER GUI (`K`); confirm text, hotbar items, and player paperdoll render identically to vanilla.
9. **Cutout & Transparent Blocks**: Inspect oak/birch leaves, tall grass, flowers, glass, stained glass, and ice; verify clean alpha edges without z-fighting.
10. **Water, Rain, Snow, Particles, Entities**: Confirm vanilla particles, dropped items, mobs, rain/snow, and water transparency remain visible.
11. **Vanilla Baseline Comparison**: Record baseline frame time (`ms`) and FPS with `AETHER: OFF` on the test scene.
12. **Standard Test Scene**: Forest + river/lake biome, clear noon sun, midnight, rainstorm, snowy taiga, and active particles.
13. **Overhead Measurement**: Record smoothed FPS, 1% low, and `AETHER +ms` overhead across `POTATO`, `LOW`, `BALANCED`, and `HIGH` on the identical test scene.
14. **GPU Capability Logging**: Inspect `logs/latest.log` for `[AETHER] === AETHER GPU Capability Report ===` containing GPU renderer, OpenGL/GLSL version, FBO backend, and any GLSL compile logs.
