package com.greca.clapcontrol;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import com.greca.clapcontrol.audio.AudioInputManager;
import com.greca.clapcontrol.audio.SoundActionPlayer;
import com.greca.clapcontrol.databinding.ActivityMainBinding;

public final class MainActivity extends Activity {
    private static final int REQUEST_RECORD_AUDIO = 1001;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final java.util.concurrent.atomic.AtomicInteger sensitivity =
            new java.util.concurrent.atomic.AtomicInteger(65);

    private ActivityMainBinding binding;
    private AudioInputManager audioInputManager;
    private SoundActionPlayer soundActionPlayer;
    private int impulseCount;
    private boolean listening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // The XML resource contains a format pattern. Render its initial value explicitly.
        binding.levelText.setText(getString(R.string.level_format, 0f));

        audioInputManager = new AudioInputManager(new AudioListener(), sensitivity::get);
        soundActionPlayer = new SoundActionPlayer();

        binding.startButton.setOnClickListener(view -> requestStart());
        binding.stopButton.setOnClickListener(view -> stopListening(false));
        binding.sensitivitySeekBar.setOnSeekBarChangeListener(
                new android.widget.SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(android.widget.SeekBar seekBar, int progress,
                                                  boolean fromUser) {
                        int value = Math.max(0, Math.min(100, progress));
                        sensitivity.set(value);
                        binding.sensitivityText.setText(
                                getString(R.string.sensitivity_format, value));
                    }

                    @Override
                    public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
                        // No separate action is needed while dragging the control.
                    }

                    @Override
                    public void onStopTrackingTouch(android.widget.SeekBar seekBar) {
                        // The worker reads the latest value for the next audio frame.
                    }
                });

        binding.countText.setText(getString(R.string.clap_count, impulseCount));
        binding.sensitivityText.setText(
                getString(R.string.sensitivity_format, sensitivity.get()));
        updatePermissionStatus();
        updateListeningUi();
    }

    private void requestStart() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startListening();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.permission_title)
                .setMessage(R.string.permission_explanation)
                .setNegativeButton(android.R.string.cancel, (dialog, which) ->
                        binding.eventText.setText(R.string.permission_denied))
                .setPositiveButton(R.string.continue_permission, (dialog, which) ->
                        requestPermissions(
                                new String[]{Manifest.permission.RECORD_AUDIO},
                                REQUEST_RECORD_AUDIO))
                .show();
    }

    private void startListening() {
        binding.eventText.setText("");
        boolean started = audioInputManager.start();
        if (!started) {
            listening = false;
            binding.eventText.setText(R.string.audio_unavailable);
        } else {
            listening = true;
        }
        updatePermissionStatus();
        updateListeningUi();
    }

    private void stopListening(boolean dueToBackground) {
        if (audioInputManager != null) {
            audioInputManager.stop();
        }
        listening = false;
        updateListeningUi();
        if (dueToBackground && binding != null) {
            binding.eventText.setText(R.string.stop_reason_background);
        }
    }

    private void updateListeningUi() {
        if (binding == null) {
            return;
        }
        binding.statusText.setText(listening
                ? R.string.state_listening
                : R.string.state_stopped);
        binding.startButton.setEnabled(!listening);
        binding.stopButton.setEnabled(listening);
    }

    private void updatePermissionStatus() {
        if (binding == null) {
            return;
        }
        boolean granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        binding.permissionText.setText(getString(
                R.string.microphone_status,
                getString(granted ? R.string.permission_granted : R.string.permission_missing)));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_RECORD_AUDIO) {
            return;
        }
        updatePermissionStatus();
        if (grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else {
            binding.eventText.setText(R.string.permission_denied);
            stopListening(false);
        }
    }

    @Override
    protected void onStop() {
        if (listening) {
            stopListening(true);
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (audioInputManager != null) {
            audioInputManager.stop();
        }
        if (soundActionPlayer != null) {
            soundActionPlayer.release();
        }
        mainHandler.removeCallbacksAndMessages(null);
        binding = null;
        super.onDestroy();
    }

    private final class AudioListener implements AudioInputManager.Listener {
        @Override
        public void onLevel(float normalizedRms) {
            mainHandler.post(() -> {
                if (binding == null || !listening) {
                    return;
                }
                binding.levelText.setText(getString(R.string.level_format, normalizedRms));
                binding.levelProgress.setProgress(Math.min(1000, Math.round(normalizedRms * 1000f)));
            });
        }

        @Override
        public void onImpulse(float normalizedRms) {
            mainHandler.post(() -> {
                if (binding == null || !listening) {
                    return;
                }
                impulseCount++;
                binding.countText.setText(getString(R.string.clap_count, impulseCount));
                binding.eventText.setText(R.string.event_detected);
                binding.levelText.setText(getString(R.string.level_format, normalizedRms));
                soundActionPlayer.play();
            });
        }

        @Override
        public void onError(String message) {
            mainHandler.post(() -> {
                if (binding == null) {
                    return;
                }
                audioInputManager.stop();
                listening = false;
                binding.eventText.setText(message);
                updateListeningUi();
            });
        }
    }
}
