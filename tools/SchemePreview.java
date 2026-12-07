package com.railref;

import java.nio.file.*;
import java.util.*;

/** Предпросмотр схемы привязки в SVG (те же расчёты, что в SchemeView): java ... SchemePreview <out.svg> <папка data>. */
public class SchemePreview {
    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;"); }

    static String ell(String s, int max) { return s.length() <= max ? s : s.substring(0, max / 2) + "…" + s.substring(s.length() - max / 2 + 1); }

    static String draw(Result r, float w, float oy) {
        Scheme s = Scheme.of(r, w);
        StringBuilder b = new StringBuilder();
        String g = "<g transform='translate(0," + oy + ")' font-family='sans-serif' font-size='11'>";
        b.append(g);
        b.append(String.format(Locale.US, "<rect x='0' y='0' width='%.0f' height='%.0f' fill='#fff' stroke='#ddd'/>", w, Scheme.H));
        b.append(String.format(Locale.US, "<text x='4' y='12' fill='#757575'>%s</text>", esc(s.caption)));
        b.append(String.format(Locale.US, "<line x1='4' y1='%.1f' x2='%.1f' y2='%.1f' stroke='#455A64' stroke-width='3'/>", s.trackY, w - 4, s.trackY));
        b.append(String.format(Locale.US, "<polygon points='%.1f,%.1f %.1f,%.1f %.1f,%.1f' fill='#455A64'/>", w - 4, s.trackY, w - 14, s.trackY - 5, w - 14, s.trackY + 5));
        if (!s.onLine) {
            b.append(String.format(Locale.US, "<line x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f' stroke='#D32F2F' stroke-width='2' stroke-dasharray='5 4'/>", s.px, s.py, s.px, s.trackY));
            b.append(String.format(Locale.US, "<text x='%.1f' y='%.1f' fill='#D32F2F' text-anchor='%s'>%s</text>",
                    s.px + (s.acrossTextRight ? -6 : 6), (s.py + s.trackY) / 2 + 4, s.acrossTextRight ? "end" : "start", esc(s.acrossText)));
        }
        b.append(String.format(Locale.US, "<g stroke='#1565C0' stroke-width='1.5'><line x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f'/><line x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f'/><line x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f'/></g>",
                s.dimXA, s.dimY, s.dimXB, s.dimY, s.dimXA, s.dimY - 4, s.dimXA, s.dimY + 4, s.dimXB, s.dimY - 4, s.dimXB, s.dimY + 4));
        b.append(String.format(Locale.US, "<text x='%.1f' y='%.1f' fill='#1565C0' text-anchor='middle'>%s</text>", (s.dimXA + s.dimXB) / 2, s.dimTextY + 4, esc(s.dimText)));
        b.append(String.format(Locale.US, "<circle cx='%.1f' cy='%.1f' r='5' fill='#1565C0'/>", s.xL, s.trackY));
        b.append(lab(s, s.labelL, s.xL));
        if (!s.labelR.isEmpty()) {
            b.append(String.format(Locale.US, "<circle cx='%.1f' cy='%.1f' r='5' fill='#1565C0'/>", s.xR, s.trackY));
            b.append(lab(s, s.labelR, s.xR));
        }
        b.append(String.format(Locale.US, "<circle cx='%.1f' cy='%.1f' r='7' fill='#D32F2F'/>", s.px, s.py));
        if (!s.onLine) b.append(String.format(Locale.US, "<circle cx='%.1f' cy='%.1f' r='3' fill='#D32F2F'/>", s.px, s.trackY));
        b.append("</g>");
        return b.toString();
    }

    static String lab(Scheme s, String t, float x) {
        String e = ell(t, 30);
        float half = e.length() * 5.6f / 2; // грубая оценка ширины
        float cx = Math.max(half + 2, Math.min(s.w - half - 2, x));
        return String.format(Locale.US, "<text x='%.1f' y='%.1f' fill='#212121' text-anchor='middle'>%s</text>", cx, s.labelY + 4, esc(e));
    }

    public static void main(String[] a) throws Exception {
        List<List<Pt>> extra = Skps.parse(Files.readAllBytes(Path.of(a[1], "skps2.csv")));
        Dataset odd = Skps.merge(Loader.parse(Source.ODD, Files.readAllBytes(Path.of(a[1], "1u.xml"))), extra);
        Dataset km = Loader.parse(Source.KM, Files.readAllBytes(Path.of(a[1], "krp_0411.xml")));
        double[][] pos = {{57.878543, 53.172485}, {57.8947, 53.1092}};
        List<Result> rs = new ArrayList<>();
        rs.add(Locator.locate(odd, pos[0][0], pos[0][1]));
        rs.add(Locator.locate(km, pos[0][0], pos[0][1]));
        rs.add(Locator.locate(odd, pos[1][0], pos[1][1]));
        // человек справа и дальше конца звена
        Pt p = km.segments.get(0).get(10), q = km.segments.get(0).get(11);
        rs.add(Locator.locate(km, q.lat + (q.lat - p.lat) * 0.3 - 0.0002, q.lon + (q.lon - p.lon) * 0.3 + 0.0003));
        float w = 360; StringBuilder sb = new StringBuilder();
        float y = 0;
        for (Result r : rs) { sb.append(draw(r, w, y)); y += Scheme.H + 8; }
        Files.writeString(Path.of(a[0]), String.format(Locale.US, "<svg xmlns='http://www.w3.org/2000/svg' width='%.0f' height='%.0f' style='background:#fafafa'>%s</svg>", w, y, sb));
        for (Result r : rs) System.out.println(r.text().replace("\n", " | "));
    }
}
