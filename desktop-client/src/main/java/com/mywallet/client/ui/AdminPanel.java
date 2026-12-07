package com.mywallet.client.ui;

import com.mywallet.client.net.TcpClientTransport;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Area;
import java.awt.geom.RoundRectangle2D;
import java.util.*;
import java.util.List;

/**
 * Trung tâm Quản trị @admin chạy 100% qua TCP Socket :9090 (luồng tcp-admin-N):
 * 1. Tổng quan hệ thống (KPI tài khoản, ví, giao dịch & biểu đồ đăng ký theo tháng)
 * 2. Quản lý người dùng (tìm kiếm, khóa/mở/vô hiệu hóa, phân quyền, xóa, thông báo)
 * 3. Quản lý danh mục (thu/chi, tên, icon, màu sắc, bật/tắt hệ thống & hiển thị, xóa)
 * 4. Quản lý tiền tệ (thêm/sửa VND, USD, EUR, JPY..., tỷ giá, chọn mặc định, bật/tắt)
 * 5. Quản lý phản hồi (báo lỗi/hỗ trợ/góp ý, trạng thái, gửi câu trả lời tới người dùng)
 * 6. Quản lý hệ thống (nhật ký quản trị, lịch sử đăng nhập, thông báo hệ thống, cấu hình app)
 */
public class AdminPanel extends JPanel {

    private final TcpClientTransport transport;
    private final Runnable onDataMutated;
    private final Runnable onBack;

    private final JLabel lblStats = new JLabel("Đang đồng bộ TCP Admin...");
    private final CardLayout subCards = new CardLayout();
    private final JPanel subBody = new JPanel(subCards);
    private final Map<String, Theme.RoundButton> tabBtns = new LinkedHashMap<>();

    private final JPanel dashPanel = stackPanel();
    private final JPanel userListPanel = stackPanel();
    private final JPanel catListPanel = stackPanel();
    private final JPanel currListPanel = stackPanel();
    private final JPanel fbListPanel = stackPanel();
    private final JPanel sysListPanel = stackPanel();

    private Theme.RoundTextField txtUserSearch;
    private String userFilter = "ALL";
    private String catFilter = "ALL";
    private String fbFilter = "ALL";
    private String sysSubTab = "SETTINGS";
    private String userActFilter = "ALL";

    private Map<String, Object> lastOverview = Map.of();
    private List<Map<String, Object>> allUsers = List.of();
    private List<Map<String, Object>> allCategories = List.of();
    private List<Map<String, Object>> allCurrencies = List.of();
    private List<Map<String, Object>> allFeedbacks = List.of();
    private Map<String, Object> lastSystemData = Map.of();

    private String currentSub = "DASH";

    private static final String[][] ICON_ITEMS = {
            {"restaurant", "Ăn uống"},
            {"shopping_bag", "Mua sắm"},
            {"coffee", "Cà phê"},
            {"bus", "Di chuyển"},
            {"gamepad", "Giải trí"},
            {"heart", "Sức khỏe"},
            {"book", "Giáo dục"},
            {"receipt", "Hóa đơn & Nhà cửa"},
            {"salary", "Lương"},
            {"gift", "Quà tặng"},
            {"star", "Thưởng"},
            {"wallet", "Ví & Tiết kiệm"},
            {"more", "Khác"}
    };
    private static final String[][] COLOR_SWATCHES = {
            {"#22C55E", "Xanh lá"},
            {"#10B981", "Ngọc"},
            {"#3B82F6", "Xanh dương"},
            {"#0284C7", "Xanh biển"},
            {"#8B5CF6", "Tím"},
            {"#EC4899", "Hồng"},
            {"#EF4444", "Đỏ"},
            {"#F59E0B", "Cam"},
            {"#06B6D4", "Cyan"},
            {"#64748B", "Xám"}
    };

    public AdminPanel(TcpClientTransport transport, Runnable onDataMutated) {
        this(transport, onDataMutated, null);
    }

