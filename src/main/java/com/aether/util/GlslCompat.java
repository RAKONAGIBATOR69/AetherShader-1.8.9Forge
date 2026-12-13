package com.aether.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java validator and preprocessor for GLSL 1.20 (OpenGL 2.1) shader sources.
 * Ensures shaders avoid OpenGL 3.0+ / GLSL 1.30+ constructs that fail on legacy Intel HD / OpenGL 2.1 drivers.
 */
public final class GlslCompat {

    private static final String[] FORBIDDEN_TOKENS_IN_GLSL_120 = new String[] {
        "layout(",
        "in vec",
        "out vec",
        "texture(",
        "texelFetch(",
        "gl_VertexID",
        "gl_InstanceID",
        "uint ",
        "uvec"
    };

    private GlslCompat() {
    }

    /**
     * Prepends #version 120 and optional preprocessor defines cleanly if missing.
     */
    public static String preprocess(String source, String[] defines) {
        if (source == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(source.length() + 256);
        String trimmed = source.trim();
        boolean hasVersion = trimmed.startsWith("#version");
        if (!hasVersion) {
            sb.append("#version 120\n");
            if (defines != null) {
                for (String def : defines) {
                    if (def != null && !def.isEmpty()) {
                        sb.append("#define ").append(def).append('\n');
                    }
                }
            }
            sb.append(source);
            return sb.toString();
        }

        int firstNewline = source.indexOf('\n');
        if (firstNewline < 0) {
            return source;
        }
        sb.append(source, 0, firstNewline + 1);
        if (defines != null) {
            for (String def : defines) {
                if (def != null && !def.isEmpty()) {
                    sb.append("#define ").append(def).append('\n');
                }
            }
        }
        sb.append(source.substring(firstNewline + 1));
        return sb.toString();
    }

    /**
     * Checks a GLSL source for directives/tokens incompatible with GLSL 1.20 / OpenGL 2.1.
     *
     * @return list of human-readable compatibility warnings/errors (empty if valid).
     */
    public static List<String> validateGlsl120(String shaderName, String source) {
        List<String> issues = new ArrayList<String>();
        if (source == null || source.trim().isEmpty()) {
            issues.add(shaderName + ": shader source is empty");
            return issues;
        }
        String[] lines = source.split("\r?\n");
        boolean foundVersion = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.startsWith("//")) {
                continue;
            }
            if (line.startsWith("#version")) {
                foundVersion = true;
                if (!line.startsWith("#version 120")) {
                    issues.add(shaderName + ":" + (i + 1) + " must declare #version 120, found: " + line);
                }
            }
            for (String forbidden : FORBIDDEN_TOKENS_IN_GLSL_120) {
                if (line.contains(forbidden)) {
                    // Allow "varying" / "attribute" / "texture2D(" while catching GLSL 1.30+ "texture("
                    if ("texture(".equals(forbidden) && (line.contains("texture2D(") || line.contains("shadow2D("))) {
                        continue;
                    }
                    issues.add(shaderName + ":" + (i + 1) + " uses GLSL 1.30+ token '" + forbidden + "'");
                }
            }
        }
        if (!foundVersion) {
            issues.add(shaderName + ": missing #version 120 header");
        }
        return issues;
    }
}
