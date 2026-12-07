package com.railref;

/**
 * Геометрия схемы привязки (в условных единицах, ширина W × высота H).
 * Трасса горизонтальна, возрастание номеров — вправо; «слева» по ходу — вверху, «справа» — внизу.
 * Две точки звена на трассе, человек (с перпендикуляром к трассе), размерная линия «+XX м»
 * от ближайшей точки до основания перпендикуляра. Подписи точек и размер — с противоположной от человека стороны.
 * Подписи точек короткие (полные названия — в тексте над схемой). Рисуется на Android в SchemeView; тот же расчёт использует проверка (tools/Check) для предпросмотра.
 */
final class Scheme {
    static final float H = 150;

    final float w;
    final float trackY;
    /** Точки звена: левая и правая на экране. */
    final float xL, xR;
    final String labelL, labelR;
    /** Человек и основание перпендикуляра на трассе. */
    final float px, py;
    final boolean onLine;
    final String acrossText;
    final boolean acrossTextRight;   // выравнивать текст влево от линии (если человек у правого края)
    /** Размерная линия: от xA до xB на высоте dimY, подпись по центру на высоте dimTextY. */
    final float dimY, dimTextY, dimXA, dimXB;
    final String dimText;
    /** Центры строк подписей точек и их допустимая ширина. */
    final float labelY, labelMaxW;
    final String caption = "→ возрастание номеров";

    private Scheme(Result r, float w) {
        this.w = w;
        trackY = H / 2;

        // левая точка — та, от которой человек дальше «вправо» (along больше)
        Ref a = r.refs.get(0);
        Ref b = r.refs.size() > 1 ? r.refs.get(1) : null;
        Ref left = a, right = b;
        if (b != null && b.along > a.along) { left = b; right = a; }

        float x0 = 0.22f * w, x1 = 0.78f * w;
        double t;
        if (right == null) { t = 0.5; xL = xR = w / 2; }
        else {
            double len = Math.max(1, left.along - right.along);
            t = Math.max(-0.3, Math.min(1.3, left.along / len));
            xL = x0; xR = x1;
        }
        px = (float) (x0 + t * (x1 - x0));
        labelL = left.pt.shortLabel();
        labelR = right == null ? "" : right.pt.shortLabel();

        long side = Math.round(Math.abs(r.across));
        onLine = side == 0;
        float dirY = onLine ? 0 : (r.across > 0 ? -1 : 1); // слева — вверх
        py = trackY + dirY * 46;
        acrossText = onLine ? "на линии" : side + " м " + (r.across > 0 ? "слева" : "справа");
        acrossTextRight = px > 0.62f * w;

        float o = dirY == 0 ? 1 : -dirY; // сторона подписей — противоположная человеку
        dimY = trackY + o * 14;
        dimTextY = trackY + o * 29;
        labelY = trackY + o * 46;
        labelMaxW = 0.42f * w;

        boolean nearestIsLeft = a == left;
        if (right == null) { dimXA = xL; dimXB = px; }
        else if (nearestIsLeft) { dimXA = xL; dimXB = px; }
        else { dimXA = px; dimXB = xR; }
        long n = Math.round(a.along);
        dimText = (n > 0 ? "+" : n < 0 ? "−" : "") + Math.abs(n) + " м";
    }

    static Scheme of(Result r, float w) { return new Scheme(r, w); }
}
