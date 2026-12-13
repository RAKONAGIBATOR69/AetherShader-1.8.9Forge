package com.aether.gui.widgets;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/**
 * Boolean toggle row displaying label, optional capability note, and crisp ON/OFF state.
 */
public final class AetherToggle extends AetherWidget {

    public interface ValueAccess {
        boolean get();
        void set(boolean value);
    }

    private final String label;
    private final ValueAccess access;
    private final String disabledNote;

    public AetherToggle(int x, int y, int width, int height, String label, ValueAccess access, String disabledNote) {
        super(x, y, width, height);
        this.label = label;
        this.access = access;
        this.disabledNote = disabledNote;
        this.enabled = (disabledNote == null || disabledNote.isEmpty());
    }

    @Override
    public void draw(FontRenderer font, int mouseX, int mouseY) {
        if (!visible) return;

        boolean val = access.get();
        boolean hovered = isHovered(mouseX, mouseY);
        int bg = hovered && enabled ? 0xC8202632 : 0xA8141820;
        Gui.drawRect(x, y, x + width, y + height, bg);
        Gui.drawRect(x, y + height - 1, x + width, y + height, 0xFF28303D);

        int textColor = enabled ? 0xFFE2E8F0 : 0xFF7B8596;
        font.drawStringWithShadow(label, x + 6, y + (height - 8) / 2.0f, textColor);

        String badgeText;
        int badgeBg;
        int badgeTextCol;
        if (!enabled) {
            badgeText = "N/A";
            badgeBg = 0xFF3A2428;
            badgeTextCol = 0xFFE58A8A;
        } else if (val) {
            badgeText = "ON";
            badgeBg = 0xFF174A3E;
            badgeTextCol = 0xFF5CF2B8;
        } else {
            badgeText = "OFF";
            badgeBg = 0xFF2A303C;
            badgeTextCol = 0xFF9AA5B5;
        }

        int bw = 34;
        int bx = x + width - bw - 5;
        int by = y + 3;
        int bh = height - 6;
        Gui.drawRect(bx, by, bx + bw, by + bh, badgeBg);
        int tw = font.getStringWidth(badgeText);
        font.drawString(badgeText, bx + (bw - tw) / 2, by + (bh - 8) / 2, badgeTextCol);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (enabled && visible && mouseButton == 0 && isHovered(mouseX, mouseY)) {
            access.set(!access.get());
            return true;
        }
        return false;
    }

    public String getDisabledNote() {
        return disabledNote;
    }
}
