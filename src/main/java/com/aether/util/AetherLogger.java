package com.aether.util;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Centralized structured logger for AETHER Renderer.
 * Uses Log4j2 bundled with Minecraft Forge 1.8.9.
 */
public final class AetherLogger {

    private static Logger logger = LogManager.getLogger("AETHER");

    private AetherLogger() {
    }

    public static void init(Logger modLog) {
        if (modLog != null) {
            logger = modLog;
        }
    }

    public static void info(String message, Object... args) {
        logger.info("[AETHER] " + message, args);
    }

    public static void warn(String message, Object... args) {
        logger.warn("[AETHER] " + message, args);
    }

    public static void error(String message, Object... args) {
        logger.error("[AETHER] " + message, args);
    }

    public static void error(String message, Throwable throwable) {
        logger.error("[AETHER] " + message, throwable);
    }
}
