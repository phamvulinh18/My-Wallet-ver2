package com.mywallet.client.ui;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Iterator;
import java.util.Locale;
import java.util.Objects;

/**
 * Bộ UI Kit sao chép chuẩn màu, bo góc và icon vector từ Android APK (colors.xml / res/drawable).
 */
public final class Theme {

    // Apple iOS System Palette (Light Grouped HIG)
    public static final Color BG_ROOT = Color.decode("#F2F2F7");
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_SOFT = Color.decode("#F5F5F8");
    public static final Color PILL_CONTAINER = Color.decode("#E5E5EA");
    public static final Color BOTTOM_NAV_BG = Color.decode("#FCFCFE");
    public static final Color BOTTOM_NAV_BORDER = Color.decode("#E5E5EA");
    public static final Color PILL_ACTIVE_BG = Color.decode("#E6F1FF");
    public static final Color CHIP_ACTIVE = Color.decode("#007AFF");
    public static final Color BORDER = Color.decode("#E5E5EA");
    public static final Color PRIMARY = Color.decode("#007AFF");
    public static final Color PRIMARY_DEEP = Color.decode("#007AFF");
    public static final Color PRIMARY_TINT = Color.decode("#E6F1FF");
    public static final Color TEXT_MAIN = Color.decode("#1C1C1E");
    public static final Color TEXT_SUB = Color.decode("#636366");
    public static final Color TEXT_MUTED = Color.decode("#8E8E93");
    public static final Color ICON_MUTED = Color.decode("#8E8E93");

    public static final Color INCOME = Color.decode("#34C759");
    public static final Color INCOME_DARK = Color.decode("#1E8E3E");
    public static final Color INCOME_BG = Color.decode("#E4F8EB");
    public static final Color EXPENSE = Color.decode("#FF3B30");
    public static final Color EXPENSE_ARROW = Color.decode("#FF3B30");
    public static final Color EXPENSE_DARK = Color.decode("#D70015");
    public static final Color EXPENSE_BG = Color.decode("#FFEBEA");
    public static final Color EXPENSE_SOFT = Color.decode("#FFEBEA");
    public static final Color WARN = Color.decode("#FF9500");
    public static final Color WARN_BG = Color.decode("#FFF3E0");

