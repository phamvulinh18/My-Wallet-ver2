package com.mywallet.client.ui;

import com.mywallet.client.net.DesktopLocationHelper;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Bản đồ tương tác hiển thị địa điểm chi tiêu ("Chi tiêu ở đâu"), đọc trực tiếp tile offline
 * từ tài nguyên khue_trung_map.zip và nền bản đồ vector nội bộ (không dùng HTTP/API ngoài).
 */
public class SpendingMapPanel extends JPanel {

    public static final double DEFAULT_LAT = 16.029286;
    public static final double DEFAULT_LNG = 108.221369;
    public static final String DEFAULT_AREA = "Đoàn Quý Phi, Khuê Trung";

    public static class MapPin {
        public final String id;
        public final String label;
        public final String areaName;
        public final double lat;
        public final double lng;
        public final long totalAmount;
        public final int txCount;
        public final Theme.IconKind icon;
        public final Color color;
        public final String latestDate;

        public MapPin(String id, String label, String areaName, double lat, double lng,
                      long totalAmount, int txCount, Theme.IconKind icon, Color color, String latestDate) {
            this.id = id;
            this.label = label;
            this.areaName = areaName;
            this.lat = lat;
            this.lng = lng;
            this.totalAmount = totalAmount;
            this.txCount = txCount;
            this.icon = icon;
            this.color = color;
            this.latestDate = latestDate;
        }
    }

    // Shared in-memory tile store loaded from khue_trung_map.zip
    private static final Map<String, byte[]> ZIP_TILES = new ConcurrentHashMap<>();
    private static final Map<String, BufferedImage> DECODED_TILES = new ConcurrentHashMap<>();
    private static volatile boolean zipLoaded = false;

    private final List<MapPin> pins = new ArrayList<>();
    private int selectedIndex = 0;
    private double centerLat = DEFAULT_LAT;
    private double centerLng = DEFAULT_LNG;
    private int zoom = 15; // Within GoogleStreets/12..17
    private int cornerRadius = 20;
    private boolean interactive = false;
    private boolean showPriceBadges = false;
    private final List<Rectangle> pinHitBoxes = new ArrayList<>();

    private Point dragAnchor;
    private BiConsumer<Integer, MapPin> onPinSelected;
    private BiConsumer<Double, Double> onCoordPicked;
    private Runnable onMapClicked;

    public SpendingMapPanel(boolean interactive, int cornerRadius) {
        this.interactive = interactive;
        this.cornerRadius = cornerRadius;
        setOpaque(false);
        ensureZipLoaded();

        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                dragAnchor = e.getPoint();
            }

            @Override public void mouseDragged(MouseEvent e) {
                if (!interactive || dragAnchor == null) return;
                int dx = e.getX() - dragAnchor.x;
                int dy = e.getY() - dragAnchor.y;
                dragAnchor = e.getPoint();
                double worldPx = 256.0 * Math.pow(2, zoom);
                double curX = lngToWorldX(centerLng, worldPx) - dx;
                double curY = latToWorldY(centerLat, worldPx) - dy;
                centerLng = worldXToLng(curX, worldPx);
                centerLat = worldYToLat(curY, worldPx);
                repaint();
            }

            @Override public void mouseClicked(MouseEvent e) {
                if (!interactive) {
                    if (onMapClicked != null) onMapClicked.run();
                    return;
                }
                for (int i = pinHitBoxes.size() - 1; i >= 0; i--) {
                    if (pinHitBoxes.get(i).contains(e.getPoint())) {
                        selectedIndex = i;
                        MapPin p = pins.get(i);
                        focusOn(p.lat, p.lng, zoom, i);
                        if (onPinSelected != null) onPinSelected.accept(i, p);
                        return;
                    }
                }
                if (onCoordPicked != null) {
                    double worldPx = 256.0 * Math.pow(2, zoom);
                    double left = lngToWorldX(centerLng, worldPx) - getWidth() / 2.0;
                    double top = latToWorldY(centerLat, worldPx) - getHeight() / 2.0;
                    double pLng = worldXToLng(left + e.getX(), worldPx);
                    double pLat = worldYToLat(top + e.getY(), worldPx);
                    onCoordPicked.accept(pLat, pLng);
                }
            }

