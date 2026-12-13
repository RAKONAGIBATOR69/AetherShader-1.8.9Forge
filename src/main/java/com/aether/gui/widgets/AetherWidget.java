package com.aether.gui.widgets;

import net.minecraft.client.gui.FontRenderer;

/**
 * Base contract for minimalist OpenGL widgets in AETHER Settings GUI.
 */
public abstract class AetherWidget {

    public int x;
    public int y;
    public int width;
    public int height;
    public boolean visible = true;
    public boolean enabled = true;

    protected AetherWidget(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public boolean isHovered(int mouseX, int mouseY) {
        return visible && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public abstract void draw(FontRenderer font, int mouseX, int mouseY);

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        return false;
    }

    public void mouseDragged(int mouseX, int mouseY) {
    }

    public void mouseReleased(int mouseX, int mouseY, int state) {
    }
}
