package app.budilica;

import android.content.Context;
import android.os.PowerManager;

/** Kratki wakelock da se mobitel ne uspava između alarma i pokretanja servisa. */
final class Wake {
    private Wake() {}

    private static PowerManager.WakeLock wl;

    static synchronized void acquire(Context c) {
        if (wl == null) {
            PowerManager pm = (PowerManager) c.getApplicationContext().getSystemService(Context.POWER_SERVICE);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "budilica:start");
            wl.setReferenceCounted(false);
        }
        wl.acquire(60_000);
    }

    static synchronized void release() {
        if (wl != null && wl.isHeld()) {
            try {
                wl.release();
            } catch (Exception ignored) {
            }
        }
    }
}
