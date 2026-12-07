package it.antoniogiudice.ktm690dash;

import android.view.MotionEvent;
import android.view.View;

final class HoldAction implements View.OnTouchListener {
    private final HoldEffect effect;
    private boolean armed;
    private final Runnable trigger;

    private HoldAction(View view, HoldEffect effect) {
        this.effect = effect;
        trigger = () -> {
            boolean activate = armed && view.isShown() && view.hasWindowFocus();
            cancel(view);
            if (activate) view.performLongClick();
        };
    }

    static void attach(View view, Runnable action, HoldEffect effect) {
        view.setOnLongClickListener(button -> {
            effect.complete();
            action.run();
            return true;
        });
        view.setOnTouchListener(new HoldAction(view, effect));
    }

    @Override public boolean onTouch(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancel(view);
                armed = true;
                view.setPressed(true);
                effect.start();
                view.postDelayed(trigger, HoldVisualState.HOLD_MS);
                break;
            case MotionEvent.ACTION_MOVE:
                if (event.getX() < 0 || event.getX() >= view.getWidth()
                        || event.getY() < 0 || event.getY() >= view.getHeight()) cancel(view);
                break;
            case MotionEvent.ACTION_UP:
                boolean click = armed;
                cancel(view);
                if (click) view.performClick();
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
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
