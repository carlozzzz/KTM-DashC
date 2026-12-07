package it.antoniogiudice.ktm690dash;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.ImageButton;

final class DashboardReturnButton {
    private static final int TYPE = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    private static final int ORANGE = 0xffff842b;
    private final Activity activity;
    private final Runnable returnToDashboard;
    private final SharedPreferences position;
    private Context context;
    private WindowManager windows;
    private View button;
    private WindowManager.LayoutParams layout;

    DashboardReturnButton(Activity activity, Runnable returnToDashboard) {
        this.activity = activity;
        this.returnToDashboard = returnToDashboard;
        position = activity.getSharedPreferences("dashboard_return_button", Context.MODE_PRIVATE);
    }

    void show() {
        if (button != null || !Settings.canDrawOverlays(activity)) return;
        if (context == null) {
            context = Build.VERSION.SDK_INT >= 30
                    ? activity.createWindowContext(TYPE, null) : activity.getApplicationContext();
            windows = context.getSystemService(WindowManager.class);
        }
        ImageButton control = new ImageButton(context);
        control.setContentDescription("Torna alla dashboard KTM");
        control.setImageResource(R.drawable.ic_dashboard_return);
        control.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        control.setPadding(0, 0, 0, 0);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0xff13171b);
        circle.setStroke(dp(2), ORANGE);
        control.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ff842b), circle, null));
        control.setOnClickListener(view -> returnToDashboard.run());

        layout = new WindowManager.LayoutParams(dp(48), dp(48), TYPE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.LEFT | Gravity.TOP;
        placeFromPreferences();
        layout.setTitle("KTM DashOS · Torna alla dashboard");
        control.setOnTouchListener(new DragListener());
        try {
            windows.addView(control, layout);
            button = control;
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException | SecurityException error) {
            Log.w("DashOSReturn", "Pulsante di ritorno non disponibile", error);
        }
    }

    void hide() {
        if (button == null) return;
        windows.removeViewImmediate(button);
        button = null;
    }

    void reposition() {
        if (button == null) return;
        placeFromPreferences();
        windows.updateViewLayout(button, layout);
    }

    private void placeFromPreferences() {
        Rect limits = limits();
        layout.x = position.contains("x") ? Math.round(position.getFloat("x", 0) * limits.right)
                : Math.min(dp(8), limits.right);
        layout.y = Math.round(position.getFloat("y", 0.5f) * limits.bottom);
    }

    private Rect limits() {
        int width;
        int height;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowMetrics metrics = windows.getCurrentWindowMetrics();
            Rect bounds = metrics.getBounds();
            Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            width = bounds.width() - insets.left - insets.right;
            height = bounds.height() - insets.top - insets.bottom;
        } else {
            android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
            windows.getDefaultDisplay().getMetrics(metrics);
            width = metrics.widthPixels;
            height = metrics.heightPixels;
        }
        return new Rect(0, 0, Math.max(0, width - layout.width), Math.max(0, height - layout.height));
    }

    private final class DragListener implements View.OnTouchListener {
        private final int slop = ViewConfiguration.get(context).getScaledTouchSlop();
        private float startX;
        private float startY;
        private int initialX;
        private int initialY;
        private boolean dragging;

        @Override public boolean onTouch(View view, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX = event.getRawX();
                    startY = event.getRawY();
                    initialX = layout.x;
                    initialY = layout.y;
                    dragging = false;
                    view.setPressed(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - startX;
                    float dy = event.getRawY() - startY;
                    if (!dragging && Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return true;
                    dragging = true;
                    view.setPressed(false);
                    Rect limits = limits();
                    layout.x = Math.min(limits.right, Math.max(0, initialX + Math.round(dx)));
                    layout.y = Math.min(limits.bottom, Math.max(0, initialY + Math.round(dy)));
                    windows.updateViewLayout(view, layout);
                    return true;
                case MotionEvent.ACTION_UP:
                    view.setPressed(false);
                    if (!dragging) view.performClick();
                    else {
                        Rect bounds = limits();
                        position.edit()
                                .putFloat("x", bounds.right > 0 ? (float) layout.x / bounds.right : 0f)
                                .putFloat("y", bounds.bottom > 0 ? (float) layout.y / bounds.bottom : 0f)
                                .apply();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    view.setPressed(false);
                    if (dragging) reposition();
                    return true;
                default:
                    return true;
            }
        }
    }

    private int dp(int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }
}
