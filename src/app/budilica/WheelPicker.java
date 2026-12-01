package app.budilica;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.OverScroller;

/**
 * Kotačić za odabir broja (sati / minute) s inercijom, "škljocanjem" na vrijednost
 * i blagim smanjivanjem i blijeđenjem brojeva prema rubovima. Vrti se u krug.
 */
public class WheelPicker extends View {
    interface Listener {
        void onValue(WheelPicker w, int value);
    }

    private final String[] labels;
    private final int count;
    private float offset; // pomak u pikselima; vrijednost = round(offset / itemH)
    private final float itemH;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final OverScroller scroller;
    private VelocityTracker vt;
    private float lastY;
    private int lastValue = -1;
    private Listener listener;
    private final int touchSlop;
    private boolean dragging;
    private float downY;

    public WheelPicker(Context c, String[] labels, int value) {
        super(c);
        this.labels = labels;
        this.count = labels.length;
        itemH = Ui.dp(c, 58);
        scroller = new OverScroller(c);
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Ui.LIGHT);
        offset = value * itemH;
        lastValue = value;
        setFocusable(true);
        setContentDescription(L.t(R.string.value_picker));
    }

    void setListener(Listener l) {
        listener = l;
    }

    int getValue() {
        int v = Math.round(offset / itemH) % count;
        return v < 0 ? v + count : v;
    }

    void setValue(int v) {
        scroller.forceFinished(true);
        offset = v * itemH;
        lastValue = v;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = resolveSize(Ui.dp(getContext(), 110), w);
        // na niskim ekranima (npr. mobitel položeno) 3 reda umjesto 5, da stranica ostane pomična
        int rows = getResources().getConfiguration().screenHeightDp < 560 ? 3 : 5;
        int height = resolveSize((int) (itemH * rows), h);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas c) {
        float cy = getHeight() / 2f;
        float cx = getWidth() / 2f;
        int center = Math.round(offset / itemH);
        float base = Ui.dp(getContext(), 40) * getResources().getConfiguration().fontScale;
        base = Math.min(base, Ui.dp(getContext(), 52));
        for (int i = center - 3; i <= center + 3; i++) {
            float y = cy + (i * itemH - offset);
            float dist = Math.abs(y - cy) / (itemH * 2.6f);
            if (dist > 1) continue;
            float scale = 1f - 0.35f * dist;
            int alpha = (int) (255 * (1f - dist) * (1f - dist));
            int idx = ((i % count) + count) % count;
            paint.setTextSize(base * scale);
            boolean sel = Math.abs(y - cy) < itemH / 2f;
            paint.setColor(sel ? Ui.TEXT : Ui.SUB);
            paint.setAlpha(Math.max(0, Math.min(255, alpha)));
            Paint.FontMetrics fm = paint.getFontMetrics();
            c.drawText(labels[idx], cx, y - (fm.ascent + fm.descent) / 2f, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                scroller.forceFinished(true);
                lastY = downY = e.getY();
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dy = e.getY() - lastY;
                if (!dragging && Math.abs(e.getY() - downY) > touchSlop) dragging = true;
                if (dragging) {
                    offset -= dy;
                    lastY = e.getY();
                    notifyIfChanged();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!dragging) {
                    // dodir iznad/ispod sredine pomiče za jedan
                    float d = e.getY() - getHeight() / 2f;
                    int steps = Math.round(d / itemH);
                    if (steps != 0) snapTo(Math.round(offset / itemH) + steps);
                    performClick();
                } else {
                    vt.computeCurrentVelocity(1000);
                    float vel = -vt.getYVelocity();
                    scroller.fling(0, (int) offset, 0, (int) vel, 0, 0, Integer.MIN_VALUE / 2, Integer.MAX_VALUE / 2);
                    int target = Math.round(scroller.getFinalY() / itemH);
                    scroller.forceFinished(true);
                    snapTo(target);
                }
                vt.recycle();
                vt = null;
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            case MotionEvent.ACTION_CANCEL:
                snapTo(Math.round(offset / itemH));
                if (vt != null) {
                    vt.recycle();
                    vt = null;
                }
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void snapTo(int index) {
        int start = (int) offset;
        int end = (int) (index * itemH);
        int dur = Math.min(900, Math.max(180, Math.abs(end - start) / 3));
        scroller.startScroll(0, start, 0, end - start, dur);
        postInvalidateOnAnimation();
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            offset = scroller.getCurrY();
            notifyIfChanged();
            postInvalidateOnAnimation();
        }
    }

    private void notifyIfChanged() {
        int v = getValue();
        if (v != lastValue) {
            lastValue = v;
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if (listener != null) listener.onValue(this, v);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP) {
            snapTo(Math.round(offset / itemH) - 1);
            return true;
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
            snapTo(Math.round(offset / itemH) + 1);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    static String[] range(int n, boolean pad) {
        String[] s = new String[n];
        for (int i = 0; i < n; i++) s[i] = pad ? String.format(java.util.Locale.US, "%02d", i) : String.valueOf(i);
        return s;
    }

    static View centerBand(Context c) {
        View v = new View(c);
        v.setBackground(Ui.stroked(c, Ui.SURFACE2, 16, Ui.STROKE));
        return v;
    }
}
