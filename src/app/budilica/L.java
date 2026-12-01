package app.budilica;

import android.content.Context;
import android.os.Build;

import java.util.Locale;

/**
 * Prijevodi. Tekstovi su u res/values (engleski, zadano) i res/values-hr (hrvatski);
 * Android sam bira jezik prema postavkama mobitela (ili jeziku aplikacije na Androidu 13+).
 */
final class L {
    private L() {}

    @android.annotation.SuppressLint("StaticFieldLeak") // samo aplikacijski kontekst
    static Context app;

    static void init(Context c) {
        app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
    }

    static String t(int id) {
        return app.getString(id);
    }

    static String t(int id, Object... args) {
        return app.getString(id, args);
    }

    static String q(int pluralId, int n) {
        return app.getResources().getQuantityString(pluralId, n, n);
    }

    @SuppressWarnings("deprecation")
    static Locale locale() {
        if (app == null) return Locale.getDefault();
        if (Build.VERSION.SDK_INT >= 24) return app.getResources().getConfiguration().getLocales().get(0);
        return app.getResources().getConfiguration().locale;
    }
}
