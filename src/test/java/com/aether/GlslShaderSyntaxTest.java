package com.aether;

import com.aether.util.GlslCompat;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Validates every bundled GLSL shader asset inside the AETHER Forge mod against OpenGL 2.1 / GLSL 1.20 constraints.
 */
public class GlslShaderSyntaxTest {

    @Test
    public void testAllModShadersConformToGlsl120() throws Exception {
        File shaderDir = new File("src/main/resources/assets/aether/shaders");
        assertTrue("Mod shader directory must exist: " + shaderDir.getPath(), shaderDir.isDirectory());

        List<File> files = collectShaderFiles(shaderDir);
        assertTrue("Expected at least 15 mod shader files", files.size() >= 15);

        for (File file : files) {
            String src = readFile(file);
            List<String> issues = GlslCompat.validateGlsl120(file.getName(), src);
            assertTrue("GLSL 1.20 violation in " + file.getName() + ": " + issues, issues.isEmpty());
        }
    }

    private static List<File> collectShaderFiles(File root) {
        List<File> result = new ArrayList<File>();
        File[] children = root.listFiles();
        if (children == null) {
            return result;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                result.addAll(collectShaderFiles(child));
            } else {
                String name = child.getName();
                if (name.endsWith(".vsh") || name.endsWith(".fsh")) {
                    result.add(child);
                }
            }
        }
        return result;
    }

    private static String readFile(File file) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } finally {
            reader.close();
        }
        return sb.toString();
    }
}
