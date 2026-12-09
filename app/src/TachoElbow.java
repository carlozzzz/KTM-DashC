package it.antoniogiudice.ktm690dash;

/** Tangent fillet: the centreline radius must exceed every ribbon offset. */
final class TachoElbow {
    static final double RADIUS = 34.0;
    final double inX, inY, outX, outY, cx, cy, startDegrees, sweepDegrees;
    TachoElbow(double ax, double ay, double bx, double by, double dx, double dy) {
        double i = Math.hypot(bx - ax, by - ay), o = Math.hypot(dx - bx, dy - by);
        double ux = (bx - ax) / i, uy = (by - ay) / i;
        double vx = (dx - bx) / o, vy = (dy - by) / o;
        double turn = Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
        double offset = RADIUS * Math.tan(Math.abs(turn) / 2);
        if (!(offset > 0) || offset >= Math.min(i, o))
            throw new IllegalArgumentException("Invalid tachometer elbow");
        inX = bx - offset * ux; inY = by - offset * uy;
        outX = bx + offset * vx; outY = by + offset * vy;
        double side = Math.signum(turn);
        cx = inX - side * RADIUS * uy; cy = inY + side * RADIUS * ux;
        startDegrees = Math.toDegrees(Math.atan2(inY - cy, inX - cx));
        sweepDegrees = Math.toDegrees(turn);
    }
}