    public static final Font FONT_GREETING = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_BIG_NAME = new Font("Segoe UI", Font.BOLD, 24);
    public static final Font FONT_MONEY_LG = new Font("Segoe UI", Font.BOLD, 26);
    public static final Font FONT_MONEY_MD = new Font("Segoe UI", Font.BOLD, 16);
    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font FONT_TINY = new Font("Segoe UI", Font.BOLD, 11);
    public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 11);

    private static final DecimalFormat MONEY_FMT;
    private static final DecimalFormat MONEY_DEC_FMT;
    static {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        sym.setGroupingSeparator(',');
        sym.setDecimalSeparator('.');
        MONEY_FMT = new DecimalFormat("#,##0", sym);
        MONEY_DEC_FMT = new DecimalFormat("#,##0.##", sym);
    }

    private Theme() {}

    public static String formatMoney(long amount) {
        return MONEY_FMT.format(amount) + "đ";
    }

    public static String formatDecimalPlain(double amount) {
        if (Math.abs(amount - Math.rint(amount)) < 1e-6) {
            return MONEY_FMT.format(Math.round(amount));
        }
        return MONEY_DEC_FMT.format(amount);
    }

    public static String formatSignedMoney(long amount) {
        if (amount > 0) return "+" + MONEY_FMT.format(amount) + "đ";
        if (amount < 0) return "-" + MONEY_FMT.format(Math.abs(amount)) + "đ";
        return "0đ";
    }

    /**
     * Cài đặt định dạng số tiền trực tiếp khi gõ (dấu phẩy hàng nghìn + hỗ trợ dấu chấm thập phân VD: 80,500.5)
     * sao chép đúng từ TextWatcher trong PostCaptureActivity.java.
     */
    public static void installDecimalMoneyFormatter(JTextField field) {
        final boolean[] formatting = {false};
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { reformat(); }
            @Override public void removeUpdate(DocumentEvent e) { reformat(); }
            @Override public void changedUpdate(DocumentEvent e) { reformat(); }

            private void reformat() {
                if (formatting[0]) return;
                SwingUtilities.invokeLater(() -> {
                    if (formatting[0]) return;
                    formatting[0] = true;
                    try {
                        String raw = field.getText();
                        if (raw == null || raw.isEmpty()) return;
                        String clean = raw.replace(",", "");
                        boolean hasDot = clean.indexOf('.') >= 0;
                        String[] parts = clean.split("\\.", -1);
                        String intDigits = parts[0].replaceAll("[^0-9]", "");
                        String fmtInt = "";
                        if (!intDigits.isEmpty()) {
                            fmtInt = MONEY_FMT.format(Long.parseLong(intDigits));
                        } else if (hasDot) {
                            fmtInt = "0";
                        }
                        String res;
                        if (parts.length > 1) {
                            String decDigits = parts[1].replaceAll("[^0-9]", "");
                            if (decDigits.length() > 2) decDigits = decDigits.substring(0, 2);
                            res = fmtInt + "." + decDigits;
                        } else if (hasDot) {
                            res = fmtInt + ".";
                        } else {
                            res = fmtInt;
                        }
                        if (!res.equals(raw)) {
                            field.setText(res);
                            field.setCaretPosition(res.length());
                        }
                    } catch (Exception ignored) {
                    } finally {
                        formatting[0] = false;
                    }
                });
            }
        });
    }

    /**
     * Ô Select chuẩn UI Pro bo tròn trắng, bỏ viền xám mặc định của Swing, có checkmark xanh khi chọn.
     */
    public static class ProComboBox<E> extends JComboBox<E> {
        private final boolean darkMode;

        public ProComboBox(E[] items) {
            this(items, false);
        }

        public ProComboBox(E[] items, boolean darkMode) {
            super(items);
            this.darkMode = darkMode;
            setOpaque(false);
            setFont(FONT_BODY);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(4, 12, 4, 8));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setPreferredSize(new Dimension(220, 40));
            setForeground(darkMode ? Color.WHITE : TEXT_MAIN);
            setBackground(darkMode ? Color.decode("#202024") : Color.WHITE);

            setUI(new BasicComboBoxUI() {
                @Override protected JButton createArrowButton() {
                    JButton btn = new JButton(vectorIcon(IconKind.CHEVRON_DOWN, darkMode ? Color.WHITE : TEXT_MUTED, 15));
                    btn.setOpaque(false);
                    btn.setContentAreaFilled(false);
                    btn.setBorderPainted(false);
                    btn.setFocusPainted(false);
                    btn.setBorder(new EmptyBorder(0, 4, 0, 8));
                    return btn;
                }

                @Override protected ComboPopup createPopup() {
                    BasicComboPopup pop = new BasicComboPopup(comboBox) {
                        @Override protected JScrollPane createScroller() {
                            JScrollPane sp = slimScroll(list);
                            sp.setBorder(new EmptyBorder(4, 4, 4, 4));
                            sp.setOpaque(false);
                            sp.getViewport().setOpaque(false);
                            return sp;
                        }
                    };
                    pop.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(darkMode ? Color.decode("#3F3F46") : Color.decode("#D4E5F7"), 1, true),
                            new EmptyBorder(4, 4, 4, 4)
                    ));
                    pop.setBackground(darkMode ? Color.decode("#202024") : Color.WHITE);
                    return pop;
                }

                @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {}
            });

            setRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                    JPanel row = new JPanel(new BorderLayout(8, 0));
                    row.setBorder(new EmptyBorder(8, 12, 8, 12));
                    boolean selectedInList = index >= 0 && Objects.equals(value, getSelectedItem());
                    if (index < 0) {
                        row.setOpaque(false);
                        row.setBorder(new EmptyBorder(0, 2, 0, 2));
                    } else {
                        row.setOpaque(true);
                        if (isSelected) {
                            row.setBackground(darkMode ? Color.decode("#2D3748") : Color.decode("#EFF6FF"));
                        } else if (selectedInList) {
                            row.setBackground(darkMode ? Color.decode("#1B3D28") : Color.decode("#F8FAFD"));
                        } else {
                            row.setBackground(darkMode ? Color.decode("#202024") : Color.WHITE);
                        }
                    }
                    JLabel lbl = new JLabel(value != null ? String.valueOf(value) : "");
                    lbl.setFont(selectedInList || index < 0 ? FONT_BOLD : FONT_BODY);
                    lbl.setForeground(darkMode ? Color.WHITE : (isSelected || selectedInList ? PRIMARY_DEEP : TEXT_MAIN));
                    row.add(lbl, BorderLayout.CENTER);
                    if (index >= 0 && selectedInList) {
                        row.add(new JLabel(vectorIcon(IconKind.CHECK, darkMode ? Color.decode("#22C55E") : PRIMARY_DEEP, 14)), BorderLayout.EAST);
                    }
                    return row;
                }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Shape rr = new RoundRectangle2D.Double(0.5, 0.5, w - 1.5, h - 1.5, 16, 16);
            g2.setColor(darkMode ? Color.decode("#27272A") : Color.decode("#F8FAFD"));
            g2.fill(rr);
            g2.setColor(hasFocus() ? PRIMARY_DEEP : (darkMode ? Color.decode("#3F3F46") : Color.decode("#D4E5F7")));
            g2.setStroke(new BasicStroke(hasFocus() ? 1.4f : 1f));
            g2.draw(rr);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static boolean isDaytimeVn() {
        int h = LocalTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).getHour();
        return h >= 5 && h < 18;
    }

    public static String vietnamGreeting() {
        int hour = LocalTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).getHour();
        if (hour >= 5 && hour < 11) return "Chào buổi sáng";
        if (hour >= 11 && hour < 13) return "Chào buổi trưa";
        if (hour >= 13 && hour < 18) return "Chào buổi chiều";
        if (hour >= 18 && hour < 22) return "Chào buổi tối";
        return "Chúc ngủ ngon";
    }

    // ==================== CUSTOM ROUNDED COMPONENTS ====================

    public static class RoundPanel extends JPanel {
        private int radius;
        private Color fill;
        private Color stroke;

        public RoundPanel(int radius, Color fill, Color stroke) {
            this(new BorderLayout(), radius, fill, stroke);
        }

        public RoundPanel(LayoutManager layout, int radius, Color fill, Color stroke) {
            super(layout);
            this.radius = radius;
            this.fill = fill;
            this.stroke = stroke;
            setOpaque(false);
        }

        public void setFill(Color fill) { this.fill = fill; repaint(); }
        public void setStroke(Color stroke) { this.stroke = stroke; repaint(); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            Shape rr = new RoundRectangle2D.Double(0.5, 0.5, w - 1.5, h - 1.5, radius, radius);
            if (fill != null) {
                g2.setColor(fill);
                g2.fill(rr);
            }
            if (stroke != null) {
                g2.setColor(stroke);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(rr);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class RoundButton extends JButton {
        private int radius;
        private Color fill;
        private Color stroke;

        public RoundButton(String text, int radius, Color fill, Color fg, Color stroke) {
            super(text);
            this.radius = radius;
            this.fill = fill;
            this.stroke = stroke;
            setForeground(fg);
            setFont(FONT_BOLD);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 14, 8, 14));
        }

        public void setStyle(Color fill, Color fg, Color stroke) {
            this.fill = fill;
            setForeground(fg);
            this.stroke = stroke;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            Color bg = fill;
            if (getModel().isPressed() && bg != null) bg = bg.darker();
            else if (getModel().isRollover() && bg != null) bg = new Color(
                    Math.max(0, bg.getRed() - 7),
                    Math.max(0, bg.getGreen() - 7),
                    Math.max(0, bg.getBlue() - 4),
                    bg.getAlpha());

            Shape rr = new RoundRectangle2D.Double(0.5, 0.5, w - 1.5, h - 1.5, radius, radius);
            if (bg != null) {
                g2.setColor(bg);
                g2.fill(rr);
            }
            if (stroke != null) {
                g2.setColor(stroke);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(rr);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Nút pill gradient ngang (#60A5FA -> #3B82F6) sao chép bg_auth_primary_btn.xml */
    public static class GradientPrimaryBtn extends JButton {
        private final int radius;
        public GradientPrimaryBtn(String text, int radius) {
            super(text);
            this.radius = radius;
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, 15));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            GradientPaint gp = new GradientPaint(0, 0, Color.decode("#60A5FA"), w, 0, Color.decode("#3B82F6"));
            g2.setPaint(gp);
            g2.fillRoundRect(0, 0, w - 1, h - 1, radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Nút FAB xanh gradient (#60A5FA -> #38BDF8) y hệt bg_fab_blue.xml */
    public static class GradientFab extends JButton {
        public GradientFab() {
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Thêm giao dịch mới");
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(new Color(59, 130, 246, 48));
            g2.fillOval(2, 4, w - 4, h - 4);
            GradientPaint gp = new GradientPaint(0, 0, Color.decode("#60A5FA"), w, h, Color.decode("#38BDF8"));
            g2.setPaint(gp);
            g2.fillOval(2, 1, w - 5, h - 5);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int cx = (w - 1) / 2;
            int cy = (h - 2) / 2;
            g2.drawLine(cx - 8, cy, cx + 8, cy);
            g2.drawLine(cx, cy - 8, cx, cy + 8);
            g2.dispose();
        }
    }

    public static class RoundTextField extends JTextField {
        private final int radius = 16;
        private final String placeholder;

        public RoundTextField(String text, String placeholder) {
            super(text != null ? text : "");
            this.placeholder = placeholder != null ? placeholder : "";
            setOpaque(false);
            setFont(FONT_BODY);
            setForeground(TEXT_MAIN);
            setBorder(new EmptyBorder(9, 14, 9, 14));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape rr = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.5, getHeight() - 1.5, radius, radius);
            g2.setColor(Color.WHITE);
            g2.fill(rr);
            g2.setColor(isFocusOwner() ? PRIMARY_DEEP : BORDER);
            g2.setStroke(new BasicStroke(isFocusOwner() ? 1.5f : 1f));
            g2.draw(rr);
            g2.dispose();
            super.paintComponent(g);
            if (getText().isEmpty() && !placeholder.isEmpty() && !isFocusOwner()) {
                Graphics2D g3 = (Graphics2D) g.create();
                g3.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g3.setColor(TEXT_MUTED);
                g3.setFont(getFont());
                FontMetrics fm = g3.getFontMetrics();
                g3.drawString(placeholder, 14, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g3.dispose();
            }
        }
    }

    public static class RoundPasswordField extends JPasswordField {
        private final int radius = 16;
        private final String placeholder;

        public RoundPasswordField(String placeholder) {
            this.placeholder = placeholder != null ? placeholder : "";
            setOpaque(false);
            setFont(FONT_BODY);
            setForeground(TEXT_MAIN);
            setBorder(new EmptyBorder(9, 14, 9, 14));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape rr = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.5, getHeight() - 1.5, radius, radius);
            g2.setColor(Color.WHITE);
            g2.fill(rr);
            g2.setColor(isFocusOwner() ? PRIMARY_DEEP : BORDER);
            g2.setStroke(new BasicStroke(isFocusOwner() ? 1.5f : 1f));
            g2.draw(rr);
            g2.dispose();
            super.paintComponent(g);
            if (getPassword().length == 0 && !placeholder.isEmpty() && !isFocusOwner()) {
                Graphics2D g3 = (Graphics2D) g.create();
                g3.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g3.setColor(TEXT_MUTED);
                g3.setFont(getFont());
                FontMetrics fm = g3.getFontMetrics();
                g3.drawString(placeholder, 14, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g3.dispose();
            }
        }
    }

    public static RoundPanel whiteCard(int radius, int padV, int padH) {
        RoundPanel p = new RoundPanel(new BorderLayout(), radius, SURFACE, BORDER);
        p.setBorder(new EmptyBorder(padV, padH, padV, padH));
        return p;
    }

    public static RoundButton primaryBtn(String text) {
        return new RoundButton(text, 18, CHIP_ACTIVE, Color.WHITE, null);
    }

    public static RoundButton solidBlueBtn(String text) {
        return new RoundButton(text, 18, PRIMARY_DEEP, Color.WHITE, null);
    }

    public static RoundButton softBtn(String text) {
        return new RoundButton(text, 18, SURFACE, TEXT_MAIN, BORDER);
    }

    public static RoundButton activeChipBtn(String text) {
        return new RoundButton(text, 18, CHIP_ACTIVE, Color.WHITE, null);
    }

    public static void styleIosSegment(RoundButton btn, boolean active) {
        if (btn == null) return;
        btn.setStyle(active ? SURFACE : PILL_CONTAINER,
                active ? TEXT_MAIN : TEXT_SUB,
                active ? Color.decode("#D1D1D6") : null);
    }

    public static JScrollPane slimScroll(Component view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(5, 0));
        sp.getVerticalScrollBar().setOpaque(false);
        sp.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() { this.thumbColor = Color.decode("#CBD5E1"); }
            @Override protected JButton createDecreaseButton(int o) { return zeroBtn(); }
            @Override protected JButton createIncreaseButton(int o) { return zeroBtn(); }
            @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {}
            @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                if (r.isEmpty()) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.decode("#C5D7EC"));
                g2.fillRoundRect(r.x + 1, r.y + 2, r.width - 2, r.height - 4, 5, 5);
                g2.dispose();
            }
            private JButton zeroBtn() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }
        });
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    // ==================== APK VECTOR ICONS ====================

    public enum IconKind {
        HOME, ANALYTICS, TRANSACTIONS, WALLETS, PROFILE,
        SUN, MOON, SEARCH, DOTS, EYE, ARROW_OUT, ARROW_IN,
        BANK, CASH, PLUS, TRANSFER, ADMIN, TAG, BELL, STAR, CHECK, CAMERA,
        FOOD, SHOPPING, SALARY, TRANSPORT, HOME_BILL, COFFEE, ENTERTAINMENT, HEALTH, EDUCATION, GIFT, BONUS, OTHER,
        INBOX, CHEVRON_L, CHEVRON_R, UNDO, MAIL, LOCK, GRID_4,
        FLASH_ON, FLASH_OFF, CAMERA_FLIP, MENU_LINES, GALLERY, CLOSE_X, EDIT_PEN, USERS, CHEVRON_DOWN, CALENDAR
    }

    public static IconKind iconFromKey(String k) {
        if (k == null) return IconKind.TAG;
        return switch (k.toLowerCase(Locale.ROOT)) {
            case "utensils", "restaurant", "food" -> IconKind.FOOD;
            case "coffee", "cafe" -> IconKind.COFFEE;
            case "bag-shopping", "shopping_bag", "shopping" -> IconKind.SHOPPING;
            case "car", "bus", "transport" -> IconKind.TRANSPORT;
            case "gamepad", "entertainment", "game" -> IconKind.ENTERTAINMENT;
            case "heart", "health" -> IconKind.HEALTH;
            case "book", "education", "study" -> IconKind.EDUCATION;
            case "receipt", "house", "home_bill" -> IconKind.HOME_BILL;
            case "salary", "wallet" -> IconKind.SALARY;
            case "gift" -> IconKind.GIFT;
            case "star", "bonus" -> IconKind.BONUS;
            case "more", "other" -> IconKind.OTHER;
            default -> IconKind.TAG;
        };
    }

    public static IconKind categoryIconKind(String catName, long amount, String type) {
        if ("TRANSFER".equalsIgnoreCase(type)) return IconKind.TRANSFER;
        String c = catName != null ? catName.toLowerCase(Locale.ROOT) : "";
        if (c.contains("cà phê") || c.contains("cafe") || c.contains("coffee")) return IconKind.COFFEE;
        if (c.contains("ăn") || c.contains("uống") || c.contains("food")) return IconKind.FOOD;
        if (c.contains("mua") || c.contains("sắm") || c.contains("áo") || c.contains("shop")) return IconKind.SHOPPING;
        if (c.contains("xe") || c.contains("xăng") || c.contains("di chuyển")) return IconKind.TRANSPORT;
        if (c.contains("giải trí") || c.contains("phim") || c.contains("game")) return IconKind.ENTERTAINMENT;
        if (c.contains("sức khỏe") || c.contains("thuốc") || c.contains("bệnh") || c.contains("khám")) return IconKind.HEALTH;
        if (c.contains("giáo dục") || c.contains("học") || c.contains("sách")) return IconKind.EDUCATION;
        if (c.contains("nhà") || c.contains("điện") || c.contains("nước") || c.contains("hóa đơn")) return IconKind.HOME_BILL;
        if (c.contains("quà")) return IconKind.GIFT;
        if (c.contains("thưởng")) return IconKind.BONUS;
        if (c.contains("lương") || c.contains("salary")) return IconKind.SALARY;
        if (c.contains("khác")) return IconKind.OTHER;
        if ("INCOME".equalsIgnoreCase(type) || amount > 0) return IconKind.SALARY;
        return IconKind.ARROW_OUT;
    }

    public static Icon vectorIcon(IconKind kind, Color color, int size) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(x, y);
                float s = size / 24f;
                g2.scale(s, s);
                g2.setColor(color);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                switch (kind) {
                    case HOME -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(3, 10.5); p.lineTo(12, 3); p.lineTo(21, 10.5);
                        p.lineTo(21, 20); p.lineTo(14.5, 20); p.lineTo(14.5, 14);
                        p.lineTo(9.5, 14); p.lineTo(9.5, 20); p.lineTo(3, 20); p.closePath();
                        g2.draw(p);
                    }
                    case ANALYTICS -> {
                        g2.drawOval(3, 3, 18, 18);
                        g2.drawLine(12, 12, 12, 3);
                        g2.drawLine(12, 12, 19, 16);
                    }
                    case TRANSACTIONS -> {
                        g2.drawRoundRect(5, 3, 14, 18, 3, 3);
                        g2.drawLine(9, 9, 15, 9);
                        g2.drawLine(9, 13, 15, 13);
                        g2.drawLine(9, 17, 13, 17);
                    }
                    case WALLETS, CASH -> {
                        g2.drawRoundRect(3, 6, 18, 13, 3, 3);
                        g2.drawLine(3, 10, 21, 10);
                        g2.fillOval(15, 13, 3, 3);
                    }
                    case BANK -> {
                        Path2D roof = new Path2D.Float();
                        roof.moveTo(3, 9); roof.lineTo(12, 4); roof.lineTo(21, 9); roof.closePath();
                        g2.draw(roof);
                        g2.drawLine(6, 10, 6, 18);
                        g2.drawLine(12, 10, 12, 18);
                        g2.drawLine(18, 10, 18, 18);
                        g2.drawLine(3, 19, 21, 19);
                    }
                    case PROFILE -> {
                        g2.drawOval(8, 4, 8, 8);
                        g2.draw(new Arc2D.Double(4, 14, 16, 10, 0, 180, Arc2D.OPEN));
                    }
                    case SUN -> {
                        g2.setColor(Color.decode("#F59E0B"));
                        g2.fillOval(7, 7, 10, 10);
                        for (int i = 0; i < 8; i++) {
                            double ang = i * Math.PI / 4;
                            g2.drawLine((int)(12 + 7 * Math.cos(ang)), (int)(12 + 7 * Math.sin(ang)),
                                    (int)(12 + 10 * Math.cos(ang)), (int)(12 + 10 * Math.sin(ang)));
                        }
                    }
                    case MOON -> {
                        g2.setColor(Color.decode("#F59E0B"));
                        Area a = new Area(new Ellipse2D.Double(5, 4, 15, 15));
                        a.subtract(new Area(new Ellipse2D.Double(10, 3, 13, 13)));
                        g2.fill(a);
                    }
                    case SEARCH -> {
                        g2.drawOval(4, 4, 12, 12);
                        g2.drawLine(15, 15, 20, 20);
                    }
                    case DOTS -> {
                        g2.fillOval(4, 10, 3, 3);
                        g2.fillOval(10, 10, 3, 3);
                        g2.fillOval(17, 10, 3, 3);
                    }
                    case EYE -> {
                        g2.draw(new Arc2D.Double(2, 6, 20, 12, 0, 180, Arc2D.OPEN));
                        g2.draw(new Arc2D.Double(2, 6, 20, 12, 180, 180, Arc2D.OPEN));
                        g2.fillOval(9, 9, 6, 6);
                    }
                    case ARROW_OUT -> {
                        g2.drawLine(6, 18, 18, 6);
                        g2.drawLine(10, 6, 18, 6);
                        g2.drawLine(18, 6, 18, 14);
                    }
                    case ARROW_IN -> {
                        g2.drawLine(18, 6, 6, 18);
                        g2.drawLine(6, 10, 6, 18);
                        g2.drawLine(6, 18, 14, 18);
                    }
                    case PLUS -> {
                        g2.drawLine(12, 5, 12, 19);
                        g2.drawLine(5, 12, 19, 12);
                    }
                    case TRANSFER -> {
                        g2.drawLine(4, 9, 20, 9);
                        g2.drawLine(16, 5, 20, 9);
                        g2.drawLine(20, 15, 4, 15);
                        g2.drawLine(8, 11, 4, 15);
                    }
                    case ADMIN -> {
                        Path2D sh = new Path2D.Float();
                        sh.moveTo(12, 3); sh.lineTo(20, 6); sh.lineTo(19, 14);
                        sh.lineTo(12, 21); sh.lineTo(5, 14); sh.lineTo(4, 6); sh.closePath();
                        g2.draw(sh);
                    }
                    case TAG -> {
                        g2.drawOval(6, 6, 12, 12);
                        g2.fillOval(10, 10, 4, 4);
                    }
                    case BELL -> {
                        g2.draw(new Arc2D.Double(6, 4, 12, 12, 0, 180, Arc2D.OPEN));
                        g2.drawLine(6, 10, 5, 16);
                        g2.drawLine(18, 10, 19, 16);
                        g2.drawLine(4, 16, 20, 16);
                        g2.drawLine(10, 19, 14, 19);
                    }
                    case STAR, BONUS -> {
                        Path2D star = new Path2D.Float();
                        for (int i = 0; i < 10; i++) {
                            double ang = -Math.PI / 2 + i * Math.PI / 5;
                            double r = (i % 2 == 0) ? 9.0 : 4.2;
                            double sx = 12 + r * Math.cos(ang);
                            double sy = 12 + r * Math.sin(ang);
                            if (i == 0) star.moveTo(sx, sy);
                            else star.lineTo(sx, sy);
                        }
                        star.closePath();
                        g2.draw(star);
                    }
                    case CHECK -> {
                        g2.drawLine(5, 12, 10, 17);
                        g2.drawLine(10, 17, 19, 7);
                    }
                    case CAMERA -> {
                        g2.drawRoundRect(3, 7, 18, 13, 3, 3);
                        g2.drawOval(9, 10, 6, 6);
                    }
                    case FOOD -> {
                        // Fork & knife matching ic_restaurant.xml
                        g2.drawLine(7, 3, 7, 20);
                        g2.drawLine(5, 3, 5, 9);
                        g2.drawLine(9, 3, 9, 9);
                        g2.drawLine(5, 9, 9, 9);
                        g2.drawLine(16, 3, 16, 20);
                        g2.draw(new Arc2D.Double(13, 3, 6, 9, 90, 180, Arc2D.OPEN));
                    }
                    case SHOPPING -> {
                        // Bag fill matching ic_shopping_bag.xml
                        g2.draw(new Arc2D.Double(8, 3, 8, 8, 0, 180, Arc2D.OPEN));
                        g2.fillRoundRect(5, 7, 14, 14, 3, 3);
                    }
                    case SALARY -> {
                        g2.drawOval(4, 4, 16, 16);
                        g2.drawLine(12, 7, 12, 17);
                        g2.drawLine(9, 10, 12, 7);
                        g2.drawLine(15, 10, 12, 7);
                    }
                    case TRANSPORT -> {
                        g2.drawRoundRect(4, 6, 16, 10, 3, 3);
                        g2.fillOval(6, 15, 3, 3);
                        g2.fillOval(15, 15, 3, 3);
                    }
                    case HOME_BILL -> {
                        g2.drawRoundRect(5, 4, 14, 16, 3, 3);
                        g2.drawLine(8, 9, 16, 9);
                        g2.drawLine(8, 13, 14, 13);
                    }
                    case COFFEE -> {
                        g2.drawRoundRect(4, 9, 12, 9, 4, 4);
                        g2.draw(new Arc2D.Double(14, 10, 5, 5, 270, 180, Arc2D.OPEN));
                        g2.drawLine(3, 20, 17, 20);
                        g2.drawLine(8, 4, 8, 6);
                        g2.drawLine(12, 3, 12, 6);
                    }
                    case ENTERTAINMENT -> {
                        g2.drawRoundRect(3, 7, 18, 11, 5, 5);
                        g2.drawLine(7, 10, 7, 15);
                        g2.drawLine(5, 12, 9, 12);
                        g2.fillOval(14, 10, 2, 2);
                        g2.fillOval(17, 13, 2, 2);
                    }
                    case HEALTH -> {
                        g2.drawRoundRect(4, 4, 16, 16, 5, 5);
                        g2.drawLine(12, 8, 12, 16);
                        g2.drawLine(8, 12, 16, 12);
                    }
                    case EDUCATION -> {
                        Path2D bk = new Path2D.Float();
                        bk.moveTo(12, 6); bk.lineTo(4, 4); bk.lineTo(4, 17); bk.lineTo(12, 19);
                        bk.lineTo(20, 17); bk.lineTo(20, 4); bk.closePath();
                        g2.draw(bk);
                        g2.drawLine(12, 6, 12, 19);
                    }
                    case GIFT -> {
                        g2.drawRoundRect(4, 9, 16, 11, 2, 2);
                        g2.drawLine(3, 9, 21, 9);
                        g2.drawLine(12, 9, 12, 20);
                        g2.draw(new Arc2D.Double(7, 4, 5, 5, 0, 270, Arc2D.OPEN));
                        g2.draw(new Arc2D.Double(12, 4, 5, 5, 270, 270, Arc2D.OPEN));
                    }
                    case OTHER -> {
                        g2.drawRoundRect(4, 4, 6, 6, 2, 2);
                        g2.drawRoundRect(14, 4, 6, 6, 2, 2);
                        g2.drawRoundRect(4, 14, 6, 6, 2, 2);
                        g2.drawOval(14, 14, 6, 6);
                    }
                    case INBOX -> {
                        g2.drawRoundRect(3, 6, 18, 13, 3, 3);
                        g2.drawLine(3, 13, 8, 13);
                        g2.drawLine(16, 13, 21, 13);
                        g2.draw(new Arc2D.Double(8, 10, 8, 6, 180, 180, Arc2D.OPEN));
                    }
                    case CHEVRON_L -> {
                        g2.drawLine(15, 6, 9, 12);
                        g2.drawLine(9, 12, 15, 18);
                    }
                    case CHEVRON_R -> {
                        g2.drawLine(9, 6, 15, 12);
                        g2.drawLine(15, 12, 9, 18);
                    }
                    case UNDO -> {
                        g2.draw(new Arc2D.Double(6, 7, 12, 11, 270, 220, Arc2D.OPEN));
                        g2.drawLine(6, 7, 10, 4);
                        g2.drawLine(6, 7, 10, 10);
                    }
                    case MAIL -> {
                        g2.drawRoundRect(3, 5, 18, 14, 3, 3);
                        g2.drawLine(4, 7, 12, 13);
                        g2.drawLine(20, 7, 12, 13);
                    }
                    case LOCK -> {
                        g2.drawRoundRect(5, 11, 14, 9, 3, 3);
                        g2.draw(new Arc2D.Double(8, 5, 8, 9, 0, 180, Arc2D.OPEN));
                    }
                    case GRID_4 -> {
                        g2.drawRoundRect(3, 3, 7, 7, 2, 2);
                        g2.drawRoundRect(14, 3, 7, 7, 2, 2);
                        g2.drawRoundRect(3, 14, 7, 7, 2, 2);
                        g2.drawRoundRect(14, 14, 7, 7, 2, 2);
                    }
                    case FLASH_ON -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(13, 2); p.lineTo(5, 13); p.lineTo(11, 13);
                        p.lineTo(10, 22); p.lineTo(19, 10); p.lineTo(13, 10); p.closePath();
                        g2.draw(p);
                    }
                    case FLASH_OFF -> {
                        Path2D p = new Path2D.Float();
                        p.moveTo(13, 2); p.lineTo(8, 9); p.moveTo(13, 10);
                        p.lineTo(19, 10); p.lineTo(15, 15);
                        p.moveTo(6, 13); p.lineTo(11, 13); p.lineTo(10, 22);
                        g2.draw(p);
                        g2.drawLine(3, 3, 21, 21);
                    }
                    case CAMERA_FLIP -> {
                        g2.draw(new Arc2D.Double(4, 4, 16, 16, 25, 140, Arc2D.OPEN));
                        g2.draw(new Arc2D.Double(4, 4, 16, 16, 205, 140, Arc2D.OPEN));
                        g2.drawLine(17, 5, 20, 7); g2.drawLine(20, 7, 17, 10);
                        g2.drawLine(7, 19, 4, 17); g2.drawLine(4, 17, 7, 14);
                    }
                    case MENU_LINES -> {
                        g2.drawLine(4, 7, 20, 7);
                        g2.drawLine(4, 12, 20, 12);
                        g2.drawLine(4, 17, 20, 17);
                    }
                    case GALLERY -> {
                        g2.drawRoundRect(3, 4, 18, 16, 3, 3);
                        g2.fillOval(7, 8, 3, 3);
                        Path2D p = new Path2D.Float();
                        p.moveTo(4, 17); p.lineTo(10, 12); p.lineTo(14, 15);
                        p.lineTo(17, 12); p.lineTo(20, 17);
                        g2.draw(p);
                    }
                    case CLOSE_X -> {
                        g2.drawLine(6, 6, 18, 18);
                        g2.drawLine(18, 6, 6, 18);
                    }
                    case EDIT_PEN -> {
                        g2.drawLine(15, 4, 20, 9);
                        Path2D p = new Path2D.Float();
                        p.moveTo(4, 20); p.lineTo(5, 15); p.lineTo(16, 4);
                        p.lineTo(20, 8); p.lineTo(9, 19); p.closePath();
                        g2.draw(p);
                    }
                    case USERS -> {
                        g2.drawOval(6, 5, 6, 6);
                        g2.draw(new Arc2D.Double(3, 14, 12, 7, 0, 180, Arc2D.OPEN));
                        g2.draw(new Arc2D.Double(13, 6, 5, 5, -90, 180, Arc2D.OPEN));
                        g2.draw(new Arc2D.Double(15, 14, 6, 6, 0, 90, Arc2D.OPEN));
                    }
                    case CHEVRON_DOWN -> {
                        g2.drawLine(6, 9, 12, 15);
                        g2.drawLine(12, 15, 18, 9);
                    }
                    case CALENDAR -> {
                        g2.drawRoundRect(3, 5, 18, 16, 3, 3);
                        g2.drawLine(3, 10, 21, 10);
                        g2.drawLine(8, 3, 8, 6);
                        g2.drawLine(16, 3, 16, 6);
                    }
                }
                g2.dispose();
            }
        };
    }

    public static ImageIcon appLogo3d(int size) {
        try {
            var url = Theme.class.getResource("/ic_app_logo_3d.png");
            if (url != null) {
                BufferedImage raw = ImageIO.read(url);
                if (raw != null) {
                    BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = scaled.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.drawImage(raw, 0, 0, size, size, null);
                    g2.dispose();
                    return new ImageIcon(scaled);
                }
            }
        } catch (Exception ignored) {}
        return new ImageIcon(((ImageIcon) circleBadgeIcon(IconKind.WALLETS, PRIMARY, Color.WHITE, size)).getImage());
    }

    public static Icon circleBadgeIcon(IconKind kind, Color bg, Color fg, int size) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg);
                g2.fillOval(x, y, size, size);
                Icon inner = vectorIcon(kind, fg, (int)(size * 0.54));
                int off = (size - inner.getIconWidth()) / 2;
                inner.paintIcon(c, g2, x + off, y + off);
                g2.dispose();
            }
        };
    }

    // ==================== AVATAR RENDERING & ENCODING ====================

    public static ImageIcon circularAvatar(String avatarDataUrl, String fallbackName, int size) {
        BufferedImage img = decodeDataUrl(avatarDataUrl);
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        if (img != null) {
            int w = img.getWidth();
            int h = img.getHeight();
            int sq = Math.min(w, h);
            int x = (w - sq) / 2;
            int y = (h - sq) / 2;
            g2.setClip(new Ellipse2D.Double(0, 0, size, size));
            g2.drawImage(img, 0, 0, size, size, x, y, x + sq, y + sq, null);
            g2.setClip(null);
        } else {
            g2.setColor(SURFACE_SOFT);
            g2.fillOval(0, 0, size, size);
            String initial = (fallbackName != null && !fallbackName.isBlank())
                    ? fallbackName.trim().substring(0, 1).toUpperCase(Locale.ROOT)
                    : "U";
            g2.setColor(CHIP_ACTIVE);
            g2.setFont(new Font("Segoe UI", Font.BOLD, Math.max(12, size / 2)));
            FontMetrics fm = g2.getFontMetrics();
            int tx = (size - fm.stringWidth(initial)) / 2;
            int ty = ((size - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(initial, tx, ty);
        }
        g2.setColor(Color.decode("#D4E5F7"));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawOval(1, 1, size - 2, size - 2);
        g2.dispose();
        return new ImageIcon(out);
    }

    public static BufferedImage decodeDataUrl(String dataUrl) {
        try {
            if (dataUrl == null || !dataUrl.startsWith("data:image")) return null;
            int comma = dataUrl.indexOf(',');
            if (comma < 0) return null;
            String b64 = dataUrl.substring(comma + 1).trim();
            byte[] bytes = Base64.getDecoder().decode(b64);
            return ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            return null;
        }
    }

    public static String encodeFileToAvatarDataUrl(File file) throws Exception {
        BufferedImage src = ImageIO.read(file);
        if (src == null) throw new IllegalArgumentException("Không đọc được file ảnh");
        int target = 200;
        BufferedImage rgb = new BufferedImage(target, target, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = rgb.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, target, target);
        int sq = Math.min(src.getWidth(), src.getHeight());
        int x = (src.getWidth() - sq) / 2;
        int y = (src.getHeight() - sq) / 2;
        g2.drawImage(src, 0, 0, target, target, x, y, x + sq, y + sq, null);
        g2.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (writers.hasNext()) {
            ImageWriter writer = writers.next();
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(0.82f);
            writer.setOutput(new MemoryCacheImageOutputStream(baos));
            writer.write(null, new IIOImage(rgb, null, null), param);
            writer.dispose();
        } else {
            ImageIO.write(rgb, "jpg", baos);
        }
        return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(baos.toByteArray());
    }

    public static Color safeColor(String hex, Color fallback) {
        try { return Color.decode(hex); } catch (Exception e) { return fallback; }
    }

    public static String str(Object o) { return o == null ? "" : String.valueOf(o); }

    public static double dbl(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        if (o == null) return 0.0;
        String s = String.valueOf(o).trim().replace("đ", "").replace(" ", "");
        if (s.isEmpty()) return 0.0;
        // Hỗ trợ cả "50,000.5" và trường hợp gõ đơn lẻ kiểu Việt "50,5"
        if (!s.contains(".") && s.indexOf(',') >= 0) {
            int last = s.lastIndexOf(',');
            String after = s.substring(last + 1);
            if (after.length() <= 2 && s.indexOf(',') == last) {
                s = s.replace(',', '.');
            } else {
                s = s.replace(",", "");
            }
        } else {
            s = s.replace(",", "");
        }
        try { return Double.parseDouble(s); } catch (Exception e) { return 0.0; }
    }

    public static long num(Object o) {
        if (o instanceof Number n) return Math.round(n.doubleValue());
        double d = dbl(o);
        return Math.round(d);
    }
}
