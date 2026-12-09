package it.antoniogiudice.ktm690dash;

import static it.antoniogiudice.ktm690dash.Telemetry.Metric;

/** Single-stream scheduler: a priority pair, then at most one due auxiliary task. */
final class PollSchedule {
    static final long MIN_PAIR_MS = 220;
    static final long STAND_FRESH_MS = 6000;
    private static final long AUX_AGING_MS = 1000;
    private static final Metric[] AUX = {
        Metric.GEAR, Metric.COOLANT, Metric.VOLTAGE, Metric.THROTTLE, Metric.INTAKE, Metric.MIL, Metric.SIDESTAND
    };
    private final long[] last = new long[Metric.values().length];
    private final boolean[] seen = new boolean[Metric.values().length];
    private final long started;

    PollSchedule(long now) {
        started = now;
    }

    boolean priorityDue(Metric metric, long now, PollIntervals intervals) {
        if (!PollIntervals.allowsAuto(metric)) throw new IllegalArgumentException("Not a priority read");
        int idx = metric.ordinal();
        if (seen[idx] && now - last[idx] < intervals.get(metric)) return false;
        mark(metric, now);
        return true;
    }

    Metric next(long now, boolean canMonitor) {
        return next(now, canMonitor, false, true);
    }

    Metric next(long now, boolean canMonitor, boolean canReadStand, boolean readMil) {
        return next(now, canMonitor, canReadStand, readMil, PollIntervals.DEFAULTS);
    }

    Metric next(long now, boolean canMonitor, boolean canReadStand, boolean readMil,
                PollIntervals intervals) {
        Metric oldest = null;
        long oldestDue = Long.MAX_VALUE;
        long gearDue = Long.MAX_VALUE;
        for (int i = 0; i < AUX.length; i++) {
            Metric metric = AUX[i];
            if ((!canMonitor && metric == Metric.GEAR) || (!canReadStand && metric == Metric.SIDESTAND)
                    || (!readMil && metric == Metric.MIL)) continue;
            int idx = metric.ordinal();
            // Deriving deadlines from the last read attempt, not the last setting, makes changes live.
            long due = seen[idx] ? last[idx] + intervals.get(metric) : started + i * 50L;
            if (due > now) continue;
            if (metric == Metric.GEAR) gearDue = due;
            if (due < oldestDue) {
                oldest = metric;
                oldestDue = due;
            }
        }
        // Keep the existing gear priority unless another eligible read has aged appreciably.
        if (gearDue <= now && now - oldestDue < AUX_AGING_MS) oldest = Metric.GEAR;
        if (oldest != null) mark(oldest, now);
        return oldest;
    }

    private void mark(Metric metric, long now) {
        int idx = metric.ordinal();
        seen[idx] = true;
        last[idx] = now;
    }
}
