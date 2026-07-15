package com.example.myapplication;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class DrawingActivity extends AppCompatActivity {

    private TouchPaintView paintView;
    private TextView tvBrushInfo;
    private int currentColor = Color.parseColor("#4FC3F7");
    private float currentSize = 8f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_drawing);

        paintView = findViewById(R.id.paint_view);
        tvBrushInfo = findViewById(R.id.tv_brush_info);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_undo).setOnClickListener(v -> paintView.undoLastStroke());
        findViewById(R.id.btn_clear).setOnClickListener(v -> paintView.clearCanvas());

        setupColorButton(R.id.btn_color_blue, Color.parseColor("#4FC3F7"));
        setupColorButton(R.id.btn_color_green, Color.parseColor("#66BB6A"));
        setupColorButton(R.id.btn_color_orange, Color.parseColor("#FFA726"));
        setupColorButton(R.id.btn_color_pink, Color.parseColor("#EC407A"));
        setupColorButton(R.id.btn_color_white, Color.WHITE);

        findViewById(R.id.btn_brush_small).setOnClickListener(v -> setBrushSize(6f));
        findViewById(R.id.btn_brush_medium).setOnClickListener(v -> setBrushSize(10f));
        findViewById(R.id.btn_brush_large).setOnClickListener(v -> setBrushSize(16f));

        applyBrush();
    }

    private void setupColorButton(int buttonId, int color) {
        Button button = findViewById(buttonId);
        button.setBackgroundColor(color);
        button.setOnClickListener(v -> {
            currentColor = color;
            applyBrush();
        });
    }

    private void setBrushSize(float size) {
        currentSize = size;
        applyBrush();
    }

    private void applyBrush() {
        paintView.setBrushColor(currentColor);
        paintView.setBrushSize(currentSize);
        tvBrushInfo.setText("画笔 " + Math.round(currentSize) + "px");
    }
}
