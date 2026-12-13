package com.aether.effects.particles;

import com.aether.config.AetherConfig;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;
import com.aether.effects.AetherEffect;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * Pooled, zero-GC ambient dust motes, wind-driven rain/snow enhancement,
 * biome-tinted falling leaf particles under tree canopies, and subtle night sparks.
 */
public final class WeatherParticleEffect extends AetherEffect {

    private static final int POOL_CAPACITY = 800;

    private static final int TYPE_DUST = 0;
    private static final int TYPE_RAIN = 1;
    private static final int TYPE_SNOW = 2;
    private static final int TYPE_SPARK = 3;
    private static final int TYPE_LEAF = 4;

    private static final class ParticleSlot {
        boolean active;
        int type;
        double x, y, z;
        float vx, vy, vz;
        float size;
        float age;
        float maxAge;
        float phase;
        float r, g, b, a;
    }

    private final ParticleSlot[] pool = new ParticleSlot[POOL_CAPACITY];
    private final Random rng = new Random(0xAE74E2L);
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();
    private float lastTimeSec = -1.0f;

    public WeatherParticleEffect() {
        for (int i = 0; i < POOL_CAPACITY; i++) {
            pool[i] = new ParticleSlot();
        }
    }

    @Override
    public String getId() {
        return "particles";
    }

    @Override
    public String getDisplayName() {
        return "Atmosphere & Leaf Particles";
    }

    @Override
    public boolean isSupported(RenderCapabilities capabilities) {
        setDisableReason(null);
        return true; // Works on pure fixed-function GL 1.1+ without FBO or GLSL requirements
    }

    @Override
    public boolean isEnabled(AetherConfig config) {
        return config.particlesEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        lastTimeSec = -1.0f;
    }

