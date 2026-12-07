package it.antoniogiudice.ktm690dash;

final class TripMeter {
    private double kilometres;
    private Double previousSpeed;
    private long previousTime;

    TripMeter(double kilometres) {
        this.kilometres = kilometres;
    }

    long sample(Double speed, long time) {
        long elapsed = time - previousTime;
        if (speed != null && previousSpeed != null && elapsed > 0 && elapsed <= 3500) {
            kilometres += (previousSpeed + speed) * 0.5 * elapsed / 3_600_000;
        } else {
            elapsed = 0;
        }
        previousSpeed = speed;
        previousTime = time;
        return elapsed;
    }

    void pause() {
        previousSpeed = null;
    }

    void reset() {
        kilometres = 0;
        pause();
    }

    double kilometres() {
        return kilometres;
    }
}