            @Override public void mouseWheelMoved(MouseWheelEvent e) {
                if (!interactive) return;
                int nextZ = Math.max(5, Math.min(18, zoom - e.getWheelRotation()));
                if (nextZ != zoom) {
                    zoom = nextZ;
                    repaint();
                }
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
        addMouseWheelListener(ma);
        setCursor(Cursor.getPredefinedCursor(interactive ? Cursor.HAND_CURSOR : Cursor.HAND_CURSOR));
    }

    public void setShowPriceBadges(boolean show) { this.showPriceBadges = show; repaint(); }
    public void setOnPinSelected(BiConsumer<Integer, MapPin> cb) { this.onPinSelected = cb; }
    public void setOnCoordPicked(BiConsumer<Double, Double> cb) { this.onCoordPicked = cb; }
    public void setOnMapClicked(Runnable cb) { this.onMapClicked = cb; }

    public void zoomIn() { if (zoom < 18) { zoom++; repaint(); } }
    public void zoomOut() { if (zoom > 5) { zoom--; repaint(); } }

    public void setPins(List<MapPin> list, int focusIdx) {
        this.pins.clear();
        if (list != null) this.pins.addAll(list);
        this.selectedIndex = Math.max(0, Math.min(focusIdx, Math.max(0, pins.size() - 1)));
        recenter();
    }

    public void focusOn(double lat, double lng, int targetZoom, int index) {
        this.centerLat = lat;
        this.centerLng = lng;
        this.zoom = Math.max(5, Math.min(18, targetZoom));
        if (index >= 0 && index < pins.size()) this.selectedIndex = index;
        repaint();
    }

    public void recenter() {
        if (!pins.isEmpty() && selectedIndex >= 0 && selectedIndex < pins.size()) {
            MapPin p = pins.get(selectedIndex);
            this.centerLat = p.lat;
            this.centerLng = p.lng;
            this.zoom = interactive ? 16 : 15;
        } else {
            DesktopLocationHelper.GeoPoint u = DesktopLocationHelper.getCurrentLocation();
            this.centerLat = u.lat;
            this.centerLng = u.lng;
            this.zoom = 15;
        }
        repaint();
    }

    private static synchronized void ensureZipLoaded() {
        if (zipLoaded) return;
        zipLoaded = true;
        try (InputStream is = SpendingMapPanel.class.getResourceAsStream("/khue_trung_map.zip")) {
            if (is == null) return;
            try (ZipInputStream zis = new ZipInputStream(is)) {
                ZipEntry e;
                byte[] buf = new byte[8192];
                while ((e = zis.getNextEntry()) != null) {
                    if (!e.isDirectory() && e.getName().endsWith(".png")) {
                        var baos = new java.io.ByteArrayOutputStream();
                        int n;
                        while ((n = zis.read(buf)) > 0) baos.write(buf, 0, n);
                        ZIP_TILES.put(e.getName(), baos.toByteArray());
                    }
                    zis.closeEntry();
                }
            }
        } catch (Exception ignored) {}
    }

