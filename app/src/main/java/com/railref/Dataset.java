package com.railref;

import java.util.List;

/** Один источник: непрерывные участки, точки в порядке файла. */
final class Dataset {
    final Source source;
    final List<List<Pt>> segments;
    /** Сколько точек пришло из самого XML-файла (остальное — дополнительные). */
    final int fileCount;

    Dataset(Source source, List<List<Pt>> segments) { this(source, segments, -1); }

    Dataset(Source source, List<List<Pt>> segments, int fileCount) {
        this.source = source; this.segments = segments;
        this.fileCount = fileCount < 0 ? count(segments) : fileCount;
    }

    int size() { return count(segments); }

    private static int count(List<List<Pt>> segs) { int n = 0; for (List<Pt> s : segs) n += s.size(); return n; }
}
