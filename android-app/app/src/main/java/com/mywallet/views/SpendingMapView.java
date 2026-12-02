package com.mywallet.views;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.AttributeSet;
import android.util.LruCache;
import android.view.MotionEvent;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.mywallet.R;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.MapTileProviderArray;
import org.osmdroid.tileprovider.modules.IArchiveFile;
import org.osmdroid.tileprovider.modules.MapTileDownloader;
import org.osmdroid.tileprovider.modules.MapTileFileArchiveProvider;
import org.osmdroid.tileprovider.modules.MapTileFilesystemProvider;
import org.osmdroid.tileprovider.modules.MapTileModuleProviderBase;
import org.osmdroid.tileprovider.modules.NetworkAvailabliltyCheck;
import org.osmdroid.tileprovider.modules.TileWriter;
import org.osmdroid.tileprovider.modules.ZipFileArchive;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bản đồ thực tế tích hợp osmdroid SDK hiển thị vị trí chi tiêu (online + offline tiles Đà Nẵng).
 */
public class SpendingMapView extends FrameLayout {

    public static class MapPin {
        public final String id;
        public final String label;
        public final String areaName;
        public final double lat;
        public final double lng;
        public final long totalAmount;
        public final int txCount;
        public final int iconRes;
        public final int color;
        public final String photoUri;
        public final boolean hasPhotoSample;

        public MapPin(String id, String label, String areaName, double lat, double lng,
                      long totalAmount, int txCount, int iconRes, int color,
                      String photoUri, boolean hasPhotoSample) {
            this.id = id;
            this.label = label;
            this.areaName = areaName;
            this.lat = lat;
            this.lng = lng;
            this.totalAmount = totalAmount;
            this.txCount = txCount;
            this.iconRes = iconRes;
            this.color = color;
            this.photoUri = photoUri;
            this.hasPhotoSample = hasPhotoSample;
        }
    }

    public interface OnPinSelectedListener {
        void onPinSelected(int index, MapPin pin);
    }

    public interface OnMapTapListener {
        void onMapTap();
    }

    private static final String ASSET_ARCHIVE = "khue_trung_map.zip";
    private static final int ARCHIVE_VERSION = 3;

    private final LruCache<String, Bitmap> uriPhotoCache = new LruCache<>(16);
    private Bitmap sampleThumbBitmap;

    private MapView osmMapView;
    private final List<MapPin> pins = new ArrayList<>();
    private final List<Marker> activeMarkers = new ArrayList<>();
    private Marker userLocationMarker;

    private double userLat = 16.029286;
    private double userLng = 108.221369;
    private boolean interactive = false;
    private boolean showPriceBadges = false;
    private int selectedIndex = 0;

    private OnPinSelectedListener pinSelectedListener;
    private OnMapTapListener mapTapListener;

    private final Paint pinShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinFramePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotBluePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float downX, downY;

    public SpendingMapView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public SpendingMapView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SpendingMapView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        initPaints();

        File osmdroidBase = new File(context.getCacheDir(), "osmdroid");
        File osmdroidCache = new File(osmdroidBase, "tiles");
        if (!osmdroidCache.exists()) osmdroidCache.mkdirs();

        IConfigurationProvider cfg = Configuration.getInstance();
        cfg.setUserAgentValue(context.getPackageName());
        cfg.setOsmdroidBasePath(osmdroidBase);
        cfg.setOsmdroidTileCache(osmdroidCache);

        File archiveFile = ensureOfflineArchive(context, osmdroidBase);

        XYTileSource googleStreets = new XYTileSource(
                "GoogleStreets",
                12,
                19,
                256,
                ".png",
                new String[]{
                        "https://mt0.google.com/vt/lyrs=m&hl=vi",
                        "https://mt1.google.com/vt/lyrs=m&hl=vi",
                        "https://mt2.google.com/vt/lyrs=m&hl=vi",
                        "https://mt3.google.com/vt/lyrs=m&hl=vi"
                }
        ) {
            @Override
            public String getTileURLString(long pMapTileIndex) {
                return getBaseUrl()
                        + "&x=" + MapTileIndex.getX(pMapTileIndex)
                        + "&y=" + MapTileIndex.getY(pMapTileIndex)
                        + "&z=" + MapTileIndex.getZoom(pMapTileIndex);
            }
        };

