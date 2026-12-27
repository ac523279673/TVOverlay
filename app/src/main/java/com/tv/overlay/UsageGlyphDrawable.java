package com.tv.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/* JADX INFO: loaded from: classes.dex */
class UsageGlyphDrawable extends Drawable {
    static final int BACK = 2;
    static final int CLOCK = 1;
    static final int SEARCH = 0;
    private final Paint paint = new Paint(1);
    private final float sizePx;
    private final int type;

    UsageGlyphDrawable(Context ctx, int type, int color) {
        this.type = type;
        float density = ctx.getResources().getDisplayMetrics().density;
        this.sizePx = 18.0f * density;
        this.paint.setColor(color);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeWidth(1.8f * density);
        this.paint.setStrokeCap(Paint.Cap.ROUND);
        this.paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override // android.graphics.drawable.Drawable
    public int getIntrinsicWidth() {
        return Math.round(this.sizePx);
    }

    @Override // android.graphics.drawable.Drawable
    public int getIntrinsicHeight() {
        return Math.round(this.sizePx);
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float w = b.width();
        float h = b.height();
        if (w > 0.0f && h > 0.0f) {
            float s = Math.min(w, h);
            float u = s / 18.0f;
            float left = b.left + ((w - s) / 2.0f);
            float top = b.top + ((h - s) / 2.0f);
            float cx = left + (u * 9.0f);
            float cy = top + (9.0f * u);
            if (this.type == 0) {
                canvas.drawCircle((u * 8.0f) + left, (8.0f * u) + top, 4.9f * u, this.paint);
                canvas.drawLine((u * 11.6f) + left, top + (11.6f * u), (u * 15.6f) + left, top + (15.6f * u), this.paint);
            } else if (this.type == 1) {
                canvas.drawCircle(cx, cy, 6.1f * u, this.paint);
                canvas.drawLine(cx, cy - (3.3f * u), cx, cy, this.paint);
                canvas.drawLine(cx, cy, cx + (2.7f * u), cy + (1.6f * u), this.paint);
            } else {
                canvas.drawLine(left + (14.6f * u), cy, left + (3.5f * u), cy, this.paint);
                canvas.drawLine(left + (u * 7.5f), cy - (u * 4.0f), left + (u * 3.2f), cy, this.paint);
                canvas.drawLine(left + (7.5f * u), cy + (4.0f * u), left + (3.2f * u), cy, this.paint);
            }
        }
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int alpha) {
        this.paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
        this.paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -3;
    }
}
