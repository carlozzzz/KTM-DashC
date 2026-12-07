package it.antoniogiudice.ktm690dash;

import java.util.ArrayList;
import java.util.Map;

final class OpenAppCycle {
    static final String DASH = "it.antoniogiudice.ktm690dash";
    static final String MAPS = "com.google.android.apps.maps";
    static final String OSM = "net.osmand";
    private static final String[] ORDER = { DASH, OSM, MAPS };

    static String slot(String pkg) {
        return "net.osmand.plus".equals(pkg) ? OSM : pkg;
    }

    static int next(Map<String, Integer> existing, String current) {
        ArrayList<String> active = new ArrayList<>();
        for (String p : ORDER) if (existing.containsKey(p)) active.add(p);
        if (active.size() < 2) return -1;
        int from = active.indexOf(slot(current));
        return existing.get(active.get((from + 1) % active.size()));
    }
}

