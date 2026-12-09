package it.antoniogiudice.ktm690dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.widget.ImageButton;

final class ObdHoldButton extends ImageButton {
    final HoldEffect holdEffect = new HoldEffect(this, HoldVisualState.OBD_HOLD_MS);

    private final Paint retroPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private boolean retro7, connected;

    void setRetro7(boolean retro7) {
        this.retro7 = retro7;
        if (retro7) setBackground(null);
        invalidate();
    }

    void setConnected(boolean connected) {
        if (this.connected == connected) return;
        this.connected = connected;
        invalidate();
    }

    ObdHoldButton(Context context) { super(context); }

    @Override protected void onDraw(Canvas canvas) {
        if (retro7) {
            drawRetro(canvas);
            return;
        }
        float corner = getResources().getDisplayMetrics().density * 7;
        holdEffect.draw(canvas, 0, 0, getWidth(), getHeight(), corner, 0xffffa04a);
        super.onDraw(canvas);
    }

    private void drawRetro(Canvas c) {
        float w = getWidth(), h = getHeight();
        float left = w * .045f, right = w - left, top = h * .12f, bottom = h - top;
        float radius = (bottom - top) / 2;
        retroPaint.setColor(isPressed() || isFocused() ? 0xff29343e : 0xff151b21);
        retroPaint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(left, top, right, bottom, radius, radius, retroPaint);
        holdEffect.draw(c, left, top, right, bottom, radius, 0xffffa04a);
        retroPaint.setColor(0xff485665);
        retroPaint.setStrokeWidth(Math.max(1f, w * .025f));
        retroPaint.setStyle(Paint.Style.STROKE);
        c.drawRoundRect(left, top, right, bottom, radius, radius, retroPaint);
        retroPaint.setStyle(Paint.Style.FILL);
        retroPaint.setColor(0xfff2f6f8);
        retroPaint.setTypeface(Typeface.DEFAULT_BOLD);
        retroPaint.setTextSize(w * .29f);
        retroPaint.setTextAlign(Paint.Align.CENTER);
        float center = h / 2;
        c.drawText("OBD", w * .41f,
                center - (retroPaint.ascent() + retroPaint.descent()) / 2, retroPaint);
        retroPaint.setColor(connected ? 0xff62dc91 : 0xff7c8994);
        c.drawCircle(w * .77f, center, w * .055f, retroPaint);
    }
}
