package com.aether.integration;

import com.aether.AetherMod;
import com.aether.config.AetherConfig;
import com.aether.core.AetherEngine;
import com.aether.gui.AetherGuiScreen;
import com.aether.util.TimeOfDayMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Bridges Forge 1.8.9 client events to AetherEngine safely.
 */
public final class ForgeEventBridge implements IResourceManagerReloadListener {

    private final AetherMod mod;
    private final AetherEngine engine;
    private final AetherConfig config;
    private final KeyBinding openSettingsKey;
    private final float[] scratchFogRgb = new float[3];

    public ForgeEventBridge(AetherMod mod, AetherEngine engine, AetherConfig config, KeyBinding openSettingsKey) {
        this.mod = mod;
        this.engine = engine;
        this.config = config;
        this.openSettingsKey = openSettingsKey;
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            engine.onRenderTickStart();
        }
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        engine.onRenderWorldLast(event.partialTicks);
    }

    @SubscribeEvent
    public void onFogColors(EntityViewRenderEvent.FogColors event) {
        if (!config.enabled || !config.fogEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.theWorld.provider.getDimensionId() != 0) {
            return;
        }
        WorldRenderHooks hooks = engine.getWorldHooks();
        if (hooks.underwater || hooks.inLava || hooks.hasBlindness) {
            return;
        }

        float celestial = mc.theWorld.getCelestialAngle((float) event.renderPartialTicks);
        float sunY = (float) Math.cos(celestial * Math.PI * 2.0);
        float rain = mc.theWorld.getRainStrength((float) event.renderPartialTicks);
        TimeOfDayMath.computeFogColor(sunY, rain, scratchFogRgb);

        float blend = TimeOfDayMath.clamp(0.45f * config.fogDensity, 0.0f, 0.75f);
        event.red = TimeOfDayMath.lerp(event.red, scratchFogRgb[0], blend);
        event.green = TimeOfDayMath.lerp(event.green, scratchFogRgb[1], blend);
        event.blue = TimeOfDayMath.lerp(event.blue, scratchFogRgb[2], blend);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world != null && event.world.isRemote) {
            engine.onWorldUnload();
        }
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (openSettingsKey != null && openSettingsKey.isPressed()) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.currentScreen == null) {
                mc.displayGuiScreen(new AetherGuiScreen(null, mod));
            }
        }
    }

    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
        engine.onResourceReload();
    }
}
