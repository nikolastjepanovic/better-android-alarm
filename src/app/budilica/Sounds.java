package app.budilica;

import android.content.Context;
import android.net.Uri;

final class Sounds {
    private Sounds() {}

    static final String[] IDS = {"zvono", "mehanicka", "bip", "marimba", "jutro", "puls",
            // 1.0.2: glasni, prodorni tonovi
            "sirena", "digitalni", "protupozarni", "piezo", "elektricno",
            "ubrzani", "radar", "zvizdaljka", "dvoton", "zujalica"};
    private static final int[] NAME_IDS = {R.string.sound_zvono, R.string.sound_mehanicka, R.string.sound_bip,
            R.string.sound_marimba, R.string.sound_jutro, R.string.sound_puls,
            R.string.sound_sirena, R.string.sound_digitalni, R.string.sound_protupozarni, R.string.sound_piezo,
            R.string.sound_elektricno, R.string.sound_ubrzani, R.string.sound_radar, R.string.sound_zvizdaljka,
            R.string.sound_dvoton, R.string.sound_zujalica};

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
            case "sirena": return R.raw.sirena;
            case "digitalni": return R.raw.digitalni;
            case "protupozarni": return R.raw.protupozarni;
            case "piezo": return R.raw.piezo;
            case "elektricno": return R.raw.elektricno;
            case "ubrzani": return R.raw.ubrzani;
            case "radar": return R.raw.radar;
            case "zvizdaljka": return R.raw.zvizdaljka;
            case "dvoton": return R.raw.dvoton;
            case "zujalica": return R.raw.zujalica;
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
