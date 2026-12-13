package com.aether.gui;

import com.aether.AetherMod;
import com.aether.config.AetherConfig;
import com.aether.core.AetherEngine;
import com.aether.effects.AetherEffect;
import com.aether.gui.widgets.AetherButton;
import com.aether.gui.widgets.AetherSlider;
import com.aether.gui.widgets.AetherToggle;
import com.aether.gui.widgets.AetherWidget;
import com.aether.performance.FrameTimeMonitor;
import com.aether.performance.GpuCapabilityReport;
import com.aether.performance.QualityProfile;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimalist custom OpenGL settings screen for AETHER Renderer.
 * Built natively on GuiScreen + LWJGL2/Minecraft drawing to avoid LWJGL 3 native conflicts.
 */
public final class AetherGuiScreen extends GuiScreen {

    private enum Tab {
        PROFILES("Profiles"),
        LIGHTING("Lighting & Shadows"),
        ENVIRONMENT("World & Water"),
        DIAGNOSTICS("Performance & GPU");

        final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    private final GuiScreen parentScreen;
    private final AetherMod mod;
    private final List<AetherWidget> widgets = new ArrayList<AetherWidget>();
    private Tab activeTab = Tab.PROFILES;

    public AetherGuiScreen(GuiScreen parentScreen, AetherMod mod) {
        this.parentScreen = parentScreen;
        this.mod = mod;
    }

    @Override
    public void initGui() {
        rebuildWidgets();
    }