    @Override
    public void render(RenderContext ctx) {
        if (ctx.mc.theWorld == null || ctx.worldHooks.underwater) {
            return;
        }

        float now = ctx.worldHooks.elapsedSeconds;
        float dt = (lastTimeSec < 0.0f) ? 0.016f : Math.min(0.05f, Math.max(0.001f, now - lastTimeSec));
        lastTimeSec = now;

        int budget = Math.min(POOL_CAPACITY, Math.max(16, Math.round(ctx.config.maxCustomParticles * ctx.config.particleDensity)));
        double camX = ctx.worldHooks.cameraX;
        double camY = ctx.worldHooks.cameraY;
        double camZ = ctx.worldHooks.cameraZ;
        float wind = ctx.config.windStrength;
        float rain = ctx.worldHooks.rainStrength;
        boolean snowHere = rain > 0.05f && ctx.weather.isSnowAt(ctx.mc.theWorld, camX, camY, camZ);

        // Update active particles
        int activeCount = 0;
        for (int i = 0; i < budget; i++) {
            ParticleSlot p = pool[i];
            if (p.active) {
                p.age += dt;
                double dx = p.x - camX;
                double dy = p.y - camY;
                double dz = p.z - camZ;
                if (p.age >= p.maxAge || (dx * dx + dy * dy + dz * dz) > 484.0) {
                    p.active = false;
                } else {
                    if (p.type == TYPE_LEAF) {
                        float flutterX = (float) Math.sin(p.age * 3.4f + p.phase) * 0.55f;
                        float flutterZ = (float) Math.cos(p.age * 2.8f + p.phase * 1.3f) * 0.45f;
                        p.x += (p.vx + flutterX + wind * 0.65f) * dt;
                        p.y += p.vy * dt;
                        p.z += (p.vz + flutterZ + wind * 0.35f) * dt;
                    } else {
                        p.x += (p.vx + wind * 0.45f) * dt;
                        p.y += p.vy * dt;
                        p.z += (p.vz + wind * 0.25f) * dt;
                    }
                    activeCount++;
                }
            }
        }

        int spawnsPerFrame = Math.min(8, Math.max(1, (budget - activeCount) / 6));
        if (activeCount < budget) {
            for (int i = 0; i < budget && spawnsPerFrame > 0; i++) {
                ParticleSlot p = pool[i];
                if (!p.active) {
                    if (spawnParticle(p, ctx, camX, camY, camZ, rain, snowHere)) {
                        spawnsPerFrame--;
                    }
                }
            }
        }

        // Batch draw all active particles in 1 draw call
        GlStateManager.disableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        float rotX = ActiveRenderInfo.getRotationX();
        float rotZ = ActiveRenderInfo.getRotationZ();
        float rotYZ = ActiveRenderInfo.getRotationYZ();
        float rotXY = ActiveRenderInfo.getRotationXY();
        float rotXZ = ActiveRenderInfo.getRotationXZ();

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        for (int i = 0; i < budget; i++) {
            ParticleSlot p = pool[i];
            if (!p.active) {
                continue;
            }
            float lifeRatio = p.age / p.maxAge;
            float alphaFade = (lifeRatio < 0.15f) ? (lifeRatio / 0.15f) : (1.0f - (lifeRatio - 0.15f) / 0.85f);
            float alpha = p.a * Math.max(0.0f, Math.min(1.0f, alphaFade));

            double px = p.x - camX;
            double py = p.y - camY;
            double pz = p.z - camZ;

            if (p.type == TYPE_RAIN) {
                float w = p.size * 0.35f;
                float h = p.size * 5.2f;
                wr.pos(px - rotX * w, py - h, pz - rotZ * w).color(p.r, p.g, p.b, alpha).endVertex();
                wr.pos(px - rotX * w + 0.06, py + h, pz - rotZ * w + 0.03).color(p.r, p.g, p.b, alpha * 0.6f).endVertex();
                wr.pos(px + rotX * w + 0.06, py + h, pz + rotZ * w + 0.03).color(p.r, p.g, p.b, alpha * 0.6f).endVertex();
                wr.pos(px + rotX * w, py - h, pz + rotZ * w).color(p.r, p.g, p.b, alpha).endVertex();
            } else if (p.type == TYPE_LEAF) {
                // Tumbling horizontal/tilted leaf quad
                float s = p.size;
                float tilt = (float) Math.sin(p.age * 4.5f + p.phase) * s * 0.7f;
                wr.pos(px - s, py - tilt, pz - s * 0.6f).color(p.r, p.g, p.b, alpha).endVertex();
                wr.pos(px - s * 0.5f, py + tilt, pz + s).color(p.r * 0.88f, p.g * 0.92f, p.b * 0.88f, alpha).endVertex();
                wr.pos(px + s, py + tilt * 0.5f, pz + s * 0.6f).color(p.r, p.g, p.b, alpha).endVertex();
                wr.pos(px + s * 0.5f, py - tilt * 0.5f, pz - s).color(p.r * 0.85f, p.g * 0.88f, p.b * 0.85f, alpha).endVertex();
            } else {
                float s = p.size;
                wr.pos(px - rotX * s - rotYZ * s, py - rotXZ * s, pz - rotZ * s - rotXY * s).color(p.r, p.g, p.b, alpha).endVertex();
                wr.pos(px - rotX * s + rotYZ * s, py + rotXZ * s, pz - rotZ * s + rotXY * s).color(p.r, p.g, p.b, alpha).endVertex();
                wr.pos(px + rotX * s + rotYZ * s, py + rotXZ * s, pz + rotZ * s + rotXY * s).color(p.r, p.g, p.b, alpha).endVertex();
                wr.pos(px + rotX * s - rotYZ * s, py - rotXZ * s, pz + rotZ * s - rotXY * s).color(p.r, p.g, p.b, alpha).endVertex();
            }
        }

        tess.draw();
        GlStateManager.enableTexture2D();
        GlStateManager.depthMask(true);
    }

