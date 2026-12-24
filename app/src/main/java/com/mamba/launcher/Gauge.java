package com.mamba.launcher;

import android.content.Context;
import android.graphics.*;
import android.view.View;

public class Gauge extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float shown, target;
    Gauge(Context c) { super(c); }
    void set(float v) { target = v; invalidate(); }
    @Override protected void onDraw(Canvas c) {
        float r = getHeight() * .46f, x = getWidth() / 2f, y = getHeight() * .54f;
        shown += (target - shown) * .08f;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * .13f);
        for (int i = 0; i < 30; i++) {
            p.setColor(i / 30f < shown ? (i > 23 ? 0xFFFF2D3D : i > 17 ? 0xFFFFC400 : 0xFF39FF14) : 0x44FFFFFF);
            c.drawArc(x - r, y - r, x + r, y + r, 135 + i * 9, 6, false, p);
        }
        double a = Math.toRadians(135 + 270 * shown);
        p.setColor(Color.WHITE); p.setStrokeWidth(r * .05f);
        c.drawLine(x, y, x + (float) Math.cos(a) * r * .75f, y + (float) Math.sin(a) * r * .75f, p);
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(r * .25f);
        c.drawText("RAM " + Math.round(shown * 100) + "%", x, y + r * .65f, p);
        if (Math.abs(target - shown) > .003f) postInvalidateOnAnimation();
    }
}
