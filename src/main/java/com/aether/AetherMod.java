package com.aether;

import com.aether.config.AetherConfig;
import com.aether.core.AetherEngine;
import com.aether.integration.ForgeEventBridge;
import com.aether.util.AetherLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.io.File;

/**
 * AETHER Renderer — Lightweight modular OpenGL 2.1 / GLSL 1.20 graphics engine for Minecraft Forge 1.8.9.
 */
@Mod(
        modid = AetherMod.MODID,
        name = AetherMod.NAME,
        version = AetherMod.VERSION,
        acceptedMinecraftVersions = "[1.8.9]",
        clientSideOnly = true,
        guiFactory = "com.aether.gui.AetherGuiFactory"
)
@SideOnly(Side.CLIENT)
public class AetherMod {

    public static final String MODID = "aether";
    public static final String NAME = "AETHER Renderer";
    public static final String VERSION = "1.0.0";

    @Mod.Instance(MODID)
    public static AetherMod instance;

    private final AetherConfig config = new AetherConfig();
    private final AetherEngine engine = new AetherEngine(config);
    private KeyBinding openSettingsKey;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        AetherLogger.init(event.getModLog());
        File cfgFile = new File(event.getModConfigurationDirectory(), "aether_renderer.cfg");
        config.bindForgeFile(cfgFile);
        AetherLogger.info("Pre-initialized AETHER Renderer {} (Profile: {})", VERSION, config.profile.getDisplayName());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        openSettingsKey = new KeyBinding("key.aether.settings", Keyboard.KEY_K, "key.categories.aether");
        ClientRegistry.registerKeyBinding(openSettingsKey);

        ForgeEventBridge bridge = new ForgeEventBridge(this, engine, config, openSettingsKey);
        MinecraftForge.EVENT_BUS.register(bridge);

        if (Minecraft.getMinecraft().getResourceManager() instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(bridge);
        }
        AetherLogger.info("Registered Forge 1.8.9 render hooks and resource reload listener");
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        // Defer OpenGL probing & shader compilation until first render tick with guaranteed active GL context
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                config.save();
            }
        }, "AETHER-ConfigSaver"));
        AetherLogger.info("AETHER Renderer ready (awaiting active OpenGL context)");
    }

    public AetherConfig getConfig() {
        return config;
    }

    public AetherEngine getEngine() {
        return engine;
    }

    public KeyBinding getOpenSettingsKey() {
        return openSettingsKey;
    }
}
