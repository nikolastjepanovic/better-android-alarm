package app.budilica;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(L.wrap(base)); // jezik odabran u aplikaciji
    }
    private static final int[] TITLES = {R.string.tab_alarms, R.string.tab_reminders, R.string.tab_settings};
    private static final int[] ICONS = {R.drawable.ic_alarm, R.drawable.ic_reminder, R.drawable.ic_settings};

    private int tab;
    private long resumedAt;
    /** Posebno dopuštenje koje je korisnik upravo otišao uključiti (0 = nijedno, 1 = prikaz preko aplikacija, 2 = cijeli zaslon). */
    private int pendingPerm;
    private LinearLayout content;
    private ScrollView scroll;
    private TextView titleTv, greetTv;
    private View fab;
    private final View[] navPills = new View[3];
    private final ImageView[] navIcons = new ImageView[3];
    private final TextView[] navLabels = new TextView[3];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Notifs.ensureChannels(this);
        tab = b != null ? b.getInt("tab", 0) : getIntent().getIntExtra("tab", 0);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        // blagi narančasti sjaj u gornjem kutu
        View glow = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[]{0x263EE58A, 0x003EE58A});
        g.setGradientRadius(Ui.dp(this, 260));
        glow.setBackground(g);
        root.addView(glow, new FrameLayout.LayoutParams(Ui.dp(this, 520), Ui.dp(this, 520), Gravity.TOP | Gravity.END));
        glow.setTranslationX(Ui.dp(this, 200));
        glow.setTranslationY(-Ui.dp(this, 240));

        MaxWidthLayout col = new MaxWidthLayout(this, 720);
        root.addView(col, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH, Gravity.CENTER_HORIZONTAL));

        LinearLayout header = Ui.v(this);
        header.setPadding(Ui.dp(this, 24), Ui.dp(this, 22), Ui.dp(this, 24), Ui.dp(this, 6));
        greetTv = Ui.text(this, "", 14, Ui.SUB);
        header.addView(greetTv);
        titleTv = Ui.text(this, "", 34, Ui.TEXT, Ui.MEDIUM);
        titleTv.setPadding(0, Ui.dp(this, 6), 0, 0);
        header.addView(titleTv);
        col.addView(header);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        Ui.noFocusHighlight(scroll);
        content = Ui.v(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 110));
        scroll.addView(content, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));
        col.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        col.addView(bottomNav());

        // plutajući gumb "+"
        FrameLayout f = new FrameLayout(this);
        int fs = Ui.dp(this, 62);
        f.setBackground(Ui.ripple(fabBg(), fs / 2f));
        f.setElevation(Ui.dp(this, 10));
        Ui.glowShadow(f);
        ImageView plus = Ui.icon(this, R.drawable.ic_add, Ui.ON_ACCENT, 28);
        f.addView(plus, new FrameLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28), Gravity.CENTER));
        f.setContentDescription(L.t(R.string.add));
        f.setClickable(true);
        f.setOnClickListener(v -> {
            if (tab == 0) startActivity(new Intent(this, AlarmEditActivity.class));
            else startActivity(new Intent(this, ReminderEditActivity.class));
        });
        Ui.pressable(f);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(fs, fs, Gravity.BOTTOM | Gravity.END);
        flp.rightMargin = Ui.dp(this, 22);
        flp.bottomMargin = Ui.dp(this, 96);
        root.addView(f, flp);
        fab = f;

        setContentView(root);

        if (b == null && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !Store.getFlag(this, "askedNotif")) {
            Store.setFlag(this, "askedNotif", true);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private android.graphics.drawable.Drawable fabBg() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, Ui.GRADIENT);
        d.setShape(GradientDrawable.OVAL);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66FFFFFF, 0x10FFFFFF, 0x00FFFFFF});
        sheen.setShape(GradientDrawable.OVAL);
        GradientDrawable edge = new GradientDrawable();
        edge.setShape(GradientDrawable.OVAL);
        edge.setStroke(Math.max(1, Ui.dp(this, 1)), 0x50FFFFFF);
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{d, sheen, edge});
    }

    private View bottomNav() {
        LinearLayout outer = Ui.v(this);
        View line = new View(this);
        line.setBackgroundColor(Ui.STROKE);
        outer.addView(line, new LinearLayout.LayoutParams(Ui.MATCH, Math.max(1, Ui.dp(this, 1))));
        LinearLayout nav = Ui.h(this);
        nav.setBackgroundColor(0xFF0A0E0C);
        outer.addView(nav, Ui.lp(Ui.MATCH, Ui.WRAP));
        nav.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10));
        for (int i = 0; i < 3; i++) {
            LinearLayout item = Ui.v(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
            item.setBackground(Ui.press(this, 0x00000000, 20));
            item.setContentDescription(L.t(TITLES[i]));
            FrameLayout iconBox = new FrameLayout(this);
            View pill = new View(this);
            pill.setBackground(Ui.stroked(this, 0x263EE58A, 16, 0x553EE58A));
            iconBox.addView(pill, new FrameLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 32), Gravity.CENTER));
            ImageView ic = Ui.icon(this, ICONS[i], Ui.SUB, 22);
            iconBox.addView(ic, new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
            item.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 32)));
            TextView lbl = Ui.text(this, L.t(TITLES[i]), 12, Ui.SUB, Ui.MEDIUM);
            lbl.setPadding(0, Ui.dp(this, 4), 0, 0);
            lbl.setMaxLines(1);
            lbl.setGravity(Gravity.CENTER);
            item.addView(lbl);
            navPills[i] = pill;
            navIcons[i] = ic;
            navLabels[i] = lbl;
            final int idx = i;
            item.setOnClickListener(v -> switchTab(idx));
            nav.addView(item, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        }
        return outer;
    }

    private void switchTab(int idx) {
        if (idx == tab) {
            scroll.smoothScrollTo(0, 0);
            return;
        }
        tab = idx;
        scroll.scrollTo(0, 0);
        render(true);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.hasExtra("tab")) tab = intent.getIntExtra("tab", 0);
        render(true);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumedAt = SystemClock.uptimeMillis();
        RingService.reconcile(this);
        Scheduler.scheduleAll(this);
        render(true);
        int p = pendingPerm;
        pendingPerm = 0;
        // Android 13+ blokira neka dopuštenja aplikacijama koje nisu instalirane s Google Playa
        // ("ograničene postavke"); ako se korisnik vratio bez dopuštenja, objasni kako ga otključati.
        if (p != 0 && Build.VERSION.SDK_INT >= 33 && !(p == 1 ? Perms.overlay(this) : Perms.fullScreen(this))) {
            restrictedHelp(p == 1);
        }
    }

    private void restrictedHelp(boolean optional) {
        String msg = L.t(R.string.restricted_msg, L.t(R.string.perm_enable));
        if (optional) msg += "\n\n" + L.t(R.string.restricted_optional);
        new AlertDialog.Builder(this)
                .setTitle(L.t(R.string.restricted_title))
                .setMessage(msg)
                .setPositiveButton(L.t(R.string.open_app_info), (d, w) -> Perms.openAppSettings(this))
                .setNegativeButton(L.t(R.string.close), null)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        render(false);
    }

    private void render(boolean animate) {
        greetTv.setText(Ui.greeting());
        titleTv.setText(L.t(TITLES[tab]));
        for (int i = 0; i < 3; i++) {
            boolean on = i == tab;
            navIcons[i].setColorFilter(on ? Ui.TEXT : Ui.SUB);
            navLabels[i].setTextColor(on ? Ui.TEXT : Ui.SUB);
            View p = navPills[i];
            p.animate().cancel();
            if (on) {
                p.setVisibility(View.VISIBLE);
                if (animate) {
                    p.setScaleX(0.4f);
                    p.setAlpha(0f);
                    p.animate().scaleX(1f).alpha(1f).setDuration(320)
                            .setInterpolator(new OvershootInterpolator(1.6f)).start();
                } else {
                    p.setScaleX(1f);
                    p.setAlpha(1f);
                }
            } else {
                p.setVisibility(View.INVISIBLE);
            }
        }
        boolean showFab = tab != 2;
        fab.animate().cancel();
        fab.animate().scaleX(showFab ? 1f : 0f).scaleY(showFab ? 1f : 0f).alpha(showFab ? 1f : 0f)
                .setDuration(260).setInterpolator(new DecelerateInterpolator(2f)).start();
        fab.setClickable(showFab);

        content.removeAllViews();
        if (tab != 2 && !Perms.criticalOk(this)) content.addView(banner(), gap(12));
        if (tab == 0) renderAlarms();
        else if (tab == 1) renderReminders();
        else renderSettings();
        if (animate) Ui.stagger(content, 0);
    }

    private LinearLayout.LayoutParams gap(int bottomDp) {
        return Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 0, 0, bottomDp);
    }

    private View banner() {
        LinearLayout card = Ui.h(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.ripple(Ui.stroked(this, 0xFF2A1218, 20, 0xFF5A2430), Ui.dp(this, 20)));
        int p = Ui.dp(this, 16);
        card.setPadding(p, p, p, p);
        card.addView(Ui.icon(this, R.drawable.ic_warning, Ui.RED, 26));
        LinearLayout texts = Ui.v(this);
        texts.setPadding(Ui.dp(this, 14), 0, 0, 0);
        texts.addView(Ui.text(this, L.t(R.string.perm_banner_title), 15, Ui.TEXT, Ui.MEDIUM));
        TextView d = Ui.text(this, L.t(R.string.perm_banner_text), 13, 0xFFFFB3BC);
        d.setPadding(0, Ui.dp(this, 3), 0, 0);
        texts.addView(d);
        card.addView(texts, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        card.setOnClickListener(v -> switchTab(2));
        Ui.pressable(card);
        return card;
    }

    // ---------------- alarmi ----------------

    private void renderAlarms() {
        List<Store.Alarm> list = Store.alarms(this);
        Collections.sort(list, (x, y) -> (x.hour * 60 + x.minute) - (y.hour * 60 + y.minute));
        if (list.isEmpty()) {
            content.addView(empty(R.drawable.ic_alarm, L.t(R.string.empty_alarms_title),
                    L.t(R.string.empty_alarms_text)));
            return;
        }
        long next = Scheduler.nextEnabledAlarm(this);
        if (next > 0) content.addView(hero(next), gap(12));
        if (next > 0 || Scheduler.pausedUntil(this) > 0) content.addView(skipTodayCard(), gap(18));
        LinearLayout head = Ui.h(this);
        head.setGravity(Gravity.BOTTOM);
        head.addView(Ui.label(this, L.t(R.string.all_alarms)), new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        LinearLayout bulk = Ui.h(this);
        bulk.setGravity(Gravity.CENTER_VERTICAL);
        bulk.setBackground(Ui.ripple(Ui.stroked(this, Ui.SURFACE, 16, Ui.STROKE), Ui.dp(this, 16)));
        bulk.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        bulk.addView(Ui.icon(this, R.drawable.ic_tune, Ui.ACCENT, 18));
        TextView bt = Ui.text(this, L.t(R.string.edit_many), 13, Ui.TEXT, Ui.MEDIUM);
        bt.setPadding(Ui.dp(this, 8), 0, 0, 0);
        bulk.addView(bt);
        bulk.setContentDescription(L.t(R.string.bulk_edit_cd));
        bulk.setOnClickListener(v -> startActivity(new Intent(this, BulkEditActivity.class)));
        Ui.pressable(bulk);
        head.addView(bulk, Ui.lp(this, Ui.WRAP, Ui.WRAP, 0, 0, 0, 6));
        content.addView(head);
        for (Store.Alarm a : list) content.addView(alarmCard(a), gap(12));
    }

    private View hero(long next) {
        LinearLayout card = Ui.v(this);
        // staklena kartica sa zelenim neon rubom
        card.setBackground(Ui.stroked(this, Ui.SURFACE, 28, 0x553EE58A));
        card.setElevation(Ui.dp(this, 8));
        Ui.glowShadow(card);
        int p = Ui.dp(this, 22);
        card.setPadding(p, p, p, p);
        LinearLayout top = Ui.h(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.icon(this, R.drawable.ic_alarm, Ui.ACCENT, 18));
        TextView lbl = Ui.text(this, L.t(R.string.next_alarm), 12, Ui.ACCENT, Ui.MEDIUM);
        lbl.setLetterSpacing(0.12f);
        lbl.setPadding(Ui.dp(this, 8), 0, 0, 0);
        top.addView(lbl);
        card.addView(top);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(next);
        TextView t = Ui.text(this, Ui.time(this, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)),
                60, Ui.ACCENT, Ui.LIGHT);
        Ui.neon(t, 16);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        card.addView(t);
        String day = new SimpleDateFormat("EEEE", L.locale()).format(new Date(next));
        card.addView(Ui.text(this, capital(day) + " · " + Ui.inDuration(next - System.currentTimeMillis()),
                15, Ui.SUB, Ui.MEDIUM));
        return card;
    }

    /** "Danas više ne zvoni": isključi sve alarme do ponoći, ili ih ponovno uključi. */
    private View skipTodayCard() {
        boolean paused = Scheduler.pausedUntil(this) > 0;
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, L.t(paused ? R.string.paused_title : R.string.skip_today), 16, Ui.TEXT, Ui.MEDIUM));
        TextView d = Ui.text(this, L.t(paused ? R.string.paused_d : R.string.skip_today_d), 13, Ui.SUB);
        d.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(d);
        TextView b = Ui.ghostButton(this, L.t(paused ? R.string.resume_now : R.string.skip_today_button),
                paused ? Ui.ACCENT : Ui.TEXT);
        b.setOnClickListener(v -> {
            if (Scheduler.pausedUntil(this) > 0) {
                Scheduler.resumeToday(this);
                toast(L.t(R.string.resumed_toast));
                render(false);
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle(L.t(R.string.skip_today_q))
                    .setMessage(L.t(R.string.skip_today_d))
                    .setPositiveButton(L.t(R.string.skip_today_button), (dl, w) -> {
                        Scheduler.skipToday(this);
                        toast(L.t(R.string.skipped_toast));
                        render(false);
                    })
                    .setNegativeButton(L.t(R.string.cancel), null)
                    .show();
        });
        card.addView(b, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 14, 0, 0));
        return card;
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private View alarmCard(Store.Alarm a) {
        LinearLayout card = Ui.v(this);
        card.setBackground(Ui.cardBg(this, 24));
        card.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));

        LinearLayout row = Ui.h(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout left = Ui.v(this);
        TextView t = Ui.text(this, Ui.time(this, a.hour, a.minute), 44, Ui.TEXT, Ui.LIGHT);
        left.addView(t);
        String sub = (a.label.isEmpty() ? L.t(R.string.alarm) : a.label) + "  ·  " + Ui.days(a.days);
        TextView s = Ui.text(this, sub, 14, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        s.setMaxLines(2);
        left.addView(s);
        row.addView(left, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));

        Toggle sw = new Toggle(this);
        sw.setChecked(a.enabled, false);
        sw.setContentDescription(L.t(R.string.toggle_alarm_cd, Ui.time(this, a.hour, a.minute)));
        sw.setListener((v, on) -> {
            Store.Alarm x = Store.alarm(this, a.id);
            if (x == null) return;
            x.enabled = on;
            Scheduler.schedule(this, x);
            Store.saveAlarm(this, x);
            card.animate().alpha(on ? 1f : 0.5f).setDuration(250).start();
            if (on) toast(L.t(R.string.alarm_rings_in, Ui.inDuration(x.nextTrigger - System.currentTimeMillis())));
            v.postDelayed(() -> render(false), 300);
        });
        row.addView(sw);
        card.addView(row);

        // dani u tjednu
        LinearLayout days = Ui.h(this);
        days.setPadding(0, Ui.dp(this, 12), 0, 0);
        for (int i = 0; i < 7; i++) {
            boolean on = a.days == 0 || (a.days & (1 << i)) != 0;
            TextView d = Ui.text(this, Ui.dayLetter(i), 12, a.days == 0 ? Ui.MUTED : (on ? Ui.ACCENT : Ui.MUTED), Ui.MEDIUM);
            d.setGravity(Gravity.CENTER);
            days.addView(d, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.WRAP));
        }
        if (a.quiz) {
            View spacer = new View(this);
            days.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
            TextView q = Ui.text(this, L.t(R.string.quiz_chip, Quiz.levels()[Math.max(0, Math.min(2, a.difficulty))]), 12, Ui.SUB, Ui.MEDIUM);
            q.setBackground(Ui.round(Ui.SURFACE2, Ui.dp(this, 10)));
            q.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
            days.addView(q);
        }
        card.addView(days);
        card.setAlpha(a.enabled ? 1f : 0.5f);

        card.setOnClickListener(v -> startActivity(new Intent(this, AlarmEditActivity.class).putExtra("id", a.id)));
        card.setOnLongClickListener(v -> {
            confirmDelete(L.t(R.string.delete_alarm_q, Ui.time(this, a.hour, a.minute)), () -> {
                Scheduler.cancelAlarm(this, a.id);
                Store.deleteAlarm(this, a.id);
                card.animate().alpha(0f).translationX(card.getWidth()).setDuration(260)
                        .withEndAction(() -> render(false)).start();
            });
            return true;
        });
        Ui.pressable(card);
        return card;
    }

    // ---------------- podsjetnici ----------------

    private void renderReminders() {
        List<Store.Reminder> list = Store.reminders(this);
        Collections.sort(list, (x, y) -> {
            if (x.enabled != y.enabled) return x.enabled ? -1 : 1;
            return Long.compare(x.time, y.time);
        });
        if (list.isEmpty()) {
            content.addView(empty(R.drawable.ic_reminder, L.t(R.string.empty_rem_title),
                    L.t(R.string.empty_rem_text)));
            return;
        }
        for (Store.Reminder r : list) content.addView(reminderCard(r), gap(12));
    }

    static String repeatName(int r) {
        switch (r) {
            case 1: return L.t(R.string.every_day);
            case 2: return L.t(R.string.every_week);
            case 3: return L.t(R.string.every_month);
            default: return L.t(R.string.once);
        }
    }

    private View reminderCard(Store.Reminder r) {
        LinearLayout card = Ui.h(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.cardBg(this, 24));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        boolean past = !r.enabled || r.time <= System.currentTimeMillis();

        FrameLayout ib = new FrameLayout(this);
        ib.setBackground(Ui.round(r.loud ? 0x263EE58A : Ui.SURFACE2, Ui.dp(this, 14)));
        ib.addView(Ui.icon(this, r.loud ? R.drawable.ic_alarm : R.drawable.ic_reminder,
                r.loud ? Ui.ACCENT : Ui.SUB, 22), new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
        card.addView(ib, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));

        LinearLayout left = Ui.v(this);
        left.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        TextView title = Ui.text(this, r.title, 16, Ui.TEXT, Ui.MEDIUM);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        left.addView(title);
        SimpleDateFormat f = new SimpleDateFormat(L.t(R.string.date_card_fmt), L.locale());
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(r.time);
        String when = f.format(new Date(r.time)) + ", " + Ui.time(this,
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
        String sub = (past && r.repeat == 0 ? L.t(R.string.done_prefix) : "") + when + " · " + repeatName(r.repeat);
        TextView s = Ui.text(this, sub, 13, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 3), 0, 0);
        left.addView(s);
        if (!r.note.isEmpty()) {
            TextView n = Ui.text(this, r.note, 13, Ui.MUTED);
            n.setMaxLines(2);
            n.setPadding(0, Ui.dp(this, 3), 0, 0);
            n.setEllipsize(android.text.TextUtils.TruncateAt.END);
            left.addView(n);
        }
        card.addView(left, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));

        Toggle sw = new Toggle(this);
        sw.setChecked(r.enabled, false);
        sw.setContentDescription(L.t(R.string.toggle_rem_cd, r.title));
        sw.setListener((v, on) -> {
            Store.Reminder x = Store.reminder(this, r.id);
            if (x == null) return;
            if (on && x.repeat == 0 && x.time <= System.currentTimeMillis()) {
                toast(L.t(R.string.rem_time_passed));
                v.postDelayed(() -> render(false), 300);
                return;
            }
            x.enabled = on;
            Scheduler.schedule(this, x);
            Store.saveReminder(this, x);
            v.postDelayed(() -> render(false), 300);
        });
        card.addView(sw);
        card.setAlpha(past ? 0.55f : 1f);

        card.setOnClickListener(v -> startActivity(new Intent(this, ReminderEditActivity.class).putExtra("id", r.id)));
        card.setOnLongClickListener(v -> {
            confirmDelete(L.t(R.string.delete_rem_q, r.title), () -> {
                Scheduler.cancelReminder(this, r.id);
                Store.deleteReminder(this, r.id);
                card.animate().alpha(0f).translationX(card.getWidth()).setDuration(260)
                        .withEndAction(() -> render(false)).start();
            });
            return true;
        });
        Ui.pressable(card);
        return card;
    }

    // ---------------- postavke ----------------

    private void renderSettings() {
        content.addView(Ui.label(this, L.t(R.string.language)));
        content.addView(Ui.segmented(this, L.LANG_NAMES, L.langIndex(this), i -> {
            if (L.LANGS[i].equals(Store.getLang(this))) return;
            Store.setLang(this, L.LANGS[i]);
            L.init(this);
            Notifs.ensureChannels(this); // nazivi kanala obavijesti na novom jeziku
            content.postDelayed(this::recreate, 280); // neka se indikator stigne pomaknuti
        }));

        content.addView(Ui.label(this, L.t(R.string.perm_required)));
        LinearLayout g1 = group();
        permRow(g1, Perms.notifications(this), L.t(R.string.perm_notif),
                L.t(R.string.perm_notif_d), () -> Perms.fixNotifications(this));
        permRow(g1, Perms.exact(this), L.t(R.string.perm_exact),
                L.t(R.string.perm_exact_d), () -> Perms.fixExact(this));
        permRow(g1, Perms.fullScreen(this), L.t(R.string.perm_full),
                L.t(R.string.perm_full_d), () -> {
                    pendingPerm = 2;
                    Perms.fixFullScreen(this);
                });
        content.addView(g1);

        content.addView(Ui.label(this, L.t(R.string.perm_recommended)));
        LinearLayout g2 = group();
        permRow(g2, Perms.battery(this), L.t(R.string.perm_battery),
                L.t(R.string.perm_battery_d), () -> Perms.fixBattery(this));
        permRow(g2, Perms.overlay(this), L.t(R.string.perm_overlay),
                L.t(R.string.perm_overlay_d), () -> {
                    pendingPerm = 1;
                    Perms.fixOverlay(this);
                });
        if (Perms.hasAutostart()) {
            permRow(g2, Store.getFlag(this, "autostartSeen"), L.t(R.string.perm_autostart, Build.MANUFACTURER),
                    L.t(R.string.perm_autostart_d), () -> {
                        Store.setFlag(this, "autostartSeen", true);
                        Perms.openAutostart(this);
                    });
        }
        content.addView(g2);

        content.addView(Ui.label(this, L.t(R.string.check)));
        LinearLayout test = Ui.card(this);
        test.addView(Ui.text(this, L.t(R.string.test_alarm), 17, Ui.TEXT, Ui.MEDIUM));
        TextView d = Ui.text(this, L.t(R.string.test_alarm_d), 14, Ui.SUB);
        d.setPadding(0, Ui.dp(this, 6), 0, 0);
        test.addView(d);
        TextView btn = Ui.primaryButton(this, L.t(R.string.test_button));
        btn.setOnClickListener(v -> {
            // zaštita od dodira koji "propadne" s ekrana alarma koji se upravo zatvorio
            if (SystemClock.uptimeMillis() - resumedAt < 1500) return;
            if (RingService.current != null || Store.getRinging(this) != null) {
                toast(L.t(R.string.already_ringing));
                return;
            }
            Scheduler.scheduleTest(this, 10_000);
            toast(L.t(R.string.test_scheduled));
        });
        test.addView(btn, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 16, 0, 0));
        content.addView(test);

        content.addView(Ui.label(this, L.t(R.string.updates)));
        LinearLayout upd = Ui.card(this);
        upd.addView(Ui.text(this, L.t(R.string.version_n, Updater.installedVersion(this)), 17, Ui.TEXT, Ui.MEDIUM));
        TextView ud = Ui.text(this, L.t(R.string.updates_d), 14, Ui.SUB);
        ud.setPadding(0, Ui.dp(this, 6), 0, 0);
        upd.addView(ud);
        TextView ub = Ui.ghostButton(this, L.t(R.string.check_updates), Ui.TEXT);
        ub.setOnClickListener(v -> checkForUpdates());
        upd.addView(ub, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, 16, 0, 0));
        content.addView(upd);

        content.addView(Ui.label(this, L.t(R.string.how_it_works)));
        LinearLayout info = group();
        infoRow(info, L.t(R.string.info_loud), L.t(R.string.info_loud_d));
        infoRow(info, L.t(R.string.info_quiz), L.t(R.string.info_quiz_d));
        infoRow(info, L.t(R.string.info_queue), L.t(R.string.info_queue_d));
        infoRow(info, L.t(R.string.info_power), L.t(R.string.info_power_d));
        infoRow(info, L.t(R.string.info_limit), L.t(R.string.info_limit_d));
        content.addView(info);
    }

    // ---------------- ažuriranje ----------------

    private boolean updateBusy;

    private void checkForUpdates() {
        if (updateBusy) return;
        updateBusy = true;
        toast(L.t(R.string.update_checking));
        new Thread(() -> {
            Updater.Release r = null;
            boolean failed = false;
            try {
                r = Updater.fetchLatest();
            } catch (Exception e) {
                failed = true;
            }
            final Updater.Release rel = r;
            final boolean err = failed;
            runOnUiThread(() -> {
                updateBusy = false;
                if (isFinishing()) return;
                if (err) {
                    info(L.t(R.string.update_check_failed));
                } else if (!Updater.isNewer(rel, this)) {
                    toast(L.t(R.string.update_latest, Updater.installedVersion(this)));
                } else {
                    offerUpdate(rel);
                }
            });
        }, "update-check").start();
    }

    private void offerUpdate(Updater.Release r) {
        String notes = r.notes.length() > 1200 ? r.notes.substring(0, 1200) + "…" : r.notes;
        String msg = L.t(R.string.update_available_d, Updater.installedVersion(this), r.version);
        if (!notes.isEmpty()) msg += "\n\n" + notes;
        new AlertDialog.Builder(this)
                .setTitle(L.t(R.string.update_available, r.version))
                .setMessage(msg)
                .setPositiveButton(L.t(R.string.update_now), (d, w) -> startUpdate(r))
                .setNegativeButton(L.t(R.string.later), null)
                .show();
    }

    private void startUpdate(Updater.Release r) {
        // instalacija zamjenjuje aplikaciju, pa ne usred zvonjave
        if (RingService.current != null || Store.getRinging(this) != null) {
            toast(L.t(R.string.already_ringing));
            return;
        }
        // Android 8+: korisnik mora dopustiti ovoj aplikaciji da instalira ažuriranja
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this)
                    .setTitle(L.t(R.string.update_allow_title))
                    .setMessage(L.t(R.string.update_allow_msg))
                    .setPositiveButton(L.t(R.string.open_settings), (d, w) -> {
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    android.net.Uri.parse("package:" + getPackageName())));
                        } catch (Exception e) {
                            Perms.openAppSettings(this);
                        }
                    })
                    .setNegativeButton(L.t(R.string.cancel), null)
                    .show();
            return;
        }
        updateBusy = true;
        TextView pt = Ui.text(this, L.t(R.string.update_downloading, 0), 15, Ui.TEXT);
        int p = Ui.dp(this, 24);
        pt.setPadding(p, p, p, p);
        AlertDialog dlg = new AlertDialog.Builder(this).setView(pt).setCancelable(false).show();
        new Thread(() -> {
            String error = null;
            try {
                Updater.downloadAndInstall(getApplicationContext(), r,
                        pct -> runOnUiThread(() -> pt.setText(L.t(R.string.update_downloading, pct))));
            } catch (Exception e) {
                error = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            }
            final String err = error;
            runOnUiThread(() -> {
                updateBusy = false;
                try {
                    dlg.dismiss();
                } catch (Exception ignored) {
                }
                if (err != null && !isFinishing()) info(L.t(R.string.update_failed, err));
            });
        }, "update-download").start();
    }

    private void info(String msg) {
        new AlertDialog.Builder(this).setMessage(msg).setPositiveButton(L.t(R.string.close), null).show();
    }

    private LinearLayout group() {
        LinearLayout g = Ui.v(this);
        g.setBackground(Ui.stroked(this, Ui.SURFACE, 24, Ui.STROKE));
        g.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return g;
    }

    private void permRow(LinearLayout group, boolean ok, String title, String desc, Runnable fix) {
        if (group.getChildCount() > 0) group.addView(divider());
        LinearLayout row = Ui.h(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        row.setMinimumHeight(Ui.dp(this, 64));

        FrameLayout icon = new FrameLayout(this);
        int s = Ui.dp(this, 32);
        icon.setBackground(Ui.round(ok ? 0x2636D399 : 0x2EFF5C6C, s / 2f));
        icon.addView(Ui.icon(this, ok ? R.drawable.ic_check : R.drawable.ic_warning, ok ? Ui.GREEN : Ui.RED, 18),
                new FrameLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18), Gravity.CENTER));
        row.addView(icon, new LinearLayout.LayoutParams(s, s));

        LinearLayout texts = Ui.v(this);
        texts.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        texts.addView(Ui.text(this, title, 15, Ui.TEXT, Ui.MEDIUM));
        TextView d = Ui.text(this, desc, 13, Ui.SUB);
        d.setPadding(0, Ui.dp(this, 3), 0, 0);
        texts.addView(d);
        row.addView(texts, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));

        if (!ok) {
            TextView b = Ui.text(this, L.t(R.string.perm_enable), 13, Ui.ON_ACCENT, Ui.MEDIUM);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.ripple(Ui.gradient(this, 14, Ui.GRADIENT), Ui.dp(this, 14)));
            b.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            b.setMinHeight(Ui.dp(this, 40));
            b.setOnClickListener(v -> fix.run());
            Ui.pressable(b);
            row.addView(b, Ui.lp(Ui.WRAP, Ui.WRAP));
            row.setBackground(Ui.press(this, 0x00000000, 24));
            row.setOnClickListener(v -> fix.run());
        }
        group.addView(row);
    }

    private void infoRow(LinearLayout group, String title, String desc) {
        if (group.getChildCount() > 0) group.addView(divider());
        LinearLayout row = Ui.v(this);
        row.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14));
        row.addView(Ui.text(this, title, 15, Ui.TEXT, Ui.MEDIUM));
        TextView d = Ui.text(this, desc, 13, Ui.SUB);
        d.setPadding(0, Ui.dp(this, 4), 0, 0);
        row.addView(d);
        group.addView(row);
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(Ui.STROKE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.MATCH, Math.max(1, Ui.dp(this, 1)));
        p.leftMargin = Ui.dp(this, 62);
        v.setLayoutParams(p);
        return v;
    }

    // ---------------- pomoćno ----------------

    private View empty(int icon, String title, String desc) {
        LinearLayout box = Ui.v(this);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(this, 24), Ui.dp(this, 56), Ui.dp(this, 24), Ui.dp(this, 24));
        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(Ui.stroked(this, 0x1A3EE58A, 48, 0x443EE58A));
        circle.addView(Ui.icon(this, icon, Ui.ACCENT, 40),
                new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40), Gravity.CENTER));
        box.addView(circle, new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96)));
        TextView t = Ui.text(this, title, 20, Ui.TEXT, Ui.MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 8));
        box.addView(t);
        TextView d = Ui.text(this, desc, 14, Ui.SUB);
        d.setGravity(Gravity.CENTER);
        box.addView(d);
        return box;
    }

    private void confirmDelete(String msg, Runnable onYes) {
        new AlertDialog.Builder(this)
                .setMessage(msg)
                .setPositiveButton(L.t(R.string.delete), (d, w) -> onYes.run())
                .setNegativeButton(L.t(R.string.cancel), null)
                .show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
