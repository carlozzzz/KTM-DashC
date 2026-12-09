package it.antoniogiudice.ktm690dash;

import android.content.Context;
import android.graphics.Canvas;
import android.widget.ImageButton;

/** Shared dashboard control; themes do not override the action bar. */
final class ObdHoldButton extends ImageButton {
    final HoldEffect holdEffect = new HoldEffect(this, HoldVisualState.OBD_HOLD_MS);

    ObdHoldButton(Context context) { super(context); }

    @Override protected void onDraw(Canvas canvas) {
        float corner = getResources().getDisplayMetrics().density * 7;
        holdEffect.draw(canvas, 0, 0, getWidth(), getHeight(), corner, 0xffffa04a);
        super.onDraw(canvas);
    }
}
