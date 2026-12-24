package app.budilica;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;

/**
 * Servis koji pušta alarm. Uvijek zvoni samo JEDAN alarm; ostali koji se
 * okinu u međuvremenu čekaju u redu i zazvone tek kad se trenutni ugasi.
 * Glasnoća alarma se diže na maksimum i drži se tamo dok alarm ne završi,
 * pa se vraća na staru vrijednost.
 * Alarm kojem je zadano trajanje sam se ugasi kad to vrijeme istekne, ostavi
 * obavijest o propuštenom alarmu i pusti sljedeći iz reda.
 */
public class RingService extends Service {
    static final String ACTION_RING = "app.budilica.RING";
    static final String ACTION_DISMISS = "app.budilica.DISMISS";
    static final int NOTIF_ID = 4242;

    static volatile String current;

    private MediaPlayer player;
    private Vibrator vibrator;
    private AudioManager am;
    private Object focus; // AudioFocusRequest (Android 8+) ili listener (starije verzije)
    private PowerManager.WakeLock wl;
    private RingConfig cfg;
    private int tick;
    private int lastStartId;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final AudioAttributes alarmAttrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();

    private final Runnable enforcer = new Runnable() {
        @Override
        public void run() {
            // enforce() vraća false kad je alarm istekao; tada je sljedeći (ako postoji) već pokrenut
            if (enforce() && current != null) h.postDelayed(this, 1000);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "budilica:ring");
        wl.setReferenceCounted(false);
        Notifs.ensureChannels(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        lastStartId = startId;
        String action = intent != null ? intent.getAction() : null;
        String key = intent != null ? intent.getStringExtra("key") : null;
        goForeground();
        try {
            if (ACTION_DISMISS.equals(action)) {
                dismiss(key);
            } else if (current == null) {
                String persisted = Store.getRinging(this);
                String play = key;
                if (persisted != null) {
                    if (key != null && !key.equals(persisted)) Store.enqueue(this, key);
                    play = persisted;
                }
                if (play == null) stopAll();
                else begin(play);
            } else {
                if (key != null && !key.equals(current)) {
                    Store.enqueue(this, key);
                    goForeground();
                }
                showActivity();
            }
        } finally {
            Wake.release();
        }
        return current != null ? START_STICKY : START_NOT_STICKY;
    }

    private void begin(String key) {
        RingConfig c = null;
        while (key != null && (c = RingConfig.load(this, key)) == null) key = Store.pollQueue(this);
        if (key == null) {
            stopAll();
            return;
        }
        Store.removeFromQueue(this, key);
        Notifs.cancelFallback(this);
        stopSound();
        current = key;
        cfg = c;
        Store.setRinging(this, key);
        try {
            wl.acquire(15 * 60 * 1000L);
        } catch (Exception ignored) {
        }
        goForeground();
        maxVolume();
        startSound();
        if (cfg.vibrate) startVibration();
        tick = 0;
        h.removeCallbacks(enforcer);
        h.postDelayed(enforcer, 1000);
        showActivity();
    }

    private void dismiss(String key) {
        String cur = current != null ? current : Store.getRinging(this);
        if (cur == null) {
            stopAll();
            return;
        }
        if (key != null && !key.equals(cur)) {
            // zastarjeli zahtjev; nastavi zvoniti trenutni
            if (current == null) begin(cur);
            return;
        }
        stopSound();
        current = null;
        Store.setRinging(this, null);
        String next = Store.pollQueue(this);
        if (next != null) begin(next);
        else stopAll();
    }

    private void stopAll() {
        h.removeCallbacks(enforcer);
        stopSound();
        restoreVolume();
        current = null;
        cfg = null;
        Store.setRinging(this, null);
        try {
            stopForeground(true);
        } catch (Exception ignored) {
        }
        // stopSelfResult: ako je u međuvremenu stigao novi zahtjev (novi alarm), servis ostaje živ
        stopSelfResult(lastStartId);
        if (wl.isHeld()) {
            try {
                wl.release();
            } catch (Exception ignored) {
            }
        }
    }

    // ---------------- glasnoća ----------------

    private void maxVolume() {
        try {
            if (Store.getSavedVolume(this) < 0) {
                Store.setSavedVolume(this, am.getStreamVolume(AudioManager.STREAM_ALARM));
            }
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        } catch (Exception ignored) {
        }
    }

    private void restoreVolume() {
        int v = Store.getSavedVolume(this);
        if (v >= 0) {
            try {
                am.setStreamVolume(AudioManager.STREAM_ALARM, v, 0);
            } catch (Exception ignored) {
            }
            Store.setSavedVolume(this, -1);
        }
    }

    /** Drži glasnoću i zvuk; vraća false ako je alarm upravo istekao i ugašen. */
    private boolean enforce() {
        if (current == null) return false;
        if (timedOut()) {
            expire();
            return false;
        }
        try {
            int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) < max) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0);
            }
        } catch (Exception ignored) {
        }
        boolean playing = false;
        try {
            playing = player != null && player.isPlaying();
        } catch (Exception ignored) {
        }
        if (!playing) startSound();
        tick++;
        if (!RingActivity.visible && tick % 10 == 0) showActivity();
        if (tick % 600 == 0) {
            try {
                wl.acquire(15 * 60 * 1000L);
            } catch (Exception ignored) {
            }
        }
        return true;
    }

    // ---------------- istek ----------------

    private boolean timedOut() {
        if (cfg == null || cfg.ringMinutes <= 0) return false;
        long now = System.currentTimeMillis();
        long start = Store.getRingStart(this);
        if (start <= 0 || start > now) { // nema zapisa ili je sat pomaknut unatrag
            Store.setRingStart(this, now);
            return false;
        }
        return now - start >= cfg.ringMinutes * 60_000L;
    }

    /** Nitko nije ugasio alarm na vrijeme: utišaj ga, ostavi obavijest i pusti sljedeći iz reda. */
    private void expire() {
        String key = current;
        RingConfig c = cfg;
        int id = 0;
        try {
            id = Integer.parseInt(key.substring(2));
        } catch (Exception ignored) {
        }
        Notifs.missed(this, id, L.t(R.string.alarm_expired, c.title),
                L.t(R.string.alarm_expired_d, c.subtitle, c.ringMinutes));
        dismiss(key);
    }

    // ---------------- zvuk i vibracija ----------------

    private void startSound() {
        stopPlayer();
        if (focus == null) requestFocus();
        RingConfig c = cfg != null ? cfg : RingConfig.fallback();
        boolean ok = false;
        if (c.uri != null) {
            try {
                ok = tryPlay(Uri.parse(c.uri));
            } catch (Exception ignored) {
            }
        }
        if (!ok) ok = tryPlay(Sounds.uri(this, c.sound));
        if (!ok) tryPlay(Sounds.uri(this, "zvono"));
    }

    private boolean tryPlay(Uri uri) {
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(alarmAttrs);
            mp.setDataSource(this, uri);
            mp.setLooping(true);
            mp.setVolume(1f, 1f);
            mp.setOnErrorListener((m, what, extra) -> {
                h.post(() -> {
                    if (current != null) {
                        stopPlayer();
                        tryPlay(Sounds.uri(this, "zvono"));
                    }
                });
                return true;
            });
            mp.prepare();
            mp.start();
            player = mp;
            return true;
        } catch (Exception e) {
            try {
                mp.release();
            } catch (Exception ignored) {
            }
            return false;
        }
    }

    private void stopPlayer() {
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
    }

    @SuppressWarnings("deprecation")
    private void requestFocus() {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                AudioFocusRequest r = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(alarmAttrs)
                        .setOnAudioFocusChangeListener(fc -> { })
                        .build();
                focus = r;
                am.requestAudioFocus(r);
            } else {
                AudioManager.OnAudioFocusChangeListener l = fc -> { };
                focus = l;
                am.requestAudioFocus(l, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
            }
        } catch (Exception ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private void abandonFocus() {
        if (focus == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) am.abandonAudioFocusRequest((AudioFocusRequest) focus);
            else am.abandonAudioFocus((AudioManager.OnAudioFocusChangeListener) focus);
        } catch (Exception ignored) {
        }
        focus = null;
    }

    @SuppressWarnings("deprecation")
    private void startVibration() {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        long[] pattern = {0, 700, 500};
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0),
                        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM));
            } else if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), alarmAttrs);
            } else {
                vibrator.vibrate(pattern, 0, alarmAttrs);
            }
        } catch (Exception ignored) {
        }
    }

    private void stopSound() {
        stopPlayer();
        if (vibrator != null) {
            try {
                vibrator.cancel();
            } catch (Exception ignored) {
            }
        }
        abandonFocus();
    }

    // ---------------- ekran i obavijest ----------------

    private void showActivity() {
        if (current == null) return;
        Intent i = new Intent(this, RingActivity.class).putExtra("key", current)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        try {
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private Notification buildNotification() {
        Intent ai = new Intent(this, RingActivity.class).putExtra("key", current)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent pi = PendingIntent.getActivity(this, 7, ai,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        RingConfig c = cfg;
        String title = c != null ? c.title : L.t(R.string.app_name);
        String text;
        if (c == null) text = L.t(R.string.alarm);
        else if (c.quiz) text = L.t(R.string.solve_to_stop);
        else text = c.subtitle.isEmpty() ? L.t(R.string.tap_to_stop) : c.subtitle;
        int waiting = Store.queue(this).size();
        if (waiting > 0) text += L.t(R.string.waiting_suffix, waiting);

        Notification.Builder b = Compat.builder(this, Notifs.CH_RING)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setColor(Ui.ACCENT)
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true);
        if (c != null && !c.quiz) {
            Intent d = new Intent(this, RingService.class).setAction(ACTION_DISMISS).putExtra("key", current);
            PendingIntent dpi = PendingIntent.getService(this, 8, d,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            b.addAction(Compat.action(L.t(c.reminder ? R.string.ok : R.string.stop), dpi));
        }
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    private void goForeground() {
        Notification n = buildNotification();
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Usklađivanje nakon što je sustav ili korisnik "ubio" aplikaciju usred zvonjave:
     * neriješen alarm ponovno zvoni, a zaostala maksimalna glasnoća se vraća.
     */
    static void reconcile(Context c) {
        if (current != null) return;
        String ringing = Store.getRinging(c);
        if (ringing != null) {
            try {
                Compat.startRingService(c, new Intent(c, RingService.class).setAction(ACTION_RING).putExtra("key", ringing));
            } catch (Exception ignored) {
            }
            return;
        }
        int v = Store.getSavedVolume(c);
        if (v >= 0) {
            try {
                ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).setStreamVolume(AudioManager.STREAM_ALARM, v, 0);
            } catch (Exception ignored) {
            }
            Store.setSavedVolume(c, -1);
        }
    }

    @Override
    public void onDestroy() {
        h.removeCallbacks(enforcer);
        stopSound();
        // Ako sustav ubije servis dok zvoni, stanje ostaje spremljeno pa
        // START_STICKY / ekran alarma ponovno pokreće zvonjavu.
        current = null;
        if (wl != null && wl.isHeld()) {
            try {
                wl.release();
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }
}