        List<MapTileModuleProviderBase> providers = new ArrayList<>();
        SimpleRegisterReceiver reg = new SimpleRegisterReceiver(context);

        providers.add(new MapTileFilesystemProvider(reg, googleStreets));

        if (archiveFile != null && archiveFile.exists()) {
            try {
                IArchiveFile zipArchive = ZipFileArchive.getZipFileArchive(archiveFile);
                if (zipArchive != null) {
                    providers.add(new MapTileFileArchiveProvider(reg, googleStreets, new IArchiveFile[]{zipArchive}));
                }
            } catch (Exception ignored) {
            }
        }

        TileWriter tileWriter = new TileWriter();
        providers.add(new MapTileDownloader(googleStreets, tileWriter, new NetworkAvailabliltyCheck(context)));

        MapTileProviderArray providerArray = new MapTileProviderArray(
                googleStreets,
                reg,
                providers.toArray(new MapTileModuleProviderBase[0])
        );

        osmMapView = new MapView(context, providerArray);
        osmMapView.setTileSource(googleStreets);
        osmMapView.setTilesScaledToDpi(true);
        osmMapView.setUseDataConnection(true);
        osmMapView.getOverlayManager().getTilesOverlay().setLoadingBackgroundColor(Color.parseColor("#E8EEF5"));
        osmMapView.getOverlayManager().getTilesOverlay().setLoadingLineColor(Color.parseColor("#DAE4F0"));
        osmMapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.NEVER);
        osmMapView.setMultiTouchControls(interactive);
        osmMapView.setMinZoomLevel(12.0);
        osmMapView.setMaxZoomLevel(18.5);
        osmMapView.getController().setZoom(15.6);
        osmMapView.getController().setCenter(new GeoPoint(userLat, userLng));

        addView(osmMapView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        refreshUserMarker();
    }

    private File ensureOfflineArchive(Context context, File baseDir) {
        File outFile = new File(baseDir, ASSET_ARCHIVE);
        SharedPreferences prefs = context.getSharedPreferences("osm_offline_prefs", Context.MODE_PRIVATE);
        int installedVer = prefs.getInt("archive_ver", 0);
        if (outFile.exists() && outFile.length() > 100000 && installedVer == ARCHIVE_VERSION) {
            return outFile;
        }
        try (InputStream in = context.getAssets().open(ASSET_ARCHIVE);
             FileOutputStream out = new FileOutputStream(outFile)) {
            byte[] buf = new byte[16384];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            prefs.edit().putInt("archive_ver", ARCHIVE_VERSION).apply();
            return outFile;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void initPaints() {
        float d = getResources().getDisplayMetrics().density;
        pinShadowPaint.setColor(0x380F172A);
        pinFramePaint.setColor(Color.WHITE);
        pillBgPaint.setColor(Color.parseColor("#0F172A"));
        pillBorderPaint.setStyle(Paint.Style.STROKE);
        pillBorderPaint.setStrokeWidth(1.2f * d);
        pillBorderPaint.setColor(Color.WHITE);

        pillTextPaint.setColor(Color.WHITE);
        pillTextPaint.setTextSize(10.5f * d);
        pillTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        pillTextPaint.setTextAlign(Paint.Align.CENTER);

        dotBluePaint.setColor(Color.parseColor("#3B82F6"));
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        if (osmMapView != null) {
            osmMapView.setMultiTouchControls(interactive);
            osmMapView.setClickable(interactive);
        }
    }

    public void setShowPriceBadges(boolean showPriceBadges) {
        this.showPriceBadges = showPriceBadges;
        rebuildPinMarkers();
    }

    public void setUserLocation(double lat, double lng) {
        this.userLat = lat;
        this.userLng = lng;
        refreshUserMarker();
    }

    public void setPins(List<MapPin> newPins, int selectedIndex, boolean fitBounds) {
        this.pins.clear();
        if (newPins != null) {
            this.pins.addAll(newPins);
        }
        this.selectedIndex = Math.max(0, Math.min(selectedIndex, Math.max(0, this.pins.size() - 1)));
        rebuildPinMarkers();

        if (fitBounds) {
            recenterCamera();
        }
    }

    public void focusOnLocation(double lat, double lng, double targetZoom, int selectIdx) {
        this.selectedIndex = selectIdx;
        rebuildPinMarkers();
        if (osmMapView != null) {
            double z = Math.max(13.0, Math.min(18.0, targetZoom));
            osmMapView.getController().setZoom(z);
            osmMapView.getController().setCenter(new GeoPoint(lat, lng));
            if (getWidth() > 0) {
                osmMapView.getController().animateTo(new GeoPoint(lat, lng), z, 360L);
            }
        }
    }

    public void recenterCamera() {
        if (osmMapView == null) return;
        if (pins.isEmpty()) {
            osmMapView.getController().setZoom(15.8);
            osmMapView.getController().setCenter(new GeoPoint(userLat, userLng));
            return;
        }
        if (pins.size() == 1) {
            MapPin p = pins.get(0);
            double z = interactive ? 16.2 : 15.6;
            osmMapView.getController().setZoom(z);
            osmMapView.getController().setCenter(new GeoPoint(p.lat, p.lng));
            return;
        }

        double minLat = userLat, maxLat = userLat;
        double minLng = userLng, maxLng = userLng;
        for (MapPin p : pins) {
            minLat = Math.min(minLat, p.lat);
            maxLat = Math.max(maxLat, p.lat);
            minLng = Math.min(minLng, p.lng);
            maxLng = Math.max(maxLng, p.lng);
        }
        double centerLat = (minLat + maxLat) / 2.0;
        double centerLng = (minLng + maxLng) / 2.0;
        double spanLng = Math.max(0.004, (maxLng - minLng) * 1.9);
        double spanLat = Math.max(0.004, (maxLat - minLat) * 1.9);
        double maxSpan = Math.max(spanLng, spanLat);
        // Analytical Web Mercator zoom targeting crisp neighborhood view [14.8 .. 16.2]
        double approxZoom = Math.log(360.0 / maxSpan) / Math.log(2.0) - 0.15;
        double targetZoom = Math.max(15.5, Math.min(interactive ? 16.0 : 15.7, approxZoom));

        GeoPoint targetCenter = new GeoPoint(centerLat, centerLng);
        osmMapView.getController().setZoom(targetZoom);
        osmMapView.getController().setCenter(targetCenter);
        if (getWidth() > 0 && getHeight() > 0) {
            osmMapView.getController().animateTo(targetCenter, targetZoom, 340L);
        }
    }

    public void setOnPinSelectedListener(OnPinSelectedListener listener) {
        this.pinSelectedListener = listener;
    }

    public void setOnMapTapListener(OnMapTapListener listener) {
        this.mapTapListener = listener;
    }

    public void onResume() {
        if (osmMapView != null) {
            osmMapView.onResume();
        }
    }

    public void onPause() {
        if (osmMapView != null) {
            osmMapView.onPause();
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        // Khi ở chế độ Map Preview trên Tab 2, chặn map drag để user chỉ cần tap mở FullMap hoặc vuốt cuộn mượt mà
        if (!interactive) {
            return true;
        }
        return super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!interactive) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    return true;
                case MotionEvent.ACTION_UP:
                    float dx = Math.abs(event.getX() - downX);
                    float dy = Math.abs(event.getY() - downY);
                    if (dx < 24 && dy < 24 && mapTapListener != null) {
                        mapTapListener.onMapTap();
                    }
                    return true;
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    private void refreshUserMarker() {
        if (osmMapView == null) return;
        if (userLocationMarker != null) {
            osmMapView.getOverlays().remove(userLocationMarker);
        }
        userLocationMarker = new Marker(osmMapView);
        userLocationMarker.setPosition(new GeoPoint(userLat, userLng));
        userLocationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        userLocationMarker.setInfoWindow(null);
        userLocationMarker.setIcon(new BitmapDrawable(getResources(), createUserDotBitmap()));
        osmMapView.getOverlays().add(0, userLocationMarker);
        osmMapView.invalidate();
    }

    private void rebuildPinMarkers() {
        if (osmMapView == null) return;
        for (Marker m : activeMarkers) {
            osmMapView.getOverlays().remove(m);
        }
        activeMarkers.clear();

        // Draw unselected pins first, then selected pin on top
        for (int i = 0; i < pins.size(); i++) {
            if (i == selectedIndex) continue;
            addMarkerForPin(i, pins.get(i), false);
        }
        if (selectedIndex >= 0 && selectedIndex < pins.size()) {
            addMarkerForPin(selectedIndex, pins.get(selectedIndex), true);
        }
        osmMapView.invalidate();
    }

    private void addMarkerForPin(final int idx, final MapPin pin, boolean selected) {
        Marker marker = new Marker(osmMapView);
        marker.setPosition(new GeoPoint(pin.lat, pin.lng));
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setInfoWindow(null);
        marker.setIcon(new BitmapDrawable(getResources(), createPinMarkerBitmap(pin, selected)));
        marker.setOnMarkerClickListener((m, mapView) -> {
            if (!interactive) {
                if (mapTapListener != null) mapTapListener.onMapTap();
                return true;
            }
            selectedIndex = idx;
            rebuildPinMarkers();
            osmMapView.getController().animateTo(new GeoPoint(pin.lat, pin.lng), Math.max(osmMapView.getZoomLevelDouble(), 15.8), 320L);
            if (pinSelectedListener != null) {
                pinSelectedListener.onPinSelected(idx, pin);
            }
            return true;
        });
        activeMarkers.add(marker);
        osmMapView.getOverlays().add(marker);
    }

    private Bitmap createUserDotBitmap() {
        float d = getResources().getDisplayMetrics().density;
        int size = (int) (36 * d);
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float cx = size / 2f;

        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setColor(0x383B82F6);
        c.drawCircle(cx, cx, 14 * d, halo);

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setColor(Color.WHITE);
        c.drawCircle(cx, cx, 7.5f * d, rim);

        c.drawCircle(cx, cx, 5.2f * d, dotBluePaint);
        return bmp;
    }

    private Bitmap createPinMarkerBitmap(MapPin pin, boolean selected) {
        float d = getResources().getDisplayMetrics().density;
        float boxSize = (selected ? 46f : 38f) * d;
        float badgeH = showPriceBadges ? 22f * d : 0f;
        float padX = 14f * d;

        String badgeText = showPriceBadges ? formatCompactAmount(pin.totalAmount) : "";
        float pillW = showPriceBadges ? (pillTextPaint.measureText(badgeText) + 14f * d) : 0f;

        int bmpW = (int) Math.ceil(Math.max(boxSize + padX * 2f, pillW + padX));
        int bmpH = (int) Math.ceil(boxSize + badgeH + 16f * d);
        Bitmap bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        float cx = bmpW / 2f;
        float frameTop = 4f * d;
        float half = boxSize / 2f;
        RectF frameRect = new RectF(cx - half, frameTop, cx + half, frameTop + boxSize);

        // Shadow
        RectF shadowRect = new RectF(frameRect.left + 1 * d, frameRect.top + 3 * d, frameRect.right + 1 * d, frameRect.bottom + 4 * d);
        c.drawRoundRect(shadowRect, 12 * d, 12 * d, pinShadowPaint);

        // White rounded frame
        c.drawRoundRect(frameRect, 12 * d, 12 * d, pinFramePaint);

        // Inner photo or icon
        float inset = 2.5f * d;
        RectF inner = new RectF(frameRect.left + inset, frameRect.top + inset, frameRect.right - inset, frameRect.bottom - inset);
        Bitmap photo = loadPinPhoto(pin);
        if (photo != null) {
            Path clip = new Path();
            clip.addRoundRect(inner, 9.5f * d, 9.5f * d, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            drawCenterCroppedBitmap(c, photo, inner);
            c.restore();
        } else {
            pinFillPaint.setColor(pin.color);
            c.drawRoundRect(inner, 9.5f * d, 9.5f * d, pinFillPaint);
            Drawable icon = ContextCompat.getDrawable(getContext(), pin.iconRes);
            if (icon != null) {
                Drawable wrapped = DrawableCompat.wrap(icon.mutate());
                DrawableCompat.setTint(wrapped, Color.WHITE);
                int iconPad = (int) (8f * d);
                wrapped.setBounds((int) inner.left + iconPad, (int) inner.top + iconPad,
                        (int) inner.right - iconPad, (int) inner.bottom - iconPad);
                wrapped.draw(c);
            }
        }

        if (showPriceBadges) {
            float ph = 18.5f * d;
            float pTop = frameRect.bottom + 2f * d;
            RectF pRect = new RectF(cx - pillW / 2f, pTop, cx + pillW / 2f, pTop + ph);
            pillBgPaint.setColor(selected ? Color.parseColor("#3B82F6") : Color.parseColor("#0F172A"));
            c.drawRoundRect(pRect, ph / 2f, ph / 2f, pillBgPaint);
            c.drawRoundRect(pRect, ph / 2f, ph / 2f, pillBorderPaint);
            c.drawText(badgeText, cx, pTop + ph / 2f + 3.5f * d, pillTextPaint);

            float dotY = pTop + ph + 4.5f * d;
            c.drawCircle(cx, dotY, 4.5f * d, pinFramePaint);
            c.drawCircle(cx, dotY, 3f * d, dotBluePaint);
        } else {
            float dotY = frameRect.bottom + 4.5f * d;
            c.drawCircle(cx, dotY, 4f * d, pinFramePaint);
            c.drawCircle(cx, dotY, 2.5f * d, dotBluePaint);
        }

        return bmp;
    }

    private void drawCenterCroppedBitmap(Canvas canvas, Bitmap bmp, RectF dst) {
        Matrix m = new Matrix();
        float bw = bmp.getWidth();
        float bh = bmp.getHeight();
        float dw = dst.width();
        float dh = dst.height();
        float scale = Math.max(dw / bw, dh / bh);
        float dx = dst.left + (dw - bw * scale) / 2f;
        float dy = dst.top + (dh - bh * scale) / 2f;
        m.setScale(scale, scale);
        m.postTranslate(dx, dy);
        canvas.drawBitmap(bmp, m, null);
    }

    private Bitmap loadPinPhoto(MapPin pin) {
        if (pin.photoUri != null && !pin.photoUri.isEmpty()) {
            Bitmap cached = uriPhotoCache.get(pin.photoUri);
            if (cached != null) return cached;
            try (InputStream is = getContext().getContentResolver().openInputStream(Uri.parse(pin.photoUri))) {
                if (is != null) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 4;
                    Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
                    if (bmp != null) {
                        uriPhotoCache.put(pin.photoUri, bmp);
                        return bmp;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private String formatCompactAmount(long amt) {
        if (amt >= 1_000_000) {
            double tr = amt / 1_000_000.0;
            if (Math.abs(tr - Math.round(tr)) < 0.05) {
                return Math.round(tr) + "tr";
            }
            return String.format(Locale.US, "%.1ftr", tr);
        }
        if (amt >= 1_000) {
            return Math.round(amt / 1_000.0) + "K";
        }
        return amt + "đ";
    }
}
