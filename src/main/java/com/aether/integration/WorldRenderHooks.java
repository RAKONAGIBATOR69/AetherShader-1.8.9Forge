package com.aether.integration;

import com.aether.util.MatrixMath;
import com.aether.util.TimeOfDayMath;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.potion.Potion;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * Extracts per-frame camera, matrix, celestial, and environmental state from Minecraft 1.8.9
 * without per-frame heap allocations.
 */
public final class WorldRenderHooks {

    private final FloatBuffer modelViewBuf = BufferUtils.createFloatBuffer(16);
    private final FloatBuffer projectionBuf = BufferUtils.createFloatBuffer(16);

    public final float[] modelView = new float[16];
    public final float[] projection = new float[16];
    public final float[] viewProj = new float[16];
    public final float[] invViewProj = new float[16];
    public final float[] sunDirection = new float[3];
    public final float[] moonDirection = new float[3];
    public final float[] lightColor = new float[3];
    public final float[] fogColor = new float[3];
    private final float[] tempVec4 = new float[4];

    public double cameraX;
    public double cameraY;
    public double cameraZ;
    public float celestialAngle;
    public float dayFactor;
    public float twilightFactor;
    public float rainStrength;
    public float thunderStrength;
    public float elapsedSeconds;
    public int dimensionId;
    public boolean underwater;
    public boolean inLava;
    public boolean hasBlindness;
    public boolean sunScreenVisible;
    public float sunScreenX;
    public float sunScreenY;
    public boolean moonScreenVisible;
    public float moonScreenX;
    public float moonScreenY;

    private long startTimeNs = System.nanoTime();

    public void captureFrameState(Minecraft mc, float partialTicks) {
        elapsedSeconds = (System.nanoTime() - startTimeNs) / 1_000_000_000.0f;

        Entity viewEntity = mc.getRenderViewEntity();
        if (viewEntity != null) {
            Vec3 eyeOffset = ActiveRenderInfo.getPosition();
            cameraX = viewEntity.prevPosX + (viewEntity.posX - viewEntity.prevPosX) * partialTicks + eyeOffset.xCoord;
            cameraY = viewEntity.prevPosY + (viewEntity.posY - viewEntity.prevPosY) * partialTicks + eyeOffset.yCoord;
            cameraZ = viewEntity.prevPosZ + (viewEntity.posZ - viewEntity.prevPosZ) * partialTicks + eyeOffset.zCoord;
        }

        World world = mc.theWorld;
        if (world != null) {
            dimensionId = world.provider.getDimensionId();
            celestialAngle = world.getCelestialAngle(partialTicks);
            rainStrength = world.getRainStrength(partialTicks);
            thunderStrength = world.getThunderStrength(partialTicks);

            TimeOfDayMath.computeSunDirection(celestialAngle, sunDirection);
            moonDirection[0] = -sunDirection[0];
            moonDirection[1] = -sunDirection[1];
            moonDirection[2] = -sunDirection[2];

            dayFactor = TimeOfDayMath.computeDayFactor(sunDirection[1]);
            twilightFactor = TimeOfDayMath.computeTwilightFactor(sunDirection[1]);
            TimeOfDayMath.computeLightColor(sunDirection[1], rainStrength, lightColor);
            TimeOfDayMath.computeFogColor(sunDirection[1], rainStrength, fogColor);

            if (viewEntity != null) {
                Block viewpointBlock = ActiveRenderInfo.getBlockAtEntityViewpoint(world, viewEntity, partialTicks);
                Material mat = viewpointBlock != null ? viewpointBlock.getMaterial() : Material.air;
                underwater = (mat == Material.water);
                inLava = (mat == Material.lava);
            } else {
                underwater = false;
                inLava = false;
            }
        } else {
            dimensionId = 0;
            celestialAngle = 0.0f;
            dayFactor = 1.0f;
            twilightFactor = 0.0f;
            rainStrength = 0.0f;
            thunderStrength = 0.0f;
            underwater = false;
            inLava = false;
        }

        hasBlindness = mc.thePlayer != null && mc.thePlayer.isPotionActive(Potion.blindness);

        // Read active GL matrices from world render pass
        modelViewBuf.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, modelViewBuf);
        modelViewBuf.get(modelView);

        projectionBuf.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projectionBuf);
        projectionBuf.get(projection);

        MatrixMath.multiply(projection, modelView, viewProj);
        MatrixMath.invert(viewProj, invViewProj);

        // Project distant sun & moon directions into normalized [0..1] screen UV space for god rays
        projectCelestialToScreen(sunDirection[0], sunDirection[1], sunDirection[2], true);
        projectCelestialToScreen(moonDirection[0], moonDirection[1], moonDirection[2], false);
    }

    private void projectCelestialToScreen(float dx, float dy, float dz, boolean isSun) {
        // Use rotation-only part of modelview (camera-relative direction at w=0, projected via projection*rot)
        float vx = modelView[0] * dx + modelView[4] * dy + modelView[8]  * dz;
        float vy = modelView[1] * dx + modelView[5] * dy + modelView[9]  * dz;
        float vz = modelView[2] * dx + modelView[6] * dy + modelView[10] * dz;

        MatrixMath.transformVec4(projection, vx * 100.0f, vy * 100.0f, vz * 100.0f, 1.0f, tempVec4);
        boolean inFront = tempVec4[3] > 0.001f && vz < 0.0f;
        float ndcX = inFront ? (tempVec4[0] / tempVec4[3]) : 0.0f;
        float ndcY = inFront ? (tempVec4[1] / tempVec4[3]) : 0.0f;
        float uvX = ndcX * 0.5f + 0.5f;
        float uvY = ndcY * 0.5f + 0.5f;
        boolean visible = inFront && dy > -0.22f && uvX >= -0.65f && uvX <= 1.65f && uvY >= -0.65f && uvY <= 1.65f;

        if (isSun) {
            sunScreenVisible = visible;
            sunScreenX = uvX;
            sunScreenY = uvY;
        } else {
            moonScreenVisible = visible;
            moonScreenX = uvX;
            moonScreenY = uvY;
        }
    }
}
