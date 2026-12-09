package it.antoniogiudice.ktm690dash;

import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import java.util.function.BooleanSupplier;

/** Retro 7 touch only; never draws a pressed/progress effect or asks for vibration permission. */
final class RetroTripGesture implements View.OnTouchListener {
    private final RetroTripHold hold = new RetroTripHold();
    private final BooleanSupplier enabled;
    private final Runnable reset;
    private final Runnable deadline = this::onDeadline;
    private View target;
    private int pointer = -1;
    private float downX, downY;
    private int touchSlop;

    RetroTripGesture(BooleanSupplier enabled, Runnable reset) {
        this.enabled = enabled;
        this.reset = reset;
    }

    @Override public boolean onTouch(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancel();
                if (usable(view)) {
                    target = view;
                    pointer = event.getPointerId(0);
                    downX = event.getX();
                    downY = event.getY();
                    touchSlop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
                    hold.start(event.getEventTime());
                    postNext(view);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (target == view && (!usable(view) || dragged(view, event))) cancel();
                return true;
            case MotionEvent.ACTION_UP:
                if (target == view && usable(view) && !dragged(view, event)) {
                    int pulse = hold.tick(event.getEventTime());
                    if (pulse == 3) finishReset(view);
                    else {
                        boolean click = hold.release(event.getEventTime());
                        cancel();
                        if (click) view.performClick();
                    }
                } else cancel();
                return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_OUTSIDE:
                cancel();
                return true;
            default:
                return true;
        }
    }

    void cancel() {
        View view = target;
        target = null;
        pointer = -1;
        hold.cancel();
        if (view != null) view.removeCallbacks(deadline);
    }

    private boolean usable(View view) {
        return enabled.getAsBoolean() && view.isEnabled() && view.isAttachedToWindow()
                && view.isShown() && view.hasWindowFocus();
    }

    private boolean dragged(View view, MotionEvent event) {
        int idx = event.findPointerIndex(pointer);
        if (idx < 0 || outside(view, event.getX(idx), event.getY(idx))) return true;
        for (int i = 0; i < event.getHistorySize(); i++) {
            if (outside(view, event.getHistoricalX(idx, i), event.getHistoricalY(idx, i))) return true;
        }
        return false;
    }

    private boolean outside(View view, float x, float y) {
        float dx = x - downX, dy = y - downY;
        return x < 0 || x >= view.getWidth() || y < 0 || y >= view.getHeight()
                || dx * dx + dy * dy > touchSlop * touchSlop;
    }

    private void postNext(View view) {
        long next = hold.nextTime();
        if (next >= 0) view.postDelayed(deadline, Math.max(0, next - SystemClock.uptimeMillis()));
    }

    private void onDeadline() {
        View view = target;
        if (view == null) return;
        if (!usable(view)) {
            cancel();
            return;
        }
        int pulse = hold.tick(SystemClock.uptimeMillis());
        if (pulse == 3) {
            finishReset(view);
        } else {
            if (pulse != 0) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            postNext(view);
        }
    }

    private void finishReset(View view) {
        cancel();
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        reset.run();
    }
}
