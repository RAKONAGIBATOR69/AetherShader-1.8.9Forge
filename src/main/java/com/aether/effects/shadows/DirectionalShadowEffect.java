package com.aether.effects.shadows;

import com.aether.config.AetherConfig;
import com.aether.core.FramebufferManager;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;
import com.aether.effects.AetherEffect;
import com.aether.performance.GpuCapabilityReport;
import com.aether.shader.ShaderProgram;
import com.aether.util.MatrixMath;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Single-cascade directional shadow map pass using an off-screen depth FBO.
 * Collects distance-culled terrain occluders (throttled rebuild) and dynamic entities.
 */
public final class DirectionalShadowEffect extends AetherEffect {

    private static final int MAX_TERRAIN_BOXES = 6400;

    private ShaderProgram shadowShader;
    private final float[] lightView = new float[16];
    private final float[] lightProj = new float[16];

    // Pre-allocated flat ring of terrain AABB mins/maxs in world coords to avoid GC
    private final float[] terrainBoxes = new float[MAX_TERRAIN_BOXES * 6];
    private int terrainBoxCount = 0;
    private double lastScanX = Double.NaN;
    private double lastScanY = Double.NaN;
    private double lastScanZ = Double.NaN;
    private float lastScanRadius = -1.0f;
    private boolean lastFoliageFlag = false;
    private int frameCounter = 0;
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

    @Override
    public String getId() {
        return "shadows";
    }

    @Override
    public String getDisplayName() {
        return "Directional Shadows";
    }

    @Override
    public boolean isSupported(RenderCapabilities capabilities) {
        GpuCapabilityReport rep = capabilities.getReport();
        if (rep == null || !rep.canRunPostShaders()) {
            setDisableReason("Requires OpenGL 2.0 + FBO support");
            return false;
        }
        if (!rep.canSampleDepth()) {
            setDisableReason("Requires ARB_depth_texture + FBO blit");
            return false;
        }
        setDisableReason(null);
        return true;
    }

    @Override
    public boolean isEnabled(AetherConfig config) {
        return config.shadowsEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        shadowShader = ctx.shaderCache.getOrLoad("shadow_depth", "shaders/shadow_depth.vsh", "shaders/shadow_depth.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (shadowShader == null || !shadowShader.isValid()) {
            return;
        }
        if (ctx.worldHooks.dimensionId != 0 || ctx.worldHooks.rainStrength > 0.85f) {
            return;
        }
        FramebufferManager.RenderTarget shadowTarget = ctx.framebuffers.getShadowTarget();
        if (shadowTarget == null || !shadowTarget.valid) {
            return;
        }

        float[] sun = ctx.worldHooks.sunDirection;
        // Use moon direction at night if needed, or fade out near horizon
        float lx = sun[1] >= -0.05f ? sun[0] : -sun[0];
        float ly = Math.max(0.18f, sun[1] >= -0.05f ? sun[1] : -sun[1]);
        float lz = sun[1] >= -0.05f ? sun[2] : -sun[2];
        float len = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= len;
        ly /= len;
        lz /= len;

        float range = ctx.config.shadowDistance;
        // Build camera-relative light matrices
        MatrixMath.lookAt(lx * range, ly * range, lz * range, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, lightView);
        MatrixMath.ortho(-range, range, -range, range, 1.0f, range * 2.5f, lightProj);
        MatrixMath.multiply(lightProj, lightView, ctx.lightViewProj);

        rebuildTerrainCastersIfNeeded(ctx, Math.min(22.0f, range * 0.72f));

        ctx.capabilities.getFboBackend().bindFramebuffer(shadowTarget.fboId);
        GL11.glViewport(0, 0, shadowTarget.width, shadowTarget.height);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);

        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.enableCull();
        GlStateManager.cullFace(GL11.GL_FRONT); // Render backfaces into shadow map to reduce peter-panning
        GlStateManager.colorMask(false, false, false, false);

