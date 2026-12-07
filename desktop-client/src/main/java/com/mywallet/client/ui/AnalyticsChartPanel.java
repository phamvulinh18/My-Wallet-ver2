package com.mywallet.client.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.util.*;
import java.util.List;

/**
 * Biểu đồ Donut sao chép kích thước 132x132 đặt bên trái thẻ Thống kê giống activity_analytics.xml.
 */
public class AnalyticsChartPanel extends JPanel {

    private final List<Slice> slices = new ArrayList<>();
    private String centerTitle = "Tổng chi";
    private long totalAmount = 0L;

    public static final Color[] PALETTE = {
            Color.decode("#F43F5E"), Color.decode("#10B981"), Color.decode("#3B82F6"),
            Color.decode("#F59E0B"), Color.decode("#8B5CF6"), Color.decode("#06B6D4"),
            Color.decode("#EC4899"), Color.decode("#64748B")
    };

    public static class Slice {
        public final String label;
        public final long value;
        public final Color color;
        public Slice(String label, long value, Color color) {
            this.label = label;
            this.value = value;
            this.color = color;
        }
    }

    public AnalyticsChartPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(140, 140));
        setMinimumSize(new Dimension(136, 136));
        setMaximumSize(new Dimension(148, 148));
    }

    public List<Slice> setData(String centerTitle, Map<String, Long> totalsByCategory) {
        return setData(centerTitle, totalsByCategory, Map.of());
    }

    public List<Slice> setData(String centerTitle, Map<String, Long> totalsByCategory, Map<String, Color> colorByCategory) {
        this.centerTitle = centerTitle;
        slices.clear();
        totalAmount = 0L;
        List<Map.Entry<String, Long>> sorted = new ArrayList<>(totalsByCategory.entrySet());
        sorted.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        int idx = 0;
        for (Map.Entry<String, Long> e : sorted) {
            if (e.getValue() <= 0) continue;
            Color col = (colorByCategory != null && colorByCategory.get(e.getKey()) != null)
                    ? colorByCategory.get(e.getKey())
                    : PALETTE[idx % PALETTE.length];
            slices.add(new Slice(e.getKey(), e.getValue(), col));
            totalAmount += e.getValue();
            idx++;
        }
        repaint();
        return new ArrayList<>(slices);
    }

    public long getTotalAmount() { return totalAmount; }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int diameter = Math.max(90, Math.min(w, h) - 8);
        int cx = w / 2;
        int cy = h / 2;
        int x = cx - diameter / 2;
        int y = cy - diameter / 2;

        if (slices.isEmpty() || totalAmount <= 0) {
            g2.setColor(Theme.SURFACE_SOFT);
            g2.fillOval(x, y, diameter, diameter);
            g2.setColor(Theme.SURFACE);
            int hole = (int)(diameter * 0.62);
            g2.fillOval(cx - hole / 2, cy - hole / 2, hole, hole);
            g2.setColor(Theme.TEXT_MUTED);
            g2.setFont(Theme.FONT_TINY);
            FontMetrics fm = g2.getFontMetrics();
            String empty = "0đ";
            g2.drawString(empty, cx - fm.stringWidth(empty) / 2, cy + 4);
            g2.dispose();
            return;
        }

        double startAngle = 90.0;
        for (Slice s : slices) {
            double sweep = -(s.value * 360.0 / totalAmount);
            g2.setColor(s.color);
            g2.fill(new Arc2D.Double(x, y, diameter, diameter, startAngle, sweep, Arc2D.PIE));
            startAngle += sweep;
        }

        int hole = (int) (diameter * 0.64);
        g2.setColor(Theme.SURFACE);
        g2.fillOval(cx - hole / 2, cy - hole / 2, hole, hole);

        g2.setColor(Theme.TEXT_MUTED);
        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
        FontMetrics fm1 = g2.getFontMetrics();
        g2.drawString(centerTitle, cx - fm1.stringWidth(centerTitle) / 2, cy - 6);

        g2.setColor(Theme.TEXT_MAIN);
        g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
        String totStr = Theme.formatMoney(totalAmount);
        FontMetrics fm2 = g2.getFontMetrics();
        g2.drawString(totStr, cx - fm2.stringWidth(totStr) / 2, cy + 11);
        g2.dispose();
    }
}
