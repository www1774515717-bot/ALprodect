package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

public class SoundWaveView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float level;
    private float phase;

    public SoundWaveView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setLevel(float value) {
        level = Math.max(0f, Math.min(1f, value));
        phase += 0.08f + level * 0.2f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float base = Math.min(w, h) * 0.18f;

        paint.setShader(new RadialGradient(cx, cy, Math.min(w, h) * 0.48f,
                0x8832E0C4, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, Math.min(w, h) * 0.48f, paint);
        paint.setShader(null);

        for (int i = 0; i < 7; i++) {
            float p = (phase + i * 0.16f) % 1f;
            float radius = base + p * Math.min(w, h) * (0.34f + level * 0.22f);
            int alpha = (int) ((1f - p) * (70 + level * 150));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3f + level * 12f);
            paint.setColor((alpha << 24) | 0x00A7FFEB);
            canvas.drawCircle(cx, cy, radius, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx, cy, base + level * base * 0.75f, paint);
        paint.setColor(0xFF00BCD4);
        canvas.drawCircle(cx, cy, base * 0.62f + level * base * 0.55f, paint);
    }
}
