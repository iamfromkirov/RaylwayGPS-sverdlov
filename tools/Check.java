package com.railref;

import java.nio.file.*;
import java.util.*;

/** Проверка расчёта без Android: java -cp out com.railref.Check <папка с xml>. */
public class Check {
    static int bad = 0;
    static void ok(boolean c, String m) { if (!c) { bad++; System.out.println("ОШИБКА: " + m); } }

    public static void main(String[] a) throws Exception {
        // 1. синтетика: прямая под азимутом 30°, шаг 300 м
        double br = Math.toRadians(30), lat0 = 55, lon0 = 50, k = Math.PI / 180 * Geo.R;
        List<Pt> line = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            double d = i * 300;
            line.add(new Pt(10000 + i, "S" + i, lat0 + d * Math.cos(br) / k,
                    lon0 + d * Math.sin(br) / k / Math.cos(Math.toRadians(lat0)), false));
        }
        Dataset syn = new Dataset(Source.ODD, new ArrayList<>(List.of(line)));
        // человек: у точки №8 + 40 м вперёд (возрастание) и 25 м влево
        Pt p8 = line.get(8);
        double[] pos = shift(p8, br, 40, 25);
        Result r = Locator.locate(syn, pos[0], pos[1]);
        System.out.printf("синтетика: %s %+.1f м, сторона %+.1f м, азимут %.1f, окно %d%n",
                r.refs.get(0).pt.label(), r.refs.get(0).along, r.across, r.bearing, r.fitPoints);
        ok(r.refs.get(0).pt.num == 10008, "ближайшая точка №8");
        ok(Math.abs(r.refs.get(0).along - 40) < 0.5, "вдоль +40");
        ok(Math.abs(r.across - 25) < 0.5, "в сторону 25 влево");
        ok(Math.abs(r.bearing - 30) < 0.1, "азимут 30");
        ok(r.refs.size() == 2 && r.refs.get(1).pt.num == 10009 && Math.abs(r.refs.get(1).along + 260) < 0.5, "вторая точка №9 −260");
        // дуга: точки на окружности радиуса 2 км, человек в 150 м снаружи и внутри между точками 10 и 11
        List<Pt> arc = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            double ang = Math.toRadians(i * 8);
            arc.add(new Pt(10000 + i, "", lat0 + 2000 * Math.sin(ang) / k, lon0 + 2000 * (1 - Math.cos(ang)) / k / Math.cos(Math.toRadians(lat0)), false));
        }
        Dataset da = new Dataset(Source.ODD, new ArrayList<>(List.of(arc)));
        Pt m = arc.get(10), m2 = arc.get(11);
        double mlat = (m.lat + m2.lat) / 2, mlon = (m.lon + m2.lon) / 2;
        Result ra = Locator.locate(da, mlat, mlon);
        ok(ra.across == ra.across && Math.abs(ra.across) < 0.01 && Math.abs(ra.refs.get(0).along) > 0, "середина звена дуги");
        System.out.printf("дуга: %s %+.1f, %s %+.1f, сторона %+.2f%n", ra.refs.get(0).pt.label(), ra.refs.get(0).along, ra.refs.get(1).pt.label(), ra.refs.get(1).along, ra.across);
        // назад и вправо
        pos = shift(p8, br, -70, -10);
        r = Locator.locate(syn, pos[0], pos[1]);
        ok(Math.abs(r.refs.get(0).along + 70) < 0.5 && Math.abs(r.across + 10) < 0.5, "назад 70 вправо 10");
        System.out.printf("синтетика назад: %s %+.1f, сторона %+.1f%n", r.refs.get(0).pt.label(), r.refs.get(0).along, r.across);

        // 2. реальные файлы
        if (a.length > 0) {
            Map<Source, Dataset> ds = new EnumMap<>(Source.class);
            try (var st = Files.list(Path.of(a[0]))) {
                for (Path p : (Iterable<Path>) st::iterator) {
                    Source s = Loader.sourceOf(p.getFileName().toString());
                    if (s != null) ds.put(s, Loader.parse(s, Files.readAllBytes(p)));
                }
            }
            Random rnd = new Random(1);
            for (var e : ds.entrySet()) {
                Dataset d = e.getValue();
                System.out.printf("%s: точек %d, участков %d%n", e.getKey().title, d.size(), d.segments.size());
                int n = 0, good = 0, signOk = 0; double errAlong = 0, errAcross = 0;
                for (int t = 0; t < 400; t++) {
                    List<Pt> seg = d.segments.get(rnd.nextInt(d.segments.size()));
                    if (seg.size() < 12) continue;
                    if (seg.size() < 12) continue;
                    int i = 3 + rnd.nextInt(seg.size() - 6);
                    Pt p = seg.get(i), q = seg.get(i + 1);
                    double dist = Geo.distance(p, q);
                    if (dist < 120 || dist > 2000) continue;
                    // направление на следующую точку; сдвиг на 15 % пути вперёд и 20 м влево
                    double cos = Math.cos(Math.toRadians(p.lat));
                    double bx = (q.lon - p.lon) * cos, by = q.lat - p.lat;
                    double brg = Math.atan2(bx, by);
                    double fwd = dist * 0.15;
                    double[] ps = shift(p, brg, fwd, 20);
                    Result rr = Locator.locate(d, ps[0], ps[1]);
                    n++;
                    Ref f = rr.refs.get(0);
                    if (f.pt == p) good++;
                    if (f.pt == p && f.along > 0) signOk++;
                    if (f.pt == p) { errAlong += Math.abs(f.along - fwd); errAcross += Math.abs(rr.across - 20); }
                }
                System.out.printf("  проверок %d, ближайшая верна %d, знак «+» верен %d, ср. ошибка вдоль %.1f м, в сторону %.1f м%n",
                        n, good, signOk, errAlong / Math.max(1, good), errAcross / Math.max(1, good));
                ok(n > 20 && good > 0.9 * n, e.getKey() + ": ближайшая точка");
                ok(signOk > 0.9 * good, e.getKey() + ": знак");
            }
            // пример
            Dataset o = ds.get(Source.ODD);
            List<Pt> big = o.segments.get(0); for (var sg : o.segments) if (sg.size() > big.size()) big = sg;
            Pt p = big.get(10);
            Result rr = Locator.locate(o, p.lat + 0.0001, p.lon + 0.0001);
            System.out.println("пример: " + rr.refs.get(0).pt.label() + String.format(" %+.0f м, сторона %+.0f м", rr.refs.get(0).along, rr.across));
        }
        System.out.println(bad == 0 ? "ВСЁ В ПОРЯДКЕ" : "ОШИБОК: " + bad);
        System.exit(bad == 0 ? 0 : 1);
    }

    /** Сдвиг от точки: ahead м по азимуту brg и left м влево от него. */
    static double[] shift(Pt p, double brg, double ahead, double left) {
        double k = Math.PI / 180 * Geo.R, cos = Math.cos(Math.toRadians(p.lat));
        double e = ahead * Math.sin(brg) + left * -Math.cos(brg);
        double nn = ahead * Math.cos(brg) + left * Math.sin(brg);
        return new double[]{p.lat + nn / k, p.lon + e / k / cos};
    }
}
