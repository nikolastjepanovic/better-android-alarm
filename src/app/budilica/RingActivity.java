package app.budilica;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * Ekran koji se prikaže kad alarm zvoni (i na zaključanom ekranu).
 * Raspored se prilagođava: uspravno, položeno, mali ekrani i tableti.
 */
public class RingActivity extends Activity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(L.wrap(base)); // jezik odabran u aplikaciji
    }

    static volatile boolean visible;

    private String key;
    private RingConfig cfg;
    private Quiz quiz;
    private int solved;
    private String answer = "";
    private String msg = "";
    private int msgColor = Ui.SUB;
    private boolean finishing;
    private String dismissedKey;
    private int deadTicks;
    private final Random rnd = new Random();
    private TextView clockTv, problemTv, answerTv, msgTv, progressTv;
    private View answerBox;
    private final List<ValueAnimator> anims = new ArrayList<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (clockTv != null) clockTv.setText(nowText());
            String ringing = RingService.current != null ? RingService.current : Store.getRinging(RingActivity.this);
            if (ringing == null) {
                if (!finishing) finish();
                return;
            }
            if (!ringing.equals(key)) {
                handle(null);
                return;
            }
            // servis je nestao (npr. ubio ga je sustav), a alarm nije riješen -> ponovno ga pokreni
            if (RingService.current == null && ++deadTicks >= 3) {
                deadTicks = 0;
                startRingService(ringing);
            } else if (RingService.current != null) {
                deadTicks = 0;
            }
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (b != null) {
            key = b.getString("key");
            solved = b.getInt("solved", 0);
        }
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("key", key);
        out.putInt("solved", solved);
    }

    private void handle(Intent i) {
        String ringing = RingService.current != null ? RingService.current : Store.getRinging(this);
        if (finishing) {
            // Dok se ekran zatvara, servis je možda već pokrenuo SLJEDEĆI alarm iz reda.
            // Tada prekini zatvaranje i prikaži njegov kviz.
            if (ringing == null || ringing.equals(dismissedKey)) return;
            finishing = false;
            visible = true;
            View content = findViewById(android.R.id.content);
            if (content != null) {
                content.animate().cancel();
                content.setAlpha(1f);
                content.setScaleX(1f);
                content.setScaleY(1f);
            }
            key = null;
            cfg = null;
        }
        String k = i != null ? i.getStringExtra("key") : null;
        if (ringing == null) {
            if (k != null && i.getBooleanExtra("start", false)) {
                startRingService(k);
                ringing = k;
            } else {
                finish();
                return;
            }
        } else if (RingService.current == null) {
            // servis je ubijen, a alarm još nije riješen -> ponovno ga pokreni
            startRingService(ringing);
        }
        if (!ringing.equals(key) || cfg == null) {
            boolean same = ringing.equals(key);
            key = ringing;
            cfg = RingConfig.load(this, key);
            if (cfg == null) cfg = RingConfig.fallback();
            if (!same) solved = 0;
            answer = "";
            msg = "";
            quiz = Quiz.make(cfg.difficulty, rnd);
        }
        build();
        h.removeCallbacks(tick);
        if (visible) h.postDelayed(tick, 1000);
    }

    private void startRingService(String k) {
        Intent s = new Intent(this, RingService.class).setAction(RingService.ACTION_RING).putExtra("key", k);
        try {
            Compat.startRingService(this, s);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (cfg != null && !finishing) build();
    }

    // ---------------- raspored ----------------

    private void stopAnims() {
        for (ValueAnimator a : anims) a.cancel();
        anims.clear();
    }

    private void build() {
        stopAnims();
        Configuration conf = getResources().getConfiguration();
        boolean land = conf.screenWidthDp > conf.screenHeightDp;
        // mali ekran ili povećan font -> sve manje; jako mali -> bez krugova oko sata
        boolean compact = conf.screenHeightDp < 640 || conf.fontScale > 1.15f;
        boolean tiny = conf.screenHeightDp < 520 || (conf.screenHeightDp < 640 && conf.fontScale > 1.15f);
        float s = compact ? 0.78f : 1f;

        FrameLayout frame = new FrameLayout(this);
        // pozadina koja polako "diše" između dvije tople boje
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0B2A1A, 0xFF07120D, Ui.BG});
        frame.setBackground(bg);
        ValueAnimator breathe = ValueAnimator.ofObject(new ArgbEvaluator(), 0xFF0B2A1A, 0xFF0A2228);
        breathe.setDuration(3500);
        breathe.setRepeatMode(ValueAnimator.REVERSE);
        breathe.setRepeatCount(ValueAnimator.INFINITE);
        breathe.addUpdateListener(an -> bg.setColors(new int[]{(int) an.getAnimatedValue(), 0xFF07120D, Ui.BG}));
        breathe.start();
        anims.add(breathe);

        LinearLayout root = land ? Ui.h(this) : Ui.v(this);
        int pad = Ui.dp(this, compact ? 12 : 20);
        root.setPadding(pad, pad + (land ? 0 : Ui.dp(this, 8)), pad, pad);

        // ---- gornji dio: sat s pulsirajućim krugovima ----
        LinearLayout info = Ui.v(this);
        info.setGravity(Gravity.CENTER_HORIZONTAL | (land ? Gravity.CENTER_VERTICAL : Gravity.TOP));

        FrameLayout clockBox = new FrameLayout(this);
        clockBox.setClipChildren(false);
        info.setClipChildren(false);
        root.setClipChildren(false);
        frame.setClipChildren(false);
        root.setClipToPadding(false);
        info.setClipToPadding(false);
        int ringSize = Ui.dp(this, (land ? 120 : 170) * s);
        for (int i = 0; i < (tiny ? 0 : 2); i++) {
            View ring = new View(this);
            GradientDrawable rd = new GradientDrawable();
            rd.setShape(GradientDrawable.OVAL);
            rd.setStroke(Ui.dp(this, 2), 0x773EE58A);
            ring.setBackground(rd);
            clockBox.addView(ring, new FrameLayout.LayoutParams(ringSize, ringSize, Gravity.CENTER));
            ValueAnimator p = Ui.pulse(ring, 1.9f, 2600);
            p.setStartDelay(i * 1300L);
            p.start();
            anims.add(p);
        }
        View glow = new View(this);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        gd.setColors(new int[]{0x443EE58A, 0x003EE58A});
        gd.setGradientRadius(ringSize / 1.4f);
        glow.setBackground(gd);
        clockBox.addView(glow, new FrameLayout.LayoutParams((int) (ringSize * 1.5f), (int) (ringSize * 1.5f), Gravity.CENTER));

        clockTv = Ui.text(this, nowText(), 80, Ui.TEXT, Ui.THIN);
        clockTv.setGravity(Gravity.CENTER);
        Ui.neon(clockTv, 14);
        Ui.autoSize(clockTv, 28, Math.round((land ? 50 : 64) * s));
        clockBox.addView(clockTv, new FrameLayout.LayoutParams(Ui.MATCH, Ui.dp(this, (land ? 70 : 100) * s), Gravity.CENTER));
        if (tiny) glow.setVisibility(View.GONE);
        info.addView(clockBox, new LinearLayout.LayoutParams(Ui.MATCH,
                tiny ? Ui.dp(this, (land ? 70 : 100) * s) : (int) (ringSize * (land ? 1.05f : 1.15f))));

        LinearLayout titleRow = Ui.h(this);
        titleRow.setGravity(Gravity.CENTER);
        titleRow.addView(Ui.icon(this, cfg.reminder ? R.drawable.ic_reminder : R.drawable.ic_alarm, Ui.ACCENT, 20));
        TextView title = Ui.text(this, cfg.title, 20 * s, Ui.TEXT, Ui.MEDIUM);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(Ui.dp(this, 8), 0, 0, 0);
        titleRow.addView(title);
        info.addView(titleRow, Ui.lp(Ui.MATCH, Ui.WRAP));
        if (!cfg.subtitle.isEmpty()) {
            TextView sub = Ui.text(this, cfg.subtitle, 14 * s, Ui.SUB);
            sub.setGravity(Gravity.CENTER);
            sub.setMaxLines(cfg.reminder ? 4 : 2);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            sub.setPadding(0, Ui.dp(this, 4), 0, 0);
            info.addView(sub, Ui.lp(Ui.MATCH, Ui.WRAP));
        }

        View action;
        if (cfg.quiz) {
            // ---- zadatak u "staklenoj" kartici ----
            LinearLayout qc = Ui.v(this);
            qc.setGravity(Gravity.CENTER_HORIZONTAL);
            qc.setBackground(Ui.stroked(this, 0x99151925, 26, 0x33FFFFFF));
            qc.setPadding(Ui.dp(this, 16), Ui.dp(this, 14 * s), Ui.dp(this, 16), Ui.dp(this, 14 * s));
            progressTv = Ui.text(this, "", 12, Ui.SUB, Ui.MEDIUM);
            progressTv.setLetterSpacing(0.1f);
            progressTv.setGravity(Gravity.CENTER);
            qc.addView(progressTv, Ui.lp(Ui.MATCH, Ui.WRAP));
            problemTv = Ui.text(this, "", 56, Ui.TEXT, Ui.LIGHT);
            problemTv.setGravity(Gravity.CENTER);
            Ui.autoSize(problemTv, 20, Math.round(56 * s));
            qc.addView(problemTv, Ui.lp(this, Ui.MATCH, Ui.dp(this, 70 * s), 0, 2, 0, 2));
            FrameLayout ab = new FrameLayout(this);
            ab.setBackground(Ui.stroked(this, 0x22FFFFFF, 18, 0x33FFFFFF));
            answerTv = Ui.text(this, "", 40, Ui.TEXT, Ui.MEDIUM);
            answerTv.setGravity(Gravity.CENTER);
            Ui.autoSize(answerTv, 18, Math.round(40 * s));
            ab.addView(answerTv, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            answerBox = ab;
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(this, 58 * s));
            int side = Ui.dp(this, land ? 8 : 28);
            alp.setMargins(side, 0, side, 0);
            qc.addView(ab, alp);
            msgTv = Ui.text(this, "", 14 * s, Ui.SUB, Ui.MEDIUM);
            msgTv.setGravity(Gravity.CENTER);
            msgTv.setPadding(0, Ui.dp(this, 8), 0, 0);
            msgTv.setMinHeight(Ui.dp(this, 22));
            qc.addView(msgTv, Ui.lp(Ui.MATCH, Ui.WRAP));
            info.addView(qc, Ui.lp(this, Ui.MATCH, Ui.WRAP, 0, compact ? 10 : 22, 0, 0));
            action = keypad(s);
            refreshQuiz();
        } else {
            LinearLayout box = Ui.v(this);
            box.setGravity(Gravity.BOTTOM);
            TextView off = Ui.primaryButton(this, L.t(cfg.reminder ? R.string.ok : R.string.stop_alarm));
            off.setTextSize(20);
            off.setMinHeight(Ui.dp(this, 72));
            off.setOnClickListener(v -> done());
            box.addView(off, Ui.lp(Ui.MATCH, Ui.WRAP));
            box.setMinimumHeight(Ui.dp(this, 90));
            action = box;
        }

        if (land) {
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            sv.setVerticalScrollBarEnabled(false);
            sv.addView(info, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));
            root.addView(sv, new LinearLayout.LayoutParams(0, Ui.MATCH, 1f));
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(0, Ui.MATCH, 1f);
            kp.setMargins(Ui.dp(this, 16), 0, 0, 0);
            root.addView(action, kp);
        } else {
            root.addView(info, Ui.lp(Ui.MATCH, Ui.WRAP));
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
            kp.setMargins(0, Ui.dp(this, compact ? 8 : 16), 0, 0);
            root.addView(action, kp);
        }

        MaxWidthLayout wrap = new MaxWidthLayout(this, land ? 960 : 520);
        wrap.setClipChildren(false);
        wrap.setClipToPadding(false);
        if (land) {
            wrap.addView(root, new LinearLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        } else {
            // Uspravno: ako ekran nije dovoljno visok, sve se može pomicati,
            // a tipkovnica nikad ne postaje manja od svoje minimalne veličine.
            ScrollView outerScroll = new ScrollView(this);
            outerScroll.setFillViewport(true);
            outerScroll.setVerticalScrollBarEnabled(false);
            outerScroll.setClipChildren(false);
            outerScroll.addView(root, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));
            wrap.addView(outerScroll, new LinearLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        }
        frame.addView(wrap, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH, Gravity.CENTER_HORIZONTAL));
        setContentView(frame);

        // ulazna animacija
        info.setAlpha(0f);
        info.setTranslationY(-Ui.dp(this, 16));
        info.animate().alpha(1f).translationY(0).setDuration(500).setInterpolator(new DecelerateInterpolator(2f)).start();
        action.setAlpha(0f);
        action.setTranslationY(Ui.dp(this, 30));
        action.animate().alpha(1f).translationY(0).setStartDelay(120).setDuration(500)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    private View keypad(float s) {
        LinearLayout pad = Ui.v(this);
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"DEL", "0", "OK"}};
        for (String[] row : keys) {
            LinearLayout r = Ui.h(this);
            for (String k : row) {
                View b = key(k, s);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.MATCH, 1f);
                int m = Ui.dp(this, 5);
                lp.setMargins(m, m, m, m);
                r.addView(b, lp);
            }
            pad.addView(r, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        }
        // 4 reda po najmanje ~46dp -> tipke uvijek dovoljno velike za prst
        pad.setMinimumHeight(Ui.dp(this, 4 * 56));
        return pad;
    }

    private View key(String k, float s) {
        FrameLayout b = new FrameLayout(this);
        float rad = 22;
        if ("OK".equals(k)) {
            b.setBackground(Ui.ripple(Ui.gradient(this, rad, Ui.GRADIENT), Ui.dp(this, rad)));
            b.setElevation(Ui.dp(this, 4));
        } else {
            b.setBackground(Ui.ripple(Ui.stroked(this, 0x1AFFFFFF, rad, 0x1FFFFFFF), Ui.dp(this, rad)));
        }
        if ("DEL".equals(k)) {
            ImageView ic = Ui.icon(this, R.drawable.ic_backspace, Ui.TEXT, 26);
            b.addView(ic, new FrameLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26), Gravity.CENTER));
            b.setContentDescription(L.t(R.string.delete_digit));
        } else {
            TextView t = Ui.text(this, k, 30, Ui.TEXT, "OK".equals(k) ? Ui.MEDIUM : Ui.LIGHT);
            if ("OK".equals(k)) t.setTextColor(Ui.ON_ACCENT);
            t.setGravity(Gravity.CENTER);
            Ui.autoSize(t, 12, Math.round(32 * s));
            b.addView(t, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            b.setContentDescription(k);
        }
        b.setClickable(true);
        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            press("DEL".equals(k) ? "←" : k);
        });
        Ui.pressable(b);
        return b;
    }

    // ---------------- kviz ----------------

    private void refreshQuiz() {
        if (problemTv == null) return;
        progressTv.setText(cfg.tasks > 1 ? L.t(R.string.task_n_of, solved + 1, cfg.tasks)
                : L.t(R.string.solve_caps));
        problemTv.setText(quiz.text + " = ?");
        answerTv.setText(answer.isEmpty() ? "" : answer);
        msgTv.setText(msg);
        msgTv.setTextColor(msgColor);
    }

    private void press(String k) {
        if (finishing) return;
        if ("←".equals(k)) {
            if (!answer.isEmpty()) answer = answer.substring(0, answer.length() - 1);
        } else if ("OK".equals(k)) {
            check();
            return;
        } else if (answer.length() < 5) {
            answer += k;
            if (answerTv != null) Ui.pop(answerTv);
        }
        refreshQuiz();
    }

    private void flashAnswer(int color) {
        if (answerBox == null) return;
        answerBox.setBackground(Ui.stroked(this, color & 0x33FFFFFF | 0x33000000, 18, color));
        h.postDelayed(() -> {
            if (answerBox != null) answerBox.setBackground(Ui.stroked(this, 0x22FFFFFF, 18, 0x33FFFFFF));
        }, 600);
    }

    private void check() {
        if (answer.isEmpty()) return;
        int v;
        try {
            v = Integer.parseInt(answer);
        } catch (NumberFormatException e) {
            v = Integer.MIN_VALUE;
        }
        if (v == quiz.answer) {
            solved++;
            flashAnswer(Ui.GREEN);
            if (solved >= cfg.tasks) {
                msg = L.t(R.string.correct_done);
                msgColor = Ui.GREEN;
                refreshQuiz();
                Ui.pop(answerBox);
                done();
                return;
            }
            msg = L.t(R.string.correct_more, cfg.tasks - solved);
            msgColor = Ui.GREEN;
        } else {
            msg = L.t(R.string.wrong);
            msgColor = Ui.RED;
            flashAnswer(Ui.RED);
            Ui.shake(problemTv);
            if (answerBox != null) answerBox.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
        answer = "";
        quiz = Quiz.make(cfg.difficulty, rnd);
        refreshQuiz();
        Ui.pop(problemTv);
    }

    private void done() {
        if (finishing) return;
        finishing = true;
        Intent s = new Intent(this, RingService.class).setAction(RingService.ACTION_DISMISS).putExtra("key", key);
        try {
            startService(s);
        } catch (Exception e) {
            try {
                Compat.startRingService(this, s);
            } catch (Exception ignored) {
            }
        }
        visible = false;
        h.removeCallbacks(tick);
        dismissedKey = key;
        key = null;
        // kratka animacija prije zatvaranja; dodiri se više ne primaju
        View content = findViewById(android.R.id.content);
        if (content != null) {
            content.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f).setDuration(350).setStartDelay(250)
                    .withEndAction(this::finishQuietly).start();
        } else {
            finishQuietly();
        }
    }

    private void finishQuietly() {
        stopAnims();
        finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        // nakon rješavanja ignoriraj dodire da ne "propadnu" na ekran ispod
        return finishing || super.dispatchTouchEvent(ev);
    }

    private String nowText() {
        Calendar c = Calendar.getInstance();
        return Ui.time(this, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    // ---------------- blokiranje tipki ----------------

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (cfg != null && cfg.quiz && !finishing) {
            msg = L.t(R.string.solve_to_stop);
            msgColor = Ui.ACCENT;
            refreshQuiz();
            if (msgTv != null) Ui.shake(msgTv);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        // Fizička tipkovnica: brojke, Enter i Backspace uvijek idu u kviz, a ne na
        // tipku ekrana koja je slučajno dobila fokus.
        int code = e.getKeyCode();
        boolean quizKey = (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9)
                || (code >= KeyEvent.KEYCODE_NUMPAD_0 && code <= KeyEvent.KEYCODE_NUMPAD_9)
                || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER
                || code == KeyEvent.KEYCODE_DEL || code == KeyEvent.KEYCODE_DPAD_CENTER;
        if (quizKey && cfg != null && cfg.quiz) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                onKeyDown(code == KeyEvent.KEYCODE_DPAD_CENTER ? KeyEvent.KEYCODE_ENTER : code, e);
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_BACK:
                return true;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (cfg != null && cfg.quiz) check();
                return true;
            case KeyEvent.KEYCODE_DEL:
                if (cfg != null && cfg.quiz) press("←");
                return true;
            default:
                if (cfg != null && cfg.quiz && keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
                    press(String.valueOf(keyCode - KeyEvent.KEYCODE_0));
                    return true;
                }
                if (cfg != null && cfg.quiz && keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
                    press(String.valueOf(keyCode - KeyEvent.KEYCODE_NUMPAD_0));
                    return true;
                }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) return true;
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            onBackPressed();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        h.removeCallbacks(tick);
        h.postDelayed(tick, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        visible = false;
        h.removeCallbacks(tick);
    }

    @Override
    protected void onDestroy() {
        stopAnims();
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
