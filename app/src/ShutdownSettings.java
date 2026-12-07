package it.antoniogiudice.ktm690dash;

import java.util.concurrent.TimeUnit;

final class ShutdownSettings {
    static final int DEFAULT_MINUTES = 240;
    static final int MIN_MINUTES = 0;
    static final int MAX_MINUTES = 1440;
    static final int DEFAULT_PERCENT = 35;
    static final int MIN_PERCENT = 5;
    static final int MAX_PERCENT = 95;

    private ShutdownSettings() {}

    static boolean validTimer(int value) {
        return value >= MIN_MINUTES && value <= MAX_MINUTES;
    }

    static boolean validBattery(int value) {
        return value >= MIN_PERCENT && value <= MAX_PERCENT;
    }

    static int timerOrDefault(int value) {
        return validTimer(value) ? value : DEFAULT_MINUTES;
    }

    static int batteryOrDefault(int value) {
        return validBattery(value) ? value : DEFAULT_PERCENT;
    }

    static long deadline(long unplugElapsed, int minutes) {
        int delay = timerOrDefault(minutes);
        return delay == 0 ? 0 : unplugElapsed + TimeUnit.MINUTES.toMillis(delay);
    }

    static boolean timerExpired(long now, long deadline) {
        return deadline > 0 && now >= deadline;
    }

    static boolean belowBatteryThreshold(int level, int scale, int percent) {
        return level >= 0 && scale > 0 && level <= scale
                && level * 100L < scale * batteryOrDefault(percent);
    }
}
