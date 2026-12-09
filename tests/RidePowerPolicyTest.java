package it.antoniogiudice.ktm690dash;

final class RidePowerPolicyTest {
    public static void main(String[] args) {
        for (int mask = 0; mask < 16; mask++) {
            boolean enabled = (mask & 1) != 0, home = (mask & 2) != 0;
            boolean wired = (mask & 4) != 0, screenOn = (mask & 8) != 0;
            if (RidePowerPolicy.keepScreenBright(enabled, home, wired, screenOn)
                    != (mask == 15)) throw new AssertionError("Wrong screen policy: " + mask);
            if (RidePowerPolicy.keepObdInBackground(home, wired, !enabled)
                    != ((mask & 7) == 7)) throw new AssertionError("Wrong OBD policy: " + mask);
        }
        System.out.println("PASS: screen and OBD only persist in the intended ride states");
    }
}
