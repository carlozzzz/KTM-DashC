package it.antoniogiudice.ktm690dash;

final class CompactDash {
    static final int COOLANT = 0, BATTERY = 1, CLOCK = 2, TRIP = 3, THROTTLE = 4, AIR = 5, RPM = 6, LAMPS = 7;
    static final int COUNT = 8, ALL = (1 << COUNT) - 1;
    static final int DEFAULTS = ALL;
    static boolean focus(boolean enabled, int mask) { return enabled && mask == 0; }
    static boolean adaptive(boolean enabled, int mask) { return enabled && mask != ALL; }
    static int auxiliary(int mask, boolean retro) { return mask & ((1 << RPM) - 1) & ~(retro ? 1 << AIR : 0); }
    static int index(int mask, int field) { return Integer.bitCount(mask & ((1 << field) - 1)); }

    static boolean visible(int mask, int field) { return (mask & 1 << field) != 0; }
    static boolean demoButton(boolean global, boolean connected) { return global && !connected; }
}
