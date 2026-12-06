package com.railref;

import java.util.List;

/** Один загруженный файл: непрерывные участки, точки в порядке файла. */
final class Dataset {
    final Source source;
    final List<List<Pt>> segments;

    Dataset(Source source, List<List<Pt>> segments) { this.source = source; this.segments = segments; }

    int size() { int n = 0; for (List<Pt> s : segments) n += s.size(); return n; }
}
