package com.railref;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Дополнительные точки трассы из CSV «название;широта;долгота» (СКПС, ДСКПСУ, с.т.).
 * Это не километры: точки группируются по перегону и типу устройства (текст до «№»),
 * внутри группы упорядочиваются по номеру после «№» и разбиваются на участки так же, как 1u/2u.
 * Одни и те же точки добавляются и в нечётный, и в чётный источник.
 */
final class Skps {
    private static final Pattern ROW = Pattern.compile(
            "^(.*?);\"(\\d+)°(\\d+)[\u2018'\u2019\u2032](\\d+(?:\\.\\d+)?)\"+N\";\"(\\d+)°(\\d+)[\u2018'\u2019\u2032](\\d+(?:\\.\\d+)?)\"+E\"$");
    private static final Pattern NUM = Pattern.compile("№\\s*\\.?\\s*(\\d+)");

    private Skps() {}

    private static final class Row {
        final int n; final Pt pt;
        Row(int n, Pt pt) { this.n = n; this.pt = pt; }
    }

    /** Разбирает CSV (UTF-8) в участки; строки без «№» или с неразобранными координатами пропускаются. */
    static List<List<Pt>> parse(byte[] data) {
        String text = new String(data, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1);

        Map<String, List<Row>> groups = new LinkedHashMap<>();
        boolean header = true;
        for (String line : text.split("\\r?\\n")) {
            line = line.trim();
            if (line.isEmpty()) continue;
            if (header) { header = false; if (!line.contains("\"")) continue; }
            Matcher m = ROW.matcher(line);
            if (!m.matches()) continue;
            String name = m.group(1);
            Matcher nm = NUM.matcher(name);
            if (!nm.find()) continue;
            int n = Integer.parseInt(nm.group(1));
            String title = name.substring(0, nm.start()).replace('_', ' ').replaceAll("\\s+", " ").trim();
            String key = title.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{Nd}]", "");
            double lat = dms(m.group(2), m.group(3), m.group(4));
            double lon = dms(m.group(5), m.group(6), m.group(7));
            groups.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(new Row(n, new Pt(n, title, lat, lon, false, name.trim())));
        }

        List<List<Pt>> segments = new ArrayList<>();
        for (List<Row> g : groups.values()) {
            g.sort(Comparator.comparingInt(r -> r.n)); // стабильная: при равных номерах порядок файла
            List<Pt> cur = new ArrayList<>();
            for (Row r : g) {
                if (!cur.isEmpty() && Geo.distance(cur.get(cur.size() - 1), r.pt) > Loader.GAP_M) {
                    segments.add(cur);
                    cur = new ArrayList<>();
                }
                cur.add(r.pt);
            }
            if (!cur.isEmpty()) segments.add(cur);
        }
        return segments;
    }

    private static double dms(String d, String m, String s) {
        return Integer.parseInt(d) + Integer.parseInt(m) / 60.0 + Double.parseDouble(s) / 3600.0;
    }

    /** Новый набор: участки исходного набора плюс дополнительные. */
    static Dataset merge(Dataset base, List<List<Pt>> extra) {
        List<List<Pt>> all = new ArrayList<>(base.segments);
        all.addAll(extra);
        return new Dataset(base.source, all, base.size());
    }
}
