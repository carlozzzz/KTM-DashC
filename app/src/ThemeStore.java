package it.antoniogiudice.ktm690dash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class ThemeStore {
    private static final String PREFS = "dash_themes", IMPORTS = "imports", SELECTED = "selected";
    private static final String CLASSIC = "classic", RELIEF = "relief", RETRO = "retro7";
    private static final int REQUEST_IMPORT_THEME = 6830, MAX_THEMES = 8;

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static final class Entry {
        final JSONObject json;
        final ThemeProfile profile;
        Entry(JSONObject json) throws JSONException {
            this.json = json;
            profile = ThemeProfile.parse(json);
        }
        String id() { return "custom:" + profile.name; }
    }

    private static List<Entry> read(Context context) {
        List<Entry> out = new ArrayList<>();
        try {
            JSONArray imports = new JSONArray(prefs(context).getString(IMPORTS, "[]"));
            for (int i = 0; i < imports.length() && i < MAX_THEMES; i++) {
                try { out.add(new Entry(imports.getJSONObject(i))); }
                catch (JSONException ignored) { /* old or malformed imported entry */ }
            }
        } catch (JSONException ignored) { /* keep built-in themes available */ }
        return out;
    }

    static void load(Activity activity, DashboardView view) {
        String id = prefs(activity).getString(SELECTED, CLASSIC);
        if (RELIEF.equals(id)) { view.setThemeProfile(ThemeProfile.RELIEF); return; }
        if (RETRO.equals(id)) { view.setThemeProfile(ThemeProfile.RETRO7); return; }
        if (!CLASSIC.equals(id)) for (Entry entry : read(activity)) {
            if (entry.id().equals(id)) { view.setThemeProfile(entry.profile); return; }
        }
        view.setThemeProfile(null);
    }

    static void show(Activity activity, DashboardView view) {
        List<Entry> saved = read(activity);
        List<String> options = new ArrayList<>();
        options.add("Classico"); options.add("Rilievo 3D"); options.add("Retro 7");
        String current = prefs(activity).getString(SELECTED, CLASSIC);
        int selected = RELIEF.equals(current) ? 1 : (RETRO.equals(current) ? 2 : 0);
        ThemeProfile base = selected == 1 ? ThemeProfile.RELIEF : (selected == 2 ? ThemeProfile.RETRO7 : ThemeProfile.CLASSIC);
        for (Entry e : saved) {
            if (e.id().equals(current)) { selected = options.size(); base = e.profile; }
            options.add(e.profile.name + " (personale)");
        }
        final ThemeProfile editorBase = base;
        new AlertDialog.Builder(activity).setTitle("Tema cruscotto")
                .setSingleChoiceItems(options.toArray(new String[0]), selected, (picker, index) -> {
                    String id = index == 0 ? CLASSIC : index == 1 ? RELIEF : index == 2 ? RETRO : saved.get(index - 3).id();
                    prefs(activity).edit().putString(SELECTED, id).apply();
                    load(activity, view);
                    if (index != 0 && !view.supportsReliefTheme())
                        notify(activity, "Il tema si applica al cruscotto in orizzontale.");
                    picker.dismiss();
                })
                .setNeutralButton("Importa tema", (picker, which) -> open(activity))
                .setNegativeButton("Personalizza colori", (picker, which) ->
                        ThemeColorEditor.show(activity, editorBase, (name, palette) ->
                                saveEdited(activity, view, editorBase, name, palette)))
                .setPositiveButton("Chiudi", null).show();
    }

    private static void open(Activity activity) {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        // File providers sometimes advertise JSON as text/plain or application/octet-stream.
        picker.setType("*/*");
        try { activity.startActivityForResult(picker, REQUEST_IMPORT_THEME); }
        catch (android.content.ActivityNotFoundException e) {
            notify(activity, "Nessun gestore documenti disponibile.");
        }
    }

    static boolean onActivityResult(Activity activity, DashboardView view, int request, int result, Intent data) {
        if (request != REQUEST_IMPORT_THEME) return false;
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) return true;
        Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) {
            notify(activity, "Seleziona un file JSON dal gestore documenti.");
            return true;
        }
        new Thread(() -> {
            try {
                Entry entry = new Entry(ThemeProfile.decode(readBounded(activity, uri)));
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) store(activity, view, entry);
                });
            } catch (IOException | JSONException | SecurityException e) {
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed())
                        new AlertDialog.Builder(activity).setTitle("Tema non importato")
                                .setMessage(e instanceof JSONException ? "File JSON non valido o incompatibile. "
                                        + "Controlla il formato del tema." : "Non riesco a leggere il file JSON (massimo 8 KB).")
                                .setPositiveButton("OK", null).show();
                });
            }
        }, "DashThemeImport").start();
        return true;
    }

    private static String readBounded(Context context, Uri uri) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (in == null) throw new IOException("missing");
            byte[] chunk = new byte[1024];
            for (int n; (n = in.read(chunk)) != -1;) {
                if (out.size() + n > ThemeProfile.MAX_BYTES) throw new IOException("too large");
                out.write(chunk, 0, n);
            }
            byte[] bytes = out.toByteArray();
            int bom = bytes.length >= 3 && (bytes[0] & 255) == 239 && (bytes[1] & 255) == 187
                    && (bytes[2] & 255) == 191 ? 3 : 0;
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, bom, bytes.length - bom)).toString();
        }
    }

    private static String saveEdited(Activity activity, DashboardView view, ThemeProfile base,
                                     String name, int[] palette) {
        try {
            Entry entry = new Entry(base.asJson(name.trim(), palette));
            List<Entry> saved = read(activity);
            if (reserved(entry.profile.name)) return "Scegli un nome diverso dai temi integrati.";
            for (Entry other : saved) if (other.profile.name.equalsIgnoreCase(entry.profile.name))
                return "Nome gi\u00e0 in uso. Scegli un nome diverso.";
            if (saved.size() >= MAX_THEMES) return "Hai raggiunto il limite di 8 temi personali.";
            persist(activity, view, saved, entry);
            notify(activity, "Tema salvato: " + entry.profile.name);
            return null;
        } catch (JSONException invalid) { return invalid.getMessage(); }
    }

    private static boolean reserved(String name) {
        return name.equalsIgnoreCase(ThemeProfile.CLASSIC.name)
                || name.equalsIgnoreCase(ThemeProfile.RELIEF.name)
                || name.equalsIgnoreCase(ThemeProfile.RETRO7.name);
    }

    private static void store(Activity activity, DashboardView view, Entry entry) {
        if (reserved(entry.profile.name)) { notify(activity, "Il nome appartiene a un tema integrato."); return; }
        List<Entry> saved = read(activity);
        saved.removeIf(e -> e.id().equals(entry.id()));
        if (saved.size() >= MAX_THEMES) {
            notify(activity, "Limite di 8 temi. Usa il nome di un tema importato per sostituirlo.");
            return;
        }
        persist(activity, view, saved, entry);
        notify(activity, view.supportsReliefTheme() ? "Tema importato: " + entry.profile.name
                : "Tema importato. Si applica al cruscotto in orizzontale.");
    }

    private static void persist(Activity activity, DashboardView view, List<Entry> saved, Entry entry) {
        saved.add(entry);
        JSONArray array = new JSONArray();
        for (Entry e : saved) array.put(e.json);
        prefs(activity).edit().putString(IMPORTS, array.toString()).putString(SELECTED, entry.id()).apply();
        load(activity, view);
    }

    private static void notify(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }
}
