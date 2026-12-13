package com.greca.clapcontrol.audio;

/** Detects short, high-energy impulses in a stream of normalized RMS values. */
public final class ClapDetector {
    public static final long DEFAULT_COOLDOWN_MS = 800L;

    private static final float INITIAL_BACKGROUND = 0.004f;
    private static final float MIN_BACKGROUND = 0.001f;
    private static final float BACKGROUND_ALPHA = 0.035f;
    private static final float CALIBRATION_ALPHA = 0.15f;
    private static final long CALIBRATION_DURATION_MS = 500L;

    private final long cooldownMs;
    private float backgroundRms = INITIAL_BACKGROUND;
    private float previousRms;
    private long lastEventAtMs = -1L;
    private long calibrationStartedAtMs = -1L;

    public ClapDetector() {
        this(DEFAULT_COOLDOWN_MS);
    }

    public ClapDetector(long cooldownMs) {
        if (cooldownMs < 0L) {
            throw new IllegalArgumentException("cooldownMs must not be negative");
        }
        this.cooldownMs = cooldownMs;
    }

    /**
     * Processes one RMS frame. Sensitivity is in the inclusive range 0..100.
     * Returns true once for a qualifying rising impulse outside the cooldown.
     */
    public synchronized boolean process(float rms, long timestampMs, int sensitivity) {
        if (Float.isNaN(rms) || Float.isInfinite(rms) || rms < 0f) {
            return false;
        }

        if (calibrationStartedAtMs < 0L) {
            calibrationStartedAtMs = timestampMs;
        }
        if (timestampMs - calibrationStartedAtMs < CALIBRATION_DURATION_MS) {
            backgroundRms = Math.max(
                    MIN_BACKGROUND,
                    backgroundRms + CALIBRATION_ALPHA * (rms - backgroundRms));
            previousRms = rms;
            return false;
        }

        int safeSensitivity = Math.max(0, Math.min(100, sensitivity));
        float sensitivityRatio = safeSensitivity / 100f;
        float thresholdMultiplier = 2.6f - (1.8f * sensitivityRatio);
        float absoluteFloor = 0.025f - (0.015f * sensitivityRatio);
        float minimumRise = 0.018f - (0.010f * sensitivityRatio);
        float threshold = Math.max(absoluteFloor, backgroundRms * thresholdMultiplier);

        boolean risingImpulse = rms >= threshold
                && (rms - backgroundRms) >= minimumRise
                && previousRms < threshold;
        boolean outsideCooldown = lastEventAtMs < 0L
                || timestampMs - lastEventAtMs >= cooldownMs;
        boolean detected = risingImpulse && outsideCooldown;

        if (detected) {
            lastEventAtMs = timestampMs;
        } else if (rms < Math.max(threshold, backgroundRms * 2.2f)) {
            backgroundRms = Math.max(
                    MIN_BACKGROUND,
                    backgroundRms + BACKGROUND_ALPHA * (rms - backgroundRms));
        }

        previousRms = rms;
        return detected;
    }

    public synchronized float getBackgroundRms() {
        return backgroundRms;
    }

    public synchronized void reset() {
        backgroundRms = INITIAL_BACKGROUND;
        previousRms = 0f;
        lastEventAtMs = -1L;
        calibrationStartedAtMs = -1L;
    }
}
