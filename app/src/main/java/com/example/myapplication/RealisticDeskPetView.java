package com.example.myapplication;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.OvershootInterpolator;

public class RealisticDeskPetView extends View {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint whiskerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint heartPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler(Looper.getMainLooper());

    private float breathe;
    private float blink = 1f;
    private float lean;
    private float petRotation;
    private float targetRotation;
    private float hopOffset;
    private float squash = 1f;
    private float happy;
    private float hearts;
    private float fallDust;
    private boolean fallen;
    private boolean animatingFall;
    private int fallSide = 1;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            breathe += 0.045f;
            if (!animatingFall && !fallen) {
                petRotation += (targetRotation - petRotation) * 0.12f;
            }
            happy = Math.max(0f, happy - 0.025f);
            hearts = Math.max(0f, hearts - 0.015f);
            fallDust = Math.max(0f, fallDust - 0.025f);
            maybeBlink();
            invalidate();
            handler.postDelayed(this, 16);
        }
    };

    public RealisticDeskPetView(Context context) {
        super(context);
        init();
    }

    public RealisticDeskPetView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setLayerType(LAYER_TYPE_SOFTWARE, null);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        whiskerPaint.setColor(0xBB3A241B);
        whiskerPaint.setStrokeWidth(dp(1.15f));
        whiskerPaint.setStrokeCap(Paint.Cap.ROUND);

        heartPaint.setColor(0xFFE91E63);
        heartPaint.setStyle(Paint.Style.FILL);
    }

    public void setTilt(float x, float y) {
        lean = clamp(x / 9.8f, -1f, 1f);
        targetRotation = lean * 12f;

        if (!fallen && !animatingFall && (Math.abs(x) > 6.8f || Math.abs(y) > 8f)) {
            triggerFall(x >= 0 ? 1 : -1);
        }
    }

    public void reactToTap() {
        if (fallen) {
            getUp();
            return;
        }

        happy = 1f;
        hearts = 1f;
        AnimatorSet set = new AnimatorSet();
        ObjectAnimator up = ObjectAnimator.ofFloat(this, "hopOffset", 0f, -dp(24), 0f);
        ObjectAnimator sq = ObjectAnimator.ofFloat(this, "squash", 1f, 0.9f, 1.08f, 1f);
        up.setDuration(520);
        sq.setDuration(520);
        up.setInterpolator(new OvershootInterpolator(1.8f));
        set.playTogether(up, sq);
        set.start();
    }

    public void triggerFall(int side) {
        fallSide = side >= 0 ? 1 : -1;
        animatingFall = true;
        fallDust = 1f;

        AnimatorSet set = new AnimatorSet();
        ObjectAnimator rot = ObjectAnimator.ofFloat(this, "petRotation", petRotation, fallSide * 91f);
        ObjectAnimator hop = ObjectAnimator.ofFloat(this, "hopOffset", 0f, dp(20), dp(7));
        ObjectAnimator sq = ObjectAnimator.ofFloat(this, "squash", 1f, 0.78f, 0.94f);
        rot.setDuration(560);
        hop.setDuration(560);
        sq.setDuration(560);
        set.playTogether(rot, hop, sq);
        set.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                fallen = true;
                animatingFall = false;
            }
        });
        set.start();
    }

    private void getUp() {
        fallen = false;
        animatingFall = true;
        happy = 1f;

        AnimatorSet set = new AnimatorSet();
        ObjectAnimator rot = ObjectAnimator.ofFloat(this, "petRotation", petRotation, 0f);
        ObjectAnimator hop = ObjectAnimator.ofFloat(this, "hopOffset", dp(7), -dp(16), 0f);
        ObjectAnimator sq = ObjectAnimator.ofFloat(this, "squash", 0.94f, 1.08f, 1f);
        rot.setDuration(650);
        hop.setDuration(650);
        sq.setDuration(650);
        set.setInterpolator(new OvershootInterpolator(1.35f));
        set.playTogether(rot, hop, sq);
        set.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                animatingFall = false;
            }
        });
        set.start();
    }

    private void maybeBlink() {
        int tick = (int) (breathe * 100);
        if (tick % 250 == 0 && blink == 1f) {
            ValueAnimator animator = ValueAnimator.ofFloat(1f, 0.08f, 1f);
            animator.setDuration(150);
            animator.addUpdateListener(a -> blink = (float) a.getAnimatedValue());
            animator.start();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float w = getWidth();
        float h = getHeight();
        float s = Math.min(w, h) * 0.34f;
        float cx = w * 0.5f;
        float cy = h * 0.57f + hopOffset + (float) Math.sin(breathe) * dp(2);

        drawGroundShadow(canvas, cx, h * 0.86f, s);
        drawFallDust(canvas, cx, h * 0.82f, s);

        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(petRotation);
        canvas.scale(1f / squash, squash, 0f, s * 0.45f);

        drawTail(canvas, s);
        drawBackLegs(canvas, s);
        drawTorso(canvas, s);
        drawHead(canvas, s);
        drawFrontPaws(canvas, s);
        drawFace(canvas, s);
        drawFurDetail(canvas, s);

        canvas.restore();
        drawHearts(canvas, cx, cy, s);
    }

    private void drawGroundShadow(Canvas canvas, float cx, float cy, float s) {
        float width = fallen ? s * 1.25f : s * 0.9f;
        shadowPaint.setShader(new RadialGradient(cx, cy, width,
                0x60000000, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawOval(cx - width, cy - s * 0.14f, cx + width, cy + s * 0.15f, shadowPaint);
        shadowPaint.setShader(null);
    }

    private void drawTail(Canvas canvas, float s) {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeWidth(s * 0.18f);
        strokePaint.setColor(0xFFCB8651);

        Path tail = new Path();
        float wag = (float) Math.sin(breathe * 1.2f) * s * 0.07f;
        tail.moveTo(s * 0.52f, s * 0.33f);
        tail.cubicTo(s * 1.05f, s * 0.08f, s * 0.92f, -s * 0.55f,
                s * 0.38f, -s * 0.32f + wag);
        canvas.drawPath(tail, strokePaint);

        strokePaint.setStrokeWidth(s * 0.045f);
        strokePaint.setColor(0x88A35D34);
        for (int i = 0; i < 4; i++) {
            float t = i / 3.8f;
            canvas.drawLine(s * (0.82f - t * 0.35f), s * (0.04f - t * 0.25f + wag * 0.3f),
                    s * (0.94f - t * 0.36f), s * (-0.08f - t * 0.24f + wag * 0.3f), strokePaint);
        }
        strokePaint.setStyle(Paint.Style.FILL);
    }

    private void drawBackLegs(Canvas canvas, float s) {
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(0xFFE0A16C);
        canvas.drawOval(-s * 0.62f, s * 0.34f, -s * 0.08f, s * 0.84f, fillPaint);
        canvas.drawOval(s * 0.08f, s * 0.34f, s * 0.62f, s * 0.84f, fillPaint);

        fillPaint.setColor(0xFFFFD8B0);
        canvas.drawOval(-s * 0.58f, s * 0.6f, -s * 0.15f, s * 0.86f, fillPaint);
        canvas.drawOval(s * 0.15f, s * 0.6f, s * 0.58f, s * 0.86f, fillPaint);
    }

    private void drawTorso(Canvas canvas, float s) {
        RectF torso = new RectF(-s * 0.67f, -s * 0.18f, s * 0.67f, s * 0.82f);
        fillPaint.setShader(new LinearGradient(0, torso.top, 0, torso.bottom,
                0xFFF2B47D, 0xFFC77744, Shader.TileMode.CLAMP));
        canvas.drawOval(torso, fillPaint);
        fillPaint.setShader(null);

        fillPaint.setShader(new RadialGradient(-s * 0.18f, s * 0.22f, s * 0.62f,
                0xFFFFE4BF, 0x00FFE4BF, Shader.TileMode.CLAMP));
        canvas.drawOval(-s * 0.45f, -s * 0.05f, s * 0.34f, s * 0.72f, fillPaint);
        fillPaint.setShader(null);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.2f));
        strokePaint.setColor(0x55A35D34);
        canvas.drawOval(torso, strokePaint);
        strokePaint.setStyle(Paint.Style.FILL);
    }

    private void drawHead(Canvas canvas, float s) {
        drawEar(canvas, -s * 0.43f, -s * 0.55f, s, -13f);
        drawEar(canvas, s * 0.43f, -s * 0.55f, s, 13f);

        RectF head = new RectF(-s * 0.72f, -s * 0.78f, s * 0.72f, s * 0.42f);
        fillPaint.setShader(new LinearGradient(-s * 0.22f, -s * 0.78f, s * 0.2f, s * 0.42f,
                0xFFFFD39A, 0xFFD68B54, Shader.TileMode.CLAMP));
        canvas.drawOval(head, fillPaint);
        fillPaint.setShader(null);

        fillPaint.setShader(new RadialGradient(-s * 0.22f, -s * 0.48f, s * 0.5f,
                0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawOval(-s * 0.55f, -s * 0.74f, s * 0.2f, s * 0.18f, fillPaint);
        fillPaint.setShader(null);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.2f));
        strokePaint.setColor(0x55A35D34);
        canvas.drawOval(head, strokePaint);
        strokePaint.setStyle(Paint.Style.FILL);
    }

    private void drawEar(Canvas canvas, float x, float y, float s, float angle) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(angle + lean * 3f);

        Path outer = new Path();
        outer.moveTo(0, -s * 0.52f);
        outer.cubicTo(-s * 0.34f, -s * 0.24f, -s * 0.32f, s * 0.14f, -s * 0.03f, s * 0.12f);
        outer.cubicTo(s * 0.32f, s * 0.12f, s * 0.32f, -s * 0.24f, 0, -s * 0.52f);
        fillPaint.setShader(new LinearGradient(0, -s * 0.52f, 0, s * 0.16f,
                0xFFE7A068, 0xFFC97945, Shader.TileMode.CLAMP));
        canvas.drawPath(outer, fillPaint);
        fillPaint.setShader(null);

        Path inner = new Path();
        inner.moveTo(0, -s * 0.34f);
        inner.cubicTo(-s * 0.18f, -s * 0.1f, -s * 0.16f, s * 0.06f, 0, s * 0.04f);
        inner.cubicTo(s * 0.16f, s * 0.06f, s * 0.18f, -s * 0.1f, 0, -s * 0.34f);
        fillPaint.setColor(0xFFEFA7A0);
        canvas.drawPath(inner, fillPaint);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1f));
        strokePaint.setColor(0x44A35D34);
        canvas.drawPath(outer, strokePaint);
        strokePaint.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    private void drawFrontPaws(Canvas canvas, float s) {
        drawFrontPaw(canvas, -s * 0.32f, s * 0.37f, s);
        drawFrontPaw(canvas, s * 0.32f, s * 0.37f, s);
    }

    private void drawFrontPaw(Canvas canvas, float x, float y, float s) {
        fillPaint.setShader(new LinearGradient(x, y - s * 0.1f, x, y + s * 0.4f,
                0xFFFFC489, 0xFFD99058, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(x - s * 0.16f, y - s * 0.14f, x + s * 0.16f, y + s * 0.38f,
                s * 0.16f, s * 0.16f, fillPaint);
        fillPaint.setShader(null);

        fillPaint.setColor(0xFFFFD8B0);
        canvas.drawOval(x - s * 0.15f, y + s * 0.22f, x + s * 0.15f, y + s * 0.44f, fillPaint);

        fillPaint.setColor(0xFFEFA7A0);
        canvas.drawCircle(x, y + s * 0.34f, s * 0.038f, fillPaint);
        canvas.drawCircle(x - s * 0.07f, y + s * 0.3f, s * 0.025f, fillPaint);
        canvas.drawCircle(x + s * 0.07f, y + s * 0.3f, s * 0.025f, fillPaint);
    }

    private void drawFace(Canvas canvas, float s) {
        float eyeY = -s * 0.2f;
        drawEye(canvas, -s * 0.25f, eyeY, s);
        drawEye(canvas, s * 0.25f, eyeY, s);
        drawMuzzle(canvas, s);
        drawWhiskers(canvas, s);
    }

    private void drawEye(Canvas canvas, float x, float y, float s) {
        if (fallen) {
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(2.1f));
            strokePaint.setColor(0xFF2F211B);
            canvas.drawLine(x - s * 0.08f, y - s * 0.05f, x + s * 0.08f, y + s * 0.05f, strokePaint);
            canvas.drawLine(x + s * 0.08f, y - s * 0.05f, x - s * 0.08f, y + s * 0.05f, strokePaint);
            strokePaint.setStyle(Paint.Style.FILL);
            return;
        }

        eyePaint.setStyle(Paint.Style.FILL);
        eyePaint.setColor(0xFFFFFFFF);
        canvas.drawOval(x - s * 0.105f, y - s * 0.14f * blink,
                x + s * 0.105f, y + s * 0.14f * blink, eyePaint);

        eyePaint.setShader(new RadialGradient(x + lean * s * 0.02f, y, s * 0.09f,
                0xFF6CC9C8, 0xFF123B44, Shader.TileMode.CLAMP));
        canvas.drawOval(x - s * 0.068f + lean * s * 0.025f, y - s * 0.1f * blink,
                x + s * 0.068f + lean * s * 0.025f, y + s * 0.1f * blink, eyePaint);
        eyePaint.setShader(null);

        eyePaint.setColor(0xFF10110E);
        canvas.drawOval(x - s * 0.032f + lean * s * 0.035f, y - s * 0.07f * blink,
                x + s * 0.032f + lean * s * 0.035f, y + s * 0.07f * blink, eyePaint);

        eyePaint.setColor(0xEFFFFFFF);
        canvas.drawCircle(x - s * 0.03f + lean * s * 0.035f, y - s * 0.055f, s * 0.021f, eyePaint);
        canvas.drawCircle(x + s * 0.022f + lean * s * 0.035f, y - s * 0.02f, s * 0.011f, eyePaint);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(0.9f));
        strokePaint.setColor(0x5524140E);
        canvas.drawOval(x - s * 0.105f, y - s * 0.14f * blink,
                x + s * 0.105f, y + s * 0.14f * blink, strokePaint);
        strokePaint.setStyle(Paint.Style.FILL);
    }

    private void drawMuzzle(Canvas canvas, float s) {
        fillPaint.setColor(0xFFFFE6CA);
        canvas.drawOval(-s * 0.26f, -s * 0.02f, s * 0.02f, s * 0.24f, fillPaint);
        canvas.drawOval(-s * 0.02f, -s * 0.02f, s * 0.26f, s * 0.24f, fillPaint);

        fillPaint.setShader(new LinearGradient(0, s * 0.01f, 0, s * 0.14f,
                0xFF8A4A38, 0xFF5B2B25, Shader.TileMode.CLAMP));
        Path nose = new Path();
        nose.moveTo(0, s * 0.02f);
        nose.cubicTo(-s * 0.08f, s * 0.03f, -s * 0.08f, s * 0.13f, 0, s * 0.15f);
        nose.cubicTo(s * 0.08f, s * 0.13f, s * 0.08f, s * 0.03f, 0, s * 0.02f);
        canvas.drawPath(nose, fillPaint);
        fillPaint.setShader(null);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.35f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setColor(0xFF5F3328);
        Path mouth = new Path();
        mouth.moveTo(0, s * 0.14f);
        mouth.quadTo(-s * 0.08f, s * (fallen ? 0.17f : 0.24f + happy * 0.06f), -s * 0.18f, s * 0.18f);
        mouth.moveTo(0, s * 0.14f);
        mouth.quadTo(s * 0.08f, s * (fallen ? 0.17f : 0.24f + happy * 0.06f), s * 0.18f, s * 0.18f);
        canvas.drawPath(mouth, strokePaint);
        strokePaint.setStyle(Paint.Style.FILL);
    }

    private void drawWhiskers(Canvas canvas, float s) {
        float y = s * 0.07f;
        for (int i = -1; i <= 1; i++) {
            float spread = i * s * 0.07f;
            canvas.drawLine(-s * 0.16f, y + spread,
                    -s * 0.61f, y + spread * 0.45f - s * 0.1f, whiskerPaint);
            canvas.drawLine(s * 0.16f, y + spread,
                    s * 0.61f, y + spread * 0.45f - s * 0.1f, whiskerPaint);
        }

        fillPaint.setColor(0x553A241B);
        canvas.drawCircle(-s * 0.21f, y + s * 0.02f, s * 0.012f, fillPaint);
        canvas.drawCircle(s * 0.21f, y + s * 0.02f, s * 0.012f, fillPaint);
    }

    private void drawFurDetail(Canvas canvas, float s) {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeWidth(dp(0.85f));

        strokePaint.setColor(0x33FFFFFF);
        for (int i = 0; i < 14; i++) {
            float x = -s * 0.48f + i * s * 0.075f;
            float y = -s * 0.54f + (i % 4) * s * 0.045f;
            canvas.drawLine(x, y, x + s * 0.045f, y - s * 0.045f, strokePaint);
        }

        strokePaint.setColor(0x44A35D34);
        for (int i = 0; i < 5; i++) {
            float x = -s * 0.25f + i * s * 0.125f;
            canvas.drawLine(x, -s * 0.66f, x + s * 0.04f, -s * 0.54f, strokePaint);
        }

        strokePaint.setStyle(Paint.Style.FILL);
    }

    private void drawHearts(Canvas canvas, float cx, float cy, float s) {
        if (hearts <= 0f) return;
        heartPaint.setAlpha((int) (220 * hearts));
        for (int i = 0; i < 4; i++) {
            float x = cx + (i - 1.5f) * s * 0.38f;
            float y = cy - s * (0.88f + (1f - hearts) * 0.9f) - i * s * 0.08f;
            drawHeart(canvas, x, y, s * (0.075f + i * 0.008f), heartPaint);
        }
        heartPaint.setAlpha(255);
    }

    private void drawHeart(Canvas canvas, float x, float y, float r, Paint paint) {
        Path path = new Path();
        path.moveTo(x, y + r);
        path.cubicTo(x - r * 1.6f, y - r * 0.15f, x - r, y - r * 1.3f, x, y - r * 0.45f);
        path.cubicTo(x + r, y - r * 1.3f, x + r * 1.6f, y - r * 0.15f, x, y + r);
        canvas.drawPath(path, paint);
    }

    private void drawFallDust(Canvas canvas, float cx, float cy, float s) {
        if (fallDust <= 0f) return;
        fillPaint.setColor(Color.argb((int) (135 * fallDust), 255, 238, 198));
        for (int i = 0; i < 9; i++) {
            float sign = i % 2 == 0 ? 1f : -1f;
            float x = cx + sign * (s * 0.22f + i * s * 0.075f) * (1f - fallDust);
            float y = cy - i * s * 0.022f;
            canvas.drawCircle(x, y, s * 0.034f * fallDust, fillPaint);
        }
    }

    public void setHopOffset(float value) {
        hopOffset = value;
        invalidate();
    }

    public void setSquash(float value) {
        squash = value;
        invalidate();
    }

    public void setPetRotation(float value) {
        petRotation = value;
        invalidate();
    }

    public float getPetRotation() {
        return petRotation;
    }

    private float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacksAndMessages(null);
    }
}
