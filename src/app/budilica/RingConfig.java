package app.budilica;

import android.content.Context;

/** Sve što ekran i servis trebaju znati o alarmu koji trenutno zvoni. */
final class RingConfig {
    String title = L.t(R.string.alarm), subtitle = "", sound = "zvono", uri = null;
    boolean vibrate = true, quiz = true, reminder = false;
    int difficulty = 0, tasks = 1;
    /** Nakon koliko minuta se alarm sam ugasi ako ga nitko ne ugasi; 0 = nikad. */
    int ringMinutes = 0;

    /** Ponuđena trajanja zvonjenja u minutama; 0 = dok ga ne ugasiš. */
    static final int[] DURATIONS = {0, 1, 5, 10, 15, 30};

    static String[] durationLabels() {
        String[] out = new String[DURATIONS.length];
        for (int i = 0; i < DURATIONS.length; i++) out[i] = DURATIONS[i] == 0 ? "\u221E" : String.valueOf(DURATIONS[i]);
        return out;
    }

    static int durationIndex(int minutes) {
        for (int i = 0; i < DURATIONS.length; i++) if (DURATIONS[i] == minutes) return i;
        return 0;
    }

    static String durationHint(int minutes) {
        return minutes <= 0 ? L.t(R.string.ring_for_ever_d) : L.t(R.string.ring_for_d, minutes);
    }

    static RingConfig fallback() {
        return new RingConfig();
    }

    static RingConfig load(Context c, String key) {
        if (key == null || key.length() < 3 || key.charAt(1) != ':') return null;
        int id;
        try {
            id = Integer.parseInt(key.substring(2));
        } catch (NumberFormatException e) {
            return null;
        }
        RingConfig r = new RingConfig();
        switch (key.charAt(0)) {
            case 'A': {
                Store.Alarm a = Store.alarm(c, id);
                if (a == null) return null;
                r.title = a.label.isEmpty() ? L.t(R.string.alarm) : a.label;
                r.subtitle = L.t(R.string.alarm_at, Ui.time(c, a.hour, a.minute));
                r.sound = a.sound;
                r.uri = "custom".equals(a.sound) ? a.soundUri : null;
                r.vibrate = a.vibrate;
                r.quiz = a.quiz;
                r.difficulty = a.difficulty;
                r.tasks = Math.max(1, a.tasks);
                r.ringMinutes = Math.max(0, a.ringMinutes);
                return r;
            }
            case 'R': {
                Store.Reminder m = Store.reminder(c, id);
                if (m == null) return null;
                r.title = m.title.isEmpty() ? L.t(R.string.reminder) : m.title;
                r.subtitle = m.note;
                r.sound = m.sound;
                r.quiz = false;
                r.reminder = true;
                return r;
            }
            case 'T':
                r.title = L.t(R.string.test_title);
                r.subtitle = L.t(R.string.test_subtitle);
                return r;
            default:
                return null;
        }
    }
}
