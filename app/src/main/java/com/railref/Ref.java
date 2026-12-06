package com.railref;

/** Привязка к одной точке. */
final class Ref {
    final Pt pt;
    /** Метры вдоль линии: «+» — человек со стороны возрастания номеров, «−» — убывания. */
    final double along;

    Ref(Pt pt, double along) { this.pt = pt; this.along = along; }
}
