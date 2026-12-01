package app.budilica;

import android.content.Context;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Odabir vremena s dva kotačića (sati : minute) i, za 12-satni format, AM/PM. */
public class TimeWheel extends FrameLayout {
    interface Listener {
        void onTime(int hour, int minute);
    }

    private final boolean is24;
    private final WheelPicker hours, minutes;
    private int ampm; // 0 = AM, 1 = PM
    private Listener listener;

    public TimeWheel(Context c, int hour, int minute) {
        super(c);
        is24 = DateFormat.is24HourFormat(c);
        // traka koja označava odabrani redak
        android.view.View band = WheelPicker.centerBand(c);
        LayoutParams blp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 58), Gravity.CENTER_VERTICAL);
        blp.leftMargin = blp.rightMargin = Ui.dp(c, 8);
        addView(band, blp);

        LinearLayout row = Ui.h(c);
        row.setGravity(Gravity.CENTER);
        if (is24) {
            hours = new WheelPicker(c, WheelPicker.range(24, true), hour);
        } else {
            String[] h12 = new String[12];
            for (int i = 0; i < 12; i++) h12[i] = String.valueOf(i == 0 ? 12 : i);
            hours = new WheelPicker(c, h12, hour % 12);
            ampm = hour >= 12 ? 1 : 0;
        }
        minutes = new WheelPicker(c, WheelPicker.range(60, true), minute);
        hours.setContentDescription(L.t(R.string.hours));
        minutes.setContentDescription(L.t(R.string.minutes_cd));
        row.addView(hours, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        TextView colon = Ui.text(c, ":", 38, Ui.ACCENT, Ui.LIGHT);
        colon.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), Ui.dp(c, 4));
        row.addView(colon);
        row.addView(minutes, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        if (!is24) {
            LinearLayout seg = Ui.segmented(c, new String[]{"AM", "PM"}, ampm, i -> {
                ampm = i;
                fire();
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.dp(c, 96), Ui.WRAP);
            slp.leftMargin = Ui.dp(c, 8);
            row.addView(seg, slp);
        }
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        hours.setListener((w, v) -> fire());
        minutes.setListener((w, v) -> fire());
    }

    void setListener(Listener l) {
        listener = l;
    }

    int hour() {
        if (is24) return hours.getValue();
        return hours.getValue() % 12 + (ampm == 1 ? 12 : 0);
    }

    int minute() {
        return minutes.getValue();
    }

    private void fire() {
        if (listener != null) listener.onTime(hour(), minute());
    }
}
