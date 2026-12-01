package app.budilica;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;

/** Animirani prekidač s gradijentom (umjesto standardnog sivog Switcha). */
public class Toggle extends View {
    interface Listener {
        void onChanged(Toggle t, boolean on);
    }

    private boolean checked;
    private float pos; // 0 = isključeno, 1 = uključeno
    private Listener listener;
    private ValueAnimator anim;
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public Toggle(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        thumb.setColor(0xFFFFFFFF);
        shadow.setColor(0x33000000);
        setOnClickListener(v -> toggle());
        setMinimumWidth(Ui.dp(c, 52));
        setMinimumHeight(Ui.dp(c, 32));
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Ui.dp(getContext(), 52), Ui.dp(getContext(), 32));
    }

    boolean isChecked() {
        return checked;
    }

    void setListener(Listener l) {
        listener = l;
    }

    void toggle() {
        setChecked(!checked, true);
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (listener != null) listener.onChanged(this, checked);
    }

    void setChecked(boolean on, boolean animate) {
        checked = on;
        if (anim != null) anim.cancel();
        if (!animate) {
            pos = on ? 1f : 0f;
            invalidate();
            return;
        }
        anim = ValueAnimator.ofFloat(pos, on ? 1f : 0f);
        anim.setDuration(240);
        anim.setInterpolator(new DecelerateInterpolator(2f));
        anim.addUpdateListener(a -> {
            pos = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    private static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    private LinearGradient onShader;

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        onShader = new LinearGradient(0, 0, w, h, Ui.ACCENT, Ui.ACCENT2, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float rad = h / 2f;
        r.set(0, 0, w, h);
        track.setShader(null);
        track.setColor(0xFF26302B);
        c.drawRoundRect(r, rad, rad, track);
        if (pos > 0) {
            track.setShader(onShader);
            track.setAlpha((int) (255 * pos));
            c.drawRoundRect(r, rad, rad, track);
            track.setAlpha(255);
        }
        float pad = Ui.dp(getContext(), 3);
        float tr = rad - pad;
        float cx = pad + tr + (w - 2 * pad - 2 * tr) * pos;
        c.drawCircle(cx, rad + Ui.dp(getContext(), 1), tr, shadow);
        thumb.setColor(blend(0xFFB4BFB8, 0xFFFFFFFF, pos));
        c.drawCircle(cx, rad, tr, thumb);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Switch");
        info.setCheckable(true);
        info.setChecked(checked);
    }
}
