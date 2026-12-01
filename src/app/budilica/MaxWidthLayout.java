package app.budilica;

import android.content.Context;
import android.widget.LinearLayout;

/** LinearLayout koji na tabletima i širokim ekranima ne prelazi zadanu širinu. */
public class MaxWidthLayout extends LinearLayout {
    private final int maxWidthPx;

    public MaxWidthLayout(Context c, int maxWidthDp) {
        super(c);
        setOrientation(VERTICAL);
        maxWidthPx = Ui.dp(c, maxWidthDp);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        if (w > maxWidthPx) widthSpec = MeasureSpec.makeMeasureSpec(maxWidthPx, MeasureSpec.EXACTLY);
        super.onMeasure(widthSpec, heightSpec);
    }
}
