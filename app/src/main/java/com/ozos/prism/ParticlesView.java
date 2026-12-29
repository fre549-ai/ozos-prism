package com.ozos.prism;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.Random;

/** Partículas verdes caindo devagar atrás da interface. */
final class ParticlesView extends View {
    private static final int COUNT = 60;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[COUNT], y = new float[COUNT],
            radius = new float[COUNT], speed = new float[COUNT];
    private long last;

    ParticlesView(Context context) {
        super(context);
        Random random = new Random();
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < COUNT; i++) {
            x[i] = random.nextFloat();
            y[i] = random.nextFloat();
            radius[i] = (1.2f + random.nextFloat() * 2.3f) * density;
            speed[i] = 0.02f + random.nextFloat() * 0.05f;  // telas por segundo
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Report.drawn = true;
        long now = System.nanoTime();
        float seconds = last == 0 ? 0 : Math.min((now - last) / 1e9f, 0.05f);
        last = now;
        for (int i = 0; i < COUNT; i++) {
            y[i] = (y[i] + speed[i] * seconds) % 1f;
            float px = x[i] * getWidth(), py = y[i] * getHeight();
            paint.setColor(0x3339FF88);
            canvas.drawCircle(px, py, radius[i] * 2.5f, paint);
            paint.setColor(0xCC39FF88);
            canvas.drawCircle(px, py, radius[i], paint);
        }
        postInvalidateOnAnimation();
    }
}
