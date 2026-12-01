package app.budilica;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/** Dizajn sustav aplikacije: boje, fontovi, oblici i animacije. Sve mjere su u dp/sp. */
final class Ui {
    private Ui() {}

    // ---------------- paleta ----------------
    // tamna tema s umjerenom neon zelenom
    static final int BG = 0xFF060807;
    static final int SURFACE = 0xFF0F1412;
    static final int SURFACE2 = 0xFF18201C;
    static final int STROKE = 0xFF1F2924;
    static final int TEXT = 0xFFEEF5F0;
    static final int SUB = 0xFF8D9C93;
    static final int MUTED = 0xFF56645B;
    static final int ACCENT = 0xFF3EE58A;      // neon zelena
    static final int ACCENT2 = 0xFF1FB86A;     // tamniji kraj gradijenta
    static final int ON_ACCENT = 0xFF03140A;   // tekst na zelenoj podlozi
    static final int GREEN = 0xFF3EE58A;
    static final int RED = 0xFFFF5C6C;
    static final int[] GRADIENT = {0xFF62F2A3, 0xFF22BF70};
    static final int GLOW = 0x883EE58A;

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int[] DAY_IDS = {R.string.day_0, R.string.day_1, R.string.day_2, R.string.day_3,
            R.string.day_4, R.string.day_5, R.string.day_6};
    private static final int[] DAY_LETTER_IDS = {R.string.day_letter_0, R.string.day_letter_1, R.string.day_letter_2,
            R.string.day_letter_3, R.string.day_letter_4, R.string.day_letter_5, R.string.day_letter_6};

    static String dayName(int i) {
        return L.t(DAY_IDS[i]);
    }

    static String dayLetter(int i) {
        return L.t(DAY_LETTER_IDS[i]);
    }

    // ---------------- fontovi ----------------
    static final Typeface THIN = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    interface IntCb {
        void accept(int value);
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ---------------- tekst ----------------

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(REGULAR);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    static TextView text(Context c, CharSequence s, float sp, int color, Typeface tf) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(tf);
        return t;
    }

    static TextView bold(Context c, CharSequence s, float sp, int color) {
        return text(c, s, sp, color, MEDIUM);
    }

    static TextView label(Context c, String s) {
        TextView t = text(c, s.toUpperCase(L.locale()), 12, SUB, MEDIUM);
        t.setLetterSpacing(0.12f);
        t.setPadding(dp(c, 6), dp(c, 26), dp(c, 6), dp(c, 10));
        return t;
    }

