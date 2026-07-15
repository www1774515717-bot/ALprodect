package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class AuraView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float touchX = 0.5f;
    private float touchY = 0.5f;
    private float pressure = 0.4f;
    private float phase;
    private int auraColor = 0xFF7C4DFF;
    private OnAuraChangedListener listener;

    public AuraView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setOnAuraChangedListener(OnAuraChangedListener listener) {
        this.listener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        touchX = event.getX() / Math.max(1f, getWidth());
        touchY = event.getY() / Math.max(1f, getHeight());
        pressure = Math.max(0.1f, Math.min(1f, event.getPressure()));
        float hue = (touchX * 260f + touchY * 120f + pressure * 80f + phase * 30f) % 360f;
        auraColor = Color.HSVToColor(new float[]{hue, 0.72f, 1f});
        if (listener != null && event.getActionMasked() != MotionEvent.ACTION_MOVE) {
            listener.onAuraChanged(auraColor, buildAuraName(hue));
        }
        phase += 0.04f;
        invalidate();
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        phase += 0.01f;
        float w = getWidth();
        float h = getHeight();
        float cx = touchX * w;
        float cy = touchY * h;
        canvas.drawColor(0xFF07111F);

        for (int i = 0; i < 8; i++) {
            float radius = Math.min(w, h) * (0.18f + i * 0.075f + pressure * 0.06f);
            int alpha = 160 - i * 17;
            paint.setShader(new RadialGradient(
                    cx + (float) Math.cos(phase + i) * 42f,
                    cy + (float) Math.sin(phase * 1.3f + i) * 42f,
                    radius,
                    (alpha << 24) | (auraColor & 0x00FFFFFF),
                    0x00000000,
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, radius, paint);
        }
        paint.setShader(null);
        paint.setColor(0x88FFFFFF);
        canvas.drawCircle(cx, cy, 10f + pressure * 28f, paint);
        invalidate();
    }

    private String buildAuraName(float hue) {
        if (hue < 45) return "烈日金";
        if (hue < 95) return "森林绿";
        if (hue < 155) return "潮汐青";
        if (hue < 215) return "深海蓝";
        if (hue < 275) return "星云紫";
        if (hue < 330) return "玫瑰粉";
        return "晨光橙";
    }

    public interface OnAuraChangedListener {
        void onAuraChanged(int color, String name);
    }
}
