package com.aether.effects.vegetation;

import com.aether.config.AetherConfig;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;
import com.aether.effects.AetherEffect;
import com.aether.shader.ShaderProgram;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * Vertex-shader wind animation for nearby foliage (grass, flowers, leaves, vines)
 * using Minecraft's stitched terrain texture atlas with alpha cutout boundaries.
 */
public final class VegetationWindEffect extends AetherEffect {

    private static final int MAX_FOLIAGE_ENTRIES = 3600;

    private ShaderProgram vegShader;
    // Stride 10 floats: x, y, z, amp, freq, isCrossPlant, uMin, uMax, vMin, vMax
    private final float[] foliageData = new float[MAX_FOLIAGE_ENTRIES * 10];
    private final float[] foliageColors = new float[MAX_FOLIAGE_ENTRIES * 3];
    private int foliageCount = 0;
    private double lastScanX = Double.NaN;
    private double lastScanY = Double.NaN;
    private double lastScanZ = Double.NaN;
    private int frameTick = 0;
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

    @Override
    public String getId() {
        return "vegetation";
    }

    @Override
    public String getDisplayName() {
        return "Vegetation Wind";
    }

    @Override
    public boolean isSupported(RenderCapabilities capabilities) {
        if (capabilities.getReport() == null || !capabilities.getReport().openGl20) {
            setDisableReason("Requires OpenGL 2.0 / GLSL 1.20");
            return false;
        }
        setDisableReason(null);
        return true;
    }

