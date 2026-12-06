package com.railref;

import java.util.List;

/** Результат привязки по одному источнику. */
final class Result {
    final Source source;
    final List<Ref> refs;     // первая — ближайшая вдоль линии, вторая — с другой стороны
    /** Расстояние от человека до построенной прямой, м; «+» — слева по направлению возрастания. */
    final double across;
    /** Расстояние до ближайшей точки по прямой, м. */
    final double nearest;
    /** Азимут направления возрастания номеров, градусы. */
    final double bearing;
    final int fitPoints;

    Result(Source source, List<Ref> refs, double across, double nearest, double bearing, int fitPoints) {
        this.source = source; this.refs = refs; this.across = across;
        this.nearest = nearest; this.bearing = bearing; this.fitPoints = fitPoints;
    }

    /** Дальше этого расстояния до ближайшей точки расчёт не показывается, м. */
    static final double FAR_M = 5000;

    /** Текст для экрана. */
    String text() {
        Result r = this;
        if (r.nearest > FAR_M)
            return r.source.title + "\nДалеко до трассы: до ближайшей точки " + Math.round(r.nearest) + " м";
        StringBuilder sb = new StringBuilder(r.source.title).append('\n');
        for (Ref f : r.refs)
            sb.append(f.pt.label()).append(' ').append(signed(f.along)).append(" м\n");
        long side = Math.round(Math.abs(r.across));
        sb.append(side == 0 ? "на линии" : side + " м " + (r.across > 0 ? "слева" : "справа"));
        sb.append("\n(+ в сторону возрастания номеров, азимут ").append(Math.round(r.bearing)).append("°)");
        return sb.toString();
    }

    private static String signed(double v) {
        long n = Math.round(v);
        return (n > 0 ? "+" : n < 0 ? "−" : "") + Math.abs(n);
    }
}
