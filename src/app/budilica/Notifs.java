package app.budilica;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

final class Notifs {
    private Notifs() {}

    static final String CH_RING = "ring";
    static final String CH_REM = "remind";
    static final String CH_REM_QUIET = "remind_quiet";
    static final String CH_INFO = "info";
    static final String CH_FALLBACK = "ring_fallback";

    static NotificationManager nm(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static void ensureChannels(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 26) return; // kanali postoje tek od Androida 8
        NotificationManager nm = nm(c);
        if (nm.getNotificationChannel(CH_RING) == null) {
            NotificationChannel ch = new NotificationChannel(CH_RING, L.t(R.string.ch_ring), NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription(L.t(R.string.ch_ring_d));
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setBypassDnd(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_REM) == null) {
            NotificationChannel ch = new NotificationChannel(CH_REM, L.t(R.string.ch_rem), NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_REM_QUIET) == null) {
            NotificationChannel ch = new NotificationChannel(CH_REM_QUIET, L.t(R.string.ch_rem_quiet),
                    NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_FALLBACK) == null) {
            // koristi se samo ako sustav ne dopusti pokretanje servisa: tada obavijest sama zvoni
            NotificationChannel ch = new NotificationChannel(CH_FALLBACK, L.t(R.string.ch_fallback),
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI,
                    new android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            ch.enableVibration(true);
            ch.setBypassDnd(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_INFO) == null) {
            NotificationChannel ch = new NotificationChannel(CH_INFO, L.t(R.string.ch_info),
                    NotificationManager.IMPORTANCE_DEFAULT);
            nm.createNotificationChannel(ch);
        }
        relabel(nm, CH_RING, R.string.ch_ring);
        relabel(nm, CH_REM, R.string.ch_rem);
        relabel(nm, CH_REM_QUIET, R.string.ch_rem_quiet);
        relabel(nm, CH_FALLBACK, R.string.ch_fallback);
        relabel(nm, CH_INFO, R.string.ch_info);
    }

    /** Nakon promjene jezika: ponovno kreiranje postojećeg kanala mijenja mu samo naziv i opis. */
    @android.annotation.TargetApi(26)
    private static void relabel(NotificationManager nm, String id, int name) {
        NotificationChannel ch = nm.getNotificationChannel(id);
        if (ch == null || L.t(name).contentEquals(ch.getName())) return;
        ch.setName(L.t(name));
        if (CH_RING.equals(id)) ch.setDescription(L.t(R.string.ch_ring_d));
        nm.createNotificationChannel(ch);
    }

    private static PendingIntent openMain(Context c, int tab, int req) {
        Intent i = new Intent(c, MainActivity.class).putExtra("tab", tab)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void reminder(Context c, Store.Reminder r, boolean quiet) {
        ensureChannels(c);
        Notification.Builder b = Compat.builder(c, quiet ? CH_REM_QUIET : CH_REM)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setColor(Ui.ACCENT)
                .setContentTitle(r.title.isEmpty() ? L.t(R.string.reminder) : r.title)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openMain(c, 1, 50000 + r.id));
        if (!r.note.isEmpty()) {
            b.setContentText(r.note);
            b.setStyle(new Notification.BigTextStyle().bigText(r.note));
        }
        try {
            nm(c).notify(20000 + r.id, b.build());
        } catch (Exception ignored) {
        }
    }

    static void missed(Context c, int id, String title, String text) {
        ensureChannels(c);
        Notification n = Compat.builder(c, CH_INFO)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setColor(Ui.ACCENT)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(openMain(c, 0, 60000 + id))
                .build();
        try {
            nm(c).notify(30000 + id, n);
        } catch (Exception ignored) {
        }
    }

    static void fallback(Context c, String key) {
        ensureChannels(c);
        Intent ai = new Intent(c, RingActivity.class).putExtra("key", key).putExtra("start", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent pi = PendingIntent.getActivity(c, 9, ai,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = Compat.builder(c, CH_FALLBACK)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setColor(Ui.ACCENT)
                .setSound(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI, android.media.AudioManager.STREAM_ALARM)
                .setContentTitle(L.t(R.string.fallback_title))
                .setContentText(L.t(R.string.fallback_text))
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setFullScreenIntent(pi, true)
                .setContentIntent(pi)
                .build();
        n.flags |= Notification.FLAG_INSISTENT; // zvuk se ponavlja dok se alarm ne otvori
        try {
            nm(c).notify(RingService.NOTIF_ID + 1, n);
        } catch (Exception ignored) {
        }
    }

    static void cancelFallback(Context c) {
        nm(c).cancel(RingService.NOTIF_ID + 1);
    }
}
