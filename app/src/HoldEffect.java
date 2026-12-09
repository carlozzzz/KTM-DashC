package it.antoniogiudice.ktm690dash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

final class HoldEffect {
    private static final int PARTICLES = 22;
    private static final float[] X = new float[PARTICLES], Y = new float[PARTICLES];
    static {
        for (int i = 0; i < PARTICLES; i++) {
            double angle = i * 2.39996323;
            double radius = .68 + (i * 7 % 11) / 30.0;
            X[i] = (float) (Math.cos(angle) * radius);
            Y[i] = (float) (Math.sin(angle) * radius);
        }
    }

    private final View invalidator;
    private final HoldVisualState state;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF bounds = new RectF();

    HoldEffect(View invalidator) { this(invalidator, HoldVisualState.TRIP_HOLD_MS); }

    HoldEffect(View invalidator, long holdMillis) {
        this.invalidator = invalidator;
        this.state = new HoldVisualState(holdMillis);
    }

    long holdMillis() { return state.holdMillis(); }
    void start() { state.start(SystemClock.uptimeMillis()); invalidator.invalidate(); }
    void cancel() { state.cancel(); invalidator.invalidate(); }
    void complete() { state.complete(SystemClock.uptimeMillis()); invalidator.invalidate(); }

    void draw(Canvas canvas, float left, float top, float right, float bottom, float corners, int orange) {
        long now = SystemClock.uptimeMillis();
        float fill = state.fill(now);
        long burst = state.burstElapsed(now);
        if (state.moving(now)) invalidator.postInvalidateOnAnimation();
        if (fill <= 0 && burst < 0 || right <= left || bottom <= top) return;
        bounds.set(left, top, right, bottom);
        float cx = bounds.centerX(), cy = bounds.centerY();
        canvas.save();
        clip.rewind();
        clip.addRoundRect(bounds, corners, corners, Path.Direction.CW);
        canvas.clipPath(clip);
        paint.setColor(orange);
        if (burst < 0) {
            canvas.drawCircle(cx, cy, (float) Math.hypot(bounds.width() / 2, bounds.height() / 2) * fill, paint);
        } else {
            paint.setAlpha(Math.round(255 * Math.max(0f, 1f - burst / 330f)));
            canvas.drawRect(bounds, paint);
            float maxX = bounds.width() * .46f, maxY = bounds.height() * .44f;
            for (int i = 0; i < PARTICLES; i++) {
                float t = (burst - (i % 5) * 11) / 460f;
                if (t <= 0 || t >= 1) continue;
                float fading = t < .2f ? t / .2f : Math.min(1f, (1 - t) / .37f);
                float easing = 1 - (1 - t) * (1 - t) * (1 - t);
                float size = (3 + i % 5) * bounds.height() / 70f * (.95f - .7f * t);
                paint.setColor(0xffffbd85);
                paint.setAlpha(Math.round(245 * fading));
                canvas.drawCircle(cx + X[i] * maxX * easing, cy + Y[i] * maxY * easing, size / 2, paint);
            }
        }
        canvas.restore();
    }
}