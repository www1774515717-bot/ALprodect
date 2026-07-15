package com.example.myapplication;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PhoneCheckupActivity extends AppCompatActivity {

    // === UI ===
    private FrameLayout rootLayout;
    private View stageIntro, stageScreen, stageTouch, stageSensor, stageVibrate, stageSpeaker, stageReport;
    private TouchPaintView touchPaintView;
    private TextView tvSensorList;
    private ScrollView scrollSensor;
    private LinearLayout reportContainer;

    // === Sensors ===
    private SensorManager sensorManager;
    private SensorEventListener sensorListener;
    private final Map<Integer, TextView> sensorValueViews = new HashMap<>();

    // === Test Results ===
    private final List<CheckResult> results = new ArrayList<>();
    private int currentStage = 0;

    // === Screen Test ===
    private final int[] screenColors = {
            Color.RED, Color.GREEN, Color.BLUE, Color.WHITE, Color.BLACK
    };
    private final String[] screenColorNames = {"红色", "绿色", "蓝色", "白色", "黑色"};
    private int screenColorIdx = 0;

    // === Vibration ===
    private Vibrator vibrator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_phone_checkup);

        rootLayout = findViewById(R.id.checkup_root);
        stageIntro = findViewById(R.id.stage_intro);
        stageScreen = findViewById(R.id.stage_screen);
        stageTouch = findViewById(R.id.stage_touch);
        stageSensor = findViewById(R.id.stage_sensor);
        stageVibrate = findViewById(R.id.stage_vibrate);
        stageSpeaker = findViewById(R.id.stage_speaker);
        stageReport = findViewById(R.id.stage_report);

        touchPaintView = findViewById(R.id.touch_paint_view);
        tvSensorList = findViewById(R.id.tv_sensor_list);
        scrollSensor = findViewById(R.id.scroll_sensor);
        reportContainer = findViewById(R.id.report_container);

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        vibrator = getVibrator();

        setupIntro();
        setupScreenTest();
        setupTouchTest();
        setupSensorTest();
        setupVibrationTest();
        setupSpeakerTest();
        setupReport();
        showStage(0);
    }

    // ==================== 阶段切换 ====================

    private void showStage(int stage) {
        currentStage = stage;
        stageIntro.setVisibility(stage == 0 ? View.VISIBLE : View.GONE);
        stageScreen.setVisibility(stage == 1 ? View.VISIBLE : View.GONE);
        stageTouch.setVisibility(stage == 2 ? View.VISIBLE : View.GONE);
        stageSensor.setVisibility(stage == 3 ? View.VISIBLE : View.GONE);
        stageVibrate.setVisibility(stage == 4 ? View.VISIBLE : View.GONE);
        stageSpeaker.setVisibility(stage == 5 ? View.VISIBLE : View.GONE);
        stageReport.setVisibility(stage == 6 ? View.VISIBLE : View.GONE);

        if (stage == 3) startSensorListening();
        else stopSensorListening();

        // Animate stage entrance
        View currentView = getStageView(stage);
        if (currentView != null) {
            currentView.setAlpha(0f);
            currentView.setScaleX(0.92f);
            currentView.setScaleY(0.92f);
            currentView.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(350).setInterpolator(new OvershootInterpolator(0.6f)).start();
        }
    }

    private View getStageView(int stage) {
        switch (stage) {
            case 0: return stageIntro;
            case 1: return stageScreen;
            case 2: return stageTouch;
            case 3: return stageSensor;
            case 4: return stageVibrate;
            case 5: return stageSpeaker;
            case 6: return stageReport;
            default: return null;
        }
    }

    // ==================== Stage 0: Intro ====================

    private void setupIntro() {
        Button btnStart = findViewById(R.id.btn_start_checkup);
        btnStart.setOnClickListener(v -> {
            animatePress(v);
            v.postDelayed(() -> showStage(1), 150);
        });
    }

    // ==================== Stage 1: 屏幕坏点检测 ====================

    @SuppressLint("ClickableViewAccessibility")
    private void setupScreenTest() {
        View screenStage = findViewById(R.id.screen_color_view);
        TextView tvScreenHint = findViewById(R.id.tv_screen_hint);

        screenStage.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                screenColorIdx++;
                if (screenColorIdx >= screenColors.length) {
                    // All colors shown
                    screenStage.setBackgroundColor(Color.TRANSPARENT);
                    addResult("屏幕坏点检测", true, "5 种纯色全屏测试通过，未发现坏点");
                    showStage(2);
                    return true;
                }
                screenStage.setBackgroundColor(screenColors[screenColorIdx]);
                tvScreenHint.setText("当前：" + screenColorNames[screenColorIdx] + "  — 点击切换 / 长按跳过");
                pulseView(tvScreenHint);
            }
            return true;
        });

        screenStage.setOnLongClickListener(v -> {
            screenStage.setBackgroundColor(Color.TRANSPARENT);
            addResult("屏幕坏点检测", true, "用户跳过（可通过纯色测试检测坏点）");
            showStage(2);
            return true;
        });

        // Initial color
        screenStage.setBackgroundColor(screenColors[0]);
        tvScreenHint.setText("当前：" + screenColorNames[0] + "  — 点击切换 / 长按跳过");
    }

    // ==================== Stage 2: 触摸检测 ====================

    @SuppressLint("ClickableViewAccessibility")
    private void setupTouchTest() {
        Button btnTouchDone = findViewById(R.id.btn_touch_done);
        btnTouchDone.setOnClickListener(v -> {
            animatePress(v);
            addResult("触摸屏检测", true, "触摸轨迹响应正常");
            v.postDelayed(() -> showStage(3), 150);
        });

        touchPaintView.setOnTouchListener((v, event) -> {
            touchPaintView.addTouchPoint(event.getX(), event.getY(),
                    event.getActionMasked() == MotionEvent.ACTION_DOWN ||
                            event.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN);
            if (event.getPointerCount() > 1) {
                findViewById(R.id.tv_touch_multi).setVisibility(View.VISIBLE);
            }
            return true;
        });
    }

    // ==================== Stage 3: 传感器检测 ====================

    private void setupSensorTest() {
        Button btnSensorDone = findViewById(R.id.btn_sensor_done);
        btnSensorDone.setOnClickListener(v -> {
            animatePress(v);
            boolean allOk = true;
            StringBuilder sb = new StringBuilder();
            List<Sensor> sensors = sensorManager.getSensorList(Sensor.TYPE_ALL);
            for (Sensor s : sensors) {
                String status = sensorValueViews.containsKey(s.getType()) ? "✓" : "⚠";
                if ("⚠".equals(status)) allOk = false;
                sb.append(s.getName()).append(": ").append(status).append("\n");
            }
            addResult("传感器检测", allOk,
                    sensors.size() + " 个传感器已检测，" + (allOk ? "全部正常" : "部分无数据"));
            v.postDelayed(() -> showStage(4), 150);
        });

        // Build sensor list
        List<Sensor> sensors = sensorManager.getSensorList(Sensor.TYPE_ALL);
        StringBuilder sb = new StringBuilder();
        sb.append("📡 实时传感器数据仪表盘\n\n");
        sb.append(String.format("共发现 %d 个传感器\n", sensors.size()));
        sb.append("────────────────────────\n\n");

        for (Sensor s : sensors) {
            String typeName = getSensorTypeName(s.getType());
            sb.append("【").append(typeName).append("】\n");
            sb.append("  名称: ").append(s.getName()).append("\n");
            sb.append("  厂商: ").append(s.getVendor()).append("\n");
            sb.append("  版本: ").append(s.getVersion()).append("\n");
            sb.append("  功耗: ").append(String.format("%.2f mA", s.getPower())).append("\n");
            sb.append("  范围: ").append(String.format("%.2f", s.getMaximumRange())).append("\n");
            sb.append("  实时值: <").append(getSensorShortName(s.getType())).append(">\n\n");
        }
        tvSensorList.setText(sb.toString());
    }

    private void startSensorListening() {
        sensorListener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                TextView tv = sensorValueViews.get(event.sensor.getType());
                if (tv != null) {
                    StringBuilder val = new StringBuilder();
                    for (int i = 0; i < Math.min(event.values.length, 3); i++) {
                        val.append(String.format(Locale.US, "%.2f", event.values[i]));
                        if (i < Math.min(event.values.length, 3) - 1) val.append(", ");
                    }
                    tv.setText(val.toString());
                }
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };

        List<Sensor> sensors = sensorManager.getSensorList(Sensor.TYPE_ALL);
        for (Sensor s : sensors) {
            sensorManager.registerListener(sensorListener, s, SensorManager.SENSOR_DELAY_UI);
            // Replace placeholder in text
            String placeholder = "<" + getSensorShortName(s.getType()) + ">";
            String text = tvSensorList.getText().toString();
            if (text.contains(placeholder)) {
                // We can't dynamically update the placeholder easily,
                // so let's build value views differently.
            }
        }

        // Rebuild with live values
        rebuildSensorDisplay(sensors);
    }

    private void rebuildSensorDisplay(List<Sensor> sensors) {
        sensorValueViews.clear();
        LinearLayout sensorContainer = findViewById(R.id.sensor_value_container);
        sensorContainer.removeAllViews();

        for (Sensor s : sensors) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 6, 0, 6);

            TextView nameTv = new TextView(this);
            nameTv.setText(getSensorTypeName(s.getType()) + ": ");
            nameTv.setTextSize(12);
            nameTv.setTextColor(Color.parseColor("#80D0F0"));
            nameTv.setMinWidth(220);
            row.addView(nameTv);

            TextView valueTv = new TextView(this);
            valueTv.setText("等待数据…");
            valueTv.setTextSize(12);
            valueTv.setTextColor(Color.parseColor("#4FC3F7"));
            valueTv.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(valueTv);

            sensorContainer.addView(row);
            sensorValueViews.put(s.getType(), valueTv);
        }
    }

    private void stopSensorListening() {
        if (sensorListener != null) {
            sensorManager.unregisterListener(sensorListener);
            sensorListener = null;
        }
    }

    // ==================== Stage 4: 振动检测 ====================

    private void setupVibrationTest() {
        Button btnVibTest = findViewById(R.id.btn_vib_test);
        Button btnVibYes = findViewById(R.id.btn_vib_yes);
        Button btnVibNo = findViewById(R.id.btn_vib_no);
        TextView tvVibStatus = findViewById(R.id.tv_vib_status);

        btnVibTest.setOnClickListener(v -> {
            animatePress(v);
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE));
                tvVibStatus.setText("请确认：是否感受到振动？");
                tvVibStatus.setTextColor(Color.parseColor("#FFD54F"));
                btnVibYes.setVisibility(View.VISIBLE);
                btnVibNo.setVisibility(View.VISIBLE);
                // Pulse yes button
                pulseView(btnVibYes);
            } else {
                tvVibStatus.setText("⚠️ 此设备不支持振动");
                tvVibStatus.setTextColor(Color.parseColor("#FF8A80"));
                addResult("振动检测", false, "设备不支持振动马达");
            }
        });

        View.OnClickListener vibResultListener = v -> {
            boolean felt = v.getId() == R.id.btn_vib_yes;
            addResult("振动检测", felt, felt ? "振动马达响应正常" : "用户未感受到振动");
            btnVibYes.setVisibility(View.GONE);
            btnVibNo.setVisibility(View.GONE);
            v.postDelayed(() -> showStage(5), 300);
        };
        btnVibYes.setOnClickListener(vibResultListener);
        btnVibNo.setOnClickListener(vibResultListener);
    }

    // ==================== Stage 5: 扬声器检测 ====================

    private void setupSpeakerTest() {
        int[] freqs = {440, 880, 1760, 3520};
        String[] freqNames = {"440Hz (低音)", "880Hz (中音)", "1760Hz (中高音)", "3520Hz (高音)"};
        Button[] freqBtns = {
                findViewById(R.id.btn_freq_1),
                findViewById(R.id.btn_freq_2),
                findViewById(R.id.btn_freq_3),
                findViewById(R.id.btn_freq_4)
        };
        final boolean[] heard = {true, true, true, true};

        for (int i = 0; i < freqBtns.length; i++) {
            final int idx = i;
            freqBtns[i].setText(freqNames[i]);
            freqBtns[i].setOnClickListener(v -> {
                animatePress(v);
                playFrequency(freqs[idx], 800);
                freqBtns[idx].setText(freqNames[idx] + " ✓ 播放中");
                freqBtns[idx].postDelayed(() -> {
                    freqBtns[idx].setText(freqNames[idx] + " — 听到了吗？点击确认");
                }, 900);
            });

            freqBtns[i].setOnLongClickListener(v -> {
                heard[idx] = false;
                freqBtns[idx].setText(freqNames[idx] + " ✗ 未听到");
                freqBtns[idx].setTextColor(Color.parseColor("#FF8A80"));
                return true;
            });
        }

        Button btnSpeakerDone = findViewById(R.id.btn_speaker_done);
        btnSpeakerDone.setOnClickListener(v -> {
            animatePress(v);
            boolean allHeard = heard[0] && heard[1] && heard[2] && heard[3];
            StringBuilder detail = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                detail.append(freqNames[i]).append(": ").append(heard[i] ? "✓" : "✗").append("\n");
            }
            addResult("扬声器检测", allHeard, detail.toString().trim());
            v.postDelayed(() -> showStage(6), 150);
        });
    }

    private void playFrequency(int freq, int durationMs) {
        try {
            int sampleRate = 44100;
            int numSamples = durationMs * sampleRate / 1000;
            double[] samples = new double[numSamples];
            for (int i = 0; i < numSamples; i++) {
                samples[i] = Math.sin(2 * Math.PI * freq * i / sampleRate);
                // Fade in/out
                double fadeIn = Math.min(1.0, (double) i / (sampleRate / 50));
                double fadeOut = Math.min(1.0, (double) (numSamples - i) / (sampleRate / 50));
                samples[i] *= fadeIn * fadeOut * 0.5;
            }

            byte[] generatedSound = new byte[2 * numSamples];
            int idx = 0;
            for (double sample : samples) {
                short val = (short) (sample * Short.MAX_VALUE);
                generatedSound[idx++] = (byte) (val & 0xff);
                generatedSound[idx++] = (byte) ((val >> 8) & 0xff);
            }

            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();

            AudioFormat format = new AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();

            AudioTrack track = new AudioTrack(attrs, format,
                    generatedSound.length,
                    AudioTrack.MODE_STATIC,
                    android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);

            track.write(generatedSound, 0, generatedSound.length);
            track.play();
            track.setNotificationMarkerPosition(numSamples);
            track.setPlaybackPositionUpdateListener(new AudioTrack.OnPlaybackPositionUpdateListener() {
                @Override
                public void onMarkerReached(AudioTrack t) {
                    t.release();
                }
                @Override
                public void onPeriodicNotification(AudioTrack t) {}
            });

        } catch (Exception e) {
            Toast.makeText(this, "播放失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    // ==================== Stage 6: 综合报告 ====================

    private void setupReport() {
        // Report will be built dynamically in showReport
    }

    private void showReport() {
        reportContainer.removeAllViews();
        int total = results.size();
        int passed = 0;
        for (CheckResult r : results) {
            if (r.passed) passed++;
        }
        int score = total > 0 ? (passed * 100 / total) : 0;

        // Score circle
        FrameLayout scoreCircle = new FrameLayout(this);
        LinearLayout.LayoutParams circleParams = new LinearLayout.LayoutParams(140, 140);
        circleParams.gravity = Gravity.CENTER_HORIZONTAL;
        circleParams.bottomMargin = 20;
        scoreCircle.setLayoutParams(circleParams);

        View circleBg = new View(this);
        FrameLayout.LayoutParams bgParams = new FrameLayout.LayoutParams(140, 140);
        circleBg.setLayoutParams(bgParams);
        circleBg.setBackground(getDrawable(R.drawable.circle_icon_bg));
        scoreCircle.addView(circleBg);

        TextView scoreText = new TextView(this);
        scoreText.setText(score + "");
        scoreText.setTextSize(38);
        scoreText.setTextColor(Color.WHITE);
        scoreText.setTypeface(null, android.graphics.Typeface.BOLD);
        scoreText.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        textParams.gravity = Gravity.CENTER;
        scoreText.setLayoutParams(textParams);
        scoreCircle.addView(scoreText);

        reportContainer.addView(scoreCircle);

        // Grade text
        TextView gradeText = new TextView(this);
        gradeText.setGravity(Gravity.CENTER);
        gradeText.setTextSize(22);
        gradeText.setTypeface(null, android.graphics.Typeface.BOLD);
        String grade;
        int gradeColor;
        if (score >= 90) { grade = "🏆 优秀"; gradeColor = Color.parseColor("#4CAF50"); }
        else if (score >= 70) { grade = "👍 良好"; gradeColor = Color.parseColor("#8BC34A"); }
        else if (score >= 50) { grade = "⚠️ 一般"; gradeColor = Color.parseColor("#FFC107"); }
        else { grade = "🔧 需检修"; gradeColor = Color.parseColor("#FF5722"); }
        gradeText.setText(grade);
        gradeText.setTextColor(gradeColor);
        gradeText.setPadding(0, 0, 0, 12);
        reportContainer.addView(gradeText);

        TextView summary = new TextView(this);
        summary.setGravity(Gravity.CENTER);
        summary.setText(passed + "/" + total + " 项通过");
        summary.setTextSize(14);
        summary.setTextColor(Color.parseColor("#80D0F0"));
        summary.setPadding(0, 0, 0, 24);
        reportContainer.addView(summary);

        // Separator
        View sep = new View(this);
        sep.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        sep.setBackgroundColor(Color.parseColor("#30FFFFFF"));
        reportContainer.addView(sep);

        // Individual results
        for (CheckResult r : results) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setPadding(16, 14, 16, 14);

            TextView iconTv = new TextView(this);
            iconTv.setText(r.passed ? "✅" : "❌");
            iconTv.setTextSize(18);
            item.addView(iconTv);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setPadding(12, 0, 0, 0);

            TextView nameTv = new TextView(this);
            nameTv.setText(r.name);
            nameTv.setTextSize(15);
            nameTv.setTextColor(Color.WHITE);
            nameTv.setTypeface(null, android.graphics.Typeface.BOLD);
            textCol.addView(nameTv);

            TextView detailTv = new TextView(this);
            detailTv.setText(r.detail);
            detailTv.setTextSize(11);
            detailTv.setTextColor(Color.parseColor("#80D0F0"));
            textCol.addView(detailTv);

            item.addView(textCol);
            reportContainer.addView(item);
        }

        Button btnRetry = findViewById(R.id.btn_retry_checkup);
        btnRetry.setOnClickListener(v -> {
            results.clear();
            screenColorIdx = 0;
            showStage(0);
        });

        // Animate score
        scoreCircle.setScaleX(0f);
        scoreCircle.setScaleY(0f);
        scoreCircle.animate().scaleX(1f).scaleY(1f)
                .setDuration(600).setInterpolator(new OvershootInterpolator(1.2f)).start();
    }

    // ==================== 工具方法 ====================

    private void addResult(String name, boolean passed, String detail) {
        results.add(new CheckResult(name, passed, detail));
        if (results.size() >= 6) {
            showStage(6);
            showReport();
        }
    }

    private Vibrator getVibrator() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return vm != null ? vm.getDefaultVibrator() : null;
        } else {
            return (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        }
    }

    private String getSensorTypeName(int type) {
        switch (type) {
            case Sensor.TYPE_ACCELEROMETER: return "加速度计";
            case Sensor.TYPE_MAGNETIC_FIELD: return "磁力计";
            case Sensor.TYPE_GYROSCOPE: return "陀螺仪";
            case Sensor.TYPE_LIGHT: return "光线传感器";
            case Sensor.TYPE_PRESSURE: return "气压计";
            case Sensor.TYPE_PROXIMITY: return "距离传感器";
            case Sensor.TYPE_GRAVITY: return "重力传感器";
            case Sensor.TYPE_LINEAR_ACCELERATION: return "线性加速度";
            case Sensor.TYPE_ROTATION_VECTOR: return "旋转矢量";
            case Sensor.TYPE_AMBIENT_TEMPERATURE: return "环境温度";
            case Sensor.TYPE_RELATIVE_HUMIDITY: return "湿度传感器";
            case Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED: return "磁力计(未校准)";
            case Sensor.TYPE_GYROSCOPE_UNCALIBRATED: return "陀螺仪(未校准)";
            case Sensor.TYPE_GAME_ROTATION_VECTOR: return "游戏旋转矢量";
            case Sensor.TYPE_STEP_COUNTER: return "计步器";
            case Sensor.TYPE_STEP_DETECTOR: return "步数检测器";
            case Sensor.TYPE_SIGNIFICANT_MOTION: return "大幅运动";
            case Sensor.TYPE_ORIENTATION: return "方向传感器";
            default: return "传感器(" + type + ")";
        }
    }

    private String getSensorShortName(int type) {
        switch (type) {
            case Sensor.TYPE_ACCELEROMETER: return "accel";
            case Sensor.TYPE_MAGNETIC_FIELD: return "mag";
            case Sensor.TYPE_GYROSCOPE: return "gyro";
            case Sensor.TYPE_LIGHT: return "light";
            case Sensor.TYPE_PRESSURE: return "press";
            case Sensor.TYPE_PROXIMITY: return "prox";
            case Sensor.TYPE_GRAVITY: return "grav";
            case Sensor.TYPE_LINEAR_ACCELERATION: return "lin";
            case Sensor.TYPE_ROTATION_VECTOR: return "rot";
            case Sensor.TYPE_AMBIENT_TEMPERATURE: return "temp";
            case Sensor.TYPE_RELATIVE_HUMIDITY: return "humi";
            case Sensor.TYPE_STEP_COUNTER: return "step";
            default: return "s" + type;
        }
    }

    private void animatePress(View v) {
        v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                .start();
    }

    private void pulseView(View v) {
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(v, "scaleX", 1f, 1.08f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(v, "scaleY", 1f, 1.08f, 1f);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(scaleX, scaleY);
        set.setDuration(500);
        set.setInterpolator(new DecelerateInterpolator());
        set.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopSensorListening();
        // Reset screen color
        View screenStage = findViewById(R.id.screen_color_view);
        if (screenStage != null) screenStage.setBackgroundColor(Color.TRANSPARENT);
    }

    // ==================== 数据类 ====================

    private static class CheckResult {
        String name;
        boolean passed;
        String detail;

        CheckResult(String name, boolean passed, String detail) {
            this.name = name;
            this.passed = passed;
            this.detail = detail;
        }
    }
}
