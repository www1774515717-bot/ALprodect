package com.example.myapplication;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class TimeCapsuleActivity extends AppCompatActivity {

    private static final String PREFS = "time_capsule";
    private static final String KEY_TEXT = "text";
    private static final String KEY_UNLOCK_AT = "unlock_at";
    private static final long CAPSULE_DELAY_MS = 60_000L;

    private EditText etCapsule;
    private TextView tvState;
    private TextView tvCountdown;
    private Button btnSeal;
    private Button btnReveal;
    private SharedPreferences prefs;
    private CountDownTimer timer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_time_capsule);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        etCapsule = findViewById(R.id.et_capsule);
        tvState = findViewById(R.id.tv_state);
        tvCountdown = findViewById(R.id.tv_countdown);
        btnSeal = findViewById(R.id.btn_seal);
        btnReveal = findViewById(R.id.btn_reveal);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnSeal.setOnClickListener(v -> sealCapsule());
        btnReveal.setOnClickListener(v -> revealCapsule());
        findViewById(R.id.btn_reset).setOnClickListener(v -> resetCapsule());

        refreshState();
    }

    private void sealCapsule() {
        String text = etCapsule.getText().toString().trim();
        if (TextUtils.isEmpty(text)) {
            Toast.makeText(this, "先写一句要交给未来的话", Toast.LENGTH_SHORT).show();
            return;
        }

        prefs.edit()
                .putString(KEY_TEXT, text)
                .putLong(KEY_UNLOCK_AT, System.currentTimeMillis() + CAPSULE_DELAY_MS)
                .apply();
        etCapsule.setText("");
        refreshState();
    }

    private void revealCapsule() {
        long unlockAt = prefs.getLong(KEY_UNLOCK_AT, 0L);
        if (unlockAt == 0L) {
            Toast.makeText(this, "还没有封存时间胶囊", Toast.LENGTH_SHORT).show();
            return;
        }
        if (System.currentTimeMillis() < unlockAt) {
            Toast.makeText(this, "时间还没到，再等等", Toast.LENGTH_SHORT).show();
            return;
        }

        String text = prefs.getString(KEY_TEXT, "");
        tvState.setText(TextUtils.isEmpty(text) ? "胶囊是空的。" : text);
        tvCountdown.setText("来自 1 分钟前的你。");
    }

    private void resetCapsule() {
        prefs.edit().clear().apply();
        etCapsule.setText("");
        refreshState();
    }

    private void refreshState() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }

        long unlockAt = prefs.getLong(KEY_UNLOCK_AT, 0L);
        if (unlockAt == 0L) {
            tvState.setText("写下一句话，把它封存 1 分钟。");
            tvCountdown.setText("时间胶囊空着。");
            etCapsule.setEnabled(true);
            btnSeal.setEnabled(true);
            btnReveal.setEnabled(false);
            return;
        }

        etCapsule.setEnabled(false);
        btnSeal.setEnabled(false);
        long remaining = unlockAt - System.currentTimeMillis();
        if (remaining <= 0) {
            tvState.setText("时间到了，胶囊可以打开。");
            tvCountdown.setText("现在可以揭开。");
            btnReveal.setEnabled(true);
            return;
        }

        tvState.setText("胶囊已封存，未来正在倒计时。");
        btnReveal.setEnabled(false);
        timer = new CountDownTimer(remaining, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                tvCountdown.setText("剩余 " + ((millisUntilFinished + 999L) / 1000L) + " 秒");
            }

            @Override
            public void onFinish() {
                refreshState();
            }
        };
        timer.start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
        }
    }
}
