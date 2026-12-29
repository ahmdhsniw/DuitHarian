package com.duitharian.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class BarChartView extends View {

    private final float[] out = new float[7];
    private final float[] in = new float[7];
    private final String[] labels = new String[7];
    private final Paint outPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BarChartView(Context c) { super(c); init(); }
    public BarChartView(Context c, AttributeSet a) { super(c, a); init(); }
    public BarChartView(Context c, AttributeSet a, int d) { super(c, a, d); init(); }

    private void init() {
        outPaint.setColor(Color.parseColor("#6750A4"));
        inPaint.setColor(Color.parseColor("#2E7D32"));
        labelPaint.setColor(Color.parseColor("#79747E"));
        labelPaint.setTextSize(22f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(float[] o, float[] i, String[] l) {
        for (int k = 0; k < 7; k++) {
            out[k] = (k < o.length) ? o[k] : 0f;
            in[k] = (k < i.length) ? i[k] : 0f;
            labels[k] = (k < l.length) ? l[k] : "";
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;

        float max = 0f;
        for (int k = 0; k < 7; k++) {
            if (out[k] > max) max = out[k];
            if (in[k] > max) max = in[k];
        }
        if (max <= 0f) max = 1f;

        float labelH = 30f;
        float chartH = h - labelH - 8f;
        float gap = w * 0.02f;
        float groupW = (w - gap * 8f) / 7f;
        float barW = (groupW - gap) / 2f;

        for (int k = 0; k < 7; k++) {
            float gLeft = gap + k * (groupW + gap);
            float outH = chartH * (out[k] / max);
            float inH = chartH * (in[k] / max);

            RectF rOut = new RectF(gLeft, 4f + chartH - outH, gLeft + barW, 4f + chartH);
            RectF rIn = new RectF(gLeft + barW + gap, 4f + chartH - inH, gLeft + barW * 2 + gap, 4f + chartH);
            canvas.drawRoundRect(rOut, barW * 0.3f, barW * 0.3f, outPaint);
            canvas.drawRoundRect(rIn, barW * 0.3f, barW * 0.3f, inPaint);
            canvas.drawText(labels[k], gLeft + groupW / 2f, h - 4f, labelPaint);
        }
    }
}
