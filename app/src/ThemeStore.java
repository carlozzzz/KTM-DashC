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
            String selected = prefs(context).getString(SELECTED, CLASSIC);
            for (int i = 0; i < imports.length() && i < MAX_THEMES; i++) {
                try {
                    Entry entry = new Entry(imports.getJSONObject(i));
                    if (reserved(entry.profile.name)) continue;
                    int duplicate = -1;
                    for (int j = 0; j < out.size(); j++)
                        if (out.get(j).profile.name.equalsIgnoreCase(entry.profile.name)) { duplicate = j; break; }
                    if (duplicate < 0) out.add(entry);
                    else if (entry.id().equals(selected)) out.set(duplicate, entry);
                } catch (JSONException ignored) { /* old or malformed imported entry */ }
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

    private static ThemeProfile active(Context context) {
        String id = prefs(context).getString(SELECTED, CLASSIC);
        if (RELIEF.equals(id)) return ThemeProfile.RELIEF;
        if (RETRO.equals(id)) return ThemeProfile.RETRO7;
        for (Entry entry : read(context)) if (entry.id().equals(id)) return entry.profile;
        return ThemeProfile.CLASSIC;
    }

    static void show(Activity activity, DashboardView view) {
        List<Entry> saved = read(activity);
        List<String> options = new ArrayList<>();
        options.add("Classico"); options.add("Rilievo 3D"); options.add("Retro 7");
        String current = prefs(activity).getString(SELECTED, CLASSIC);
        int selected = RELIEF.equals(current) ? 1 : (RETRO.equals(current) ? 2 : 0);
        for (Entry e : saved) {
            if (e.id().equals(current)) selected = options.size();
            options.add(e.profile.name + " (personale)");
        }
        new AlertDialog.Builder(activity).setTitle("Tema cruscotto")
                .setSingleChoiceItems(options.toArray(new String[0]), selected, (picker, index) -> {
                    String id = index == 0 ? CLASSIC : index == 1 ? RELIEF : index == 2 ? RETRO : saved.get(index - 3).id();
                    prefs(activity).edit().putString(SELECTED, id).apply();
                    load(activity, view);
                    if (index != 0 && !view.supportsReliefTheme())
                        notify(activity, "Il tema si applica al cruscotto in orizzontale.");
                })
                .setNeutralButton("Gestisci temi", (picker, which) -> manage(activity, view))
                .setNegativeButton("Personalizza colori", (picker, which) -> {
                    ThemeProfile base = active(activity);
                    ThemeColorEditor.show(activity, base, (name, palette, done) ->
                            saveEdited(activity, view, base, name, palette, () -> {
                                done.run();
                                show(activity, view);
                            }));
                })
                .setPositiveButton("Chiudi", null).show();
    }

    private static void manage(Activity activity, DashboardView view) {
        new AlertDialog.Builder(activity).setTitle("Gestisci temi")
                .setItems(new String[] {"Importa tema", "Elimina tema salvato"}, (d, choice) -> {
                    if (choice == 0) open(activity);
                    else chooseToDelete(activity, view);
                })
                .setNegativeButton("Indietro", (d, w) -> show(activity, view)).show();
    }

    private static void chooseToDelete(Activity activity, DashboardView view) {
        List<Entry> saved = read(activity);
        if (saved.isEmpty()) {
            notify(activity, "Non ci sono temi personali da eliminare.");
            show(activity, view);
            return;
        }
        String[] names = new String[saved.size()];
        for (int i = 0; i < saved.size(); i++) names[i] = saved.get(i).profile.name;
        new AlertDialog.Builder(activity).setTitle("Elimina tema salvato")
                .setItems(names, (d, which) -> {
                    Entry entry = saved.get(which);
                    new AlertDialog.Builder(activity).setTitle("Eliminare il tema?")
                            .setMessage("Il tema «" + entry.profile.name + "» verr\u00e0 eliminato.")
                            .setNegativeButton("Annulla", (q, w) -> chooseToDelete(activity, view))
                            .setPositiveButton("Elimina", (q, w) -> {
                                List<Entry> updated = read(activity);
                                updated.removeIf(e -> e.id().equals(entry.id()));
                                String selected = prefs(activity).getString(SELECTED, CLASSIC);
                                persist(activity, view, updated, entry.id().equals(selected) ? CLASSIC : selected);
                                show(activity, view);
                            }).show();
                })
                .setNegativeButton("Indietro", (d, w) -> manage(activity, view)).show();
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
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) {
            show(activity, view);
            return true;
        }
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
                                     String name, int[] palette, Runnable done) {
        try {
            Entry entry = new Entry(base.asJson(name.trim(), palette));
            return saveEntry(activity, view, entry, "Tema salvato", done);
        } catch (JSONException invalid) { return invalid.getMessage(); }
    }

    private static boolean reserved(String name) {
        return name.equalsIgnoreCase(ThemeProfile.CLASSIC.name)
                || name.equalsIgnoreCase(ThemeProfile.RELIEF.name)
                || name.equalsIgnoreCase(ThemeProfile.RETRO7.name);
    }

    private static void store(Activity activity, DashboardView view, Entry entry) {
        String error = saveEntry(activity, view, entry, "Tema importato", () -> show(activity, view));
        if (error != null) { notify(activity, error); show(activity, view); }
    }

    private static String saveEntry(Activity activity, DashboardView view, Entry entry,
                                    String success, Runnable done) {
        if (reserved(entry.profile.name)) return "Scegli un nome diverso dai temi integrati.";
        List<Entry> saved = read(activity);
        for (int i = 0; i < saved.size(); i++) {
            Entry other = saved.get(i);
            if (!other.profile.name.equalsIgnoreCase(entry.profile.name)) continue;
            final int replace = i;
            new AlertDialog.Builder(activity).setTitle("Sovrascrivere il tema?")
                    .setMessage("Esiste gi\u00e0 «" + other.profile.name + "». Vuoi sostituirlo?")
                    .setNegativeButton("Annulla", (d, w) -> {
                        if ("Tema importato".equals(success)) show(activity, view);
                    })
                    .setPositiveButton("Sovrascrivi", (d, w) -> {
                        saved.set(replace, entry);
                        persist(activity, view, saved, entry.id());
                        notify(activity, success + ": " + entry.profile.name);
                        done.run();
                    }).show();
            return null;
        }
        if (saved.size() >= MAX_THEMES) return "Hai raggiunto il limite di 8 temi personali.";
        saved.add(entry);
        persist(activity, view, saved, entry.id());
        notify(activity, success + ": " + entry.profile.name);
        done.run();
        return null;
    }

    private static JSONArray pack(List<Entry> saved) {
        JSONArray array = new JSONArray();
        for (Entry e : saved) array.put(e.json);
        return array;
    }

    private static void persist(Activity activity, DashboardView view, List<Entry> saved, String selected) {
        prefs(activity).edit().putString(IMPORTS, pack(saved).toString()).putString(SELECTED, selected).apply();
        load(activity, view);
    }

    static final class Snapshot {
        private final String selected;
        private final JSONArray imports;

        private Snapshot(String selected, JSONArray imports) {
            this.selected = selected;
            this.imports = imports;
        }

        JSONObject encode() throws JSONException {
            return new JSONObject().put(SELECTED, selected).put(IMPORTS, imports);
        }

        static Snapshot decode(JSONObject json) throws JSONException {
            Object value = json.get(SELECTED);
            if (!(value instanceof String)) throw new JSONException("Invalid selected theme");
            String selected = (String) value;
            boolean found = CLASSIC.equals(selected) || RELIEF.equals(selected) || RETRO.equals(selected);
            JSONArray raw = json.getJSONArray(IMPORTS), safe = new JSONArray();
            if (raw.length() > MAX_THEMES) throw new JSONException("Too many themes");
            List<String> names = new ArrayList<>();
            for (int i = 0; i < raw.length(); i++) {
                Entry e = new Entry(raw.getJSONObject(i));
                if (reserved(e.profile.name)) throw new JSONException("Reserved theme");
                for (String name : names) if (name.equalsIgnoreCase(e.profile.name))
                    throw new JSONException("Duplicate theme");
                names.add(e.profile.name);
                safe.put(e.profile.asJson(e.profile.name, e.profile.palette()));
                if (e.id().equals(selected)) found = true;
            }
            if (!found) throw new JSONException("Unknown selected theme");
            return new Snapshot(selected, safe);
        }
    }

    static Snapshot snapshot(Context context) {
        List<Entry> saved = read(context);
        String selected = prefs(context).getString(SELECTED, CLASSIC);
        if (!CLASSIC.equals(selected) && !RELIEF.equals(selected) && !RETRO.equals(selected)) {
            boolean found = false;
            for (Entry entry : saved) if (entry.id().equals(selected)) found = true;
            if (!found) selected = CLASSIC;
        }
        return new Snapshot(selected, pack(saved));
    }

    static boolean restore(Context context, Snapshot snapshot) {
        return prefs(context).edit().putString(IMPORTS, snapshot.imports.toString())
                .putString(SELECTED, snapshot.selected).commit();
    }

    private static void notify(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }
}
