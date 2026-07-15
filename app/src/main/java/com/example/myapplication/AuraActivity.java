package com.example.myapplication;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class AuraActivity extends AppCompatActivity {
    private TextView tvAuraName;
    private TextView tvAuraCode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_aura);
        tvAuraName = findViewById(R.id.tv_aura_name);
        tvAuraCode = findViewById(R.id.tv_aura_code);
        AuraView auraView = findViewById(R.id.aura_view);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        auraView.setOnAuraChangedListener((color, name) -> {
            tvAuraName.setText("你的灵魂色：" + name);
            tvAuraCode.setText(String.format("#%06X  亮度 %.0f%%",
                    color & 0xFFFFFF, brightness(color) * 100f));
        });
    }

    private float brightness(int color) {
        return (Color.red(color) * 0.299f + Color.green(color) * 0.587f + Color.blue(color) * 0.114f) / 255f;
    }
}
