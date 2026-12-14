package com.mlm.studymngr.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.mlm.studymngr.R;

import java.util.ArrayList;
import java.util.List;

public class SubjectStackedBarView extends View {

    public static class Segment {
        public final float fraction;
        public final int color;
        public Segment(float fraction, int color) {
            this.fraction = fraction;
            this.color = color;
        }
    }

    private final List<Segment> segments = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF bounds = new RectF();

    public SubjectStackedBarView(Context context) {
        super(context);
        init(context);
    }

    public SubjectStackedBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SubjectStackedBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        trackPaint.setColor(ContextCompat.getColor(context, R.color.progress_track));
    }

    public void setSegments(List<Segment> newSegments) {
        segments.clear();
        if (newSegments != null) segments.addAll(newSegments);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float radius = h / 2f;
        bounds.set(0, 0, w, h);

        clipPath.reset();
        clipPath.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);
        canvas.drawRect(bounds, trackPaint);

        float x = 0f;
        for (Segment seg : segments) {
            if (seg.fraction <= 0f) continue;
            float segW = Math.max(4f, w * seg.fraction);
            paint.setColor(seg.color);
            canvas.drawRect(x, 0, Math.min(w, x + segW), h, paint);
            x += segW;
        }
        canvas.restore();
    }
}
