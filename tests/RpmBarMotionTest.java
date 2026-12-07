package it.antoniogiudice.ktm690dash;

public final class RpmBarMotionTest {
    private static void eq(double a, double b) {
        if (Math.abs(a - b) > 0.00001) throw new AssertionError(a + " != " + b);
    }
    public static void main(String[] args) {
        RpmBarMotion bar = new RpmBarMotion();
        eq(bar.valueAt(100), 0);
        bar.update(1776.0, 100);
        eq(bar.valueAt(100), 1776);
        bar.update(3657.0, 200);
        eq(bar.valueAt(200), 1776);
        eq(bar.valueAt(275), 2716.5);
        bar.update(3657.0, 280);
        eq(bar.valueAt(350), 3657);
        if (bar.moving(350)) throw new AssertionError("Animation still running");
        bar.update(1800.0, 400);
        double midway = bar.valueAt(475);
        eq(midway, 2728.5);
        bar.update(5100.0, 475);
        eq(bar.valueAt(475), midway);
        eq(bar.valueAt(625), 5100);
        bar.update(null, 626);
        eq(bar.valueAt(626), 0);
        if (bar.moving(626)) throw new AssertionError("Lost signal should clear immediately");
        bar.update(1720.0, 700);
        eq(bar.valueAt(700), 1720);
        System.out.println("RPM motion checks passed");
    }
}