    private void rebuildWidgets() {
        widgets.clear();

        final AetherConfig cfg = mod.getConfig();
        final AetherEngine engine = mod.getEngine();
        final GpuCapabilityReport rep = engine.getCapabilityReport();

        int panelW = Math.min(480, this.width - 28);
        int panelX = (this.width - panelW) / 2;
        int topY = 22;

        // Top master toggle + Reset + Done buttons
        widgets.add(new AetherButton(panelX + panelW - 196, topY + 6, 62, 18,
                cfg.enabled ? "AETHER: ON" : "AETHER: OFF", new Runnable() {
            @Override
            public void run() {
                cfg.enabled = !cfg.enabled;
                cfg.save();
                rebuildWidgets();
            }
        }));
        widgets.add(new AetherButton(panelX + panelW - 130, topY + 6, 58, 18, "Reset", new Runnable() {
            @Override
            public void run() {
                cfg.resetToDefault();
                engine.getDynamicQuality().syncWithProfile(cfg.profile);
                rebuildWidgets();
            }
        }));
        widgets.add(new AetherButton(panelX + panelW - 68, topY + 6, 58, 18, "Done", new Runnable() {
            @Override
            public void run() {
                cfg.save();
                mc.displayGuiScreen(parentScreen);
            }
        }));

        // Navigation tabs
        int tabCount = Tab.values().length;
        int tabW = (panelW - 20 - (tabCount - 1) * 4) / tabCount;
        int tabY = topY + 46;
        for (int i = 0; i < tabCount; i++) {
            final Tab tab = Tab.values()[i];
            AetherButton tb = new AetherButton(panelX + 10 + i * (tabW + 4), tabY, tabW, 18, tab.title, new Runnable() {
                @Override
                public void run() {
                    activeTab = tab;
                    rebuildWidgets();
                }
            });
            tb.setActiveHighlight(activeTab == tab);
            widgets.add(tb);
        }

        int contentX = panelX + 12;
        int contentW = panelW - 24;
        int y = tabY + 26;
        int rowH = 18;
        int gap = 4;

        String fboReason = (rep != null && !rep.canRunPostShaders()) ? "Requires GL 2.0 + FBO" : null;
        String depthReason = (rep != null && !rep.canSampleDepth()) ? "Requires Depth Blit" : fboReason;

        if (activeTab == Tab.PROFILES) {
            int pBtnW = (contentW - 12) / 4;
            QualityProfile[] presets = new QualityProfile[] {
                    QualityProfile.POTATO, QualityProfile.LOW, QualityProfile.BALANCED, QualityProfile.HIGH
            };
            for (int i = 0; i < presets.length; i++) {
                final QualityProfile preset = presets[i];
                AetherButton pb = new AetherButton(contentX + i * (pBtnW + 4), y, pBtnW, 22, preset.getDisplayName(), new Runnable() {
                    @Override
                    public void run() {
                        cfg.applyProfile(preset);
                        engine.getDynamicQuality().syncWithProfile(preset);
                        cfg.save();
                        rebuildWidgets();
                    }
                });
                pb.setActiveHighlight(cfg.profile == preset);
                widgets.add(pb);
            }
            y += 28;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Dynamic Quality Auto-Scaling", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.dynamicQualityEnabled; }
                @Override public void set(boolean v) { cfg.dynamicQualityEnabled = v; cfg.save(); }
            }, null));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Dynamic Target FPS", 20f, 90f, 5f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.dynamicTargetFps; }
                @Override public void set(float v) { cfg.dynamicTargetFps = Math.round(v); }
                @Override public String format(float v) { return Math.round(v) + " FPS"; }
            }));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Internal Render Scale", 0.50f, 1.00f, 0.05f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.renderScale; }
                @Override public void set(float v) { cfg.renderScale = v; cfg.markCustom(); }
                @Override public String format(float v) { return Math.round(v * 100f) + "%"; }
            }));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Tone Mapping & Color Grading", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.postProcessEnabled; }
                @Override public void set(boolean v) { cfg.postProcessEnabled = v; cfg.markCustom(); }
            }, fboReason));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Subtle Bloom", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.bloomEnabled; }
                @Override public void set(boolean v) { cfg.bloomEnabled = v; cfg.markCustom(); }
            }, fboReason));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Subtle Vignette", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.vignetteEnabled; }
                @Override public void set(boolean v) { cfg.vignetteEnabled = v; cfg.markCustom(); }
            }, fboReason));
        } else if (activeTab == Tab.LIGHTING) {
            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Atmospheric Lighting & Grading", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.lightingEnabled; }
                @Override public void set(boolean v) { cfg.lightingEnabled = v; cfg.markCustom(); }
            }, fboReason));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Screen-Space AO (Half-Res)", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.ssaoEnabled; }
                @Override public void set(boolean v) { cfg.ssaoEnabled = v; cfg.markCustom(); }
            }, depthReason));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "God & Moon Rays (Through Leaves)", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.godRaysEnabled; }
                @Override public void set(boolean v) { cfg.godRaysEnabled = v; cfg.moonRaysEnabled = v; cfg.markCustom(); }
            }, depthReason));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Sun Optical Lens Flare", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.lensFlareEnabled; }
                @Override public void set(boolean v) { cfg.lensFlareEnabled = v; cfg.markCustom(); }
            }, depthReason));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Directional Shadows", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.shadowsEnabled; }
                @Override public void set(boolean v) { cfg.shadowsEnabled = v; cfg.markCustom(); }
            }, depthReason));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Shadow Map Resolution", 256f, 2048f, 256f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.shadowResolution; }
                @Override public void set(float v) { cfg.shadowResolution = AetherConfig.sanitizeShadowRes(Math.round(v)); cfg.markCustom(); }
                @Override public String format(float v) { int r = AetherConfig.sanitizeShadowRes(Math.round(v)); return r + "x" + r; }
            }));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Shadow Distance", 12f, 64f, 4f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.shadowDistance; }
                @Override public void set(float v) { cfg.shadowDistance = v; cfg.markCustom(); }
                @Override public String format(float v) { return Math.round(v) + " blocks"; }
            }));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Fog Density", 0.0f, 1.5f, 0.05f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.fogDensity; }
                @Override public void set(float v) { cfg.fogDensity = v; cfg.fogEnabled = v > 0.01f; cfg.markCustom(); }
                @Override public String format(float v) { return String.format("%.2f", v); }
            }));
        } else if (activeTab == Tab.ENVIRONMENT) {
            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Procedural Sky & Stars", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.skyEnabled; }
                @Override public void set(boolean v) { cfg.skyEnabled = v; cfg.markCustom(); }
            }, null));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Procedural Clouds", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.cloudsEnabled; }
                @Override public void set(boolean v) { cfg.cloudsEnabled = v; cfg.markCustom(); }
            }, null));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "3D Volumetric Clouds", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.volumetricCloudsEnabled; }
                @Override public void set(boolean v) { cfg.volumetricCloudsEnabled = v; cfg.markCustom(); }
            }, null));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Falling Leaf Particles", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.fallingLeavesEnabled; }
                @Override public void set(boolean v) { cfg.fallingLeavesEnabled = v; cfg.markCustom(); }
            }, null));
            y += rowH + gap;

            widgets.add(new AetherToggle(contentX, y, contentW, rowH, "Animated Water & Reflections", new AetherToggle.ValueAccess() {
                @Override public boolean get() { return cfg.waterEnabled; }
                @Override public void set(boolean v) { cfg.waterEnabled = v; cfg.markCustom(); }
            }, null));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Water Wave Strength", 0.0f, 1.5f, 0.05f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.waterWaveStrength; }
                @Override public void set(float v) { cfg.waterWaveStrength = v; cfg.markCustom(); }
                @Override public String format(float v) { return String.format("%.2f", v); }
            }));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Vegetation Wind Strength", 0.0f, 2.0f, 0.05f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.windStrength; }
                @Override public void set(float v) { cfg.windStrength = v; cfg.vegetationWindEnabled = v > 0.01f; cfg.markCustom(); }
                @Override public String format(float v) { return String.format("%.2f", v); }
            }));
            y += rowH + gap;

            widgets.add(new AetherSlider(contentX, y, contentW, rowH, "Particle Density", 0.1f, 1.5f, 0.05f, new AetherSlider.FloatAccess() {
                @Override public float get() { return cfg.particleDensity; }
                @Override public void set(float v) { cfg.particleDensity = v; cfg.markCustom(); }
                @Override public String format(float v) { return Math.round(v * 100f) + "%"; }
            }));
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        int panelW = Math.min(480, this.width - 28);
        int panelH = Math.min(278, this.height - 32);
        int panelX = (this.width - panelW) / 2;
        int panelY = 22;

        // Minimalist dark slate container
        Gui.drawRect(panelX, panelY, panelX + panelW, panelY + panelH, 0xDC0F131A);
        Gui.drawRect(panelX, panelY, panelX + panelW, panelY + 1, 0xFF334155);
        Gui.drawRect(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, 0xFF334155);
        Gui.drawRect(panelX, panelY, panelX + 1, panelY + panelH, 0xFF334155);
        Gui.drawRect(panelX + panelW - 1, panelY, panelX + panelW, panelY + panelH, 0xFF334155);

        AetherConfig cfg = mod.getConfig();
        AetherEngine engine = mod.getEngine();
        FrameTimeMonitor ftm = engine.getFrameTimeMonitor();
        GpuCapabilityReport rep = engine.getCapabilityReport();

        fontRendererObj.drawStringWithShadow("AETHER Renderer", panelX + 12, panelY + 10, 0xFF4CC3FF);
        String profileTag = "Profile: " + cfg.profile.getDisplayName()
                + (cfg.dynamicQualityEnabled ? " (Auto)" : "");
        fontRendererObj.drawString(profileTag, panelX + 12, panelY + 22, 0xFF94A3B8);

        String gpuText = rep != null ? rep.gpuRenderer : "Probing GPU...";
        if (gpuText.length() > 36) {
            gpuText = gpuText.substring(0, 33) + "...";
        }
        String perfLine = String.format("%s  |  %.1f FPS (%.2f ms, AETHER +%.2f ms)",
                gpuText, ftm.getSmoothedFps(), ftm.getSmoothedFrameTimeMs(), ftm.getAetherOverheadMs());
        fontRendererObj.drawString(perfLine, panelX + 12, panelY + 34, 0xFFCBD5E1);

        for (int i = 0; i < widgets.size(); i++) {
            widgets.get(i).draw(fontRendererObj, mouseX, mouseY);
        }

        if (activeTab == Tab.DIAGNOSTICS) {
            drawDiagnostics(panelX + 14, panelY + 96, panelW - 28, rep, ftm, engine);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawDiagnostics(int x, int y, int w, GpuCapabilityReport rep, FrameTimeMonitor ftm, AetherEngine engine) {
        if (rep == null) {
            fontRendererObj.drawString("GPU capabilities will appear after first world render frame.", x, y, 0xFF94A3B8);
            return;
        }
        fontRendererObj.drawString("OpenGL: " + rep.glVersion + "  |  GLSL: " + rep.glslVersion, x, y, 0xFFE2E8F0);
        y += 12;
        fontRendererObj.drawString("FBO: " + rep.fboBackendName + "  |  DepthBlit: " + rep.canSampleDepth()
                + "  |  FloatTex: " + rep.floatTextureSupported, x, y, 0xFF94A3B8);
        y += 12;
        fontRendererObj.drawString("OptiFine: " + engine.getOptiFineCompat().getStatusLabel(), x, y, 0xFFCBD5E1);
        y += 12;
        fontRendererObj.drawString(String.format("1%% Low: %.1f FPS  |  Tracked GL Handles: %d",
                ftm.getOnePercentLowFps(), engine.getTrackedResourceCount()), x, y, 0xFF9EE4FF);
        y += 14;

        List<AetherEffect> effects = engine.getPipeline().getAllEffects();
        for (int i = 0; i < effects.size(); i++) {
            AetherEffect eff = effects.get(i);
            String status;
            int col;
            if (!eff.isEnabled(mod.getConfig())) {
                status = "OFF";
                col = 0xFF64748B;
            } else if (eff.getDisableReason() != null) {
                status = eff.getDisableReason();
                col = 0xFFF87171;
            } else {
                status = String.format("%.2f ms", eff.getLastCpuTimeMs());
                col = 0xFF5CF2B8;
            }
            fontRendererObj.drawString(eff.getDisplayName(), x, y, 0xFFCBD5E1);
            int sw = fontRendererObj.getStringWidth(status);
            fontRendererObj.drawString(status, x + w - sw, y, col);
            y += 12;
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        for (int i = 0; i < widgets.size(); i++) {
            if (widgets.get(i).mouseClicked(mouseX, mouseY, mouseButton)) {
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        for (int i = 0; i < widgets.size(); i++) {
            widgets.get(i).mouseDragged(mouseX, mouseY);
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        for (int i = 0; i < widgets.size(); i++) {
            widgets.get(i).mouseReleased(mouseX, mouseY, state);
        }
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void onGuiClosed() {
        mod.getConfig().save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
