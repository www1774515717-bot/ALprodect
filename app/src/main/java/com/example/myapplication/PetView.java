package com.example.myapplication;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.BounceInterpolator;
import android.view.animation.OvershootInterpolator;

import java.util.Random;

public class PetView extends View implements SensorEventListener {

    // ---- 状态 ----
    enum State { IDLE, DANCE, EAT, TILT_LEFT, TILT_RIGHT, TILT_FORWARD, TILT_BACK, SHAKE }
    private State currentState = State.IDLE;
    private State previousState = State.IDLE;
    private long stateEndTime = 0;

    // ---- 核心尺寸 ----
    private float cx, cy;          // 宠物中心
    private float baseSize;        // 基准尺寸（宠物半径）
    private float currentSize;     // 当前尺寸（呼吸/动画变化）
    private float offsetX;         // 水平偏移
    private float offsetY;         // 垂直偏移

    // ---- 动画参数 ----
    private float animProgress = 0f;    // 0~1 动画进度
    private float breathePhase = 0f;    // 呼吸相位
    private float wavePhase = 0f;       // 手部挥动相位
    private float earWiggle = 0f;       // 耳朵摆动
    private float eyeScale = 1f;        // 眼睛大小
    private float mouthCurve = 0f;      // 嘴巴弧度
    private float rotation = 0f;        // 整体旋转
    private float blushAlpha = 1f;      // 腮红透明度
    private boolean heartEyes = false;  // 爱心眼
    private float[] sparkles = new float[20]; // 星星粒子位置/透明度

    // ---- 传感器 ----
    private SensorManager sensorManager;
    private Sensor gravitySensor;
    private float gravX = 0f, gravY = 0f;
    private long lastShakeTime = 0;
    private float lastShakeX = 0f, lastShakeY = 0f;

    // ---- 动画器 ----
    private ValueAnimator idleAnimator;
    private AnimatorSet activeAnimator;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rng = new Random();

    // ---- 画笔 ----
    private Paint bodyPaint, earPaint, eyePaint, pupilPaint, highlightPaint;
    private Paint mouthPaint, blushPaint, pawPaint, shadowPaint;
    private Paint sparklePaint, groundPaint;

    // ---- 颜色常量 ----
    private static final int COLOR_BODY_START = 0xFFF8BBD0; // 粉
    private static final int COLOR_BODY_END   = 0xFFE91E63;
    private static final int COLOR_EAR_INNER  = 0xFFF48FB1;
    private static final int COLOR_PAW        = 0xFFFCE4EC;
    private static final int COLOR_BLUSH      = 0x66E91E63;
    private static final int COLOR_SHADOW     = 0x22000000;
    private static final int COLOR_GROUND     = 0x33000000;
    private static final int COLOR_SPARKLE    = 0xFFFFD54F;

