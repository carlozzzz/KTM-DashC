package it.antoniogiudice.ktm690dash;

import java.util.Arrays;

/** Trial on two known single-frame read-only PIDs. Never trims or pipelines the reply. */
final class SingleReplyTrial {
    private static final int SAMPLES = 3;
    private final String exact;
    private final long[] normal = new long[SAMPLES], limited = new long[SAMPLES];
    private int baselines, trials;
    private boolean disabled;

    SingleReplyTrial(int pid, int dataBytes) {
        exact = String.format(java.util.Locale.ROOT, "41%02X[0-9A-F]{%d}", pid, dataBytes * 2);
    }

    boolean useLimited(boolean stationary) { return stationary && !disabled && baselines == SAMPLES; }

    boolean isSingle(String reply) {
        String clean = reply.trim().replace(" ", "").replace("\t", "").toUpperCase(java.util.Locale.ROOT);
        return clean.matches(exact);
    }

    boolean shouldRecordBaseline(boolean stationary) { return stationary && !disabled && baselines < SAMPLES; }

    void baseline(long elapsed) { normal[baselines++] = elapsed; }

    // Returns a log event only at the end of validation, while keeping production polling unchanged.
    String trial(long elapsed) {
        if (trials == SAMPLES) return null;
        limited[trials++] = elapsed;
        if (trials != SAMPLES) return null;
        Arrays.sort(normal);
        Arrays.sort(limited);
        long oldMs = normal[1], newMs = limited[1];
        disabled = newMs + 20 >= oldMs || newMs * 5 >= oldMs * 4;
        return (disabled ? "NO_GAIN" : "ACTIVE") + " baseline_ms=" + oldMs + " limited_ms=" + newMs;
    }

    void disable() { disabled = true; }
}
