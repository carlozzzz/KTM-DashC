package it.antoniogiudice.ktm690dash;

import static it.antoniogiudice.ktm690dash.Telemetry.Metric.MIL;

final class EngineLampTest {
    public static void main(String[] args) {
        Double milOff = Telemetry.obdValue(MIL, "41 01 00 04 68 00");
        Double milOn = Telemetry.obdValue(MIL, "41 01 80 04 68 00");
        check(true, Telemetry.engineLamp(true, 0.0, milOff));
        check(true, Telemetry.engineLamp(true, 0.0, null));
        check(false, Telemetry.engineLamp(true, 1500.0, milOff));
        check(true, Telemetry.engineLamp(true, 1500.0, milOn));
        check(true, Telemetry.engineLamp(true, null, milOn));
        check(null, Telemetry.engineLamp(true, null, milOff));
        check(null, Telemetry.engineLamp(true, 1500.0, null));
        check(null, Telemetry.engineLamp(false, 0.0, milOn));
        System.out.println("PASS: engine lamp");
    }

    private static void check(Boolean expected, Boolean actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
