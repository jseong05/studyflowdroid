package com.mlm.studymngr.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class PixelPlantView extends View {
    private int stage = 1;
    private final Paint paint = new Paint();

    public PixelPlantView(Context c) { super(c); }
    public PixelPlantView(Context c, AttributeSet a) { super(c, a); }

    public void setStage(int stage) {
        this.stage = Math.max(1, Math.min(5, stage));
        invalidate();
    }

    private void px(Canvas c, float u, int x, int y, int w, int h, String hex) {
        paint.setColor(Color.parseColor(hex));
        c.drawRect(x * u, y * u, (x + w) * u, (y + h) * u, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float u = Math.min(getWidth(), getHeight()) / 16f;
        // Pot
        px(c, u, 5, 12, 6, 3, "#B45309");
        px(c, u, 4, 11, 8, 1, "#D97706");
        px(c, u, 6, 13, 4, 1, "#92400E");

        if (stage == 1) {
            px(c, u, 7, 9, 2, 2, "#22C55E");
            px(c, u, 6, 8, 1, 1, "#4ADE80");
            px(c, u, 9, 8, 1, 1, "#4ADE80");
        } else if (stage == 2) {
            px(c, u, 7, 7, 2, 4, "#16A34A");
            px(c, u, 4, 6, 3, 2, "#4ADE80");
            px(c, u, 9, 5, 3, 2, "#22C55E");
            px(c, u, 6, 4, 4, 2, "#86EFAC");
        } else if (stage == 3) {
            px(c, u, 7, 7, 2, 4, "#78350F");
            px(c, u, 4, 4, 8, 4, "#16A34A");
            px(c, u, 5, 2, 6, 3, "#22C55E");
            px(c, u, 5, 4, 1, 1, "#F43F5E");
            px(c, u, 10, 3, 1, 1, "#FBBF24");
        } else if (stage == 4) {
            px(c, u, 7, 7, 2, 4, "#4F46E5");
            px(c, u, 3, 4, 10, 4, "#06B6D4");
            px(c, u, 5, 2, 6, 3, "#38BDF8");
            px(c, u, 7, 1, 2, 1, "#E0F2FE");
            px(c, u, 2, 2, 1, 1, "#FDE047");
            px(c, u, 13, 3, 1, 1, "#FDE047");
        } else {
            px(c, u, 7, 7, 2, 4, "#EAB308");
            px(c, u, 3, 4, 10, 4, "#F59E0B");
            px(c, u, 4, 2, 8, 3, "#FBBF24");
            px(c, u, 6, 1, 4, 1, "#FEF08A");
            px(c, u, 2, 1, 1, 1, "#38BDF8");
            px(c, u, 13, 1, 1, 1, "#38BDF8");
        }
    }
}
