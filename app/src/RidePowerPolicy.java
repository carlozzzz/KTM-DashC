package it.antoniogiudice.ktm690dash;

final class RidePowerPolicy {
    private RidePowerPolicy() {}

    static boolean keepObdInBackground(boolean dedicatedDash, boolean wired, boolean standby) {
        return dedicatedDash && wired && !standby;
    }

    static boolean keepScreenBright(boolean enabled, boolean dedicatedDash, boolean wired,
                                    boolean interactive) {
        return enabled && dedicatedDash && wired && interactive;
    }
}
