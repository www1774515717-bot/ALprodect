package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class TouchPaintView extends View {
    private final Paint bgPaint = new Paint();
    private final Paint gridPaint = new Paint();
    private final List<Stroke> strokes = new ArrayList<>();
    private Stroke currentStroke;
    private int brushColor = Color.parseColor("#4FC3F7");
    private float brushSize = 8f;

    private static class Stroke {
        final Path path = new Path();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Stroke(int color, float size) {
            paint.setColor(color);
            paint.setStrokeWidth(size);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.STROKE);
        }
    }

    public TouchPaintView(Context context, AttributeSet attrs) {
        super(context, attrs);
        bgPaint.setColor(Color.parseColor("#0D1B2A"));
        bgPaint.setStyle(Paint.Style.FILL);
        gridPaint.setColor(Color.parseColor("#15FFFFFF"));
        gridPaint.setStrokeWidth(1f);
    }

    public void addTouchPoint(float x, float y, boolean newStroke) {
        if (newStroke || currentStroke == null) {
            currentStroke = new Stroke(brushColor, brushSize);
            currentStroke.path.moveTo(x, y);
            strokes.add(currentStroke);
        } else {
            currentStroke.path.lineTo(x, y);
        }
        invalidate();
    }

    public void setBrushColor(int color) {
        brushColor = color;
    }

    public void setBrushSize(float size) {
        brushSize = size;
    }

    public void undoLastStroke() {
        if (!strokes.isEmpty()) {
            strokes.remove(strokes.size() - 1);
            currentStroke = null;
            invalidate();
        }
    }

    public void clearCanvas() {
        strokes.clear();
        currentStroke = null;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                currentStroke = new Stroke(brushColor, brushSize);
                currentStroke.path.moveTo(x, y);
                strokes.add(currentStroke);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (currentStroke != null) {
                    currentStroke.path.lineTo(x, y);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (currentStroke != null) {
                    currentStroke.path.lineTo(x, y);
                    currentStroke = null;
                    invalidate();
                }
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);

        for (int i = 0; i < getWidth(); i += 40) {
            canvas.drawLine(i, 0, i, getHeight(), gridPaint);
        }
        for (int i = 0; i < getHeight(); i += 40) {
            canvas.drawLine(0, i, getWidth(), i, gridPaint);
        }

        for (Stroke stroke : strokes) {
            canvas.drawPath(stroke.path, stroke.paint);
        }
    }
}
