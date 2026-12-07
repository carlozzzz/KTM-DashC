package it.antoniogiudice.ktm690dash;

final class HoldVisualState {
    static final long HOLD_MS = 3000;
    static final long BURST_MS = 510;
    private long hold = -1, burst = -1;

    void start(long now) { hold = now; burst = -1; }
    void cancel() { hold = -1; }
    void complete(long now) { hold = -1; burst = now; }

    boolean moving(long now) {
        return (hold >= 0 && now - hold < HOLD_MS) || burstElapsed(now) >= 0;
    }

    long burstElapsed(long now) {
        return burst < 0 || now - burst >= BURST_MS ? -1 : Math.max(0, now - burst);
    }

    float fill(long now) {
        return hold < 0 ? 0f : Math.min(1f, Math.max(0f, (now - hold) / (float) HOLD_MS));
    }
}