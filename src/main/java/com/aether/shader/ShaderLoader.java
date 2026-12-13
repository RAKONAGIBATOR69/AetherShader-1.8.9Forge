package com.aether.shader;

import com.aether.core.RenderResourceManager;
import com.aether.util.AetherLogger;
import com.aether.util.GlslCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Loads GLSL 1.20 shader files from Minecraft's resource manager (with classpath fallback)
 * and validates them before driver compilation.
 */
public final class ShaderLoader {

    private final RenderResourceManager resourceManager;

    public ShaderLoader(RenderResourceManager resourceManager) {
        this.resourceManager = resourceManager;
    }

    public ShaderProgram load(String name, String vertPath, String fragPath, String... defines) {
        String vertRaw = readShaderText(vertPath);
        String fragRaw = readShaderText(fragPath);
        if (vertRaw == null || fragRaw == null) {
            AetherLogger.error("Missing shader asset(s) for '{}': vert={}, frag={}", name, vertPath, fragPath);
            return null;
        }

        String vertSrc = GlslCompat.preprocess(vertRaw, defines);
        String fragSrc = GlslCompat.preprocess(fragRaw, defines);

        List<String> issues = GlslCompat.validateGlsl120(name + ".vsh", vertSrc);
        issues.addAll(GlslCompat.validateGlsl120(name + ".fsh", fragSrc));
        if (!issues.isEmpty()) {
            for (String issue : issues) {
                AetherLogger.warn("GLSL 1.20 compatibility warning: {}", issue);
            }
        }

        return ShaderProgram.compileAndLink(name, vertSrc, fragSrc, resourceManager);
    }

    private String readShaderText(String relativePath) {
        ResourceLocation loc = new ResourceLocation("aether", relativePath);
        InputStream stream = null;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.getResourceManager() != null) {
                IResource res = mc.getResourceManager().getResource(loc);
                stream = res.getInputStream();
            }
        } catch (IOException ignored) {
            // Fall back to mod classpath resource
        }

        if (stream == null) {
            stream = ShaderLoader.class.getResourceAsStream("/assets/aether/" + relativePath);
        }
        if (stream == null) {
            return null;
        }

        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (IOException e) {
            AetherLogger.error("Failed reading shader '{}': {}", relativePath, e.getMessage());
            return null;
        } finally {
            try {
                reader.close();
            } catch (IOException ignored) {
            }
        }
    }
}
