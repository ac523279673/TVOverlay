package com.tv.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Rounded progress bar used by the update dialog. */
public final class UpdateProgressView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private float fraction = 0f;
    private boolean mint = false;

    public UpdateProgressView(Context context) {
        super(context);
        init();
    }

    public UpdateProgressView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public UpdateProgressView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        trackPaint.setStyle(Paint.Style.FILL);
        trackPaint.setColor(0xff181d24);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(0xff2a323d);
        fillPaint.setStyle(Paint.Style.FILL);
    }

    public void setFraction(float f) {
        float nf = Math.max(0f, Math.min(1f, f));
        if (Math.abs(nf - fraction) < 0.0005f) {
            return;
        }
        fraction = nf;
        invalidate();
    }

    public void setMint(boolean useMint) {
        if (mint != useMint) {
            mint = useMint;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float stroke = Math.max(1f, getResources().getDisplayMetrics().density);
        float r = h / 2f;
        rect.set(stroke / 2f, stroke / 2f, w - stroke / 2f, h - stroke / 2f);
        canvas.drawRoundRect(rect, r, r, trackPaint);
        float fillW = Math.max(0f, (w - stroke) * fraction);
        if (fillW > 0.5f) {
            int start = mint ? 0xff3fcf9d : 0xfff3b84b;
            int end = mint ? 0xff63e0b3 : 0xffff9a6a;
            fillPaint.setShader(new LinearGradient(0f, 0f, w, 0f, start, end, Shader.TileMode.CLAMP));
            clip.reset();
            clip.addRoundRect(rect, r, r, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            canvas.drawRect(0f, 0f, Math.max(h, fillW + stroke / 2f), h, fillPaint);
            canvas.restore();
        }
        strokePaint.setStrokeWidth(stroke);
        canvas.drawRoundRect(rect, r, r, strokePaint);
    }
}