package com.railref;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class Loader {
    /** Разрыв между соседними записями больше этого значения начинает новый участок. */
    static final double GAP_M = 8000;

    private Loader() {}

    /** Определяет тип файла по имени: ...1u.xml, ...2u.xml, krp. */
    static Source sourceOf(String fileName) {
        String n = fileName.toLowerCase(Locale.ROOT);
        if (n.endsWith("1u.xml")) return Source.ODD;
        if (n.endsWith("2u.xml")) return Source.EVEN;
        if (n.contains("krp")) return Source.KM;
        return null;
    }

    static List<String> decodeLines(byte[] data) {
        String text = new String(data, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) text = text.substring(1);
        List<String> lines = new ArrayList<>();
        for (String s : text.split("\\r?\\n")) {
            s = s.trim();
            if (!s.isEmpty()) lines.add(Cipher.decode(s));
        }
        return lines;
    }

    static Dataset parse(Source source, byte[] data) throws IOException {
        List<String> lines = decodeLines(data);
        int width = source == Source.KM ? 4 : 3;
        if (lines.isEmpty() || lines.size() % width != 0)
            throw new IOException(source.title + ": " + lines.size() + " строк, а должно быть кратно "
                    + width + ". Возможно, выбран не тот файл.");

        List<Pt> all = new ArrayList<>(lines.size() / width);
        for (int i = 0; i < lines.size(); i += width) {
            try {
                if (source == Source.KM) {
                    // километр, длина (м), долгота, широта
                    all.add(new Pt(Integer.parseInt(lines.get(i)), "",
                            Double.parseDouble(lines.get(i + 3)), Double.parseDouble(lines.get(i + 2)), true));
                } else {
                    // 5 цифр номера + имя сигнала, широта, долгота
                    String head = lines.get(i);
                    all.add(new Pt(Integer.parseInt(head.substring(0, 5)), head.substring(5),
                            Double.parseDouble(lines.get(i + 1)), Double.parseDouble(lines.get(i + 2)), false));
                }
            } catch (RuntimeException e) {
                throw new IOException(source.title + ": не разобрана запись " + (i / width + 1)
                        + " («" + lines.get(i) + "»)");
            }
        }

        List<List<Pt>> segments = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= all.size(); i++) {
            if (i < all.size() && Geo.distance(all.get(i - 1), all.get(i)) <= GAP_M) continue;
            segments.add(new ArrayList<>(all.subList(start, i)));
            start = i;
        }
        return new Dataset(source, segments);
    }
}
