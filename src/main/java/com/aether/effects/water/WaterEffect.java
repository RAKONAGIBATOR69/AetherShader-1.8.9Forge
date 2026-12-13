package com.aether.effects.water;

import com.aether.config.AetherConfig;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;
import com.aether.effects.AetherEffect;
import com.aether.shader.ShaderProgram;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

/**
 * Animated water surface shader overlay with dual-wave normal ripples, biome tinting,
 * and optional sky Fresnel reflections. Uses throttled caching so chunk scanning never spikes FPS.
 */
public final class WaterEffect extends AetherEffect {

    private static final int MAX_WATER_QUADS = 3600;

    private ShaderProgram waterShader;
    private final float[] waterQuads = new float[MAX_WATER_QUADS * 6]; // x, y, z, r, g, b
    private int waterQuadCount = 0;
    private double lastScanX = Double.NaN;
    private double lastScanY = Double.NaN;
    private double lastScanZ = Double.NaN;
    private int frameTick = 0;
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

    @Override
    public String getId() {
        return "water";
    }

    @Override
    public String getDisplayName() {
        return "Animated Water";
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
        return config.waterEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        waterShader = ctx.shaderCache.getOrLoad("water", "shaders/water.vsh", "shaders/water.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (waterShader == null || !waterShader.isValid() || ctx.mc.theWorld == null) {
            return;
        }

        rebuildWaterCacheIfNeeded(ctx);
        if (waterQuadCount == 0) {
            return;
        }

        GlStateManager.enableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-1.0f, -1.0f);

        waterShader.bind();
        double camX = ctx.worldHooks.cameraX;
        double camY = ctx.worldHooks.cameraY;
        double camZ = ctx.worldHooks.cameraZ;

        ctx.uniforms.setVec3(waterShader.getUniformLocation("uCameraPos"), (float) camX, (float) camY, (float) camZ);
        ctx.uniforms.setVec3(waterShader.getUniformLocation("uSunDir"), ctx.worldHooks.sunDirection);
        ctx.uniforms.setVec3(waterShader.getUniformLocation("uFogColor"), ctx.worldHooks.fogColor);
        ctx.uniforms.setFloat(waterShader.getUniformLocation("uTime"), ctx.worldHooks.elapsedSeconds);
        ctx.uniforms.setFloat(waterShader.getUniformLocation("uWaveStrength"), ctx.config.waterWaveStrength);
        ctx.uniforms.setFloat(waterShader.getUniformLocation("uDayFactor"), ctx.worldHooks.dayFactor);
        ctx.uniforms.setInt(waterShader.getUniformLocation("uEnableReflection"), ctx.config.waterReflectionsEnabled ? 1 : 0);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        for (int i = 0; i < waterQuadCount; i++) {
            int base = i * 6;
            double x = waterQuads[base] - camX;
            double y = waterQuads[base + 1] - camY;
            double z = waterQuads[base + 2] - camZ;
            float r = waterQuads[base + 3];
            float g = waterQuads[base + 4];
            float b = waterQuads[base + 5];

            wr.pos(x,       y, z      ).color(r, g, b, 1.0f).endVertex();
            wr.pos(x,       y, z + 1.0).color(r, g, b, 1.0f).endVertex();
            wr.pos(x + 1.0, y, z + 1.0).color(r, g, b, 1.0f).endVertex();
            wr.pos(x + 1.0, y, z      ).color(r, g, b, 1.0f).endVertex();
        }

        tess.draw();
        ShaderProgram.unbind();

        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        GlStateManager.depthMask(true);
    }

    private void rebuildWaterCacheIfNeeded(RenderContext ctx) {
        frameTick++;
        double camX = ctx.worldHooks.cameraX;
        double camY = ctx.worldHooks.cameraY;
        double camZ = ctx.worldHooks.cameraZ;
        double dx = camX - lastScanX;
        double dy = camY - lastScanY;
        double dz = camZ - lastScanZ;

        if (!Double.isNaN(lastScanX) && (dx * dx + dy * dy + dz * dz) < 4.0 && (frameTick % 20) != 0) {
            return;
        }

        lastScanX = camX;
        lastScanY = camY;
        lastScanZ = camZ;
        waterQuadCount = 0;

        int radius = ctx.config.waterReflectionsEnabled ? 32 : 24;
        int minX = (int) Math.floor(camX) - radius;
        int maxX = (int) Math.floor(camX) + radius;
        int minZ = (int) Math.floor(camZ) - radius;
        int maxZ = (int) Math.floor(camZ) + radius;
        int minY = Math.max(1, (int) Math.floor(camY) - 18);
        int maxY = Math.min(254, (int) Math.floor(camY) + 10);

        for (int x = minX; x <= maxX && waterQuadCount < MAX_WATER_QUADS; x++) {
            for (int z = minZ; z <= maxZ && waterQuadCount < MAX_WATER_QUADS; z++) {
                int biomeColor = ctx.weather.getWaterColorMultiplier(ctx.mc.theWorld, x, z);
                float br = ((biomeColor >> 16) & 0xFF) / 255.0f;
                float bg = ((biomeColor >> 8) & 0xFF) / 255.0f;
                float bb = (biomeColor & 0xFF) / 255.0f;

                for (int y = maxY; y >= minY && waterQuadCount < MAX_WATER_QUADS; y--) {
                    scratchPos.set(x, y, z);
                    if (!ctx.mc.theWorld.isBlockLoaded(scratchPos)) {
                        continue;
                    }
                    Block block = ctx.mc.theWorld.getBlockState(scratchPos).getBlock();
                    if (block.getMaterial() != Material.water) {
                        continue;
                    }
                    scratchPos.set(x, y + 1, z);
                    Block above = ctx.mc.theWorld.getBlockState(scratchPos).getBlock();
                    if (above.getMaterial() == Material.water || above.isOpaqueCube()) {
                        continue;
                    }
                    int base = waterQuadCount * 6;
                    waterQuads[base] = x;
                    waterQuads[base + 1] = y + 0.895f;
                    waterQuads[base + 2] = z;
                    waterQuads[base + 3] = br;
                    waterQuads[base + 4] = bg;
                    waterQuads[base + 5] = bb;
                    waterQuadCount++;
                }
            }
        }
    }

    @Override
    protected void onDispose() {
        waterShader = null;
        waterQuadCount = 0;
        lastScanX = Double.NaN;
    }
}