    public PetView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        // 画笔初始化
        bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        earPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pupilPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mouthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mouthPaint.setStyle(Paint.Style.STROKE);
        mouthPaint.setStrokeWidth(dp(2));
        mouthPaint.setStrokeCap(Paint.Cap.ROUND);
        blushPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pawPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        groundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sparklePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // 传感器
        sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);

        // 星星粒子初始化
        for (int i = 0; i < sparkles.length; i++) {
            sparkles[i] = rng.nextFloat();
        }

        // 闲置呼吸动画
        idleAnimator = ValueAnimator.ofFloat(0f, 2f * (float) Math.PI);
        idleAnimator.setDuration(3000);
        idleAnimator.setRepeatCount(ValueAnimator.INFINITE);
        idleAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        idleAnimator.addUpdateListener(animation -> {
            breathePhase = (float) animation.getAnimatedValue();
            wavePhase += 0.05f;
            invalidate();
        });
        idleAnimator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        cx = w / 2f;
        cy = h * 0.45f;
        baseSize = Math.min(w, h) * 0.22f;
        currentSize = baseSize;
    }

    // ------------------------ 公开方法 ------------------------

    /** 跳舞 */
    public void dance() {
        if (activeAnimator != null) activeAnimator.cancel();
        switchState(State.DANCE);

        AnimatorSet set = new AnimatorSet();

        // 跳跃 + 压扁
        ValueAnimator jump = ValueAnimator.ofFloat(0f, 1f);
        jump.setDuration(600);
        jump.setInterpolator(new BounceInterpolator());
        jump.addUpdateListener(a -> {
            offsetY = -baseSize * 0.5f * (float) a.getAnimatedValue();
            currentSize = baseSize * (1f + 0.15f * (1f - (float) a.getAnimatedValue()));
            rotation = (float) Math.sin(a.getAnimatedFraction() * Math.PI * 4) * 15f;
        });

        // 耳朵摆动
        ValueAnimator ears = ValueAnimator.ofFloat(0f, 1f);
        ears.setDuration(600);
        ears.addUpdateListener(a -> earWiggle = (float) Math.sin(a.getAnimatedFraction() * Math.PI * 6) * 0.3f);

        // 眼睛缩放
        ValueAnimator eyes = ValueAnimator.ofFloat(1f, 0.3f, 1f, 0.3f, 1f);
        eyes.setDuration(600);
        eyes.addUpdateListener(a -> eyeScale = (float) a.getAnimatedValue());

        // 嘴巴
        ValueAnimator mouth = ValueAnimator.ofFloat(0f, 1f);
        mouth.setDuration(600);
        mouth.addUpdateListener(a -> mouthCurve = (float) Math.sin(a.getAnimatedFraction() * Math.PI * 2) * 0.5f);

        // 星星粒子
        ValueAnimator spark = ValueAnimator.ofFloat(0f, 1f);
        spark.setDuration(800);
        spark.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            for (int i = 0; i < sparkles.length; i++) {
                sparkles[i] = p + i * 0.1f;
            }
        });

        set.playTogether(jump, ears, eyes, mouth, spark);
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                switchState(State.IDLE);
            }
        });
        activeAnimator = set;
        set.start();
    }

    /** 喂食 */
    public void feed() {
        if (activeAnimator != null) activeAnimator.cancel();
        switchState(State.EAT);

        AnimatorSet set = new AnimatorSet();

        // 变大
        ValueAnimator grow = ValueAnimator.ofFloat(baseSize, baseSize * 1.25f, baseSize);
        grow.setDuration(1500);
        grow.setInterpolator(new OvershootInterpolator(2f));
        grow.addUpdateListener(a -> currentSize = (float) a.getAnimatedValue());

        // 爱心眼
        heartEyes = true;
        ValueAnimator spark = ValueAnimator.ofFloat(0f, 1f);
        spark.setDuration(1500);
        spark.addUpdateListener(a -> {
            for (int i = 0; i < sparkles.length; i++) {
                sparkles[i] = (float) a.getAnimatedValue() + i * 0.05f;
            }
        });

        set.playTogether(grow, spark);
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                heartEyes = false;
                switchState(State.IDLE);
            }
        });
        activeAnimator = set;
        set.start();
    }

    /** 重置状态 */
    public void resetPet() {
        if (activeAnimator != null) activeAnimator.cancel();
        switchState(State.IDLE);
        currentSize = baseSize;
        offsetX = 0f;
        offsetY = 0f;
        rotation = 0f;
        earWiggle = 0f;
        eyeScale = 1f;
        mouthCurve = 0f;
        blushAlpha = 1f;
        heartEyes = false;
        invalidate();
    }

    // ------------------------ 传感器 ------------------------

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_GRAVITY) return;

        float newX = event.values[0];
        float newY = event.values[1];
        float newZ = event.values[2];

        // 摇晃检测
        long now = System.currentTimeMillis();
        float diffX = Math.abs(newX - lastShakeX);
        float diffY = Math.abs(newY - lastShakeY);
        if ((diffX > 3f || diffY > 3f) && currentState == State.IDLE) {
            if (now - lastShakeTime < 400) {
                dispatchShake();
            }
            lastShakeTime = now;
        }
        lastShakeX = newX;
        lastShakeY = newY;

        // 倾斜驱动（仅在闲置时）
        if (currentState != State.IDLE && currentState != State.TILT_LEFT
                && currentState != State.TILT_RIGHT && currentState != State.TILT_FORWARD
                && currentState != State.TILT_BACK) return;

        float prevGravX = gravX;
        float prevGravY = gravY;
        gravX = gravX * 0.7f + newX * 0.3f;   // 低通滤波
        gravY = gravY * 0.7f + newY * 0.3f;

        if (currentState == State.IDLE) {
            if (gravX < -3f) switchState(State.TILT_LEFT);
            else if (gravX > 3f) switchState(State.TILT_RIGHT);
            else if (gravY < -3f) switchState(State.TILT_FORWARD);
            else if (gravY > 5f) switchState(State.TILT_BACK);
        } else if (currentState != State.IDLE) {
            // 如果倾斜状态改变了方向
            State newState = null;
            if (gravX < -3f) newState = State.TILT_LEFT;
            else if (gravX > 3f) newState = State.TILT_RIGHT;
            else if (gravY < -3f) newState = State.TILT_FORWARD;
            else if (gravY > 5f) newState = State.TILT_BACK;
            else newState = State.IDLE;

            if (newState != currentState) switchState(newState);
        }

        // 倾斜幅度映射
        float tiltAmount = Math.abs(gravX) > Math.abs(gravY) ? gravX : gravY;
        switch (currentState) {
            case TILT_LEFT:
                offsetX = -baseSize * 0.25f * Math.min(Math.abs(gravX) / 5f, 1f);
                rotation = -15f * Math.min(Math.abs(gravX) / 5f, 1f);
                earWiggle = 0.15f;
                break;
            case TILT_RIGHT:
                offsetX = baseSize * 0.25f * Math.min(Math.abs(gravX) / 5f, 1f);
                rotation = 15f * Math.min(Math.abs(gravX) / 5f, 1f);
                earWiggle = -0.15f;
                break;
            case TILT_FORWARD:
                currentSize = baseSize * (1f - 0.12f * Math.min(Math.abs(gravY) / 5f, 1f));
                offsetY = baseSize * 0.08f;
                eyeScale = 0.85f;
                break;
            case TILT_BACK:
                currentSize = baseSize * (1f + 0.1f * Math.min(Math.abs(gravY) / 8f, 1f));
                eyeScale = 1.15f;
                break;
            default:
                break;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void dispatchShake() {
        if (currentState != State.IDLE) return;
        switchState(State.SHAKE);
        handler.postDelayed(() -> {
            if (currentState == State.SHAKE) switchState(State.IDLE);
        }, 600);
    }

    // ------------------------ 状态切换 ------------------------

    private void switchState(State newState) {
        if (newState == currentState) return;
        previousState = currentState;
        currentState = newState;
        stateEndTime = System.currentTimeMillis() + 2000;

        // 离开倾斜态时平滑复位
        if (previousState == State.TILT_LEFT || previousState == State.TILT_RIGHT
                || previousState == State.TILT_FORWARD || previousState == State.TILT_BACK) {
            smoothReset();
        }

        // 呼吸调整
        if (currentState == State.EAT) {
            blushAlpha = 0.6f;
        } else {
            blushAlpha = 1f;
        }
    }

    private void smoothReset() {
        ValueAnimator resetAnim = ValueAnimator.ofFloat(0f, 1f);
        resetAnim.setDuration(300);
        resetAnim.setInterpolator(new OvershootInterpolator(1f));
        final float startOX = offsetX, startOY = offsetY, startRot = rotation;
        final float startSize = currentSize, startEye = eyeScale, startEar = earWiggle;
        resetAnim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            offsetX = startOX * (1f - t);
            offsetY = startOY * (1f - t);
            rotation = startRot * (1f - t);
            currentSize = baseSize + (startSize - baseSize) * (1f - t);
            eyeScale = 1f + (startEye - 1f) * (1f - t);
            earWiggle = startEar * (1f - t);
        });
        resetAnim.start();
    }

    // ------------------------ 触摸 ------------------------

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            dance();
            performClick();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    // ------------------------ 绘制 ------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float s = currentSize;
        float ox = offsetX;
        float oy = offsetY;

        canvas.save();
        canvas.translate(cx + ox, cy + oy);
        canvas.rotate(rotation);

        // ---- 阴影 ----
        drawShadow(canvas, s);

        // ---- 耳朵 ----
        drawEars(canvas, s);

        // ---- 身体 ----
        drawBody(canvas, s);

        // ---- 爪子 ----
        drawPaws(canvas, s);

        // ---- 眼睛 ----
        drawEyes(canvas, s);

        // ---- 腮红 ----
        drawBlush(canvas, s);

        // ---- 嘴巴 ----
        drawMouth(canvas, s);

        canvas.restore();

        // ---- 地面阴影 ----
        drawGroundShadow(canvas, s);

        // ---- 星星 ----
        if (currentState == State.DANCE || currentState == State.EAT) {
            drawSparkles(canvas, cx + ox, cy + oy, s);
        }

        // ---- 粒子动画推进 ----
        if (currentState != State.DANCE && currentState != State.EAT) {
            for (int i = 0; i < sparkles.length; i++) {
                sparkles[i] -= 0.02f;
                if (sparkles[i] < -0.5f) sparkles[i] = -0.5f;
            }
        }
    }

    // ----------------------------------------------------------------
    // 各部件绘制
    // ----------------------------------------------------------------

    private void drawShadow(Canvas canvas, float s) {
        int shadowAlpha = 40 + (int) (20 * (1f - offsetY / (baseSize * 0.5f + 1f)));
        shadowPaint.setColor(adjustAlpha(COLOR_SHADOW, shadowAlpha / 255f));
        shadowPaint.setStyle(Paint.Style.FILL);
        canvas.drawOval(-s * 0.9f, s * 0.25f, s * 0.9f, s * 0.45f, shadowPaint);
    }

    /** 身体（椭圆形渐变） */
    private void drawBody(Canvas canvas, float s) {
        RectF bodyRect = new RectF(-s * 0.85f, -s * 0.7f, s * 0.85f, s * 0.85f);

        float breathScale = 1f + 0.02f * (float) Math.sin(breathePhase);
        bodyRect.inset(-s * 0.01f * breathScale, -s * 0.01f * breathScale);

        LinearGradient bodyGrad = new LinearGradient(
                0, bodyRect.top, 0, bodyRect.bottom,
                COLOR_BODY_START, COLOR_BODY_END, Shader.TileMode.CLAMP);
        bodyPaint.setShader(bodyGrad);
        bodyPaint.setStyle(Paint.Style.FILL);
        canvas.drawOval(bodyRect, bodyPaint);
        bodyPaint.setShader(null);
    }

    /** 耳朵（三角形 + 内耳） */
    private void drawEars(Canvas canvas, float s) {
        float earW = s * 0.28f;
        float earH = s * 0.6f;
        float earX = s * 0.55f;

        // 左耳
        drawSingleEar(canvas, -earX, -s * 0.55f, earW, earH, -10f - earWiggle * 30f);
        // 右耳
        drawSingleEar(canvas, earX, -s * 0.55f, earW, earH, 10f + earWiggle * 30f);
    }

    private void drawSingleEar(Canvas canvas, float x, float y, float w, float h, float angle) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(angle);

        Path earPath = new Path();
        earPath.moveTo(0, -h);
        earPath.lineTo(-w / 2, h * 0.4f);
        earPath.lineTo(w / 2, h * 0.4f);
        earPath.close();

        earPaint.setStyle(Paint.Style.FILL);

        // 外耳渐变
        LinearGradient earGrad = new LinearGradient(0, -h, 0, h * 0.4f, COLOR_BODY_START, COLOR_BODY_END, Shader.TileMode.CLAMP);
        earPaint.setShader(earGrad);
        canvas.drawPath(earPath, earPaint);
        earPaint.setShader(null);

        // 内耳
        Path innerEar = new Path();
        innerEar.moveTo(0, -h * 0.75f);
        innerEar.lineTo(-w * 0.3f, h * 0.2f);
        innerEar.lineTo(w * 0.3f, h * 0.2f);
        innerEar.close();
        earPaint.setColor(COLOR_EAR_INNER);
        canvas.drawPath(innerEar, earPaint);

        canvas.restore();
    }

    /** 眼睛 */
    private void drawEyes(Canvas canvas, float s) {
        float eyeR = s * 0.13f * eyeScale;
        float eyeY = -s * 0.1f;
        float eyeGap = s * 0.3f;

        if (heartEyes) {
            drawHeartEye(canvas, -eyeGap, eyeY, eyeR * 1.3f);
            drawHeartEye(canvas, eyeGap, eyeY, eyeR * 1.3f);
        } else {
            drawSingleEye(canvas, -eyeGap, eyeY, eyeR);
            drawSingleEye(canvas, eyeGap, eyeY, eyeR);
        }
    }

    private void drawSingleEye(Canvas canvas, float x, float y, float r) {
        // 眼白
        eyePaint.setColor(Color.WHITE);
        eyePaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x, y, r, eyePaint);

        // 瞳孔
        float pupilR = r * 0.55f;
        float pupilDir = Math.min(Math.max(-gravX / 5f, -0.3f), 0.3f);
        pupilPaint.setColor(Color.parseColor("#2D1B0E"));
        canvas.drawCircle(x + pupilDir * r * 0.2f, y, pupilR, pupilPaint);

        // 高光
        highlightPaint.setColor(Color.WHITE);
        highlightPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x - pupilR * 0.5f, y - pupilR * 0.5f, pupilR * 0.35f, highlightPaint);
        canvas.drawCircle(x + pupilR * 0.3f, y - pupilR * 0.2f, pupilR * 0.18f, highlightPaint);
    }

    private void drawHeartEye(Canvas canvas, float x, float y, float size) {
        Paint heartPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        heartPaint.setColor(0xFFFF4081);
        heartPaint.setStyle(Paint.Style.FILL);
        Path heart = createHeartPath(x, y, size);
        canvas.drawPath(heart, heartPaint);

        // 小高光
        highlightPaint.setColor(Color.WHITE);
        canvas.drawCircle(x - size * 0.2f, y - size * 0.25f, size * 0.15f, highlightPaint);
    }

    private Path createHeartPath(float cx, float cy, float size) {
        Path path = new Path();
        float top = cy - size * 0.6f;
        float bottom = cy + size * 0.6f;
        path.moveTo(cx, bottom);
        path.cubicTo(cx - size * 1.2f, cy * 0.8f, cx - size, top, cx, cy + size * 0.1f);
        path.cubicTo(cx + size, top, cx + size * 1.2f, cy * 0.8f, cx, bottom);
        return path;
    }

    /** 腮红 */
    private void drawBlush(Canvas canvas, float s) {
        float r = s * 0.12f;
        float blushY = s * 0.2f;
        float blushX = s * 0.45f;
        blushPaint.setColor(Color.argb((int)(100 * blushAlpha), 0xE9, 0x1E, 0x63));
        blushPaint.setStyle(Paint.Style.FILL);

        // 径向渐变模拟柔和腮红
        canvas.drawCircle(-blushX, blushY, r, blushPaint);
        canvas.drawCircle(blushX, blushY, r, blushPaint);
    }

    /** 嘴巴 */
    private void drawMouth(Canvas canvas, float s) {
        float mouthY = s * 0.25f;

        if (currentState == State.EAT) {
            // 开心的大嘴
            mouthPaint.setColor(Color.parseColor("#C62828"));
            mouthPaint.setStrokeWidth(dp(2.5f));
            Path mouthPath = new Path();
            mouthPath.addArc(-s * 0.2f, mouthY - s * 0.1f, s * 0.2f, mouthY + s * 0.1f, 0, 180);
            canvas.drawPath(mouthPath, mouthPaint);
        } else {
            // 弧度嘴巴
            float curve = mouthCurve != 0 ? mouthCurve : 0.1f + 0.03f * (float) Math.sin(breathePhase * 0.7f);
            mouthPaint.setColor(Color.parseColor("#AD1457"));
            mouthPaint.setStrokeWidth(dp(2f));

            Path mouthPath = new Path();
            mouthPath.moveTo(-s * 0.15f, mouthY);
            mouthPath.quadTo(0, mouthY + s * 0.15f * curve, s * 0.15f, mouthY);
            canvas.drawPath(mouthPath, mouthPaint);
        }
    }

    /** 爪子 */
    private void drawPaws(Canvas canvas, float s) {
        pawPaint.setColor(COLOR_PAW);
        pawPaint.setStyle(Paint.Style.FILL);

        float pawR = s * 0.2f;
        float pawY = s * 0.6f;
        float pawX = s * 0.7f;

        // 左手
        float leftWave = (float) Math.sin(wavePhase) * s * 0.08f;
        canvas.drawCircle(-pawX, pawY + leftWave, pawR, pawPaint);
        drawPawLines(canvas, -pawX, pawY + leftWave, pawR);

        // 右手
        float rightWave = (float) Math.cos(wavePhase + 1f) * s * 0.08f;
        canvas.drawCircle(pawX, pawY + rightWave, pawR, pawPaint);
        drawPawLines(canvas, pawX, pawY + rightWave, pawR);

        // 小脚
        float footY = s * 0.78f;
        float footX = s * 0.4f;
        canvas.drawOval(-footX - s * 0.05f, footY - pawR * 0.6f, -footX + s * 0.2f, footY + pawR * 0.6f, pawPaint);
        canvas.drawOval(footX - s * 0.2f, footY - pawR * 0.6f, footX + s * 0.05f, footY + pawR * 0.6f, pawPaint);
    }

    private void drawPawLines(Canvas canvas, float x, float y, float r) {
        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setColor(0x55AD1457);
        linePaint.setStrokeWidth(dp(1f));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = -1; i <= 1; i++) {
            canvas.drawLine(x + i * r * 0.3f, y - r * 0.4f, x + i * r * 0.3f, y + r * 0.4f, linePaint);
        }
    }

    /** 地面阴影 */
    private void drawGroundShadow(Canvas canvas, float s) {
        groundPaint.setColor(COLOR_GROUND);
        groundPaint.setStyle(Paint.Style.FILL);
        float shadowY = cy + baseSize * 0.85f;
        float shadowW = s * 0.7f;
        float shadowH = s * 0.08f;
        RectF groundRect = new RectF(cx - shadowW, shadowY - shadowH, cx + shadowW, shadowY + shadowH);
        canvas.drawOval(groundRect, groundPaint);
    }

    /** 星星粒子 */
    private void drawSparkles(Canvas canvas, float ox, float oy, float s) {
        sparklePaint.setColor(COLOR_SPARKLE);
        sparklePaint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < sparkles.length; i++) {
            float t = sparkles[i];
            if (t < 0f || t > 1.5f) continue;

            float angle = i * 137.5f; // 黄金角度分布
            float dist = s * 1.2f + s * t * 0.8f;
            float sx = ox + (float) Math.cos(Math.toRadians(angle)) * dist;
            float sy = oy - s * 0.3f - t * s * 1.2f;
            float alpha = 1f - Math.abs(t - 0.5f) * 2f;
            if (alpha < 0f) alpha = 0f;

            sparklePaint.setAlpha((int) (alpha * 200));
            float sr = dp(2.5f) * (1f + t * 0.5f);
            drawStar(canvas, sx, sy, sr, sparklePaint);
        }
    }

    private void drawStar(Canvas canvas, float cx, float cy, float r, Paint paint) {
        Path star = new Path();
        for (int i = 0; i < 5; i++) {
            float angle = (float) (i * 72 - 90);
            float outerR = r;
            float innerR = r * 0.4f;
            float ox = cx + (float) Math.cos(Math.toRadians(angle)) * outerR;
            float oy = cy + (float) Math.sin(Math.toRadians(angle)) * outerR;
            float ix = cx + (float) Math.cos(Math.toRadians(angle + 36)) * innerR;
            float iy = cy + (float) Math.sin(Math.toRadians(angle + 36)) * innerR;
            if (i == 0) star.moveTo(ox, oy);
            else star.lineTo(ox, oy);
            star.lineTo(ix, iy);
        }
        star.close();
        canvas.drawPath(star, paint);
    }

    // ----------------------------------------------------------------
    // 工具方法
    // ----------------------------------------------------------------

    private int adjustAlpha(int color, float alpha) {
        int a = Math.min(255, Math.max(0, (int) (Color.alpha(color) * alpha)));
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    private float dp(float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp,
                getResources().getDisplayMetrics());
    }

    // ------------------------ 生命周期 ------------------------

    public void startSensors() {
        if (gravitySensor != null) {
            sensorManager.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    public void stopSensors() {
        sensorManager.unregisterListener(this);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startSensors();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopSensors();
        if (idleAnimator != null) {
            idleAnimator.cancel();
            idleAnimator = null;
        }
        if (activeAnimator != null) {
            activeAnimator.cancel();
            activeAnimator = null;
        }
    }
}
