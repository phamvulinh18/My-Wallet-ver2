package com.mywallet.client.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Floating Pill Bottom Navigation Bar sao chép chuẩn từ bg_bottom_nav_bar.xml & activity_home.xml.
 */
public class BottomNavPill extends JPanel {

    private final Theme.RoundPanel pill;
    private final Map<String, NavItem> items = new LinkedHashMap<>();
    private final Consumer<String> onSelect;
    private final NavItem adminItem;

    public BottomNavPill(Consumer<String> onSelect) {
        this.onSelect = onSelect;
        setOpaque(false);
        setBorder(new EmptyBorder(4, 18, 14, 18));
        setLayout(new BorderLayout());

        pill = new Theme.RoundPanel(
                new GridLayout(1, 0, 2, 0), 32, Theme.BOTTOM_NAV_BG, Theme.BOTTOM_NAV_BORDER);
        pill.setBorder(new EmptyBorder(6, 10, 6, 10));

        pill.add(addItem("HOME", Theme.IconKind.HOME, "Trang chủ"));
        pill.add(addItem("ANALYTICS", Theme.IconKind.ANALYTICS, "Thống kê"));
        pill.add(addItem("WALLETS", Theme.IconKind.TRANSACTIONS, "Tài khoản & Ví"));
        pill.add(addItem("TXS", Theme.IconKind.WALLETS, "Ngân sách"));
        pill.add(addItem("PROFILE", Theme.IconKind.PROFILE, "Cá nhân"));

        adminItem = addItem("ADMIN", Theme.IconKind.ADMIN, "Quản trị");

        add(pill, BorderLayout.CENTER);
        setActive("HOME");
    }

    public void setAdminVisible(boolean visible) {
        if (visible && adminItem.getParent() == null) {
            pill.add(adminItem);
        } else if (!visible && adminItem.getParent() == pill) {
            pill.remove(adminItem);
        }
        pill.revalidate();
        pill.repaint();
    }

    public void setActive(String key) {
        for (Map.Entry<String, NavItem> e : items.entrySet()) {
            e.getValue().setActive(e.getKey().equals(key));
        }
    }

    private NavItem addItem(String key, Theme.IconKind kind, String tooltip) {
        NavItem btn = new NavItem(kind, tooltip, () -> {
            setActive(key);
            onSelect.accept(key);
        });
        items.put(key, btn);
        return btn;
    }

    private static class NavItem extends JButton {
        private final Theme.IconKind kind;
        private boolean active;

        NavItem(Theme.IconKind kind, String tooltip, Runnable onClick) {
            this.kind = kind;
            setToolTipText(tooltip);
            setPreferredSize(new Dimension(54, 42));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e -> onClick.run());
        }

        void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (active) {
                int pw = Math.min(54, getWidth() - 4);
                int ph = 38;
                g2.setColor(Theme.PILL_ACTIVE_BG);
                g2.fillRoundRect((getWidth() - pw) / 2, (getHeight() - ph) / 2, pw, ph, 24, 24);
            }
            Color fg = active ? Theme.PRIMARY : Theme.ICON_MUTED;
            Icon ic = Theme.vectorIcon(kind, fg, 22);
            ic.paintIcon(this, g2, (getWidth() - 22) / 2, (getHeight() - 22) / 2);
            g2.dispose();
        }
    }
}
