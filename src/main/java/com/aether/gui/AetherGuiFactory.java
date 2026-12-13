package com.aether.gui;

import com.aether.AetherMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.IModGuiFactory;

import java.util.Set;

/**
 * Integrates AetherGuiScreen with Forge's built-in Mods -> Config button.
 */
public final class AetherGuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraftInstance) {
    }

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return ModConfigGuiProxy.class;
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }

    /**
     * Forge instantiates mainConfigGuiClass via (GuiScreen parent) constructor.
     */
    public static final class ModConfigGuiProxy extends GuiScreen {
        private final GuiScreen parent;

        public ModConfigGuiProxy(GuiScreen parent) {
            this.parent = parent;
        }

        @Override
        public void initGui() {
            Minecraft.getMinecraft().displayGuiScreen(new AetherGuiScreen(parent, AetherMod.instance));
        }
    }
}
