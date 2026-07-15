package com.example.myapplication;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

public class SoundSpellActivity extends AppCompatActivity {
    private static final int REQ_AUDIO = 701;
    private SoundWaveView waveView;
    private TextView tvPower;
    private TextView tvSpell;
    private Button btnListen;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean listening;
    private Thread audioThread;
    private AudioRecord recorder;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sound_spell);
        waveView = findViewById(R.id.wave_view);
        tvPower = findViewById(R.id.tv_power);
        tvSpell = findViewById(R.id.tv_spell);
        btnListen = findViewById(R.id.btn_listen);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnListen.setOnClickListener(v -> toggleListen());
    }

    private void toggleListen() {
        if (listening) {
            stopListening();
        } else if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
        } else {
            startListening();
        }
    }

    private void startListening() {
        int bufferSize = AudioRecord.getMinBufferSize(44100,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        recorder = new AudioRecord(MediaRecorder.AudioSource.MIC, 44100,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize);
        recorder.startRecording();
        listening = true;
        btnListen.setText("停止监听");

        audioThread = new Thread(() -> {
            short[] buffer = new short[bufferSize / 2];
            while (listening && recorder != null) {
                int read = recorder.read(buffer, 0, buffer.length);
                long sum = 0;
                for (int i = 0; i < read; i++) sum += Math.abs(buffer[i]);
                float level = Math.min(1f, (sum / Math.max(1f, read)) / 9000f);
                mainHandler.post(() -> updateLevel(level));
            }
        }, "sound-spell");
        audioThread.start();
    }

    private void updateLevel(float level) {
        waveView.setLevel(level);
        int power = Math.round(level * 100);
        tvPower.setText("声波能量 " + power + "%");
        if (power > 72) tvSpell.setText("咒语觉醒：门已经被声音推开");
        else if (power > 38) tvSpell.setText("咒语凝聚：你的声音正在发光");
        else tvSpell.setText("轻声也有魔力，继续靠近麦克风");
    }

    private void stopListening() {
        listening = false;
        btnListen.setText("开始监听");
        if (recorder != null) {
            recorder.stop();
            recorder.release();
            recorder = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopListening();
    }
}
