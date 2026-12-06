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
}
