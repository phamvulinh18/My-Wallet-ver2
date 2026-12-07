package com.mywallet.client.net;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Định vị cục bộ trên Desktop (100% offline nội bộ Windows, không dùng HTTP/API ngoài):
 * 1) Đọc tọa độ từ Windows.Devices.Geolocation.Geolocator cục bộ của hệ điều hành.
 * 2) Lưu / đọc tọa độ ghim thủ công của người dùng tại ~/.mywallet/location.properties.
 * 3) Ánh xạ tên khu vực offline theo vùng tọa độ.
 */
public final class DesktopLocationHelper {

    public static final double FALLBACK_LAT = 16.029286;
    public static final double FALLBACK_LNG = 108.221369;
    public static final String FALLBACK_AREA = "Đang định vị...";

    public static final class GeoPoint {
        public final double lat;
        public final double lng;
        public final String areaName;
        public final boolean realDevice;

        public GeoPoint(double lat, double lng, String areaName, boolean realDevice) {
            this.lat = lat;
            this.lng = lng;
            this.areaName = areaName;
            this.realDevice = realDevice;
        }
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mywallet-geo-worker");
        t.setDaemon(true);
        return t;
    });

    private static volatile GeoPoint cached = loadInitialLocation();
    private static volatile long lastFetchMs = 0L;
    private static final Object GEO_LOCK = new Object();

    static {
        if (!prefFile().exists()) {
            refreshAsync(null);
        }
    }

    private DesktopLocationHelper() {}

    private static File prefFile() {
        return new File(System.getProperty("user.home"), ".mywallet/location.properties");
    }

    private static GeoPoint loadInitialLocation() {
        try {
            File f = prefFile();
            if (f.exists()) {
                Properties p = new Properties();
                try (FileInputStream in = new FileInputStream(f)) { p.load(in); }
                double lat = Double.parseDouble(p.getProperty("lat", "0"));
                double lng = Double.parseDouble(p.getProperty("lng", "0"));
                String name = p.getProperty("name", "").trim();
                if (Math.abs(lat) > 0.001 && Math.abs(lng) > 0.001) {
                    return new GeoPoint(lat, lng, name.isEmpty() ? resolveAreaLabel(lat, lng) : name, true);
                }
            }
        } catch (Exception ignored) {}
        return new GeoPoint(FALLBACK_LAT, FALLBACK_LNG, FALLBACK_AREA, false);
    }

    public static void saveManualLocation(double lat, double lng, String customName) {
        String label = (customName == null || customName.isBlank()) ? resolveAreaLabel(lat, lng) : customName.trim();
        cached = new GeoPoint(lat, lng, label, true);
        lastFetchMs = System.currentTimeMillis();
        try {
            File f = prefFile();
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            Properties p = new Properties();
            p.setProperty("lat", String.valueOf(lat));
            p.setProperty("lng", String.valueOf(lng));
            p.setProperty("name", label);
            try (FileOutputStream out = new FileOutputStream(f)) { p.store(out, "MyWallet Desktop Pin Location"); }
        } catch (Exception ignored) {}
    }

    public static void clearManualLocation() {
        try { prefFile().delete(); } catch (Exception ignored) {}
        cached = new GeoPoint(FALLBACK_LAT, FALLBACK_LNG, FALLBACK_AREA, false);
        lastFetchMs = 0L;
    }

    public static GeoPoint getCurrentLocation() {
        return cached;
    }

    public static GeoPoint getOrResolveLocationSync() {
        GeoPoint cur = cached;
        if (cur.realDevice) return cur;
        return fetchWindowsGeolocatorSync();
    }

    public static void refreshAsync(Runnable onUpdated) {
        if (prefFile().exists()) {
            if (onUpdated != null) onUpdated.run();
            return;
        }
        long now = System.currentTimeMillis();
        if (cached.realDevice && (now - lastFetchMs) < 90_000L) {
            if (onUpdated != null) onUpdated.run();
            return;
        }
        EXEC.submit(() -> {
            GeoPoint fresh = fetchBestAutoLocation();
            if (fresh != null && !prefFile().exists()) {
                cached = fresh;
                lastFetchMs = System.currentTimeMillis();
                if (onUpdated != null) onUpdated.run();
            }
        });
    }

    public static void forceAutoRefreshAsync(Runnable onUpdated) {
        try { prefFile().delete(); } catch (Exception ignored) {}
        lastFetchMs = 0L;
        EXEC.submit(() -> {
            GeoPoint fresh = fetchBestAutoLocation();
            if (fresh != null) {
                cached = fresh;
                lastFetchMs = System.currentTimeMillis();
            }
            if (onUpdated != null) onUpdated.run();
        });
    }

    public static GeoPoint fetchWindowsGeolocatorSync() {
        GeoPoint p = fetchBestAutoLocation();
        if (p != null) {
            cached = p;
            lastFetchMs = System.currentTimeMillis();
        }
        return cached;
    }

    private static GeoPoint fetchBestAutoLocation() {
        synchronized (GEO_LOCK) {
            if (cached.realDevice && (System.currentTimeMillis() - lastFetchMs) < 90_000L) {
                return cached;
            }
            GeoPoint winGeo = fetchWindowsGeolocator();
            if (winGeo != null) return winGeo;
            return new GeoPoint(FALLBACK_LAT, FALLBACK_LNG, resolveAreaLabel(FALLBACK_LAT, FALLBACK_LNG), false);
        }
    }

    private static GeoPoint fetchWindowsGeolocator() {
        try {
            String ps = "Add-Type -AssemblyName System.Runtime.WindowsRuntime; "
                    + "$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | ? { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]; "
                    + "Function Await($t, $r) { $m = $asTask.MakeGenericMethod($r); $nt = $m.Invoke($null, @($t)); $nt.Wait(6000) | Out-Null; $nt.Result }; "
                    + "$null = [Windows.Devices.Geolocation.Geolocator,Windows.Devices.Geolocation,ContentType=WindowsRuntime]; "
                    + "$geo = New-Object Windows.Devices.Geolocation.Geolocator; "
                    + "$pos = Await ($geo.GetGeopositionAsync()) ([Windows.Devices.Geolocation.Geoposition]); "
                    + "$c = $pos.Coordinate.Point.Position; "
                    + "Write-Output ($c.Latitude.ToString([Globalization.CultureInfo]::InvariantCulture) + ',' + $c.Longitude.ToString([Globalization.CultureInfo]::InvariantCulture))";

            String encoded = java.util.Base64.getEncoder().encodeToString(ps.getBytes(StandardCharsets.UTF_16LE));
            Process proc = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
                    .redirectErrorStream(true)
                    .start();
            boolean finished = proc.waitFor(8, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                return null;
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.matches("^-?\\d+(\\.\\d+)?,-?\\d+(\\.\\d+)?$")) {
                        String[] parts = line.split(",");
                        double lat = Double.parseDouble(parts[0]);
                        double lng = Double.parseDouble(parts[1]);
                        if (Math.abs(lat) > 0.001 && Math.abs(lng) > 0.001) {
                            return new GeoPoint(lat, lng, resolveAreaLabel(lat, lng), true);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static double[] parseCoordsOrGoogleUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        var urlM = Pattern.compile("@(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").matcher(s);
        if (urlM.find()) {
            return new double[]{Double.parseDouble(urlM.group(1)), Double.parseDouble(urlM.group(2))};
        }
        var pairM = Pattern.compile("(-?\\d+(?:\\.\\d+)?)[,\\s]+(-?\\d+(?:\\.\\d+)?)").matcher(s);
        if (pairM.find()) {
            return new double[]{Double.parseDouble(pairM.group(1)), Double.parseDouble(pairM.group(2))};
        }
        return null;
    }

    public static String resolveAreaLabel(double lat, double lng) {
        if (lat >= 15.10 && lat <= 16.00 && lng >= 107.20 && lng <= 108.85) {
            if (Math.abs(lat - 15.4143) < 0.05 && Math.abs(lng - 108.4165) < 0.05) return "Phú Ninh, Quảng Nam";
            if (Math.abs(lat - 15.5736) < 0.06 && Math.abs(lng - 108.4740) < 0.06) return "Tam Kỳ, Quảng Nam";
            if (Math.abs(lat - 15.8801) < 0.05 && Math.abs(lng - 108.3380) < 0.05) return "Hội An, Quảng Nam";
            if (Math.abs(lat - 15.8900) < 0.06 && Math.abs(lng - 108.2500) < 0.06) return "Điện Bàn, Quảng Nam";
            if (Math.abs(lat - 15.8160) < 0.06 && Math.abs(lng - 108.2400) < 0.06) return "Duy Xuyên, Quảng Nam";
            if (Math.abs(lat - 15.4420) < 0.08 && Math.abs(lng - 108.6470) < 0.08) return "Núi Thành, Quảng Nam";
            return "Quảng Nam (" + String.format(Locale.US, "%.4f, %.4f", lat, lng) + ")";
        }
        if (Math.abs(lat - 16.029286) < 0.05 && Math.abs(lng - 108.221369) < 0.05) {
            if (lat > 16.0315) return "Xô Viết Nghệ Tĩnh, Hải Châu";
            if (lng < 108.2190) return "Lê Thanh Nghị, Hải Châu";
            if (lng > 108.2235) return "Núi Thành, Hải Châu";
            return "Đoàn Quý Phi, Khuê Trung";
        }
        if (lat >= 10.65 && lat <= 11.15 && lng >= 106.45 && lng <= 106.95) {
            return "TP. HCM (" + String.format(Locale.US, "%.4f, %.4f", lat, lng) + ")";
        }
        if (lat >= 20.90 && lat <= 21.15 && lng >= 105.70 && lng <= 105.95) {
            return "Hà Nội (" + String.format(Locale.US, "%.4f, %.4f", lat, lng) + ")";
        }
        return String.format(Locale.US, "%.4f, %.4f", lat, lng);
    }
}
