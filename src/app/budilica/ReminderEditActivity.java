package app.budilica;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class ReminderEditActivity extends Activity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(L.wrap(base)); // jezik odabran u aplikaciji
    }
    private Store.Reminder r;
    private boolean isNew;
    private final Calendar cal = Calendar.getInstance();
    private EditText titleEt, noteEt;
    private TextView whenTv;
    private final TextView[] dateChips = new TextView[3];
    private SoundPicker picker;
    private LinearLayout soundBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int id = getIntent().getIntExtra("id", -1);
        r = id >= 0 ? Store.reminder(this, id) : null;
        isNew = r == null;
        if (isNew) {
            r = new Store.Reminder();
            cal.add(Calendar.HOUR_OF_DAY, 1);
            cal.set(Calendar.MINUTE, 0);
        } else {
            cal.setTimeInMillis(r.time);
        }
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        build();
    }

    private void build() {
        LinearLayout outer = Ui.v(this);
        outer.setBackgroundColor(Ui.BG);
        outer.addView(Ui.topBar(this, L.t(isNew ? R.string.new_reminder : R.string.edit_reminder)));

        MaxWidthLayout col = new MaxWidthLayout(this, 640);
        int p = Ui.dp(this, 16);
        col.setPadding(p, 0, p, Ui.dp(this, 32));

        titleEt = Ui.input(this, L.t(R.string.rem_title_hint), false);
        titleEt.setText(r.title);
        col.addView(titleEt, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 4, 0, 10));
        noteEt = Ui.input(this, L.t(R.string.rem_note_hint), true);
        noteEt.setText(r.note);
        col.addView(noteEt, Ui.lp(Ui.MATCH, Ui.WRAP));

        col.addView(Ui.label(this, L.t(R.string.date)));
        LinearLayout chips = Ui.h(this);
        String[] names = {L.t(R.string.today), L.t(R.string.tomorrow), L.t(R.string.other_date)};
        for (int i = 0; i < 3; i++) {
            TextView t = Ui.text(this, names[i], 14, Ui.SUB, Ui.MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dp(this, 44));
            t.setMaxLines(1);
            final int idx = i;
            t.setOnClickListener(v -> pickDate(idx));
            Ui.pressable(t);
            dateChips[i] = t;
            chips.addView(t, Ui.weight(this, i == 2 ? 1.4f : 1f, 3));
        }
        col.addView(chips);

        col.addView(Ui.label(this, L.t(R.string.time)));
        LinearLayout timeCard = Ui.v(this);
        timeCard.setBackground(Ui.stroked(this, Ui.SURFACE, 28, Ui.STROKE));
        timeCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 14));
        TimeWheel wheel = new TimeWheel(this, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
        wheel.setListener((h, m) -> {
            cal.set(Calendar.HOUR_OF_DAY, h);
            cal.set(Calendar.MINUTE, m);
            updateWhen();
        });
        timeCard.addView(wheel, Ui.lp(Ui.MATCH, Ui.WRAP));
        whenTv = Ui.text(this, "", 14, Ui.ACCENT, Ui.MEDIUM);
        whenTv.setGravity(Gravity.CENTER);
        timeCard.addView(whenTv, Ui.lp(Ui.MATCH, Ui.WRAP));
        col.addView(timeCard);
        updateWhen();

        col.addView(Ui.label(this, L.t(R.string.repeat)));
        col.addView(Ui.segmented(this, new String[]{L.t(R.string.once), L.t(R.string.daily), L.t(R.string.weekly), L.t(R.string.monthly)}, r.repeat,
                i -> r.repeat = i));

        col.addView(Ui.label(this, L.t(R.string.mode)));
        col.addView(Ui.switchRow(this, L.t(R.string.loud_title),
                L.t(R.string.loud_desc),
                r.loud, (t, on) -> {
                    r.loud = on;
                    AlarmEditActivity.animateVisibility(soundBox, on);
                }), Ui.lp(Ui.MATCH, Ui.WRAP));
        soundBox = Ui.v(this);
        soundBox.addView(Ui.label(this, L.t(R.string.sound)));
        picker = new SoundPicker(this, r.sound, null, null, false);
        soundBox.addView(picker.view());
        soundBox.setVisibility(r.loud ? View.VISIBLE : View.GONE);
        col.addView(soundBox);

        TextView save = Ui.primaryButton(this, L.t(R.string.save_reminder));
        save.setOnClickListener(v -> save());
        col.addView(save, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 28, 0, 0));
        if (!isNew) {
            TextView del = Ui.ghostButton(this, L.t(R.string.delete_reminder), Ui.RED);
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setMessage(L.t(R.string.delete_this_rem_q))
                    .setPositiveButton(L.t(R.string.delete), (d, w) -> {
                        Scheduler.cancelReminder(this, r.id);
                        Store.deleteReminder(this, r.id);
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

    private void pickDate(int idx) {
        Calendar today = Calendar.getInstance();
        if (idx == 0 || idx == 1) {
            cal.set(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.get(Calendar.DAY_OF_MONTH));
            if (idx == 1) cal.add(Calendar.DAY_OF_MONTH, 1);
            updateWhen();
            return;
        }
        DatePickerDialog d = new DatePickerDialog(this, (dp, y, m, day) -> {
            cal.set(y, m, day);
            updateWhen();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMinDate(today.getTimeInMillis() - 1000);
        d.show();
    }

    private int dayDiff() {
        Calendar a = Calendar.getInstance();
        a.set(Calendar.HOUR_OF_DAY, 0);
        a.set(Calendar.MINUTE, 0);
        a.set(Calendar.SECOND, 0);
        a.set(Calendar.MILLISECOND, 0);
        Calendar b = (Calendar) cal.clone();
        b.set(Calendar.HOUR_OF_DAY, 0);
        b.set(Calendar.MINUTE, 0);
        b.set(Calendar.SECOND, 0);
        b.set(Calendar.MILLISECOND, 0);
        return (int) Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400000.0);
    }

    private void updateWhen() {
        int diff = dayDiff();
        int sel = diff == 0 ? 0 : diff == 1 ? 1 : 2;
        SimpleDateFormat f = new SimpleDateFormat(L.t(R.string.date_short_fmt), L.locale());
        for (int i = 0; i < 3; i++) {
            boolean on = i == sel;
            dateChips[i].setBackground(on ? Ui.ripple(Ui.gradient(this, 16, Ui.GRADIENT), Ui.dp(this, 16))
                    : Ui.ripple(Ui.stroked(this, Ui.SURFACE, 16, Ui.STROKE), Ui.dp(this, 16)));
            dateChips[i].setTextColor(on ? Ui.ON_ACCENT : Ui.SUB);
        }
        dateChips[2].setText(sel == 2 ? f.format(cal.getTime()) : L.t(R.string.other_date));
        long ms = cal.getTimeInMillis() - System.currentTimeMillis();
        whenTv.setText(ms > 0 ? L.t(R.string.reminder_in, Ui.inDuration(ms)) : L.t(R.string.time_passed));
        whenTv.setTextColor(ms > 0 ? Ui.ACCENT : Ui.RED);
    }

    private void save() {
        String title = titleEt.getText().toString().trim();
        if (title.isEmpty()) {
            titleEt.setError(L.t(R.string.rem_title_error));
            titleEt.requestFocus();
            Ui.shake(titleEt);
            titleEt.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            return;
        }
        long now = System.currentTimeMillis();
        long t = cal.getTimeInMillis();
        if (r.repeat == 0 && t <= now) {
            Ui.shake(whenTv);
            Toast.makeText(this, L.t(R.string.picked_time_passed), Toast.LENGTH_LONG).show();
            return;
        }
        r.title = title;
        r.note = noteEt.getText().toString().trim();
        r.anchorDay = cal.get(Calendar.DAY_OF_MONTH);
        r.time = Scheduler.advance(t, r.repeat, now, r.anchorDay);
        r.sound = picker.sound;
        r.enabled = true;
        if (isNew) r.id = Store.newId(this);
        Scheduler.schedule(this, r);
        Store.saveReminder(this, r);
        Toast.makeText(this, L.t(R.string.reminder_in, Ui.inDuration(r.time - now)), Toast.LENGTH_LONG).show();
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (picker != null) picker.stopPreview();
    }
}
