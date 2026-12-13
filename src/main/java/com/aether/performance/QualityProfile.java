package com.aether.performance;

/**
 * Hardware-tiered performance presets for AETHER Renderer.
 * Every setting remains independently overridable by the user.
 */
public enum QualityProfile {
    POTATO("Potato", "Minimal overhead for Intel HD / legacy OpenGL 2.1 GPUs"),
    LOW("Low", "Lightweight sun shafts, simple shadows, layered clouds, basic water"),
    BALANCED("Balanced", "Soft shadows, half-res SSAO, analytical clouds, low-res water SSR"),
    HIGH("High", "Full shadow map, enhanced clouds, improved SSR & post-processing"),
    CUSTOM("Custom", "User-customized per-effect parameters");

    private final String displayName;
    private final String description;

    QualityProfile(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public static QualityProfile fromName(String name) {
        if (name == null) {
            return BALANCED;
        }
        for (QualityProfile p : values()) {
            if (p.name().equalsIgnoreCase(name.trim())) {
                return p;
            }
        }
        return BALANCED;
    }

    /**
     * Returns the next lower preset for DynamicQualityController, or POTATO if already at minimum.
     */
    public QualityProfile stepDown() {
        switch (this) {
            case HIGH:
                return BALANCED;
            case BALANCED:
                return LOW;
            case LOW:
            case POTATO:
            default:
                return POTATO;
        }
    }

    /**
     * Returns the next higher preset for DynamicQualityController, capped at HIGH.
     */
    public QualityProfile stepUp() {
        switch (this) {
            case POTATO:
                return LOW;
            case LOW:
                return BALANCED;
            case BALANCED:
            case HIGH:
            default:
                return HIGH;
        }
    }
}
