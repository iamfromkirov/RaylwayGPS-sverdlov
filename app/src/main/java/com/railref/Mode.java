package com.railref;

/** Выбор источников на экране. */
enum Mode {
    ODD("Нечётный: 1 путь и километры", Source.ODD, Source.KM),
    EVEN("Чётный: 2 путь и километры", Source.EVEN, Source.KM),
    KM("Километры", Source.KM),
    ALL("Все источники", Source.ODD, Source.EVEN, Source.KM);

    final String title;
    final Source[] sources;
    Mode(String title, Source... sources) { this.title = title; this.sources = sources; }
}
