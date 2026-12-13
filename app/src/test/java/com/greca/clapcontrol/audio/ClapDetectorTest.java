package com.greca.clapcontrol.audio;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ClapDetectorTest {
    @Test
    public void detectsOneRisingImpulse() {
        ClapDetector detector = new ClapDetector();

        assertFalse(detector.process(0.004f, 0L, 65));
        assertFalse(detector.process(0.004f, 500L, 65));
        assertTrue(detector.process(0.25f, 540L, 65));
        assertFalse(detector.process(0.24f, 560L, 65));
    }

    @Test
    public void blocksAnotherImpulseDuringCooldown() {
        ClapDetector detector = new ClapDetector();

        assertFalse(detector.process(0.004f, 0L, 65));
        assertFalse(detector.process(0.004f, 500L, 65));
        assertTrue(detector.process(0.25f, 540L, 65));
        assertFalse(detector.process(0.005f, 600L, 65));
        assertFalse(detector.process(0.25f, 800L, 65));
        assertFalse(detector.process(0.005f, 850L, 65));
        assertTrue(detector.process(0.25f, 1_350L, 65));
    }

    @Test
    public void ignoresNoiseBelowThreshold() {
        ClapDetector detector = new ClapDetector();

        assertFalse(detector.process(0.004f, 0L, 65));
        assertFalse(detector.process(0.004f, 500L, 65));
        assertFalse(detector.process(0.015f, 550L, 65));
        assertFalse(detector.process(0.009f, 600L, 65));
    }
}
