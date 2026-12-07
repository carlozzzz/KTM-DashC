package it.antoniogiudice.ktm690dash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;

final class DashUpdates {
    static final String APK_TYPE = "application/vnd.android.package-archive";
    static final String FILE = "dashos-update.apk";
    private static final String REPO = "giudiceanto/KTM-Dash";
    private static final String API = "https://api.github.com/repos/" + REPO;
    private static final long MAX_APK = 50L * 1024 * 1024;
    private final Activity activity;
    private static final java.util.concurrent.ExecutorService IO =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private boolean busy;

    DashUpdates(Activity activity) { this.activity = activity; }

    void check() {
        if (!"it.antoniogiudice.ktm690dash".equals(activity.getPackageName())) {
            message("Build di sviluppo: per aggiornare l'app, ricompila e installa il tuo APK.");
            return;
        }
        if (busy) return;
        busy = true;
        AlertDialog progress = progress("Controllo aggiornamenti su GitHub…");
        IO.execute(() -> {
            try {
                PackageInfo installed = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
                Release release = latest(installed.versionName);
                done(progress, () -> {
                    if (release == null) message("Nessun aggiornamento disponibile.");
                    else new AlertDialog.Builder(activity).setTitle("DashOS " + release.version)
                            .setMessage("Vuoi scaricare l’aggiornamento? Installa solo a moto ferma.")
                            .setNegativeButton("Annulla", null)
                            .setPositiveButton("Scarica", (d, w) -> download(release)).show();
                });
            } catch (Exception e) {
                done(progress, () -> message("Impossibile controllare gli aggiornamenti. Verifica la connessione a Internet e riprova."));
            }
        });
    }

