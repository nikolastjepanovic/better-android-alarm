package app.budilica;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;

import java.util.Calendar;
import java.util.List;

final class Scheduler {
    private Scheduler() {}

    static final String ACTION_FIRE = "app.budilica.FIRE";
    static final String ACTION_RESUME = "app.budilica.RESUME";

    private static int reqCode(String kind, int id) {
        if ("A".equals(kind)) return id * 3;
        if ("R".equals(kind)) return id * 3 + 1;
        return id * 3 + 2;
    }

    static PendingIntent firePi(Context c, String kind, int id, int flags) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_FIRE)
                .putExtra("kind", kind).putExtra("id", id);
        return PendingIntent.getBroadcast(c, reqCode(kind, id), i, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void cancel(Context c, String kind, int id) {
        PendingIntent pi = firePi(c, kind, id, PendingIntent.FLAG_NO_CREATE);
        if (pi != null) {
            am(c).cancel(pi);
            pi.cancel();
        }
    }

    private static AlarmManager am(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < 31 || am(c).canScheduleExactAlarms();
    }

    /** "Budilica" alarm: najpouzdanija vrsta, radi i u Doze načinu. */
    private static void setClock(Context c, long t, PendingIntent pi) {
        AlarmManager am = am(c);
        try {
            if (canExact(c)) {
                Intent show = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent showPi = PendingIntent.getActivity(c, 0, show,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, showPi), pi);
                return;
            }
        } catch (SecurityException ignored) {
        }
        inexact(am, t, pi);
    }

    private static void setExact(Context c, long t, PendingIntent pi) {
        AlarmManager am = am(c);
        try {
            if (canExact(c)) {
                if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
                else am.setExact(AlarmManager.RTC_WAKEUP, t, pi);
                return;
            }
        } catch (SecurityException ignored) {
        }
        inexact(am, t, pi);
    }

    private static void inexact(AlarmManager am, long t, PendingIntent pi) {
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        else am.set(AlarmManager.RTC_WAKEUP, t, pi);
    }

    /** Dan u tjednu kao indeks 0 = ponedjeljak ... 6 = nedjelja. */
    static int dayIndex(int calendarDow) {
        return (calendarDow + 5) % 7;
    }

    static long nextAlarmTime(Store.Alarm a, long base) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(base);
        for (int i = 0; i < 9; i++) {
            if (i > 0) cal.add(Calendar.DAY_OF_MONTH, 1);
            cal.set(Calendar.HOUR_OF_DAY, a.hour);
            cal.set(Calendar.MINUTE, a.minute);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long t = cal.getTimeInMillis();
            if (t <= base) continue;
            if (a.days == 0) return t;
            int idx = dayIndex(cal.get(Calendar.DAY_OF_WEEK));
            if ((a.days & (1 << idx)) != 0) return t;
        }
        return base + 24L * 3600 * 1000; // ne bi se smjelo dogoditi
    }

    /** Alarm/podsjetnik koji je trebao zvoniti prije manje od ovoliko, a nije, okida se odmah. */
    static final long OVERDUE_WINDOW = 60L * 60 * 1000;

    static long advance(long time, int repeat, long base) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(time);
        return advance(time, repeat, base, c.get(Calendar.DAY_OF_MONTH));
    }

    /**
     * Sljedeće ponavljanje nakon {@code base}. Za mjesečno ponavljanje pamti se izvorni dan
     * (npr. 31.) pa podsjetnik ne "klizi" na 28. nakon veljače.
     */
    static long advance(long time, int repeat, long base, int anchorDay) {
        if (repeat == 0) return time;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(time);
        int guard = 0;
        while (cal.getTimeInMillis() <= base && guard++ < 5000) {
            if (repeat == 1) cal.add(Calendar.DAY_OF_MONTH, 1);
            else if (repeat == 2) cal.add(Calendar.DAY_OF_MONTH, 7);
            else {
                cal.set(Calendar.DAY_OF_MONTH, 1);
                cal.add(Calendar.MONTH, 1);
                int day = anchorDay > 0 ? anchorDay : 1;
                cal.set(Calendar.DAY_OF_MONTH, Math.min(day, cal.getActualMaximum(Calendar.DAY_OF_MONTH)));
            }
        }
        return cal.getTimeInMillis();
    }

    static long advance(Store.Reminder r, long base) {
        return advance(r.time, r.repeat, base, r.anchorDay);
    }

    // ---------------- "danas više ne zvoni" ----------------

    /** Kraj pauze (ponoć) ako su alarmi upravo pauzirani, inače 0. */
    static long pausedUntil(Context c) {
        long p = Store.getPauseUntil(c);
        return p > System.currentTimeMillis() ? p : 0;
    }

    static long nextMidnight(long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.add(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /**
     * Isključuje sve alarme do ponoći. Alarmi i njihova pravila ostaju isti; samo im se
     * sljedeće zvonjenje pomakne na prvi termin od ponoći nadalje. Alarmi koji su upravo
     * čekali u redu više ne zvone.
     */
    static void skipToday(Context c) {
        Store.setPauseUntil(c, nextMidnight(System.currentTimeMillis()));
        while (Store.pollQueue(c) != null) {
            // ispraznimo red
        }
        scheduleAll(c);
    }

    static void resumeToday(Context c) {
        Store.setPauseUntil(c, 0);
        scheduleAll(c);
    }

    /** Postavlja (ili otkazuje) alarm i ažurira a.nextTrigger. Pozivatelj sprema. */
    static void schedule(Context c, Store.Alarm a, long base) {
        cancel(c, "A", a.id);
        if (!a.enabled) {
            a.nextTrigger = 0;
            return;
        }
        // dok je pauza, prvi termin traži se od ponoći (-1 ms da i alarm u 00:00 zvoni)
        long pause = pausedUntil(c);
        if (pause > 0) base = Math.max(base, pause - 1);
        a.nextTrigger = nextAlarmTime(a, base);
        setClock(c, a.nextTrigger, firePi(c, "A", a.id, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    static void schedule(Context c, Store.Alarm a) {
        schedule(c, a, System.currentTimeMillis());
    }

    static void schedule(Context c, Store.Reminder r) {
        cancel(c, "R", r.id);
        long now = System.currentTimeMillis();
        if (!r.enabled) return;
        boolean overdue = r.time > 0 && r.time <= now && now - r.time < OVERDUE_WINDOW;
        if (!overdue) {
            if (r.time <= now && r.repeat != 0) r.time = advance(r, now);
            if (r.time <= now) return;
        }
        // zakašnjeli (još neisporučeni) podsjetnik: vrijeme u prošlosti -> sustav ga okida odmah
        PendingIntent pi = firePi(c, "R", r.id, PendingIntent.FLAG_UPDATE_CURRENT);
        if (r.loud) setClock(c, r.time, pi);
        else setExact(c, r.time, pi);
    }

    static void cancelAlarm(Context c, int id) {
        cancel(c, "A", id);
    }

    static void cancelReminder(Context c, int id) {
        cancel(c, "R", id);
    }

    static synchronized void scheduleAll(Context c) {
        long now = System.currentTimeMillis();
        boolean paused = pausedUntil(c) > 0;
        List<Store.Alarm> alarms = Store.alarms(c);
        for (Store.Alarm a : alarms) {
            if (!paused && a.enabled && a.nextTrigger > 0 && a.nextTrigger <= now && now - a.nextTrigger < OVERDUE_WINDOW) {
                // Alarm je trebao zvoniti, ali sustav ga još nije isporučio (npr. neprecizni
                // alarm, pomak sata). Ne prebacuj ga na sutra - neka zazvoni odmah.
                cancel(c, "A", a.id);
                setClock(c, now + 1000, firePi(c, "A", a.id, PendingIntent.FLAG_UPDATE_CURRENT));
            } else {
                schedule(c, a, now);
            }
        }
        Store.saveAlarms(c, alarms);
        List<Store.Reminder> rems = Store.reminders(c);
        for (Store.Reminder r : rems) schedule(c, r);
        Store.saveReminders(c, rems);
    }

    static void scheduleTest(Context c, long delayMs) {
        setClock(c, System.currentTimeMillis() + delayMs,
                firePi(c, "T", 0, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    /** Nakon paljenja mobitela: ponovno pokreni alarme koji su zvonili / propušteni. */
    static void scheduleResume(Context c, List<String> keys) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_RESUME)
                .putExtra("keys", TextUtils.join(",", keys));
        PendingIntent pi = PendingIntent.getBroadcast(c, 999999, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setClock(c, System.currentTimeMillis() + 3000, pi);
    }

    static long nextEnabledAlarm(Context c) {
        long best = 0;
        for (Store.Alarm a : Store.alarms(c)) {
            if (a.enabled && a.nextTrigger > 0 && (best == 0 || a.nextTrigger < best)) best = a.nextTrigger;
        }
        return best;
    }
}
