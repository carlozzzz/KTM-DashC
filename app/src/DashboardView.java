package it.antoniogiudice.ktm690dash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

import java.util.function.Consumer;
import android.widget.Button;
import android.widget.FrameLayout;

final class DashboardView extends FrameLayout {
    private static final int BACKGROUND = 0xff13171b;
    private static final int SURFACE = 0xff1b2025;
    private static final int TRACK = 0xff343e47;
    private static final int MUTED = 0xffaab8c4;
    private static final int WHITE = 0xfff2f6f8;
    private static final int AMBER = 0xffffb45f;
    private static final int ORANGE = 0xffff6600;
    private static final int GREEN = 0xffa4eb98;
    private static final int RED = 0xffff685d;
    private static final int BLUE = 0xff7cd9f1;
    private static final int YELLOW = 0xffffd047;
    private static final int OFF = 0xff69747e;
    private final Typeface unitFont;
    private final Typeface numberFont;
    private final Typeface orbitron;
    private final Typeface labelFont;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final boolean landscape;
    private final float width;
    private float height;
    private final float dialY;
    private final float tachometerPixels;
    private final Button tripButton;
    private final Runnable resetTrip;
    private View.OnTouchListener retroTripListener;
    private Consumer<Boolean> onRetroChanged;
    private String retroTripFlash;
    private long retroTripFlashUntil;
    private Retro7Dial retroDial;
    private final HoldEffect tripHold = new HoldEffect(this);
    private final android.graphics.Rect gearInk = new android.graphics.Rect();
    private final android.graphics.Rect speedInk = new android.graphics.Rect();
    private final GearMotion gearMotion = new GearMotion();
    private final Drawable coolantIcon, batteryIcon, airIcon, engineIcon, fuelIcon, standIcon;
    private Double rpm;
    private final RpmBarMotion rpmBar = new RpmBarMotion();
    private Double throttle;
    private String speed = "-";
    private String gear = "-";
    private Double coolant;
    private String voltage = "-";
    private Double intake;
    private Boolean mil, stand, reserve;
    private int warningLamps = WarningLamps.DEFAULTS;
    private String trip = "0,0";
    private int tripNumber = 1;
    private String clock = "";
    private boolean adapterVoltage, exactTripZero;
    private ThemeProfile theme;
    private ThemeTachometer themedTacho;
    private LinearGradient themedHeaderFill, themedGearFill;
    private float themedSpeedSize;

