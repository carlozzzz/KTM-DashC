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
    private static final long GEAR_HEAD_START_MS = 580;
    private static final long OBD_WITH_STAND_MS = 4000;
    private final long[] due = new long[AUX.length];

    PollSchedule(long now) {
        for (int i = 0; i < due.length; i++) due[i] = now + 50L * i;
    }

    Metric next(long now, boolean canMonitor, boolean canReadStand) {
        int best = -1;
        long earliest = Long.MAX_VALUE;
        for (int i = 0; i < due.length; i++) {
            if (due[i] > now || (AUX[i] == Metric.GEAR && !canMonitor)
                    || (AUX[i] == Metric.SIDESTAND && !canReadStand)) continue;
            long priority = due[i];
            if (AUX[i] == Metric.GEAR) priority -= GEAR_HEAD_START_MS;
            if (priority < earliest) {
                best = i;
                earliest = priority;
            }
        }
        if (best < 0) return null;
        long period = PERIODS[best];
        if (canReadStand && period == 4300) period = OBD_WITH_STAND_MS;
        due[best] = now + period;
        return AUX[best];
    }
}
