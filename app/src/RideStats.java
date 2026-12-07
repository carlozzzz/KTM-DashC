package it.antoniogiudice.ktm690dash;

final class RideStats {
    static final RideStats EMPTY = new RideStats(0, 0, 0);

    final double kilometres;
    final long durationMs;
    final double topSpeed;

    RideStats(double kilometres, long durationMs, double topSpeed) {
        this.kilometres = kilometres;
        this.durationMs = durationMs;
        this.topSpeed = topSpeed;
    }

    boolean available() {
        return durationMs > 0 && topSpeed > 0;
    }

    double averageSpeed() {
        return durationMs == 0 ? 0 : kilometres * 3_600_000 / durationMs;
    }

    RideStats plus(RideStats ride) {
        return new RideStats(kilometres + ride.kilometres, durationMs + ride.durationMs,
                Math.max(topSpeed, ride.topSpeed));
    }

    static final class Recorder {
        private final TripMeter distance = new TripMeter(0);
        private long duration;
        private double topSpeed;

        void sample(Double speed, long time) {
            long elapsed = distance.sample(speed, time);
            if (speed == null) return;
            if (topSpeed > 0 || speed > 0) duration += elapsed;
            topSpeed = Math.max(topSpeed, speed);
        }

        RideStats snapshot() {
            return new RideStats(distance.kilometres(), duration, topSpeed);
        }

        void pause() {
            distance.pause();
        }
    }
}
