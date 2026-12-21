package com.aaris.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Glowing corner brackets and a centre cross, drawn over the camera preview. */
public class ScanFrameView extends View {
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ScanFrameView(Context c, AttributeSet a) {
        super(c, a);
        line.setColor(0xFFFFFFFF);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeWidth(Ui.dp(c, 4));
        glow.set(line);
        glow.setColor(0x663DDC5A);
        glow.setStrokeWidth(Ui.dp(c, 10));
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        float size = Math.min(w, h) * 0.72f;
        float l = (w - size) / 2;
        float t = (h - size) / 2 - h * 0.05f;
        float r = l + size;
        float b = t + size;
        float arm = size * 0.16f;
        for (Paint p : new Paint[]{glow, line}) {
            c.drawLine(l, t, l + arm, t, p);
            c.drawLine(l, t, l, t + arm, p);
            c.drawLine(r, t, r - arm, t, p);
            c.drawLine(r, t, r, t + arm, p);
            c.drawLine(l, b, l + arm, b, p);
            c.drawLine(l, b, l, b - arm, p);
            c.drawLine(r, b, r - arm, b, p);
            c.drawLine(r, b, r, b - arm, p);
        }
        float cx = w / 2;
        float cy = t + size / 2;
        float cross = Ui.dp(getContext(), 14);
        c.drawLine(cx - cross, cy, cx + cross, cy, line);
        c.drawLine(cx, cy - cross, cx, cy + cross, line);
    }
}
