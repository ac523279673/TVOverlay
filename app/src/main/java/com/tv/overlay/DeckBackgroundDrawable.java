package com.tv.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;

/* JADX INFO: loaded from: classes.dex */
public class DeckBackgroundDrawable extends Drawable {
    private LinearGradient base;
    private int cachedH;
    private int cachedW;
    private final float gridStep;
    private RadialGradient mintGlow;
    private RadialGradient orangeGlow;
    private final Paint fill = new Paint(1);
    private final Paint line = new Paint(1);

    public DeckBackgroundDrawable(Context ctx) {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        this.gridStep = dm.density * 36.0f;
        this.line.setStrokeWidth(Math.max(1.0f, dm.density));
        this.line.setColor(150994943);
    }

    private void ensure(int w, int h) {
        if (w == this.cachedW && h == this.cachedH && this.base != null) {
            return;
        }
        this.cachedW = w;
        this.cachedH = h;
        float fw = Math.max(1, w);
        float fh = Math.max(1, h);
        this.base = new LinearGradient(0.0f, 0.0f, fw * 0.35f, fh, new int[]{-16184820, -15987183, -16316406}, new float[]{0.0f, 0.5f, 1.0f}, Shader.TileMode.CLAMP);
        this.orangeGlow = new RadialGradient(fw * 0.08f, 0.0f, fw * 0.52f, new int[]{654277189, 184515141, 16742981}, new float[]{0.0f, 0.45f, 1.0f}, Shader.TileMode.CLAMP);
        this.mintGlow = new RadialGradient(fw * 0.96f, fh, fw * 0.5f, new int[]{442753203, 107208883, 6545587}, new float[]{0.0f, 0.45f, 1.0f}, Shader.TileMode.CLAMP);
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        int w = getBounds().width();
        int h = getBounds().height();
        if (w <= 0 || h <= 0) {
            return;
        }
        ensure(w, h);
        this.fill.setShader(this.base);
        canvas.drawRect(getBounds(), this.fill);
        this.fill.setShader(this.orangeGlow);
        canvas.drawRect(getBounds(), this.fill);
        this.fill.setShader(this.mintGlow);
        canvas.drawRect(getBounds(), this.fill);
        this.fill.setShader(null);
        if (this.gridStep > 1.0f) {
            float x = this.gridStep;
            while (x < w) {
                canvas.drawLine(x, 0.0f, x, h, this.line);
                x += this.gridStep;
            }
            float y = this.gridStep;
            while (y < h) {
                canvas.drawLine(0.0f, y, w, y, this.line);
                y += this.gridStep;
            }
        }
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int alpha) {
        this.fill.setAlpha(alpha);
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
        this.fill.setColorFilter(colorFilter);
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -1;
    }
}