    private Release latest(String current) throws Exception {
        HttpsURLConnection c = connect(new URL(API + "/releases/latest"));
        try {
            int code = c.getResponseCode();
            if (code == 404) {
                HttpsURLConnection repo = connect(new URL(API));
                try {
                    if (repo.getResponseCode() == 200) return null;
                } finally { repo.disconnect(); }
            }
            if (code != 200) throw new IOException("GitHub " + code);
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) { copy(in, data, 1024 * 1024, null); }
            JSONObject json = new JSONObject(new String(data.toByteArray(), StandardCharsets.UTF_8));
            String tag = json.getString("tag_name");
            String version = tag.startsWith("v") ? tag.substring(1) : tag;
            if (json.optBoolean("draft") || json.optBoolean("prerelease") || !newer(version, current)) return null;
            JSONArray assets = json.getJSONArray("assets");
            String name = "KTMDashOS-" + version + ".apk";
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.getJSONObject(i);
                if (!name.equals(asset.optString("name"))) continue;
                String digest = asset.optString("digest");
                long size = asset.optLong("size");
                if (!digest.matches("sha256:[a-f0-9]{64}") || size <= 0 || size > MAX_APK) continue;
                URL url = new URL("https://github.com/" + REPO + "/releases/download/" + tag + "/" + name);
                return new Release(version, url, size, digest.substring(7));
            }
            return null;
        } finally { c.disconnect(); }
    }

    static boolean newer(String candidate, String installed) {
        if (candidate == null || installed == null ||
                !candidate.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}") ||
                !installed.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")) return false;
        String[] a = candidate.split("\\."), b = installed.split("\\.");
        for (int i = 0; i < 3; i++) {
            int cmp = Integer.compare(Integer.parseInt(a[i]), Integer.parseInt(b[i]));
            if (cmp != 0) return cmp > 0;
        }
        return false;
    }

    private void download(Release release) {
        if (busy) return;
        busy = true;
        AlertDialog progress = progress("Download e verifica dell’APK…");
        IO.execute(() -> {
            File apk = new File(activity.getCacheDir(), FILE);
            try {
                fetch(release, apk);
                PackageManager pm = activity.getPackageManager();
                PackageInfo expected = pm.getPackageInfo(activity.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                PackageInfo candidate = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (candidate == null || !expected.packageName.equals(candidate.packageName) ||
                        !release.version.equals(candidate.versionName) ||
                        candidate.getLongVersionCode() <= expected.getLongVersionCode() ||
                        expected.signingInfo == null || candidate.signingInfo == null ||
                        !Arrays.equals(expected.signingInfo.getApkContentsSigners(), candidate.signingInfo.getApkContentsSigners()))
                    throw new IOException("APK incompatibile");
                done(progress, this::offerInstall);
            } catch (Exception e) {
                apk.delete();
                done(progress, () -> message("APK non scaricato o non valido. Nessun aggiornamento è stato installato."));
            }
        });
    }

    private static void fetch(Release release, File apk) throws Exception {
        URL url = release.url;
        for (int i = 0; i < 5; i++) {
            String host = url.getHost();
            if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null ||
                    !(host.equals("github.com") || host.equals("release-assets.githubusercontent.com") ||
                        host.equals("objects.githubusercontent.com"))) throw new IOException("Host non autorizzato");
            HttpsURLConnection c = connect(url);
            try {
                int status = c.getResponseCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String target = c.getHeaderField("Location");
                    if (target == null) throw new IOException("Reindirizzamento non valido");
                    url = new URL(url, target);
                    continue;
                }
                if (status != 200) throw new IOException("Download " + status);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                long count;
                try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
                    count = copy(in, out, release.size, digest);
                }
                StringBuilder hex = new StringBuilder();
                for (byte x : digest.digest()) hex.append(Character.forDigit((x >>> 4) & 15, 16))
                        .append(Character.forDigit(x & 15, 16));
                if (count != release.size || !hex.toString().equals(release.sha)) throw new IOException("Digest non valido");
                return;
            } finally { c.disconnect(); }
        }
        throw new IOException("Troppi reindirizzamenti");
    }

    private static HttpsURLConnection connect(URL url) throws IOException {
        HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent", "KTM-DashOS-Update");
        if ("api.github.com".equals(url.getHost())) c.setRequestProperty("Accept", "application/vnd.github+json");
        return c;
    }

    private static long copy(InputStream in, OutputStream out, long limit, MessageDigest digest) throws IOException {
        byte[] buffer = new byte[16384];
        long count = 0;
        for (int n; (n = in.read(buffer)) != -1;) {
            count += n;
            if (count > limit) throw new IOException("File troppo grande");
            if (digest != null) digest.update(buffer, 0, n);
            out.write(buffer, 0, n);
        }
        return count;
    }

    private void offerInstall() {
        if (!activity.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(activity).setTitle("Autorizzazione Android")
                    .setMessage("Consenti l’installazione di app da DashOS nelle impostazioni di Android, poi ripeti il controllo.")
                    .setNegativeButton("Annulla", null)
                    .setPositiveButton("Impostazioni", (d, w) -> {
                        try {
                            activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName())));
                        } catch (android.content.ActivityNotFoundException e) { message("Impostazioni non disponibili."); }
                    }).show();
            return;
        }
        Uri uri = Uri.parse("content://" + activity.getPackageName() + ".update/" + FILE);
        Intent install = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, APK_TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { activity.startActivity(install); }
        catch (android.content.ActivityNotFoundException | SecurityException e) { message("Installatore Android non disponibile."); }
    }

    private AlertDialog progress(String text) {
        return new AlertDialog.Builder(activity).setTitle("Cerca aggiornamenti").setMessage(text)
                .setCancelable(false).show();
    }

    private void done(AlertDialog progress, Runnable next) {
        activity.runOnUiThread(() -> {
            busy = false;
            if (activity.isFinishing() || activity.isDestroyed()) return;
            progress.dismiss();
            next.run();
        });
    }

    private void message(String text) {
        new AlertDialog.Builder(activity).setTitle("Cerca aggiornamenti").setMessage(text)
                .setPositiveButton("OK", null).show();
    }

    private static final class Release {
        final String version, sha;
        final URL url;
        final long size;
        Release(String version, URL url, long size, String sha) {
            this.version = version; this.url = url; this.size = size; this.sha = sha;
        }
    }
}