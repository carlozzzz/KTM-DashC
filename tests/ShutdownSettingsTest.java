package it.antoniogiudice.ktm690dash;

public final class ShutdownSettingsTest {
    private static void check(boolean test) {
        if (!test) throw new AssertionError();
    }
    public static void main(String[] args) {
        check(ShutdownSettings.deadline(123, 240) == 14_400_123L);
        check(ShutdownSettings.deadline(123, 1) == 60_123L);
        check(ShutdownSettings.deadline(123, 1440) == 86_400_123L);
        check(ShutdownSettings.validTimer(0) && !ShutdownSettings.validTimer(-1) && !ShutdownSettings.validTimer(1441));
        check(ShutdownSettings.timerOrDefault(-1) == 240);
        check(ShutdownSettings.belowBatteryThreshold(34, 100, 35));
        check(!ShutdownSettings.belowBatteryThreshold(35, 100, 35));
        check(ShutdownSettings.belowBatteryThreshold(4, 10, 41));
        check(!ShutdownSettings.belowBatteryThreshold(4, 10, 40));
        check(!ShutdownSettings.belowBatteryThreshold(-1, 100, 35));
        check(!ShutdownSettings.belowBatteryThreshold(10, 0, 35));
        check(!ShutdownSettings.belowBatteryThreshold(101, 100, 35));
        check(ShutdownSettings.validBattery(5) && ShutdownSettings.validBattery(95));
        check(!ShutdownSettings.validBattery(4) && !ShutdownSettings.validBattery(96));
        check(ShutdownSettings.batteryOrDefault(0) == 35);
        check(ShutdownSettings.deadline(123, 0) == 0);
        check(!ShutdownSettings.timerExpired(1_000_000, 0));
        check(!ShutdownSettings.timerExpired(59, 60));
        check(ShutdownSettings.timerExpired(60, 60));
        check(ShutdownSettings.belowBatteryThreshold(34, 100, 35)
                && !ShutdownSettings.timerExpired(1_000_000, ShutdownSettings.deadline(123, 0)));
        System.out.println("All timer and battery checks passed");
    }
}