    /** Tekst se smanjuje da stane u svoj okvir; Android 8+ to radi sam. */
    static void autoSize(TextView t, int minSp, int maxSp) {
        t.setMaxLines(1);
        if (Build.VERSION.SDK_INT >= 26) {
            t.setAutoSizeTextTypeUniformWithConfiguration(minSp, maxSp, 1, TypedValue.COMPLEX_UNIT_SP);
            return;
        }
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, maxSp);
        final Runnable fit = () -> {
            int w = t.getWidth() - t.getPaddingLeft() - t.getPaddingRight();
            int h = t.getHeight() - t.getPaddingTop() - t.getPaddingBottom();
            if (w <= 0 || h <= 0) return;
            float scaled = t.getResources().getDisplayMetrics().scaledDensity;
            Paint p = new Paint(t.getPaint());
            String s = t.getText().toString();
            float size = maxSp;
            while (size > minSp) {
                p.setTextSize(size * scaled);
                if (p.measureText(s) <= w && p.getFontSpacing() <= h) break;
                size -= 1;
            }
            if (Math.abs(t.getTextSize() - size * scaled) > 0.5f) t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        };
        t.addOnLayoutChangeListener((v, l, tp, r, b, ol, ot, or, ob) -> v.post(fit));
        t.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, maxSp);
                t.post(fit);
            }
        });
    }

    // ---------------- oblici ----------------

    static GradientDrawable round(int color, float rPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(rPx);
        return g;
    }

    /**
     * Okvir s tankim rubom. Za standardnu površinu (SURFACE) dobiva se "staklo":
     * prozirna tamna podloga, svjetlosni odsjaj na vrhu i svijetli rub, kao na iOS-u.
     */
    static Drawable stroked(Context c, int color, float rDp, int strokeColor) {
        float r = dp(c, rDp);
        if (color != SURFACE) {
            GradientDrawable g = round(color, r);
            g.setStroke(Math.max(1, dp(c, 1)), strokeColor);
            return g;
        }
        GradientDrawable base = round(0xE00E1311, r);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x16FFFFFF, 0x05FFFFFF, 0x00FFFFFF});
        sheen.setCornerRadius(r);
        GradientDrawable edge = round(0x00000000, r);
        edge.setStroke(Math.max(1, dp(c, 1)), strokeColor == STROKE ? 0x1CFFFFFF : strokeColor);
        return new android.graphics.drawable.LayerDrawable(new Drawable[]{base, sheen, edge});
    }

    /** Sjajna zelena površina: gradijent + bijeli odsjaj na gornjoj polovici. */
    static Drawable gradient(Context c, float rDp, int[] colors) {
        float r = dp(c, rDp);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
        g.setCornerRadius(r);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x55FFFFFF, 0x10FFFFFF, 0x00FFFFFF});
        sheen.setCornerRadius(r);
        GradientDrawable edge = round(0x00000000, r);
        edge.setStroke(Math.max(1, dp(c, 1)), 0x40FFFFFF);
        return new android.graphics.drawable.LayerDrawable(new Drawable[]{g, sheen, edge});
    }

    /** Neon sjaj oko teksta. */
    static void neon(TextView t, float radiusDp) {
        // Android 5-7 crta zamućenu sjenu teksta preko RenderScripta, koji se na nekim
        // uređajima ruši (SIGSEGV u ScriptIntrinsicBlur). Zato sjaj tek od Androida 8.
        if (Build.VERSION.SDK_INT < 26) return;
        t.setShadowLayer(dp(t.getContext(), radiusDp), 0, 0, GLOW);
    }

    /** Zelena sjena (Android 9+) umjesto crne, za "lebdeće" zelene elemente. */
    static void glowShadow(View v) {
        if (Build.VERSION.SDK_INT >= 28) {
            v.setOutlineAmbientShadowColor(ACCENT);
            v.setOutlineSpotShadowColor(ACCENT);
        }
    }

    static Drawable ripple(Drawable content, float rPx) {
        return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), content, round(0xFFFFFFFF, rPx));
    }

    /** Kartica: tamna površina, tanki rub, ripple na dodir. */
    static Drawable cardBg(Context c, float rDp) {
        return ripple(stroked(c, SURFACE, rDp, STROKE), dp(c, rDp));
    }

    static Drawable press(Context c, int color, float rDp) {
        return ripple(round(color, dp(c, rDp)), dp(c, rDp));
    }

    // ---------------- komponente ----------------

    static LinearLayout v(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout h(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams lp(Context c, int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    static LinearLayout.LayoutParams weight(Context c, float w, int marginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, w);
        int m = dp(c, marginDp);
        p.setMargins(m, m, m, m);
        return p;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = v(c);
        l.setBackground(cardBg(c, 22));
        int p = dp(c, 18);
        l.setPadding(p, p, p, p);
        return l;
    }

    static ImageView icon(Context c, int res, int color, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(color);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }

    /** Glavni gumb s narančasto-ružičastim gradijentom. */
    static TextView primaryButton(Context c, String s) {
        TextView b = text(c, s, 16, ON_ACCENT, MEDIUM);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 56));
        glowShadow(b);
        b.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 12));
        b.setBackground(ripple(gradient(c, 18, GRADIENT), dp(c, 18)));
        b.setLetterSpacing(0.02f);
        b.setClickable(true);
        b.setFocusable(true);
        b.setElevation(dp(c, 6));
        pressable(b);
        return b;
    }

    static TextView ghostButton(Context c, String s, int fg) {
        TextView b = text(c, s, 15, fg, MEDIUM);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 52));
        b.setPadding(dp(c, 20), dp(c, 10), dp(c, 20), dp(c, 10));
        b.setBackground(ripple(stroked(c, 0x00000000, 16, STROKE), dp(c, 16)));
        b.setClickable(true);
        b.setFocusable(true);
        pressable(b);
        return b;
    }

    /** Stari naziv, koristi se na nekoliko mjesta. */
    static TextView button(Context c, String s, int bg, int fg) {
        TextView b = text(c, s, 16, fg, MEDIUM);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 52));
        b.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        b.setBackground(press(c, bg, 16));
        b.setClickable(true);
        b.setFocusable(true);
        pressable(b);
        return b;
    }

    static EditText input(Context c, String hint, boolean multi) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        e.setTypeface(REGULAR);
        e.setBackground(stroked(c, SURFACE, 18, STROKE));
        int p = dp(c, 16);
        e.setPadding(p, p, p, p);
        e.setMinHeight(dp(c, 56));
        e.setOnFocusChangeListener((v, f) -> v.setBackground(stroked(c, SURFACE, 18, f ? ACCENT : STROKE)));
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            e.setMinLines(2);
            e.setGravity(Gravity.TOP | Gravity.START);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setSingleLine(true);
        }
        return e;
    }

    /** Redak s tekstom lijevo i animiranim prekidačem desno. */
    static LinearLayout switchRow(Context c, String title, String desc, boolean on, Toggle.Listener l) {
        LinearLayout row = h(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(cardBg(c, 20));
        row.setPadding(dp(c, 18), dp(c, 14), dp(c, 14), dp(c, 14));
        row.setMinimumHeight(dp(c, 64));
        LinearLayout texts = v(c);
        texts.addView(text(c, title, 16, TEXT, MEDIUM));
        if (desc != null) {
            TextView d = text(c, desc, 13, SUB);
            d.setPadding(0, dp(c, 4), dp(c, 8), 0);
            texts.addView(d);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1f));
        Toggle t = new Toggle(c);
        t.setChecked(on, false);
        t.setListener(l);
        t.setContentDescription(title);
        row.addView(t);
        row.setOnClickListener(v -> t.toggle());
        pressable(row);
        return row;
    }

    /** Segmentirani odabir s kliznim indikatorom. */
    static LinearLayout segmented(Context c, String[] labels, int sel, IntCb cb) {
        FrameLayout frame = new FrameLayout(c);
        frame.setBackground(stroked(c, SURFACE, 18, STROKE));
        int p = dp(c, 4);
        frame.setPadding(p, p, p, p);
        View pill = new View(c);
        pill.setBackground(gradient(c, 14, GRADIENT));
        frame.addView(pill, new FrameLayout.LayoutParams(0, MATCH));
        LinearLayout row = h(c);
        frame.addView(row, new FrameLayout.LayoutParams(MATCH, WRAP));
        final TextView[] items = new TextView[labels.length];
        final int[] selected = {sel};
        final Runnable paint = () -> {
            for (int i = 0; i < items.length; i++) {
                items[i].setTextColor(i == selected[0] ? ON_ACCENT : SUB);
            }
        };
        for (int i = 0; i < labels.length; i++) {
            TextView t = text(c, labels[i], 14, SUB, MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(c, 44));
            t.setPadding(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 6));
            final int idx = i;
            t.setOnClickListener(v -> {
                if (selected[0] == idx) return;
                selected[0] = idx;
                paint.run();
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                pill.animate().x(v.getX() + row.getX()).setDuration(260)
                        .setInterpolator(new DecelerateInterpolator(2f)).start();
                cb.accept(idx);
            });
            items[i] = t;
            row.addView(t, new LinearLayout.LayoutParams(0, MATCH, 1f));
        }
        row.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (items.length == 0) return;
            View cur = items[selected[0]];
            FrameLayout.LayoutParams plp = (FrameLayout.LayoutParams) pill.getLayoutParams();
            if (plp.width != cur.getWidth() || plp.height != row.getHeight()) {
                plp.width = cur.getWidth();
                plp.height = row.getHeight();
                pill.setLayoutParams(plp);
            }
            pill.setX(cur.getX() + row.getX());
            pill.setY(row.getY());
        });
        paint.run();
        LinearLayout wrap = v(c);
        wrap.addView(frame, lp(MATCH, WRAP));
        return wrap;
    }

    /** Stranica s pomicanjem, na tabletima ograničene širine. */
    static ScrollView page(Context c, View content) {
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.setBackgroundColor(BG);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        noFocusHighlight(sv);
        FrameLayout frame = new FrameLayout(c);
        frame.addView(content, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_HORIZONTAL));
        sv.addView(frame, new ScrollView.LayoutParams(MATCH, WRAP));
        return sv;
    }

    /** Bez sivog sloja preko cijele površine kad se navigira tipkovnicom (Android 8+). */
    static void noFocusHighlight(View v) {
        if (Build.VERSION.SDK_INT >= 26) v.setDefaultFocusHighlightEnabled(false);
    }

    /** Gornja traka s gumbom za natrag i naslovom. */
    static LinearLayout topBar(android.app.Activity a, String title) {
        LinearLayout bar = h(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(a, 4), dp(a, 8), dp(a, 4), dp(a, 8));
        ImageView back = icon(a, R.drawable.ic_back, TEXT, 24);
        int pad = dp(a, 12);
        back.setPadding(pad, pad, pad, pad);
        back.setBackground(press(a, 0x00000000, 24));
        back.setContentDescription(L.t(R.string.back));
        back.setOnClickListener(v -> a.onBackPressed());
        int s = dp(a, 48);
        bar.addView(back, new LinearLayout.LayoutParams(s, s));
        TextView t = text(a, title, 22, TEXT, MEDIUM);
        t.setPadding(dp(a, 8), 0, 0, 0);
        bar.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1f));
        return bar;
    }

    // ---------------- animacije ----------------

    /** Lagano "stiskanje" elementa dok ga prst drži. */
    static void pressable(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(new OvershootInterpolator(2.5f)).start();
                    break;
            }
            return false;
        });
    }

    /** Elementi ulaze jedan za drugim (klizanje odozdo + pojavljivanje). */
    static void stagger(ViewGroup parent, int fromIndex) {
        int n = parent.getChildCount();
        for (int i = fromIndex; i < n; i++) {
            View ch = parent.getChildAt(i);
            ch.setAlpha(0f);
            ch.setTranslationY(dp(parent.getContext(), 18));
            ch.animate().alpha(1f).translationY(0).setStartDelay(Math.min(8, i - fromIndex) * 45L)
                    .setDuration(380).setInterpolator(new DecelerateInterpolator(2.2f)).start();
        }
    }

    static void shake(View v) {
        ObjectAnimator.ofFloat(v, "translationX", 0, 26, -26, 16, -16, 6, 0).setDuration(420).start();
    }

    static void pop(View v) {
        v.setScaleX(0.85f);
        v.setScaleY(0.85f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new OvershootInterpolator(3f)).start();
    }

    static ValueAnimator pulse(View v, float to, long ms) {
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(ms);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.addUpdateListener(an -> {
            float f = (float) an.getAnimatedValue();
            float s = 1f + (to - 1f) * f;
            v.setScaleX(s);
            v.setScaleY(s);
            v.setAlpha(1f - f);
        });
        return a;
    }

    // ---------------- formatiranje ----------------

    static String time(Context c, int h, int m) {
        if (DateFormat.is24HourFormat(c)) return String.format(Locale.US, "%02d:%02d", h, m);
        int hh = h % 12 == 0 ? 12 : h % 12;
        return String.format(Locale.US, "%d:%02d %s", hh, m, h < 12 ? "AM" : "PM");
    }

    static String days(int days) {
        if (days == 0) return L.t(R.string.once);
        if (days == 127) return L.t(R.string.every_day);
        if (days == 31) return L.t(R.string.weekdays);
        if (days == 96) return L.t(R.string.weekends);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((days & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(dayName(i));
            }
        }
        return sb.toString();
    }

    static String inDuration(long ms) {
        if (ms < 60_000) return L.t(R.string.in_less_than_minute);
        long min = (ms + 59_999) / 60_000;
        long d = min / (60 * 24);
        long h = (min / 60) % 24;
        long m = min % 60;
        StringBuilder sb = new StringBuilder(L.t(R.string.in_prefix)).append(' ');
        if (d > 0) sb.append(d).append(" d ");
        if (h > 0) sb.append(h).append(" h ");
        if (m > 0 && d == 0) sb.append(m).append(" min");
        return sb.toString().trim();
    }

    static String greeting() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (h < 5) return L.t(R.string.greet_night);
        if (h < 12) return L.t(R.string.greet_morning);
        if (h < 18) return L.t(R.string.greet_day);
        return L.t(R.string.greet_evening);
    }
}
