package it.antoniogiudice.ktm690dash;

final class RetroTripHoldTest {
    public static void main(String[] args) {
        RetroTripHold hold = new RetroTripHold();
        hold.start(4080);
        eq(5080, hold.nextTime());
        eq(0, hold.tick(5079));
        eq(1, hold.tick(5080));
        eq(0, hold.tick(5080));
        eq(6080, hold.nextTime());
        eq(2, hold.tick(6080));
        eq(7080, hold.nextTime());
        eq(0, hold.tick(7079));
        eq(3, hold.tick(7080));
        eq(-1, hold.nextTime());
        eq(0, hold.tick(7081));
        yes(!hold.release(7090), "long press must not click");

        hold.start(10000);
        eq(1, hold.tick(11000));
        yes(!hold.release(11500), "aborted reset must not switch Trip");
        hold.start(12000);
        yes(hold.release(12090), "ordinary tap retains normal Trip switch");
        eq(0, hold.tick(13000));
        eq(-1, hold.nextTime());

        hold.start(20000);
        eq(1, hold.tick(21000));
        hold.cancel();
        eq(0, hold.tick(23000));
        yes(!hold.release(23000), "drag/navigation cancel must not click");

        hold.start(30000);
        eq(2, hold.tick(32200)); // Do not bunch up two haptics when UI scheduling stalls.
        eq(3, hold.tick(33000));
        eq(0, hold.tick(34000));
        System.out.println("PASS: Retro trip timing, short tap, cancel and one-shot reset");
    }

    private static void eq(long expected, long value) {
        yes(value == expected, "expected " + expected + ", got " + value);
    }

    private static void yes(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