        shadowShader.bind();
        ctx.uniforms.setMatrix4(shadowShader.getUniformLocation("uLightViewProj"), ctx.lightViewProj);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);

        double camX = ctx.worldHooks.cameraX;
        double camY = ctx.worldHooks.cameraY;
        double camZ = ctx.worldHooks.cameraZ;

        for (int i = 0; i < terrainBoxCount; i++) {
            int base = i * 6;
            double x0 = terrainBoxes[base] - camX;
            double y0 = terrainBoxes[base + 1] - camY;
            double z0 = terrainBoxes[base + 2] - camZ;
            double x1 = terrainBoxes[base + 3] - camX;
            double y1 = terrainBoxes[base + 4] - camY;
            double z1 = terrainBoxes[base + 5] - camZ;
            emitBoxQuads(wr, x0, y0, z0, x1, y1, z1);
        }

        List<AxisAlignedBB> entities = ctx.entityIntegration.collectEntityShadowCasters(
                ctx.mc, camX, camY, camZ, range, ctx.partialTicks);
        for (int i = 0; i < entities.size(); i++) {
            AxisAlignedBB bb = entities.get(i);
            emitBoxQuads(wr, bb.minX, bb.minY, bb.minZ, bb.maxX, bb.maxY, bb.maxZ);
        }

        tess.draw();
        ShaderProgram.unbind();

        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.cullFace(GL11.GL_BACK);
        ctx.capabilities.getFboBackend().bindFramebuffer(ctx.mc.getFramebuffer().framebufferObject);
        GL11.glViewport(0, 0, ctx.displayWidth, ctx.displayHeight);

        ctx.shadowDepthTexId = shadowTarget.depthTexId;
        ctx.shadowsActiveThisFrame = true;
    }

    private void rebuildTerrainCastersIfNeeded(RenderContext ctx, float scanRadius) {
        frameCounter++;
        double camX = ctx.worldHooks.cameraX;
        double camY = ctx.worldHooks.cameraY;
        double camZ = ctx.worldHooks.cameraZ;

        double dx = camX - lastScanX;
        double dy = camY - lastScanY;
        double dz = camZ - lastScanZ;
        boolean moved = Double.isNaN(lastScanX) || (dx * dx + dy * dy + dz * dz) > 4.0;
        boolean configChanged = Math.abs(scanRadius - lastScanRadius) > 0.5f
                || ctx.config.foliageShadowsEnabled != lastFoliageFlag;

        if (!moved && !configChanged && (frameCounter % 12) != 0) {
            return;
        }

        lastScanX = camX;
        lastScanY = camY;
        lastScanZ = camZ;
        lastScanRadius = scanRadius;
        lastFoliageFlag = ctx.config.foliageShadowsEnabled;
        terrainBoxCount = 0;

        int r = Math.max(8, (int) scanRadius);
        int minX = (int) Math.floor(camX) - r;
        int maxX = (int) Math.floor(camX) + r;
        int minY = Math.max(0, (int) Math.floor(camY) - 10);
        int maxY = Math.min(254, (int) Math.floor(camY) + 18);
        int minZ = (int) Math.floor(camZ) - r;
        int maxZ = (int) Math.floor(camZ) + r;

        for (int x = minX; x <= maxX && terrainBoxCount < MAX_TERRAIN_BOXES; x++) {
            for (int z = minZ; z <= maxZ && terrainBoxCount < MAX_TERRAIN_BOXES; z++) {
                for (int y = maxY; y >= minY && terrainBoxCount < MAX_TERRAIN_BOXES; y--) {
                    scratchPos.set(x, y, z);
                    if (!ctx.mc.theWorld.isBlockLoaded(scratchPos)) {
                        continue;
                    }
                    IBlockState state = ctx.mc.theWorld.getBlockState(scratchPos);
                    Block block = state.getBlock();
                    if (!block.isOpaqueCube()) {
                        boolean lightBlocker = block.getMaterial().blocksLight() || block.getMaterial().isSolid();
                        if (!ctx.config.foliageShadowsEnabled && !lightBlocker) {
                            continue;
                        }
                        if (block.getMaterial().isLiquid() || block.isAir(ctx.mc.theWorld, scratchPos)) {
                            continue;
                        }
                    }
                    // Skip fully buried opaque blocks that have an opaque block directly above
                    scratchPos.set(x, y + 1, z);
                    if (block.isOpaqueCube() && ctx.mc.theWorld.getBlockState(scratchPos).getBlock().isOpaqueCube()) {
                        continue;
                    }
                    scratchPos.set(x, y, z);
                    block.setBlockBoundsBasedOnState(ctx.mc.theWorld, scratchPos);
                    float bx0 = (float) (x + block.getBlockBoundsMinX());
                    float by0 = (float) (y + block.getBlockBoundsMinY());
                    float bz0 = (float) (z + block.getBlockBoundsMinZ());
                    float bx1 = (float) (x + block.getBlockBoundsMaxX());
                    float by1 = (float) (y + block.getBlockBoundsMaxY());
                    float bz1 = (float) (z + block.getBlockBoundsMaxZ());
                    if (bx1 <= bx0 || by1 <= by0 || bz1 <= bz0) {
                        continue;
                    }
                    int base = terrainBoxCount * 6;
                    terrainBoxes[base] = bx0;
                    terrainBoxes[base + 1] = by0;
                    terrainBoxes[base + 2] = bz0;
                    terrainBoxes[base + 3] = bx1;
                    terrainBoxes[base + 4] = by1;
                    terrainBoxes[base + 5] = bz1;
                    terrainBoxCount++;
                }
            }
        }
    }

    private static void emitBoxQuads(WorldRenderer wr, double x0, double y0, double z0, double x1, double y1, double z1) {
        // Top (+Y)
        wr.pos(x0, y1, z0).endVertex();
        wr.pos(x0, y1, z1).endVertex();
        wr.pos(x1, y1, z1).endVertex();
        wr.pos(x1, y1, z0).endVertex();
        // Bottom (-Y)
        wr.pos(x0, y0, z0).endVertex();
        wr.pos(x1, y0, z0).endVertex();
        wr.pos(x1, y0, z1).endVertex();
        wr.pos(x0, y0, z1).endVertex();
        // North (-Z)
        wr.pos(x0, y0, z0).endVertex();
        wr.pos(x0, y1, z0).endVertex();
        wr.pos(x1, y1, z0).endVertex();
        wr.pos(x1, y0, z0).endVertex();
        // South (+Z)
        wr.pos(x0, y0, z1).endVertex();
        wr.pos(x1, y0, z1).endVertex();
        wr.pos(x1, y1, z1).endVertex();
        wr.pos(x0, y1, z1).endVertex();
        // West (-X)
        wr.pos(x0, y0, z0).endVertex();
        wr.pos(x0, y0, z1).endVertex();
        wr.pos(x0, y1, z1).endVertex();
        wr.pos(x0, y1, z0).endVertex();
        // East (+X)
        wr.pos(x1, y0, z0).endVertex();
        wr.pos(x1, y1, z0).endVertex();
        wr.pos(x1, y1, z1).endVertex();
        wr.pos(x1, y0, z1).endVertex();
    }

    @Override
    protected void onDispose() {
        shadowShader = null;
        terrainBoxCount = 0;
        lastScanX = Double.NaN;
    }
}
