package app.budilica;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/**
 * Nakon paljenja mobitela (npr. nakon što se ugasio jer je baterija pala)
 * ponovno postavlja sve alarme.
 *
 * Nakon paljenja zvoni NAJVIŠE JEDAN alarm: onaj koji je zvonio u trenutku gašenja,
 * a ako nijedan nije zvonio, najnoviji propušteni iz zadnjih sat vremena. Svi ostali
 * propušteni alarmi (i oni koji su čekali u redu) ne zvone jedan za drugim, nego
 * ostavljaju obavijest o propuštenom alarmu.
 */
public class BootReceiver extends BroadcastReceiver {
    private static final long MISSED_WINDOW = 60L * 60 * 1000;

    @Override
    public void onReceive(Context c, Intent intent) {
        String act = intent.getAction();
        if (act == null) return;
        boolean boot = act.equals(Intent.ACTION_LOCKED_BOOT_COMPLETED)
                || act.equals(Intent.ACTION_BOOT_COMPLETED)
                || act.endsWith("QUICKBOOT_POWERON");
        long now = System.currentTimeMillis();
        String ring = null;

        // Alarm koji je zvonio kad je mobitel/aplikacija prekinuta (gašenje, nadogradnja)
        // nastavlja zvoniti dok se ne riješi (ili dok mu ne istekne zadano trajanje).
        String cur = Store.getRinging(c);
        if (cur != null && RingService.current == null) ring = cur;

        if (boot) {
            // Red čekanja s prije gašenja je zastario: ti alarmi postaju propušteni.
            String q;
            while ((q = Store.pollQueue(c)) != null) {
                if (!q.equals(ring)) notifyMissedKey(c, q);
            }

            // Najnoviji propušteni alarm (u zadnjih sat vremena) je kandidat za zvonjenje.
            String latest = null;
            long latestAt = 0;
            List<Store.Alarm> alarms = Store.alarms(c);
            List<Store.Alarm> missed = new ArrayList<>();
            for (Store.Alarm a : alarms) {
                if (!a.enabled || a.nextTrigger <= 0 || a.nextTrigger > now) continue;
                missed.add(a);
                if (now - a.nextTrigger <= MISSED_WINDOW && a.nextTrigger > latestAt) {
                    latestAt = a.nextTrigger;
                    latest = "A:" + a.id;
                }
            }
            List<Store.Reminder> rems = Store.reminders(c);
            for (Store.Reminder r : rems) {
                if (!r.enabled || r.time <= 0 || r.time > now) continue;
                if (r.loud && now - r.time <= MISSED_WINDOW && r.time > latestAt) {
                    latestAt = r.time;
                    latest = "R:" + r.id;
                }
            }
            if (ring == null) ring = latest;

            for (Store.Alarm a : missed) {
                if (!("A:" + a.id).equals(ring)) {
                    Notifs.missed(c, a.id, L.t(R.string.missed_alarm, Ui.time(c, a.hour, a.minute)),
                            L.t(R.string.missed_alarm_d));
                }
                if (a.days == 0) a.enabled = false;
                a.nextTrigger = 0; // obrađen ovdje; scheduleAll izračuna sljedeći termin
            }
            Store.saveAlarms(c, alarms);

            for (Store.Reminder r : rems) {
                if (!r.enabled || r.time <= 0 || r.time > now) continue;
                if (!("R:" + r.id).equals(ring)) Notifs.reminder(c, r, false);
                if (r.repeat != 0) r.time = Scheduler.advance(r, now);
                else r.enabled = false;
            }
            Store.saveReminders(c, rems);
        }

        Scheduler.scheduleAll(c);

        if (ring != null) {
            List<String> keys = new ArrayList<>();
            keys.add(ring);
            if (Scheduler.canExact(c)) Scheduler.scheduleResume(c, keys);
            else AlarmReceiver.startRing(c, ring);
        }
    }

    /** Obavijest za alarm ili podsjetnik koji je čekao u redu kad se mobitel ugasio. */
    private static void notifyMissedKey(Context c, String key) {
        if (key == null || key.length() < 3) return;
        int id;
        try {
            id = Integer.parseInt(key.substring(2));
        } catch (NumberFormatException e) {
            return;
        }
        if (key.startsWith("A:")) {
            Store.Alarm a = Store.alarm(c, id);
            if (a != null) Notifs.missed(c, a.id, L.t(R.string.missed_alarm, Ui.time(c, a.hour, a.minute)),
                    L.t(R.string.missed_alarm_d));
        } else if (key.startsWith("R:")) {
            Store.Reminder r = Store.reminder(c, id);
            if (r != null) Notifs.reminder(c, r, false);
        }
    }
}
