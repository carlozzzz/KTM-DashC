package it.antoniogiudice.ktm690dash;

/** Clock-independent state for the Retro 7 trip reset hold. */
final class RetroTripHold {
    static final long STEP_MS = 1000;
    static final long RESET_MS = 3 * STEP_MS;

    private long started;
    private boolean armed;
    private int lastTick;

    void start(long eventTime) {
        started = eventTime;
        armed = true;
        lastTick = 0;
    }

    /** Returns the newest whole-second tick, or zero. Tick 3 consumes the hold. */
    int tick(long now) {
        if (!armed || now < started) return 0;
        int elapsedSteps = (int) Math.min(RESET_MS / STEP_MS, (now - started) / STEP_MS);
        if (elapsedSteps <= lastTick) return 0;
        lastTick = elapsedSteps;
        if (lastTick == 3) armed = false;
        return elapsedSteps;
    }

    long nextTime() {
        return armed ? started + (lastTick + 1) * STEP_MS : -1;
    }

    boolean release(long now) {
        boolean tap = armed && now >= started && now - started < STEP_MS;
        cancel();
        return tap;
    }

    void cancel() {
        armed = false;
    }
}
