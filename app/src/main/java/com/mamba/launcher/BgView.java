package com.mamba.launcher;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Random;

public class BgView extends View {
    int style, color, dim;
    Bitmap photo;
    private int made = -1;
    private Shader shader;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[][] dots = new float[90][3];

    BgView(Context c) {
        super(c);
        Random r = new Random();
        for (float[] d : dots) { d[0] = r.nextFloat(); d[1] = r.nextFloat(); d[2] = .2f + r.nextFloat(); }
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float t = (android.os.SystemClock.uptimeMillis() % 3600000) / 1000f;
        c.drawColor(0xFF07080D);
        p.setColor(color); p.setStrokeWidth(3); p.setStyle(Paint.Style.FILL);
        if (style == 0) for (float[] d : dots) {            // particles
            p.setAlpha((int) (60 + 100 * d[2] / 1.2f));
            c.drawCircle(d[0] * w, ((d[1] - t * d[2] * .04f) % 1 + 1) % 1 * h, d[2] * 6, p);
        } else if (style == 1) {                            // neon grid
            p.setAlpha(70);
            float top = h * .55f;
            for (int i = -10; i <= 10; i++) c.drawLine(w / 2f, top, w / 2f + i * w / 4f, h, p);
            for (int i = 0; i < 12; i++) {
                float f = (i + t % 1) / 12f;
                c.drawLine(0, top + f * f * (h - top), w, top + f * f * (h - top), p);
            }
        } else if (style == 2) {                            // waves
            p.setStyle(Paint.Style.STROKE); p.setAlpha(80);
            for (int k = 0; k < 4; k++) {
                Path path = new Path();
                for (int x = 0; x <= w + 20; x += 20) {
                    float y = h * (.3f + k * .17f) + (float) Math.sin(x / 140f + t * (1 + k * .3f)) * 50;
                    if (x == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                c.drawPath(path, p);
            }
        }
        else if (style == 4 || style == 5 || style == 6) {   // tiled textures, one tiny bitmap
            if (made != style) {
                made = style;
                Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                Canvas k = new Canvas(b); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); Random r = new Random(7);
                k.drawColor(0xFF15161A);
                if (style == 4) for (int x = 0; x < 64; x += 16) for (int y = 0; y < 64; y += 16) {
                    q.setColor((x + y) % 32 == 0 ? 0xFF2A2C33 : 0xFF0C0D10);
                    k.drawRoundRect(x + 1, y + 1, x + 15, y + 15, 5, 5, q);
                }
                if (style == 5) for (int y = 0; y < 64; y++) { q.setColor(Color.argb(r.nextInt(60), 255, 255, 255)); k.drawLine(0, y, 64, y, q); }
                if (style == 6) { q.setStyle(Paint.Style.STROKE); q.setColor(0xFF33363F); k.drawCircle(32, 32, 30, q); k.drawCircle(0, 0, 30, q); k.drawCircle(64, 64, 30, q); }
                shader = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            }
            p.setShader(shader); p.setAlpha(255); c.drawPaint(p); p.setShader(null);
        } else if (style == 7) for (float[] d : dots) {      // warp stars
            float z = (d[2] + t * .25f) % 1f, x = d[0] - .5f, y = d[1] - .5f;
            p.setAlpha((int) (z * 255));
            c.drawLine(w / 2f + x * w * z, h / 2f + y * h * z, w / 2f + x * w * z * 1.12f, h / 2f + y * h * z * 1.12f, p);
        } else if (style == 8) {                             // matrix rain
            p.setTextSize(34);
            for (int i = 0; i < 30; i++) for (int j = 0; j < 12; j++) {
                float y = ((dots[i][1] + t * dots[i][2] * .2f) % 1f) * (h + 400) - j * 36;
                p.setAlpha(200 - j * 16);
                c.drawText(j % 2 == 0 ? "1" : "0", i * w / 30f, y, p);
            }
        } else if (style == 9) {                             // gradient
            p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF12002E, color, 0xFF020208}, null, Shader.TileMode.CLAMP));
            c.drawPaint(p); p.setShader(null);
        } else if (style == 10 && photo != null) {
            float s = Math.max(w / (float) photo.getWidth(), h / (float) photo.getHeight());
            float pw = photo.getWidth() * s, ph = photo.getHeight() * s;
            p.setAlpha(255);
            c.drawBitmap(photo, null, new RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2), p);
        }
        c.drawColor(Color.argb(dim, 0, 0, 0));
        if (style < 3 || style == 7 || style == 8) postInvalidateOnAnimation();
    }
}