    private boolean spawnParticle(ParticleSlot p, RenderContext ctx,
                                  double camX, double camY, double camZ,
                                  float rain, boolean snowHere) {
        if (rain > 0.15f && ctx.worldHooks.dimensionId == 0) {
            p.type = snowHere ? TYPE_SNOW : TYPE_RAIN;
            p.x = camX + (rng.nextFloat() - 0.5f) * 24.0f;
            p.y = camY + 5.0f + rng.nextFloat() * 8.0f;
            p.z = camZ + (rng.nextFloat() - 0.5f) * 24.0f;
            if (snowHere) {
                p.vx = (rng.nextFloat() - 0.5f) * 0.4f;
                p.vy = -1.6f - rng.nextFloat() * 0.8f;
                p.vz = (rng.nextFloat() - 0.5f) * 0.4f;
                p.size = 0.045f + rng.nextFloat() * 0.025f;
                p.maxAge = 2.8f + rng.nextFloat() * 1.4f;
                p.r = 0.92f; p.g = 0.95f; p.b = 1.0f; p.a = 0.65f;
            } else {
                p.vx = 0.35f;
                p.vy = -11.0f - rng.nextFloat() * 4.0f;
                p.vz = 0.15f;
                p.size = 0.04f;
                p.maxAge = 1.1f + rng.nextFloat() * 0.4f;
                p.r = 0.72f; p.g = 0.82f; p.b = 0.96f; p.a = 0.36f * rain;
            }
            p.phase = rng.nextFloat() * 6.283f;
            p.age = 0.0f;
            p.active = true;
            return true;
        }

        // Biome-tinted falling leaves from nearby BlockLeaves canopies
        if (ctx.config.fallingLeavesEnabled && ctx.worldHooks.dimensionId == 0 && rng.nextFloat() < 0.45f) {
            for (int probe = 0; probe < 4; probe++) {
                int lx = (int) Math.floor(camX + (rng.nextFloat() - 0.5f) * 20.0f);
                int ly = Math.max(2, Math.min(254, (int) Math.floor(camY + 1.0f + rng.nextFloat() * 10.0f)));
                int lz = (int) Math.floor(camZ + (rng.nextFloat() - 0.5f) * 20.0f);
                scratchPos.set(lx, ly, lz);
                if (!ctx.mc.theWorld.isBlockLoaded(scratchPos)) {
                    continue;
                }
                IBlockState state = ctx.mc.theWorld.getBlockState(scratchPos);
                Block block = state.getBlock();
                if (block instanceof BlockLeaves) {
                    scratchPos.set(lx, ly - 1, lz);
                    if (!ctx.mc.theWorld.isAirBlock(scratchPos)) {
                        continue;
                    }
                    scratchPos.set(lx, ly, lz);
                    int col = block.colorMultiplier(ctx.mc.theWorld, scratchPos);
                    float br = ((col >> 16) & 0xFF) / 255.0f;
                    float bg = ((col >> 8) & 0xFF) / 255.0f;
                    float bb = (col & 0xFF) / 255.0f;

                    p.type = TYPE_LEAF;
                    p.x = lx + rng.nextFloat();
                    p.y = ly - 0.08f;
                    p.z = lz + rng.nextFloat();
                    p.vx = (rng.nextFloat() - 0.5f) * 0.25f;
                    p.vy = -0.55f - rng.nextFloat() * 0.35f;
                    p.vz = (rng.nextFloat() - 0.5f) * 0.25f;
                    p.size = 0.055f + rng.nextFloat() * 0.03f;
                    p.maxAge = 3.2f + rng.nextFloat() * 2.4f;
                    p.phase = rng.nextFloat() * 6.283f;
                    p.r = Math.min(1.0f, br * 0.95f);
                    p.g = Math.min(1.0f, bg * 1.02f);
                    p.b = Math.min(1.0f, bb * 0.88f);
                    p.a = 0.85f;
                    p.age = 0.0f;
                    p.active = true;
                    return true;
                }
            }
        }

        if (ctx.config.sparksEnabled && ctx.worldHooks.dayFactor < 0.45f && rng.nextFloat() < 0.35f) {
            p.type = TYPE_SPARK;
            p.x = camX + (rng.nextFloat() - 0.5f) * 18.0f;
            p.y = camY + (rng.nextFloat() - 0.4f) * 6.0f;
            p.z = camZ + (rng.nextFloat() - 0.5f) * 18.0f;
            p.vx = (rng.nextFloat() - 0.5f) * 0.35f;
            p.vy = 0.12f + rng.nextFloat() * 0.25f;
            p.vz = (rng.nextFloat() - 0.5f) * 0.35f;
            p.size = 0.032f;
            p.maxAge = 2.2f + rng.nextFloat() * 1.6f;
            p.phase = rng.nextFloat() * 6.283f;
            p.r = 1.0f; p.g = 0.82f; p.b = 0.40f; p.a = 0.72f;
            p.age = 0.0f;
            p.active = true;
            return true;
        }

        if (ctx.config.sunbeamDustEnabled && ctx.worldHooks.dayFactor > 0.25f) {
            p.type = TYPE_DUST;
            p.x = camX + (rng.nextFloat() - 0.5f) * 16.0f;
            p.y = camY + (rng.nextFloat() - 0.35f) * 6.5f;
            p.z = camZ + (rng.nextFloat() - 0.5f) * 16.0f;
            p.vx = (rng.nextFloat() - 0.5f) * 0.16f;
            p.vy = (rng.nextFloat() - 0.5f) * 0.10f;
            p.vz = (rng.nextFloat() - 0.5f) * 0.16f;
            p.size = 0.022f + rng.nextFloat() * 0.012f;
            p.maxAge = 3.0f + rng.nextFloat() * 2.5f;
            p.phase = rng.nextFloat() * 6.283f;
            p.r = 1.0f; p.g = 0.96f; p.b = 0.84f; p.a = 0.32f * ctx.worldHooks.dayFactor;
            p.age = 0.0f;
            p.active = true;
            return true;
        }

        return false;
    }

    @Override
    protected void onDispose() {
        for (int i = 0; i < POOL_CAPACITY; i++) {
            pool[i].active = false;
        }
    }
}
