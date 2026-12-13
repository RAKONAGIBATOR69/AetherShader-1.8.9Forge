package com.aether.gui.widgets;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/**
 * Interactive OpenGL slider widget supporting continuous float or stepped integer values.
 */
public final class AetherSlider extends AetherWidget {

    public interface FloatAccess {
        float get();
        void set(float value);
        String format(float value);
    }

    private final String label;
    private final float min;
    private final float max;
    private final float step;
    private final FloatAccess access;
    private boolean dragging = false;

    public AetherSlider(int x, int y, int width, int height, String label,
                        float min, float max, float step, FloatAccess access) {
        super(x, y, width, height);
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = step;
        this.access = access;
    }

    @Override
    public void draw(FontRenderer font, int mouseX, int mouseY) {
        if (!visible) return;

        float val = access.get();
        float norm = (max > min) ? Math.max(0.0f, Math.min(1.0f, (val - min) / (max - min))) : 0.0f;

        Gui.drawRect(x, y, x + width, y + height, 0xA8141820);
        int fillW = Math.round(width * norm);
        Gui.drawRect(x, y, x + fillW, y + height, dragging ? 0x90286C96 : 0x701D4E6E);
        Gui.drawRect(x, y + height - 2, x + fillW, y + height, 0xFF4CC3FF);
        Gui.drawRect(x + fillW - 1, y + 2, x + fillW + 1, y + height - 2, 0xFFEAF7FF);

        String formatted = access.format(val);
        font.drawStringWithShadow(label, x + 6, y + (height - 8) / 2.0f, 0xFFE2E8F0);
        int fw = font.getStringWidth(formatted);
        font.drawStringWithShadow(formatted, x + width - fw - 6, y + (height - 8) / 2.0f, 0xFF9EE4FF);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (enabled && visible && mouseButton == 0 && isHovered(mouseX, mouseY)) {
            dragging = true;
            updateFromMouse(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public void mouseDragged(int mouseX, int mouseY) {
        if (dragging) {
            updateFromMouse(mouseX);
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        dragging = false;
    }

    private void updateFromMouse(int mouseX) {
        float norm = (float) (mouseX - x) / (float) Math.max(1, width);
        norm = Math.max(0.0f, Math.min(1.0f, norm));
        float raw = min + norm * (max - min);
        if (step > 0.0f) {
            raw = Math.round(raw / step) * step;
        }
        raw = Math.max(min, Math.min(max, raw));
        access.set(raw);
    }
}
