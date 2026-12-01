package app.budilica;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Odabir zvuka: ugrađeni zvukovi + (opcionalno) zvuk s mobitela, s pregledom. */
final class SoundPicker {
    static final int REQ = 77;

    final Activity act;
    final boolean allowCustom;
    String sound, uri, name;
    private LinearLayout box;
    private MediaPlayer mp;
    private String playingId;
    private final Handler h = new Handler(Looper.getMainLooper());

    SoundPicker(Activity act, String sound, String uri, String name, boolean allowCustom) {
        this.act = act;
        this.sound = sound;
        this.uri = uri;
        this.name = name;
        this.allowCustom = allowCustom;
    }

    View view() {
        LinearLayout wrap = Ui.v(act);
        box = Ui.v(act);
        box.setBackground(Ui.stroked(act, Ui.SURFACE, 24, Ui.STROKE));
        box.setPadding(0, Ui.dp(act, 4), 0, Ui.dp(act, 4));
        wrap.addView(box, Ui.lp(Ui.MATCH, Ui.WRAP));
        TextView note = Ui.text(act, L.t(R.string.preview_note), 12, Ui.MUTED);
        note.setPadding(Ui.dp(act, 6), Ui.dp(act, 10), Ui.dp(act, 6), 0);
        wrap.addView(note);
        render();
        return wrap;
    }

    private void render() {
        box.removeAllViews();
        for (int i = 0; i < Sounds.IDS.length; i++) {
            String id = Sounds.IDS[i];
            box.addView(row(id, Sounds.nameAt(i), null, id.equals(sound)));
        }
        if (allowCustom) {
            String sub = "custom".equals(sound) && name != null ? name : L.t(R.string.phone_sound_d);
            box.addView(row("custom", L.t(R.string.phone_sound), sub, "custom".equals(sound)));
        }
    }

    private View radio(boolean selected) {
        FrameLayout f = new FrameLayout(act);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(Ui.dp(act, 2), selected ? Ui.ACCENT : Ui.MUTED);
        f.setBackground(ring);
        if (selected) {
            View dot = new View(act);
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, Ui.GRADIENT);
            d.setShape(GradientDrawable.OVAL);
            dot.setBackground(d);
            int s = Ui.dp(act, 10);
            f.addView(dot, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
            Ui.pop(dot);
        }
        int s = Ui.dp(act, 22);
        f.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return f;
    }

    private View row(String id, String title, String sub, boolean selected) {
        LinearLayout row = Ui.h(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.press(act, 0x00000000, 20));
        row.setPadding(Ui.dp(act, 16), Ui.dp(act, 8), Ui.dp(act, 8), Ui.dp(act, 8));
        row.setMinimumHeight(Ui.dp(act, 58));

        row.addView(radio(selected));
        LinearLayout texts = Ui.v(act);
        texts.setPadding(Ui.dp(act, 14), 0, Ui.dp(act, 8), 0);
        texts.addView(Ui.text(act, title, 16, selected ? Ui.TEXT : 0xFFC9D4CD, selected ? Ui.MEDIUM : Ui.REGULAR));
        if (sub != null) {
            TextView s = Ui.text(act, sub, 13, Ui.SUB);
            s.setMaxLines(2);
            s.setPadding(0, Ui.dp(act, 2), 0, 0);
            texts.addView(s);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));

        if ("custom".equals(id)) {
            row.addView(Ui.icon(act, R.drawable.ic_chevron, Ui.SUB, 22));
        } else {
            boolean playing = id.equals(playingId);
            FrameLayout play = new FrameLayout(act);
            play.setBackground(playing ? Ui.ripple(Ui.gradient(act, 22, Ui.GRADIENT), Ui.dp(act, 22))
                    : Ui.press(act, Ui.SURFACE2, 22));
            ImageView ic = Ui.icon(act, playing ? R.drawable.ic_stop : R.drawable.ic_play,
                    playing ? Ui.ON_ACCENT : Ui.ACCENT, 20);
            play.addView(ic, new FrameLayout.LayoutParams(Ui.dp(act, 20), Ui.dp(act, 20), Gravity.CENTER));
            play.setContentDescription(L.t(playing ? R.string.stop_preview : R.string.preview, title));
            int s = Ui.dp(act, 44);
            row.addView(play, new LinearLayout.LayoutParams(s, s));
            play.setOnClickListener(v -> {
                if (id.equals(playingId)) stopPreview();
                else preview(id, Sounds.uri(act, id));
                render();
            });
        }

        row.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if ("custom".equals(id)) {
                pickCustom();
            } else {
                sound = id;
                uri = null;
                name = null;
                render();
            }
        });
        return row;
    }

    private void pickCustom() {
        stopPreview();
        Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, L.t(R.string.alarm_sound));
        if (uri != null) i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(uri));
        try {
            act.startActivityForResult(i, REQ);
        } catch (Exception e) {
            Toast.makeText(act, L.t(R.string.no_picker), Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    boolean onResult(int req, int res, Intent data) {
        if (req != REQ) return false;
        if (res == Activity.RESULT_OK && data != null) {
            Uri u = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (u != null) {
                sound = "custom";
                uri = u.toString();
                String title = null;
                try {
                    Ringtone r = RingtoneManager.getRingtone(act, u);
                    if (r != null) title = r.getTitle(act);
                } catch (Exception ignored) {
                }
                name = title != null ? title : L.t(R.string.phone_sound);
                if (box != null) render();
            }
        }
        return true;
    }

    private void preview(String id, Uri u) {
        stopPreview();
        MediaPlayer p = new MediaPlayer();
        try {
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            p.setDataSource(act, u);
            p.setLooping(true);
            p.prepare();
            p.start();
            mp = p;
            playingId = id;
            h.postDelayed(() -> {
                stopPreview();
                if (box != null) render();
            }, 5000);
        } catch (Exception e) {
            p.release();
        }
    }

    void stopPreview() {
        h.removeCallbacksAndMessages(null);
        playingId = null;
        if (mp != null) {
            try {
                mp.stop();
            } catch (Exception ignored) {
            }
            mp.release();
            mp = null;
        }
    }
}
