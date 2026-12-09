package it.antoniogiudice.ktm690dash;

import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

final class HoldAction implements View.OnTouchListener {
    static final long PULSE_MS = 1000;
    private final HoldEffect effect;
    private final Runnable trigger;
    private boolean armed;
    private long started, nextPulse;

    private HoldAction(View view, Runnable action, HoldEffect effect) {
        this.effect = effect;
        trigger = () -> onDeadline(view, action);
    }

    static void attach(View view, Runnable action, HoldEffect effect) {
        view.setOnLongClickListener(button -> {
            effect.complete();
            action.run();
            return true;
        });
        view.setOnTouchListener(new HoldAction(view, action, effect));
    }

    private void onDeadline(View view, Runnable action) {
        if (!armed || !view.isShown() || !view.isEnabled() || !view.hasWindowFocus()) {
            cancel(view);
            return;
        }
        long now = SystemClock.uptimeMillis();
        long elapsed = now - started;
        if (elapsed >= effect.holdMillis()) {
            cancel(view);
            pulse(view); // Before opening the menu; only one pulse at the final second.
            effect.complete();
            action.run();
            return;
        }
        if (elapsed >= nextPulse) {
            pulse(view);
            nextPulse = (elapsed / PULSE_MS + 1) * PULSE_MS;
        }
        view.postDelayed(trigger, Math.max(0, started + Math.min(nextPulse, effect.holdMillis()) - now));
    }

    static void pulse(View view) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    @Override public boolean onTouch(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancel(view);
                armed = true;
                started = event.getEventTime();
                nextPulse = PULSE_MS;
                view.setPressed(true);
                effect.start();
                view.postDelayed(trigger, Math.min(nextPulse, effect.holdMillis()));
                break;
            case MotionEvent.ACTION_MOVE:
                if (event.getX() < 0 || event.getX() >= view.getWidth()
                        || event.getY() < 0 || event.getY() >= view.getHeight()) cancel(view);
                break;
            case MotionEvent.ACTION_UP:
                boolean click = armed && event.getEventTime() - started < PULSE_MS;
                cancel(view);
                if (click) view.performClick();
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_OUTSIDE:
                cancel(view);
                break;
        }
        return true;
    }

    private void cancel(View view) {
        armed = false;
        view.removeCallbacks(trigger);
        view.setPressed(false);
        effect.cancel();
    }
}
