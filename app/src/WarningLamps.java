package it.antoniogiudice.ktm690dash;

final class WarningLamps {
    static final int ENGINE = 1, SIDESTAND = 2, FUEL = 4;
    static final int DEFAULTS = ENGINE | FUEL;
    private WarningLamps() {}
    static boolean enabled(int mask, int lamp) { return (mask & lamp) != 0; }
}
