package com.example.myapplication;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class PetActivity extends AppCompatActivity {

    private PetView petView;
    private TextView tvTiltHint;
    private Button btnDance, btnFeed, btnReset, btnDesktopPet;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // 喂食冷却
    private long lastFeedTime = 0;
    private static final long FEED_COOLDOWN = 3000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pet);

        petView = findViewById(R.id.pet_view);
        tvTiltHint = findViewById(R.id.tv_tilt_hint);
        btnDance = findViewById(R.id.btn_dance);
        btnFeed = findViewById(R.id.btn_feed);
        btnReset = findViewById(R.id.btn_reset);
        btnDesktopPet = findViewById(R.id.btn_desktop_pet);

        // 跳舞
        btnDance.setOnClickListener(v -> {
            animateButton(v);
            petView.dance();
            showHint("💃 好开心！");
        });

        // 喂食
        btnFeed.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (now - lastFeedTime < FEED_COOLDOWN) {
                showHint("🍪 吃饱了，等会儿再喂~");
                return;
            }
            lastFeedTime = now;
            animateButton(v);
            petView.feed();
            showHint("🍪 好好吃！");
        });

        // 重置
        btnReset.setOnClickListener(v -> {
            animateButton(v);
            petView.resetPet();
            showHint("😊 我回来啦~");
        });

        btnDesktopPet.setOnClickListener(v -> {
            animateButton(v);
            startDesktopPet();
        });

        // 提示自动隐藏
        showHint("👆 点我跳舞，倾斜手机试试~");
    }

    private void startDesktopPet() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && !Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            Toast.makeText(this, "请先允许悬浮窗权限，再回来启动桌宠", Toast.LENGTH_LONG).show();
            return;
        }

        Intent intent = new Intent(this, FloatingPetService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        Toast.makeText(this, "桌面宠物已出现：可拖动，点击会开心，倾斜会摔倒", Toast.LENGTH_LONG).show();
    }

    private void animateButton(android.view.View v) {
        v.animate()
                .scaleX(0.9f).scaleY(0.9f)
                .setDuration(100)
                .withEndAction(() -> v.animate()
                        .scaleX(1f).scaleY(1f)
                        .setDuration(200)
                        .setInterpolator(new OvershootInterpolator(2f))
                        .start())
                .start();
    }

    private void showHint(String text) {
        tvTiltHint.setText(text);
        tvTiltHint.animate().alpha(0f).setDuration(100).withEndAction(() -> {
            tvTiltHint.setText(text);
            tvTiltHint.animate().alpha(1f).setDuration(150).start();
        }).start();
        handler.removeCallbacks(hintClearRunnable);
        handler.postDelayed(hintClearRunnable, 2000);
    }

    private final Runnable hintClearRunnable = () -> {
        tvTiltHint.animate().alpha(0.3f).setDuration(800).start();
        tvTiltHint.setText("倾斜手机试试~");
        tvTiltHint.animate().alpha(1f).setDuration(500).start();
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (petView != null) petView.startSensors();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (petView != null) petView.stopSensors();
    }
}
