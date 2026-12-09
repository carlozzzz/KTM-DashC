package it.antoniogiudice.ktm690dash;

import static it.antoniogiudice.ktm690dash.Telemetry.Metric;

/** Immutable, validated settings. A zero interval means "every scheduler cycle". */
final class PollIntervals {
    static final long AUTO = 0;
    static final PollIntervals DEFAULTS = new PollIntervals();
    private final long[] periods;

    private PollIntervals() {
        periods = new long[Metric.values().length];
        for (Metric m : Metric.values()) periods[m.ordinal()] = defaultFor(m);
    }

    private PollIntervals(long[] periods) {
        this.periods = periods;
    }

    long get(Metric metric) {
        return periods[metric.ordinal()];
    }

    PollIntervals with(Metric metric, long millis) {
        if (!isValid(metric, millis)) throw new IllegalArgumentException("Invalid interval for " + metric);
        if (get(metric) == millis) return this;
        long[] copy = periods.clone();
        copy[metric.ordinal()] = millis;
        return new PollIntervals(copy);
    }

    static boolean allowsAuto(Metric metric) {
        return metric == Metric.RPM || metric == Metric.SPEED;
    }

    static boolean isValid(Metric metric, long millis) {
        return (millis == AUTO && allowsAuto(metric)) || (millis >= minimum(metric) && millis <= maximum(metric));
    }

    static long minimum(Metric metric) {
        // Frequent listen/setup/restore cycles can stall OBD on slow ELM adapters.
        switch (metric) {
            case RPM: case SPEED: return PollSchedule.MIN_PAIR_MS;
            case GEAR: return 500;
            case MIL: return 2000;
            case SIDESTAND: return 1500;
            default: return 1000;
        }
    }

    static long maximum(Metric metric) {
        switch (metric) {
            case RPM: return 2500;
            case SPEED: return 1500; // Margin before TripMeter's 3500 ms disconnect gap.
            case GEAR: return 6000;
            case MIL: return 15000;
            case SIDESTAND: return 12000;
            default: return 30000;
        }
    }

    private static long defaultFor(Metric metric) {
        switch (metric) {
            case RPM: case SPEED: return AUTO;
            case GEAR: return 1250;
            case THROTTLE: return 3200;
            case MIL: return 5500;
            case SIDESTAND: return 3000;
            default: return 4300;
        }
    }

    long freshFor(Metric metric) {
        // Never shorten the previous validity envelope when increasing poll frequency.
        switch (metric) {
            case RPM: case SPEED: return 3500;
            case GEAR: return 3000 + extraTime(metric);
            case MIL: return 8500 + extraTime(metric);
            case SIDESTAND: return PollSchedule.STAND_FRESH_MS + extraTime(metric);
            default: return 7500 + extraTime(metric);
        }
    }

    private long extraTime(Metric metric) {
        return Math.max(0, get(metric) - defaultFor(metric));
    }
}
