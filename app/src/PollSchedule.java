package it.antoniogiudice.ktm690dash;

import static it.antoniogiudice.ktm690dash.Telemetry.Metric;

/** Single-stream scheduler: a priority pair, then at most one due auxiliary task. */
final class PollSchedule {
    static final long MIN_PAIR_MS = 220;
    static final long STAND_FRESH_MS = 6000;
    private static final Metric[] AUX = {
        Metric.GEAR, Metric.COOLANT, Metric.VOLTAGE, Metric.THROTTLE, Metric.INTAKE, Metric.MIL, Metric.SIDESTAND
    };
    private static final long[] PERIODS = {1250, 4300, 4300, 3200, 4300, 5500, 3000};
    private final long[] due = new long[AUX.length];

    PollSchedule(long now) {
        for (int i = 0; i < due.length; i++) due[i] = now + 50L * i;
    }

    Metric next(long now, boolean canMonitor) {
        return next(now, canMonitor, false, true);
    }

    Metric next(long now, boolean canMonitor, boolean canReadStand, boolean readMil) {
        int best = -1;
        for (int i = 0; i < due.length; i++) {
            if ((!canMonitor && AUX[i] == Metric.GEAR) || due[i] > now
                    || (!canReadStand && AUX[i] == Metric.SIDESTAND)
                    || (!readMil && AUX[i] == Metric.MIL)) continue;
            if (best < 0 || (best != 0 && due[i] < due[best])) best = i;
        }
        if (best < 0) return null;
        due[best] = now + PERIODS[best];
        return AUX[best];
    }
}
