package com.aether;

import com.aether.util.GlslCompat;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Validates every bundled GLSL shader asset against OpenGL 2.1 / GLSL 1.20 constraints.
 */
public class GlslShaderSyntaxTest {

    @Test
    public void testAllShadersConformToGlsl120() throws Exception {
        File shaderDir = new File("src/main/resources/assets/aether/shaders");
        assertTrue("Shader directory must exist: " + shaderDir.getPath(), shaderDir.isDirectory());

        File[] files = shaderDir.listFiles();
        assertNotNull(files);
        assertTrue("Expected at least 15 shader files", files.length >= 15);

        for (File file : files) {
            if (!file.getName().endsWith(".vsh") && !file.getName().endsWith(".fsh")) {
                continue;
            }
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

            List<String> issues = GlslCompat.validateGlsl120(file.getName(), sb.toString());
            assertTrue("GLSL 1.20 violation in " + file.getName() + ": " + issues, issues.isEmpty());
        }
    }
}
