package app.budilica;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/**
 * Nakon paljenja mobitela (npr. nakon što se ugasio jer je baterija pala)
 * ponovno postavlja sve alarme. Ako je alarm zvonio u trenutku gašenja ili je
 * propušten u zadnjih sat vremena, odmah zvoni.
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
        List<String> ring = new ArrayList<>();

        // Alarm koji je zvonio kad je mobitel/aplikacija prekinuta (gašenje, nadogradnja)
        // nastavlja zvoniti dok se ne riješi.
        String cur = Store.getRinging(c);
        if (cur != null && RingService.current == null) ring.add(cur);

        if (boot) {
            List<Store.Alarm> alarms = Store.alarms(c);
            for (Store.Alarm a : alarms) {
                if (!a.enabled || a.nextTrigger <= 0 || a.nextTrigger > now) continue;
                if (now - a.nextTrigger <= MISSED_WINDOW) {
                    String k = "A:" + a.id;
                    if (!ring.contains(k)) ring.add(k);
                } else {
                    Notifs.missed(c, a.id, L.t(R.string.missed_alarm, Ui.time(c, a.hour, a.minute)),
                            L.t(R.string.missed_alarm_d));
                }
                if (a.days == 0) a.enabled = false;
                a.nextTrigger = 0; // obrađen ovdje; scheduleAll izračuna sljedeći termin
            }
            Store.saveAlarms(c, alarms);

            List<Store.Reminder> rems = Store.reminders(c);
            for (Store.Reminder r : rems) {
                if (!r.enabled || r.time <= 0 || r.time > now) continue;
                if (r.loud && now - r.time <= MISSED_WINDOW) {
                    String k = "R:" + r.id;
                    if (!ring.contains(k)) ring.add(k);
                } else {
                    Notifs.reminder(c, r, false);
                }
                if (r.repeat != 0) r.time = Scheduler.advance(r, now);
                else r.enabled = false;
            }
            Store.saveReminders(c, rems);
        }

        Scheduler.scheduleAll(c);

        if (!ring.isEmpty()) {
            if (Scheduler.canExact(c)) Scheduler.scheduleResume(c, ring);
            else for (String k : ring) AlarmReceiver.startRing(c, k);
        }
    }
}
