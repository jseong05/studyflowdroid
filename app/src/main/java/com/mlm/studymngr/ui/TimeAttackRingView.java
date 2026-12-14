package com.mlm.studymngr.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.mlm.studymngr.R;

public class TimeAttackRingView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float progress = 1.0f;

    public TimeAttackRingView(Context context) {
        super(context);
        init(context);
    }

    public TimeAttackRingView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public TimeAttackRingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float stroke = 14f * getResources().getDisplayMetrics().density;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.progress_track));

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(stroke);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setProgressFraction(float fraction) {
        this.progress = Math.max(0f, Math.min(1f, fraction));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float pad = arcPaint.getStrokeWidth() / 2f + 8f;
        oval.set(pad, pad, w - pad, h - pad);
        SweepGradient sg = new SweepGradient(
            w / 2f,
            h / 2f,
            new int[]{
                Color.parseColor("#6366F1"),
                Color.parseColor("#06B6D4"),
                Color.parseColor("#10B981"),
                Color.parseColor("#6366F1")
            },
            null
        );
        arcPaint.setShader(sg);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawOval(oval, trackPaint);
        canvas.drawArc(oval, -90f, 360f * progress, false, arcPaint);
    }
}
