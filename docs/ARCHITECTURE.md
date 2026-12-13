# AETHER Renderer — Architecture & OpenGL 2.1 Research (Milestone 0)

## 1. Target Platform & Toolchain Decisions

| Component | Version / Selection | Rationale |
|---|---|---|
| **Minecraft** | `1.8.9` | Target specification |
| **Forge** | `1.8.9-11.15.1.2318-1.8.9` | Final recommended stable build of the Forge `11.15.1.x` line with mature `GlStateManager`, `OpenGlHelper`, and client render hooks |
| **MCP Mappings** | `de.oceanlabs.mcp:mcp_stable:22-1.8.9` | Standard canonical mapping set for 1.8.9 (`EntityRenderer`, `RenderGlobal`, `ActiveRenderInfo`, `Framebuffer`) |
| **Java Target** | Java 8 (`1.8` bytecode) | Native JVM target of Minecraft 1.8.9 and Forge `11.15.1.2318` |
| **Build Tool** | Gradle `8.8` + `gg.essential.loom` `1.6.21` | Modern drop-in replacement for legacy ForgeGradle 2.1 whose original `export.mcpbot.bspk.rs` and HTTP Maven endpoints are defunct; compiles strictly to Java 8 bytecode via Gradle Java Toolchains |
| **GUI Layer** | Vanilla `GuiScreen` + Custom OpenGL 1.1/2.1 drawing | Minecraft 1.8.9 bundles **LWJGL 2** (`2.9.4`). Modern NanoVG bindings rely on LWJGL 3 natives and conflict at runtime with LWJGL 2 symbols/native libraries |
| **OptiFine** | Not required, zero API usage | Standalone compatibility with vanilla Forge and low-end drivers |

---

## 2. OpenGL 2.1 / GLSL 1.20 Constraints & Fallback Strategy

Target hardware includes legacy Intel HD Graphics (Ironlake / Sandy Bridge / Ivy Bridge / Bay Trail), older Radeon HD 4000–6000 series, and GeForce 8000–400 series GPUs. These GPUs only guarantee **OpenGL 2.1** and **GLSL `#version 120`**.

### Hard Constraints on OpenGL 2.1 / GLSL 1.20
1. **No modern GLSL syntax**: No `in`/`out` qualifiers (use `attribute` and `varying`), no `layout(location=...)`, no `texture()` (use `texture2D()`), no `gl_FragData` layout outputs (use `gl_FragColor`), no bitwise operators (`&`, `|`, `<<`), no integer textures, no `texelFetch`.
2. **No Core FBOs in OpenGL 2.1**: Framebuffer Objects were standardized in OpenGL 3.0. On OpenGL 2.1 drivers they exist only via `GL_ARB_framebuffer_object` or `GL_EXT_framebuffer_object`, or may be absent on broken drivers.
3. **No guaranteed floating-point render targets (`RGBA16F`)**: Requires `GL_ARB_texture_float`. Without it, `GL_RGBA8` is used and shaders operate in LDR `[0, 1]` with soft-shoulder tone mapping instead of HDR bloom thresholds > 1.0.
4. **Vanilla Depth Buffer is a Renderbuffer**: `net.minecraft.client.shader.Framebuffer` attaches a `GL_RENDERBUFFER` (`depthBuffer`), which **cannot** be bound as a `sampler2D`. Sampling scene depth requires blitting depth into an AETHER-owned `GL_DEPTH_COMPONENT` texture (`GL_ARB_depth_texture` + `GL_EXT_framebuffer_blit` or `GL_ARB_framebuffer_object`).
5. **NPOT Textures**: Non-power-of-two FBO attachments require `GL_CLAMP_TO_EDGE` and `GL_LINEAR`/`GL_NEAREST` (mipmaps disabled) to avoid incomplete attachments or software fallback on Intel HD 2000/3000.

### Capability & Fallback Matrix

| Capability | Detection | Fallback When Unavailable |
|---|---|---|
| OpenGL 2.0 + GLSL 1.20 | `OpenGL20 && (GL_ARB_shading_language_100 || OpenGL21)` | Entire shader pipeline safely disabled; vanilla rendering untouched |
| FBO Support | `OpenGL30` -> `GL_ARB_framebuffer_object` -> `GL_EXT_framebuffer_object` | Post-processing & off-screen passes disabled; world-space additive/alpha overlays remain optional or disabled |
| Depth Texture Blit | `GL_ARB_depth_texture && (OpenGL30 || GL_ARB_framebuffer_object || GL_EXT_framebuffer_blit)` | SSAO, depth height fog, depth water tint/SSR, and depth-occluded god rays cleanly disabled with log notice |
| Float Color Buffer | `GL_ARB_texture_float` | Use `GL_RGBA8` color buffer with adapted luminance curve |
| VBOs | `OpenGL15 || GL_ARB_vertex_buffer_object` | Fallback to client vertex arrays / immediate mode quads for fullscreen & cloud passes |

---

## 3. Minecraft 1.8.9 Integration Points & Coremod Tradeoffs

