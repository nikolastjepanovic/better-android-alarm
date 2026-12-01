package app.budilica;

import android.app.Notification;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Razlike između verzija Androida (5.0 – 17) na jednom mjestu. */
final class Compat {
    private Compat() {}

    /** Pokreće servis alarma; od Androida 8 mora biti "foreground" servis. */
    static void startRingService(Context c, Intent i) {
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    /**
     * Graditelj obavijesti. Od Androida 8 važnost i zvuk dolaze iz kanala,
     * a prije toga iz prioriteta i "defaults" same obavijesti.
     */
    @SuppressWarnings("deprecation")
    static Notification.Builder builder(Context c, String channel) {
        if (Build.VERSION.SDK_INT >= 26) return new Notification.Builder(c, channel);
        Notification.Builder b = new Notification.Builder(c);
        switch (channel) {
            case Notifs.CH_RING:
                b.setPriority(Notification.PRIORITY_MAX);
                break;
            case Notifs.CH_FALLBACK:
                b.setPriority(Notification.PRIORITY_MAX);
                b.setDefaults(Notification.DEFAULT_VIBRATE);
                break;
            case Notifs.CH_REM:
                b.setPriority(Notification.PRIORITY_HIGH);
                b.setDefaults(Notification.DEFAULT_ALL);
                break;
            case Notifs.CH_REM_QUIET:
                b.setPriority(Notification.PRIORITY_LOW);
                break;
            default:
                b.setPriority(Notification.PRIORITY_DEFAULT);
                b.setDefaults(Notification.DEFAULT_ALL);
        }
        return b;
    }

    @SuppressWarnings("deprecation")
    static Notification.Action action(String title, android.app.PendingIntent pi) {
        return new Notification.Action.Builder(R.drawable.ic_stat_alarm, title, pi).build();
    }
}
