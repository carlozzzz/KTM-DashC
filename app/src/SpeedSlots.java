package it.antoniogiudice.ktm690dash;

final class SpeedSlots {
    private static final int[] POWERS = {100, 10, 1};
    private SpeedSlots() {}

    static int parse(String value) {
        if (value == null || value.isEmpty() || value.length() > 3) return -1;
        int parsed = 0;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch < '0' || ch > '9') return -1;
            parsed = parsed * 10 + ch - '0';
        }
        return parsed;
    }

    static int digit(int speed, int slot) { return speed / POWERS[slot] % 10; }
    static boolean active(int speed, int slot) { return slot == 2 || speed >= POWERS[slot]; }
}
