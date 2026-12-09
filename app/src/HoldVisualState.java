package it.antoniogiudice.ktm690dash;

final class HoldVisualState {
    static final long TRIP_HOLD_MS = 3000;
    static final long OBD_HOLD_MS = 2000;
    static final long BURST_MS = 510;
    private final long holdMillis;
    private long hold = -1, burst = -1;

    HoldVisualState() { this(TRIP_HOLD_MS); }
    HoldVisualState(long holdMillis) { this.holdMillis = holdMillis; }
    long holdMillis() { return holdMillis; }

    void start(long now) { hold = now; burst = -1; }
    void cancel() { hold = -1; }
    void complete(long now) { hold = -1; burst = now; }

    boolean moving(long now) {
        return (hold >= 0 && now - hold < holdMillis) || burstElapsed(now) >= 0;
    }

    long burstElapsed(long now) {
        return burst < 0 || now - burst >= BURST_MS ? -1 : Math.max(0, now - burst);
    }

    float fill(long now) {
        return hold < 0 ? 0f : Math.min(1f, Math.max(0f, (now - hold) / (float) holdMillis));
    }
}