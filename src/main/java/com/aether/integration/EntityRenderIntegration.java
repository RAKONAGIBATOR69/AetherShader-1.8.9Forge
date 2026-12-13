package com.aether.integration;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects distance-culled entity bounding boxes for directional shadow-caster rendering.
 * Documented limitation: custom third-party TileEntitySpecialRenderers without standard bounds
 * are excluded from shadow casting to avoid interfering with modded GL state.
 */
public final class EntityRenderIntegration {

    public static final int MAX_SHADOW_ENTITIES = 64;
    private final List<AxisAlignedBB> shadowCasters = new ArrayList<AxisAlignedBB>(MAX_SHADOW_ENTITIES);

    public List<AxisAlignedBB> collectEntityShadowCasters(Minecraft mc, double camX, double camY, double camZ,
                                                          float maxDistance, float partialTicks) {
        shadowCasters.clear();
        World world = mc.theWorld;
        if (world == null) {
            return shadowCasters;
        }

        double maxDistSq = maxDistance * maxDistance;
        List<Entity> entities = world.loadedEntityList;
        for (int i = 0; i < entities.size() && shadowCasters.size() < MAX_SHADOW_ENTITIES; i++) {
            Entity e = entities.get(i);
            if (e == null || e.isInvisible()) {
                continue;
            }
            if (e instanceof EntityItem || e instanceof EntityArrow) {
                continue;
            }
            double ex = e.prevPosX + (e.posX - e.prevPosX) * partialTicks;
            double ey = e.prevPosY + (e.posY - e.prevPosY) * partialTicks;
            double ez = e.prevPosZ + (e.posZ - e.prevPosZ) * partialTicks;
            double dx = ex - camX;
            double dy = ey - camY;
            double dz = ez - camZ;
            if (dx * dx + dy * dy + dz * dz > maxDistSq) {
                continue;
            }
            AxisAlignedBB bb = e.getEntityBoundingBox();
            if (bb != null && bb.maxX > bb.minX && bb.maxY > bb.minY) {
                // Shift bounding box into camera-relative space for precision on legacy GPUs
                shadowCasters.add(new AxisAlignedBB(
                        bb.minX - camX, bb.minY - camY, bb.minZ - camZ,
                        bb.maxX - camX, bb.maxY - camY, bb.maxZ - camZ
                ));
            }
        }
        return shadowCasters;
    }
}
