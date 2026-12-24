package app.budilica;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class AlarmEditActivity extends Activity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(L.wrap(base)); // jezik odabran u aplikaciji
    }
    private Store.Alarm a;
    private boolean isNew;
    private TextView untilTv, exampleTv, ringForTv;
    private final TextView[] dayViews = new TextView[7];
    private EditText labelEt;
    private SoundPicker picker;
    private LinearLayout quizOptions;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int id = getIntent().getIntExtra("id", -1);
        a = id >= 0 ? Store.alarm(this, id) : null;
        isNew = a == null;
        if (isNew) a = new Store.Alarm();
        build();
    }

    private void build() {
        LinearLayout outer = Ui.v(this);
        outer.setBackgroundColor(Ui.BG);
        outer.addView(Ui.topBar(this, L.t(isNew ? R.string.new_alarm : R.string.edit_alarm)));

        MaxWidthLayout col = new MaxWidthLayout(this, 640);
        int p = Ui.dp(this, 16);
        col.setPadding(p, 0, p, Ui.dp(this, 32));

        // kotačić za vrijeme
        LinearLayout timeCard = Ui.v(this);
        timeCard.setBackground(Ui.stroked(this, Ui.SURFACE, 28, Ui.STROKE));
        timeCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 16));
        TimeWheel wheel = new TimeWheel(this, a.hour, a.minute);
        wheel.setListener((h, m) -> {
            a.hour = h;
            a.minute = m;
            updateUntil();
        });
        timeCard.addView(wheel, Ui.lp(Ui.MATCH, Ui.WRAP));
        untilTv = Ui.text(this, "", 14, Ui.ACCENT, Ui.MEDIUM);
        untilTv.setGravity(Gravity.CENTER);
        timeCard.addView(untilTv, Ui.lp(Ui.MATCH, Ui.WRAP));
        col.addView(timeCard);
        updateUntil();

        // dani
        col.addView(Ui.label(this, L.t(R.string.repeat)));
        LinearLayout days = Ui.h(this);
        for (int i = 0; i < 7; i++) {
            TextView d = Ui.text(this, Ui.dayLetter(i), 15, Ui.TEXT, Ui.MEDIUM);
            d.setGravity(Gravity.CENTER);
            d.setContentDescription(Ui.dayName(i));
            final int bit = 1 << i;
            d.setOnClickListener(v -> {
                a.days ^= bit;
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                paintDays();
                Ui.pop(v);
                updateUntil();
            });
            dayViews[i] = d;
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
            int m = Ui.dp(this, 3);
            dlp.setMargins(m, 0, m, 0);
            days.addView(d, dlp);
        }
        col.addView(days);
        LinearLayout presets = Ui.h(this);
        presets.setPadding(0, Ui.dp(this, 8), 0, 0);
        presets.addView(preset(L.t(R.string.preset_weekdays), 31), Ui.weight(this, 1f, 3));
        presets.addView(preset(L.t(R.string.preset_weekend), 96), Ui.weight(this, 1f, 3));
        presets.addView(preset(L.t(R.string.every_day), 127), Ui.weight(this, 1f, 3));
        presets.addView(preset(L.t(R.string.once), 0), Ui.weight(this, 1f, 3));
        col.addView(presets);
        paintDays();

        col.addView(Ui.label(this, L.t(R.string.label)));
        labelEt = Ui.input(this, L.t(R.string.label_hint), false);
        labelEt.setText(a.label);
        col.addView(labelEt, Ui.lp(Ui.MATCH, Ui.WRAP));

        col.addView(Ui.label(this, L.t(R.string.sound)));
        picker = new SoundPicker(this, a.sound, a.soundUri, a.soundName, true);
        col.addView(picker.view());

        col.addView(Ui.label(this, L.t(R.string.dismissal)));
        col.addView(Ui.switchRow(this, L.t(R.string.quiz_title), L.t(R.string.quiz_desc),
                a.quiz, (t, on) -> {
                    a.quiz = on;
                    animateVisibility(quizOptions, on);
                }), Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, 0, 10));
        quizOptions = Ui.v(this);
        quizOptions.setBackground(Ui.stroked(this, Ui.SURFACE, 22, Ui.STROKE));
        quizOptions.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        quizOptions.addView(Ui.text(this, L.t(R.string.difficulty), 14, Ui.SUB, Ui.MEDIUM), Ui.lp(this, Ui.WRAP, Ui.WRAP, 2, 0, 0, 8));
        quizOptions.addView(Ui.segmented(this, Quiz.levels(), a.difficulty, i -> {
            a.difficulty = i;
            exampleTv.setText(Quiz.example(i));
            exampleTv.setAlpha(0f);
            exampleTv.animate().alpha(1f).setDuration(250).start();
        }));
        exampleTv = Ui.text(this, Quiz.example(a.difficulty), 13, Ui.SUB);
        quizOptions.addView(exampleTv, Ui.lp(this, Ui.WRAP, Ui.WRAP, 2, 8, 0, 14));
        quizOptions.addView(Ui.text(this, L.t(R.string.task_count), 14, Ui.SUB, Ui.MEDIUM), Ui.lp(this, Ui.WRAP, Ui.WRAP, 2, 0, 0, 8));
        quizOptions.addView(Ui.segmented(this, new String[]{"1", "2", "3"},
                Math.max(0, Math.min(2, a.tasks - 1)), i -> a.tasks = i + 1));
        quizOptions.setVisibility(a.quiz ? View.VISIBLE : View.GONE);
        col.addView(quizOptions, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, 0, 10));

        // koliko dugo zvoni ako ga nitko ne ugasi
        col.addView(Ui.label(this, L.t(R.string.ring_for)));
        col.addView(Ui.segmented(this, RingConfig.durationLabels(), RingConfig.durationIndex(a.ringMinutes), i -> {
            a.ringMinutes = RingConfig.DURATIONS[i];
            ringForTv.setText(RingConfig.durationHint(a.ringMinutes));
        }));
        ringForTv = Ui.text(this, RingConfig.durationHint(a.ringMinutes), 13, Ui.SUB);
        col.addView(ringForTv, Ui.lp(this, Ui.WRAP, Ui.WRAP, 6, 8, 0, 14));

        col.addView(Ui.switchRow(this, L.t(R.string.vibration), null, a.vibrate, (t, on) -> a.vibrate = on),
                Ui.lp(Ui.MATCH, Ui.WRAP));

        TextView save = Ui.primaryButton(this, L.t(R.string.save_alarm));
        save.setOnClickListener(v -> save());
        col.addView(save, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 28, 0, 0));
        if (!isNew) {
            TextView del = Ui.ghostButton(this, L.t(R.string.delete_alarm), Ui.RED);
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setMessage(L.t(R.string.delete_this_alarm_q))
                    .setPositiveButton(L.t(R.string.delete), (d, w) -> {
                        Scheduler.cancelAlarm(this, a.id);
                        Store.deleteAlarm(this, a.id);
                        finish();
                    })
                    .setNegativeButton(L.t(R.string.cancel), null)
                    .show());
            col.addView(del, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 12, 0, 0));
        }

        outer.addView(Ui.page(this, col), new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        setContentView(outer);
        Ui.stagger(col, 0);
    }

    static void animateVisibility(View v, boolean show) {
        if (show) {
            v.setVisibility(View.VISIBLE);
            v.setAlpha(0f);
            v.setTranslationY(-Ui.dp(v.getContext(), 10));
            v.animate().alpha(1f).translationY(0).setDuration(260).start();
        } else {
            v.animate().alpha(0f).setDuration(180).withEndAction(() -> v.setVisibility(View.GONE)).start();
        }
    }

    private TextView preset(String name, int mask) {
        TextView t = Ui.text(this, name, 12, Ui.SUB, Ui.MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(this, 36));
        t.setMaxLines(1);
        t.setBackground(Ui.ripple(Ui.stroked(this, 0x00000000, 12, Ui.STROKE), Ui.dp(this, 12)));
        t.setOnClickListener(v -> {
            a.days = mask;
            paintDays();
            for (TextView d : dayViews) Ui.pop(d);
            updateUntil();
        });
        return t;
    }

    private void paintDays() {
        for (int i = 0; i < 7; i++) {
            boolean on = (a.days & (1 << i)) != 0;
            dayViews[i].setBackground(on ? Ui.gradient(this, 22, Ui.GRADIENT)
                    : Ui.stroked(this, Ui.SURFACE, 22, Ui.STROKE));
            dayViews[i].setTextColor(on ? Ui.ON_ACCENT : Ui.SUB);
        }
    }

    private void updateUntil() {
        if (untilTv == null) return;
        long t = Scheduler.nextAlarmTime(a, System.currentTimeMillis());
        untilTv.setText(L.t(R.string.rings_in, Ui.inDuration(t - System.currentTimeMillis())));
    }

    private void save() {
        a.label = labelEt.getText().toString().trim();
        a.sound = picker.sound;
        a.soundUri = picker.uri;
        a.soundName = picker.name;
        a.enabled = true;
        if (isNew) a.id = Store.newId(this);
        Scheduler.schedule(this, a);
        Store.saveAlarm(this, a);
        Toast.makeText(this, L.t(R.string.alarm_rings_in, Ui.inDuration(a.nextTrigger - System.currentTimeMillis())),
                Toast.LENGTH_LONG).show();
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (picker != null) picker.stopPreview();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (picker != null && picker.onResult(requestCode, resultCode, data)) return;
        super.onActivityResult(requestCode, resultCode, data);
    }
}
