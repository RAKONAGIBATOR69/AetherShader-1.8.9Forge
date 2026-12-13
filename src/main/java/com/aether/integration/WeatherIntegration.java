package com.aether.integration;

import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

/**
 * Queries weather, biome snow/rain transitions, and dimension characteristics safely.
 */
public final class WeatherIntegration {

    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

    public boolean isOverworld(World world) {
        return world != null && world.provider.getDimensionId() == 0;
    }

    public boolean isSnowAt(World world, double x, double y, double z) {
        if (world == null || !world.provider.isSurfaceWorld()) {
            return false;
        }
        scratchPos.set((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        if (!world.isBlockLoaded(scratchPos)) {
            return false;
        }
        BiomeGenBase biome = world.getBiomeGenForCoords(scratchPos);
        if (biome == null) {
            return false;
        }
        if (biome.getEnableSnow()) {
            return true;
        }
        float temp = biome.getFloatTemperature(scratchPos);
        return temp < 0.15f;
    }

    public int getWaterColorMultiplier(World world, double x, double z) {
        if (world == null) {
            return 0x3F76E4;
        }
        scratchPos.set((int) Math.floor(x), 64, (int) Math.floor(z));
        if (!world.isBlockLoaded(scratchPos)) {
            return 0x3F76E4;
        }
        BiomeGenBase biome = world.getBiomeGenForCoords(scratchPos);
        return biome != null ? biome.getWaterColorMultiplier() : 0x3F76E4;
    }
}
