package com.mywallet.utils;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;

import androidx.core.content.ContextCompat;

/**
 * Đọc vị trí GPS thực tế của thiết bị khi người dùng ghi nhận chi tiêu.
 */
public class LocationHelper {

    // Tọa độ trung tâm Khuê Trung / Hải Châu, Đà Nẵng (fallback nếu thiết bị chưa cấp quyền GPS)
    public static final double DEFAULT_LAT = 16.029286;
    public static final double DEFAULT_LNG = 108.221369;
    public static final String DEFAULT_AREA_NAME = "Đoàn Quý Phi, Khuê Trung";

    public static class GeoPoint {
        public final double lat;
        public final double lng;
        public final String areaName;

        public GeoPoint(double lat, double lng, String areaName) {
            this.lat = lat;
            this.lng = lng;
            this.areaName = areaName;
        }
    }

    @SuppressLint("MissingPermission")
    public static GeoPoint getCurrentBestLocation(Context context) {
        boolean hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (hasFine || hasCoarse) {
            try {
                LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
                if (lm != null) {
                    Location best = null;
                    for (String provider : lm.getProviders(true)) {
                        Location l = lm.getLastKnownLocation(provider);
                        if (l != null && (best == null || l.getTime() > best.getTime())) {
                            best = l;
                        }
                    }
                    if (best != null) {
                        return new GeoPoint(best.getLatitude(), best.getLongitude(), resolveAreaLabel(best.getLatitude(), best.getLongitude()));
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return new GeoPoint(DEFAULT_LAT, DEFAULT_LNG, DEFAULT_AREA_NAME);
    }

    public static String resolveAreaLabel(double lat, double lng) {
        // Khu vực quanh Đường Tiên Sơn 15 / Đoàn Quý Phi / Lê Thanh Nghị / Xô Viết Nghệ Tĩnh (Đà Nẵng)
        if (Math.abs(lat - 16.029286) < 0.03 && Math.abs(lng - 108.221369) < 0.03) {
            if (lat > 16.0315) return "Xô Viết Nghệ Tĩnh, Hải Châu";
            if (lng < 108.2190) return "Lê Thanh Nghị, Hải Châu";
            if (lng > 108.2235) return "Núi Thành, Hải Châu";
            return "Đoàn Quý Phi, Khuê Trung";
        }
        return String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng);
    }
}
