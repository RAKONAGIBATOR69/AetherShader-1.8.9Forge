package com.aether.performance;

/**
 * Immutable snapshot of detected GPU / OpenGL 2.1 capabilities for diagnostics, logging, and GUI display.
 */
public final class GpuCapabilityReport {

    public final String gpuRenderer;
    public final String gpuVendor;
    public final String glVersion;
    public final String glslVersion;
    public final boolean openGl20;
    public final boolean openGl21;
    public final boolean openGl30;
    public final String fboBackendName;
    public final boolean fboSupported;
    public final boolean depthTextureSupported;
    public final boolean framebufferBlitSupported;
    public final boolean floatTextureSupported;
    public final boolean npotSupported;
    public final boolean vboSupported;
    public final int maxTextureSize;
    public final String supportedExtensionsSummary;

    public GpuCapabilityReport(
            String gpuRenderer,
            String gpuVendor,
            String glVersion,
            String glslVersion,
            boolean openGl20,
            boolean openGl21,
            boolean openGl30,
            String fboBackendName,
            boolean fboSupported,
            boolean depthTextureSupported,
            boolean framebufferBlitSupported,
            boolean floatTextureSupported,
            boolean npotSupported,
            boolean vboSupported,
            int maxTextureSize,
            String supportedExtensionsSummary) {
        this.gpuRenderer = gpuRenderer;
        this.gpuVendor = gpuVendor;
        this.glVersion = glVersion;
        this.glslVersion = glslVersion;
        this.openGl20 = openGl20;
        this.openGl21 = openGl21;
        this.openGl30 = openGl30;
        this.fboBackendName = fboBackendName;
        this.fboSupported = fboSupported;
        this.depthTextureSupported = depthTextureSupported;
        this.framebufferBlitSupported = framebufferBlitSupported;
        this.floatTextureSupported = floatTextureSupported;
        this.npotSupported = npotSupported;
        this.vboSupported = vboSupported;
        this.maxTextureSize = maxTextureSize;
        this.supportedExtensionsSummary = supportedExtensionsSummary;
    }

    public boolean canRunPostShaders() {
        return openGl20 && fboSupported;
    }

    public boolean canSampleDepth() {
        return fboSupported && depthTextureSupported && framebufferBlitSupported;
    }
}
