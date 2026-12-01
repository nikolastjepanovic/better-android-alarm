package app.budilica;

import android.content.Context;
import android.net.Uri;

final class Sounds {
    private Sounds() {}

    static final String[] IDS = {"zvono", "mehanicka", "bip", "marimba", "jutro", "puls"};
    private static final int[] NAME_IDS = {R.string.sound_zvono, R.string.sound_mehanicka, R.string.sound_bip,
            R.string.sound_marimba, R.string.sound_jutro, R.string.sound_puls};

    static String nameAt(int i) {
        return L.t(NAME_IDS[i]);
    }

    static int res(String id) {
        if (id == null) return R.raw.zvono;
        switch (id) {
            case "mehanicka": return R.raw.mehanicka;
            case "bip": return R.raw.bip;
            case "marimba": return R.raw.marimba;
            case "jutro": return R.raw.jutro;
            case "puls": return R.raw.puls;
            default: return R.raw.zvono;
        }
    }

    static String name(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return nameAt(i);
        return nameAt(0);
    }

    static Uri uri(Context c, String id) {
        return Uri.parse("android.resource://" + c.getPackageName() + "/" + res(id));
    }
}
