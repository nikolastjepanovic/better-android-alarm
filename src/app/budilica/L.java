package app.budilica;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

/**
 * Prijevodi. Tekstovi su u res/values (engleski, zadano) i res/values-hr (hrvatski).
 * Jezik bira korisnik u aplikaciji (Postavke → Jezik); dok ga ne promijeni, aplikacija je
 * na engleskom bez obzira na jezik mobitela.
 */
final class L {
    private L() {}

    /** Podržani jezici, redom kako su prikazani u postavkama. */
    static final String[] LANGS = {"en", "hr"};
    static final String[] LANG_NAMES = {"English", "Hrvatski"};

    @android.annotation.SuppressLint("StaticFieldLeak") // samo aplikacijski kontekst
    static Context app;

    static void init(Context c) {
        Context a = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        app = wrap(a);
    }

    /** Kontekst čiji su tekstovi na jeziku odabranom u aplikaciji. */
    static Context wrap(Context base) {
        Locale loc = new Locale(Store.getLang(base));
        Locale.setDefault(loc);
        Configuration delta = new Configuration();
        delta.fontScale = 0; // na starim Androidima konstruktor postavlja 1 i pregazio bi korisnikovu veličinu slova
        delta.setLocale(loc);
        if (Build.VERSION.SDK_INT >= 24) delta.setLocales(new LocaleList(loc));
        return base.createConfigurationContext(delta);
    }

    static int langIndex(Context c) {
        String cur = Store.getLang(c);
        for (int i = 0; i < LANGS.length; i++) if (LANGS[i].equals(cur)) return i;
        return 0;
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
