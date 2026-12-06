package com.railref;

/** Точка трассы: светофор (1u/2u) или километровый столб (krp). */
final class Pt {
    final int num;       // номер точки (10000+N) или километр
    final String name;   // имя сигнала, у столба пусто
    final double lat, lon;
    final boolean km;

    Pt(int num, String name, double lat, double lon, boolean km) {
        this.num = num; this.name = name; this.lat = lat; this.lon = lon; this.km = km;
    }

    String label() {
        if (km) return "км " + num;
        int n = num >= 10000 ? num - 10000 : num;
        return "№" + n + (name.isEmpty() ? "" : " (" + name + ")");
    }
}
