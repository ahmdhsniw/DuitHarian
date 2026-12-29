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
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BarChartView(Context c) { super(c); init(); }
    public BarChartView(Context c, AttributeSet a) { super(c, a); init(); }
    public BarChartView(Context c, AttributeSet a, int d) { super(c, a, d); init(); }

    private void init() {
        outPaint.setColor(Color.parseColor("#6750A4"));
        inPaint.setColor(Color.parseColor("#2E7D32"));
        labelPaint.setColor(Color.parseColor("#1C1B1F"));
        labelPaint.setTextSize(32f);
        labelPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        gridPaint.setColor(Color.parseColor("#E7E0EC"));
        gridPaint.setStrokeWidth(2f);
        axisTextPaint.setColor(Color.parseColor("#79747E"));
        axisTextPaint.setTextSize(22f);
        axisTextPaint.setTextAlign(Paint.Align.RIGHT);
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
        if (max <= 0f) max = 100000f;

        float labelH = 46f;
        float topPad = 28f;
        float chartH = h - labelH - topPad;
        float chartBottom = topPad + chartH;

        // 3 garis horizontal + angka batas atas/tengah/bawah biar tengah nggak kosong
        for (int g = 0; g <= 2; g++) {
            float y = topPad + chartH * (g / 2f);
            canvas.drawLine(0, y, w, y, gridPaint);
            float val = max * ((2 - g) / 2f);
            String txt = (val >= 1000f)
                ? String.format("%.0fk", val / 1000f)
                : String.format("%.0f", val);
            canvas.drawText(txt, w - 6f, y - 6f, axisTextPaint);
        }

        float gap = w * 0.02f;
        float groupW = (w - gap * 8f) / 7f;
        float barW = (groupW - gap) / 2f;

        for (int k = 0; k < 7; k++) {
            float gLeft = gap + k * (groupW + gap);
            float outH = chartH * (out[k] / max);
            float inH = chartH * (in[k] / max);

            RectF rOut = new RectF(gLeft, chartBottom - outH, gLeft + barW, chartBottom);
            RectF rIn = new RectF(gLeft + barW + gap, chartBottom - inH, gLeft + barW * 2 + gap, chartBottom);
            canvas.drawRoundRect(rOut, barW * 0.3f, barW * 0.3f, outPaint);
            canvas.drawRoundRect(rIn, barW * 0.3f, barW * 0.3f, inPaint);
            canvas.drawText(labels[k], gLeft + groupW / 2f, h - 8f, labelPaint);
        }
    }
}
