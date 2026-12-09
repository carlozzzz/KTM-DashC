package it.antoniogiudice.ktm690dash;

import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

final class StatsBackup {
    private static final String FORMAT = "ktm-dashos-stats";
    private static final int LIMIT = 128 * 1024;
    private static final String FULL_FORMAT = "ktm-dashos-backup";
    final double trip1, trip2;
    final int selected;
    final RideStats last, total;
    final ThemeStore.Snapshot themes;
    final PollIntervals intervals;
    final int lamps;

    boolean full() { return themes != null; }

    StatsBackup withSettings(ThemeStore.Snapshot themes, PollIntervals intervals, int lamps) {
        return new StatsBackup(trip1, trip2, selected, last, total, themes, intervals, lamps);
    }

    private StatsBackup(double trip1, double trip2, int selected, RideStats last, RideStats total,
                        ThemeStore.Snapshot themes, PollIntervals intervals, int lamps) {
        this.trip1 = trip1;
        this.trip2 = trip2;
        this.selected = selected;
        this.last = last;
        this.total = total;
        this.themes = themes;
        this.intervals = intervals;
        this.lamps = lamps;
    }

    StatsBackup(double trip1, double trip2, int selected, RideStats last, RideStats total) {
        this(trip1, trip2, selected, last, total, null, null, 0);
    }

    private static JSONObject pack(RideStats value) throws JSONException {
        return new JSONObject().put("km", value.kilometres).put("durationMs", value.durationMs)
                .put("maxKmh", value.topSpeed);
    }

    String encode() throws JSONException {
        JSONObject root = new JSONObject().put("format", full() ? FULL_FORMAT : FORMAT)
                .put("version", 1).put("trip1Km", trip1).put("trip2Km", trip2)
                .put("selectedTrip", selected + 1).put("lastRide", pack(last)).put("total", pack(total));
        if (full()) {
            JSONObject periods = new JSONObject();
            for (Telemetry.Metric m : Telemetry.Metric.values()) periods.put(m.name(), intervals.get(m));
            root.put("themes", themes.encode()).put("spie", new JSONObject()
                    .put("warningLamps", lamps).put("pollIntervalsMs", periods));
        }
        return root.toString(2);
    }

    private static double number(JSONObject value, String key) throws JSONException {
        Object raw = value.get(key);
        if (!(raw instanceof Number)) throw new JSONException(key);
        double n = ((Number) raw).doubleValue();
        if (!Double.isFinite(n) || n < 0) throw new JSONException(key);
        return n;
    }

    private static long integer(JSONObject value, String key) throws JSONException {
        Object raw = value.get(key);
        if (!(raw instanceof Integer || raw instanceof Long)) throw new JSONException(key);
        long n = ((Number) raw).longValue();
        if (n < 0) throw new JSONException(key);
        return n;
    }

    private static RideStats unpack(JSONObject value) throws JSONException {
        double km = number(value, "km"), max = number(value, "maxKmh");
        long ms = integer(value, "durationMs");
        if ((ms == 0 || max == 0) && (km != 0 || ms != 0 || max != 0))
            throw new JSONException("Invalid ride");
        return new RideStats(km, ms, max);
    }

    static StatsBackup decode(String raw) throws JSONException {
        org.json.JSONTokener tokener = new org.json.JSONTokener(raw);
        Object root = tokener.nextValue();
        if (!(root instanceof JSONObject) || tokener.nextClean() != 0) throw new JSONException("Invalid document");
        JSONObject value = (JSONObject) root;
        Object format = value.get("format");
        boolean full = FULL_FORMAT.equals(format);
        if ((!full && !FORMAT.equals(format)) || integer(value, "version") != 1)
            throw new JSONException("Unsupported backup");
        long trip = integer(value, "selectedTrip");
        if (trip != 1 && trip != 2) throw new JSONException("Invalid trip");
        RideStats last = unpack(value.getJSONObject("lastRide"));
        RideStats total = unpack(value.getJSONObject("total"));
        if (last.kilometres > total.kilometres || last.durationMs > total.durationMs
                || last.topSpeed > total.topSpeed) throw new JSONException("Invalid totals");
        StatsBackup stats = new StatsBackup(number(value, "trip1Km"), number(value, "trip2Km"),
                (int) trip - 1, last, total);
        if (!full) return stats;
        ThemeStore.Snapshot themes = ThemeStore.Snapshot.decode(value.getJSONObject("themes"));
        JSONObject settings = value.getJSONObject("spie");
        long lamps = integer(settings, "warningLamps");
        if (lamps > (WarningLamps.ENGINE | WarningLamps.SIDESTAND | WarningLamps.FUEL))
            throw new JSONException("Invalid warning lamps");
        JSONObject periods = settings.getJSONObject("pollIntervalsMs");
        PollIntervals intervals = PollIntervals.DEFAULTS;
        for (Telemetry.Metric m : Telemetry.Metric.values()) {
            long interval = integer(periods, m.name());
            if (!PollIntervals.isValid(m, interval)) throw new JSONException("Invalid interval: " + m);
            intervals = intervals.with(m, interval);
        }
        return stats.withSettings(themes, intervals, (int) lamps);
    }

    void write(ContentResolver resolver, Uri uri) throws IOException, JSONException {
        byte[] bytes = encode().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("No output stream");
            out.write(bytes);
        }
    }

    static StatsBackup read(ContentResolver resolver, Uri uri) throws IOException, JSONException {
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("No input stream");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buf = new byte[2048];
            int n;
            while ((n = in.read(buf)) != -1) {
                if (bytes.size() + n > LIMIT) throw new IOException("Backup too large");
                bytes.write(buf, 0, n);
            }
            return decode(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    void store(SharedPreferences.Editor editor, RideHistory history) {
        editor.putLong("trip", Double.doubleToLongBits(trip1))
                .putLong("trip_2", Double.doubleToLongBits(trip2))
                .putInt("selected_trip", selected);
        history.restore(editor, last, total);
        if (full()) {
            editor.putInt("warning_lamps", lamps);
            for (Telemetry.Metric m : Telemetry.Metric.values())
                editor.putLong("poll_ms_" + m.name(), intervals.get(m));
        }
    }
}
