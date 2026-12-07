package com.railref;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** Простая схема привязки под текстом результата (геометрия — в Scheme). */
final class SchemeView extends View {
    private static final int TRACK = 0xFF455A64, POINT = 0xFF1565C0, PERSON = 0xFFD32F2F, GRAY = 0xFF757575;

    private final Result result;
    private final float density;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    SchemeView(Context c, Result result) {
        super(c);
        this.result = result;
        density = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        fill.setStyle(Paint.Style.FILL);
        text.setTextSize(11);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), Math.round(Scheme.H * density));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth() / density;
        Scheme s = Scheme.of(result, w);
        c.scale(density, density);

        // подпись направления
        text.setColor(GRAY);
        text.setTextAlign(Paint.Align.LEFT);
        c.drawText(s.caption, 4, 12, text);

        // трасса
        line.setColor(TRACK); line.setStrokeWidth(3); line.setPathEffect(null);
        c.drawLine(4, s.trackY, w - 4, s.trackY, line);
        Path arrow = new Path();
        arrow.moveTo(w - 4, s.trackY);
        arrow.lineTo(w - 14, s.trackY - 5);
        arrow.lineTo(w - 14, s.trackY + 5);
        arrow.close();
        fill.setColor(TRACK);
        c.drawPath(arrow, fill);

        // перпендикуляр от человека к трассе
        if (!s.onLine) {
            line.setColor(PERSON); line.setStrokeWidth(2);
            line.setPathEffect(new DashPathEffect(new float[]{5, 4}, 0));
            c.drawLine(s.px, s.py, s.px, s.trackY, line);
            line.setPathEffect(null);
            text.setColor(PERSON);
            text.setTextAlign(s.acrossTextRight ? Paint.Align.RIGHT : Paint.Align.LEFT);
            c.drawText(s.acrossText, s.px + (s.acrossTextRight ? -6 : 6), (s.py + s.trackY) / 2 + 4, text);
        }

        // размерная линия вдоль трассы
        line.setColor(POINT); line.setStrokeWidth(1.5f);
        c.drawLine(s.dimXA, s.dimY, s.dimXB, s.dimY, line);
        c.drawLine(s.dimXA, s.dimY - 4, s.dimXA, s.dimY + 4, line);
        c.drawLine(s.dimXB, s.dimY - 4, s.dimXB, s.dimY + 4, line);
        text.setColor(POINT);
        text.setTextAlign(Paint.Align.CENTER);
        c.drawText(s.dimText, (s.dimXA + s.dimXB) / 2, s.dimTextY + 4, text);

        // точки звена и их названия
        fill.setColor(POINT);
        c.drawCircle(s.xL, s.trackY, 5, fill);
        label(c, s.labelL, s.xL, s);
        if (!s.labelR.isEmpty()) {
            c.drawCircle(s.xR, s.trackY, 5, fill);
            label(c, s.labelR, s.xR, s);
        }

        // человек
        fill.setColor(PERSON);
        c.drawCircle(s.px, s.py, 7, fill);
        if (!s.onLine) c.drawCircle(s.px, s.trackY, 3, fill);
    }

    private void label(Canvas c, String t, float x, Scheme s) {
        text.setColor(0xFF212121);
        text.setTextAlign(Paint.Align.CENTER);
        CharSequence e = TextUtils.ellipsize(t, text, s.labelMaxW, TextUtils.TruncateAt.MIDDLE);
        float half = text.measureText(e, 0, e.length()) / 2;
        float cx = Math.max(half + 2, Math.min(s.w - half - 2, x));
        c.drawText(e, 0, e.length(), cx, s.labelY + 4, text);
    }
}