### Chosen Safe Hook Architecture (No Invasive ASM/Mixin Coremod)
Modifying `EntityRenderer`, `RenderGlobal`, or `BlockModelRenderer` via ASM bytecode patching in 1.8.9 creates severe fragility and conflicts with performance mods (FastCraft, FoamFix, Patcher) and custom Forge `ISmartBlockModel` / `TESR` renderers.

Instead, AETHER integrates through standard Forge 1.8.9 client hooks:
- `FMLPreInitializationEvent` / `FMLInitializationEvent` / `FMLPostInitializationEvent`: Load `AetherConfig`, register `KeyBinding` (`K`), register `ForgeEventBridge`, attach `IResourceManagerReloadListener` to `IReloadableResourceManager`.
- `RenderWorldLastEvent` (`net.minecraftforge.client.event.RenderWorldLastEvent`):
  1. Executes **Directional Shadow Map Pass** (batches nearby terrain occluders and visible entities within `shadowDistance` into an off-screen light-space depth FBO).
  2. Executes **World-Space Visual Passes** before HUD rendering:
     - Procedural Sky / Stars / Celestial Glow overlay (`SkyEffect`)
     - Layered or Volumetric Clouds (`CloudEffect`)
     - Animated Water Surface Ripple / Reflection pass (`WaterEffect`)
     - Wind-Animated Nearby Foliage Cutout pass (`VegetationWindEffect`)
     - Pooled Weather & Sunbeam Dust/Spark Particles (`WeatherParticleEffect`)
  3. Captures `Minecraft.getMinecraft().getFramebuffer()` color + depth (via `glBlitFramebuffer` blit) into AETHER's `SceneFBO`.
  4. Runs **Screen-Space & Post-Processing Pipeline** (`RenderPipeline`) using reconstructed world positions from depth + inverse View-Projection matrix:
     - Directional Lighting & Atmospheric Color Grading (`AtmosphereLightingEffect`)
     - Lightweight Half-Res SSAO (`SsaoEffect`)
     - Directional Shadow Projection (`DirectionalShadowEffect` composite)
     - Screen-Space Crepuscular God Rays (`GodRaysEffect`)
     - Optional Bloom + Filmic/Reinhard Tone Mapping + Gamma + Vignette (`PostProcessEffect`)
  5. Composites final image back into `mc.getFramebuffer()` and restores every modified OpenGL state via `RenderStateGuard`.
- `EntityViewRenderEvent.FogColors` & `EntityViewRenderEvent.FogDensity`: Smooth time-of-day atmospheric fog tinting and density scaling while respecting underwater, lava, and blindness states.
- `TickEvent.RenderTickEvent` / `TickEvent.ClientTickEvent`: Measures real frame time (`System.nanoTime()`), updates `DynamicQualityController`, detects window resize / GUI scale changes, and resets state on `WorldEvent.Load` / `WorldEvent.Unload`.

### Documented Support Scope
- **Supported**: Vanilla opaque/cutout/translucent blocks, vanilla terrain water, vanilla entities & TileEntities, player first-person hand, weather, particles, GUI/HUD/inventory, and third-party Forge mods that render via standard `RenderWorldLastEvent`-compatible state.
- **Limitations without ASM Coremod**:
  - Terrain chunk VBOs already rendered by `RenderGlobal` cannot have their vertex positions mutated in-place; therefore, `VegetationWindEffect` renders a distance-culled wind-sway foliage pass using Minecraft's stitched `locationBlocksTexture` atlas rather than patching `BlockModelRenderer`.
  - Custom third-party `TileEntitySpecialRenderer` implementations that bind non-standard GL states without `GlStateManager` do not cast directional shadows unless listed as standard `TileEntity` bounding boxes.

---

## 4. Render Pass Order & State Isolation

Every frame follows a strict deterministic order:
1. `RenderThreadGuard.assertRenderThread()`
2. `FrameTimeMonitor.beginFrame()`
3. Check window resize (`mc.displayWidth` / `mc.displayHeight`) -> recreate FBOs if changed.
4. `RenderStateGuard.push()` -> save active FBO, viewport, shader program, active texture unit, blend, depth, cull, alpha, fog, color mask, matrices.
5. Capture `GL_MODELVIEW_MATRIX` and `GL_PROJECTION_MATRIX` via `WorldRenderHooks` and compute `invViewProj` in pre-allocated `float[16]` buffers.
6. Execute Shadow Map Pass (if enabled & supported).
7. Execute World-Space Passes (Sky, Clouds, Water, Vegetation, Particles) into `mc.getFramebuffer()`.
8. Blit `mc.getFramebuffer()` color + depth into AETHER `SceneFBO` (if FBO + shaders supported).
9. Execute Post/Lighting Passes via ping-pong FBOs (Atmosphere/Lighting/Shadows -> SSAO -> God Rays -> Bloom/ToneMap/Vignette).
10. Blit/Draw final output to `mc.getFramebuffer()`.
11. `RenderStateGuard.pop()` -> restore all GL state cleanly so Minecraft's GUI, inventory, and hotbar render identically to vanilla.
12. `FrameTimeMonitor.endFrame()` -> feed `DynamicQualityController`.
