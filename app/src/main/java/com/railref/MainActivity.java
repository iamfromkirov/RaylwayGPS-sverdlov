package com.railref;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Единственный экран: шапка, статус (файлы, GPS) и привязка по всем трём источникам. */
public class MainActivity extends Activity implements LocationListener {
    private static final int REQ_PERM = 2;
    /** Папка в assets (из data/ в проекте), данные которой встроены в APK. */
    private static final String BUNDLED = "balezino-zilay";
    /** Точность хуже этого значения выделяется красным, м. */
    private static final float BAD_ACCURACY_M = 10;
    /** Дальше этого расстояния до ближайшей точки расчёт не показывается, м. */
    static final double FAR_M = 5000;
    private static final int RED = Color.rgb(0xD3, 0x2F, 0x2F);

    private final Map<Source, Dataset> data = new EnumMap<>(Source.class);
    private Location last;
    private long lastGpsFix; // время последнего определения именно по GPS, мс

    private TextView status, result;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 21) getWindow().setStatusBarColor(Color.rgb(0x8E, 0x00, 0x00));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView header = new TextView(this);
        header.setText("Привязка трассы");
        header.setTextColor(Color.WHITE);
        header.setTextSize(20);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(RED);
        header.setPadding(dp(16), dp(14), dp(16), dp(14));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        int pad = dp(14);
        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(pad, pad, pad, 0);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        result = new TextView(this);
        result.setTextSize(22);
        result.setPadding(pad, dp(12), pad, pad);
        ScrollView sv = new ScrollView(this);
        sv.addView(result);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);

        loadBundled();
        startGps();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    // ---------- данные ----------

    private void loadBundled() {
        try {
            String[] names = getAssets().list(BUNDLED);
            if (names == null) return;
            for (String name : names) {
                Source s = Loader.sourceOf(name);
                if (s == null) continue;
                try (InputStream in = getAssets().open(BUNDLED + "/" + name)) {
                    ByteArrayOutputStream o = new ByteArrayOutputStream();
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
                    data.put(s, Loader.parse(s, o.toByteArray()));
                }
            }
        } catch (IOException ignored) { }
    }

    // ---------- GPS ----------

    private boolean hasPermission() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void startGps() {
        if (!hasPermission()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_PERM);
            refresh();
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        try {
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                if (!lm.getAllProviders().contains(p)) continue;
                lm.requestLocationUpdates(p, 1000, 0, this);
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (last == null || l.getTime() > last.getTime())) last = l;
            }
        } catch (SecurityException | IllegalArgumentException ignored) { }
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] grants) {
        if (code == REQ_PERM) startGps();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        ((LocationManager) getSystemService(Context.LOCATION_SERVICE)).removeUpdates(this);
    }

    @Override public void onLocationChanged(Location l) {
        long now = System.currentTimeMillis();
        if (LocationManager.GPS_PROVIDER.equals(l.getProvider())) lastGpsFix = now;
        // пока есть свежий GPS, координаты сети не берём
        else if (now - lastGpsFix < 10000) return;
        last = l;
        refresh();
    }
    @Override public void onProviderEnabled(String p) { refresh(); }
    @Override public void onProviderDisabled(String p) { refresh(); }
    @Override public void onStatusChanged(String p, int s, Bundle e) { }

    // ---------- вывод ----------

    private boolean gpsOn() {
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        try { return lm.isProviderEnabled(LocationManager.GPS_PROVIDER); } catch (RuntimeException e) { return false; }
    }

    private static void add(SpannableStringBuilder sb, String text, boolean red) {
        int from = sb.length();
        sb.append(text);
        if (red) sb.setSpan(new ForegroundColorSpan(RED), from, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static String sourceName(String provider) {
        if (provider == null) return "неизвестен";
        switch (provider) {
            case LocationManager.GPS_PROVIDER: return "GPS";
            case LocationManager.NETWORK_PROVIDER: return "сеть";
            case LocationManager.PASSIVE_PROVIDER: return "пассивный";
            default: return provider;
        }
    }

    private void refresh() {
        SpannableStringBuilder st = new SpannableStringBuilder();
        for (Source s : Source.values()) {
            Dataset d = data.get(s);
            st.append(s.title).append(": ").append(d == null ? "нет файла" : d.size() + " точек").append('\n');
        }
        st.append("GPS: ");
        boolean on = gpsOn();
        add(st, on ? "вкл." : "выкл.", !on);
        st.append('\n');

        if (last == null) {
            st.append("Координаты: нет");
            status.setText(st);
            result.setText(hasPermission() ? "Ожидание координат…" : "Нет разрешения на определение местоположения");
            return;
        }
        st.append(String.format(Locale.US, "Координаты: %.6f, %.6f%n", last.getLatitude(), last.getLongitude()));
        st.append("Точность: ");
        if (last.hasAccuracy()) {
            add(st, String.format(Locale.US, "%.0f", last.getAccuracy()), last.getAccuracy() > BAD_ACCURACY_M);
            st.append(" м\n");
        } else {
            add(st, "нет данных\n", true);
        }
        st.append("Источник координат: ");
        add(st, sourceName(last.getProvider()), !LocationManager.GPS_PROVIDER.equals(last.getProvider()));
        status.setText(st);

        StringBuilder sb = new StringBuilder();
        for (Source s : Source.values()) {
            Dataset d = data.get(s);
            if (d == null) { sb.append(s.title).append(": файл не загружен\n\n"); continue; }
            Result r = Locator.locate(d, last.getLatitude(), last.getLongitude());
            if (r != null) sb.append(format(r)).append("\n\n");
        }
        result.setText(sb.toString().trim());
    }

    static String format(Result r) {
        if (r.nearest > FAR_M)
            return r.source.title + "\nДалеко до трассы: до ближайшей точки " + Math.round(r.nearest) + " м";
        StringBuilder sb = new StringBuilder(r.source.title).append('\n');
        for (Ref f : r.refs)
            sb.append(f.pt.label()).append(' ').append(signed(f.along)).append(" м\n");
        long side = Math.round(Math.abs(r.across));
        sb.append(side == 0 ? "на линии" : side + " м " + (r.across > 0 ? "слева" : "справа"));
        sb.append("\n(+ в сторону возрастания номеров, азимут ").append(Math.round(r.bearing)).append("°)");
        return sb.toString();
    }

    private static String signed(double v) {
        long n = Math.round(v);
        return (n > 0 ? "+" : n < 0 ? "−" : "") + Math.abs(n);
    }
}
