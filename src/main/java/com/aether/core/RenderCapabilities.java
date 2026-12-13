package com.aether.core;

import com.aether.performance.GpuCapabilityReport;
import com.aether.util.AetherLogger;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

/**
 * Probes runtime OpenGL 2.1 / GLSL 1.20 / FBO / extension capabilities cleanly on the render thread.
 */
public final class RenderCapabilities {

    private GpuCapabilityReport report;
    private FramebufferBackend fboBackend = FramebufferBackend.NONE;

    public void probe() {
        RenderThreadGuard.assertRenderThread();

        ContextCapabilities caps = GLContext.getCapabilities();
        String renderer = safeGlString(GL11.GL_RENDERER);
        String vendor = safeGlString(GL11.GL_VENDOR);
        String glVer = safeGlString(GL11.GL_VERSION);
        String glslVer = caps.OpenGL20 ? safeGlString(GL20.GL_SHADING_LANGUAGE_VERSION) : "Unavailable";

        boolean gl20 = caps.OpenGL20 || (caps.GL_ARB_shader_objects && caps.GL_ARB_vertex_shader && caps.GL_ARB_fragment_shader);
        boolean gl21 = caps.OpenGL21;
        boolean gl30 = caps.OpenGL30;

        if (gl30) {
            fboBackend = FramebufferBackend.CORE_GL30;
        } else if (caps.GL_ARB_framebuffer_object) {
            fboBackend = FramebufferBackend.ARB_FBO;
        } else if (caps.GL_EXT_framebuffer_object) {
            fboBackend = FramebufferBackend.EXT_FBO;
        } else {
            fboBackend = FramebufferBackend.NONE;
        }

        boolean fboSupported = fboBackend != FramebufferBackend.NONE;
        boolean depthTex = caps.OpenGL14 || caps.GL_ARB_depth_texture;
        boolean fboBlit = gl30 || caps.GL_ARB_framebuffer_object || caps.GL_EXT_framebuffer_blit;
        boolean floatTex = gl30 || caps.GL_ARB_texture_float;
        boolean npot = gl20 || caps.GL_ARB_texture_non_power_of_two;
        boolean vbo = caps.OpenGL15 || caps.GL_ARB_vertex_buffer_object;
        int maxTex = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);

        StringBuilder extSummary = new StringBuilder();
        if (fboSupported) extSummary.append("FBO(").append(fboBackend.getLabel()).append(") ");
        if (depthTex) extSummary.append("ARB_depth_texture ");
        if (fboBlit) extSummary.append("FBO_blit ");
        if (floatTex) extSummary.append("ARB_texture_float ");
        if (npot) extSummary.append("NPOT ");
        if (vbo) extSummary.append("VBO ");

        this.report = new GpuCapabilityReport(
                renderer,
                vendor,
                glVer,
                glslVer,
                gl20,
                gl21,
                gl30,
                fboBackend.getLabel(),
                fboSupported,
                depthTex,
                fboBlit,
                floatTex,
                npot,
                vbo,
                maxTex,
                extSummary.toString().trim()
        );

        logCapabilities();
    }

    private void logCapabilities() {
        AetherLogger.info("=== AETHER GPU Capability Report ===");
        AetherLogger.info("GPU Renderer : {} ({})", report.gpuRenderer, report.gpuVendor);
        AetherLogger.info("OpenGL       : {} (GL 2.0: {}, GL 2.1: {}, GL 3.0: {})",
                report.glVersion, report.openGl20, report.openGl21, report.openGl30);
        AetherLogger.info("GLSL Version : {}", report.glslVersion);
        AetherLogger.info("FBO Backend  : {} | DepthTex: {} | Blit: {} | FloatTex: {} | VBO: {} | MaxTex: {}",
                report.fboBackendName, report.depthTextureSupported, report.framebufferBlitSupported,
                report.floatTextureSupported, report.vboSupported, report.maxTextureSize);
        AetherLogger.info("Extensions   : {}", report.supportedExtensionsSummary);
    }

    private static String safeGlString(int name) {
        try {
            String s = GL11.glGetString(name);
            return s != null ? s : "Unknown";
        } catch (Throwable t) {
            return "Unavailable";
        }
    }

    public GpuCapabilityReport getReport() {
        return report;
    }

    public FramebufferBackend getFboBackend() {
        return fboBackend;
    }
}
