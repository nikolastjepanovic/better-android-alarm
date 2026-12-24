package app.budilica;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        String act = intent.getAction();
        if (Scheduler.ACTION_RESUME.equals(act)) {
            String keys = intent.getStringExtra("keys");
            if (keys != null) {
                for (String k : keys.split(",")) if (!k.isEmpty()) startRing(c, k);
            }
            return;
        }
        if (!Scheduler.ACTION_FIRE.equals(act)) return;

        String kind = intent.getStringExtra("kind");
        int id = intent.getIntExtra("id", -1);
        long now = System.currentTimeMillis();

        if ("A".equals(kind)) {
            Store.Alarm a = Store.alarm(c, id);
            if (a == null || !a.enabled) return;
            if (Scheduler.pausedUntil(c) > 0) {
                // "danas više ne zvoni": ne zvoni, samo zakaži za prvi termin od ponoći
                Scheduler.schedule(c, a, now);
                Store.saveAlarm(c, a);
                return;
            }
            if (a.days == 0) {
                a.enabled = false;
                a.nextTrigger = 0;
            } else {
                // +60 s da se isti alarm ne zakaže ponovno za istu minutu
                Scheduler.schedule(c, a, now + 60_000);
            }
            Store.saveAlarm(c, a);
            startRing(c, "A:" + id);
        } else if ("R".equals(kind)) {
            Store.Reminder r = Store.reminder(c, id);
            if (r == null || !r.enabled) return;
            if (r.loud) startRing(c, "R:" + id);
            else Notifs.reminder(c, r, Store.getRinging(c) != null);
            if (r.repeat != 0) {
                r.time = Scheduler.advance(r, now + 60_000);
                Scheduler.schedule(c, r);
            } else {
                r.enabled = false;
            }
            Store.saveReminder(c, r);
        } else if ("T".equals(kind)) {
            startRing(c, "T:0");
        }
    }

    static void startRing(Context c, String key) {
        Wake.acquire(c);
        Intent i = new Intent(c, RingService.class).setAction(RingService.ACTION_RING).putExtra("key", key);
        try {
            Compat.startRingService(c, i);
        } catch (Exception e) {
            // Sustav nije dopustio servis iz pozadine: pokaži obavijest preko cijelog
            // zaslona koja otvara ekran alarma, a on onda pokreće zvuk.
            Store.enqueue(c, key); // da se ne izgubi; begin() ga makne iz reda kad zazvoni
            Notifs.fallback(c, key);
            Wake.release();
        }
    }
}
