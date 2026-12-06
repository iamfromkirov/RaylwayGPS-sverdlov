package com.railref;

import java.util.ArrayList;
import java.util.List;

/**
 * Привязка положения человека к трассе.
 * Трасса — ломаная по точкам файла (в пределах участка). Находится звено, к которому человек
 * ближе всего. Само звено — относительно прямая линия: от неё считаются
 * расстояние вдоль (от точек звена) и расстояние в сторону.
 */
final class Locator {
    private Locator() {}

    static Result locate(Dataset ds, double lat, double lon) {
        // локальная плоскость вокруг человека: x — восток, y — север, метры
        double k = Math.PI / 180 * Geo.R;
        double cosLat = Math.cos(Math.toRadians(lat));

        double bestD = Double.MAX_VALUE;
        Pt bestA = null, bestB = null;
        double bax = 0, bay = 0;          // координаты A
        double ux = 0, uy = 0, len = 0;   // единичный вектор от A к B (в сторону возрастания), длина звена
        double nearestPoint = Double.MAX_VALUE;

        for (List<Pt> s : ds.segments) {
            for (Pt p : s) nearestPoint = Math.min(nearestPoint, Geo.distance(lat, lon, p.lat, p.lon));
            for (int i = 0; i + 1 < s.size(); i++) {
                Pt a = s.get(i), b = s.get(i + 1);
                if (b.num < a.num) { Pt t = a; a = b; b = t; } // A — с меньшим номером
                double ax = (a.lon - lon) * cosLat * k, ay = (a.lat - lat) * k;
                double bx = (b.lon - lon) * cosLat * k, by = (b.lat - lat) * k;
                double dx = bx - ax, dy = by - ay;
                double l = Math.hypot(dx, dy);
                if (l < 1e-6) continue; // совпадающие точки
                double tx = dx / l, ty = dy / l;
                double t = -(ax * tx + ay * ty);              // положение проекции человека на звене от A
                double tc = Math.max(0, Math.min(l, t));
                double d = Math.hypot(ax + tc * tx, ay + tc * ty);
                if (d < bestD) {
                    bestD = d; bestA = a; bestB = b; bax = ax; bay = ay; ux = tx; uy = ty; len = l;
                }
            }
        }
        if (bestA == null) return null;

        double alongFromA = -(bax * ux + bay * uy);          // человек от точки A вдоль звена, «+» к B
        double across = -(bax * -uy + bay * ux);             // человек относительно прямой, «+» слева
        List<Ref> refs = new ArrayList<>();
        Ref ra = new Ref(bestA, alongFromA);
        Ref rb = new Ref(bestB, alongFromA - len);           // для B положительным считается «дальше B»
        if (Math.abs(ra.along) <= Math.abs(rb.along)) { refs.add(ra); refs.add(rb); }
        else { refs.add(rb); refs.add(ra); }

        double bearing = Math.toDegrees(Math.atan2(ux, uy));
        if (bearing < 0) bearing += 360;
        return new Result(ds.source, refs, across, nearestPoint, bearing, 2);
    }
}
