package com.tv.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;

/* JADX INFO: loaded from: classes.dex */
public class DeckGridDrawable extends Drawable {
    private final float gridStep;
    private final float radius;
    private final Paint fill = new Paint(1);
    private final Paint stroke = new Paint(1);
    private final Paint grid = new Paint(1);
    private final Path clip = new Path();
    private final RectF rect = new RectF();

    public DeckGridDrawable(Context ctx) {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        this.radius = dm.density * 8.0f;
        this.gridStep = dm.density * 22.0f;
        this.fill.setColor(-16316149);
        this.stroke.setStyle(Paint.Style.STROKE);
        this.stroke.setStrokeWidth(Math.max(1.0f, dm.density));
        this.stroke.setColor(-14538704);
        this.grid.setStrokeWidth(Math.max(1.0f, dm.density * 0.8f));
        this.grid.setColor(184549375);
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        RectF r = this.rect;
        r.set(getBounds());
        if (r.width() <= 0.0f || r.height() <= 0.0f) {
            return;
        }
        this.clip.reset();
        this.clip.addRoundRect(r, this.radius, this.radius, Path.Direction.CW);
        canvas.drawRoundRect(r, this.radius, this.radius, this.fill);
        int save = canvas.save();
        canvas.clipPath(this.clip);
        float x = r.left;
        float f = this.gridStep;
        while (true) {
            x += f;
            if (x >= r.right) {
                break;
            }
            canvas.drawLine(x, r.top, x, r.bottom, this.grid);
            f = this.gridStep;
        }
        float y = r.top;
        float f2 = this.gridStep;
        while (true) {
            y += f2;
            if (y < r.bottom) {
                canvas.drawLine(r.left, y, r.right, y, this.grid);
                f2 = this.gridStep;
            } else {
                canvas.restoreToCount(save);
                canvas.drawRoundRect(r, this.radius, this.radius, this.stroke);
                return;
            }
        }
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int alpha) {
        this.fill.setAlpha(alpha);
        this.stroke.setAlpha(alpha);
        this.grid.setAlpha(alpha);
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
        this.fill.setColorFilter(colorFilter);
        this.stroke.setColorFilter(colorFilter);
        this.grid.setColorFilter(colorFilter);
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -1;
    }
}
