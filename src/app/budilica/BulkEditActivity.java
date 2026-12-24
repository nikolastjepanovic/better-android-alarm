package app.budilica;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Skupno uređivanje: odabereš JEDNO pravilo (npr. zvuk), postaviš vrijednost
 * i primijeniš ga na sve ili odabrane alarme. Ostale postavke alarma ostaju iste.
 */
public class BulkEditActivity extends Activity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(L.wrap(base)); // jezik odabran u aplikaciji
    }
    private static final int[] RULES = {
            R.string.rule_sound, R.string.rule_label, R.string.rule_quiz, R.string.rule_difficulty,
            R.string.rule_tasks, R.string.rule_vibration, R.string.rule_repeat, R.string.rule_enabled,
            R.string.rule_shift, R.string.rule_ring_for};
    private static final int[] RULE_DESC = {
            R.string.rule_sound_d, R.string.rule_label_d, R.string.rule_quiz_d, R.string.rule_difficulty_d,
            R.string.rule_tasks_d, R.string.rule_vibration_d, R.string.rule_repeat_d, R.string.rule_enabled_d,
            R.string.rule_shift_d, R.string.rule_ring_for_d};
    private static final int[] SHIFTS = {-30, -15, -5, 5, 15, 30};

    private int rule = 0;
    private final TextView[] ruleViews = new TextView[RULES.length];
    private LinearLayout valueBox, targetBox;
    private TextView applyBtn, ruleHint;

    // vrijednosti pravila
    private SoundPicker picker;
    private EditText labelEt;
    private boolean quiz = true, vibrate = true, enable = true;
    private int difficulty = 0, tasks = 1, days = 31, shiftIdx = 3, ringMinutes = 0;
    private final TextView[] dayViews = new TextView[7];

    private List<Store.Alarm> alarms;
    private final Set<Integer> selected = new HashSet<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        alarms = Store.alarms(this);
        Collections.sort(alarms, (x, y) -> (x.hour * 60 + x.minute) - (y.hour * 60 + y.minute));
        for (Store.Alarm a : alarms) selected.add(a.id);
        picker = new SoundPicker(this, "zvono", null, null, true);
        build();
    }

    private void build() {
        LinearLayout outer = Ui.v(this);
        outer.setBackgroundColor(Ui.BG);
        outer.addView(Ui.topBar(this, L.t(R.string.bulk_title)));

        MaxWidthLayout col = new MaxWidthLayout(this, 640);
        int p = Ui.dp(this, 16);
        col.setPadding(p, 0, p, Ui.dp(this, 32));

        TextView intro = Ui.text(this, L.t(R.string.bulk_intro), 14, Ui.SUB);
        intro.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        col.addView(intro);

        // 1) pravilo
        col.addView(step("1", L.t(R.string.bulk_step1)));
        LinearLayout grid = Ui.v(this);
        LinearLayout row = null;
        for (int i = 0; i < RULES.length; i++) {
            if (i % 3 == 0) {
                row = Ui.h(this);
                grid.addView(row);
            }
            TextView t = Ui.text(this, L.t(RULES[i]), 13, Ui.SUB, Ui.MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dp(this, 52));
            t.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
            final int idx = i;
            t.setOnClickListener(v -> {
                if (rule == idx) return;
                rule = idx;
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                paintRules();
                Ui.pop(v);
                renderValue(true);
            });
            Ui.pressable(t);
            ruleViews[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
            int m = Ui.dp(this, 4);
            lp.setMargins(m, m, m, m);
            row.addView(t, lp);
        }
        col.addView(grid);
        ruleHint = Ui.text(this, "", 13, Ui.MUTED);
        ruleHint.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), 0, 0);
        col.addView(ruleHint);
        paintRules();

        // 2) vrijednost
        col.addView(step("2", L.t(R.string.bulk_step2)));
        valueBox = Ui.v(this);
        col.addView(valueBox, Ui.lp(Ui.MATCH, Ui.WRAP));
        renderValue(false);

        // 3) alarmi
        col.addView(step("3", L.t(R.string.bulk_step3)));
        targetBox = Ui.v(this);
        col.addView(targetBox, Ui.lp(Ui.MATCH, Ui.WRAP));
        renderTargets();

        applyBtn = Ui.primaryButton(this, "");
        applyBtn.setOnClickListener(v -> apply());
        col.addView(applyBtn, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 28, 0, 0));
        updateApply();

        outer.addView(Ui.page(this, col), new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        setContentView(outer);
        Ui.stagger(col, 0);
    }

    private View step(String n, String title) {
        LinearLayout r = Ui.h(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 4), Ui.dp(this, 26), 0, Ui.dp(this, 12));
        TextView num = Ui.text(this, n, 13, Ui.ON_ACCENT, Ui.MEDIUM);
        num.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, Ui.GRADIENT);
        g.setShape(GradientDrawable.OVAL);
        num.setBackground(g);
        int s = Ui.dp(this, 26);
        r.addView(num, new LinearLayout.LayoutParams(s, s));
        TextView t = Ui.text(this, title, 17, Ui.TEXT, Ui.MEDIUM);
        t.setPadding(Ui.dp(this, 12), 0, 0, 0);
        r.addView(t);
        return r;
    }

    private void paintRules() {
        for (int i = 0; i < ruleViews.length; i++) {
            boolean on = i == rule;
            ruleViews[i].setBackground(on ? Ui.ripple(Ui.gradient(this, 16, Ui.GRADIENT), Ui.dp(this, 16))
                    : Ui.ripple(Ui.stroked(this, Ui.SURFACE, 16, Ui.STROKE), Ui.dp(this, 16)));
            ruleViews[i].setTextColor(on ? Ui.ON_ACCENT : Ui.SUB);
        }
        ruleHint.setText(L.t(RULE_DESC[rule]));
    }

    private void renderValue(boolean animate) {
        if (picker != null) picker.stopPreview();
        valueBox.removeAllViews();
        switch (rule) {
            case 0:
                valueBox.addView(picker.view());
                break;
            case 1:
                if (labelEt == null) labelEt = Ui.input(this, L.t(R.string.label_hint_short), false);
                if (labelEt.getParent() != null) ((LinearLayout) labelEt.getParent()).removeView(labelEt);
                valueBox.addView(labelEt, Ui.lp(Ui.MATCH, Ui.WRAP));
                break;
            case 2:
                valueBox.addView(Ui.segmented(this, new String[]{L.t(R.string.quiz_on), L.t(R.string.quiz_off)}, quiz ? 0 : 1,
                        i -> quiz = i == 0));
                break;
            case 3:
                valueBox.addView(Ui.segmented(this, Quiz.levels(), difficulty, i -> difficulty = i));
                break;
            case 4:
                valueBox.addView(Ui.segmented(this, new String[]{"1", "2", "3"}, tasks - 1, i -> tasks = i + 1));
                break;
            case 5:
                valueBox.addView(Ui.segmented(this, new String[]{L.t(R.string.vibration_on), L.t(R.string.vibration_off)}, vibrate ? 0 : 1,
                        i -> vibrate = i == 0));
                break;
            case 6:
                valueBox.addView(daysPicker());
                break;
            case 7:
                valueBox.addView(Ui.segmented(this, new String[]{L.t(R.string.turn_on), L.t(R.string.turn_off)}, enable ? 0 : 1,
                        i -> enable = i == 0));
                break;
            case 8: {
                String[] labels = new String[SHIFTS.length];
                for (int i = 0; i < SHIFTS.length; i++) labels[i] = (SHIFTS[i] > 0 ? "+" : "−") + Math.abs(SHIFTS[i]);
                valueBox.addView(Ui.segmented(this, labels, shiftIdx, i -> shiftIdx = i));
                TextView n = Ui.text(this, L.t(R.string.minutes), 13, Ui.MUTED);
                n.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), 0, 0);
                valueBox.addView(n);
                break;
            }
            case 9: {
                TextView hint = Ui.text(this, RingConfig.durationHint(ringMinutes), 13, Ui.MUTED);
                valueBox.addView(Ui.segmented(this, RingConfig.durationLabels(), RingConfig.durationIndex(ringMinutes), i -> {
                    ringMinutes = RingConfig.DURATIONS[i];
                    hint.setText(RingConfig.durationHint(ringMinutes));
                }));
                hint.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), 0, 0);
                valueBox.addView(hint);
                break;
            }
        }
        if (animate) {
            valueBox.setAlpha(0f);
            valueBox.setTranslationY(Ui.dp(this, 12));
            valueBox.animate().alpha(1f).translationY(0).setDuration(280).start();
        }
    }

    private View daysPicker() {
        LinearLayout box = Ui.v(this);
        LinearLayout row = Ui.h(this);
        for (int i = 0; i < 7; i++) {
            TextView d = Ui.text(this, Ui.dayLetter(i), 15, Ui.TEXT, Ui.MEDIUM);
            d.setGravity(Gravity.CENTER);
            d.setContentDescription(Ui.dayName(i));
            final int bit = 1 << i;
            d.setOnClickListener(v -> {
                days ^= bit;
                paintDays();
                Ui.pop(v);
            });
            dayViews[i] = d;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
            int m = Ui.dp(this, 3);
            lp.setMargins(m, 0, m, 0);
            row.addView(d, lp);
        }
        box.addView(row);
        LinearLayout presets = Ui.h(this);
        presets.setPadding(0, Ui.dp(this, 8), 0, 0);
        String[] names = {L.t(R.string.preset_weekdays), L.t(R.string.preset_weekend), L.t(R.string.every_day), L.t(R.string.once)};
        int[] masks = {31, 96, 127, 0};
        for (int i = 0; i < 4; i++) {
            TextView t = Ui.text(this, names[i], 12, Ui.SUB, Ui.MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dp(this, 36));
            t.setMaxLines(1);
            t.setBackground(Ui.ripple(Ui.stroked(this, 0x00000000, 12, Ui.STROKE), Ui.dp(this, 12)));
            final int mask = masks[i];
            t.setOnClickListener(v -> {
                days = mask;
                paintDays();
            });
            presets.addView(t, Ui.weight(this, 1f, 3));
        }
        box.addView(presets);
        paintDays();
        return box;
    }

    private void paintDays() {
        for (int i = 0; i < 7; i++) {
            if (dayViews[i] == null) continue;
            boolean on = (days & (1 << i)) != 0;
            dayViews[i].setBackground(on ? Ui.gradient(this, 22, Ui.GRADIENT) : Ui.stroked(this, Ui.SURFACE, 22, Ui.STROKE));
            dayViews[i].setTextColor(on ? Ui.ON_ACCENT : Ui.SUB);
        }
    }

    // ---------------- odabir alarma ----------------

    private void renderTargets() {
        targetBox.removeAllViews();
        if (alarms.isEmpty()) {
            TextView t = Ui.text(this, L.t(R.string.bulk_no_alarms), 14, Ui.SUB);
            t.setPadding(Ui.dp(this, 6), 0, 0, 0);
            targetBox.addView(t);
            return;
        }
        boolean all = selected.size() == alarms.size();
        LinearLayout quick = Ui.h(this);
        TextView allBtn = Ui.text(this, L.t(all ? R.string.deselect_all : R.string.select_all), 14, Ui.ACCENT, Ui.MEDIUM);
        allBtn.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        allBtn.setBackground(Ui.press(this, 0x00000000, 12));
        allBtn.setOnClickListener(v -> {
            if (selected.size() == alarms.size()) selected.clear();
            else for (Store.Alarm a : alarms) selected.add(a.id);
            renderTargets();
            updateApply();
        });
        quick.addView(allBtn);
        targetBox.addView(quick, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 0, 6));

        LinearLayout group = Ui.v(this);
        group.setBackground(Ui.stroked(this, Ui.SURFACE, 24, Ui.STROKE));
        group.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        for (Store.Alarm a : alarms) {
            boolean on = selected.contains(a.id);
            LinearLayout row = Ui.h(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.press(this, 0x00000000, 20));
            row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            row.setMinimumHeight(Ui.dp(this, 60));
            row.addView(checkbox(on));
            LinearLayout texts = Ui.v(this);
            texts.setPadding(Ui.dp(this, 14), 0, 0, 0);
            texts.addView(Ui.text(this, Ui.time(this, a.hour, a.minute), 22, a.enabled ? Ui.TEXT : Ui.SUB, Ui.LIGHT));
            TextView s = Ui.text(this, (a.label.isEmpty() ? L.t(R.string.alarm) : a.label) + " · " + Ui.days(a.days)
                    + (a.enabled ? "" : L.t(R.string.alarm_off_suffix)), 13, Ui.SUB);
            s.setPadding(0, Ui.dp(this, 2), 0, 0);
            texts.addView(s);
            row.addView(texts, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            row.setContentDescription(L.t(R.string.alarm_cd, Ui.time(this, a.hour, a.minute)) + (on ? L.t(R.string.selected_suffix) : ""));
            row.setOnClickListener(v -> {
                if (!selected.remove(a.id)) selected.add(a.id);
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                renderTargets();
                updateApply();
            });
            group.addView(row);
        }
        targetBox.addView(group);
    }

    private View checkbox(boolean on) {
        FrameLayout f = new FrameLayout(this);
        int s = Ui.dp(this, 24);
        if (on) {
            f.setBackground(Ui.gradient(this, 8, Ui.GRADIENT));
            f.addView(Ui.icon(this, R.drawable.ic_check, Ui.ON_ACCENT, 18),
                    new FrameLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18), Gravity.CENTER));
        } else {
            f.setBackground(Ui.stroked(this, 0x00000000, 8, Ui.MUTED));
        }
        f.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return f;
    }

    private void updateApply() {
        int n = selected.size();
        applyBtn.setText(n == 0 ? L.t(R.string.select_at_least_one) : L.t(R.string.apply_to, L.q(R.plurals.n_alarms, n)));
        applyBtn.setEnabled(n > 0);
        applyBtn.setAlpha(n > 0 ? 1f : 0.45f);
    }

    // ---------------- primjena ----------------

    private void apply() {
        if (selected.isEmpty()) return;
        String label = labelEt != null ? labelEt.getText().toString().trim() : "";
        int count = 0;
        for (Integer id : selected) {
            Store.Alarm a = Store.alarm(this, id);
            if (a == null) continue;
            switch (rule) {
                case 0:
                    a.sound = picker.sound;
                    a.soundUri = picker.uri;
                    a.soundName = picker.name;
                    break;
                case 1:
                    a.label = label;
                    break;
                case 2:
                    a.quiz = quiz;
                    break;
                case 3:
                    a.difficulty = difficulty;
                    break;
                case 4:
                    a.tasks = tasks;
                    break;
                case 5:
                    a.vibrate = vibrate;
                    break;
                case 6:
                    a.days = days;
                    break;
                case 7:
                    a.enabled = enable;
                    break;
                case 8: {
                    int raw = a.hour * 60 + a.minute + SHIFTS[shiftIdx];
                    int dayShift = raw < 0 ? -1 : (raw >= 1440 ? 1 : 0); // -1, 0 ili +1 kad prijeđe ponoć
                    int total = ((raw % 1440) + 1440) % 1440;
                    a.hour = total / 60;
                    a.minute = total % 60;
                    if (dayShift != 0 && a.days != 0) a.days = rotateDays(a.days, dayShift);
                    break;
                }
                case 9:
                    a.ringMinutes = ringMinutes;
                    break;
            }
            // vrijeme ili dani su se možda promijenili -> ponovno zakaži
            Scheduler.schedule(this, a);
            Store.saveAlarm(this, a);
            count++;
        }
        picker.stopPreview();
        Toast.makeText(this, L.t(R.string.applied, L.t(RULES[rule]), L.q(R.plurals.n_alarms, count)),
                Toast.LENGTH_LONG).show();
        finish();
    }

    /** Pomakne dane u tjednu (bit 0 = ponedjeljak) za n dana, npr. Pon 00:10 − 15 min = Ned 23:55. */
    static int rotateDays(int days, int n) {
        int out = 0;
        for (int i = 0; i < 7; i++) {
            if ((days & (1 << i)) != 0) out |= 1 << (((i + n) % 7) + 7) % 7;
        }
        return out;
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
