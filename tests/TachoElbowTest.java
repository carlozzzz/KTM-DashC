package it.antoniogiudice.ktm690dash;

public final class TachoElbowTest {
    private static void same(double actual, double expected) {
        if (Math.abs(actual - expected) > 1e-8) throw new AssertionError(actual + " != " + expected);
    }
    public static void main(String[] args) {
        // Test the built-in layout and every lean accepted from theme imports.
        for (int lean = 5; lean <= 24; lean++) {
            TachoElbow e = new TachoElbow(132, 306, 81, 272, 83 + lean, 189);
            double a = Math.toRadians(e.startDegrees), b = Math.toRadians(e.startDegrees + e.sweepDegrees);
            same(e.inX, e.cx + TachoElbow.RADIUS * Math.cos(a));
            same(e.inY, e.cy + TachoElbow.RADIUS * Math.sin(a));
            same(e.outX, e.cx + TachoElbow.RADIUS * Math.cos(b));
            same(e.outY, e.cy + TachoElbow.RADIUS * Math.sin(b));
            double first = Math.atan2(272 - 306, 81 - 132), last = Math.atan2(189 - 272, 83 + lean - 81);
            same(Math.cos(first), -Math.sin(a)); same(Math.sin(first), Math.cos(a));
            same(Math.cos(last), -Math.sin(b)); same(Math.sin(last), Math.cos(b));
            if (TachoElbow.RADIUS - 21 < 10) throw new AssertionError("Inner rim would fold at the elbow");
            if (e.sweepDegrees < 45 || e.sweepDegrees > 85) throw new AssertionError("Hook has lost its elbow");
        }
        System.out.println("PASS: curved band offsets and tangent joins for all supported hooks");
    }
}
