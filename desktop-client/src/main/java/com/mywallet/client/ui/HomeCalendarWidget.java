package com.mywallet.client.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Thẻ lịch Tuần (chế độ Ngày) & Lưới Lịch Tháng (chế độ Tháng) sao chép chuẩn từ activity_home.xml.
 */
public class HomeCalendarWidget extends JPanel {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String[] WEEKDAY_LABELS = {"THỨ 2", "THỨ 3", "THỨ 4", "THỨ 5", "THỨ 6", "THỨ 7", "CN"};
    private static final String[] SHORT_DAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

    private final Consumer<LocalDate> onDateChanged;
    private Runnable onMonthDaySelectedSwitchToDay;
    private LocalDate selectedDate = LocalDate.now(VN_ZONE);
    private YearMonth visibleMonth = YearMonth.now(VN_ZONE);
    private boolean monthMode = false;
    private final Map<LocalDate, long[]> dailyStats = new HashMap<>(); // [expenseAbs, income, count]
    private final Map<LocalDate, String[]> dailyIconMeta = new HashMap<>(); // [category, type]

    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);

    // Week view widgets
    private JLabel lblCurrentDate;
    private JLabel lblWeekRange;
    private JPanel weekDaysRow;

    // Month view widgets
    private JLabel lblMonthTitle;
    private MonthGridPanel monthGridPanel;

    public HomeCalendarWidget(Consumer<LocalDate> onDateChanged) {
        this.onDateChanged = onDateChanged;
        setOpaque(false);
        setLayout(new BorderLayout());
        body.setOpaque(false);
        body.add(buildWeekCard(), "WEEK");
        body.add(buildMonthCard(), "MONTH");
        add(body, BorderLayout.CENTER);
        updateHeights();
        render();
    }

    private void updateHeights() {
        int weeks = (visibleMonth.atDay(1).getDayOfWeek().getValue() - 1 + visibleMonth.lengthOfMonth() > 35) ? 6 : 5;
        int h = monthMode ? (weeks == 6 ? 378 : 326) : 138;
        setPreferredSize(new Dimension(380, h));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
    }

    public void setOnMonthDaySelectedSwitchToDay(Runnable r) {
        this.onMonthDaySelectedSwitchToDay = r;
    }

    public LocalDate getSelectedDate() { return selectedDate; }
    public YearMonth getVisibleMonth() { return visibleMonth; }
    public boolean isMonthMode() { return monthMode; }

    public void setMonthMode(boolean monthMode) {
        this.monthMode = monthMode;
        if (monthMode) {
            visibleMonth = YearMonth.from(selectedDate);
        }
        cards.show(body, monthMode ? "MONTH" : "WEEK");
        updateHeights();
        revalidate();
        render();
    }

    public void setTransactions(List<Map<String, Object>> transactions, String walletFilter) {
        dailyStats.clear();
        dailyIconMeta.clear();
        for (Map<String, Object> tx : transactions) {
            String wn = Theme.str(tx.get("wallet"));
            if (!"ALL".equalsIgnoreCase(walletFilter) && !walletFilter.equalsIgnoreCase(wn)) continue;
            String cat = Theme.str(tx.get("category"));
            if ("Chuyển tiền".equalsIgnoreCase(cat)) continue;
            try {
                LocalDate d = LocalDate.parse(Theme.str(tx.get("date")));
                long amt = Theme.num(tx.get("amount"));
                long[] pair = dailyStats.computeIfAbsent(d, k -> new long[3]);
                if (amt < 0) pair[0] += Math.abs(amt);
                else pair[1] += amt;
                pair[2]++;
                dailyIconMeta.putIfAbsent(d, new String[]{cat, Theme.str(tx.get("type")), String.valueOf(amt)});
            } catch (Exception ignored) {}
        }
        render();
    }

    private JPanel buildWeekCard() {
        Theme.RoundPanel card = Theme.whiteCard(18, 10, 12);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        // Row 1: <   5 thg 12, 2026   (undo) >
        JPanel r1 = new JPanel(new BorderLayout());
        r1.setOpaque(false);
        r1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));

        JButton prevDay = iconBtn(Theme.IconKind.CHEVRON_L, Theme.PRIMARY);
        prevDay.addActionListener(e -> shiftDate(-1));

        lblCurrentDate = new JLabel("", SwingConstants.CENTER);
        lblCurrentDate.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblCurrentDate.setForeground(Theme.TEXT_MAIN);
        lblCurrentDate.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblCurrentDate.setToolTipText("Bấm để mở lịch chọn nhanh ngày");
        lblCurrentDate.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                LocalDate picked = RootSheetDialog.showDatePickerSheet(HomeCalendarWidget.this, selectedDate);
                if (picked != null) {
                    selectedDate = picked;
                    visibleMonth = YearMonth.from(picked);
                    render();
                    onDateChanged.accept(selectedDate);
                }
            }
        });

        JPanel r1Right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        r1Right.setOpaque(false);
        Theme.RoundButton btnUndo = new Theme.RoundButton("", 14, Theme.SURFACE_SOFT, Theme.CHIP_ACTIVE, null);
        btnUndo.setIcon(Theme.vectorIcon(Theme.IconKind.UNDO, Theme.CHIP_ACTIVE, 14));
        btnUndo.setPreferredSize(new Dimension(26, 26));
        btnUndo.setBorder(new EmptyBorder(0, 0, 0, 0));
        btnUndo.setToolTipText("Quay về hôm nay");
        btnUndo.addActionListener(e -> {
            selectedDate = LocalDate.now(VN_ZONE);
            visibleMonth = YearMonth.from(selectedDate);
            render();
            onDateChanged.accept(selectedDate);
        });
        JButton nextDay = iconBtn(Theme.IconKind.CHEVRON_R, Theme.PRIMARY);
        nextDay.addActionListener(e -> shiftDate(1));
        r1Right.add(btnUndo);
        r1Right.add(nextDay);

        r1.add(prevDay, BorderLayout.WEST);
        r1.add(lblCurrentDate, BorderLayout.CENTER);
        r1.add(r1Right, BorderLayout.EAST);

        // Row 2: <  week range  >
        JPanel r2 = new JPanel(new BorderLayout());
        r2.setOpaque(false);
        r2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        JButton prevW = iconBtn(Theme.IconKind.CHEVRON_L, Theme.ICON_MUTED);
        prevW.addActionListener(e -> shiftDate(-7));
        lblWeekRange = new JLabel("", SwingConstants.CENTER);
        lblWeekRange.setFont(Theme.FONT_TINY);
        lblWeekRange.setForeground(Theme.ICON_MUTED);
        JButton nextW = iconBtn(Theme.IconKind.CHEVRON_R, Theme.ICON_MUTED);
        nextW.addActionListener(e -> shiftDate(7));
        r2.add(prevW, BorderLayout.WEST);
        r2.add(lblWeekRange, BorderLayout.CENTER);
        r2.add(nextW, BorderLayout.EAST);

        // Row 3: 7 columns THỨ 2 .. CN
        weekDaysRow = new JPanel(new GridLayout(1, 7, 4, 0));
        weekDaysRow.setOpaque(false);
        weekDaysRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        card.add(r1);
        card.add(Box.createVerticalStrut(4));
        card.add(r2);
        card.add(Box.createVerticalStrut(6));
        card.add(weekDaysRow);
        return card;
    }

    private JPanel buildMonthCard() {
        Theme.RoundPanel card = Theme.whiteCard(18, 10, 8);
        card.setLayout(new BorderLayout(0, 8));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JButton prevM = iconBtn(Theme.IconKind.CHEVRON_L, Theme.PRIMARY);
        prevM.addActionListener(e -> {
            visibleMonth = visibleMonth.minusMonths(1);
            selectedDate = visibleMonth.atDay(Math.min(selectedDate.getDayOfMonth(), visibleMonth.lengthOfMonth()));
            render();
            onDateChanged.accept(selectedDate);
        });
        lblMonthTitle = new JLabel("", SwingConstants.CENTER);
        lblMonthTitle.setFont(Theme.FONT_BOLD);
        lblMonthTitle.setForeground(Theme.TEXT_MAIN);
        JButton nextM = iconBtn(Theme.IconKind.CHEVRON_R, Theme.PRIMARY);
        nextM.addActionListener(e -> {
            visibleMonth = visibleMonth.plusMonths(1);
            selectedDate = visibleMonth.atDay(Math.min(selectedDate.getDayOfMonth(), visibleMonth.lengthOfMonth()));
            render();
            onDateChanged.accept(selectedDate);
        });
        head.add(prevM, BorderLayout.WEST);
        head.add(lblMonthTitle, BorderLayout.CENTER);
        head.add(nextM, BorderLayout.EAST);

        JPanel dowRow = new JPanel(new GridLayout(1, 7, 2, 0));
        dowRow.setOpaque(false);
        for (String d : SHORT_DAYS) {
            JLabel l = new JLabel(d, SwingConstants.CENTER);
            l.setFont(Theme.FONT_TINY);
            l.setForeground(Theme.ICON_MUTED);
            dowRow.add(l);
        }

        JPanel north = new JPanel(new BorderLayout(0, 6));
        north.setOpaque(false);
        north.add(head, BorderLayout.NORTH);
        north.add(dowRow, BorderLayout.SOUTH);

        monthGridPanel = new MonthGridPanel();
        card.add(north, BorderLayout.NORTH);
        card.add(monthGridPanel, BorderLayout.CENTER);
        return card;
    }

    private void shiftDate(int days) {
        selectedDate = selectedDate.plusDays(days);
        visibleMonth = YearMonth.from(selectedDate);
        render();
        onDateChanged.accept(selectedDate);
    }

    private void render() {
        lblCurrentDate.setText(String.format("%d thg %d, %d",
                selectedDate.getDayOfMonth(), selectedDate.getMonthValue(), selectedDate.getYear()));

        LocalDate mon = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate sun = mon.plusDays(6);
        lblWeekRange.setText(String.format("%d - %d thg %d, %d",
                mon.getDayOfMonth(), sun.getDayOfMonth(), sun.getMonthValue(), sun.getYear()));

        weekDaysRow.removeAll();
        LocalDate today = LocalDate.now(VN_ZONE);
        for (int i = 0; i < 7; i++) {
            LocalDate d = mon.plusDays(i);
            boolean sel = d.equals(selectedDate);
            boolean isToday = d.equals(today);
            boolean hasTx = dailyStats.containsKey(d);

            Theme.RoundPanel cell = new Theme.RoundPanel(14,
                    sel ? Theme.CHIP_ACTIVE : (isToday ? Theme.SURFACE_SOFT : null),
                    sel ? null : (isToday ? Theme.BORDER : null));
            cell.setLayout(new BoxLayout(cell, BoxLayout.Y_AXIS));
            cell.setBorder(new EmptyBorder(6, 2, 6, 2));
            cell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel dn = new JLabel(WEEKDAY_LABELS[i], SwingConstants.CENTER);
            dn.setAlignmentX(Component.CENTER_ALIGNMENT);
            dn.setFont(new Font("Segoe UI", Font.BOLD, 9));
            dn.setForeground(sel ? Color.WHITE : Theme.TEXT_SUB);

            JLabel num = new JLabel(String.valueOf(d.getDayOfMonth()), SwingConstants.CENTER);
            num.setAlignmentX(Component.CENTER_ALIGNMENT);
            num.setFont(new Font("Segoe UI", Font.BOLD, 14));
            num.setForeground(sel ? Color.WHITE : Theme.TEXT_MAIN);

            JLabel dot = new JLabel(hasTx ? "•" : " ", SwingConstants.CENTER);
            dot.setAlignmentX(Component.CENTER_ALIGNMENT);
            dot.setFont(new Font("Segoe UI", Font.BOLD, 10));
            dot.setForeground(sel ? Color.WHITE : Theme.PRIMARY);

            cell.add(dn);
            cell.add(Box.createVerticalStrut(2));
            cell.add(num);
            cell.add(dot);
            cell.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    selectedDate = d;
                    visibleMonth = YearMonth.from(d);
                    render();
                    onDateChanged.accept(selectedDate);
                }
            });
            weekDaysRow.add(cell);
        }
        weekDaysRow.revalidate();
        weekDaysRow.repaint();

        // Month grid
        lblMonthTitle.setText("Tháng " + visibleMonth.getMonthValue() + ", " + visibleMonth.getYear());
        updateHeights();
        monthGridPanel.rebuild();
    }

    private class MonthGridPanel extends JPanel {
        MonthGridPanel() {
            setOpaque(false);
            setLayout(new GridLayout(0, 7, 2, 4));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            // Big subtle rounded watermark month number behind calendar cells (exact APK wm_month_X)
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(new Color(212, 229, 247, 115));
            g2.setFont(new Font("Segoe UI", Font.BOLD, 128));
            String m = String.valueOf(visibleMonth.getMonthValue());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(m, (getWidth() - fm.stringWidth(m)) / 2, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }

        void rebuild() {
            removeAll();
            LocalDate first = visibleMonth.atDay(1);
            int lead = first.getDayOfWeek().getValue() - 1; // Mon=0..Sun=6
            for (int i = 0; i < lead; i++) {
                JPanel blank = new JPanel();
                blank.setOpaque(false);
                add(blank);
            }
            LocalDate today = LocalDate.now(VN_ZONE);
            for (int day = 1; day <= visibleMonth.lengthOfMonth(); day++) {
                LocalDate d = visibleMonth.atDay(day);
                boolean sel = d.equals(selectedDate);
                boolean isToday = d.equals(today);
                boolean isFuture = d.isAfter(today);
                long[] stats = dailyStats.get(d);
                boolean hasTx = stats != null && stats[2] > 0;
                String[] meta = dailyIconMeta.get(d);

                JPanel cell = new JPanel() {
                    @Override
                    protected void paintComponent(Graphics g) {
                        super.paintComponent(g);
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                        int w = getWidth();
                        int cs = 32;
                        int cx = (w - cs) / 2;
                        int cy = 2;

                        // Circle badge (item_calendar_day.xml + bg_calendar_day_circle)
                        if (hasTx) {
                            g2.setColor(new Color(255, 255, 255, 240));
                            g2.fillOval(cx, cy, cs, cs);
                            g2.setColor(sel ? Theme.CHIP_ACTIVE : Color.decode("#DCEBFA"));
                            g2.setStroke(new BasicStroke(sel ? 1.8f : 1f));
                            g2.drawOval(cx, cy, cs, cs);

                            boolean expenseDay = stats[0] > 0;
                            Color glow = expenseDay ? Color.decode("#FEE2E2") : Color.decode("#DCFCE7");
                            Color fg = expenseDay ? Color.decode("#E11D48") : Color.decode("#10B981");
                            g2.setColor(glow);
                            g2.fillOval(cx + 4, cy + 4, cs - 8, cs - 8);

                            Theme.IconKind ik = meta != null
                                    ? Theme.categoryIconKind(meta[0], Long.parseLong(meta[2]), meta[1])
                                    : (expenseDay ? Theme.IconKind.FOOD : Theme.IconKind.SALARY);
                            Icon ic = Theme.vectorIcon(ik, fg, 15);
                            ic.paintIcon(this, g2, cx + (cs - 15) / 2, cy + (cs - 15) / 2);

                            // Mini +count badge top-right
                            long cnt = stats[2];
                            String badge = cnt > 9 ? "9+" : (cnt > 1 ? "+" + (cnt - 1) : "•");
                            if (cnt > 1) {
                                g2.setColor(Color.decode("#EFF6FF"));
                                g2.fillRoundRect(cx + cs - 12, cy - 1, 15, 12, 6, 6);
                                g2.setColor(Color.decode("#BFDBFE"));
                                g2.setStroke(new BasicStroke(1f));
                                g2.drawRoundRect(cx + cs - 12, cy - 1, 15, 12, 6, 6);
                                g2.setColor(Theme.PRIMARY_DEEP);
                                g2.setFont(new Font("Segoe UI", Font.BOLD, 7));
                                g2.drawString(badge, cx + cs - 10, cy + 8);
                            }
                        } else if (isFuture) {
                            g2.setColor(new Color(240, 246, 253, 185));
                            g2.fillOval(cx, cy, cs, cs);
                            g2.setColor(sel ? Theme.CHIP_ACTIVE : new Color(220, 235, 250, 170));
                            g2.setStroke(new BasicStroke(sel ? 1.6f : 1f));
                            g2.drawOval(cx, cy, cs, cs);
                        } else {
                            g2.setColor(new Color(255, 255, 255, 235));
                            g2.fillOval(cx, cy, cs, cs);
                            g2.setColor(sel ? Theme.CHIP_ACTIVE : Color.decode("#DCEBFA"));
                            g2.setStroke(new BasicStroke(sel ? 1.8f : 1f));
                            g2.drawOval(cx, cy, cs, cs);

                            // Light blue '+' inside past/today empty day
                            g2.setColor(Color.decode("#8ABDF4"));
                            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                            int midX = cx + cs / 2;
                            int midY = cy + cs / 2;
                            g2.drawLine(midX - 4, midY, midX + 4, midY);
                            g2.drawLine(midX, midY - 4, midX, midY + 4);
                        }

                        // Day number below circle
                        String ds = String.valueOf(getClientProperty("day"));
                        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                        g2.setColor((sel || isToday) ? Color.decode("#0284C7") : Color.decode("#0F172A"));
                        FontMetrics dfm = g2.getFontMetrics();
                        g2.drawString(ds, (w - dfm.stringWidth(ds)) / 2, cy + cs + 11);

                        // Active 4dp blue dot
                        if (sel || isToday) {
                            g2.setColor(Theme.PRIMARY);
                            g2.fillOval((w - 4) / 2, cy + cs + 13, 4, 4);
                        }
                        g2.dispose();
                    }
                };
                cell.putClientProperty("day", day);
                cell.setOpaque(false);
                cell.setPreferredSize(new Dimension(42, 52));
                cell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                cell.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        selectedDate = d;
                        render();
                        onDateChanged.accept(selectedDate);
                    }
                });
                add(cell);
            }
            int cells = lead + visibleMonth.lengthOfMonth();
            int total = cells > 35 ? 42 : 35;
            for (int i = cells; i < total; i++) {
                JPanel blank = new JPanel();
                blank.setOpaque(false);
                add(blank);
            }
            revalidate();
            repaint();
        }
    }

    private JButton iconBtn(Theme.IconKind kind, Color fg) {
        JButton b = new JButton(Theme.vectorIcon(kind, fg, 16));
        b.setPreferredSize(new Dimension(28, 28));
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