    private BufferedImage tileImage(int z, int x, int y) {
        String key = "GoogleStreets/" + z + "/" + x + "/" + y + ".png";
        BufferedImage cached = DECODED_TILES.get(key);
        if (cached != null) return cached;
        byte[] raw = ZIP_TILES.get(key);
        if (raw != null) {
            try {
                BufferedImage img = ImageIO.read(new java.io.ByteArrayInputStream(raw));
                if (img != null) {
                    DECODED_TILES.put(key, img);
                    return img;
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        Shape clip = cornerRadius > 0
                ? new RoundRectangle2D.Float(0, 0, w, h, cornerRadius, cornerRadius)
                : new Rectangle(0, 0, w, h);
        g2.setClip(clip);

        // Soft Apple-Maps pastel cream fallback canvas
        g2.setColor(Color.decode("#EEF3E8"));
        g2.fillRect(0, 0, w, h);

        double worldPx = 256.0 * Math.pow(2, zoom);
        double cx = lngToWorldX(centerLng, worldPx);
        double cy = latToWorldY(centerLat, worldPx);
        double left = cx - w / 2.0;
        double top = cy - h / 2.0;

        int maxTile = 1 << zoom;
        int minTx = Math.max(0, (int) Math.floor(left / 256.0));
        int maxTx = Math.min(maxTile - 1, (int) Math.floor((left + w) / 256.0));
        int minTy = Math.max(0, (int) Math.floor(top / 256.0));
        int maxTy = Math.min(maxTile - 1, (int) Math.floor((top + h) / 256.0));

        boolean anyTile = false;
        for (int tx = minTx; tx <= maxTx; tx++) {
            for (int ty = minTy; ty <= maxTy; ty++) {
                BufferedImage tile = tileImage(zoom, tx, ty);
                int sx = (int) Math.round(tx * 256.0 - left);
                int sy = (int) Math.round(ty * 256.0 - top);
                if (tile != null) {
                    g2.drawImage(tile, sx, sy, 256, 256, null);
                    anyTile = true;
                } else {
                    g2.setColor(Color.decode("#E6EEF8"));
                    g2.drawRect(sx, sy, 256, 256);
                }
            }
        }
        if (!anyTile) {
            g2.setColor(new Color(215, 228, 244));
            g2.setStroke(new BasicStroke(6f));
            g2.drawLine(0, h / 3, w, h / 2);
            g2.drawLine(w / 3, 0, w / 2, h);
        }

        // User location blue pulse dot (real Windows Geolocator position)
        DesktopLocationHelper.GeoPoint userLoc = DesktopLocationHelper.getCurrentLocation();
        int ux = (int) Math.round(lngToWorldX(userLoc.lng, worldPx) - left);
        int uy = (int) Math.round(latToWorldY(userLoc.lat, worldPx) - top);
        g2.setColor(new Color(59, 130, 246, 55));
        g2.fillOval(ux - 14, uy - 14, 28, 28);
        g2.setColor(Color.WHITE);
        g2.fillOval(ux - 7, uy - 7, 14, 14);
        g2.setColor(Color.decode("#2563EB"));
        g2.fillOval(ux - 5, uy - 5, 10, 10);

        // Draw spending pins + hit boxes
        pinHitBoxes.clear();
        for (int i = 0; i < pins.size(); i++) {
            MapPin p = pins.get(i);
            int px = (int) Math.round(lngToWorldX(p.lng, worldPx) - left);
            int py = (int) Math.round(latToWorldY(p.lat, worldPx) - top);
            boolean sel = (i == selectedIndex);
            int r = sel ? 18 : 15;

            // Soft drop shadow
            g2.setColor(new Color(15, 23, 42, 48));
            g2.fillOval(px - r, py - 2 * r + 2, r * 2, r * 2);

            // White outer frame + colored center dot
            g2.setColor(Color.WHITE);
            g2.fillOval(px - r, py - 2 * r, r * 2, r * 2);
            g2.setColor(p.color);
            g2.fillOval(px - r + 3, py - 2 * r + 3, (r - 3) * 2, (r - 3) * 2);

            Icon ic = Theme.vectorIcon(p.icon, Color.WHITE, sel ? 16 : 14);
            ic.paintIcon(this, g2, px - ic.getIconWidth() / 2, py - r - ic.getIconHeight() / 2);

            if (showPriceBadges) {
                String price = Theme.formatMoney(p.totalAmount);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                FontMetrics fm = g2.getFontMetrics();
                int bw = fm.stringWidth(price) + 12;
                int bx = px - bw / 2;
                int by = py + 3;
                g2.setColor(sel ? Theme.TEXT_MAIN : Color.WHITE);
                g2.fillRoundRect(bx, by, bw, 18, 10, 10);
                g2.setColor(sel ? Theme.PRIMARY_DEEP : Theme.BORDER);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(bx, by, bw, 18, 10, 10);
                g2.setColor(sel ? Color.WHITE : Theme.TEXT_MAIN);
                g2.drawString(price, bx + 6, by + 13);
            }
            pinHitBoxes.add(new Rectangle(px - r - 4, py - 2 * r - 4, r * 2 + 8, r * 2 + 24));
        }

        if (cornerRadius > 0) {
            g2.setClip(null);
            g2.setColor(Theme.BORDER);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0, 0, w - 1, h - 1, cornerRadius, cornerRadius);
        }
        g2.dispose();
    }

    private static double lngToWorldX(double lng, double worldPx) {
        return (lng + 180.0) / 360.0 * worldPx;
    }

    private static double latToWorldY(double lat, double worldPx) {
        double sinLat = Math.sin(Math.toRadians(Math.max(-85.0, Math.min(85.0, lat))));
        return (0.5 - Math.log((1 + sinLat) / (1 - sinLat)) / (4 * Math.PI)) * worldPx;
    }

    private static double worldXToLng(double x, double worldPx) {
        return x / worldPx * 360.0 - 180.0;
    }

    private static double worldYToLat(double y, double worldPx) {
        double n = Math.PI - 2.0 * Math.PI * y / worldPx;
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }

    /**
     * Hộp thoại chọn chính xác vị trí trên Google Map (chạm bản đồ hoặc dán tọa độ Google Maps).
     */
    public static boolean showLocationPickerSheet(Component anchor) {
        DesktopLocationHelper.GeoPoint cur = DesktopLocationHelper.getCurrentLocation();
        final double[] picked = {cur.lat, cur.lng};

        SpendingMapPanel map = new SpendingMapPanel(true, 18);
        map.setPreferredSize(new Dimension(340, 210));
        map.setMaximumSize(new Dimension(Integer.MAX_VALUE, 210));

        Theme.RoundTextField txtCoords = new Theme.RoundTextField(
                String.format(Locale.US, "%.6f, %.6f", cur.lat, cur.lng),
                "Dán link Google Maps (@lat,lng) hoặc nhập tọa độ");
        Theme.RoundTextField txtPlace = new Theme.RoundTextField(cur.areaName, "Tên khu vực (VD: Tam Kỳ, Quảng Nam)");

        final int[] mapZoom = {14};
        Runnable[] syncMap = new Runnable[1];
        syncMap[0] = () -> {
            map.setPins(List.of(new MapPin("self", "Vị trí của tôi", txtPlace.getText().trim(),
                    picked[0], picked[1], 0, 1, Theme.IconKind.HOME, Color.decode("#2563EB"), "")), 0);
            map.focusOn(picked[0], picked[1], mapZoom[0], 0);
        };
        map.setOnCoordPicked((lat, lng) -> {
            picked[0] = lat;
            picked[1] = lng;
            txtCoords.setText(String.format(Locale.US, "%.6f, %.6f", lat, lng));
            txtPlace.setText(DesktopLocationHelper.resolveAreaLabel(lat, lng));
            syncMap[0].run();
        });
        syncMap[0].run();

        // Quick-jump chips for Quảng Nam & VN (2 rows x 3 cols — zero clipping)
        JPanel quickPlaces = new JPanel(new GridLayout(2, 3, 6, 5));
        quickPlaces.setOpaque(false);
        quickPlaces.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        Object[][] spots = {
                {"Quảng Nam", 15.5736, 108.4740, 11},
                {"Tam Kỳ", 15.5736, 108.4740, 14},
                {"Hội An", 15.8801, 108.3380, 14},
                {"Điện Bàn", 15.8900, 108.2500, 14},
                {"Đà Nẵng", 16.0544, 108.2022, 13},
                {"Toàn VN", 15.9000, 107.8000, 6}
        };
        for (Object[] sp : spots) {
            Theme.RoundButton qb = Theme.softBtn((String) sp[0]);
            qb.setFont(Theme.FONT_TINY);
            qb.setBorder(new javax.swing.border.EmptyBorder(5, 4, 5, 4));
            qb.addActionListener(e -> {
                picked[0] = (Double) sp[1];
                picked[1] = (Double) sp[2];
                mapZoom[0] = (Integer) sp[3];
                txtCoords.setText(String.format(Locale.US, "%.6f, %.6f", picked[0], picked[1]));
                txtPlace.setText(DesktopLocationHelper.resolveAreaLabel(picked[0], picked[1]));
                syncMap[0].run();
            });
            quickPlaces.add(qb);
        }

        JPanel toolsRow = new JPanel(new GridLayout(1, 3, 6, 0));
        toolsRow.setOpaque(false);
        toolsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        Theme.RoundButton btnZIn = Theme.softBtn("+ Phóng to");
        btnZIn.setFont(Theme.FONT_TINY);
        btnZIn.setBorder(new javax.swing.border.EmptyBorder(4, 4, 4, 4));
        btnZIn.addActionListener(e -> { mapZoom[0] = Math.min(18, mapZoom[0] + 1); map.zoomIn(); });
        Theme.RoundButton btnZOut = Theme.softBtn("− Thu nhỏ");
        btnZOut.setFont(Theme.FONT_TINY);
        btnZOut.setBorder(new javax.swing.border.EmptyBorder(4, 4, 4, 4));
        btnZOut.addActionListener(e -> { mapZoom[0] = Math.max(5, mapZoom[0] - 1); map.zoomOut(); });
        Theme.RoundButton btnApplyCoords = Theme.softBtn("Đi tới link");
        btnApplyCoords.setFont(Theme.FONT_TINY);
        btnApplyCoords.setBorder(new javax.swing.border.EmptyBorder(4, 4, 4, 4));
        btnApplyCoords.addActionListener(e -> {
            double[] parsed = DesktopLocationHelper.parseCoordsOrGoogleUrl(txtCoords.getText());
            if (parsed != null) {
                picked[0] = parsed[0];
                picked[1] = parsed[1];
                mapZoom[0] = 15;
                txtCoords.setText(String.format(Locale.US, "%.6f, %.6f", picked[0], picked[1]));
                txtPlace.setText(DesktopLocationHelper.resolveAreaLabel(picked[0], picked[1]));
                syncMap[0].run();
            }
        });
        toolsRow.add(btnZIn);
        toolsRow.add(btnZOut);
        toolsRow.add(btnApplyCoords);

        JPanel gpsRow = new JPanel(new GridLayout(1, 1, 6, 0));
        gpsRow.setOpaque(false);
        gpsRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        gpsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));

        Theme.RoundButton btnAutoWifi = new Theme.RoundButton(
                "Tự động định vị Wi-Fi / Phần cứng",
                10, new Color(0xECFDF5), Color.decode("#047857"), new Color(0xA7F3D0));
        btnAutoWifi.setFont(Theme.FONT_SMALL);
        btnAutoWifi.setBorder(new javax.swing.border.EmptyBorder(5, 8, 5, 8));
        btnAutoWifi.addActionListener(e -> {
            btnAutoWifi.setEnabled(false);
            btnAutoWifi.setText("Đang quét Wi-Fi...");
            DesktopLocationHelper.forceAutoRefreshAsync(() -> SwingUtilities.invokeLater(() -> {
                DesktopLocationHelper.GeoPoint g = DesktopLocationHelper.getCurrentLocation();
                picked[0] = g.lat;
                picked[1] = g.lng;
                mapZoom[0] = 16;
                txtCoords.setText(String.format(Locale.US, "%.6f, %.6f", g.lat, g.lng));
                txtPlace.setText(g.areaName);
                syncMap[0].run();
                btnAutoWifi.setEnabled(true);
                btnAutoWifi.setText("Tự động định vị Wi-Fi / Phần cứng");
            }));
        });
        gpsRow.add(btnAutoWifi);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        map.setAlignmentX(Component.LEFT_ALIGNMENT);
        quickPlaces.setAlignmentX(Component.LEFT_ALIGNMENT);
        toolsRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtCoords.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtPlace.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(map);
        p.add(Box.createVerticalStrut(6));
        p.add(gpsRow);
        p.add(Box.createVerticalStrut(5));
        p.add(quickPlaces);
        p.add(Box.createVerticalStrut(5));
        p.add(toolsRow);
        p.add(Box.createVerticalStrut(8));
        p.add(RootSheetDialog.fieldLabel("Dán link Google Maps (@lat,lng) hoặc chạm bản đồ"));
        p.add(Box.createVerticalStrut(3));
        txtCoords.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        p.add(txtCoords);
        p.add(Box.createVerticalStrut(8));
        p.add(RootSheetDialog.fieldLabel("Tên hiển thị địa điểm"));
        p.add(Box.createVerticalStrut(3));
        txtPlace.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        p.add(txtPlace);

        if (!RootSheetDialog.showFormSheet(anchor, "Chọn vị trí chính xác",
                "Chọn Quảng Nam / cuộn zoom / chạm bản đồ để ghim đúng nơi bạn ở",
                p, "Lưu vị trí", Theme.PRIMARY_DEEP)) {
            return false;
        }
        double[] parsed = DesktopLocationHelper.parseCoordsOrGoogleUrl(txtCoords.getText());
        if (parsed != null) {
            picked[0] = parsed[0];
            picked[1] = parsed[1];
        }
        DesktopLocationHelper.saveManualLocation(picked[0], picked[1], txtPlace.getText());
        return true;
    }
}
