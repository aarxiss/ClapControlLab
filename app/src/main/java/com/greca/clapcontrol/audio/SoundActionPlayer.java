package com.greca.clapcontrol.audio;

import android.media.AudioManager;
import android.media.ToneGenerator;

/** Plays a short local confirmation tone when an impulse is detected. */
public final class SoundActionPlayer {
    private ToneGenerator toneGenerator;

    public void play() {
        if (toneGenerator == null) {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70);
        }
        toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 140);
    }

    public void release() {
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
    }
}
