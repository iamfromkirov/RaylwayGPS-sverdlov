package com.railref;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Единственный экран: выбор источников, загрузка XML, текущая привязка по GPS. */
public class MainActivity extends Activity implements LocationListener {
    private static final int REQ_FILES = 1, REQ_PERM = 2;

    private final Map<Source, Dataset> data = new EnumMap<>(Source.class);
    private Mode mode = Mode.ALL;
    private Location last;

    private TextView status, gps, result;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("railref", MODE_PRIVATE);
        try { mode = Mode.valueOf(prefs.getString("mode", Mode.ALL.name())); } catch (RuntimeException ignored) { }

        int pad = dp(14);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        Spinner spinner = new Spinner(this);
        Mode[] modes = Mode.values();
        String[] titles = new String[modes.length];
        for (int i = 0; i < modes.length; i++) titles[i] = modes[i].title;
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, titles));
        spinner.setSelection(mode.ordinal());
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                mode = Mode.values()[pos];
                prefs.edit().putString("mode", mode.name()).apply();
                refresh();
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(spinner);

        Button load = new Button(this);
        load.setText("Загрузить XML-файлы (1u, 2u, krp)");
        load.setOnClickListener(v -> pickFiles());
        root.addView(load);

        Button reset = new Button(this);
        reset.setText("Вернуть встроенные данные (Балезино — Зилай)");
        reset.setOnClickListener(v -> resetToBundled());
        root.addView(reset);

        status = text(14);
        gps = text(14);
        result = text(22);
        result.setPadding(0, dp(12), 0, 0);
        root.addView(status);
        root.addView(gps);

        ScrollView sv = new ScrollView(this);
        sv.addView(result);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);

        loadStored();
        startGps();
    }

    private TextView text(int sp) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setGravity(Gravity.START);
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    // ---------- файлы ----------

    private void pickFiles() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_FILES);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent d) {
        super.onActivityResult(req, res, d);
        if (req != REQ_FILES || res != RESULT_OK || d == null) return;
        java.util.List<Uri> uris = new java.util.ArrayList<>();
        if (d.getClipData() != null)
            for (int i = 0; i < d.getClipData().getItemCount(); i++) uris.add(d.getClipData().getItemAt(i).getUri());
        else if (d.getData() != null) uris.add(d.getData());

        StringBuilder err = new StringBuilder();
        for (Uri u : uris) {
            String name = displayName(u);
            Source s = Loader.sourceOf(name);
            if (s == null) { err.append(name).append(": не 1u, 2u и не krp\n"); continue; }
            try {
                byte[] bytes = readAll(u);
                Dataset ds = Loader.parse(s, bytes);          // сначала проверка, потом сохранение
                try (FileOutputStream o = new FileOutputStream(new File(getFilesDir(), s.name() + ".xml"))) { o.write(bytes); }
                data.put(s, ds);
            } catch (IOException e) {
                err.append(name).append(": ").append(e.getMessage()).append('\n');
            }
        }
        if (err.length() > 0) new AlertDialog.Builder(this).setTitle("Не загружено").setMessage(err).setPositiveButton("OK", null).show();
        refresh();
    }

    private String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return c.getString(i);
            }
        } catch (RuntimeException ignored) { }
        String p = u.getLastPathSegment();
        return p == null ? "" : p;
    }

    private byte[] readAll(Uri u) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) throw new IOException("не открывается");
            return readStream(in);
        }
    }

    /** Папка в assets (из data/ в проекте), данные которой встроены в APK. */
    private static final String BUNDLED = "balezino-zilay";

    private static byte[] readStream(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
        return o.toByteArray();
    }

    /** Загруженные пользователем файлы важнее встроенных. */
    private void loadStored() {
        data.clear();
        try {
            String[] names = getAssets().list(BUNDLED);
            if (names != null) for (String name : names) {
                Source s = Loader.sourceOf(name);
                if (s == null) continue;
                try (InputStream in = getAssets().open(BUNDLED + "/" + name)) {
                    data.put(s, Loader.parse(s, readStream(in)));
                }
            }
        } catch (IOException ignored) { }
        for (Source s : Source.values()) {
            File f = new File(getFilesDir(), s.name() + ".xml");
            if (!f.isFile()) continue;
            try (FileInputStream in = new FileInputStream(f)) {
                data.put(s, Loader.parse(s, readStream(in)));
            } catch (IOException ignored) { }
        }
        refresh();
    }

    private void resetToBundled() {
        for (Source s : Source.values()) //noinspection ResultOfMethodCallIgnored
            new File(getFilesDir(), s.name() + ".xml").delete();
        loadStored();
    }

    // ---------- GPS ----------

    private void startGps() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_PERM);
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
            Location l = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (l != null) last = l;
        } catch (SecurityException | IllegalArgumentException e) {
            Toast.makeText(this, "GPS недоступен: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] grants) {
        if (code == REQ_PERM && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) startGps();
        else refresh();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        ((LocationManager) getSystemService(Context.LOCATION_SERVICE)).removeUpdates(this);
    }

    @Override public void onLocationChanged(Location l) { last = l; refresh(); }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { refresh(); }
    @Override public void onStatusChanged(String p, int s, Bundle e) { }

    // ---------- вывод ----------

    private void refresh() {
        StringBuilder st = new StringBuilder();
        for (Source s : Source.values()) {
            Dataset d = data.get(s);
            st.append(s.title).append(": ").append(d == null ? "не загружен" : d.size() + " точек").append('\n');
        }
        status.setText(st.toString().trim());

        if (last == null) {
            gps.setText("GPS: нет координат");
            result.setText("Ожидание GPS…");
            return;
        }
        gps.setText(String.format(Locale.US, "GPS: %.6f, %.6f  ±%.0f м", last.getLatitude(), last.getLongitude(),
                last.hasAccuracy() ? last.getAccuracy() : Float.NaN));

        StringBuilder sb = new StringBuilder();
        boolean any = false;
        for (Source s : mode.sources) {
            Dataset d = data.get(s);
            if (d == null) { sb.append(s.title).append(": файл не загружен\n\n"); continue; }
            Result r = Locator.locate(d, last.getLatitude(), last.getLongitude());
            if (r == null) continue;
            any = true;
            sb.append(format(r)).append("\n\n");
        }
        if (!any && sb.length() == 0) sb.append("Нет данных для выбранных источников");
        result.setText(sb.toString().trim());
    }

    /** Дальше этого расстояния до ближайшей точки расчёт не показывается, м. */
    static final double FAR_M = 5000;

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
