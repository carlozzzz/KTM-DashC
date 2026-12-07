package it.antoniogiudice.ktm690dash;

final class GearMotion {
    private static final long DURATION_MS = 220;
    private static final double X1 = .22, Y1 = .72, X2 = .24, Y2 = 1;
    private String previous = "-", current = "-";
    private long started;
    private int direction;

    static int direction(String from, String to) {
        if (from.equals(to) || !valid(from) || !valid(to)) return 0;
        if ("N".equals(from)) return "1".equals(to) ? -1 : 1;
        if ("N".equals(to)) return "1".equals(from) ? 1 : -1;
        return to.charAt(0) > from.charAt(0) ? 1 : -1;
    }

    private static boolean valid(String value) {
        return "N".equals(value) || (value.length() == 1 && value.charAt(0) >= '1' && value.charAt(0) <= '6');
    }

    void update(String next, long now) {
        if (next.equals(current)) return;
        previous = current;
        direction = direction(current, next);
        current = next;
        started = now;
    }

    String previous() { return previous; }
    int direction() { return direction; }
    boolean moving(long now) { return direction != 0 && now - started < DURATION_MS; }

    float amount(long now) {
        if (!moving(now)) return 1f;
        double time = Math.max(0, now - started) / (double) DURATION_MS;
        if (time == 0) return 0;
        double lo = 0, hi = 1;
        for (int i = 0; i < 10; i++) {
            double mid = (lo + hi) / 2;
            if (bezier(mid, X1, X2) < time) lo = mid; else hi = mid;
        }
        return (float) bezier((lo + hi) / 2, Y1, Y2);
    }

    private static double bezier(double t, double a, double b) {
        double s = 1 - t;
        return 3 * s * s * t * a + 3 * s * t * t * b + t * t * t;
    }
}