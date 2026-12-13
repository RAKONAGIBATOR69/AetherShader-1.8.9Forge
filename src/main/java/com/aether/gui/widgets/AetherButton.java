package com.aether.gui.widgets;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/**
 * Sharp minimalist OpenGL button with active accent state.
 */
public final class AetherButton extends AetherWidget {

    private final String label;
    private final Runnable action;
    private boolean activeHighlight = false;

    public AetherButton(int x, int y, int width, int height, String label, Runnable action) {
        super(x, y, width, height);
        this.label = label;
        this.action = action;
    }

    public void setActiveHighlight(boolean active) {
        this.activeHighlight = active;
    }

    @Override
    public void draw(FontRenderer font, int mouseX, int mouseY) {
        if (!visible) return;

        boolean hovered = isHovered(mouseX, mouseY);
        int bg = activeHighlight ? 0xD01B3B5A : (hovered ? 0xD0262D38 : 0xB8181C24);
        int border = activeHighlight ? 0xFF4CC3FF : (hovered ? 0xFF6B7B90 : 0xFF333B48);

        Gui.drawRect(x, y, x + width, y + height, bg);
        Gui.drawRect(x, y, x + width, y + 1, border);
        Gui.drawRect(x, y + height - 1, x + width, y + height, border);
        Gui.drawRect(x, y, x + 1, y + height, border);
        Gui.drawRect(x + width - 1, y, x + width, y + height, border);

        int textColor = activeHighlight ? 0xFFEAF7FF : (hovered ? 0xFFFFFFFF : 0xFFD0D8E4);
        int textW = font.getStringWidth(label);
        font.drawStringWithShadow(label, x + (width - textW) / 2.0f, y + (height - 8) / 2.0f, textColor);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (enabled && visible && mouseButton == 0 && isHovered(mouseX, mouseY)) {
            if (action != null) {
                action.run();
            }
            return true;
        }
        return false;
    }
}