    @Override
    public boolean isEnabled(AetherConfig config) {
        return config.vegetationWindEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        vegShader = ctx.shaderCache.getOrLoad("vegetation_wind", "shaders/vegetation_wind.vsh", "shaders/vegetation_wind.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (vegShader == null || !vegShader.isValid() || ctx.mc.theWorld == null) {
            return;
        }

        rebuildFoliageCacheIfNeeded(ctx);
        if (foliageCount == 0) {
            return;
        }

        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        ctx.mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);

        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.disableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-0.6f, -0.6f);

        vegShader.bind();
        double camX = ctx.worldHooks.cameraX;
        double camY = ctx.worldHooks.cameraY;
        double camZ = ctx.worldHooks.cameraZ;

        ctx.uniforms.setInt(vegShader.getUniformLocation("uTexture"), 0);
        ctx.uniforms.setVec3(vegShader.getUniformLocation("uCameraPos"), (float) camX, (float) camY, (float) camZ);
        ctx.uniforms.setFloat(vegShader.getUniformLocation("uTime"), ctx.worldHooks.elapsedSeconds);
        ctx.uniforms.setFloat(vegShader.getUniformLocation("uWindStrength"), ctx.config.windStrength);
        ctx.uniforms.setFloat(vegShader.getUniformLocation("uWindSpeed"), ctx.config.windSpeed);
        ctx.uniforms.setFloat(vegShader.getUniformLocation("uDayFactor"), ctx.worldHooks.dayFactor);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);

        for (int i = 0; i < foliageCount; i++) {
            int d = i * 10;
            int c = i * 3;
            double x = foliageData[d] - camX;
            double y = foliageData[d + 1] - camY;
            double z = foliageData[d + 2] - camZ;
            float amp = foliageData[d + 3];
            float freq = foliageData[d + 4];
            float isCross = foliageData[d + 5];
            float u0 = foliageData[d + 6];
            float u1 = foliageData[d + 7];
            float v0 = foliageData[d + 8];
            float v1 = foliageData[d + 9];

            float r = foliageColors[c];
            float g = foliageColors[c + 1];
            float b = foliageColors[c + 2];

            if (isCross > 0.5f) {
                emitCrossPlant(wr, x, y, z, amp, freq, u0, u1, v0, v1, r, g, b);
            } else {
                emitLeafCanopyFace(wr, x, y, z, amp, freq, u0, u1, v0, v1, r, g, b);
            }
        }

        tess.draw();
        ShaderProgram.unbind();

        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
    }

    private static void emitCrossPlant(WorldRenderer wr, double x, double y, double z,
                                       float amp, float freq, float u0, float u1, float v0, float v1,
                                       float r, float g, float b) {
        double x0 = x + 0.15, x1 = x + 0.85;
        double z0 = z + 0.15, z1 = z + 0.85;
        double y0 = y, y1 = y + 0.90;

        wr.pos(x0, y0, z0).tex(u0, v1).color(r, g, b, 1f).normal(amp, 0.0f, freq).endVertex();
        wr.pos(x0, y1, z0).tex(u0, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, y1, z1).tex(u1, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, y0, z1).tex(u1, v1).color(r, g, b, 1f).normal(amp, 0.0f, freq).endVertex();

        wr.pos(x0, y0, z1).tex(u0, v1).color(r, g, b, 1f).normal(amp, 0.0f, freq).endVertex();
        wr.pos(x0, y1, z1).tex(u0, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, y1, z0).tex(u1, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, y0, z0).tex(u1, v1).color(r, g, b, 1f).normal(amp, 0.0f, freq).endVertex();
    }

    private static void emitLeafCanopyFace(WorldRenderer wr, double x, double y, double z,
                                           float amp, float freq, float u0, float u1, float v0, float v1,
                                           float r, float g, float b) {
        double yBot = y - 0.01;
        double yTop = y + 1.01;
        double x0 = x - 0.01, x1 = x + 1.01;
        double z0 = z - 0.01, z1 = z + 1.01;

        // Top
        wr.pos(x0, yTop, z0).tex(u0, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x0, yTop, z1).tex(u0, v1).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, yTop, z1).tex(u1, v1).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, yTop, z0).tex(u1, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();

        // Bottom overhang
        wr.pos(x0, yBot, z0).tex(u0, v0).color(r * 0.78f, g * 0.78f, b * 0.78f, 1f).normal(amp, 0.65f, freq).endVertex();
        wr.pos(x1, yBot, z0).tex(u1, v0).color(r * 0.78f, g * 0.78f, b * 0.78f, 1f).normal(amp, 0.65f, freq).endVertex();
        wr.pos(x1, yBot, z1).tex(u1, v1).color(r * 0.78f, g * 0.78f, b * 0.78f, 1f).normal(amp, 0.65f, freq).endVertex();
        wr.pos(x0, yBot, z1).tex(u0, v1).color(r * 0.78f, g * 0.78f, b * 0.78f, 1f).normal(amp, 0.65f, freq).endVertex();

        // North (-Z)
        wr.pos(x0, yBot, z0).tex(u0, v1).color(r * 0.88f, g * 0.88f, b * 0.88f, 1f).normal(amp, 0.70f, freq).endVertex();
        wr.pos(x0, yTop, z0).tex(u0, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, yTop, z0).tex(u1, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, yBot, z0).tex(u1, v1).color(r * 0.88f, g * 0.88f, b * 0.88f, 1f).normal(amp, 0.70f, freq).endVertex();

        // South (+Z)
        wr.pos(x1, yBot, z1).tex(u0, v1).color(r * 0.88f, g * 0.88f, b * 0.88f, 1f).normal(amp, 0.70f, freq).endVertex();
        wr.pos(x1, yTop, z1).tex(u0, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x0, yTop, z1).tex(u1, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x0, yBot, z1).tex(u1, v1).color(r * 0.88f, g * 0.88f, b * 0.88f, 1f).normal(amp, 0.70f, freq).endVertex();

        // West (-X)
        wr.pos(x0, yBot, z1).tex(u0, v1).color(r * 0.85f, g * 0.85f, b * 0.85f, 1f).normal(amp, 0.70f, freq).endVertex();
        wr.pos(x0, yTop, z1).tex(u0, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x0, yTop, z0).tex(u1, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x0, yBot, z0).tex(u1, v1).color(r * 0.85f, g * 0.85f, b * 0.85f, 1f).normal(amp, 0.70f, freq).endVertex();

        // East (+X)
        wr.pos(x1, yBot, z0).tex(u0, v1).color(r * 0.85f, g * 0.85f, b * 0.85f, 1f).normal(amp, 0.70f, freq).endVertex();
        wr.pos(x1, yTop, z0).tex(u0, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, yTop, z1).tex(u1, v0).color(r, g, b, 1f).normal(amp, 1.0f, freq).endVertex();
        wr.pos(x1, yBot, z1).tex(u1, v1).color(r * 0.85f, g * 0.85f, b * 0.85f, 1f).normal(amp, 0.70f, freq).endVertex();
    }

    private void rebuildFoliageCacheIfNeeded(RenderContext ctx) {
        frameTick++;
        double camX = ctx.worldHooks.cameraX;
        double camY = ctx.worldHooks.cameraY;
        double camZ = ctx.worldHooks.cameraZ;
        double dx = camX - lastScanX;
        double dy = camY - lastScanY;
        double dz = camZ - lastScanZ;

        if (!Double.isNaN(lastScanX) && (dx * dx + dy * dy + dz * dz) < 5.0 && (frameTick % 24) != 0) {
            return;
        }

        lastScanX = camX;
        lastScanY = camY;
        lastScanZ = camZ;
        foliageCount = 0;

        int radius = 22;
        int minX = (int) Math.floor(camX) - radius;
        int maxX = (int) Math.floor(camX) + radius;
        int minY = Math.max(1, (int) Math.floor(camY) - 8);
        int maxY = Math.min(254, (int) Math.floor(camY) + 16);
        int minZ = (int) Math.floor(camZ) - radius;
        int maxZ = (int) Math.floor(camZ) + radius;

        for (int x = minX; x <= maxX && foliageCount < MAX_FOLIAGE_ENTRIES; x++) {
            for (int z = minZ; z <= maxZ && foliageCount < MAX_FOLIAGE_ENTRIES; z++) {
                for (int y = minY; y <= maxY && foliageCount < MAX_FOLIAGE_ENTRIES; y++) {
                    scratchPos.set(x, y, z);
                    if (!ctx.mc.theWorld.isBlockLoaded(scratchPos)) {
                        continue;
                    }
                    IBlockState state = ctx.mc.theWorld.getBlockState(scratchPos);
                    Block block = state.getBlock();

                    boolean isCross = false;
                    float amp = 0.0f;
                    float freq = 1.6f;

                    if (block instanceof BlockTallGrass || block instanceof BlockFlower) {
                        isCross = true;
                        amp = 0.155f;
                        freq = 2.3f;
                    } else if (block instanceof BlockDoublePlant) {
                        isCross = true;
                        amp = 0.19f;
                        freq = 1.9f;
                    } else if (block instanceof BlockLeaves) {
                        // Animate all outer / exposed leaf blocks (top, sides, or bottom overhang)
                        if (!hasExposedLeafFace(ctx, x, y, z)) {
                            continue;
                        }
                        scratchPos.set(x, y, z);
                        isCross = false;
                        amp = 0.105f;
                        freq = 1.65f;
                    } else if (block instanceof BlockVine) {
                        isCross = true;
                        amp = 0.11f;
                        freq = 1.75f;
                    } else {
                        continue;
                    }

                    TextureAtlasSprite sprite = ctx.mc.getBlockRendererDispatcher()
                            .getBlockModelShapes().getTexture(state);
                    if (sprite == null) {
                        continue;
                    }

                    int col = block.colorMultiplier(ctx.mc.theWorld, scratchPos);
                    float r = ((col >> 16) & 0xFF) / 255.0f;
                    float g = ((col >> 8) & 0xFF) / 255.0f;
                    float b = (col & 0xFF) / 255.0f;

                    int d = foliageCount * 10;
                    foliageData[d] = x;
                    foliageData[d + 1] = y;
                    foliageData[d + 2] = z;
                    foliageData[d + 3] = amp;
                    foliageData[d + 4] = freq;
                    foliageData[d + 5] = isCross ? 1.0f : 0.0f;
                    foliageData[d + 6] = sprite.getMinU();
                    foliageData[d + 7] = sprite.getMaxU();
                    foliageData[d + 8] = sprite.getMinV();
                    foliageData[d + 9] = sprite.getMaxV();

                    int c = foliageCount * 3;
                    foliageColors[c] = r;
                    foliageColors[c + 1] = g;
                    foliageColors[c + 2] = b;
                    foliageCount++;
                }
            }
        }
    }

    private boolean hasExposedLeafFace(RenderContext ctx, int x, int y, int z) {
        scratchPos.set(x, y + 1, z);
        if (ctx.mc.theWorld.isAirBlock(scratchPos)) return true;
        scratchPos.set(x, y - 1, z);
        if (ctx.mc.theWorld.isAirBlock(scratchPos)) return true;
        scratchPos.set(x + 1, y, z);
        if (ctx.mc.theWorld.isAirBlock(scratchPos)) return true;
        scratchPos.set(x - 1, y, z);
        if (ctx.mc.theWorld.isAirBlock(scratchPos)) return true;
        scratchPos.set(x, y, z + 1);
        if (ctx.mc.theWorld.isAirBlock(scratchPos)) return true;
        scratchPos.set(x, y, z - 1);
        return ctx.mc.theWorld.isAirBlock(scratchPos);
    }

    @Override
    protected void onDispose() {
        vegShader = null;
        foliageCount = 0;
        lastScanX = Double.NaN;
    }
}
