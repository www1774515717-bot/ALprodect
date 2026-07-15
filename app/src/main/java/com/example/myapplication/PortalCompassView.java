package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

public class PortalCompassView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float azimuth;
    private float pitch;
    private float roll;
    private float phase;

    public PortalCompassView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void update(float azimuth, float pitch, float roll) {
        this.azimuth = azimuth;
        this.pitch = pitch;
        this.roll = roll;
        phase += 0.03f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) * 0.38f;

        paint.setShader(new RadialGradient(cx, cy, r * 1.6f,
                0x884A148C, 0x0000BCD4, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r * 1.55f, paint);
        paint.setShader(null);

        canvas.save();
        canvas.rotate(-azimuth, cx, cy);
        for (int i = 0; i < 36; i++) {
            float a = (float) Math.toRadians(i * 10f + phase * 50f);
            float inner = r * (0.62f + 0.04f * (float) Math.sin(phase * 4f + i));
            float outer = r;
            paint.setColor(i % 3 == 0 ? 0xCCFFFFFF : 0x664FC3F7);
            paint.setStrokeWidth(i % 3 == 0 ? 4f : 2f);
            canvas.drawLine(cx + (float) Math.cos(a) * inner, cy + (float) Math.sin(a) * inner,
                    cx + (float) Math.cos(a) * outer, cy + (float) Math.sin(a) * outer, paint);
        }
        canvas.restore();

        canvas.save();
        canvas.translate(cx + roll * 1.3f, cy + pitch * 1.3f);
        canvas.rotate(azimuth);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFD54F);
        Path needle = new Path();
        needle.moveTo(0, -r * 0.72f);
        needle.lineTo(-r * 0.1f, r * 0.14f);
        needle.lineTo(0, r * 0.04f);
        needle.lineTo(r * 0.1f, r * 0.14f);
        needle.close();
        canvas.drawPath(needle, paint);
        canvas.restore();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(0xAAFFFFFF);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
