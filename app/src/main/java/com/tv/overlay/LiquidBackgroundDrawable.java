package com.tv.overlay;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import java.util.Random;

/* JADX INFO: loaded from: classes.dex */
public class LiquidBackgroundDrawable extends Drawable {
    private LinearGradient baseGradient;
    private int cachedH;
    private int cachedW;
    private RadialGradient[] glows;
    private final BitmapShader noiseShader;
    private LinearGradient sweepGradient;
    private final Paint paint = new Paint(1);
    private final Paint noisePaint = new Paint(1);
    private final Rect bounds = new Rect();

    public LiquidBackgroundDrawable() {
        Bitmap noise = buildNoise(96);
        this.noiseShader = new BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        this.noisePaint.setShader(this.noiseShader);
    }

    private static Bitmap buildNoise(int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int[] pixels = new int[size * size];
        Random rnd = new Random(20261224L);
        for (int i = 0; i < pixels.length; i++) {
            int v = rnd.nextInt(66) + 190;
            int a = rnd.nextInt(15);
            pixels[i] = Color.argb(a, v, v, v);
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size);
        return bmp;
    }

    private void ensureGradients(int w, int h) {
        if (w == this.cachedW && h == this.cachedH && this.glows != null) {
            return;
        }
        this.cachedW = w;
        this.cachedH = h;
        float fw = Math.max(1, w);
        float fh = Math.max(1, h);
        this.baseGradient = new LinearGradient(0.0f, 0.0f, fw * 0.25f, fh, new int[]{-16579317, -16381163, -16579317}, new float[]{0.0f, 0.5f, 1.0f}, Shader.TileMode.CLAMP);
        this.sweepGradient = new LinearGradient(fw, 0.0f, 0.0f, fh, new int[]{0, 276815871, 105890807, 0}, new float[]{0.18f, 0.42f, 0.58f, 0.86f}, Shader.TileMode.CLAMP);
        this.glows = new RadialGradient[]{new RadialGradient(fw * 0.04f, fh * 0.01f, fw * 0.46f, new int[]{-870346753, 1293914111, 2068479}, new float[]{0.0f, 0.42f, 1.0f}, Shader.TileMode.CLAMP), new RadialGradient(fw * 0.97f, fh * 0.02f, fw * 0.42f, new int[]{-1200927233, 946556415, 7032319}, new float[]{0.0f, 0.42f, 1.0f}, Shader.TileMode.CLAMP), new RadialGradient(fw * 1.02f, fh * 0.52f, fw * 0.38f, new int[]{-1725773569, 639813887, 2279679}, new float[]{0.0f, 0.42f, 1.0f}, Shader.TileMode.CLAMP), new RadialGradient(fw * 0.95f, fh * 1.02f, fw * 0.4f, new int[]{-1711317862, 654269594, 16735386}, new float[]{0.0f, 0.42f, 1.0f}, Shader.TileMode.CLAMP), new RadialGradient(fw * 0.02f, fh * 1.02f, fw * 0.4f, new int[]{-2145331520, 522245824, 2152128}, new float[]{0.0f, 0.42f, 1.0f}, Shader.TileMode.CLAMP), new RadialGradient(fw * 0.24f, fh * 0.58f, fw * 0.34f, new int[]{639285247, 135968767, 1751039}, new float[]{0.0f, 0.5f, 1.0f}, Shader.TileMode.CLAMP)};
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) {
            return;
        }
        ensureGradients(b.width(), b.height());
        this.paint.setShader(this.baseGradient);
        canvas.drawRect(b, this.paint);
        for (RadialGradient g : this.glows) {
            this.paint.setShader(g);
            canvas.drawRect(b, this.paint);
        }
        this.paint.setShader(this.sweepGradient);
        canvas.drawRect(b, this.paint);
        this.noisePaint.setShader(this.noiseShader);
        canvas.drawRect(b, this.noisePaint);
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int alpha) {
        this.paint.setAlpha(alpha);
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter colorFilter) {
        this.paint.setColorFilter(colorFilter);
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return -1;
    }

    @Override // android.graphics.drawable.Drawable
    public boolean isStateful() {
        return false;
    }

    @Override // android.graphics.drawable.Drawable
    protected void onBoundsChange(Rect rect) {
        this.bounds.set(rect);
    }
}
