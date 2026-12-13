package com.aether.integration;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects distance-culled entity and tile-entity (chests, signs, banners, beds, skulls)
 * bounding boxes for directional shadow-caster rendering so shadows cover almost everything.
 */
public final class EntityRenderIntegration {

    public static final int MAX_SHADOW_CASTERS = 160;
    private final List<AxisAlignedBB> shadowCasters = new ArrayList<AxisAlignedBB>(MAX_SHADOW_CASTERS);

    public List<AxisAlignedBB> collectEntityShadowCasters(Minecraft mc, double camX, double camY, double camZ,
                                                          float maxDistance, float partialTicks) {
        shadowCasters.clear();
        World world = mc.theWorld;
        if (world == null) {
            return shadowCasters;
        }

        double maxDistSq = maxDistance * maxDistance;
        List<Entity> entities = world.loadedEntityList;
        for (int i = 0; i < entities.size() && shadowCasters.size() < MAX_SHADOW_CASTERS; i++) {
            Entity e = entities.get(i);
            if (e == null || e.isInvisible()) {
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
            if (bb != null && bb.maxX > bb.minX && bb.maxY > bb.minY && bb.maxZ > bb.minZ) {
                shadowCasters.add(new AxisAlignedBB(
                        bb.minX - camX, bb.minY - camY, bb.minZ - camZ,
                        bb.maxX - camX, bb.maxY - camY, bb.maxZ - camZ
                ));
            }
        }

        // Also include tile entities (chests, signs, banners, enchant tables, skulls, etc.)
        List<TileEntity> tileEntities = world.loadedTileEntityList;
        for (int i = 0; i < tileEntities.size() && shadowCasters.size() < MAX_SHADOW_CASTERS; i++) {
            TileEntity te = tileEntities.get(i);
            if (te == null || te.isInvalid()) {
                continue;
            }
            BlockPos pos = te.getPos();
            double dx = (pos.getX() + 0.5) - camX;
            double dy = (pos.getY() + 0.5) - camY;
            double dz = (pos.getZ() + 0.5) - camZ;
            if (dx * dx + dy * dy + dz * dz > maxDistSq) {
                continue;
            }
            Block block = world.getBlockState(pos).getBlock();
            block.setBlockBoundsBasedOnState(world, pos);
            double minX = pos.getX() + block.getBlockBoundsMinX();
            double minY = pos.getY() + block.getBlockBoundsMinY();
            double minZ = pos.getZ() + block.getBlockBoundsMinZ();
            double maxX = pos.getX() + block.getBlockBoundsMaxX();
            double maxY = pos.getY() + block.getBlockBoundsMaxY();
            double maxZ = pos.getZ() + block.getBlockBoundsMaxZ();
            if (maxX > minX && maxY > minY && maxZ > minZ) {
                shadowCasters.add(new AxisAlignedBB(
                        minX - camX, minY - camY, minZ - camZ,
                        maxX - camX, maxY - camY, maxZ - camZ
                ));
            }
        }

        return shadowCasters;
    }
}
