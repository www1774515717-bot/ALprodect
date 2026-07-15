package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class MagneticRadarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float strength;
    private float angle;
    private float sweep;

    public MagneticRadarView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void update(float x, float y, float z) {
        strength = (float) Math.sqrt(x * x + y * y + z * z);
        angle = (float) Math.toDegrees(Math.atan2(y, x));
        sweep += 4f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) * 0.42f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x1117F0C3);
        canvas.drawCircle(cx, cy, r, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(0x6632E0C4);
        for (int i = 1; i <= 4; i++) {
            canvas.drawCircle(cx, cy, r * i / 4f, paint);
        }
        canvas.drawLine(cx - r, cy, cx + r, cy, paint);
        canvas.drawLine(cx, cy - r, cx, cy + r, paint);

        canvas.save();
        canvas.rotate(sweep, cx, cy);
        paint.setColor(0xAA00E5FF);
        paint.setStrokeWidth(5f);
        canvas.drawLine(cx, cy, cx, cy - r, paint);
        canvas.restore();

        canvas.save();
        canvas.rotate(angle + 90f, cx, cy);
        paint.setColor(strength > 80f ? 0xFFFF5252 : 0xFFFFD54F);
        paint.setStrokeWidth(10f);
        canvas.drawLine(cx, cy, cx, cy - r * 0.82f, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy - r * 0.82f, 12f + Math.min(24f, strength / 5f), paint);
        canvas.restore();
    }
}
