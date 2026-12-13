package com.aether.performance;

import com.aether.config.AetherConfig;
import com.aether.util.AetherLogger;

/**
 * Automatic dynamic quality scaler with hysteresis, sustained budget checks,
 * and cooldown periods so quality never oscillates frame-to-frame.
 */
public final class DynamicQualityController {

    private static final float COOLDOWN_SECONDS = 6.0f;
    private static final float DOWNGRADE_HOLD_SECONDS = 2.5f;
    private static final float UPGRADE_HOLD_SECONDS = 8.0f;

    private float cooldownTimerSec = 0.0f;
    private float overBudgetDurationSec = 0.0f;
    private float underBudgetDurationSec = 0.0f;
    private QualityProfile activeManagedProfile;

    public DynamicQualityController(QualityProfile initialProfile) {
        this.activeManagedProfile = (initialProfile == QualityProfile.CUSTOM) ? QualityProfile.BALANCED : initialProfile;
    }

    /**
     * Evaluates frame timing and adjusts quality preset when dynamicQualityEnabled is true.
     *
     * @return true if profile was changed this tick
     */
    public boolean update(AetherConfig config, FrameTimeMonitor monitor, float deltaSeconds) {
        if (config == null || monitor == null || !config.enabled || !config.dynamicQualityEnabled) {
            overBudgetDurationSec = 0.0f;
            underBudgetDurationSec = 0.0f;
            return false;
        }

        // Respect explicit CUSTOM mode unless user chose a managed profile or enabled auto-scaling
        if (config.profile != QualityProfile.CUSTOM) {
            activeManagedProfile = config.profile;
        }

        if (cooldownTimerSec > 0.0f) {
            cooldownTimerSec = Math.max(0.0f, cooldownTimerSec - deltaSeconds);
            return false;
        }

        float targetBudgetMs = 1000.0f / Math.max(20, config.dynamicTargetFps);
        float smoothedMs = monitor.getSmoothedFrameTimeMs();

        // Hysteresis band: downgrade above +15% of budget; upgrade only below 72% of budget
        float downgradeThresholdMs = targetBudgetMs * 1.15f;
        float upgradeThresholdMs = targetBudgetMs * 0.72f;

        if (smoothedMs > downgradeThresholdMs) {
            underBudgetDurationSec = 0.0f;
            overBudgetDurationSec += deltaSeconds;
            if (overBudgetDurationSec >= DOWNGRADE_HOLD_SECONDS) {
                QualityProfile next = activeManagedProfile.stepDown();
                if (next != activeManagedProfile) {
                    activeManagedProfile = next;
                    config.applyProfilePreservingUserLocks(next);
                    cooldownTimerSec = COOLDOWN_SECONDS;
                    overBudgetDurationSec = 0.0f;
                    AetherLogger.info("DynamicQuality lowered profile to {} (frame time: {} ms, budget: {} ms)",
                            next.getDisplayName(), String.format("%.2f", smoothedMs), String.format("%.2f", targetBudgetMs));
                    return true;
                }
            }
        } else if (smoothedMs < upgradeThresholdMs) {
            overBudgetDurationSec = 0.0f;
            underBudgetDurationSec += deltaSeconds;
            if (underBudgetDurationSec >= UPGRADE_HOLD_SECONDS) {
                QualityProfile next = activeManagedProfile.stepUp();
                // Do not step above user's configured max profile ceiling if set
                if (next != activeManagedProfile && next.ordinal() <= config.dynamicMaxProfile.ordinal()) {
                    activeManagedProfile = next;
                    config.applyProfilePreservingUserLocks(next);
                    cooldownTimerSec = COOLDOWN_SECONDS * 1.5f;
                    underBudgetDurationSec = 0.0f;
                    AetherLogger.info("DynamicQuality raised profile to {} (frame time: {} ms)",
                            next.getDisplayName(), String.format("%.2f", smoothedMs));
                    return true;
                }
            }
        } else {
            // Inside deadzone: decay timers gently
            overBudgetDurationSec = Math.max(0.0f, overBudgetDurationSec - deltaSeconds * 0.5f);
            underBudgetDurationSec = Math.max(0.0f, underBudgetDurationSec - deltaSeconds * 0.5f);
        }

        return false;
    }

    public QualityProfile getActiveManagedProfile() {
        return activeManagedProfile;
    }

    public void syncWithProfile(QualityProfile profile) {
        if (profile != null && profile != QualityProfile.CUSTOM) {
            this.activeManagedProfile = profile;
        }
        this.overBudgetDurationSec = 0.0f;
        this.underBudgetDurationSec = 0.0f;
    }
}
