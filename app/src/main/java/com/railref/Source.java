package com.railref;

enum Source {
    ODD("Нечётный (1u)"), EVEN("Чётный (2u)"), KM("Километры (krp)");

    final String title;
    Source(String title) { this.title = title; }
}
