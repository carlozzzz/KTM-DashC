package it.antoniogiudice.ktm690dash;

final class RpmBarMotion {
    private static final long DURATION_MS = 150;
    private double from, target;
    private long started;
    private boolean haveSample;

    void update(Double sample, long now) {
        if (sample == null || !Double.isFinite(sample)) {
            haveSample = false;
            from = target = 0;
            started = now - DURATION_MS;
            return;
        }
        double next = Math.max(0, sample);
        if (!haveSample) {
            haveSample = true;
            from = target = next;
            started = now - DURATION_MS;
        } else if (target != next) {
            from = valueAt(now);
            target = next;
            started = now;
        }
    }

    boolean moving(long now) {
        return from != target && now - started < DURATION_MS;
    }

    double valueAt(long now) {
        if (!moving(now)) return target;
        double t = Math.max(0, (now - started) / (double) DURATION_MS);
        return from + (target - from) * t * t * (3 - 2 * t);
    }
}