    DashboardView(Context context, boolean landscape, Runnable switchTrip, Runnable resetTrip) {
        super(context);
        this.landscape = landscape;
        this.resetTrip = resetTrip;
        numberFont = getResources().getFont(R.font.oxanium_extrabold);
        orbitron = Typeface.create(getResources().getFont(R.font.orbitron), 600, false);
        labelFont = getResources().getFont(R.font.chakra_petch_semibold);
        unitFont = getResources().getFont(R.font.chakra_petch_medium);
        width = landscape ? 880 : 440;
        height = landscape ? 360 : 485;
        dialY = landscape ? 81 : 189;
        tachometerPixels = 5 * getResources().getDisplayMetrics().ydpi / 25.4f;
        coolantIcon = context.getDrawable(R.drawable.ic_dash_coolant).mutate();
        batteryIcon = context.getDrawable(R.drawable.ic_dash_battery).mutate();
        airIcon = context.getDrawable(R.drawable.ic_dash_air).mutate();
        engineIcon = context.getDrawable(R.drawable.ic_dash_engine).mutate();
        fuelIcon = context.getDrawable(R.drawable.ic_dash_fuel).mutate();
        standIcon = context.getDrawable(R.drawable.ic_dash_stand).mutate();
        setWillNotDraw(false);
        tripButton = new Button(context);
        tripButton.setBackground(null);
        tripButton.setPadding(0, 0, 0, 0);
        tripButton.setOnClickListener(view -> switchTrip.run());
        HoldAction.attach(tripButton, resetTrip, tripHold);
        addView(tripButton, new LayoutParams(0, 0));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    boolean supportsReliefTheme() { return landscape; }

    private boolean compact;
    private int compactFields = CompactDash.DEFAULTS;

    boolean retroTripActive() { return retroDial != null; }
    private boolean verticalLayout() { return !landscape && theme != null && theme.vertical; }
    private boolean showField(int field) { return !compact || CompactDash.visible(compactFields, field); }
    private int shownLamps() { return showField(CompactDash.LAMPS) ? warningLamps : 0; }

    void setCompact(boolean enabled, int fields) {
        enabled &= (landscape || verticalLayout());
        fields &= CompactDash.ALL;
        if (compact == enabled && compactFields == fields) return;
        boolean wasRetro = retroTripActive(), wasAdaptive = adaptive();
        compact = enabled;
        compactFields = fields;
        tripButton.setVisibility(!compact || CompactDash.visible(fields, CompactDash.TRIP) ? VISIBLE : GONE);
        if (wasRetro != retroTripActive() || wasAdaptive != adaptive()) {
            clearRetroTripReset();
            bindTripTouch();
            if (onRetroChanged != null) onRetroChanged.accept(retroTripActive());
        }
        requestLayout();
        invalidate();
    }

    View tripTouchTarget() { return tripButton; }

    void setRetroTripListener(View.OnTouchListener listener) {
        this.retroTripListener = listener;
        bindTripTouch();
    }

    private void bindTripTouch() {
        if (retroTripActive() && !adaptive() && retroTripListener != null) {
            tripButton.setOnTouchListener(retroTripListener);
            tripButton.setOnLongClickListener(button -> {
                flashRetroTripReset();
                resetTrip.run();
                return true;
            });
        } else {
            HoldAction.attach(tripButton, resetTrip, tripHold);
        }
    }

    void flashRetroTripReset() {
        if (!retroTripActive()) return;
        String visibleTrip = exactTripZero ? "0" : trip;
        StringBuilder allLit = new StringBuilder(visibleTrip.length());
        for (int i = 0; i < visibleTrip.length(); i++) {
            char ch = visibleTrip.charAt(i);
            if (Character.isDigit(ch)) allLit.append('8');
            else if (ch == '.' || ch == ',') allLit.append(ch);
        }
        retroTripFlash = allLit.length() == 0 ? "8" : allLit.toString();
        retroTripFlashUntil = SystemClock.uptimeMillis() + 650;
        invalidate();
    }

    void clearRetroTripReset() {
        retroTripFlash = null;
        retroTripFlashUntil = 0;
        invalidate();
    }

    void setOnRetroChanged(Consumer<Boolean> listener) {
        onRetroChanged = listener;
        if (listener != null) listener.accept(retroTripActive());
    }

    private Consumer<ThemeProfile> onPaletteChanged;

    void setOnPaletteChanged(Consumer<ThemeProfile> listener) {
        onPaletteChanged = listener;
        if (listener != null) listener.accept(theme);
    }

    private android.animation.ValueAnimator paletteAnimator;
    private ThemeProfile paletteDestination;

    private int rpmTipFallback = android.graphics.Color.WHITE;
    private boolean proportionalPreview;
    void setProportionalPreview() { proportionalPreview = true; requestLayout(); invalidate(); }
    private int rpmTipColor() { return theme != null && theme.rpmTipColor != 0 ? theme.rpmTipColor : rpmTipFallback; }

    void transitionTheme(ThemeProfile target, boolean night, boolean animate) {
        rpmTipFallback = night ? android.graphics.Color.WHITE : android.graphics.Color.BLACK;
        invalidate();
        ThemeProfile previous = theme;
        finishPaletteTransition(false);
        if (!animate || !android.animation.ValueAnimator.areAnimatorsEnabled()
                || previous == null || !previous.sameLayout(target) || !previous.name.equals(target.name)
                || java.util.Arrays.equals(previous.palette(), target.palette())) {
            setThemeProfile(target);
            return;
        }
        int[] from = previous.palette(), to = target.palette(), colors = new int[to.length];
        android.animation.ValueAnimator fade = android.animation.ValueAnimator.ofFloat(0f, 1f);
        paletteAnimator = fade;
        paletteDestination = target;
        fade.setDuration(PaletteFade.DURATION_MS);
        fade.addUpdateListener(value -> {
            if (paletteAnimator != fade) return;
            PaletteFade.mix(from, to, target.classic, (float) value.getAnimatedValue(), colors);
            setThemeProfile(target.preview(colors));
        });
        fade.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animator) {
                if (paletteAnimator == fade) finishPaletteTransition(true);
            }
        });
        fade.start();
    }

    void finishPaletteTransition(boolean applyTarget) {
        android.animation.ValueAnimator fade = paletteAnimator;
        ThemeProfile target = paletteDestination;
        paletteAnimator = null;
        paletteDestination = null;
        if (fade == null) return;
        if (fade.isRunning()) fade.cancel();
        if (applyTarget) setThemeProfile(target);
    }

    void setThemeProfile(ThemeProfile profile) {
        if (theme == profile) return;
        boolean wasRetro = retroTripActive();
        boolean sameLayout = theme != null && theme.sameLayout(profile);
        theme = profile;
        float desiredHeight = verticalLayout() ? 695 : landscape ? 360 : 485;
        if (height != desiredHeight) { height = desiredHeight; requestLayout(); }
        if (onPaletteChanged != null) onPaletteChanged.accept(profile);
        if (sameLayout) {
            if (themedTacho != null) themedTacho.applyPalette(profile);
            if (retroDial != null) retroDial.applyPalette(profile);
        } else {
            themedTacho = profile != null && landscape && !profile.retro && !profile.classic && !profile.vertical
                    ? new ThemeTachometer(profile) : null;
            retroDial = profile != null && landscape && profile.retro
                    ? new Retro7Dial(profile, getResources().getFont(R.font.dseg7_classic_bold_italic),
                            labelFont, numberFont, batteryIcon, coolantIcon, fuelIcon, engineIcon, standIcon)
                    : null;
        }
        if (wasRetro != retroTripActive()) {
            clearRetroTripReset();
            bindTripTouch();
            requestLayout();
            if (onRetroChanged != null) onRetroChanged.accept(retroTripActive());
        }
        if (themedTacho != null) {
            themedHeaderFill = new LinearGradient(13, 14, 13, 68,
                    profile.panelTop, profile.panelBottom, Shader.TileMode.CLAMP);
            themedGearFill = new LinearGradient(13, 156, 13, 295,
                    profile.panelTop, profile.panelBottom, Shader.TileMode.CLAMP);
            paint.setTypeface(numberFont);
            paint.setTextSize(profile.speedSize);
            float widest = 0;
            for (int digit = 0; digit < 10; digit++)
                widest = Math.max(widest, paint.measureText(Integer.toString(digit)));
            // Fixed center, size, and unit anchor regardless of how many digits are shown.
            float halfSlot = Math.min(140, profile.speedX - profile.rpmX - 68);
            themedSpeedSize = font(DashType.SPEED, Math.min(profile.speedSize, profile.speedSize * (2 * halfSlot) / (3 * widest)));
        }
        invalidate();
    }

    void update(Double rpm, Double throttle, String speed, String gear, Double coolant,
                String voltage, boolean adapterVoltage, Double intake,
                Boolean mil, Boolean stand, Boolean reserve, int warningLamps, String trip,
                boolean exactTripZero, String clock,
                int tripNumber) {
        this.rpm = rpm;
        rpmBar.update(rpm, SystemClock.uptimeMillis());
        this.throttle = throttle;
        this.speed = speed;
        this.gear = gear;
        gearMotion.update(gear, SystemClock.uptimeMillis());
        this.coolant = coolant;
        this.voltage = voltage;
        this.adapterVoltage = adapterVoltage;
        this.intake = intake;
        this.mil = mil;
        this.stand = stand;
        this.reserve = reserve;
        this.warningLamps = warningLamps;
        this.trip = trip;
        this.exactTripZero = exactTripZero;
        this.tripNumber = tripNumber;
        this.clock = clock;
        String description = "Velocit\u00e0 " + speed + " km/h. Marcia " + gear + ". "
                + (showField(CompactDash.RPM) ? "Giri motore " + rpmText() + ". " : "")
                + (showField(CompactDash.THROTTLE) ? "Farfalla " + throttleText() + ". " : "")
                + (showField(CompactDash.COOLANT) ? "Liquido " + degrees(coolant) + " \u00b0C. " : "")
                + (showField(CompactDash.BATTERY) ? voltageLabel() + " " + voltage + " volt. " : "")
                + (!retroTripActive() && showField(CompactDash.AIR) ? "Aria aspirata " + degrees(intake) + " \u00b0C. " : "")
                + (WarningLamps.enabled(shownLamps(), WarningLamps.ENGINE)
                        ? state("Spia motore", mil, "accesa", "spenta") + ". " : "")
                + (WarningLamps.enabled(shownLamps(), WarningLamps.SIDESTAND)
                        ? state("Cavalletto", stand, "gi\u00f9", "su") + ". " : "")
                + (WarningLamps.enabled(shownLamps(), WarningLamps.FUEL)
                        ? state("Riserva benzina", reserve, "attiva", "inattiva") + ". " : "")
                + (showField(CompactDash.CLOCK) ? "Ore " + clock + "." : "");
        if (!description.equals(getContentDescription())) setContentDescription(description);
        String tripDescription = "Trip " + tripNumber + ", " + (retroTripActive() && exactTripZero ? "0" : trip) + " km";
        if (!tripDescription.contentEquals(tripButton.getContentDescription() == null
                ? "" : tripButton.getContentDescription())) {
            tripButton.setContentDescription(tripDescription);
        }
        invalidate();
    }

    private boolean adaptive() { return landscape && CompactDash.adaptive(compact, compactFields); }
    private int auxiliary() { return CompactDash.auxiliary(compactFields, retroTripActive()); }
    private float auxiliarySlot() { return (width - 36) / Math.max(1, Integer.bitCount(auxiliary())); }
    private float auxiliaryLeft(int field) { return 18 + auxiliarySlot() * CompactDash.index(auxiliary(), field); }

    private float tripLeft() { return verticalLayout() ? 280 : adaptive() ? auxiliaryLeft(CompactDash.TRIP) : retroTripActive() ? Retro7Dial.TRIP_LEFT : landscape ? 709 : 276; }
    private float tripTop() { return verticalLayout() ? verticalExtent() - 85 : adaptive() ? 279 : retroTripActive() ? Retro7Dial.TRIP_TOP : landscape ? 13 : 128; }
    private float tripRight() { return verticalLayout() ? 424 : adaptive() ? tripLeft() + auxiliarySlot() - 6 : retroTripActive() ? Retro7Dial.TRIP_RIGHT : width - 22; }
    private float tripBottom() { return verticalLayout() ? verticalExtent() - 10 : adaptive() ? 341 : retroTripActive() ? Retro7Dial.TRIP_BOTTOM : tripTop() + 57; }

    // The full-screen page can have a cutout inset on only one side. Center Retro
    // on the physical display axis without drawing over either unsafe edge.
    private float retroCenterOffsetX() {
        if (!retroTripActive() || !(getParent() instanceof View)) return 0f;
        View page = (View) getParent();
        return (page.getPaddingRight() - page.getPaddingLeft()) / 2f;
    }

    private float safeContentWidth(float offsetX) {
        return Math.max(0, getWidth() - 2 * Math.abs(offsetX));
    }

    private float verticalExtent() {
        if (proportionalPreview || getWidth() <= 0 || getHeight() <= 0) return height;
        float scale = Math.min(getWidth() / width, getHeight() / height);
        return Math.max(height, getHeight() / scale);
    }

    private float contentTop(float scaleY) {
        return verticalLayout() && !proportionalPreview ? 0f : (getHeight() - height * scaleY) / 2f;
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        float offsetX = retroCenterOffsetX();
        float sx = safeContentWidth(offsetX) / width;
        float sy = getHeight() / height;
        if (proportionalPreview || !landscape || retroTripActive()) sx = sy = Math.min(sx, sy);
        float x = (getWidth() - width * sx) / 2 + offsetX;
        float y = contentTop(sy);
        int l = Math.round(x + tripLeft() * sx);
        int t = Math.round(y + tripTop() * sy);
        int r = Math.round(x + tripRight() * sx);
        int b = Math.round(y + tripBottom() * sy);
        tripButton.measure(MeasureSpec.makeMeasureSpec(r - l, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(b - t, MeasureSpec.EXACTLY));
        tripButton.layout(l, t, r, b);
    }

    private Runnable frameDrawnListener;

    void setFrameDrawnListener(Runnable listener) { frameDrawnListener = listener; }

    @Override protected void onDraw(Canvas canvas) {
        float offsetX = retroCenterOffsetX();
        float scaleX = safeContentWidth(offsetX) / width;
        float scaleY = getHeight() / height;
        if (scaleX <= 0 || scaleY <= 0) return;
        if (proportionalPreview || !landscape || retroTripActive()) scaleX = scaleY = Math.min(scaleX, scaleY);
        canvas.save();
        canvas.translate((getWidth() - width * scaleX) / 2 + offsetX, contentTop(scaleY));
        canvas.scale(scaleX, scaleY);
        float tipLength = proportionalPreview ? 11f : 9f * getResources().getDisplayMetrics().density / scaleX;
        if (verticalLayout()) {
            drawVertical(canvas, tipLength);
        } else if (adaptive()) {
            drawAdaptive(canvas, tipLength);
        } else if (retroTripActive()) {
            long now = SystemClock.uptimeMillis();
            boolean flash = retroTripFlash != null && now < retroTripFlashUntil;
            retroDial.draw(canvas, rpmBar.valueAt(now), rpmTipColor(), tipLength, throttle, speed, gear, gearMotion,
                    coolant, voltage, adapterVoltage, clock, trip, tripNumber, flash ? retroTripFlash : null,
                    now, shownLamps(), mil, stand, reserve, exactTripZero,
                    compact ? compactFields : CompactDash.ALL);
            if (flash || rpmBar.moving(now) || gearMotion.moving(now)) postInvalidateOnAnimation();
        } else if (themedTacho == null) {
            box(canvas, 0, 0, width, height, 20, classicColor(BACKGROUND, p -> p.background));
            header(canvas);
            dial(canvas, scaleY, tipLength);
        } else {
            box(canvas, 0, 0, width, height, 20, theme.background);
            reliefHeader(canvas);
            reliefDial(canvas, tipLength);
        }
        canvas.restore();
        if (frameDrawnListener != null && isShown()) frameDrawnListener.run();
    }

    private int reliefLabel(int surface) {
        return PaletteFade.legible(ThemeProfile.lightSurface(surface) ? ThemeProfile.LIGHT_LABEL : MUTED, surface);
    }

    private float font(DashType field, float size) { return theme == null ? size : theme.font(field, size); }

    private void reliefHeader(Canvas c) {
        if (showField(CompactDash.THROTTLE)) reliefPanel(c, 14, 13, 141, 70, themedHeaderFill, false);
        if (showField(CompactDash.COOLANT)) reliefPanel(c, 150, 13, 277, 70, themedHeaderFill, false);
        if (showField(CompactDash.BATTERY)) reliefPanel(c, 286, 13, 413, 70, themedHeaderFill, false);
        if (showField(CompactDash.AIR)) reliefPanel(c, 422, 13, 549, 70, themedHeaderFill, false);
        if (showField(CompactDash.CLOCK)) reliefPanel(c, 558, 13, 700, 70, themedHeaderFill, false);
        if (showField(CompactDash.TRIP)) reliefPanel(c, tripLeft(), tripTop(), tripRight(), tripTop() + 57, themedHeaderFill, false);
        if (showField(CompactDash.THROTTLE)) {
            reliefTile(c, 24, "FARFALLA", throttleText(), "", DashType.THROTTLE);
        }
        if (showField(CompactDash.COOLANT)) {
            reliefTile(c, 160, "LIQUIDO", degrees(coolant), "\u00b0C", DashType.TEMP);
        }
        if (showField(CompactDash.BATTERY)) {
            reliefTile(c, 296, adapterVoltage ? "TENS. ADATTATORE" : "BATTERIA", voltage, "V", DashType.BATTERY);
        }
        if (showField(CompactDash.AIR)) {
            reliefTile(c, 432, "ARIA", degrees(intake), "\u00b0C", DashType.TEMP);
        }
        if (showField(CompactDash.CLOCK)) {
            reliefTile(c, 568, "ORA", clock, "", DashType.CLOCK);
        }
        if (showField(CompactDash.TRIP)) {
            float edge = tripRight() - 10;
            tripHold.draw(c, tripLeft(), tripTop(), tripRight(), tripTop() + 57, 10, theme.accent);
            text(c, "TRIP " + tripNumber, edge, 33, 13, reliefLabel(theme.panelTop), labelFont, Paint.Align.RIGHT);
            float unit = text(c, "km", edge, 59, 14, reliefLabel(theme.panelBottom), unitFont, Paint.Align.RIGHT);
            text(c, trip, edge - unit - 5, 59, font(DashType.TRIP, 25), theme.readoutColor, numberFont, Paint.Align.RIGHT);
        }
    }

    private void reliefTile(Canvas c, float x, String title, String value, String unit, DashType field) {
        text(c, title, x, 33, 13, reliefLabel(theme.panelTop), labelFont, Paint.Align.LEFT);
        paint.setTypeface(numberFont);
        float base = 25;
        paint.setTextSize(base);
        float size = font(field, Math.min(base, 96 * base / Math.max(1, paint.measureText(value))));
        float w = text(c, value, x, 59, size, theme.readoutColor, numberFont, Paint.Align.LEFT);
        text(c, unit, x + w + 4, 59, 13, theme.readoutColor, unitFont, Paint.Align.LEFT);
    }

    private void reliefPanel(Canvas c, float x, float y, float right, float bottom,
                             LinearGradient fill, boolean featured) {
        box(c, x, y + 3, right, bottom + 5, 11, 0xff0a0c0e);
        box(c, x, y, right, bottom, 11, featured ? 0xff75553e : 0xff4b545d);
        paint.setColor(WHITE);
        paint.setShader(fill);
        c.drawRoundRect(x + 1, y + 1, right - 1, bottom - 1, 10, 10, paint);
        paint.setShader(null);
    }

    private void reliefDial(Canvas c, float tipLength) {
        long now = SystemClock.uptimeMillis();
        if (showField(CompactDash.RPM)) {
            themedTacho.draw(c, TachoScale.fill(rpmBar.valueAt(now)), numberFont, rpmTipColor(), tipLength);
            if (rpmBar.moving(now)) postInvalidateOnAnimation();
            text(c, "GIRI / MIN", theme.rpmX, 209, 15, reliefLabel(theme.background), labelFont, Paint.Align.CENTER);
            text(c, rpmText(), theme.rpmX, 245, font(DashType.RPM, 35), theme.readoutColor, numberFont, Paint.Align.CENTER);
        }
        text(c, speed, theme.speedX, 284, themedSpeedSize, theme.speedColor, numberFont, Paint.Align.CENTER);
        text(c, "km/h", theme.speedX + 152, 272, 25, theme.accent, unitFont, Paint.Align.LEFT);

        float gearLeft = theme.gearX - 57, gearRight = theme.gearX + 57;
        reliefPanel(c, gearLeft, 155, gearRight, 293, themedGearFill, true);
        drawGear(c, gearLeft, 155, gearRight, 293, theme.gearX, 259, font(DashType.GEAR, theme.gearSize), now);
        float lampX = theme.hook ? 154 : 24;
        if (WarningLamps.enabled(shownLamps(), WarningLamps.FUEL))
            reliefLamp(c, fuelIcon, reserve, lampX);
        if (WarningLamps.enabled(shownLamps(), WarningLamps.ENGINE))
            reliefLamp(c, engineIcon, mil, lampX + 36);
        if (WarningLamps.enabled(shownLamps(), WarningLamps.SIDESTAND))
            reliefLamp(c, standIcon, stand, lampX + 72);
    }

    private void reliefLamp(Canvas c, Drawable icon, Boolean state, float x) {
        box(c, x, 320, x + 31, 347, 6, theme.panelBottom);
        drawIcon(c, icon, Boolean.TRUE.equals(state) ? YELLOW : OFF, x + 4, 324, 23, 18);
    }


    private int classicColor(int fallback, java.util.function.ToIntFunction<ThemeProfile> color) {
        return theme != null && theme.classic ? color.applyAsInt(theme) : fallback;
    }

    private boolean classicLight() {
        return theme != null && theme.classic && ThemeProfile.lightSurface(theme.background);
    }

    private int classicTone(int color) {
        if (paletteAnimator != null && theme != null && theme.classic && (color == WHITE || color == MUTED)) {
            return PaletteFade.legible(classicLight() ? ThemeProfile.LIGHT_LABEL : color, theme.background);
        }
        if (!classicLight()) return color;
        if (color == WHITE) return ThemeProfile.LIGHT_INK;
        if (color == MUTED || color == OFF) return ThemeProfile.LIGHT_LABEL;
        if (color == RED) return 0xffaa2420;
        if (color == GREEN) return 0xff216739;
        if (color == BLUE) return 0xff166381;
        if (color == YELLOW) return 0xff785500;
        if (color == ORANGE) return 0xffa53a00;
        return color;
    }

    private void header(Canvas canvas) {
        if (showField(CompactDash.THROTTLE)) {
            float throttleRight = landscape ? 192 : width - 14;
            box(canvas, 14, 13, throttleRight, 70, 10, classicColor(SURFACE, p -> p.panelTop));
            text(canvas, "FARFALLA", 22, 33, 13, classicTone(MUTED), labelFont, Paint.Align.LEFT);
            text(canvas, throttleText(), throttleRight - 10, 34, font(DashType.THROTTLE, 18), classicColor(AMBER, p -> p.accent), numberFont, Paint.Align.RIGHT);
            bar(canvas, 22, 44, throttleRight - 34, 13, 14, throttle == null ? 0 : throttle / 100, false, 0);
        }
        float first = landscape ? 215 : 22;
        float step = landscape ? 148 : 137;
        float readoutY = landscape ? 20 : 80;
        if (showField(CompactDash.COOLANT)) readout(canvas, coolantIcon, temperatureColour(coolant, false), degrees(coolant), "°C", first, readoutY, DashType.TEMP);
        float voltageX = first + step;
        if (showField(CompactDash.BATTERY)) readout(canvas, batteryIcon, voltage.equals("-") || voltage.equals("-") ? OFF : GREEN, voltage, "V", voltageX, readoutY, DashType.BATTERY);
        if (showField(CompactDash.BATTERY) && adapterVoltage) text(canvas, "ADATT.", voltageX + 40, readoutY + 43, 10, classicTone(MUTED), labelFont, Paint.Align.LEFT);
        if (showField(CompactDash.AIR)) readout(canvas, airIcon, temperatureColour(intake, true), degrees(intake), "°C",
                first + 2 * step, readoutY, DashType.TEMP);

        float top = tripTop();
        if (!landscape) line(canvas, 20, 124, width - 20, classicLight() ? theme.track : TRACK);
        if (showField(CompactDash.TRIP)) {
            box(canvas, tripLeft(), top, tripRight(), top + 57, 10,
                    tripButton.isPressed() || tripButton.isFocused()
                            ? classicColor(TRACK, p -> p.track) : classicColor(SURFACE, p -> p.panelBottom));
            tripHold.draw(canvas, tripLeft(), top, tripRight(), top + 57, 10, 0xfff66b17);
            float tripEdge = tripRight() - 10;
            text(canvas, "TRIP " + tripNumber, tripEdge, top + 18, 13, classicTone(WHITE), labelFont, Paint.Align.RIGHT);
            float unitWidth = text(canvas, "km", tripEdge, top + 45, 14, classicTone(WHITE), unitFont, Paint.Align.RIGHT);
            text(canvas, trip, tripEdge - unitWidth - 5, top + 45, font(DashType.TRIP, 25), classicTone(WHITE), numberFont, Paint.Align.RIGHT);
        }
        if (showField(CompactDash.CLOCK)) {
            paint.setTypeface(numberFont);
            float clockBase = landscape ? 23 : 21;
            paint.setTextSize(clockBase);
            float clockLimit = landscape ? 76 : 90;
            float clockSize = font(DashType.CLOCK, clockBase * Math.min(1f, clockLimit / Math.max(1f, paint.measureText(clock))));
            float clockBaseline = landscape ? readoutY + 25 : top + 35;
            text(canvas, clock, tripLeft() - 13, clockBaseline, clockSize, classicColor(WHITE, p -> p.readoutColor), numberFont, Paint.Align.RIGHT);
        }
        line(canvas, 20, dialY - 5, width - 20, classicLight() ? theme.track : TRACK);
    }

    private void tile(Canvas canvas, String label, String value, String unit, float x, float y) {
        text(canvas, label, x, y, 13, classicTone(MUTED), labelFont, Paint.Align.LEFT);
        float valueWidth = text(canvas, value, x, y + 27, 25, classicTone(WHITE), numberFont, Paint.Align.LEFT);
        text(canvas, unit, x + valueWidth + 5, y + 27, 14, classicTone(MUTED), unitFont, Paint.Align.LEFT);
    }

    private void dial(Canvas canvas, float scaleY, float tipLength) {
        float left = 25;
        float length = width - 50;
        float barY = dialY + 23;
        long frameTime = SystemClock.uptimeMillis();
        if (showField(CompactDash.RPM)) {
            float amount = (float) TachoScale.fill(rpmBar.valueAt(frameTime));
            float thickness = Math.min(tachometerPixels / scaleY, 34);
            if (theme != null && theme.fishbone) {
                horizontalFishbone(canvas, left, barY - 12, length, Math.max(34, thickness), amount, tipLength);
            } else {
                bar(canvas, left, barY, length, thickness, TachoScale.DEFAULT_SEGMENTS, amount, true, tipLength);
                int tickStep = landscape ? 1 : 2;
                for (int tick = 0; tick <= TachoScale.MAX_MARK; tick += tickStep) {
                    float x = left + tick * (length - 6) / TachoScale.MAX_MARK + 2;
                    text(canvas, Integer.toString(tick), x, barY - 6, font(DashType.RPM, 14),
                            TachoScale.isRedMark(tick) ? classicTone(RED) : classicTone(MUTED), numberFont, Paint.Align.CENTER);
                }
            }
            if (rpmBar.moving(frameTime)) postInvalidateOnAnimation();
        }

        float gearX = landscape ? 732 : 310;
        float gearRight = landscape ? 862 : 423;
        float gearTop = dialY + (landscape ? 66 : 108);
        float bottom = landscape ? 341 : 470;
        float speedLeft = landscape ? 219 : 16;
        float speedRight = landscape ? 674 : 296;
        float baseline = landscape ? 301 : 416;
        if (landscape) {
        if (showField(CompactDash.RPM)) {
                text(canvas, rpmText(), 26, 174, font(DashType.RPM, 37), classicTone(WHITE), numberFont, Paint.Align.LEFT);
                text(canvas, "giri/min", 27, 199, 16, classicTone(MUTED), unitFont, Paint.Align.LEFT);
        }
            if (WarningLamps.enabled(shownLamps(), WarningLamps.FUEL))
                lamp(canvas, fuelIcon, reserve, 12, bottom - 96);
            if (WarningLamps.enabled(shownLamps(), WarningLamps.ENGINE))
                lamp(canvas, engineIcon, mil, 12, bottom - 48);
            if (WarningLamps.enabled(shownLamps(), WarningLamps.SIDESTAND))
                lamp(canvas, standIcon, stand, 68, bottom - 48);
        } else {
            if (WarningLamps.enabled(shownLamps(), WarningLamps.FUEL))
                lamp(canvas, fuelIcon, reserve, 16, 252);
            if (WarningLamps.enabled(shownLamps(), WarningLamps.ENGINE))
                lamp(canvas, engineIcon, mil, 66, 252);
            if (WarningLamps.enabled(shownLamps(), WarningLamps.SIDESTAND))
                lamp(canvas, standIcon, stand, 116, 252);
            if (showField(CompactDash.RPM)) {
                float rpmWidth = text(canvas, rpmText(), 177, 277, font(DashType.RPM, 18), classicTone(MUTED), numberFont, Paint.Align.LEFT);
                text(canvas, "giri/min", 177 + rpmWidth + 4, 277, 18, classicTone(MUTED), unitFont, Paint.Align.LEFT);
            }
        }

        box(canvas, speedLeft, gearTop, speedRight, bottom, 12, classicColor(SURFACE, p -> p.panelBottom));
        if (fishboneTheme()) {
            float center = (speedLeft + speedRight) / 2f, span = speedRight - speedLeft - 52;
            float numberTop = gearTop + 10, numberBottom = bottom - 46;
            drawFixedSpeed(canvas, center, (numberTop + numberBottom) / 2f, span,
                    font(DashType.SPEED, landscape ? 160 : 131), numberBottom - numberTop, theme.panelBottom);
            text(canvas, "km/h", center + span / 3f, bottom - 15, landscape ? 23 : 18,
                    theme.readoutColor, unitFont, Paint.Align.CENTER);
        } else drawSpeed(canvas, (speedLeft + speedRight) / 2, baseline, speedRight - speedLeft);
        box(canvas, gearX, gearTop, gearRight, bottom, 12, classicColor(SURFACE, p -> p.panelTop));
        float gearCentre = (gearX + gearRight) / 2;
        drawGear(canvas, gearX, gearTop, gearRight, bottom, gearCentre,
                (gearTop + bottom) / 2f, font(DashType.GEAR, landscape ? 122 : 102), frameTime);
    }

    private static final int[] VERTICAL_HEADER_FIELDS = {
            CompactDash.THROTTLE, CompactDash.COOLANT, CompactDash.BATTERY, CompactDash.AIR
    };
    private final Path verticalFace = new Path();

    private void drawVertical(Canvas c, float tipLength) {
        long now = SystemClock.uptimeMillis();
        int bg = theme.background, top = theme.panelTop, lower = theme.panelBottom;
        int word = PaletteFade.legible(theme.readoutColor, bg);
        int value = PaletteFade.legible(theme.readoutColor, top);
        int gearInk = PaletteFade.legible(theme.gear, lower);
        boolean tach = showField(CompactDash.RPM);
        int count = 0;
        for (int field : VERTICAL_HEADER_FIELDS) if (showField(field)) count++;
        float barTop = count > 0 ? 151 : 64;
        float barBottom = verticalExtent() - 72;
        float speedMiddle = count > 0 ? 235 : 197;
        float speedCenter = tach ? 269 : 220;
        box(c, 0, 0, width, height, 20, bg);
        float wordWidth = text(c, "Dash", 16, 36, 28, word, numberFont, Paint.Align.LEFT);
        text(c, "OS", 16 + wordWidth, 36, 28, theme.accent, numberFont, Paint.Align.LEFT);
        if (showField(CompactDash.CLOCK))
            text(c, clock, 423, 35, font(DashType.CLOCK, 22), word, numberFont, Paint.Align.RIGHT);

        float slot = 412f / Math.max(1, count), index = 0;
        for (int field : VERTICAL_HEADER_FIELDS) {
            if (!showField(field)) continue;
            float left = 16 + slot * index++, right = left + slot - 5;
            if (field == CompactDash.COOLANT)
                verticalTile(c, left, right, 59, 126, coolantIcon, "", degrees(coolant) + " \u00b0C", DashType.TEMP, top, value);
            else if (field == CompactDash.BATTERY)
                verticalTile(c, left, right, 59, 126, batteryIcon, adapterVoltage ? "AD." : "", voltage + " V", DashType.BATTERY, top, value);
            else if (field == CompactDash.AIR)
                verticalTile(c, left, right, 59, 126, airIcon, "", degrees(intake) + " \u00b0C", DashType.TEMP, top, value);
            else {
                float center = (left + right) / 2f;
                box(c, left, 59, right, 126, 10, top);
                text(c, "FARFALLA", center, 75, 12, value, labelFont, Paint.Align.CENTER);
                float size = font(DashType.THROTTLE, 24);
                paint.setTypeface(numberFont);
                paint.setTextSize(size);
                size *= Math.min(1f, (right - left - 12) / Math.max(1, paint.measureText(throttleText())));
                text(c, throttleText(), center, 100, size, value, numberFont, Paint.Align.CENTER);
                bar(c, left + 9, 107, right - left - 18, 9, 10,
                        throttle == null ? 0 : throttle / 100, false, 0);
            }
        }

        if (tach) {
            fishboneTach(c, 16, 96, barTop, barBottom, (float) TachoScale.fill(rpmBar.valueAt(now)), tipLength, true);
            text(c, rpmText(), 56, barBottom + 34, font(DashType.RPM, 23), word, numberFont, Paint.Align.CENTER);
            text(c, "GIRI/MIN", 56, barBottom + 54, 15, word, labelFont, Paint.Align.CENTER);
            if (rpmBar.moving(now)) postInvalidateOnAnimation();
        }

        drawFixedSpeed(c, speedCenter, speedMiddle, verticalSpeedWidth(tach),
                font(DashType.SPEED, tach ? 151 : 192), 148, bg);
        float unitsCenter = speedCenter + verticalSpeedWidth(tach) / 3f;
        text(c, "km/h", unitsCenter, speedMiddle + 93, 25, word, unitFont, Paint.Align.CENTER);
        float gearCenter = Math.min(count > 0 ? 477 : 438, tripTop() - 95);
        box(c, 279, gearCenter - 82, 424, gearCenter + 82, 13, lower);
        verticalGear(c, gearCenter, gearInk, now);
        if (showField(CompactDash.TRIP)) {
            verticalTile(c, tripLeft(), tripRight(), tripTop(), tripBottom(), null,
                    "TRIP " + tripNumber, trip + " km", DashType.TRIP, top, value);
            tripHold.draw(c, tripLeft(), tripTop(), tripRight(), tripBottom(), 10, theme.accent);
        }
        float lampY = tripTop() + 16;
        float lampX = tach ? 112 : 16;
        if (WarningLamps.enabled(shownLamps(), WarningLamps.FUEL)) lamp(c, fuelIcon, reserve, lampX, lampY);
        if (WarningLamps.enabled(shownLamps(), WarningLamps.ENGINE)) lamp(c, engineIcon, mil, lampX + 53, lampY);
        if (WarningLamps.enabled(shownLamps(), WarningLamps.SIDESTAND)) lamp(c, standIcon, stand, lampX + 106, lampY);
    }

    private static final String[] SPEED_DIGITS = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9"};

    private static float verticalSpeedWidth(boolean tach) { return tach ? 304 : 394; }

    private boolean fishboneTheme() {
        return theme != null && theme.fishbone;
    }

    private void drawFixedSpeed(Canvas c, float center, float middle, float maxW,
                                float size, float maxHeight, int bg) {
        String previousFeatures = paint.getFontFeatureSettings();
        paint.setFontFeatureSettings("'zero'");
        paint.setTypeface(orbitron);
        paint.setTextSize(size);
        float widest = 1;
        for (String glyph : SPEED_DIGITS) {
            paint.getTextBounds(glyph, 0, 1, speedInk);
            widest = Math.max(widest, speedInk.width());
        }
        paint.getTextBounds("8", 0, 1, speedInk);
        size *= Math.min(1f, Math.min(maxW / (3.15f * widest), maxHeight / Math.max(1, speedInk.height())));
        paint.setTextSize(size);
        paint.getTextBounds("8", 0, 1, speedInk);
        float fixedBaseline = middle - (speedInk.top + speedInk.bottom) / 2f;
        float slot = maxW / 3f;
        int kmh = SpeedSlots.parse(speed);
        if (kmh < 0) {
            text(c, speed, center, fixedBaseline, size, theme.speedColor, orbitron, Paint.Align.CENTER);
            paint.setFontFeatureSettings(previousFeatures);
            return;
        }
        int ghost = blendColors(bg, theme.speedColor, .18f);
        for (int i = 0; i < 3; i++) {
            String glyph = SPEED_DIGITS[SpeedSlots.digit(kmh, i)];
            paint.getTextBounds(glyph, 0, 1, speedInk);
            float x = center + (i - 1) * slot - (speedInk.left + speedInk.right) / 2f;
            text(c, glyph, x, fixedBaseline, size,
                    SpeedSlots.active(kmh, i) ? theme.speedColor : ghost, orbitron, Paint.Align.LEFT);
        }
        paint.setFontFeatureSettings(previousFeatures);
    }

    private void fishboneTach(Canvas c, float left, float right, float top, float bottom,
                              float fill, float tipLength, boolean vertical) {
        final int count = vertical ? 20 : TachoScale.DEFAULT_SEGMENTS;
        float center = (left + right) / 2f, ridge = Math.min(15, (right - left) * .22f);
        float gap = 2.5f, span = bottom - top;
        float step = span / count;
        float front = bottom - span * fill;
        int leading = Math.min(count - 1, (int) Math.ceil(fill * count) - 1);
        boolean light = ThemeProfile.lightSurface(theme.background);
        int emptyRed = light ? 0xffd5a5a2 : 0xff663137;
        int litRed = light ? 0xffb52b22 : 0xffe2352b;
        float haloLength = TachoScale.fishboneHaloLength(step);
        float slope = ridge * 2f / (right - left);
        int haloInk = blendColors(theme.track, theme.accent, light ? .36f : .52f);
        boolean hasHalo = fill > 0 && fill < 1;
        LinearGradient haloLeft = hasHalo ? fishboneHalo(center, front, haloLength, slope,
                theme.track, haloInk) : null;
        LinearGradient haloRight = hasHalo ? fishboneHalo(center, front, haloLength, -slope,
                blendColors(theme.track, 0xff000000, .145f), blendColors(haloInk, 0xff000000, .145f)) : null;
        for (int i = 0; i < count; i++) {
            float low = bottom - i * step, high = low - step + gap;
            boolean red = TachoScale.isRedSegment(i, count);
            int empty = red ? emptyRed : theme.track;
            int lit = red ? litRed : theme.accent;
            if (hasHalo && !red && high < front && low > front - haloLength) {
                float end = Math.min(low, front);
                fishboneHaloFace(c, left, center, ridge, 0, high, end, haloLeft);
                fishboneHaloFace(c, center, right, 0, ridge, high, end, haloRight);
            } else verticalChevronBand(c, left, center, right, ridge, high, low, empty, true);
            float from = Math.max(high, front);
            if (from >= low) continue;
            verticalChevronBand(c, left, center, right, ridge, from, low, lit, true);
            float tipEnd = Math.min(low, front + Math.min(step * .55f, tipLength));
            if (i == leading && tipEnd > from)
                verticalChevronBand(c, left, center, right, ridge, from, tipEnd, rpmTipColor(), false);
        }
        if (vertical)
            for (int tick = 0; tick <= TachoScale.MAX_MARK; tick += 2)
                fishboneLabel(c, tick, center, bottom - (span - 18) * tick / TachoScale.MAX_MARK - 6,
                        Math.min(26, font(DashType.RPM, 17)), light);
    }

    private static LinearGradient fishboneHalo(float center, float front, float length,
                                               float slope, int track, int amber) {
        // Gradient normal is perpendicular to each sloping face so equal-color
        // contours on the two halves join along the same chevron as the tip.
        float distance = length / (1 + slope * slope);
        return new LinearGradient(center, front - length,
                center + distance * slope, front - length + distance,
                new int[] {track, blendColors(track, amber, .42f), amber},
                new float[] {0, .55f, 1}, Shader.TileMode.CLAMP);
    }

    private void fishboneHaloFace(Canvas c, float x0, float x1, float ridge0, float ridge1,
                                  float high, float low, Shader gradient) {
        verticalFace.rewind();
        verticalFace.moveTo(x0, high + ridge0);
        verticalFace.lineTo(x1, high + ridge1);
        verticalFace.lineTo(x1, low + ridge1);
        verticalFace.lineTo(x0, low + ridge0);
        verticalFace.close();
        paint.setColor(WHITE);
        paint.setShader(gradient);
        c.drawPath(verticalFace, paint);
        paint.setShader(null);
    }

    private static int blendColors(int a, int b, float weight) {
        return android.graphics.Color.rgb(
                Math.round(android.graphics.Color.red(a) * (1 - weight) + android.graphics.Color.red(b) * weight),
                Math.round(android.graphics.Color.green(a) * (1 - weight) + android.graphics.Color.green(b) * weight),
                Math.round(android.graphics.Color.blue(a) * (1 - weight) + android.graphics.Color.blue(b) * weight));
    }

    private void fishboneLabel(Canvas c, int tick, float x, float y, float size, boolean light) {
        String label = Integer.toString(tick);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.7f);
        text(c, label, x, y, size, light ? 0xff303840 : 0xff12161a, numberFont, Paint.Align.CENTER);
        paint.setStyle(Paint.Style.FILL);
        text(c, label, x, y, size, TachoScale.markReached(rpm, tick) ? WHITE
                : light ? 0xff6a7580 : 0xffb7c1cc, numberFont, Paint.Align.CENTER);
    }

    private void horizontalFishbone(Canvas c, float x, float y, float length, float thickness,
                                    float fill, float tipLength) {
        float ridge = Math.min(15, thickness * .22f);
        c.save();
        c.translate(x + length, y);
        c.rotate(90);
        fishboneTach(c, 0, thickness, 0, length - ridge, fill, tipLength, false);
        c.restore();
        boolean light = ThemeProfile.lightSurface(theme.background);
        int step = landscape ? 1 : 2;
        float labelSize = Math.min(thickness * .61f, font(DashType.RPM, 17));
        for (int tick = 0; tick <= TachoScale.MAX_MARK; tick += step)
            fishboneLabel(c, tick, x + 12 + tick * (length - 27) / TachoScale.MAX_MARK,
                    y + thickness * .69f, labelSize, light);
    }

    private void verticalChevronBand(Canvas c, float left, float center, float right, float ridge,
                                      float upper, float lower, int color, boolean shade) {
        verticalFace.rewind();
        verticalFace.moveTo(left, upper + ridge);
        verticalFace.lineTo(center, upper);
        verticalFace.lineTo(right, upper + ridge);
        verticalFace.lineTo(right, lower + ridge);
        verticalFace.lineTo(center, lower);
        verticalFace.lineTo(left, lower + ridge);
        verticalFace.close();
        paint.setColor(color);
        Shader original = paint.getShader();
        c.drawPath(verticalFace, paint);
        if (!shade) return;
        paint.setShader(null);
        verticalFace.rewind();
        verticalFace.moveTo(center, upper);
        verticalFace.lineTo(right, upper + ridge);
        verticalFace.lineTo(right, lower + ridge);
        verticalFace.lineTo(center, lower);
        verticalFace.close();
        paint.setColor(0x25000000);
        c.drawPath(verticalFace, paint);
        paint.setShader(original);
    }

    private void verticalGear(Canvas c, float y, int ink, long now) {
        c.save();
        if (gearMotion.moving(now)) {
            c.clipRect(282, y - 80, 421, y + 80);
            float offset = gearMotion.direction() * 130f;
            float progress = gearMotion.amount(now);
            verticalGearText(c, gearMotion.previous(), y - offset * progress, ink);
            verticalGearText(c, gear, y + offset * (1f - progress), ink);
            postInvalidateOnAnimation();
        } else verticalGearText(c, gear, y, ink);
        c.restore();
    }

    private void verticalGearText(Canvas c, String glyph, float y, int ink) {
        paint.setTypeface(orbitron);
        float size = font(DashType.GEAR, 106);
        paint.setTextSize(size);
        paint.getTextBounds(glyph, 0, glyph.length(), gearInk);
        size *= Math.min(1f, 124f / Math.max(1, gearInk.width()));
        paint.setTextSize(size);
        paint.getTextBounds(glyph, 0, glyph.length(), gearInk);
        text(c, glyph, 351.5f - (gearInk.left + gearInk.right) / 2f,
                y - (gearInk.top + gearInk.bottom) / 2f, size, ink, orbitron, Paint.Align.LEFT);
    }

    private void verticalTile(Canvas c, float left, float right, float top, float bottom, Drawable icon,
                              String label, String raw, DashType type, int panel, int ink) {
        box(c, left, top, right, bottom, 10, panel);
        float x = (left + right) / 2f;
        if (icon != null) drawIcon(c, icon, ink, x - 11, top + 8, 22, 22);
        if (!label.isEmpty()) text(c, label, icon == null ? x : x + 36, top + 24, 13, ink, labelFont, Paint.Align.CENTER);
        float size = font(type, 23);
        paint.setTypeface(numberFont);
        paint.setTextSize(size);
        size *= Math.min(1f, (right - left - 12) / Math.max(1, paint.measureText(raw)));
        text(c, raw, x, bottom - 13, size, ink, numberFont, Paint.Align.CENTER);
    }

    private void drawAdaptive(Canvas c, float tipLength) {
        boolean tach = showField(CompactDash.RPM);
        int flags = shownLamps();
        float top = tach ? 76 : flags != 0 ? 44 : 19;
        float bottom = auxiliary() != 0 ? 270 : 341;
        int surface = theme == null ? BACKGROUND : theme.background;
        int panel = theme == null ? SURFACE : theme.panelTop;
        int outer = PaletteFade.legible(theme == null ? WHITE : theme.readoutColor, surface);
        int ink = PaletteFade.legible(theme == null ? WHITE : theme.readoutColor, panel);
        box(c, 0, 0, width, height, 20, surface);
        drawFocus(c, top, bottom);
        if (tach) {
            long now = SystemClock.uptimeMillis();
            text(c, "GIRI/MIN", 19, 26, 17, outer, labelFont, Paint.Align.LEFT);
            text(c, rpmText(), width - 18, 27, font(DashType.RPM, 25), outer, numberFont, Paint.Align.RIGHT);
            if (theme != null && theme.fishbone) {
                horizontalFishbone(c, 18, 34, width - 36, 32, (float) TachoScale.fill(rpmBar.valueAt(now)), tipLength);
            } else {
                bar(c, 18, 34, width - 36, 24, TachoScale.DEFAULT_SEGMENTS,
                        TachoScale.fill(rpmBar.valueAt(now)), true, tipLength);
                for (int tick = 0; tick <= TachoScale.MAX_MARK; tick += 2)
                    text(c, Integer.toString(tick), 22 + tick * (width - 48) / TachoScale.MAX_MARK,
                            72, 12, outer, labelFont, Paint.Align.CENTER);
            }
            if (rpmBar.moving(now)) postInvalidateOnAnimation();
        }
        float lampX = tach ? 179 : 22;
        if (WarningLamps.enabled(flags, WarningLamps.FUEL))
            drawIcon(c, fuelIcon, Boolean.TRUE.equals(reserve) ? YELLOW : OFF, lampX, 7, 23, 23);
        if (WarningLamps.enabled(flags, WarningLamps.ENGINE))
            drawIcon(c, engineIcon, Boolean.TRUE.equals(mil) ? YELLOW : OFF, lampX + 35, 7, 23, 23);
        if (WarningLamps.enabled(flags, WarningLamps.SIDESTAND))
            drawIcon(c, standIcon, Boolean.TRUE.equals(stand) ? YELLOW : OFF, lampX + 70, 7, 23, 23);
        auxiliaryTile(c, CompactDash.COOLANT, "LIQUIDO", degrees(coolant) + " \u00b0C", DashType.TEMP, panel, ink);
        auxiliaryTile(c, CompactDash.BATTERY, voltageLabel(), voltage + " V", DashType.BATTERY, panel, ink);
        auxiliaryTile(c, CompactDash.CLOCK, "ORA", clock, DashType.CLOCK, panel, ink);
        auxiliaryTile(c, CompactDash.TRIP, "TRIP " + tripNumber, trip + " km", DashType.TRIP, panel, ink);
        auxiliaryTile(c, CompactDash.THROTTLE, "FARFALLA", throttleText(), DashType.THROTTLE, panel, ink);
        auxiliaryTile(c, CompactDash.AIR, "ARIA", degrees(intake) + " \u00b0C", DashType.TEMP, panel, ink);
    }

    private void auxiliaryTile(Canvas c, int field, String label, String value, DashType style, int panel, int ink) {
        if (!CompactDash.visible(auxiliary(), field)) return;
        float left = auxiliaryLeft(field), slot = auxiliarySlot(), right = left + slot - 6;
        box(c, left, 279, right, 341, 10, panel);
        if (field == CompactDash.TRIP)
            tripHold.draw(c, left, 279, right, 341, 10, theme == null ? ORANGE : theme.accent);
        float center = (left + right) / 2f;
        text(c, label, center, 298, 14, ink, labelFont, Paint.Align.CENTER);
        float size = font(style, 29);
        paint.setTypeface(numberFont);
        paint.setTextSize(size);
        size *= Math.min(1f, (slot - 18) / Math.max(1, paint.measureText(value)));
        text(c, value, center, 330, size, ink, numberFont, Paint.Align.CENTER);
    }

    private void drawFocus(Canvas c, float top, float bottom) {
        long now = SystemClock.uptimeMillis();
        if (retroTripActive()) {
            retroDial.drawFocus(c, speed, gear, gearMotion, now, top, bottom);
            if (gearMotion.moving(now)) postInvalidateOnAnimation();
            return;
        }
        int panel = theme == null ? SURFACE : theme.panelBottom;
        int ink = theme == null ? WHITE : theme.speedColor;
        int accent = theme == null ? ORANGE : theme.accent;
        float span = bottom - top, mid = (top + bottom) / 2, ratio = span / 322f;
        if (themedTacho != null) {
            reliefPanel(c, 18, top, 640, bottom, themedHeaderFill, false);
            reliefPanel(c, 652, top, 862, bottom, themedGearFill, true);
        } else {
            box(c, 18, top, 640, bottom, 16, panel);
            box(c, 652, top, 862, bottom, 16, theme == null ? SURFACE : theme.panelTop);
        }
        if (fishboneTheme()) {
            drawFixedSpeed(c, 329, top + 119 * ratio, 555, font(DashType.SPEED, 242 * ratio),
                    190 * ratio, panel);
            text(c, "km/h", 514, bottom - 26 * ratio, 32, accent, unitFont, Paint.Align.CENTER);
        } else {
            paint.setTypeface(numberFont);
            float size = font(DashType.SPEED, 242 * ratio);
            paint.setTextSize(size);
            paint.getTextBounds(speed, 0, speed.length(), speedInk);
            size *= Math.min(1f, Math.min(566f / Math.max(1, speedInk.width()), 207f * ratio / Math.max(1, speedInk.height())));
            paint.setTextSize(size);
            paint.getTextBounds(speed, 0, speed.length(), speedInk);
            text(c, speed, 329 - (speedInk.left + speedInk.right) / 2f, (top + 132 * ratio) - (speedInk.top + speedInk.bottom) / 2f,
                    size, ink, numberFont, Paint.Align.LEFT);
            text(c, "km/h", 329, bottom - 32 * ratio, 32, accent, unitFont, Paint.Align.CENTER);
        }
        if (themedTacho != null) {
            c.save();
            c.translate(757, mid);
            c.scale(1.7f * ratio, 1.7f * ratio);
            c.translate(-theme.gearX, -229);
            drawGear(c, theme.gearX - 57, 155, theme.gearX + 57, 293,
                    theme.gearX, 259, font(DashType.GEAR, theme.gearSize), now);
            c.restore();
        } else {
            drawGear(c, 652, top, 862, bottom, 757, mid, font(DashType.GEAR, 213 * ratio), now);
        }
    }

    private void drawSpeed(Canvas canvas, float centre, float baseline, float cardWidth) {
        float numberSize = landscape ? 160 : 131;
        float unitSize = landscape ? 23 : 18;
        final float gap = 9, padding = 13;
        paint.setTypeface(unitFont);
        paint.setTextSize(unitSize);
        float unitX = centre + cardWidth / 2f - padding - paint.measureText("km/h");
        paint.setTypeface(numberFont);
        paint.setTextSize(numberSize);
        android.graphics.Rect ink = speedInk;
        paint.getTextBounds(speed, 0, speed.length(), ink);
        float available = 2 * (unitX - gap - centre);
        if (ink.width() > available && available > 0) {
            numberSize *= available / ink.width();
            paint.setTextSize(numberSize);
            paint.getTextBounds(speed, 0, speed.length(), ink);
        }
        numberSize = font(DashType.SPEED, numberSize);
        paint.setTextSize(numberSize);
        paint.getTextBounds(speed, 0, speed.length(), ink);
        // Centre the digits optically. The unit stays in its own fixed slot.
        text(canvas, speed, centre - (ink.left + ink.right) / 2f, baseline, numberSize,
                classicColor(WHITE, p -> p.speedColor), numberFont, Paint.Align.LEFT);
        text(canvas, "km/h", unitX, baseline, unitSize, classicColor(ORANGE, p -> p.accent),
                unitFont, Paint.Align.LEFT);
    }

    private void readout(Canvas canvas, Drawable icon, int colour, String value, String unit, float x, float y, DashType field) {
        int iconSize = landscape ? 32 : 27;
        drawIcon(canvas, icon, classicTone(colour), x, y + (32 - iconSize) / 2f, iconSize, iconSize);
        float start = x + iconSize + (landscape ? 8 : 5);
        float valueWidth = text(canvas, value, start, y + 25, font(field, landscape ? 25 : 21),
                classicColor(WHITE, p -> p.readoutColor), numberFont, Paint.Align.LEFT);
        text(canvas, unit, start + valueWidth + 4, y + 25, 14, classicColor(MUTED, p -> p.readoutColor), unitFont, Paint.Align.LEFT);
    }

    private void lamp(Canvas canvas, Drawable icon, Boolean state, float x, float y) {
        float size = landscape ? 48 : 43;
        int colour = Boolean.TRUE.equals(state) ? YELLOW : OFF;
        box(canvas, x, y, x + size, y + 37, 7, classicLight() ? theme.panelTop : SURFACE);
        drawIcon(canvas, icon, classicTone(colour), x + (size - 33) / 2, y + 4, 33, 27);
        if (state == null) text(canvas, "-", x + size - 4, y + 33, 10, classicTone(MUTED), numberFont, Paint.Align.RIGHT);
    }

    private void drawIcon(Canvas canvas, Drawable icon, int colour, float x, float y, int width, int height) {
        canvas.save();
        canvas.translate(x, y);
        icon.setBounds(0, 0, width, height);
        icon.setTint(colour);
        icon.draw(canvas);
        canvas.restore();
    }

    static int temperatureColour(Double temperature, boolean air) {
        if (temperature == null) return OFF;
        if (!air) return temperature <= 70 ? BLUE : temperature <= 98 ? GREEN : RED;
        if (temperature <= 15) return BLUE;
        if (temperature <= 23) return YELLOW;
        return temperature <= 27 ? ORANGE : RED;
    }

    private static String degrees(Double temperature) {
        return temperature == null ? "-" : Long.toString(Math.round(temperature));
    }

    private static String state(String label, Boolean value, String on, String off) {
        return label + " " + (value == null ? "non disponibile" : value ? on : off);
    }

    private void bar(Canvas canvas, float x, float y, float length, float height,
                     int count, double amount, boolean tachometer, float tipLength) {
        float step = length / count;
        float slant = tachometer ? 4 : 3;
        float gap = tachometer ? 3 : 4;
        float shapeWidth = step - gap + slant;
        int last = Math.min(count - 1, (int) Math.ceil(amount * count) - 1);
        float front = x + last * step + shapeWidth * (float) (amount * count - last);
        for (int index = 0; index < count; index++) {
            boolean red = tachometer && TachoScale.isRedSegment(index, count);
            float start = x + index * step;
            path.reset();
            path.moveTo(start + slant, y);
            path.lineTo(start + step - gap + slant, y);
            path.lineTo(start + step - gap, y + height);
            path.lineTo(start, y + height);
            path.close();
            paint.setColor(red ? (classicLight() ? 0xffe0b2b0 : 0xff523032)
                    : (adaptive() || verticalLayout()) && theme != null ? theme.track : classicColor(TRACK, p -> p.track));
            canvas.drawPath(path, paint);
            float fill = (float) Math.max(0, Math.min(1, amount * count - index));
            if (fill <= 0) continue;
            canvas.save();
            canvas.clipRect(start, y, start + shapeWidth * fill, y + height);
            paint.setColor(red ? classicTone(RED) : (adaptive() || verticalLayout()) && theme != null ? theme.accent
                    : classicColor(tachometer ? ORANGE : AMBER, p -> p.accent));
            canvas.drawPath(path, paint);
            if (tachometer && canvas.clipRect(front - tipLength, y, front, y + height)) {
                paint.setColor(rpmTipColor());
                canvas.drawPath(path, paint);
            }
            canvas.restore();
        }
    }

    private void drawGear(Canvas canvas, float left, float top, float right, float bottom,
                          float centre, float baseline, float size, long now) {
        if (!gearMotion.moving(now)) {
            drawGearText(canvas, gear, centre, baseline, size);
            return;
        }
        float clipTop = top + 6, clipBottom = bottom - 4;
        float offset = gearMotion.direction() * (clipBottom - clipTop);
        float progress = gearMotion.amount(now);
        canvas.save();
        canvas.clipRect(left, clipTop, right, clipBottom);
        drawGearText(canvas, gearMotion.previous(), centre, baseline - offset * progress, size);
        drawGearText(canvas, gear, centre, baseline + offset * (1f - progress), size);
        canvas.restore();
        postInvalidateOnAnimation();
    }

    private void drawGearText(Canvas canvas, String label, float centre, float baseline, float size) {
        boolean classic = themedTacho == null;
        int color = "N".equals(label) ? classicTone(GREEN) : "-".equals(label) ? classicTone(MUTED)
                : classic ? classicColor(AMBER, p -> p.gear) : theme.gear;
        if (!classic && "N".equals(label))
            color = PaletteFade.legible(ThemeProfile.lightSurface(theme.panelBottom) ? 0xff216739 : GREEN,
                    theme.panelBottom);
        else if (!classic && "-".equals(label)) color = reliefLabel(theme.panelBottom);
        if (classic) {
            Typeface face = fishboneTheme() ? orbitron : numberFont;
            paint.setTypeface(face);
            paint.setTextSize(size);
            paint.getTextBounds(label, 0, label.length(), gearInk);
            text(canvas, label, centre - (gearInk.left + gearInk.right) / 2f,
                    baseline - (gearInk.top + gearInk.bottom) / 2f, size, color, face, Paint.Align.LEFT);
        } else text(canvas, label, centre, baseline, size, color, numberFont, Paint.Align.CENTER);
    }

    private void box(Canvas canvas, float left, float top, float right, float bottom, float radius, int color) {
        paint.setColor(color);
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
    }

    private void line(Canvas canvas, float start, float y, float end, int color) {
        paint.setColor(color);
        paint.setStrokeWidth(1);
        canvas.drawLine(start, y, end, y, paint);
    }

    private float text(Canvas canvas, String value, float x, float y, float size,
                       int color, Typeface face, Paint.Align alignment) {
        paint.setTypeface(face);
        paint.setTextSize(size);
        paint.setTextAlign(alignment);
        paint.setColor(color);
        canvas.drawText(value, x, y, paint);
        return paint.measureText(value);
    }

    private String throttleText() {
        return throttle == null ? "-" : Math.round(throttle) + "%";
    }

    private String rpmText() {
        return rpm == null ? "-" : Long.toString(Math.round(rpm));
    }

    private String voltageLabel() {
        return adapterVoltage ? "TENS. ADATTATORE" : "BATTERIA";
    }
}
