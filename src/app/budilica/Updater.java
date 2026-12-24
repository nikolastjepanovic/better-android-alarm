package app.budilica;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Ažuriranje s GitHuba. Aplikacija se spaja na internet SAMO kad korisnik u postavkama
 * dodirne "Provjeri ažuriranja": pita GitHub za najnovije izdanje, i ako je novije od
 * instalirane verzije, preuzme njegov APK i preda ga Androidovom instaleru.
 * Android uvijek traži potvrdu korisnika prije instalacije, a novu verziju prihvaća
 * samo ako je potpisana istim ključem kao instalirana.
 */
final class Updater {
    private Updater() {}

    static final String REPO = "nikolastjepanovic/better-android-alarm";
    static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    static final String ACTION_STATUS = "app.budilica.UPDATE_STATUS";

    static final class Release {
        String version = "", notes = "", apkUrl = null;
        long size = -1;
    }

    interface Progress {
        void on(int percent);
    }

    static String installedVersion(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    /** Najnovije izdanje s GitHuba ili null ako izdanja nema. Blokira: ne zvati na glavnoj niti. */
    static Release fetchLatest() throws Exception {
        HttpURLConnection con = open(API);
        con.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            int code = con.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new IOException("HTTP " + code);
            JSONObject o = new JSONObject(readAll(con.getInputStream()));
            Release r = new Release();
            r.version = o.optString("tag_name", "").replaceFirst("^[vV]", "").trim();
            r.notes = o.optString("body", "").trim();
            JSONArray assets = o.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name", "").toLowerCase(java.util.Locale.ROOT).endsWith(".apk")) {
                        r.apkUrl = a.optString("browser_download_url", null);
                        r.size = a.optLong("size", -1);
                        break;
                    }
                }
            }
            return r;
        } finally {
            con.disconnect();
        }
    }

    /** Uspoređuje verzije poput "1.0.10" i "1.0.2"; pozitivno ako je a novija. */
    static int compare(String a, String b) {
        String[] x = a.split("[^0-9]+"), y = b.split("[^0-9]+");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            long p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    private static long num(String s) {
        try {
            return s.isEmpty() ? 0 : Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static boolean isNewer(Release r, Context c) {
        return r != null && r.apkUrl != null && !r.version.isEmpty() && compare(r.version, installedVersion(c)) > 0;
    }

    /**
     * Preuzima APK izravno u Androidovu sesiju instalacije i predaje je sustavu.
     * Sustav zatim pokaže svoj ekran za potvrdu (vidi UpdateReceiver). Blokira.
     */
    static void downloadAndInstall(Context c, Release r, Progress progress) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        if (r.size > 0) params.setSize(r.size);
        int id = pi.createSession(params);
        PackageInstaller.Session s = pi.openSession(id);
        boolean committed = false;
        HttpURLConnection con = null;
        try {
            con = open(r.apkUrl);
            int code = con.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            long total = r.size > 0 ? r.size : con.getContentLength();
            InputStream in = con.getInputStream();
            OutputStream out = s.openWrite("base.apk", 0, total > 0 ? total : -1);
            byte[] buf = new byte[64 * 1024];
            long done = 0;
            int last = -1, n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    int pct = (int) Math.min(100, done * 100 / total);
                    if (pct != last) {
                        last = pct;
                        progress.on(pct);
                    }
                }
            }
            s.fsync(out);
            out.close();
            in.close();

            Intent status = new Intent(c, UpdateReceiver.class).setAction(ACTION_STATUS);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            // sustav dopisuje rezultat u intent, pa mora biti promjenjiv (Android 12+)
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pend = PendingIntent.getBroadcast(c, 77, status, flags);
            s.commit(pend.getIntentSender());
            committed = true;
        } finally {
            if (con != null) con.disconnect();
            if (!committed) {
                try {
                    s.abandon();
                } catch (Exception ignored) {
                }
            }
            s.close();
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15_000);
        con.setReadTimeout(30_000);
        con.setInstanceFollowRedirects(true); // GitHub preusmjerava preuzimanje na svoj CDN
        con.setRequestProperty("User-Agent", "BetterAlarm-Updater");
        return con;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close();
        return b.toString("UTF-8");
    }
}
