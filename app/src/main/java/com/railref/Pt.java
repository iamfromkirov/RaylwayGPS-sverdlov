package com.railref;

/** Точка трассы: светофор (1u/2u) или километровый столб (krp). */
final class Pt {
    final int num;       // номер точки (10000+N) или километр
    final String name;   // имя сигнала, у столба пусто
    final double lat, lon;
    final boolean km;
    /** Полное название точки как в источнике (CSV); если задано, показывается вместо номера и имени. */
    final String fullName;

    Pt(int num, String name, double lat, double lon, boolean km) {
        this(num, name, lat, lon, km, null);
    }

    Pt(int num, String name, double lat, double lon, boolean km, String fullName) {
        this.num = num; this.name = name; this.lat = lat; this.lon = lon; this.km = km; this.fullName = fullName;
    }

    String label() {
        if (fullName != null) return fullName;
        if (km) return "км " + num;
        int n = num >= 10000 ? num - 10000 : num;
        return "№" + n + (name.isEmpty() ? "" : " (" + name + ")");
    }

    /** Короткая подпись для схемы: у точек с полным названием — только номер, чтобы подпись не обрезалась. */
    String shortLabel() {
        return fullName != null ? "№" + num : label();
    }
}
