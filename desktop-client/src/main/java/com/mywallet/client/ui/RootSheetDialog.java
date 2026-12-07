package com.mywallet.client.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Hộp thoại dạng Bottom Sheet Root Pastel Blue sao chép từ RootDialogHelper.java trong APK
 * (nền trắng bo tròn, thanh kéo xám, nút Hủy & Xác nhận dạng pill), thay cho JOptionPane mặc định.
 */
public final class RootSheetDialog {

    private RootSheetDialog() {}

    public static boolean showFormSheet(Component anchor,
                                        String title,
                                        String subtitle,
                                        JPanel formBody,
                                        String confirmLabel,
                                        Color confirmBg) {
        Window owner = SwingUtilities.getWindowAncestor(anchor);
        JDialog dlg = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setUndecorated(true);
        dlg.setBackground(new Color(0, 0, 0, 0));

        Theme.RoundPanel card = new Theme.RoundPanel(new BorderLayout(0, 12), 26, Color.WHITE, Theme.BORDER);
        card.setBorder(new EmptyBorder(12, 18, 18, 18));

        // Handle pill + Title + Subtitle
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        Theme.RoundPanel handle = new Theme.RoundPanel(6, Color.decode("#CBD5E1"), null);
        handle.setPreferredSize(new Dimension(42, 4));
        handle.setMaximumSize(new Dimension(42, 4));
        handle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 17));
        lblTitle.setForeground(Theme.TEXT_MAIN);
        lblTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        top.add(handle);
        top.add(Box.createVerticalStrut(12));
        top.add(lblTitle);

        if (subtitle != null && !subtitle.isBlank()) {
            JLabel lblSub = new JLabel(subtitle);
            lblSub.setFont(Theme.FONT_SMALL);
            lblSub.setForeground(Theme.TEXT_MUTED);
            lblSub.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(Box.createVerticalStrut(2));
            top.add(lblSub);
        }

        // Enforce uniform left alignment & breathing spacing on all formBody children (UI Pro Max)
        formBody.setOpaque(false);
        for (Component ch : formBody.getComponents()) {
            if (ch instanceof JComponent jc) {
                jc.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }
        card.add(top, BorderLayout.NORTH);
        card.add(formBody, BorderLayout.CENTER);

        // Action row
        AtomicBoolean confirmed = new AtomicBoolean(false);
        JPanel btnRow = new JPanel(new GridLayout(1, 2, 10, 0));
        btnRow.setOpaque(false);

        Theme.RoundButton btnCancel = Theme.softBtn("Hủy");
        btnCancel.addActionListener(e -> dlg.dispose());

        Theme.RoundButton btnOk = new Theme.RoundButton(confirmLabel, 18,
                confirmBg != null ? confirmBg : Theme.PRIMARY_DEEP, Color.WHITE, null);
        btnOk.addActionListener(e -> {
            confirmed.set(true);
            dlg.dispose();
        });

        btnRow.add(btnCancel);
        btnRow.add(btnOk);
        card.add(btnRow, BorderLayout.SOUTH);

        JPanel pad = new JPanel(new BorderLayout());
        pad.setOpaque(false);
        pad.setBorder(new EmptyBorder(6, 6, 6, 6));
        pad.add(card, BorderLayout.CENTER);

        dlg.setContentPane(pad);
        dlg.pack();
        int width = Math.max(350, Math.min(390, owner != null ? owner.getWidth() - 28 : 370));
        dlg.setSize(width, dlg.getPreferredSize().height);
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
        return confirmed.get();
    }

    public static boolean showConfirmSheet(Component anchor,
                                           String title,
                                           String message,
                                           String confirmLabel,
                                           Color confirmBg) {
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JLabel lbl = new JLabel("<html><body style='width:290px'>" + (message != null ? message : "") + "</body></html>");
        lbl.setFont(Theme.FONT_BODY);
        lbl.setForeground(Theme.TEXT_SUB);
        body.add(lbl, BorderLayout.CENTER);
        return showFormSheet(anchor, title, null, body, confirmLabel, confirmBg);
    }

    public static JComboBox<String> styledCombo(String... items) {
        return new Theme.ProComboBox<>(items, false);
    }

    /**
     * Hộp thoại chọn ngày dạng Lịch Tháng trực quan (chuẩn UI Pro + hỗ trợ chọn nhanh Hôm nay / Hôm qua).
     */
    public static LocalDate showDatePickerSheet(Component anchor, LocalDate initialDate) {
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDate today = LocalDate.now(vn);
        final LocalDate[] picked = {initialDate != null ? initialDate : today};
        final YearMonth[] viewing = {YearMonth.from(picked[0])};

        Window owner = SwingUtilities.getWindowAncestor(anchor);
        JDialog dlg = new JDialog(owner, "Chọn ngày", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setUndecorated(true);
        dlg.setBackground(new Color(0, 0, 0, 0));

        Theme.RoundPanel card = new Theme.RoundPanel(new BorderLayout(0, 12), 26, Color.WHITE, Theme.BORDER);
        card.setBorder(new EmptyBorder(12, 18, 18, 18));

        // Top handle + header + quick chips
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        Theme.RoundPanel handle = new Theme.RoundPanel(6, Color.decode("#CBD5E1"), null);
        handle.setPreferredSize(new Dimension(42, 4));
        handle.setMaximumSize(new Dimension(42, 4));
        handle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel navRow = new JPanel(new BorderLayout());
        navRow.setOpaque(false);
        JLabel lblMonth = new JLabel("", SwingConstants.CENTER);
        lblMonth.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblMonth.setForeground(Theme.TEXT_MAIN);

        Theme.RoundButton btnPrev = new Theme.RoundButton("", 16, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, null);
        btnPrev.setIcon(Theme.vectorIcon(Theme.IconKind.CHEVRON_L, Theme.PRIMARY_DEEP, 15));
        btnPrev.setPreferredSize(new Dimension(34, 34));
        btnPrev.setBorder(new EmptyBorder(0, 0, 0, 0));

        Theme.RoundButton btnNext = new Theme.RoundButton("", 16, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, null);
        btnNext.setIcon(Theme.vectorIcon(Theme.IconKind.CHEVRON_R, Theme.PRIMARY_DEEP, 15));
        btnNext.setPreferredSize(new Dimension(34, 34));
        btnNext.setBorder(new EmptyBorder(0, 0, 0, 0));

        navRow.add(btnPrev, BorderLayout.WEST);
        navRow.add(lblMonth, BorderLayout.CENTER);
        navRow.add(btnNext, BorderLayout.EAST);

        JPanel quickRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        quickRow.setOpaque(false);
        Theme.RoundButton qToday = Theme.softBtn("Hôm nay");
        qToday.setFont(Theme.FONT_SMALL);
        qToday.setBorder(new EmptyBorder(5, 12, 5, 12));
        Theme.RoundButton qYesterday = Theme.softBtn("Hôm qua");
        qYesterday.setFont(Theme.FONT_SMALL);
        qYesterday.setBorder(new EmptyBorder(5, 12, 5, 12));
        quickRow.add(qToday);
        quickRow.add(qYesterday);

        top.add(handle);
        top.add(Box.createVerticalStrut(10));
        top.add(navRow);
        top.add(Box.createVerticalStrut(6));
        top.add(quickRow);

        // Center: Weekday header + Day cells
        JPanel calBody = new JPanel(new BorderLayout(0, 6));
        calBody.setOpaque(false);
        JPanel dowRow = new JPanel(new GridLayout(1, 7, 4, 0));
        dowRow.setOpaque(false);
        for (String d : new String[]{"T2", "T3", "T4", "T5", "T6", "T7", "CN"}) {
            JLabel dl = new JLabel(d, SwingConstants.CENTER);
            dl.setFont(Theme.FONT_TINY);
            dl.setForeground(Theme.TEXT_MUTED);
            dowRow.add(dl);
        }
        JPanel grid = new JPanel(new GridLayout(0, 7, 4, 4));
        grid.setOpaque(false);
        calBody.add(dowRow, BorderLayout.NORTH);
        calBody.add(grid, BorderLayout.CENTER);

        AtomicBoolean confirmed = new AtomicBoolean(false);
        Runnable[] rebuildRef = new Runnable[1];
        rebuildRef[0] = () -> {
            lblMonth.setText("Tháng " + viewing[0].getMonthValue() + ", " + viewing[0].getYear());
            grid.removeAll();
            int lead = viewing[0].atDay(1).getDayOfWeek().getValue() - 1;
            for (int i = 0; i < lead; i++) {
                JPanel b = new JPanel(); b.setOpaque(false); grid.add(b);
            }
            for (int d = 1; d <= viewing[0].lengthOfMonth(); d++) {
                LocalDate date = viewing[0].atDay(d);
                boolean isSel = date.equals(picked[0]);
                boolean isT = date.equals(today);
                Theme.RoundPanel cell = new Theme.RoundPanel(new BorderLayout(), 20,
                        isSel ? Theme.PRIMARY_DEEP : (isT ? Theme.SURFACE_SOFT : null),
                        isSel ? null : (isT ? Theme.CHIP_ACTIVE : null));
                cell.setPreferredSize(new Dimension(38, 36));
                cell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                JLabel num = new JLabel(String.valueOf(d), SwingConstants.CENTER);
                num.setFont(new Font("Segoe UI", isSel || isT ? Font.BOLD : Font.PLAIN, 13));
                num.setForeground(isSel ? Color.WHITE : (isT ? Theme.PRIMARY_DEEP : Theme.TEXT_MAIN));
                cell.add(num, BorderLayout.CENTER);
                cell.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        picked[0] = date;
                        rebuildRef[0].run();
                        if (e.getClickCount() >= 2) {
                            confirmed.set(true);
                            dlg.dispose();
                        }
                    }
                    @Override public void mouseEntered(MouseEvent e) {
                        if (!date.equals(picked[0])) cell.setFill(Theme.SURFACE_SOFT);
                    }
                    @Override public void mouseExited(MouseEvent e) {
                        if (!date.equals(picked[0])) cell.setFill(date.equals(today) ? Theme.SURFACE_SOFT : null);
                    }
                });
                grid.add(cell);
            }
            int cells = lead + viewing[0].lengthOfMonth();
            int tail = (cells > 35 ? 42 : 35) - cells;
            for (int i = 0; i < tail; i++) {
                JPanel b = new JPanel(); b.setOpaque(false); grid.add(b);
            }
            grid.revalidate();
            grid.repaint();
        };

        btnPrev.addActionListener(e -> { viewing[0] = viewing[0].minusMonths(1); rebuildRef[0].run(); });
        btnNext.addActionListener(e -> { viewing[0] = viewing[0].plusMonths(1); rebuildRef[0].run(); });
        qToday.addActionListener(e -> {
            picked[0] = today;
            viewing[0] = YearMonth.from(today);
            rebuildRef[0].run();
        });
        qYesterday.addActionListener(e -> {
            picked[0] = today.minusDays(1);
            viewing[0] = YearMonth.from(picked[0]);
            rebuildRef[0].run();
        });
        rebuildRef[0].run();

        // Bottom actions
        JPanel btnRow = new JPanel(new GridLayout(1, 2, 10, 0));
        btnRow.setOpaque(false);
        Theme.RoundButton btnCancel = Theme.softBtn("Hủy");
        btnCancel.addActionListener(e -> dlg.dispose());
        Theme.RoundButton btnOk = new Theme.RoundButton("Chọn ngày", 18, Theme.PRIMARY_DEEP, Color.WHITE, null);
        btnOk.addActionListener(e -> { confirmed.set(true); dlg.dispose(); });
        btnRow.add(btnCancel);
        btnRow.add(btnOk);

        card.add(top, BorderLayout.NORTH);
        card.add(calBody, BorderLayout.CENTER);
        card.add(btnRow, BorderLayout.SOUTH);

        JPanel pad = new JPanel(new BorderLayout());
        pad.setOpaque(false);
        pad.setBorder(new EmptyBorder(6, 6, 6, 6));
        pad.add(card, BorderLayout.CENTER);

        dlg.setContentPane(pad);
        dlg.pack();
        int width = Math.max(350, Math.min(390, owner != null ? owner.getWidth() - 28 : 370));
        dlg.setSize(width, dlg.getPreferredSize().height);
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
        return confirmed.get() ? picked[0] : null;
    }

    public static Theme.RoundButton proDateBtn(LocalDate date) {
        Theme.RoundButton b = new Theme.RoundButton(
                date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                16, Color.decode("#F8FAFD"), Theme.TEXT_MAIN, Color.decode("#D4E5F7"));
        b.setFont(Theme.FONT_BODY);
        b.setIcon(Theme.vectorIcon(Theme.IconKind.CALENDAR, Theme.PRIMARY_DEEP, 15));
        b.setIconTextGap(10);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setBorder(new EmptyBorder(9, 12, 9, 12));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        return b;
    }

    public static JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_TINY);
        l.setForeground(Theme.TEXT_SUB);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }
}