    public AdminPanel(TcpClientTransport transport, Runnable onDataMutated, Runnable onBack) {
        this.transport = transport;
        this.onDataMutated = onDataMutated;
        this.onBack = onBack;
        setLayout(new BorderLayout(0, 8));
        setBackground(Theme.BG_ROOT);
        setBorder(new EmptyBorder(10, 14, 4, 14));

        // Header card
        Theme.RoundPanel top = Theme.whiteCard(20, 10, 12);
        top.setLayout(new BorderLayout(8, 4));
        if (this.onBack != null) {
            Theme.RoundButton btnBack = new Theme.RoundButton("", 12, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, Theme.BORDER);
            btnBack.setIcon(Theme.vectorIcon(Theme.IconKind.CHEVRON_L, Theme.PRIMARY_DEEP, 16));
            btnBack.setBorder(new EmptyBorder(6, 9, 6, 9));
            btnBack.setToolTipText("Quay lại Tài khoản");
            btnBack.addActionListener(e -> this.onBack.run());
            top.add(btnBack, BorderLayout.WEST);
        }

        JPanel hLeft = new JPanel();
        hLeft.setOpaque(false);
        hLeft.setLayout(new BoxLayout(hLeft, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Quản trị Hệ thống");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(Theme.TEXT_MAIN);
        lblStats.setFont(Theme.FONT_SMALL);
        lblStats.setForeground(Theme.TEXT_SUB);
        hLeft.add(title);
        hLeft.add(Box.createVerticalStrut(1));
        hLeft.add(lblStats);

        Theme.RoundButton btnRefresh = Theme.softBtn("Làm mới");
        btnRefresh.setFont(Theme.FONT_TINY);
        btnRefresh.setBorder(new EmptyBorder(6, 10, 6, 10));
        btnRefresh.addActionListener(e -> reloadAll());
        top.add(hLeft, BorderLayout.CENTER);
        top.add(btnRefresh, BorderLayout.EAST);

        // 2x3 compact pill grid so all 6 Admin modules fit crisp inside 436px width without clipping
        JPanel tabsGrid = new JPanel(new GridLayout(2, 3, 6, 6));
        tabsGrid.setOpaque(false);
        tabsGrid.add(makeTab("DASH", "Tổng quan"));
        tabsGrid.add(makeTab("USERS", "Người dùng"));
        tabsGrid.add(makeTab("CATS", "Danh mục"));
        tabsGrid.add(makeTab("CURR", "Tiền tệ"));
        tabsGrid.add(makeTab("FB", "Phản hồi"));
        tabsGrid.add(makeTab("SYS", "Hệ thống"));

        JPanel northStack = new JPanel(new BorderLayout(0, 8));
        northStack.setOpaque(false);
        northStack.add(top, BorderLayout.NORTH);
        northStack.add(tabsGrid, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        subBody.setOpaque(false);
        subBody.add(Theme.slimScroll(dashPanel), "DASH");
        subBody.add(buildUsersWrapper(), "USERS");
        subBody.add(buildCatsWrapper(), "CATS");
        subBody.add(buildCurrWrapper(), "CURR");
        subBody.add(buildFeedbackWrapper(), "FB");
        subBody.add(buildSystemWrapper(), "SYS");
        add(subBody, BorderLayout.CENTER);

        switchSub("DASH");
    }

    public void switchSubPublic(String key) {
        switchSub(key);
    }

    private Theme.RoundButton makeTab(String key, String text) {
        Theme.RoundButton b = new Theme.RoundButton(text, 14, Theme.SURFACE, Theme.TEXT_SUB, Theme.BORDER);
        b.setFont(new Font("Segoe UI", Font.BOLD, 11));
        b.setBorder(new EmptyBorder(7, 6, 7, 6));
        b.addActionListener(e -> switchSub(key));
        tabBtns.put(key, b);
        return b;
    }

    private void switchSub(String key) {
        currentSub = key;
        subCards.show(subBody, key);
        for (var en : tabBtns.entrySet()) {
            boolean active = en.getKey().equals(key);
            en.getValue().setStyle(
                    active ? Theme.PRIMARY_DEEP : Theme.SURFACE,
                    active ? Color.WHITE : Theme.TEXT_SUB,
                    active ? null : Theme.BORDER
            );
        }
    }

    private JPanel buildUsersWrapper() {
        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setOpaque(false);

        JPanel bar = new JPanel();
        bar.setOpaque(false);
        bar.setLayout(new BoxLayout(bar, BoxLayout.Y_AXIS));

        JPanel row1 = new JPanel(new BorderLayout(6, 0));
        row1.setOpaque(false);
        txtUserSearch = new Theme.RoundTextField("", "Tìm tên, @username, email...");
        txtUserSearch.setPreferredSize(new Dimension(0, 34));
        txtUserSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { renderUsersFiltered(); }
            @Override public void removeUpdate(DocumentEvent e) { renderUsersFiltered(); }
            @Override public void changedUpdate(DocumentEvent e) { renderUsersFiltered(); }
        });
        Theme.RoundButton btnAllNotif = miniBtn("+ Thông báo", Theme.PRIMARY_DEEP, Color.WHITE);
        btnAllNotif.setBorder(new EmptyBorder(7, 10, 7, 10));
        btnAllNotif.addActionListener(e -> notifyUserDialog(0L, "tất cả"));
        row1.add(txtUserSearch, BorderLayout.CENTER);
        row1.add(btnAllNotif, BorderLayout.EAST);

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        chips.setOpaque(false);
        ButtonGroup grp = new ButtonGroup();
        String[][] filters = {{"ALL", "Tất cả"}, {"ACTIVE", "Hoạt động"}, {"LOCKED", "Đã khóa"}, {"DISABLED", "Vô hiệu"}};
        List<Theme.RoundButton> chipBtns = new ArrayList<>();
        for (String[] f : filters) {
            Theme.RoundButton cb = miniBtn(f[1],
                    f[0].equals(userFilter) ? Theme.PRIMARY_TINT : Theme.SURFACE,
                    f[0].equals(userFilter) ? Theme.PRIMARY_DEEP : Theme.TEXT_SUB);
            cb.addActionListener(e -> {
                userFilter = f[0];
                for (int i = 0; i < chipBtns.size(); i++) {
                    boolean sel = filters[i][0].equals(userFilter);
                    chipBtns.get(i).setStyle(sel ? Theme.PRIMARY_TINT : Theme.SURFACE,
                            sel ? Theme.PRIMARY_DEEP : Theme.TEXT_SUB, Theme.BORDER);
                }
                renderUsersFiltered();
            });
            chipBtns.add(cb);
            chips.add(cb);
            grp.add(cb);
        }

        bar.add(row1);
        bar.add(Box.createVerticalStrut(6));
        bar.add(chips);

        wrap.add(bar, BorderLayout.NORTH);
        wrap.add(Theme.slimScroll(userListPanel), BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildCatsWrapper() {
        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setOpaque(false);

        JPanel topStack = new JPanel();
        topStack.setOpaque(false);
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));

        Theme.RoundButton btnAdd = new Theme.RoundButton("+ Thêm danh mục Thu / Chi", 16, Theme.PRIMARY_DEEP, Color.WHITE, null);
        btnAdd.setBorder(new EmptyBorder(8, 12, 8, 12));
        btnAdd.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btnAdd.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnAdd.addActionListener(e -> openCategoryDialog(null));

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        chips.setOpaque(false);
        chips.setAlignmentX(Component.LEFT_ALIGNMENT);
        String[][] filters = {{"ALL", "Tất cả"}, {"EXPENSE", "Chi tiêu"}, {"INCOME", "Thu nhập"}};
        List<Theme.RoundButton> chipBtns = new ArrayList<>();
        for (String[] f : filters) {
            Theme.RoundButton cb = miniBtn(f[1],
                    f[0].equals(catFilter) ? ("EXPENSE".equals(f[0]) ? Theme.EXPENSE_BG : ("INCOME".equals(f[0]) ? Theme.INCOME_BG : Theme.PRIMARY_TINT)) : Theme.SURFACE,
                    f[0].equals(catFilter) ? ("EXPENSE".equals(f[0]) ? Theme.EXPENSE_DARK : ("INCOME".equals(f[0]) ? Theme.INCOME_DARK : Theme.PRIMARY_DEEP)) : Theme.TEXT_SUB);
            cb.addActionListener(e -> {
                catFilter = f[0];
                for (int i = 0; i < chipBtns.size(); i++) {
                    String fk = filters[i][0];
                    boolean sel = fk.equals(catFilter);
                    Color bg = sel ? ("EXPENSE".equals(fk) ? Theme.EXPENSE_BG : ("INCOME".equals(fk) ? Theme.INCOME_BG : Theme.PRIMARY_TINT)) : Theme.SURFACE;
                    Color fg = sel ? ("EXPENSE".equals(fk) ? Theme.EXPENSE_DARK : ("INCOME".equals(fk) ? Theme.INCOME_DARK : Theme.PRIMARY_DEEP)) : Theme.TEXT_SUB;
                    chipBtns.get(i).setStyle(bg, fg, Theme.BORDER);
                }
                renderCategories(allCategories);
            });
            chipBtns.add(cb);
            chips.add(cb);
        }

        topStack.add(btnAdd);
        topStack.add(Box.createVerticalStrut(6));
        topStack.add(chips);

        wrap.add(topStack, BorderLayout.NORTH);
        wrap.add(Theme.slimScroll(catListPanel), BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildCurrWrapper() {
        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setOpaque(false);
        Theme.RoundButton btnAdd = new Theme.RoundButton("+ Thêm loại tiền tệ (VND, USD, EUR...)", 16, Theme.PRIMARY_DEEP, Color.WHITE, null);
        btnAdd.setBorder(new EmptyBorder(8, 12, 8, 12));
        btnAdd.addActionListener(e -> openCurrencyDialog(null));
        wrap.add(btnAdd, BorderLayout.NORTH);
        wrap.add(Theme.slimScroll(currListPanel), BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildFeedbackWrapper() {
        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setOpaque(false);
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        chips.setOpaque(false);
        String[][] filters = {{"ALL", "Tất cả"}, {"OPEN", "Chờ xử lý"}, {"IN_PROGRESS", "Đang xử lý"}, {"RESOLVED", "Đã xong"}};
        List<Theme.RoundButton> chipBtns = new ArrayList<>();
        for (String[] f : filters) {
            Theme.RoundButton cb = miniBtn(f[1],
                    f[0].equals(fbFilter) ? Theme.PRIMARY_TINT : Theme.SURFACE,
                    f[0].equals(fbFilter) ? Theme.PRIMARY_DEEP : Theme.TEXT_SUB);
            cb.addActionListener(e -> {
                fbFilter = f[0];
                for (int i = 0; i < chipBtns.size(); i++) {
                    boolean sel = filters[i][0].equals(fbFilter);
                    chipBtns.get(i).setStyle(sel ? Theme.PRIMARY_TINT : Theme.SURFACE,
                            sel ? Theme.PRIMARY_DEEP : Theme.TEXT_SUB, Theme.BORDER);
                }
                renderFeedbacksFiltered();
            });
            chipBtns.add(cb);
            chips.add(cb);
        }
        wrap.add(chips, BorderLayout.NORTH);
        wrap.add(Theme.slimScroll(fbListPanel), BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildSystemWrapper() {
        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setOpaque(false);
        JPanel seg = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        seg.setOpaque(false);
        String[][] tabs = {{"SETTINGS", "Cấu hình"}, {"NOTIF", "Thông báo"}, {"LOGINS", "Đăng nhập"}, {"AUDIT", "NK Admin"}, {"USER_ACT", "NK User"}};
        List<Theme.RoundButton> segBtns = new ArrayList<>();
        for (String[] t : tabs) {
            boolean active = t[0].equals(sysSubTab);
            Theme.RoundButton b = miniBtn(t[1], active ? Theme.PRIMARY_DEEP : Theme.SURFACE,
                    active ? Color.WHITE : Theme.TEXT_SUB);
            b.setBorder(new EmptyBorder(4, 8, 4, 8));
            b.addActionListener(e -> {
                sysSubTab = t[0];
                for (int i = 0; i < segBtns.size(); i++) {
                    boolean sel = tabs[i][0].equals(sysSubTab);
                    segBtns.get(i).setStyle(sel ? Theme.PRIMARY_DEEP : Theme.SURFACE,
                            sel ? Color.WHITE : Theme.TEXT_SUB, Theme.BORDER);
                }
                renderSystemTab(lastSystemData);
            });
            segBtns.add(b);
            seg.add(b);
        }
        wrap.add(seg, BorderLayout.NORTH);
        wrap.add(Theme.slimScroll(sysListPanel), BorderLayout.CENTER);
        return wrap;
    }

    public void reloadAll() {
        lblStats.setForeground(Theme.TEXT_SUB);
        lblStats.setText("Đang đồng bộ 6 phân hệ Admin qua TCP...");
        new SwingWorker<Map<String, TcpClientTransport.TcpResponse>, Void>() {
            @Override
            protected Map<String, TcpClientTransport.TcpResponse> doInBackground() throws Exception {
                Map<String, TcpClientTransport.TcpResponse> out = new LinkedHashMap<>();
                TcpClientTransport.TcpResponse ov = transport.send("ADMIN_OVERVIEW", null);
                out.put("ov", ov);
                if (!ov.success) return out;
                out.put("us", transport.send("ADMIN_USERS", null));
                out.put("cs", transport.send("ADMIN_CATEGORIES", null));
                out.put("cu", transport.send("ADMIN_CURRENCIES", null));
                out.put("fb", transport.send("ADMIN_FEEDBACKS", null));
                out.put("sy", transport.send("ADMIN_SYSTEM_OVERVIEW", null));
                return out;
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                try {
                    Map<String, TcpClientTransport.TcpResponse> m = get();
                    TcpClientTransport.TcpResponse ov = m.get("ov");
                    if (ov == null || !ov.success || !(ov.data instanceof Map<?, ?> d)) {
                        String msg = (ov != null && ov.message != null && !ov.message.isBlank())
                                ? ov.message : "Không thể tải dữ liệu quản trị";
                        lblStats.setForeground(Theme.EXPENSE_DARK);
                        lblStats.setText(msg);
                        showBlockedMessage(msg);
                        return;
                    }
                    lastOverview = (Map<String, Object>) d;
                    lblStats.setForeground(Theme.TEXT_SUB);
                    lblStats.setText(String.format("TCP :%s · %s TK (%s online) · %s Ví · %s GD",
                            d.get("tcpPort"),
                            Theme.num(d.get("totalUsers")),
                            Theme.num(d.get("activeUsers")),
                            Theme.num(d.get("totalWallets")),
                            Theme.num(d.get("totalTransactions"))));

                    renderDashboard(lastOverview);

                    TcpClientTransport.TcpResponse us = m.get("us");
                    if (us != null && us.success && us.data instanceof List<?> ul) {
                        allUsers = (List<Map<String, Object>>) ul;
                        renderUsersFiltered();
                    }
                    TcpClientTransport.TcpResponse cs = m.get("cs");
                    if (cs != null && cs.success && cs.data instanceof List<?> cl) {
                        allCategories = (List<Map<String, Object>>) cl;
                        renderCategories(allCategories);
                    }
                    TcpClientTransport.TcpResponse cu = m.get("cu");
                    if (cu != null && cu.success && cu.data instanceof List<?> cul) {
                        allCurrencies = (List<Map<String, Object>>) cul;
                        renderCurrencies(allCurrencies);
                    }
                    TcpClientTransport.TcpResponse fb = m.get("fb");
                    if (fb != null && fb.success && fb.data instanceof List<?> fbl) {
                        allFeedbacks = (List<Map<String, Object>>) fbl;
                        renderFeedbacksFiltered();
                    }
                    TcpClientTransport.TcpResponse sy = m.get("sy");
                    if (sy != null && sy.success && sy.data instanceof Map<?, ?> sym) {
                        lastSystemData = (Map<String, Object>) sym;
                        renderSystemTab(lastSystemData);
                    }
                } catch (Exception ex) {
                    lblStats.setForeground(Theme.EXPENSE_DARK);
                    lblStats.setText("Lỗi kết nối TCP: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void showBlockedMessage(String msg) {
        for (JPanel p : List.of(dashPanel, userListPanel, catListPanel, currListPanel, fbListPanel, sysListPanel)) {
            p.removeAll();
            p.add(emptyNote(msg));
            p.revalidate();
            p.repaint();
        }
    }

    // ==================== 1. DASHBOARD – TỔNG QUAN HỆ THỐNG ====================

    @SuppressWarnings("unchecked")
    private void renderDashboard(Map<String, Object> d) {
        dashPanel.removeAll();

        long totalUsers = Theme.num(d.get("totalUsers"));
        long activeUsers = Theme.num(d.get("activeUsers"));
        long lockedUsers = Theme.num(d.get("lockedUsers")) + Theme.num(d.get("disabledUsers"));
        long totalWallets = Theme.num(d.get("totalWallets"));
        long totalTx = Theme.num(d.get("totalTransactions"));
        long openFb = Theme.num(d.get("openFeedbacks"));
        int activePct = totalUsers > 0 ? (int) Math.round((activeUsers * 100.0) / totalUsers) : 0;

        List<Map<String, Object>> monthly = d.get("monthlyRegistrations") instanceof List<?> ml
                ? (List<Map<String, Object>>) ml : List.of();
        long recent6m = 0;
        for (Map<String, Object> mr : monthly) recent6m += Theme.num(mr.get("count"));

        // 1. Hero Summary Card (Gradient Blue Fintech Pro)
        JPanel hero = new JPanel(new BorderLayout(0, 10)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                GradientPaint gp = new GradientPaint(0, 0, Color.decode("#007AFF"), w, h, Color.decode("#5856D6"));
                g2.setPaint(gp);
                g2.fill(new RoundRectangle2D.Double(0, 0, w, h, 22, 22));
                g2.setColor(new Color(255, 255, 255, 26));
                g2.fillOval(w - 92, -32, 130, 130);
                g2.fillOval(w - 46, h - 48, 86, 86);
                g2.dispose();
            }
        };
        hero.setOpaque(false);
        hero.setBorder(new EmptyBorder(12, 16, 12, 16));
        hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 122));

        JPanel heroTop = new JPanel(new BorderLayout(8, 0));
        heroTop.setOpaque(false);
        JLabel hKicker = new JLabel("TỔNG QUAN NGƯỜI DÙNG HỆ THỐNG");
        hKicker.setFont(new Font("Segoe UI", Font.BOLD, 10));
        hKicker.setForeground(new Color(219, 234, 254));
        Theme.RoundButton fbPill = new Theme.RoundButton(
                openFb > 0 ? (openFb + " Phản hồi chờ") : "0 Phản hồi mới",
                12, new Color(255, 255, 255, 42), Color.WHITE, null);
        fbPill.setFont(new Font("Segoe UI", Font.BOLD, 11));
        fbPill.setBorder(new EmptyBorder(3, 9, 3, 9));
        fbPill.addActionListener(e -> switchSub("FB"));
        heroTop.add(hKicker, BorderLayout.WEST);
        heroTop.add(fbPill, BorderLayout.EAST);

        JPanel heroMid = new JPanel(new BorderLayout(8, 2));
        heroMid.setOpaque(false);
        JLabel hBig = new JLabel(totalUsers + " Người dùng");
        hBig.setFont(new Font("Segoe UI", Font.BOLD, 24));
        hBig.setForeground(Color.WHITE);
        JLabel hPct = new JLabel(activePct + "% Hoạt động");
        hPct.setFont(new Font("Segoe UI", Font.BOLD, 12));
        hPct.setForeground(Color.decode("#BBF7D0"));
        heroMid.add(hBig, BorderLayout.WEST);
        heroMid.add(hPct, BorderLayout.EAST);

        JPanel heroFoot = new JPanel();
        heroFoot.setOpaque(false);
        heroFoot.setLayout(new BoxLayout(heroFoot, BoxLayout.Y_AXIS));
        JPanel track = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g2.setColor(new Color(255, 255, 255, 55));
                g2.fillRoundRect(0, 0, w, h, h, h);
                int fw = totalUsers > 0 ? Math.max(8, (int) Math.round(w * (activeUsers * 1.0 / totalUsers))) : 0;
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(0, 0, fw, h, h, h);
                g2.dispose();
            }
        };
        track.setOpaque(false);
        track.setPreferredSize(new Dimension(0, 6));
        track.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));

        JLabel hSub = new JLabel("Hoạt động: " + activeUsers + " · Khóa/Vô hiệu: " + lockedUsers + " (Không tính TK Admin)");
        hSub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        hSub.setForeground(new Color(226, 238, 255));
        heroFoot.add(track);
        heroFoot.add(Box.createVerticalStrut(6));
        heroFoot.add(hSub);

        hero.add(heroTop, BorderLayout.NORTH);
        hero.add(heroMid, BorderLayout.CENTER);
        hero.add(heroFoot, BorderLayout.SOUTH);
        dashPanel.add(hero);
        dashPanel.add(Box.createVerticalStrut(8));

        // 2. Bento 2x2 KPI Grid with crisp Vector Icons
        JPanel grid = new JPanel(new GridLayout(2, 2, 8, 8));
        grid.setOpaque(false);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 158));
        grid.add(kpiCard("Đang hoạt động", String.valueOf(activeUsers), "Tài khoản khả dụng", Theme.INCOME_DARK, Theme.INCOME_BG, Theme.IconKind.USERS));
        grid.add(kpiCard("Bị khóa / Vô hiệu", String.valueOf(lockedUsers), "Cần rà soát bảo mật", Theme.EXPENSE_DARK, Theme.EXPENSE_BG, Theme.IconKind.LOCK));
        grid.add(kpiCard("Tổng số ví", String.valueOf(totalWallets), "Ví tiền người dùng", Theme.PRIMARY_DEEP, Theme.PRIMARY_TINT, Theme.IconKind.WALLETS));
        grid.add(kpiCard("Tổng giao dịch", String.valueOf(totalTx), "Chỉ thống kê số lượng", Color.decode("#7C3AED"), Color.decode("#EDE9FE"), Theme.IconKind.TRANSACTIONS));
        dashPanel.add(grid);
        dashPanel.add(Box.createVerticalStrut(8));

        // 3. Pro Vertical Column Chart Card
        Theme.RoundPanel chartCard = Theme.whiteCard(20, 12, 14);
        chartCard.setLayout(new BorderLayout(0, 6));
        chartCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 218));

        JPanel chartHead = new JPanel(new BorderLayout(8, 0));
        chartHead.setOpaque(false);
        JPanel chLeft = new JPanel();
        chLeft.setOpaque(false);
        chLeft.setLayout(new BoxLayout(chLeft, BoxLayout.Y_AXIS));
        JLabel cTitle = new JLabel("Người dùng đăng ký theo tháng");
        cTitle.setFont(Theme.FONT_SECTION);
        cTitle.setForeground(Theme.TEXT_MAIN);
        JLabel cSub = new JLabel("Biểu đồ cột · 6 tháng gần nhất");
        cSub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        cSub.setForeground(Theme.TEXT_MUTED);
        chLeft.add(cTitle);
        chLeft.add(cSub);

        Theme.RoundPanel growthPill = new Theme.RoundPanel(new BorderLayout(), 10, Theme.PRIMARY_TINT, null);
        growthPill.setBorder(new EmptyBorder(4, 9, 4, 9));
        JLabel gLbl = new JLabel("+" + recent6m + " TK");
        gLbl.setFont(Theme.FONT_TINY);
        gLbl.setForeground(Theme.PRIMARY_DEEP);
        growthPill.add(gLbl, BorderLayout.CENTER);
        JPanel gpWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 2));
        gpWrap.setOpaque(false);
        gpWrap.add(growthPill);

        chartHead.add(chLeft, BorderLayout.CENTER);
        chartHead.add(gpWrap, BorderLayout.EAST);
        chartCard.add(chartHead, BorderLayout.NORTH);
        chartCard.add(new MonthlyBarChart(monthly), BorderLayout.CENTER);
        dashPanel.add(chartCard);
        dashPanel.add(Box.createVerticalStrut(10));

        // 4. Connected Regular User Sessions (never show @admin or GUEST)
        List<Map<String, Object>> rawConns = d.get("connections") instanceof List<?> cl
                ? (List<Map<String, Object>>) cl : List.of();
        List<Map<String, Object>> userConns = new ArrayList<>();
        for (Map<String, Object> c : rawConns) {
            String r = Theme.str(c.get("role"));
            if ("USER".equalsIgnoreCase(r)) userConns.add(c);
        }

        Theme.RoundPanel tcpCard = Theme.whiteCard(18, 12, 14);
        tcpCard.setLayout(new BorderLayout(0, 6));
        tcpCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        JLabel tHead = new JLabel("Người dùng đang giữ phiên Socket (" + userConns.size() + ")");
        tHead.setFont(Theme.FONT_BOLD);
        tHead.setForeground(Theme.TEXT_MAIN);
        tcpCard.add(tHead, BorderLayout.NORTH);

        JPanel cStack = stackPanel();
        if (userConns.isEmpty()) {
            cStack.add(emptyNote("Hiện chưa có người dùng (USER) nào đang mở kết nối."));
        } else {
            int limit = Math.min(userConns.size(), 5);
            for (int i = 0; i < limit; i++) {
                Map<String, Object> c = userConns.get(i);
                JPanel row = new JPanel(new BorderLayout(6, 0));
                row.setOpaque(false);
                row.setBorder(new EmptyBorder(4, 0, 4, 0));
                JLabel l = new JLabel("@" + Theme.str(c.get("username")) + " · " + Theme.str(c.get("lastEndpoint")));
                l.setFont(Theme.FONT_SMALL);
                l.setForeground(Theme.TEXT_SUB);
                JLabel st = new JLabel(Theme.str(c.get("state")));
                st.setFont(Theme.FONT_TINY);
                st.setForeground("ONLINE".equals(c.get("state")) ? Theme.INCOME_DARK : Theme.WARN);
                row.add(l, BorderLayout.CENTER);
                row.add(st, BorderLayout.EAST);
                cStack.add(row);
            }
        }
        tcpCard.add(cStack, BorderLayout.CENTER);
        dashPanel.add(tcpCard);

        dashPanel.revalidate();
        dashPanel.repaint();
    }

    private Theme.RoundPanel kpiCard(String label, String val, String sub, Color accent, Color pillBg, Theme.IconKind kind) {
        Theme.RoundPanel card = Theme.whiteCard(18, 10, 12);
        card.setLayout(new BorderLayout(0, 4));

        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.setOpaque(false);
        JLabel l1 = new JLabel(label);
        l1.setFont(Theme.FONT_TINY);
        l1.setForeground(Theme.TEXT_SUB);
        JLabel ic = new JLabel(Theme.circleBadgeIcon(kind, pillBg, accent, 26));
        top.add(l1, BorderLayout.CENTER);
        top.add(ic, BorderLayout.EAST);

        JLabel l2 = new JLabel(val);
        l2.setFont(new Font("Segoe UI", Font.BOLD, 24));
        l2.setForeground(Theme.TEXT_MAIN);

        JLabel l3 = new JLabel(sub);
        l3.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l3.setForeground(Theme.TEXT_MUTED);

        card.add(top, BorderLayout.NORTH);
        card.add(l2, BorderLayout.CENTER);
        card.add(l3, BorderLayout.SOUTH);
        return card;
    }

    private static class MonthlyBarChart extends JPanel {
        private final List<Map<String, Object>> data;
        private int hoverIdx = -1;

        MonthlyBarChart(List<Map<String, Object>> data) {
            this.data = data != null ? data : List.of();
            setOpaque(false);
            setPreferredSize(new Dimension(350, 152));
            addMouseMotionListener(new MouseMotionAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int idx = hitTest(e.getX(), e.getY());
                    if (idx != hoverIdx) {
                        hoverIdx = idx;
                        repaint();
                    }
                }
            });
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseExited(MouseEvent e) {
                    if (hoverIdx != -1) {
                        hoverIdx = -1;
                        repaint();
                    }
                }
            });
        }

        private int hitTest(int mx, int my) {
            if (data.isEmpty()) return -1;
            int padL = 28, padR = 8, padT = 26, padB = 26;
            int chartW = Math.max(40, getWidth() - padL - padR);
            int chartH = Math.max(40, getHeight() - padT - padB);
            if (my < padT || my > padT + chartH + 20) return -1;
            int n = data.size();
            int slotW = chartW / Math.max(1, n);
            int idx = (mx - padL) / Math.max(1, slotW);
            return (idx >= 0 && idx < n && mx >= padL) ? idx : -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            if (data.isEmpty()) {
                g2.setColor(Theme.TEXT_MUTED);
                g2.setFont(Theme.FONT_SMALL);
                g2.drawString("Chưa có dữ liệu đăng ký theo tháng", 12, h / 2);
                g2.dispose();
                return;
            }
            long rawMax = 1;
            for (Map<String, Object> m : data) {
                long c = Theme.num(m.get("count"));
                if (c > rawMax) rawMax = c;
            }
            long axisMax = Math.max(2, ((rawMax + 1) / 2) * 2);

            int n = data.size();
            int padL = 28, padR = 8, padT = 26, padB = 26;
            int chartW = Math.max(40, w - padL - padR);
            int chartH = Math.max(40, h - padT - padB);
            int slotW = chartW / Math.max(1, n);
            int barW = Math.min(30, Math.max(18, slotW - 16));

            // Horizontal dashed gridlines + Y-axis labels
            Stroke dashed = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 4f, new float[]{4f, 4f}, 0f);
            g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            for (int step = 0; step <= 2; step++) {
                int gy = padT + chartH - (int) Math.round((step / 2.0) * chartH);
                g2.setColor(step == 0 ? Theme.BORDER : Color.decode("#E2E8F0"));
                g2.setStroke(step == 0 ? new BasicStroke(1.2f) : dashed);
                g2.drawLine(padL, gy, w - padR, gy);

                long valLbl = (axisMax * step) / 2;
                g2.setColor(Theme.TEXT_MUTED);
                String yStr = String.valueOf(valLbl);
                FontMetrics yfm = g2.getFontMetrics();
                g2.drawString(yStr, padL - 6 - yfm.stringWidth(yStr), gy + 4);
            }
            g2.setStroke(new BasicStroke(1f));

            FontMetrics fm = g2.getFontMetrics(Theme.FONT_TINY);
            for (int i = 0; i < n; i++) {
                Map<String, Object> m = data.get(i);
                long cnt = Theme.num(m.get("count"));
                String lbl = Theme.str(m.get("month"));
                boolean hovered = (i == hoverIdx);
                boolean isLast = (i == n - 1);

                int x = padL + i * slotW + (slotW - barW) / 2;

                // Soft track column background so 0-months stay visually balanced
                g2.setColor(hovered ? Color.decode("#E2EEFA") : Color.decode("#F4F8FD"));
                Area trackBg = new Area(new RoundRectangle2D.Double(x, padT, barW, chartH, 10, 10));
                trackBg.add(new Area(new Rectangle(x, padT + chartH - 6, barW, 6)));
                g2.fill(trackBg);

                if (cnt > 0) {
                    int bh = Math.max(12, (int) Math.round((cnt * 1.0 / axisMax) * chartH));
                    int y = padT + chartH - bh;
                    GradientPaint gp = hovered
                            ? new GradientPaint(x, y, Color.decode("#005FCC"), x, padT + chartH, Color.decode("#007AFF"))
                            : (isLast
                                ? new GradientPaint(x, y, Color.decode("#007AFF"), x, padT + chartH, Color.decode("#5AC8FA"))
                                : new GradientPaint(x, y, Color.decode("#5AC8FA"), x, padT + chartH, Color.decode("#A8DBFF")));
                    g2.setPaint(gp);
                    Area barShape = new Area(new RoundRectangle2D.Double(x, y, barW, bh, 10, 10));
                    barShape.add(new Area(new Rectangle(x, y + Math.min(8, bh / 2), barW, Math.max(1, bh - Math.min(8, bh / 2)))));
                    g2.fill(barShape);

                    g2.setFont(Theme.FONT_TINY);
                    g2.setColor(hovered ? Color.decode("#1E40AF") : Theme.TEXT_MAIN);
                    String numStr = String.valueOf(cnt);
                    g2.drawString(numStr, x + (barW - fm.stringWidth(numStr)) / 2, Math.max(14, y - 5));
                } else {
                    g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                    g2.setColor(Theme.TEXT_MUTED);
                    g2.drawString("0", x + (barW - fm.stringWidth("0")) / 2, padT + chartH - 5);
                }

                g2.setFont(isLast || hovered ? Theme.FONT_TINY : new Font("Segoe UI", Font.PLAIN, 11));
                g2.setColor(hovered || isLast ? Theme.PRIMARY_DEEP : Theme.TEXT_SUB);
                FontMetrics lfm = g2.getFontMetrics();
                g2.drawString(lbl, x + (barW - lfm.stringWidth(lbl)) / 2, padT + chartH + 17);
            }

            // Hover tooltip
            if (hoverIdx >= 0 && hoverIdx < n) {
                Map<String, Object> hm = data.get(hoverIdx);
                String tip = "Tháng " + Theme.str(hm.get("month")) + ": " + Theme.num(hm.get("count")) + " người dùng mới";
                g2.setFont(Theme.FONT_TINY);
                FontMetrics tfm = g2.getFontMetrics();
                int tw = tfm.stringWidth(tip) + 16;
                int tx = Math.max(padL, Math.min(w - tw - 4, padL + hoverIdx * slotW + slotW / 2 - tw / 2));
                g2.setColor(Theme.TEXT_MAIN);
                g2.fill(new RoundRectangle2D.Double(tx, 2, tw, 20, 10, 10));
                g2.setColor(Color.WHITE);
                g2.drawString(tip, tx + 8, 16);
            }
            g2.dispose();
        }
    }

    // ==================== 2. USER MANAGEMENT – QUẢN LÝ NGƯỜI DÙNG ====================

    private void renderUsersFiltered() {
        userListPanel.removeAll();
        String q = txtUserSearch != null ? txtUserSearch.getText().trim().toLowerCase(Locale.ROOT) : "";
        int shown = 0;
        for (Map<String, Object> u : allUsers) {
            String uname = Theme.str(u.get("username"));
            String full = Theme.str(u.get("fullName"));
            String email = Theme.str(u.get("email"));
            String role = Theme.str(u.get("role"));
            String status = Theme.str(u.get("status"));

            if ("ADMIN".equalsIgnoreCase(role)) continue;
            if ("ACTIVE".equals(userFilter) && !"ACTIVE".equalsIgnoreCase(status)) continue;
            if ("LOCKED".equals(userFilter) && !"LOCKED".equalsIgnoreCase(status)) continue;
            if ("DISABLED".equals(userFilter) && !"DISABLED".equalsIgnoreCase(status)) continue;
            if (!q.isEmpty() && !uname.toLowerCase(Locale.ROOT).contains(q)
                    && !full.toLowerCase(Locale.ROOT).contains(q)
                    && !email.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            shown++;
            userListPanel.add(buildUserCard(u));
            userListPanel.add(Box.createVerticalStrut(8));
        }
        if (shown == 0) {
            userListPanel.add(emptyNote("Không có tài khoản nào khớp bộ lọc."));
        }
        userListPanel.revalidate();
        userListPanel.repaint();
    }

    private Theme.RoundPanel buildUserCard(Map<String, Object> u) {
        Theme.RoundPanel card = Theme.whiteCard(18, 10, 12);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 128));
        card.setLayout(new BorderLayout(0, 8));

        String uname = Theme.str(u.get("username"));
        String full = Theme.str(u.get("fullName"));
        String email = Theme.str(u.get("email"));
        String role = Theme.str(u.get("role"));
        String status = Theme.str(u.get("status"));
        String createdAt = Theme.str(u.get("createdAt"));
        boolean online = Boolean.TRUE.equals(u.get("online"));
        long uid = Theme.num(u.get("id"));

        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        JLabel ava = new JLabel(Theme.circularAvatar(Theme.str(u.get("avatarUrl")), uname, 40));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel t1 = new JLabel((full.isBlank() ? uname : full) + " (@" + uname + ")");
        t1.setFont(Theme.FONT_BOLD);
        t1.setForeground(Theme.TEXT_MAIN);

        JLabel t2 = new JLabel((email.isBlank() ? "Chưa có email" : email) + " · ĐK: " + (createdAt.isBlank() ? "--" : createdAt));
        t2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        t2.setForeground(Theme.TEXT_SUB);

        boolean active = "ACTIVE".equalsIgnoreCase(status);
        boolean disabled = "DISABLED".equalsIgnoreCase(status);
        String statusText = disabled ? "Vô hiệu" : (active ? "Hoạt động" : "Đã khóa");
        String onlineText = online ? " · ONLINE" : "";
        JLabel t3 = new JLabel(role + " · " + statusText + onlineText + " · " + u.get("walletCount") + " ví / " + u.get("txCount") + " GD");
        t3.setFont(Theme.FONT_TINY);
        t3.setForeground(active ? Theme.INCOME_DARK : (disabled ? Theme.TEXT_MUTED : Theme.EXPENSE));

        info.add(t1);
        info.add(t2);
        info.add(t3);
        Theme.RoundButton bHist = miniBtn("Nhật ký", Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP);
        bHist.setBorder(new EmptyBorder(4, 8, 4, 8));
        bHist.addActionListener(e -> openUserActivitySheet(uid, uname));
        JPanel histWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        histWrap.setOpaque(false);
        histWrap.add(bHist);

        head.add(ava, BorderLayout.WEST);
        head.add(info, BorderLayout.CENTER);
        head.add(histWrap, BorderLayout.EAST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        btns.setOpaque(false);
        if (!"admin".equalsIgnoreCase(uname)) {
            Theme.RoundButton bLock = miniBtn(active ? "Khóa" : "Mở khóa",
                    active ? Theme.EXPENSE_BG : Theme.INCOME_BG,
                    active ? Theme.EXPENSE : Theme.INCOME_DARK);
            bLock.addActionListener(e -> sendAdminCmd("ADMIN_UPDATE_USER",
                    Map.of("userId", uid, "status", active ? "LOCKED" : "ACTIVE")));

            Theme.RoundButton bDis = miniBtn(disabled ? "Kích hoạt" : "Vô hiệu",
                    disabled ? Theme.INCOME_BG : Theme.SURFACE_SOFT,
                    disabled ? Theme.INCOME_DARK : Theme.TEXT_SUB);
            bDis.addActionListener(e -> sendAdminCmd("ADMIN_UPDATE_USER",
                    Map.of("userId", uid, "status", disabled ? "ACTIVE" : "DISABLED")));

            Theme.RoundButton bRole = miniBtn("Cấp Admin",
                    Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP);
            bRole.addActionListener(e -> {
                if (RootSheetDialog.showConfirmSheet(this, "Cấp quyền Admin cho @" + uname + "?",
                        "Sau khi nâng quyền thành Quản trị viên, tài khoản này sẽ tách khỏi danh sách Người dùng thường.",
                        "Cấp quyền Admin", Theme.PRIMARY_DEEP)) {
                    sendAdminCmd("ADMIN_UPDATE_USER", Map.of("userId", uid, "role", "ADMIN"));
                }
            });

            Theme.RoundButton bDel = miniBtn("Xóa", Theme.EXPENSE_BG, Theme.EXPENSE_DARK);
            bDel.addActionListener(e -> {
                if (RootSheetDialog.showConfirmSheet(this, "Xóa tài khoản @" + uname + "?",
                        "Xóa vĩnh viễn tài khoản và toàn bộ ví, giao dịch liên quan.", "Xóa ngay", Theme.EXPENSE)) {
                    sendAdminCmd("ADMIN_DELETE_USER", Map.of("userId", uid));
                }
            });

            btns.add(bLock);
            btns.add(bDis);
            btns.add(bRole);
            btns.add(bDel);
        }
        Theme.RoundButton bNotif = miniBtn("Thông báo", Theme.PRIMARY_TINT, Theme.PRIMARY_DEEP);
        bNotif.addActionListener(e -> notifyUserDialog(uid, uname));
        btns.add(bNotif);

        card.add(head, BorderLayout.CENTER);
        card.add(btns, BorderLayout.SOUTH);
        return card;
    }

    // ==================== 3. CATEGORY MANAGEMENT – QUẢN LÝ DANH MỤC ====================

    private void renderCategories(List<Map<String, Object>> list) {
        catListPanel.removeAll();
        List<Map<String, Object>> expenses = new ArrayList<>();
        List<Map<String, Object>> incomes = new ArrayList<>();
        if (list != null) {
            for (Map<String, Object> c : list) {
                if ("INCOME".equalsIgnoreCase(Theme.str(c.get("type")))) incomes.add(c);
                else expenses.add(c);
            }
        }
        int shown = 0;
        if ("ALL".equals(catFilter) || "EXPENSE".equals(catFilter)) {
            if (!expenses.isEmpty()) {
                catListPanel.add(catGroupHeader("CHI TIÊU (EXPENSE)", expenses.size(), Theme.EXPENSE_DARK, Theme.EXPENSE_BG));
                catListPanel.add(Box.createVerticalStrut(6));
                for (Map<String, Object> c : expenses) {
                    catListPanel.add(buildCategoryCard(c));
                    catListPanel.add(Box.createVerticalStrut(7));
                    shown++;
                }
            }
        }
        if ("ALL".equals(catFilter) || "INCOME".equals(catFilter)) {
            if (!incomes.isEmpty()) {
                if (shown > 0) catListPanel.add(Box.createVerticalStrut(4));
                catListPanel.add(catGroupHeader("THU NHẬP (INCOME)", incomes.size(), Theme.INCOME_DARK, Theme.INCOME_BG));
                catListPanel.add(Box.createVerticalStrut(6));
                for (Map<String, Object> c : incomes) {
                    catListPanel.add(buildCategoryCard(c));
                    catListPanel.add(Box.createVerticalStrut(7));
                    shown++;
                }
            }
        }
        if (shown == 0) {
            catListPanel.add(emptyNote("Không có danh mục nào trong nhóm này."));
        }
        catListPanel.revalidate();
        catListPanel.repaint();
    }

    private JPanel catGroupHeader(String title, int count, Color accent, Color pillBg) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        row.setBorder(new EmptyBorder(2, 2, 2, 2));
        JLabel lTitle = new JLabel("● " + title);
        lTitle.setFont(Theme.FONT_TINY);
        lTitle.setForeground(accent);
        Theme.RoundPanel pill = new Theme.RoundPanel(new BorderLayout(), 10, pillBg, null);
        pill.setBorder(new EmptyBorder(2, 8, 2, 8));
        JLabel lCnt = new JLabel(count + " mục");
        lCnt.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lCnt.setForeground(accent);
        pill.add(lCnt, BorderLayout.CENTER);
        row.add(lTitle, BorderLayout.WEST);
        row.add(pill, BorderLayout.EAST);
        return row;
    }

    private Theme.RoundPanel buildCategoryCard(Map<String, Object> c) {
        long cid = Theme.num(c.get("id"));
        String name = Theme.str(c.get("name"));
        String type = Theme.str(c.get("type"));
        String iconKey = Theme.str(c.get("iconKey"));
        boolean sys = Boolean.TRUE.equals(c.get("system"));
        boolean enabled = !Boolean.FALSE.equals(c.get("enabled"));

        Theme.RoundPanel card = Theme.whiteCard(16, 8, 12);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        card.setLayout(new BorderLayout(0, 6));

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        Color col = Theme.safeColor(Theme.str(c.get("colorHex")), Theme.PRIMARY);
        boolean isInc = "INCOME".equalsIgnoreCase(type);
        JLabel dot = new JLabel(Theme.circleBadgeIcon(iconFromKey(iconKey), Theme.SURFACE_SOFT, col, 34));
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new BorderLayout(6, 0));
        titleRow.setOpaque(false);
        JLabel l1 = new JLabel(name + (enabled ? "" : " (Đang ẩn)"));
        l1.setFont(Theme.FONT_BOLD);
        l1.setForeground(enabled ? Theme.TEXT_MAIN : Theme.TEXT_MUTED);

        Theme.RoundPanel typePill = new Theme.RoundPanel(new BorderLayout(), 9,
                isInc ? Theme.INCOME_BG : Theme.EXPENSE_BG, null);
        typePill.setBorder(new EmptyBorder(2, 7, 2, 7));
        JLabel lType = new JLabel(isInc ? "Thu nhập" : "Chi tiêu");
        lType.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lType.setForeground(isInc ? Theme.INCOME_DARK : Theme.EXPENSE_DARK);
        typePill.add(lType, BorderLayout.CENTER);
        titleRow.add(l1, BorderLayout.CENTER);
        titleRow.add(typePill, BorderLayout.EAST);

        JPanel subRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        subRow.setOpaque(false);
        JPanel colorDot = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(col);
                g2.fillOval(0, 2, 10, 10);
                g2.dispose();
            }
        };
        colorDot.setOpaque(false);
        colorDot.setPreferredSize(new Dimension(11, 14));
        JLabel l2 = new JLabel((sys ? "Mặc định hệ thống" : "Cá nhân") + " · " + colorLabel(Theme.str(c.get("colorHex"))));
        l2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l2.setForeground(Theme.TEXT_SUB);
        subRow.add(colorDot);
        subRow.add(l2);

        mid.add(titleRow);
        mid.add(Box.createVerticalStrut(2));
        mid.add(subRow);
        top.add(dot, BorderLayout.WEST);
        top.add(mid, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        actions.setOpaque(false);
        Theme.RoundButton bEdit = miniBtn("Sửa", Theme.PRIMARY_TINT, Theme.PRIMARY_DEEP);
        bEdit.addActionListener(e -> openCategoryDialog(c));

        Theme.RoundButton bSys = miniBtn(sys ? "Tắt mặc định" : "Bật mặc định",
                sys ? Theme.INCOME_BG : Theme.SURFACE_SOFT,
                sys ? Theme.INCOME_DARK : Theme.TEXT_SUB);
        bSys.addActionListener(e -> sendAdminCmd("ADMIN_SAVE_CATEGORY",
                Map.of("id", cid, "system", !sys)));

        Theme.RoundButton bVis = miniBtn(enabled ? "Ẩn" : "Hiện",
                enabled ? Theme.WARN_BG : Theme.INCOME_BG,
                enabled ? Theme.WARN : Theme.INCOME_DARK);
        bVis.addActionListener(e -> sendAdminCmd("ADMIN_SAVE_CATEGORY",
                Map.of("id", cid, "enabled", !enabled)));

        Theme.RoundButton bDel = miniBtn("Xóa", Theme.EXPENSE_BG, Theme.EXPENSE_DARK);
        bDel.addActionListener(e -> {
            if (RootSheetDialog.showConfirmSheet(this, "Xóa danh mục \"" + name + "\"?",
                    "Nếu danh mục đang dùng ở giao dịch, hãy chọn Ẩn thay vì xóa.", "Xóa", Theme.EXPENSE)) {
                sendAdminCmd("DELETE_CATEGORY", Map.of("categoryId", cid));
            }
        });

        actions.add(bEdit);
        actions.add(bSys);
        actions.add(bVis);
        actions.add(bDel);

        card.add(top, BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private void openCategoryDialog(Map<String, Object> existing) {
        boolean edit = existing != null;
        final String[] selType = {
                edit && "INCOME".equalsIgnoreCase(Theme.str(existing.get("type"))) ? "INCOME"
                        : (!edit && "INCOME".equals(catFilter) ? "INCOME" : "EXPENSE")
        };
        final String[] selColorHex = {
                edit && Theme.str(existing.get("colorHex")).matches("#[0-9a-fA-F]{6}")
                        ? Theme.str(existing.get("colorHex")).toUpperCase(Locale.ROOT)
                        : ("INCOME".equals(selType[0]) ? "#10B981" : "#3B82F6")
        };

        Theme.RoundTextField txtName = new Theme.RoundTextField(edit ? Theme.str(existing.get("name")) : "", "VD: Ăn uống, Lương, Thưởng");

        // Live preview card inside dialog
        JLabel prevDot = new JLabel();
        JLabel prevTitle = new JLabel(edit ? Theme.str(existing.get("name")) : "Danh mục mới");
        prevTitle.setFont(Theme.FONT_BOLD);
        prevTitle.setForeground(Theme.TEXT_MAIN);
        JLabel prevSub = new JLabel();
        prevSub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        prevSub.setForeground(Theme.TEXT_SUB);

        JComboBox<String> cbIcon = new Theme.ProComboBox<>(
                Arrays.stream(ICON_ITEMS).map(a -> a[0]).toArray(String[]::new), false);
        cbIcon.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setBorder(new EmptyBorder(5, 8, 5, 8));
                row.setBackground(isSelected ? Theme.SURFACE_SOFT : Color.WHITE);
                String k = value != null ? String.valueOf(value) : "tag";
                Color c = Theme.safeColor(selColorHex[0], Theme.PRIMARY_DEEP);
                JLabel ic = new JLabel(Theme.circleBadgeIcon(iconFromKey(k), Theme.SURFACE_SOFT, c, 22));
                JLabel lbl = new JLabel(iconDisplayLabel(k));
                lbl.setFont(Theme.FONT_BODY);
                lbl.setForeground(Theme.TEXT_MAIN);
                row.add(ic, BorderLayout.WEST);
                row.add(lbl, BorderLayout.CENTER);
                return row;
            }
        });
        if (edit) cbIcon.setSelectedItem(Theme.str(existing.get("iconKey")));

        Runnable updatePreview = () -> {
            Color c = Theme.safeColor(selColorHex[0], Theme.PRIMARY_DEEP);
            String k = String.valueOf(cbIcon.getSelectedItem());
            prevDot.setIcon(Theme.circleBadgeIcon(iconFromKey(k), Theme.SURFACE_SOFT, c, 36));
            String nm = txtName.getText().trim();
            prevTitle.setText(nm.isEmpty() ? "Xem trước danh mục" : nm);
            prevSub.setText(("INCOME".equals(selType[0]) ? "Thu nhập" : "Chi tiêu") + " · Màu: " + colorLabel(selColorHex[0]));
        };
        txtName.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updatePreview.run(); }
            @Override public void removeUpdate(DocumentEvent e) { updatePreview.run(); }
            @Override public void changedUpdate(DocumentEvent e) { updatePreview.run(); }
        });
        cbIcon.addActionListener(e -> updatePreview.run());

        Theme.RoundPanel previewCard = Theme.whiteCard(14, 8, 10);
        previewCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        previewCard.setLayout(new BorderLayout(10, 0));
        JPanel prevMid = new JPanel();
        prevMid.setOpaque(false);
        prevMid.setLayout(new BoxLayout(prevMid, BoxLayout.Y_AXIS));
        prevMid.add(prevTitle);
        prevMid.add(prevSub);
        previewCard.add(prevDot, BorderLayout.WEST);
        previewCard.add(prevMid, BorderLayout.CENTER);

        // Toggle buttons for Expense vs Income
        JPanel typeRow = new JPanel(new GridLayout(1, 2, 8, 0));
        typeRow.setOpaque(false);
        typeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        Theme.RoundButton btnExp = miniBtn("Chi tiêu (Chi)", Theme.EXPENSE_BG, Theme.EXPENSE_DARK);
        Theme.RoundButton btnInc = miniBtn("Thu nhập (Thu)", Theme.SURFACE_SOFT, Theme.TEXT_SUB);
        Runnable syncTypeBtns = () -> {
            boolean isExp = "EXPENSE".equals(selType[0]);
            btnExp.setStyle(isExp ? Theme.EXPENSE : Theme.SURFACE_SOFT, isExp ? Color.WHITE : Theme.TEXT_SUB, isExp ? null : Theme.BORDER);
            btnInc.setStyle(!isExp ? Theme.INCOME : Theme.SURFACE_SOFT, !isExp ? Color.WHITE : Theme.TEXT_SUB, !isExp ? null : Theme.BORDER);
            updatePreview.run();
        };
        btnExp.addActionListener(e -> { selType[0] = "EXPENSE"; syncTypeBtns.run(); });
        btnInc.addActionListener(e -> { selType[0] = "INCOME"; syncTypeBtns.run(); });
        typeRow.add(btnExp);
        typeRow.add(btnInc);

        // Visual color swatches grid (5x2 colored circles + custom picker)
        JPanel swatchGrid = new JPanel(new GridLayout(2, 5, 8, 8));
        swatchGrid.setOpaque(false);
        swatchGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        List<JButton> swatchBtns = new ArrayList<>();
        Runnable syncSwatches = () -> {
            for (JButton sb : swatchBtns) sb.repaint();
            updatePreview.run();
        };
        for (String[] sw : COLOR_SWATCHES) {
            final String hex = sw[0];
            final Color swCol = Color.decode(hex);
            JButton btn = new JButton() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int w = getWidth(), h = getHeight();
                    int d = Math.min(w, h) - 6;
                    int x = (w - d) / 2, y = (h - d) / 2;
                    boolean selected = hex.equalsIgnoreCase(selColorHex[0]);
                    g2.setColor(swCol);
                    g2.fillOval(x, y, d, d);
                    if (selected) {
                        g2.setColor(Theme.TEXT_MAIN);
                        g2.setStroke(new BasicStroke(2.2f));
                        g2.drawOval(x - 2, y - 2, d + 4, d + 4);
                        g2.setColor(Color.WHITE);
                        g2.setStroke(new BasicStroke(2f));
                        int cx = x + d / 2, cy = y + d / 2;
                        g2.drawLine(cx - 4, cy, cx - 1, cy + 3);
                        g2.drawLine(cx - 1, cy + 3, cx + 5, cy - 3);
                    }
                    g2.dispose();
                }
            };
            btn.setToolTipText(sw[1] + " (" + hex + ")");
            btn.setPreferredSize(new Dimension(34, 34));
            btn.setContentAreaFilled(false);
            btn.setBorderPainted(false);
            btn.setFocusPainted(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.addActionListener(e -> {
                selColorHex[0] = hex;
                syncSwatches.run();
            });
            swatchBtns.add(btn);
            swatchGrid.add(btn);
        }

        Theme.RoundButton btnCustomCol = miniBtn("Tự chọn màu khác...", Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP);
        btnCustomCol.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        btnCustomCol.addActionListener(e -> {
            Color picked = JColorChooser.showDialog(this, "Chọn màu danh mục", Theme.safeColor(selColorHex[0], Theme.PRIMARY_DEEP));
            if (picked != null) {
                selColorHex[0] = String.format("#%02X%02X%02X", picked.getRed(), picked.getGreen(), picked.getBlue());
                syncSwatches.run();
            }
        });

        JCheckBox chkSys = new JCheckBox("Danh mục mặc định hệ thống", !edit || Boolean.TRUE.equals(existing.get("system")));
        chkSys.setOpaque(false);
        chkSys.setFont(Theme.FONT_SMALL);
        JCheckBox chkEn = new JCheckBox("Hiển thị cho người dùng sử dụng", !edit || !Boolean.FALSE.equals(existing.get("enabled")));
        chkEn.setOpaque(false);
        chkEn.setFont(Theme.FONT_SMALL);

        syncTypeBtns.run();
        syncSwatches.run();

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(previewCard);
        p.add(Box.createVerticalStrut(8));
        addSheetField(p, "Loại danh mục", typeRow);
        addSheetField(p, "Tên danh mục", txtName);
        addSheetField(p, "Biểu tượng (Icon)", cbIcon);
        p.add(RootSheetDialog.fieldLabel("Màu sắc hiển thị (chạm để chọn)"));
        p.add(Box.createVerticalStrut(4));
        swatchGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(swatchGrid);
        p.add(Box.createVerticalStrut(4));
        btnCustomCol.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(btnCustomCol);
        p.add(Box.createVerticalStrut(8));
        p.add(chkSys);
        p.add(Box.createVerticalStrut(4));
        p.add(chkEn);

        if (RootSheetDialog.showFormSheet(this,
                edit ? "Chỉnh sửa danh mục" : "Thêm danh mục mới",
                "Chọn Chi tiêu / Thu nhập, biểu tượng & màu sắc trực quan", p, "Lưu danh mục", Theme.PRIMARY_DEEP)) {
            if (txtName.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng nhập tên danh mục");
                return;
            }
            Map<String, Object> body = new LinkedHashMap<>();
            if (edit) body.put("id", Theme.num(existing.get("id")));
            body.put("name", txtName.getText().trim());
            body.put("type", selType[0]);
            body.put("iconKey", String.valueOf(cbIcon.getSelectedItem()));
            body.put("colorHex", selColorHex[0]);
            body.put("system", chkSys.isSelected());
            body.put("enabled", chkEn.isSelected());
            sendAdminCmd("ADMIN_SAVE_CATEGORY", body);
        }
    }

    private String iconDisplayLabel(String k) {
        if (k == null) return "Nhãn chung";
        for (String[] row : ICON_ITEMS) {
            if (row[0].equalsIgnoreCase(k)) return row[1];
        }
        if ("restaurant".equalsIgnoreCase(k)) return "Ăn uống";
        if ("shopping_bag".equalsIgnoreCase(k)) return "Mua sắm";
        if ("bus".equalsIgnoreCase(k)) return "Di chuyển";
        if ("house".equalsIgnoreCase(k)) return "Nhà cửa";
        return k;
    }

    private String colorLabel(String hex) {
        if (hex == null || hex.isBlank()) return "Mặc định";
        for (String[] sw : COLOR_SWATCHES) {
            if (sw[0].equalsIgnoreCase(hex.trim())) return sw[1] + " (" + sw[0] + ")";
        }
        return hex.toUpperCase(Locale.ROOT);
    }

    // ==================== 4. CURRENCY MANAGEMENT – QUẢN LÝ TIỀN TỆ ====================

    private void renderCurrencies(List<Map<String, Object>> list) {
        currListPanel.removeAll();
        if (list == null || list.isEmpty()) {
            currListPanel.add(emptyNote("Chưa có dữ liệu tiền tệ."));
        } else {
            for (Map<String, Object> cu : list) {
                long id = Theme.num(cu.get("id"));
                String code = Theme.str(cu.get("code"));
                String name = Theme.str(cu.get("name"));
                String symbol = Theme.str(cu.get("symbol"));
                String rateStr = String.valueOf(cu.get("exchangeRate"));
                boolean isDef = Boolean.TRUE.equals(cu.get("isDefault"));
                boolean enabled = !Boolean.FALSE.equals(cu.get("enabled"));

                Theme.RoundPanel card = Theme.whiteCard(16, 10, 12);
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
                card.setLayout(new BorderLayout(0, 6));

                JPanel top = new JPanel(new BorderLayout(10, 0));
                top.setOpaque(false);
                JLabel symBadge = new JLabel(symbol.isBlank() ? code : symbol, SwingConstants.CENTER);
                symBadge.setFont(new Font("Segoe UI", Font.BOLD, symbol.length() > 2 ? 12 : 16));
                symBadge.setForeground(Theme.PRIMARY_DEEP);
                symBadge.setPreferredSize(new Dimension(46, 36));
                Theme.RoundPanel badgeWrap = new Theme.RoundPanel(new BorderLayout(), 12, Theme.SURFACE_SOFT, Theme.BORDER);
                badgeWrap.add(symBadge, BorderLayout.CENTER);

                JPanel info = new JPanel();
                info.setOpaque(false);
                info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
                JLabel l1 = new JLabel(code + " - " + name + (isDef ? " [Mặc định]" : ""));
                l1.setFont(Theme.FONT_BOLD);
                l1.setForeground(enabled ? Theme.TEXT_MAIN : Theme.TEXT_MUTED);
                JLabel l2 = new JLabel("Tỷ giá: 1 " + code + " = " + rateStr + " VND · " + (enabled ? "Đang bật" : "Đã tắt"));
                l2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                l2.setForeground(enabled ? Theme.TEXT_SUB : Theme.EXPENSE);
                info.add(l1);
                info.add(l2);
                top.add(badgeWrap, BorderLayout.WEST);
                top.add(info, BorderLayout.CENTER);

                JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
                actions.setOpaque(false);
                Theme.RoundButton bEdit = miniBtn("Sửa", Theme.PRIMARY_TINT, Theme.PRIMARY_DEEP);
                bEdit.addActionListener(e -> openCurrencyDialog(cu));
                actions.add(bEdit);

                if (!isDef) {
                    Theme.RoundButton bDef = miniBtn("Đặt mặc định", Theme.INCOME_BG, Theme.INCOME_DARK);
                    bDef.addActionListener(e -> sendAdminCmd("ADMIN_SAVE_CURRENCY",
                            Map.of("id", id, "isDefault", true, "enabled", true)));
                    actions.add(bDef);

                    Theme.RoundButton bEn = miniBtn(enabled ? "Tắt" : "Bật",
                            enabled ? Theme.WARN_BG : Theme.INCOME_BG,
                            enabled ? Theme.WARN : Theme.INCOME_DARK);
                    bEn.addActionListener(e -> sendAdminCmd("ADMIN_SAVE_CURRENCY",
                            Map.of("id", id, "enabled", !enabled)));
                    actions.add(bEn);
                }

                card.add(top, BorderLayout.CENTER);
                card.add(actions, BorderLayout.SOUTH);
                currListPanel.add(card);
                currListPanel.add(Box.createVerticalStrut(7));
            }
        }
        currListPanel.revalidate();
        currListPanel.repaint();
    }

    private void openCurrencyDialog(Map<String, Object> existing) {
        boolean edit = existing != null;
        Theme.RoundTextField txtCode = new Theme.RoundTextField(edit ? Theme.str(existing.get("code")) : "", "VD: SGD, AUD, VND");
        Theme.RoundTextField txtName = new Theme.RoundTextField(edit ? Theme.str(existing.get("name")) : "", "VD: Đô la Singapore");
        Theme.RoundTextField txtSym = new Theme.RoundTextField(edit ? Theme.str(existing.get("symbol")) : "", "VD: S$, $, €");
        Theme.RoundTextField txtRate = new Theme.RoundTextField(edit ? String.valueOf(existing.get("exchangeRate")) : "1.0", "VD: 25450");
        JCheckBox chkDef = new JCheckBox("Đặt làm tiền tệ mặc định hệ thống", edit && Boolean.TRUE.equals(existing.get("isDefault")));
        chkDef.setOpaque(false);
        chkDef.setFont(Theme.FONT_SMALL);
        JCheckBox chkEn = new JCheckBox("Đang bật sử dụng", !edit || !Boolean.FALSE.equals(existing.get("enabled")));
        chkEn.setOpaque(false);
        chkEn.setFont(Theme.FONT_SMALL);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetField(p, "Mã tiền tệ (ISO)", txtCode);
        addSheetField(p, "Tên tiền tệ", txtName);
        addSheetField(p, "Ký hiệu", txtSym);
        addSheetField(p, "Tỷ giá quy đổi sang VND", txtRate);
        p.add(chkDef);
        p.add(Box.createVerticalStrut(4));
        p.add(chkEn);

        if (RootSheetDialog.showFormSheet(this,
                edit ? "Cập nhật tiền tệ" : "Thêm loại tiền tệ",
                "Thiết lập tỷ giá quy đổi & trạng thái mặc định", p, "Lưu tiền tệ", Theme.PRIMARY_DEEP)) {
            if (txtCode.getText().trim().isEmpty() || txtName.getText().trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Mã và tên tiền tệ không được trống");
                return;
            }
            Map<String, Object> body = new LinkedHashMap<>();
            if (edit) body.put("currencyId", Theme.num(existing.get("id")));
            body.put("code", txtCode.getText().trim().toUpperCase(Locale.ROOT));
            body.put("name", txtName.getText().trim());
            body.put("symbol", txtSym.getText().trim().isEmpty() ? txtCode.getText().trim() : txtSym.getText().trim());
            body.put("exchangeRate", txtRate.getText().trim());
            body.put("isDefault", chkDef.isSelected());
            body.put("enabled", chkDef.isSelected() || chkEn.isSelected());
            sendAdminCmd("ADMIN_SAVE_CURRENCY", body);
        }
    }

    // ==================== 5. FEEDBACK MANAGEMENT – QUẢN LÝ PHẢN HỒI ====================

    private void renderFeedbacksFiltered() {
        fbListPanel.removeAll();
        int shown = 0;
        for (Map<String, Object> fb : allFeedbacks) {
            String status = Theme.str(fb.get("status"));
            if (!"ALL".equals(fbFilter) && !fbFilter.equalsIgnoreCase(status)) continue;
            shown++;

            long id = Theme.num(fb.get("id"));
            String uname = Theme.str(fb.get("username"));
            String category = Theme.str(fb.get("category"));
            long rating = Theme.num(fb.get("rating"));
            String comment = Theme.str(fb.get("comment"));
            String reply = Theme.str(fb.get("adminReply"));
            String createdAt = Theme.str(fb.get("createdAt"));

            Theme.RoundPanel card = Theme.whiteCard(16, 10, 12);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 165));
            card.setLayout(new BorderLayout(0, 6));

            JPanel top = new JPanel(new BorderLayout(6, 0));
            top.setOpaque(false);
            JLabel lUser = new JLabel("@" + uname + " · " + rating + " sao · " + catLabel(category));
            lUser.setFont(Theme.FONT_BOLD);
            lUser.setForeground(Theme.TEXT_MAIN);

            JLabel lStatus = new JLabel(statusLabel(status));
            lStatus.setFont(Theme.FONT_TINY);
            lStatus.setForeground("RESOLVED".equalsIgnoreCase(status) ? Theme.INCOME_DARK
                    : ("IN_PROGRESS".equalsIgnoreCase(status) ? Theme.PRIMARY_DEEP : Theme.WARN));
            top.add(lUser, BorderLayout.CENTER);
            top.add(lStatus, BorderLayout.EAST);

            JPanel body = new JPanel();
            body.setOpaque(false);
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            JLabel lMsg = new JLabel("<html><body style='width:260px'>" + escHtml(comment.isBlank() ? "(Không có nội dung)" : comment) + "</body></html>");
            lMsg.setFont(Theme.FONT_SMALL);
            lMsg.setForeground(Theme.TEXT_MAIN);
            body.add(lMsg);

            if (!reply.isBlank()) {
                JLabel lRep = new JLabel("<html><body style='width:260px'><i>Admin trả lời: " + escHtml(reply) + "</i></body></html>");
                lRep.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                lRep.setForeground(Theme.PRIMARY_DEEP);
                body.add(Box.createVerticalStrut(4));
                body.add(lRep);
            }

            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            JLabel lDate = new JLabel(createdAt);
            lDate.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            lDate.setForeground(Theme.TEXT_MUTED);

            Theme.RoundButton bReply = miniBtn(reply.isBlank() ? "Xử lý & Trả lời" : "Cập nhật trả lời",
                    Theme.PRIMARY_TINT, Theme.PRIMARY_DEEP);
            bReply.addActionListener(e -> openFeedbackDialog(fb, id));

            bottom.add(lDate, BorderLayout.WEST);
            bottom.add(bReply, BorderLayout.EAST);

            card.add(top, BorderLayout.NORTH);
            card.add(body, BorderLayout.CENTER);
            card.add(bottom, BorderLayout.SOUTH);
            fbListPanel.add(card);
            fbListPanel.add(Box.createVerticalStrut(8));
        }
        if (shown == 0) {
            fbListPanel.add(emptyNote("Không có phản hồi nào trong mục này."));
        }
        fbListPanel.revalidate();
        fbListPanel.repaint();
    }

    private void openFeedbackDialog(Map<String, Object> fb, long id) {
        JComboBox<String> cbCat = RootSheetDialog.styledCombo("SUPPORT", "BUG", "FEEDBACK");
        cbCat.setSelectedItem(Theme.str(fb.get("category")).isBlank() ? "SUPPORT" : Theme.str(fb.get("category")));

        JComboBox<String> cbStatus = RootSheetDialog.styledCombo("OPEN", "IN_PROGRESS", "RESOLVED");
        cbStatus.setSelectedItem(Theme.str(fb.get("status")).isBlank() ? "OPEN" : Theme.str(fb.get("status")));

        Theme.RoundTextField txtReply = new Theme.RoundTextField(Theme.str(fb.get("adminReply")), "Nhập phản hồi gửi tới người dùng...");

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel preview = new JLabel("<html><body style='width:270px'><b>@" + escHtml(Theme.str(fb.get("username")))
                + ":</b> " + escHtml(Theme.str(fb.get("comment"))) + "</body></html>");
        preview.setFont(Theme.FONT_SMALL);
        preview.setForeground(Theme.TEXT_SUB);
        p.add(preview);
        p.add(Box.createVerticalStrut(8));
        addSheetField(p, "Phân loại (SUPPORT / BUG / FEEDBACK)", cbCat);
        addSheetField(p, "Trạng thái xử lý", cbStatus);
        addSheetField(p, "Nội dung phản hồi (tự gửi thông báo)", txtReply);

        if (RootSheetDialog.showFormSheet(this, "Xử lý phản hồi #" + id,
                "Cập nhật trạng thái & gửi phản hồi cho người dùng", p, "Lưu & Gửi", Theme.PRIMARY_DEEP)) {
            sendAdminCmd("ADMIN_UPDATE_FEEDBACK", Map.of(
                    "feedbackId", id,
                    "category", String.valueOf(cbCat.getSelectedItem()),
                    "status", String.valueOf(cbStatus.getSelectedItem()),
                    "adminReply", txtReply.getText().trim()
            ));
        }
    }

    // ==================== 6. SYSTEM MANAGEMENT – QUẢN LÝ HỆ THỐNG ====================

    @SuppressWarnings("unchecked")
    private void renderSystemTab(Map<String, Object> sy) {
        sysListPanel.removeAll();

        if ("SETTINGS".equals(sysSubTab)) {
            List<Map<String, Object>> settings = sy.get("settings") instanceof List<?> sl
                    ? (List<Map<String, Object>>) sl : List.of();
            if (settings.isEmpty()) sysListPanel.add(emptyNote("Chưa có cấu hình hệ thống."));
            for (Map<String, Object> s : settings) {
                String key = Theme.str(s.get("key"));
                String val = Theme.str(s.get("value"));
                String desc = Theme.str(s.get("description"));
                Theme.RoundPanel card = Theme.whiteCard(16, 10, 12);
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
                card.setLayout(new BorderLayout(8, 0));

                JPanel mid = new JPanel();
                mid.setOpaque(false);
                mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
                JLabel l1 = new JLabel(desc.isBlank() ? key : desc);
                l1.setFont(Theme.FONT_BOLD);
                l1.setForeground(Theme.TEXT_MAIN);
                JLabel l2 = new JLabel(key + " = " + val);
                l2.setFont(Theme.FONT_SMALL);
                l2.setForeground(Theme.PRIMARY_DEEP);
                mid.add(l1);
                mid.add(l2);

                JComponent action;
                if ("true".equalsIgnoreCase(val) || "false".equalsIgnoreCase(val)) {
                    boolean isOn = "true".equalsIgnoreCase(val);
                    Theme.RoundButton toggle = miniBtn(isOn ? "Đang BẬT" : "Đang TẮT",
                            isOn ? Theme.INCOME_BG : Theme.EXPENSE_BG,
                            isOn ? Theme.INCOME_DARK : Theme.EXPENSE_DARK);
                    toggle.addActionListener(e -> sendAdminCmd("ADMIN_UPDATE_SETTING",
                            Map.of("key", key, "value", String.valueOf(!isOn))));
                    action = toggle;
                } else {
                    Theme.RoundButton editBtn = miniBtn("Sửa", Theme.PRIMARY_TINT, Theme.PRIMARY_DEEP);
                    editBtn.addActionListener(e -> {
                        Theme.RoundTextField tf = new Theme.RoundTextField(val, "Giá trị mới");
                        JPanel bp = new JPanel();
                        bp.setLayout(new BoxLayout(bp, BoxLayout.Y_AXIS));
                        addSheetField(bp, desc.isBlank() ? key : desc, tf);
                        if (RootSheetDialog.showFormSheet(this, "Cấu hình " + key,
                                "Cập nhật trực tiếp xuống MySQL qua TCP", bp, "Lưu", Theme.PRIMARY_DEEP)) {
                            sendAdminCmd("ADMIN_UPDATE_SETTING", Map.of("key", key, "value", tf.getText().trim()));
                        }
                    });
                    action = editBtn;
                }
                card.add(mid, BorderLayout.CENTER);
                card.add(action, BorderLayout.EAST);
                sysListPanel.add(card);
                sysListPanel.add(Box.createVerticalStrut(6));
            }
        } else if ("NOTIF".equals(sysSubTab)) {
            Theme.RoundButton btnBroadcast = new Theme.RoundButton("+ Gửi thông báo toàn hệ thống", 16, Theme.PRIMARY_DEEP, Color.WHITE, null);
            btnBroadcast.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            btnBroadcast.addActionListener(e -> notifyUserDialog(0L, "tất cả"));
            sysListPanel.add(btnBroadcast);
            sysListPanel.add(Box.createVerticalStrut(8));

            List<Map<String, Object>> notifs = sy.get("notifications") instanceof List<?> nl
                    ? (List<Map<String, Object>>) nl : List.of();
            if (notifs.isEmpty()) sysListPanel.add(emptyNote("Chưa có thông báo hệ thống nào."));
            for (Map<String, Object> n : notifs) {
                Theme.RoundPanel card = Theme.whiteCard(14, 8, 12);
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
                card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
                JLabel l1 = new JLabel(Theme.str(n.get("title")) + " -> @" + Theme.str(n.get("username")));
                l1.setFont(Theme.FONT_BOLD);
                l1.setForeground(Theme.TEXT_MAIN);
                JLabel l2 = new JLabel("<html><body style='width:320px'>" + escHtml(Theme.str(n.get("content"))) + "</body></html>");
                l2.setFont(Theme.FONT_SMALL);
                l2.setForeground(Theme.TEXT_SUB);
                JLabel l3 = new JLabel(Theme.str(n.get("createdAt")) + (Boolean.TRUE.equals(n.get("read")) ? " · Đã đọc" : " · Chưa đọc"));
                l3.setFont(new Font("Segoe UI", Font.PLAIN, 10));
                l3.setForeground(Theme.TEXT_MUTED);
                card.add(l1);
                card.add(l2);
                card.add(l3);
                sysListPanel.add(card);
                sysListPanel.add(Box.createVerticalStrut(6));
            }
        } else if ("LOGINS".equals(sysSubTab)) {
            List<Map<String, Object>> logins = sy.get("adminLogins") instanceof List<?> ll
                    ? (List<Map<String, Object>>) ll : List.of();
            if (logins.isEmpty()) sysListPanel.add(emptyNote("Chưa ghi nhận lần đăng nhập Admin nào."));
            for (Map<String, Object> lg : logins) {
                sysListPanel.add(auditCard(lg, Theme.INCOME_BG, Theme.INCOME_DARK));
                sysListPanel.add(Box.createVerticalStrut(6));
            }
        } else if ("USER_ACT".equals(sysSubTab)) {
            JPanel fRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            fRow.setOpaque(false);
            fRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            String[][] uFilters = {{"ALL", "Tất cả"}, {"TX", "Giao dịch"}, {"WALLET", "Ví & Tiền"}, {"AUTH", "Tài khoản"}};
            for (String[] uf : uFilters) {
                boolean sel = uf[0].equals(userActFilter);
                Theme.RoundButton fb = miniBtn(uf[1], sel ? Theme.PRIMARY_TINT : Theme.SURFACE,
                        sel ? Theme.PRIMARY_DEEP : Theme.TEXT_SUB);
                fb.addActionListener(e -> {
                    userActFilter = uf[0];
                    renderSystemTab(lastSystemData);
                });
                fRow.add(fb);
            }
            sysListPanel.add(fRow);
            sysListPanel.add(Box.createVerticalStrut(6));

            List<Map<String, Object>> acts = sy.get("userActivities") instanceof List<?> ual
                    ? (List<Map<String, Object>>) ual : List.of();
            int shown = 0;
            for (Map<String, Object> ua : acts) {
                String tp = Theme.str(ua.get("actionType"));
                if ("TX".equals(userActFilter) && !("ADD_TX".equals(tp) || "DEL_TX".equals(tp))) continue;
                if ("WALLET".equals(userActFilter) && !("WALLET".equals(tp) || "TRANSFER".equals(tp) || "BUDGET".equals(tp))) continue;
                if ("AUTH".equals(userActFilter) && !("LOGIN".equals(tp) || "REGISTER".equals(tp) || "LOGOUT".equals(tp) || "PASSWORD".equals(tp) || "PROFILE".equals(tp))) continue;
                sysListPanel.add(userActivityCard(ua));
                sysListPanel.add(Box.createVerticalStrut(6));
                shown++;
            }
            if (shown == 0) sysListPanel.add(emptyNote("Chưa ghi nhận thao tác nào của người dùng."));
        } else {
            List<Map<String, Object>> logs = sy.get("auditLogs") instanceof List<?> al
                    ? (List<Map<String, Object>>) al : List.of();
            if (logs.isEmpty()) sysListPanel.add(emptyNote("Chưa có nhật ký thao tác quản trị."));
            for (Map<String, Object> lg : logs) {
                String type = Theme.str(lg.get("actionType"));
                Color bg = type.contains("LOCK") || type.contains("DELETE") ? Theme.EXPENSE_BG : Theme.PRIMARY_TINT;
                Color fg = type.contains("LOCK") || type.contains("DELETE") ? Theme.EXPENSE_DARK : Theme.PRIMARY_DEEP;
                sysListPanel.add(auditCard(lg, bg, fg));
                sysListPanel.add(Box.createVerticalStrut(6));
            }
        }

        sysListPanel.revalidate();
        sysListPanel.repaint();
    }

    private Theme.RoundPanel auditCard(Map<String, Object> lg, Color tagBg, Color tagFg) {
        Theme.RoundPanel card = Theme.whiteCard(14, 8, 12);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
        card.setLayout(new BorderLayout(0, 4));
        JPanel head = new JPanel(new BorderLayout(6, 0));
        head.setOpaque(false);
        JLabel lAct = new JLabel(Theme.str(lg.get("actionType")) + " · @" + Theme.str(lg.get("adminUsername")));
        lAct.setFont(Theme.FONT_TINY);
        lAct.setForeground(tagFg);
        Theme.RoundPanel pill = new Theme.RoundPanel(new BorderLayout(), 8, tagBg, null);
        pill.setBorder(new EmptyBorder(2, 6, 2, 6));
        pill.add(lAct, BorderLayout.CENTER);
        JLabel lTime = new JLabel(Theme.str(lg.get("createdAt")));
        lTime.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        lTime.setForeground(Theme.TEXT_MUTED);
        head.add(pill, BorderLayout.WEST);
        head.add(lTime, BorderLayout.EAST);

        JLabel lDetail = new JLabel("<html><body style='width:270px'>"
                + escHtml(Theme.str(lg.get("targetLabel"))) + " — " + escHtml(Theme.str(lg.get("detail")))
                + " <span style='color:#64748B'>(" + escHtml(Theme.str(lg.get("clientAddr"))) + ")</span></body></html>");
        lDetail.setFont(Theme.FONT_SMALL);
        lDetail.setForeground(Theme.TEXT_MAIN);
        card.add(head, BorderLayout.NORTH);
        card.add(lDetail, BorderLayout.CENTER);
        return card;
    }

    private Theme.RoundPanel userActivityCard(Map<String, Object> ua) {
        String tp = Theme.str(ua.get("actionType"));
        String pkt = Theme.str(ua.get("packetType"));
        Color bg = ("ADD_TX".equals(tp)) ? Theme.INCOME_BG
                : ("DEL_TX".equals(tp) ? Theme.EXPENSE_BG
                : ("WALLET".equals(tp) || "TRANSFER".equals(tp) ? Theme.PRIMARY_TINT : Theme.SURFACE_SOFT));
        Color fg = ("ADD_TX".equals(tp)) ? Theme.INCOME_DARK
                : ("DEL_TX".equals(tp) ? Theme.EXPENSE_DARK
                : ("WALLET".equals(tp) || "TRANSFER".equals(tp) ? Theme.PRIMARY_DEEP : Theme.TEXT_SUB));

        Theme.RoundPanel card = Theme.whiteCard(14, 8, 12);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        card.setLayout(new BorderLayout(0, 4));
        JPanel head = new JPanel(new BorderLayout(6, 0));
        head.setOpaque(false);
        String tagTxt = "@" + Theme.str(ua.get("username")) + " · " + tp + ("FILE".equalsIgnoreCase(pkt) ? " [FILE]" : "");
        JLabel lAct = new JLabel(tagTxt);
        lAct.setFont(Theme.FONT_TINY);
        lAct.setForeground(fg);
        Theme.RoundPanel pill = new Theme.RoundPanel(new BorderLayout(), 8, bg, null);
        pill.setBorder(new EmptyBorder(2, 6, 2, 6));
        pill.add(lAct, BorderLayout.CENTER);
        JLabel lTime = new JLabel(Theme.str(ua.get("createdAt")));
        lTime.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        lTime.setForeground(Theme.TEXT_MUTED);
        head.add(pill, BorderLayout.WEST);
        head.add(lTime, BorderLayout.EAST);

        String det = Theme.str(ua.get("detail"));
        JLabel lDetail = new JLabel("<html><body style='width:275px'><b>" + escHtml(Theme.str(ua.get("actionLabel"))) + "</b>"
                + (det.isBlank() ? "" : (" — " + escHtml(det)))
                + " <span style='color:#64748B'>(" + escHtml(Theme.str(ua.get("clientAddr"))) + ")</span></body></html>");
        lDetail.setFont(Theme.FONT_SMALL);
        lDetail.setForeground(Theme.TEXT_MAIN);
        card.add(head, BorderLayout.NORTH);
        card.add(lDetail, BorderLayout.CENTER);
        return card;
    }

    @SuppressWarnings("unchecked")
    private void openUserActivitySheet(long uid, String uname) {
        new SwingWorker<TcpClientTransport.TcpResponse, Void>() {
            @Override protected TcpClientTransport.TcpResponse doInBackground() throws Exception {
                return transport.send("ADMIN_USER_ACTIVITIES", Map.of("userId", uid));
            }
            @Override protected void done() {
                try {
                    TcpClientTransport.TcpResponse r = get();
                    if (!r.success || !(r.data instanceof List<?> rawList)) {
                        JOptionPane.showMessageDialog(AdminPanel.this, r.message);
                        return;
                    }
                    JPanel list = stackPanel();
                    if (rawList.isEmpty()) {
                        list.add(emptyNote("@" + uname + " chưa phát sinh thao tác nào gần đây."));
                    } else {
                        for (Object it : rawList) {
                            if (it instanceof Map<?, ?> m) {
                                list.add(userActivityCard((Map<String, Object>) m));
                                list.add(Box.createVerticalStrut(6));
                            }
                        }
                    }
                    JScrollPane sp = Theme.slimScroll(list);
                    sp.setPreferredSize(new Dimension(330, 320));
                    JPanel wrap = new JPanel(new BorderLayout());
                    wrap.setOpaque(false);
                    wrap.add(sp, BorderLayout.CENTER);
                    RootSheetDialog.showFormSheet(AdminPanel.this,
                            "Nhật ký thao tác @" + uname,
                            "Theo dõi hành động qua TCP (không hiển thị số tiền)", wrap, "Đóng", Theme.PRIMARY_DEEP);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(AdminPanel.this, "Lỗi tải nhật ký: " + ex.getMessage());
                }
            }
        }.execute();
    }

    // ==================== DIALOGS & HELPERS ====================

    private void notifyUserDialog(long uid, String uname) {
        String targetTxt = uid == 0L ? "tất cả người dùng" : ("@" + uname);
        Theme.RoundTextField txtTitle = new Theme.RoundTextField("", "Tiêu đề thông báo");
        Theme.RoundTextField txtBody = new Theme.RoundTextField("", "Nội dung gửi tới " + targetTxt);
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetField(p, "Tiêu đề (gửi tới " + targetTxt + ")", txtTitle);
        addSheetField(p, "Nội dung thông báo", txtBody);
        if (RootSheetDialog.showFormSheet(this, "Gửi Thông báo qua TCP",
                "Đẩy trực tiếp vào hộp thư thông báo của " + targetTxt, p, "Gửi ngay", Theme.PRIMARY_DEEP)) {
            if (txtTitle.getText().trim().isEmpty() || txtBody.getText().trim().isEmpty()) return;
            sendAdminCmd("ADMIN_SEND_NOTIFY", Map.of(
                    "userId", uid,
                    "title", txtTitle.getText().trim(),
                    "content", txtBody.getText().trim()));
        }
    }

    private void sendAdminCmd(String cmd, Map<String, Object> body) {
        new SwingWorker<TcpClientTransport.TcpResponse, Void>() {
            @Override
            protected TcpClientTransport.TcpResponse doInBackground() throws Exception {
                return transport.send(cmd, body);
            }

            @Override
            protected void done() {
                try {
                    TcpClientTransport.TcpResponse r = get();
                    if (!r.success) JOptionPane.showMessageDialog(AdminPanel.this, r.message);
                    else {
                        reloadAll();
                        if (onDataMutated != null) onDataMutated.run();
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(AdminPanel.this, "Lỗi TCP: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void addSheetField(JPanel parent, String label, JComponent field) {
        parent.add(RootSheetDialog.fieldLabel(label));
        parent.add(Box.createVerticalStrut(3));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        parent.add(field);
        parent.add(Box.createVerticalStrut(8));
    }

    private Theme.IconKind iconFromKey(String k) {
        return Theme.iconFromKey(k);
    }

    private String catLabel(String c) {
        if ("BUG".equalsIgnoreCase(c)) return "Báo lỗi";
        if ("FEEDBACK".equalsIgnoreCase(c)) return "Góp ý";
        return "Hỗ trợ";
    }

    private String statusLabel(String s) {
        if ("RESOLVED".equalsIgnoreCase(s)) return "Đã xong";
        if ("IN_PROGRESS".equalsIgnoreCase(s)) return "Đang xử lý";
        return "Chờ xử lý";
    }

    private String escHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private JPanel stackPanel() {
        ScrollableStack p = new ScrollableStack();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private static class ScrollableStack extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 64; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private Theme.RoundButton miniBtn(String text, Color bg, Color fg) {
        Theme.RoundButton b = new Theme.RoundButton(text, 12, bg, fg, Theme.BORDER);
        b.setFont(new Font("Segoe UI", Font.BOLD, 11));
        b.setBorder(new EmptyBorder(4, 9, 4, 9));
        return b;
    }

    private JLabel emptyNote(String msg) {
        JLabel l = new JLabel(msg);
        l.setFont(Theme.FONT_SMALL);
        l.setForeground(Theme.TEXT_MUTED);
        l.setBorder(new EmptyBorder(16, 4, 16, 4));
        return l;
    }
}
