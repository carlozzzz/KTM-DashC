package it.antoniogiudice.ktm690dash;

import android.graphics.Color;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Iterator;

final class ThemeProfile {
    static final int MAX_BYTES = 8192;
    static final ThemeProfile RELIEF = new ThemeProfile();
    final String name;
    final int background, panelTop, panelBottom, accent, gear, track;
    final boolean hook;
    final int speedX, rpmX, gearX, speedSize, gearSize, segments, lean;

    private ThemeProfile() {
        name = "Rilievo 3D";
        background = 0xff111417; panelTop = 0xff292f35; panelBottom = 0xff171a1e;
        accent = 0xffff8c43; gear = 0xffffa361; track = 0xff39434c;
        hook = true; speedX = 455; rpmX = 204; gearX = 779;
        speedSize = 141; gearSize = 94; segments = 36; lean = 12;
    }

    private ThemeProfile(JSONObject json) throws JSONException {
        keys(json, "schema", "name", "tachometer", "colors", "layout");
        if (number(json, "schema", 0, 0, 100) != 1) throw new JSONException("Versione del tema non supportata.");
        name = exactString(json, "name").trim();
        if (name.length() < 1 || name.length() > 32 || name.matches("(?s).*[\\p{Cc}\\p{Cf}].*"))
            throw new JSONException("Nome non valido.");
        String shape = json.has("tachometer") ? exactString(json, "tachometer") : "hook";
        if (!"hook".equals(shape) && !"straight".equals(shape)) throw new JSONException("Contagiri non valido.");
        hook = "hook".equals(shape);
        JSONObject c = json.has("colors") ? json.getJSONObject("colors") : new JSONObject();
        keys(c, "background", "panelTop", "panelBottom", "accent", "gear", "track");
        background = color(c, "background", RELIEF.background);
        panelTop = color(c, "panelTop", RELIEF.panelTop);
        panelBottom = color(c, "panelBottom", RELIEF.panelBottom);
        accent = color(c, "accent", RELIEF.accent);
        gear = color(c, "gear", RELIEF.gear);
        track = color(c, "track", RELIEF.track);
        // Keep the fixed labels and configurable critical callouts legible.
        if (contrast(0xffaab8c4, background) < 4.5 || contrast(0xffaab8c4, panelTop) < 4.5
                || contrast(0xffaab8c4, panelBottom) < 4.5 || contrast(accent, background) < 4.5
                || contrast(gear, panelTop) < 4.5 || contrast(gear, panelBottom) < 4.5)
            throw new JSONException("Contrasto insufficiente. Usa uno sfondo scuro e colori accesi più chiari.");
        JSONObject l = json.has("layout") ? json.getJSONObject("layout") : new JSONObject();
        keys(l, "speedX", "rpmX", "gearX", "speedSize", "gearSize", "segments", "lean");
        speedX = number(l, "speedX", RELIEF.speedX, 433, 477);
        rpmX = number(l, "rpmX", RELIEF.rpmX, 173, 228);
        gearX = number(l, "gearX", RELIEF.gearX, 744, 799);
        speedSize = number(l, "speedSize", RELIEF.speedSize, 105, 150);
        gearSize = number(l, "gearSize", RELIEF.gearSize, 70, 105);
        segments = number(l, "segments", RELIEF.segments, 24, 48);
        lean = number(l, "lean", RELIEF.lean, 5, 24);
    }

    static ThemeProfile parse(JSONObject json) throws JSONException {
        return new ThemeProfile(json);
    }

    static JSONObject decode(String text) throws JSONException {
        // Stream a strict, shallow set of objects. Arrays, duplicate keys, scripts,
        // nested structures and any trailing text are not part of this format.
        try (JsonReader in = new JsonReader(new StringReader(text))) {
            JSONObject out = object(in, 0);
            if (in.peek() != JsonToken.END_DOCUMENT) throw new JSONException("Dati oltre il tema.");
            return out;
        } catch (IOException | IllegalStateException | NumberFormatException bad) {
            throw new JSONException("Tema JSON non valido.");
        }
    }

    private static JSONObject object(JsonReader in, int depth) throws IOException, JSONException {
        JSONObject out = new JSONObject();
        in.beginObject();
        while (in.hasNext()) {
            String key = in.nextName();
            if (out.has(key)) throw new JSONException("Chiave duplicata.");
            switch (in.peek()) {
                case BEGIN_OBJECT:
                    if (depth != 0) throw new JSONException("Oggetto annidato.");
                    out.put(key, object(in, 1));
                    break;
                case STRING:
                    out.put(key, in.nextString());
                    break;
                case NUMBER:
                    String token = in.nextString();
                    if (!token.matches("-?(0|[1-9][0-9]*)")) throw new JSONException("Valore non intero.");
                    out.put(key, Integer.parseInt(token));
                    break;
                default:
                    throw new JSONException("Tipo JSON non valido per un tema.");
            }
        }
        in.endObject();
        return out;
    }

    private static String exactString(JSONObject o, String k) throws JSONException {
        Object value = o.get(k);
        if (!(value instanceof String)) throw new JSONException(k + ": testo richiesto.");
        return (String) value;
    }

    private static int number(JSONObject o, String k, int fallback, int min, int max) throws JSONException {
        if (!o.has(k)) return fallback;
        Object obj = o.get(k);
        if (!(obj instanceof Integer) && !(obj instanceof Long))
            throw new JSONException(k + ": numero intero richiesto.");
        long n = ((Number) obj).longValue();
        if (n < min || n > max) throw new JSONException(k + ": usa un valore da " + min + " a " + max + ".");
        return (int) n;
    }

    private static int color(JSONObject o, String k, int fallback) throws JSONException {
        if (!o.has(k)) return fallback;
        String s = exactString(o, k);
        if (!s.matches("#[0-9a-fA-F]{6}")) throw new JSONException(k + ": colore richiesto come #RRGGBB.");
        return Color.parseColor(s);
    }

    private static double contrast(int a, int b) {
        double aa = luminance(a) + .05, bb = luminance(b) + .05;
        return Math.max(aa, bb) / Math.min(aa, bb);
    }

    private static double luminance(int color) {
        return .2126 * linear((color >>> 16) & 255) + .7152 * linear((color >>> 8) & 255)
                + .0722 * linear(color & 255);
    }

    private static double linear(int c) {
        double x = c / 255.0;
        return x <= .04045 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4);
    }

    private static void keys(JSONObject o, String... allowed) throws JSONException {
        for (Iterator<String> it = o.keys(); it.hasNext();) {
            if (!Arrays.asList(allowed).contains(it.next())) throw new JSONException("Chiave del tema sconosciuta.");
        }
    }
}
