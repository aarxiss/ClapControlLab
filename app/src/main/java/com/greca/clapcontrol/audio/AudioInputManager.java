package com.greca.clapcontrol.audio;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.SystemClock;

/** Owns the microphone recorder and reads short PCM frames on a worker thread. */
public final class AudioInputManager {
    public interface Listener {
        void onLevel(float normalizedRms);

        void onImpulse(float normalizedRms);

        void onError(String message);
    }

    public interface SensitivityProvider {
        int getSensitivity();
    }

    private static final int[] SAMPLE_RATES = {16_000, 44_100};
    private static final long LEVEL_UPDATE_INTERVAL_MS = 100L;

    private final Object lock = new Object();
    private final Listener listener;
    private final SensitivityProvider sensitivityProvider;
    private final ClapDetector detector = new ClapDetector();

    private volatile boolean running;
    private AudioRecord activeRecorder;
    private Thread workerThread;
    private int activeFrameSamples = 320;

    public AudioInputManager(Listener listener, SensitivityProvider sensitivityProvider) {
        this.listener = listener;
        this.sensitivityProvider = sensitivityProvider;
    }

    /** Starts the recorder. The caller must have RECORD_AUDIO permission. */
    public boolean start() {
        synchronized (lock) {
            if (running) {
                return true;
            }
        }

        AudioRecord recorder = createRecorder();
        if (recorder == null) {
            listener.onError("Аудіовхід недоступний для підтримуваних параметрів.");
            return false;
        }

        try {
            recorder.startRecording();
            if (recorder.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                recorder.release();
                listener.onError("Система не запустила аудіозапис.");
                return false;
            }
        } catch (IllegalStateException | SecurityException exception) {
            recorder.release();
            listener.onError("Немає доступу до мікрофона або він зайнятий іншою програмою.");
            return false;
        }

        synchronized (lock) {
            activeRecorder = recorder;
            activeFrameSamples = Math.max(1, recorder.getSampleRate() / 50);
            running = true;
            detector.reset();
            workerThread = new Thread(() -> readLoop(recorder), "clap-audio-reader");
            workerThread.start();
        }
        return true;
    }

    /** Stops reading and releases AudioRecord, including when read() is blocked. */
    public void stop() {
        AudioRecord recorder;
        Thread thread;
        synchronized (lock) {
            running = false;
            recorder = activeRecorder;
            thread = workerThread;
        }

        if (recorder != null && recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
            try {
                recorder.stop();
            } catch (IllegalStateException ignored) {
                // The read loop may already have stopped the recorder.
            }
        }

        if (thread != null && thread != Thread.currentThread()) {
            try {
                thread.join(1_000L);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        releaseIfCurrent(recorder);
    }

    public boolean isRunning() {
        return running;
    }

    private AudioRecord createRecorder() {
        for (int sampleRate : SAMPLE_RATES) {
            int minimumBytes = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            if (minimumBytes <= 0) {
                continue;
            }

            int bufferBytes = Math.max(minimumBytes * 2, sampleRate / 5 * 2);
            try {
                AudioRecord recorder = new AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferBytes);
                if (recorder.getState() == AudioRecord.STATE_INITIALIZED) {
                    return recorder;
                }
                recorder.release();
            } catch (IllegalArgumentException | SecurityException ignored) {
                // Try the next standard rate; report a single readable error if all fail.
            }
        }
        return null;
    }

    private void readLoop(AudioRecord recorder) {
        short[] samples;
        synchronized (lock) {
            samples = new short[activeFrameSamples];
        }
        long lastLevelUpdate = 0L;
        try {
            while (running) {
                int count = recorder.read(samples, 0, samples.length, AudioRecord.READ_BLOCKING);
                if (count < 0) {
                    if (running) {
                        listener.onError("Помилка читання аудіобуфера: " + count);
                    }
                    break;
                }
                if (count == 0) {
                    continue;
                }

                float rms = calculateNormalizedRms(samples, count);
                long now = SystemClock.elapsedRealtime();
                boolean impulse = detector.process(rms, now, sensitivityProvider.getSensitivity());

                if (now - lastLevelUpdate >= LEVEL_UPDATE_INTERVAL_MS) {
                    listener.onLevel(rms);
                    lastLevelUpdate = now;
                }
                if (impulse) {
                    listener.onImpulse(rms);
                }
            }
        } catch (IllegalStateException exception) {
            if (running) {
                listener.onError("Аудіовхід було перервано системою.");
            }
        } finally {
            synchronized (lock) {
                if (activeRecorder == recorder) {
                    running = false;
                }
            }
            releaseIfCurrent(recorder);
        }
    }

    static float calculateNormalizedRms(short[] samples, int count) {
        if (samples == null || count <= 0 || count > samples.length) {
            return 0f;
        }
        double sumSquares = 0d;
        for (int i = 0; i < count; i++) {
            double normalized = samples[i] / 32768d;
            sumSquares += normalized * normalized;
        }
        return (float) Math.sqrt(sumSquares / count);
    }

    private void releaseIfCurrent(AudioRecord recorder) {
        if (recorder == null) {
            return;
        }
        boolean shouldRelease;
        synchronized (lock) {
            shouldRelease = activeRecorder == recorder;
            if (shouldRelease) {
                activeRecorder = null;
                workerThread = null;
            }
        }
        if (shouldRelease) {
            try {
                recorder.release();
            } catch (IllegalStateException ignored) {
                // Release is best-effort after a platform-side recorder failure.
            }
        }
    }
}
