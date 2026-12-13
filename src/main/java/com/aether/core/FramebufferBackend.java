package com.aether.core;

import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.EXTFramebufferBlit;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Abstracts OpenGL Framebuffer Object operations across Core GL 3.0, ARB_framebuffer_object,
 * and EXT_framebuffer_object for maximum compatibility on legacy OpenGL 2.1 GPUs.
 */
public enum FramebufferBackend {
    CORE_GL30("Core GL 3.0"),
    ARB_FBO("ARB_framebuffer_object"),
    EXT_FBO("EXT_framebuffer_object"),
    NONE("Unsupported");

    private final String label;

    FramebufferBackend(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public int genFramebuffer() {
        switch (this) {
            case CORE_GL30:
                return GL30.glGenFramebuffers();
            case ARB_FBO:
                return ARBFramebufferObject.glGenFramebuffers();
            case EXT_FBO:
                return EXTFramebufferObject.glGenFramebuffersEXT();
            default:
                return 0;
        }
    }

    public void deleteFramebuffer(int fbo) {
        if (fbo <= 0) return;
        switch (this) {
            case CORE_GL30:
                GL30.glDeleteFramebuffers(fbo);
                break;
            case ARB_FBO:
                ARBFramebufferObject.glDeleteFramebuffers(fbo);
                break;
            case EXT_FBO:
                EXTFramebufferObject.glDeleteFramebuffersEXT(fbo);
                break;
            default:
                break;
        }
    }

    public void bindFramebuffer(int fbo) {
        switch (this) {
            case CORE_GL30:
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
                break;
            case ARB_FBO:
                ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_FRAMEBUFFER, fbo);
                break;
            case EXT_FBO:
                EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, fbo);
                break;
            default:
                break;
        }
    }

    public void attachColorTexture2D(int texId) {
        switch (this) {
            case CORE_GL30:
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texId, 0);
                break;
            case ARB_FBO:
                ARBFramebufferObject.glFramebufferTexture2D(ARBFramebufferObject.GL_FRAMEBUFFER,
                        ARBFramebufferObject.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texId, 0);
                break;
            case EXT_FBO:
                EXTFramebufferObject.glFramebufferTexture2DEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT,
                        EXTFramebufferObject.GL_COLOR_ATTACHMENT0_EXT, GL11.GL_TEXTURE_2D, texId, 0);
                break;
            default:
                break;
        }
    }

    public void attachDepthTexture2D(int texId) {
        switch (this) {
            case CORE_GL30:
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, texId, 0);
                break;
            case ARB_FBO:
                ARBFramebufferObject.glFramebufferTexture2D(ARBFramebufferObject.GL_FRAMEBUFFER,
                        ARBFramebufferObject.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, texId, 0);
                break;
            case EXT_FBO:
                EXTFramebufferObject.glFramebufferTexture2DEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT,
                        EXTFramebufferObject.GL_DEPTH_ATTACHMENT_EXT, GL11.GL_TEXTURE_2D, texId, 0);
                break;
            default:
                break;
        }
    }

    public int checkStatus() {
        switch (this) {
            case CORE_GL30:
                return GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            case ARB_FBO:
                return ARBFramebufferObject.glCheckFramebufferStatus(ARBFramebufferObject.GL_FRAMEBUFFER);
            case EXT_FBO:
                return EXTFramebufferObject.glCheckFramebufferStatusEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT);
            default:
                return 0;
        }
    }

    public boolean isComplete(int status) {
        switch (this) {
            case CORE_GL30:
                return status == GL30.GL_FRAMEBUFFER_COMPLETE;
            case ARB_FBO:
                return status == ARBFramebufferObject.GL_FRAMEBUFFER_COMPLETE;
            case EXT_FBO:
                return status == EXTFramebufferObject.GL_FRAMEBUFFER_COMPLETE_EXT;
            default:
                return false;
        }
    }

    public int getBoundFramebuffer() {
        switch (this) {
            case CORE_GL30:
                return GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            case ARB_FBO:
                return GL11.glGetInteger(ARBFramebufferObject.GL_FRAMEBUFFER_BINDING);
            case EXT_FBO:
                return GL11.glGetInteger(EXTFramebufferObject.GL_FRAMEBUFFER_BINDING_EXT);
            default:
                return 0;
        }
    }

    public void blitDepthAndColor(int srcFbo, int dstFbo, int srcW, int srcH, int dstW, int dstH,
                                  boolean copyColor, boolean copyDepth) {
        int mask = (copyColor ? GL11.GL_COLOR_BUFFER_BIT : 0) | (copyDepth ? GL11.GL_DEPTH_BUFFER_BIT : 0);
        if (mask == 0) return;

        // Depth blit must use GL_NEAREST per OpenGL spec
        int filter = copyDepth ? GL11.GL_NEAREST : GL11.GL_LINEAR;

        if (this == CORE_GL30) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, srcFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, dstFbo);
            GL30.glBlitFramebuffer(0, 0, srcW, srcH, 0, 0, dstW, dstH, mask, filter);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, dstFbo);
        } else if (this == ARB_FBO) {
            ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_READ_FRAMEBUFFER, srcFbo);
            ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_DRAW_FRAMEBUFFER, dstFbo);
            ARBFramebufferObject.glBlitFramebuffer(0, 0, srcW, srcH, 0, 0, dstW, dstH, mask, filter);
            ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_FRAMEBUFFER, dstFbo);
        } else if (this == EXT_FBO) {
            EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferBlit.GL_READ_FRAMEBUFFER_EXT, srcFbo);
            EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferBlit.GL_DRAW_FRAMEBUFFER_EXT, dstFbo);
            EXTFramebufferBlit.glBlitFramebufferEXT(0, 0, srcW, srcH, 0, 0, dstW, dstH, mask, filter);
            EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, dstFbo);
        }
    }
}
