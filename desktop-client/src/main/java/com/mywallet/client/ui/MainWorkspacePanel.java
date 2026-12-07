package com.mywallet.client.ui;

import com.mywallet.client.net.DesktopLocationHelper;
import com.mywallet.client.net.TcpClientTransport;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.List;

/**
 * Giao diện không gian làm việc sao chép trực tiếp layout & màu từ Android APK (436x840)
 * với JLayeredPane nổi nút FAB (+) và Floating Bottom Nav Pill.
 */
public class MainWorkspacePanel extends JPanel implements TcpClientTransport.TraceListener {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final TcpClientTransport transport;
    private final TcpConfigDialog tcpDialog;
    private final Runnable onLogout;
    private javax.swing.Timer sessionHeartbeatTimer;
    private volatile boolean kickingOut = false;

    private final JLayeredPane layeredRoot = new JLayeredPane();
    private final JPanel mainContainer = new JPanel(new BorderLayout(0, 0));
    private final CardLayout pagesLayout = new CardLayout();
    private final JPanel pagesBody = new JPanel(pagesLayout);
    private final BottomNavPill bottomNav;
    private final Theme.GradientFab floatingFab = new Theme.GradientFab();

    // Server data state (100% synced via TCP Socket 9090 -> MySQL)
    private Map<String, Object> user = new LinkedHashMap<>();
    private List<Map<String, Object>> wallets = new ArrayList<>();
    private List<Map<String, Object>> transactions = new ArrayList<>();
    private List<Map<String, Object>> categories = new ArrayList<>();
    private List<Map<String, Object>> budgets = new ArrayList<>();
    private List<Map<String, Object>> notifications = new ArrayList<>();

    // Home widgets (activity_home.xml)
    private JLabel lblGreeting;
    private JLabel lblDisplayName;
    private JLabel lblHomeAvatar;
    private Theme.RoundButton btnTcpDot;
    private Theme.RoundButton pillTodayBadge;
    private Theme.RoundButton pillCountBadge;
    private Theme.RoundButton btnModeDay;
    private Theme.RoundButton btnModeMonth;
    private boolean homeMonthMode = false; // Default "Ngày" with compact week strip like APK
    private boolean hideAmounts = false;
    private JLabel lblHomeExpense;
    private JLabel lblHomeIncome;
    private JPanel homeWalletChips;
    private String homeWalletFilter = "ALL";
    private HomeCalendarWidget calendarWidget;
    private JPanel homeTxList;

    // Analytics widgets (activity_analytics.xml)
    private AnalyticsChartPanel chartPanel;
    private JPanel chartLegendList;
    private JPanel chartWalletChips;
    private String chartWalletFilter = "ALL";
    private Theme.RoundButton btnGranWeek, btnGranMonth, btnGranYear;
    private String analyticsGranularity = "MONTH"; // WEEK | MONTH | YEAR
    private Theme.RoundButton btnChartExp, btnChartInc;
    private boolean chartIncomeMode = false;
    private boolean chartShowAmount = false;
    private Theme.RoundButton btnModePercent, btnModeAmount;
    private JLabel lblAnalyticsIncome;
    private JLabel lblAnalyticsExpense;
    private JLabel lblAnalyticsBalance;
    private JLabel lblSavingsRate;
    private JProgressBar pbSavingsRate;
    private JLabel lblCategorySummaryTitle;
    private JLabel lblCategorySummarySub;
    private JPanel analyticsTopTxList;
    private Theme.RoundButton tabSubCat, tabSubMap;
    private boolean analyticsMapSubTab = false;
    private JPanel subCatSection, subMapSection;
    private SpendingMapPanel previewMapPanel;
    private JLabel lblMapWhereSub;
    private JPanel mapPlacesList;
    private SpendingMapPanel fullMapPanel;
    private JLabel lblFullMapSub, lblFullMapSelName, lblFullMapSelSub, lblFullMapSelAmt, lblFullMapSelBadge;
    private JPanel fullMapBottomCard;
    private List<SpendingMapPanel.MapPin> latestMapPins = new ArrayList<>();

    // Budgets & Transactions widgets (Tab 4: Ngân sách | Giao dịch)
    private Theme.RoundButton tabTab4Budgets;
    private Theme.RoundButton tabTab4Txs;
    private final CardLayout tab4SubCards = new CardLayout();
    private final JPanel tab4SubBody = new JPanel(tab4SubCards);
    private JLabel lblBudgetTotalLimit;
    private JLabel lblBudgetTotalSpent;
    private JLabel lblBudgetTotalRemain;
    private JLabel lblBudgetStatusPill;
    private JProgressBar pbBudgetTotal;
    private JPanel budgetsSectionList;

    private Theme.RoundTextField txtTxSearch;
    private String txTypeFilter = "ALL";
    private String txCatFilter = "";
    private final Map<String, Theme.RoundButton> txFilterChips = new LinkedHashMap<>();
    private JPanel txCatChipsRow;
    private JPanel txCardsGrid;

    // Wallets widgets (Tab 3: Tài khoản Wallet & Bank)
    private JLabel lblWalletTotalBalance;
    private JLabel lblWalletTotalIncome;
    private JLabel lblWalletTotalExpense;
    private JLabel lblWalletSavingsRate;
    private JLabel lblWalletPeriodTitle;
    private JLabel lblWalletCountHeader;
    private Theme.RoundButton btnWalletPrevPeriod;
    private Theme.RoundButton btnWalletNextPeriod;
    private String walletPeriodMode = "MONTH"; // MONTH | YEAR | ALL
    private YearMonth walletViewYm = YearMonth.now(VN_ZONE);
    private final Map<String, Theme.RoundButton> walletPeriodBtns = new LinkedHashMap<>();
    private JPanel walletsSectionList;

    // Profile widgets (activity_profile.xml)
    private JLabel lblProfileAvatar;
    private JLabel lblProfileName;
    private JLabel lblProfileEmail;
    private JPanel adminEntryWrap;
    private JLabel lblStatTxCount;
    private JLabel lblStatWalletCount;
    private JLabel lblStatBudgetCount;
    private JLabel lblUnreadNotif;

    // Camera full-screen flow (activity_camera.xml + activity_post_capture.xml)
    private CameraCapturePanel cameraPanel;
    private String lastContentPage = "HOME";

    // Admin view
    private final AdminPanel adminPanel;

    public MainWorkspacePanel(TcpClientTransport transport, TcpConfigDialog tcpDialog, Runnable onLogout) {
        this.transport = transport;
        this.tcpDialog = tcpDialog;
        this.onLogout = onLogout;

        setLayout(new BorderLayout());
        setBackground(Theme.BG_ROOT);

        mainContainer.setBackground(Theme.BG_ROOT);
        pagesBody.setOpaque(false);
        pagesBody.add(buildHomePage(), "HOME");
        pagesBody.add(buildAnalyticsPage(), "ANALYTICS");
        pagesBody.add(buildTransactionsPage(), "TXS");
        pagesBody.add(buildWalletsPage(), "WALLETS");
        pagesBody.add(buildProfilePage(), "PROFILE");

        cameraPanel = new CameraCapturePanel(
                () -> switchPage(lastContentPage),
                (req, addMore) -> runTcpMutation("ADD_TRANSACTION", req, addMore ? "Đã lưu giao dịch!" : null, () -> {
                    if (!addMore) switchPage(lastContentPage);
                }),
                this::saveBatchOverTcp
        );
        pagesBody.add(cameraPanel, "CAMERA");
        pagesBody.add(buildFullMapPage(), "FULL_MAP");

        adminPanel = new AdminPanel(transport, this::loadDashboard, () -> switchPage("PROFILE"));
        pagesBody.add(adminPanel, "ADMIN");

        bottomNav = new BottomNavPill(this::switchPage);

        mainContainer.add(pagesBody, BorderLayout.CENTER);
        mainContainer.add(bottomNav, BorderLayout.SOUTH);

        floatingFab.addActionListener(e -> openCameraFlow());

        layeredRoot.add(mainContainer, JLayeredPane.DEFAULT_LAYER);
        layeredRoot.add(floatingFab, JLayeredPane.PALETTE_LAYER);
        layeredRoot.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                layoutOverlay();
            }
        });

        add(layeredRoot, BorderLayout.CENTER);
        transport.addTraceListener(this);
    }

    private void layoutOverlay() {
        int w = layeredRoot.getWidth();
        int h = layeredRoot.getHeight();
        mainContainer.setBounds(0, 0, w, h);
        floatingFab.setBounds(w - 74, h - 138, 56, 56);
    }

    @Override
    public void doLayout() {
        super.doLayout();
        layoutOverlay();
    }

    public void loadSessionData(Map<String, Object> authPayload) {
        if (authPayload != null && authPayload.get("user") instanceof Map<?, ?> raw) {
            @SuppressWarnings("unchecked")
            Map<String, Object> u = (Map<String, Object>) raw;
            user = new LinkedHashMap<>(u);
        }
        bottomNav.setAdminVisible(false);
        syncAdminEntryVisibility();
        switchPage("HOME");
        bottomNav.setActive("HOME");
        kickingOut = false;
        startSessionHeartbeat();
        DesktopLocationHelper.refreshAsync(() -> SwingUtilities.invokeLater(this::refreshAnalyticsSection));
        loadDashboard();
    }

    private void startSessionHeartbeat() {
        stopSessionHeartbeat();
        sessionHeartbeatTimer = new javax.swing.Timer(2500, e -> {
            if (transport.getAccessToken().isBlank() || kickingOut) return;
            Thread t = new Thread(() -> {
                try {
                    TcpClientTransport.TcpResponse r = transport.send("HEARTBEAT", Map.of());
                    if (!r.success && ("SESSION_REVOKED".equals(r.errorCode) || "IP_BLOCKED".equals(r.errorCode) || "CLIENT_BLOCKED".equals(r.errorCode))) {
                        SwingUtilities.invokeLater(() -> handleSessionRevoked(r.message));
                    }
                } catch (Exception ignored) {}
            }, "mywallet-session-hb");
            t.setDaemon(true);
            t.start();
        });
        sessionHeartbeatTimer.start();
    }

    public void stopSessionHeartbeat() {
        if (sessionHeartbeatTimer != null) {
            sessionHeartbeatTimer.stop();
            sessionHeartbeatTimer = null;
        }
    }

    private void handleSessionRevoked(String msg) {
        if (kickingOut) return;
        kickingOut = true;
        stopSessionHeartbeat();
        transport.clearSession();
        onLogout.run();
        JOptionPane.showMessageDialog(
                SwingUtilities.getWindowAncestor(this),
                (msg != null && !msg.isBlank()) ? msg : "Tài khoản vừa đăng nhập ở Client khác. Phiên này đã tự động đăng xuất!",
                "Phiên đăng nhập kết thúc",
                JOptionPane.WARNING_MESSAGE);
    }

    public void loadDashboard() {
        new SwingWorker<TcpClientTransport.TcpResponse, Void>() {
            @Override protected TcpClientTransport.TcpResponse doInBackground() throws Exception {
                return transport.send("GET_DASHBOARD", Map.of());
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                try {
                    TcpClientTransport.TcpResponse res = get();
                    if (!res.success) {
                        if ("SESSION_REVOKED".equals(res.errorCode) || "IP_BLOCKED".equals(res.errorCode) || "CLIENT_BLOCKED".equals(res.errorCode)) {
                            handleSessionRevoked(res.message);
                            return;
                        }
                        JOptionPane.showMessageDialog(MainWorkspacePanel.this, res.message);
                        return;
                    }
                    if (res.data instanceof Map<?, ?> d) {
                        if (d.get("user") instanceof Map<?, ?> u) {
                            user = new LinkedHashMap<>((Map<String, Object>) u);
                            transport.updateCurrentUser(user);
                        }
                        wallets = listOfMaps(d.get("wallets"));
                        transactions = listOfMaps(d.get("transactions"));
                        categories = listOfMaps(d.get("categories"));
                        budgets = listOfMaps(d.get("budgets"));
                        notifications = listOfMaps(d.get("notifications"));
                        refreshAllViews();
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainWorkspacePanel.this, "Lỗi kết nối TCP Server: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void openCameraFlow() {
        cameraPanel.openCamera(categories, wallets, calendarWidget != null ? calendarWidget.getSelectedDate() : LocalDate.now(VN_ZONE));
        switchPage("CAMERA");
    }

    private boolean isCurrentUserAdmin() {
        return "ADMIN".equalsIgnoreCase(Theme.str(user.get("role")));
    }

    private void syncAdminEntryVisibility() {
        boolean isAdm = isCurrentUserAdmin();
        bottomNav.setAdminVisible(false);
        if (adminEntryWrap != null) {
            adminEntryWrap.setVisible(isAdm);
            adminEntryWrap.revalidate();
            adminEntryWrap.repaint();
        }
        if (!isAdm && "ADMIN".equals(lastContentPage)) {
            switchPage("HOME");
        }
    }

    private void switchPage(String key) {
        if ("ADMIN".equals(key) && !isCurrentUserAdmin()) {
            JOptionPane.showMessageDialog(this, "Chỉ tài khoản quyền ADMIN mới được phép truy cập trang quản trị!", "Từ chối truy cập", JOptionPane.WARNING_MESSAGE);
            return;
        }
        boolean isOverlay = "CAMERA".equals(key) || "FULL_MAP".equals(key);
        if (!isOverlay) {
            lastContentPage = key;
        }
        pagesLayout.show(pagesBody, key);
        bottomNav.setVisible(!isOverlay);
        floatingFab.setVisible(!isOverlay && ("HOME".equals(key) || "TXS".equals(key)));
        if (!isOverlay) {
            bottomNav.setActive("ADMIN".equals(key) ? "PROFILE" : key);
        }
        if ("ADMIN".equals(key)) {
            adminPanel.reloadAll();
        }
    }

    // ==================== 1. HOME PAGE (activity_home.xml) ====================

    private JPanel buildHomePage() {
        JPanel wrap = new JPanel(new BorderLayout(0, 0));
        wrap.setOpaque(false);

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(16, 16, 68, 16));

        // Top Greeting + Badges + Avatar (matching activity_home.xml lines 26-159)
        JPanel topHead = new JPanel(new BorderLayout(8, 0));
        topHead.setOpaque(false);
        topHead.setAlignmentX(Component.LEFT_ALIGNMENT);
        topHead.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JPanel leftGreet = new JPanel();
        leftGreet.setOpaque(false);
        leftGreet.setLayout(new BoxLayout(leftGreet, BoxLayout.Y_AXIS));

        lblGreeting = new JLabel(Theme.vietnamGreeting(),
                Theme.vectorIcon(Theme.isDaytimeVn() ? Theme.IconKind.SUN : Theme.IconKind.MOON, Color.decode("#F59E0B"), 16),
                SwingConstants.RIGHT);
        lblGreeting.setHorizontalTextPosition(SwingConstants.LEFT);
        lblGreeting.setIconTextGap(6);
        lblGreeting.setFont(Theme.FONT_GREETING);
        lblGreeting.setForeground(Theme.TEXT_MAIN);

        lblDisplayName = new JLabel("Người dùng");
        lblDisplayName.setFont(Theme.FONT_BIG_NAME);
        lblDisplayName.setForeground(Theme.TEXT_MAIN);

        JPanel badgesRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        badgesRow.setOpaque(false);
        badgesRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        pillTodayBadge = new Theme.RoundButton("Hôm nay chưa chi tiêu", 14, Theme.INCOME_BG, Color.decode("#16A34A"), null);
        pillTodayBadge.setFont(Theme.FONT_TINY);
        pillTodayBadge.setBorder(new EmptyBorder(3, 9, 3, 9));
        pillCountBadge = new Theme.RoundButton("0/0", 14, Theme.PRIMARY_TINT, Color.decode("#0284C7"), null);
        pillCountBadge.setFont(Theme.FONT_TINY);
        pillCountBadge.setBorder(new EmptyBorder(3, 8, 3, 8));
        badgesRow.add(pillTodayBadge);
        badgesRow.add(pillCountBadge);

        leftGreet.add(lblGreeting);
        leftGreet.add(lblDisplayName);
        leftGreet.add(Box.createVerticalStrut(6));
        leftGreet.add(badgesRow);

        JLayeredPane rightAva = new JLayeredPane();
        rightAva.setPreferredSize(new Dimension(50, 50));
        rightAva.setMaximumSize(new Dimension(50, 50));

        lblHomeAvatar = new JLabel(Theme.circularAvatar(null, "U", 48));
        lblHomeAvatar.setBounds(1, 1, 48, 48);
        lblHomeAvatar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblHomeAvatar.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { switchPage("PROFILE"); }
        });

        btnTcpDot = new Theme.RoundButton("", 12, Theme.INCOME, Color.WHITE, Theme.SURFACE);
        btnTcpDot.setBounds(35, 35, 13, 13);
        btnTcpDot.setBorder(new EmptyBorder(0, 0, 0, 0));
        btnTcpDot.setToolTipText("TCP Socket 9090: Đã kết nối");
        btnTcpDot.addActionListener(e -> tcpDialog.showDialog());

        rightAva.add(lblHomeAvatar, JLayeredPane.DEFAULT_LAYER);
        rightAva.add(btnTcpDot, JLayeredPane.PALETTE_LAYER);

        topHead.add(leftGreet, BorderLayout.CENTER);
        topHead.add(rightAva, BorderLayout.EAST);
        content.add(topHead);
        content.add(Box.createVerticalStrut(14));

        // Period Switcher [ Ngày | Tháng ⊞ ] + Search + More (matching lines 162-243)
        JPanel toolsRow = new JPanel(new BorderLayout(8, 0));
        toolsRow.setOpaque(false);
        toolsRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        toolsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        Theme.RoundPanel seg = new Theme.RoundPanel(new GridLayout(1, 2, 3, 0), 20, Theme.PILL_CONTAINER, Theme.BORDER);
        seg.setBorder(new EmptyBorder(3, 3, 3, 3));
        btnModeDay = new Theme.RoundButton("Ngày", 16, Theme.CHIP_ACTIVE, Color.WHITE, null);
        btnModeMonth = new Theme.RoundButton("Tháng", 16, Theme.PILL_CONTAINER, Color.decode("#1E293B"), null);
        btnModeMonth.setIcon(Theme.vectorIcon(Theme.IconKind.GRID_4, Color.decode("#1E293B"), 12));
        btnModeMonth.setHorizontalTextPosition(SwingConstants.LEFT);
        btnModeMonth.setIconTextGap(5);
        btnModeDay.setFont(Theme.FONT_SMALL);
        btnModeMonth.setFont(Theme.FONT_SMALL);
        btnModeDay.setBorder(new EmptyBorder(5, 13, 5, 13));
        btnModeMonth.setBorder(new EmptyBorder(5, 13, 5, 13));
        btnModeDay.addActionListener(e -> {
            homeMonthMode = false;
            calendarWidget.setMonthMode(false);
            refreshHomeSection();
        });
        btnModeMonth.addActionListener(e -> {
            homeMonthMode = true;
            calendarWidget.setMonthMode(true);
            refreshHomeSection();
        });
        seg.add(btnModeDay);
        seg.add(btnModeMonth);

        JPanel circleBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        circleBtns.setOpaque(false);
        Theme.RoundButton btnSearch = iconCircleBtn(Theme.IconKind.SEARCH, Theme.SURFACE, Theme.ICON_MUTED);
        btnSearch.setToolTipText("Tìm kiếm giao dịch");
        btnSearch.addActionListener(e -> {
            switchTab4Mode(true);
            switchPage("TXS");
        });

        Theme.RoundButton btnSyncMore = iconCircleBtn(Theme.IconKind.DOTS, Theme.SURFACE, Theme.ICON_MUTED);
        btnSyncMore.setToolTipText("Tùy chọn & TCP Socket");
        btnSyncMore.addActionListener(e -> showHomeQuickMenu(btnSyncMore));

        circleBtns.add(btnSearch);
        circleBtns.add(btnSyncMore);

        toolsRow.add(seg, BorderLayout.WEST);
        toolsRow.add(circleBtns, BorderLayout.EAST);
        content.add(toolsRow);
        content.add(Box.createVerticalStrut(12));

        // Summary Cards: Chi & Thu (lines 246-352)
        JPanel kpiPair = new JPanel(new GridLayout(1, 2, 10, 0));
        kpiPair.setOpaque(false);
        kpiPair.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpiPair.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));

        lblHomeExpense = new JLabel("0đ");
        lblHomeIncome = new JLabel("0đ");
        kpiPair.add(summaryKpiCard("Chi", lblHomeExpense, Theme.IconKind.ARROW_OUT, Theme.EXPENSE_BG, Theme.EXPENSE_ARROW));
        kpiPair.add(summaryKpiCard("Thu", lblHomeIncome, Theme.IconKind.ARROW_IN, Theme.INCOME_BG, Color.decode("#22C55E")));
        content.add(kpiPair);
        content.add(Box.createVerticalStrut(12));

        // Wallet Accounts Selector: Tất cả, Wallet, Bank (lines 355-457)
        homeWalletChips = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        homeWalletChips.setOpaque(false);
        homeWalletChips.setAlignmentX(Component.LEFT_ALIGNMENT);
        homeWalletChips.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        content.add(homeWalletChips);
        content.add(Box.createVerticalStrut(12));

        // Week Date Picker / Month Calendar Widget (lines 460-734)
        calendarWidget = new HomeCalendarWidget(d -> refreshHomeSection());
        calendarWidget.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(calendarWidget);
        content.add(Box.createVerticalStrut(12));

        // Transactions Container or Empty State (lines 737-780)
        homeTxList = new JPanel();
        homeTxList.setOpaque(false);
        homeTxList.setLayout(new BoxLayout(homeTxList, BoxLayout.Y_AXIS));
        homeTxList.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(homeTxList);

        wrap.add(Theme.slimScroll(content), BorderLayout.CENTER);
        return wrap;
    }

    private Theme.RoundPanel summaryKpiCard(String caption, JLabel amountLbl, Theme.IconKind kind, Color bgIcon, Color fgIcon) {
        Theme.RoundPanel card = Theme.whiteCard(18, 12, 12);
        card.setLayout(new BorderLayout(10, 0));

        JLabel badge = new JLabel(Theme.circleBadgeIcon(kind, bgIcon, fgIcon, 30));
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        amountLbl.setFont(Theme.FONT_MONEY_MD);
        amountLbl.setForeground(Theme.TEXT_MAIN);
        JLabel cap = new JLabel(caption);
        cap.setFont(Theme.FONT_TINY);
        cap.setForeground(Theme.ICON_MUTED);
        mid.add(amountLbl);
        mid.add(cap);

        JLabel eye = new JLabel(Theme.vectorIcon(Theme.IconKind.EYE, Theme.TEXT_MUTED, 16));
        eye.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        eye.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                hideAmounts = !hideAmounts;
                refreshHomeSection();
                refreshWalletsSection();
            }
        });

        card.add(badge, BorderLayout.WEST);
        card.add(mid, BorderLayout.CENTER);
        card.add(eye, BorderLayout.EAST);
        return card;
    }

    private void showHomeQuickMenu(Component invoker) {
        JPopupMenu menu = new JPopupMenu();
        menu.setBackground(Color.WHITE);
        menu.setBorder(BorderFactory.createLineBorder(Theme.BORDER, 1, true));
        JMenuItem miCam = new JMenuItem("Mở Camera hóa đơn (+)", Theme.vectorIcon(Theme.IconKind.CAMERA, Theme.PRIMARY_DEEP, 14));
        miCam.addActionListener(e -> openCameraFlow());
        JMenuItem miAdd = new JMenuItem("Thêm nhanh (Biểu mẫu)", Theme.vectorIcon(Theme.IconKind.PLUS, Theme.INCOME, 14));
        miAdd.addActionListener(e -> openAddTransactionDialog());
        JMenuItem miTransfer = new JMenuItem("Chuyển tiền giữa các ví", Theme.vectorIcon(Theme.IconKind.TRANSFER, Theme.PRIMARY_DEEP, 14));
        miTransfer.addActionListener(e -> openTransferDialog());
        JMenuItem miSync = new JMenuItem("Đồng bộ ngay (TCP 9090)", Theme.vectorIcon(Theme.IconKind.UNDO, Theme.TEXT_SUB, 14));
        miSync.addActionListener(e -> loadDashboard());
        JMenuItem miTcp = new JMenuItem("Cấu hình Server IP & Log TCP", Theme.vectorIcon(Theme.IconKind.DOTS, Theme.TEXT_SUB, 14));
        miTcp.addActionListener(e -> tcpDialog.showDialog());
        menu.add(miCam);
        menu.add(miAdd);
        menu.add(miTransfer);
        menu.addSeparator();
        menu.add(miSync);
        menu.add(miTcp);
        menu.show(invoker, -140, invoker.getHeight() + 4);
    }

    // ==================== 2. ANALYTICS PAGE (activity_analytics.xml) ====================

    private JPanel buildAnalyticsPage() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(14, 16, 8, 16));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        // 1. 3-way sliding control: Tuần | Tháng | Năm
        Theme.RoundPanel granSeg = new Theme.RoundPanel(new GridLayout(1, 3, 3, 0), 20, Theme.PILL_CONTAINER, Theme.BORDER);
        granSeg.setBorder(new EmptyBorder(3, 3, 3, 3));
        granSeg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        granSeg.setAlignmentX(Component.LEFT_ALIGNMENT);

        btnGranWeek = granTab("Tuần", "WEEK");
        btnGranMonth = granTab("Tháng", "MONTH");
        btnGranYear = granTab("Năm", "YEAR");
        granSeg.add(btnGranWeek);
        granSeg.add(btnGranMonth);
        granSeg.add(btnGranYear);

        // 2. Account chips + Chi/Thu toggle
        JPanel secondRow = new JPanel(new BorderLayout(6, 0));
        secondRow.setOpaque(false);
        secondRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        secondRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        chartWalletChips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chartWalletChips.setOpaque(false);

        Theme.RoundPanel kindSeg = new Theme.RoundPanel(new GridLayout(1, 2, 2, 0), 16, Theme.PILL_CONTAINER, Theme.BORDER);
        kindSeg.setBorder(new EmptyBorder(2, 2, 2, 2));
        btnChartExp = new Theme.RoundButton("Chi", 14, Theme.CHIP_ACTIVE, Color.WHITE, null);
        btnChartInc = new Theme.RoundButton("Thu", 14, Theme.PILL_CONTAINER, Theme.TEXT_SUB, null);
        btnChartExp.setFont(Theme.FONT_TINY);
        btnChartInc.setFont(Theme.FONT_TINY);
        btnChartExp.setBorder(new EmptyBorder(4, 10, 4, 10));
        btnChartInc.setBorder(new EmptyBorder(4, 10, 4, 10));
        btnChartExp.addActionListener(e -> { chartIncomeMode = false; refreshAnalyticsSection(); });
        btnChartInc.addActionListener(e -> { chartIncomeMode = true; refreshAnalyticsSection(); });
        kindSeg.add(btnChartExp);
        kindSeg.add(btnChartInc);

        secondRow.add(chartWalletChips, BorderLayout.CENTER);
        secondRow.add(kindSeg, BorderLayout.EAST);

        top.add(granSeg);
        top.add(Box.createVerticalStrut(10));
        top.add(secondRow);
        p.add(top, BorderLayout.NORTH);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // 3. Income & Expense Cards Row (lines 208-353)
        JPanel iePair = new JPanel(new GridLayout(1, 2, 10, 0));
        iePair.setOpaque(false);
        iePair.setAlignmentX(Component.LEFT_ALIGNMENT);
        iePair.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));

        lblAnalyticsIncome = new JLabel("0đ");
        lblAnalyticsExpense = new JLabel("0đ");

        Theme.RoundPanel incCard = Theme.whiteCard(18, 12, 12);
        incCard.setLayout(new BorderLayout(8, 4));
        JLabel incIc = new JLabel(Theme.circleBadgeIcon(Theme.IconKind.ARROW_IN, Theme.INCOME_BG, Color.decode("#16A34A"), 32));
        JPanel incCol = new JPanel(); incCol.setOpaque(false); incCol.setLayout(new BoxLayout(incCol, BoxLayout.Y_AXIS));
        JLabel incCap = new JLabel("Thu nhập"); incCap.setFont(Theme.FONT_TINY); incCap.setForeground(Theme.TEXT_MUTED);
        lblAnalyticsIncome.setFont(Theme.FONT_MONEY_MD); lblAnalyticsIncome.setForeground(Theme.TEXT_MAIN);
        incCol.add(incCap); incCol.add(lblAnalyticsIncome);
        incCard.add(incIc, BorderLayout.WEST); incCard.add(incCol, BorderLayout.CENTER);

        Theme.RoundPanel expCard = new Theme.RoundPanel(18, Color.decode("#FFF1F2"), Color.decode("#FECDD3"));
        expCard.setBorder(new EmptyBorder(12, 12, 12, 12));
        expCard.setLayout(new BorderLayout(8, 4));
        JLabel expIc = new JLabel(Theme.circleBadgeIcon(Theme.IconKind.ARROW_OUT, Theme.EXPENSE_BG, Theme.EXPENSE_ARROW, 32));
        JPanel expCol = new JPanel(); expCol.setOpaque(false); expCol.setLayout(new BoxLayout(expCol, BoxLayout.Y_AXIS));
        JLabel expCap = new JLabel("Chi tiêu"); expCap.setFont(Theme.FONT_TINY); expCap.setForeground(Theme.TEXT_MUTED);
        lblAnalyticsExpense.setFont(Theme.FONT_MONEY_MD); lblAnalyticsExpense.setForeground(Theme.TEXT_MAIN);
        expCol.add(expCap); expCol.add(lblAnalyticsExpense);
        expCard.add(expIc, BorderLayout.WEST); expCard.add(expCol, BorderLayout.CENTER);

        iePair.add(incCard);
        iePair.add(expCard);
        stack.add(iePair);
        stack.add(Box.createVerticalStrut(10));

        // 4. Balance & Savings Rate Card (lines 356-432)
        Theme.RoundPanel savCard = Theme.whiteCard(18, 12, 14);
        savCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        savCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        savCard.setLayout(new GridLayout(1, 2, 14, 0));

        JPanel balCol = new JPanel(); balCol.setOpaque(false); balCol.setLayout(new BoxLayout(balCol, BoxLayout.Y_AXIS));
        JLabel bCap = new JLabel("Số dư kỳ này"); bCap.setFont(Theme.FONT_TINY); bCap.setForeground(Theme.TEXT_MUTED);
        lblAnalyticsBalance = new JLabel("0đ");
        lblAnalyticsBalance.setFont(new Font("Segoe UI", Font.BOLD, 17));
        lblAnalyticsBalance.setForeground(Theme.EXPENSE_DARK);
        balCol.add(bCap); balCol.add(Box.createVerticalStrut(3)); balCol.add(lblAnalyticsBalance);

        JPanel rateCol = new JPanel(); rateCol.setOpaque(false); rateCol.setLayout(new BoxLayout(rateCol, BoxLayout.Y_AXIS));
        JLabel rCap = new JLabel("Tỷ lệ tiết kiệm"); rCap.setFont(Theme.FONT_TINY); rCap.setForeground(Theme.TEXT_MUTED);
        lblSavingsRate = new JLabel("0%");
        lblSavingsRate.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblSavingsRate.setForeground(Theme.TEXT_MAIN);
        pbSavingsRate = new JProgressBar(0, 100);
        pbSavingsRate.setPreferredSize(new Dimension(0, 5));
        pbSavingsRate.setForeground(Theme.INCOME);
        pbSavingsRate.setBackground(Theme.PILL_CONTAINER);
        pbSavingsRate.setBorderPainted(false);
        rateCol.add(rCap); rateCol.add(lblSavingsRate); rateCol.add(Box.createVerticalStrut(4)); rateCol.add(pbSavingsRate);

        savCard.add(balCol);
        savCard.add(rateCol);
        stack.add(savCard);
        stack.add(Box.createVerticalStrut(10));

        // 4.5 Sub-tab Segmented Pill: Danh mục | Bản đồ (activity_analytics.xml lines 435-478)
        Theme.RoundPanel subSeg = new Theme.RoundPanel(new GridLayout(1, 2, 3, 0), 20, Theme.PILL_CONTAINER, Theme.BORDER);
        subSeg.setBorder(new EmptyBorder(3, 3, 3, 3));
        subSeg.setAlignmentX(Component.LEFT_ALIGNMENT);
        subSeg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        tabSubCat = new Theme.RoundButton("Danh mục", 16, Theme.CHIP_ACTIVE, Color.WHITE, null);
        tabSubMap = new Theme.RoundButton("Bản đồ", 16, Theme.PILL_CONTAINER, Theme.TEXT_SUB, null);
        tabSubCat.setFont(Theme.FONT_SMALL);
        tabSubMap.setFont(Theme.FONT_SMALL);
        tabSubCat.setBorder(new EmptyBorder(5, 10, 5, 10));
        tabSubMap.setBorder(new EmptyBorder(5, 10, 5, 10));
        tabSubCat.addActionListener(e -> { analyticsMapSubTab = false; refreshAnalyticsSection(); });
        tabSubMap.addActionListener(e -> { analyticsMapSubTab = true; refreshAnalyticsSection(); });
        subSeg.add(tabSubCat);
        subSeg.add(tabSubMap);
        stack.add(subSeg);
        stack.add(Box.createVerticalStrut(10));

        // 5A. Section: Danh mục (Donut + Breakdown + Top Tx)
        subCatSection = new JPanel();
        subCatSection.setOpaque(false);
        subCatSection.setLayout(new BoxLayout(subCatSection, BoxLayout.Y_AXIS));
        subCatSection.setAlignmentX(Component.LEFT_ALIGNMENT);

        Theme.RoundPanel chartCard = Theme.whiteCard(18, 14, 14);
        chartCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));
        chartCard.setLayout(new BorderLayout(0, 12));

        JPanel cHead = new JPanel(new BorderLayout(8, 0));
        cHead.setOpaque(false);
        JPanel cTitles = new JPanel(); cTitles.setOpaque(false); cTitles.setLayout(new BoxLayout(cTitles, BoxLayout.Y_AXIS));
        lblCategorySummaryTitle = new JLabel("Chi tiêu theo danh mục");
        lblCategorySummaryTitle.setFont(Theme.FONT_SECTION); lblCategorySummaryTitle.setForeground(Theme.TEXT_MAIN);
        lblCategorySummarySub = new JLabel("Tổng 0đ · 0 danh mục");
        lblCategorySummarySub.setFont(Theme.FONT_TINY); lblCategorySummarySub.setForeground(Theme.TEXT_MUTED);
        cTitles.add(lblCategorySummaryTitle); cTitles.add(lblCategorySummarySub);

        Theme.RoundPanel sw = new Theme.RoundPanel(new GridLayout(1, 2, 2, 0), 14, Theme.PILL_CONTAINER, Theme.BORDER);
        sw.setBorder(new EmptyBorder(2, 2, 2, 2));
        btnModePercent = new Theme.RoundButton("%", 12, Theme.CHIP_ACTIVE, Color.WHITE, null);
        btnModeAmount = new Theme.RoundButton("Tiền", 12, Theme.PILL_CONTAINER, Theme.TEXT_SUB, null);
        btnModePercent.setFont(Theme.FONT_TINY); btnModeAmount.setFont(Theme.FONT_TINY);
        btnModePercent.setBorder(new EmptyBorder(3, 9, 3, 9)); btnModeAmount.setBorder(new EmptyBorder(3, 9, 3, 9));
        btnModePercent.addActionListener(e -> { chartShowAmount = false; refreshAnalyticsSection(); });
        btnModeAmount.addActionListener(e -> { chartShowAmount = true; refreshAnalyticsSection(); });
        sw.add(btnModePercent); sw.add(btnModeAmount);

        cHead.add(cTitles, BorderLayout.CENTER);
        cHead.add(sw, BorderLayout.EAST);
        chartCard.add(cHead, BorderLayout.NORTH);

        JPanel donutRow = new JPanel(new BorderLayout(12, 0));
        donutRow.setOpaque(false);
        chartPanel = new AnalyticsChartPanel();
        JPanel chartLeftCol = new JPanel();
        chartLeftCol.setOpaque(false);
        chartLeftCol.setLayout(new BoxLayout(chartLeftCol, BoxLayout.Y_AXIS));
        chartLeftCol.add(chartPanel);
        Theme.RoundButton btnPhotosShortcut = new Theme.RoundButton("Ảnh", 12, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, null);
        btnPhotosShortcut.setIcon(Theme.vectorIcon(Theme.IconKind.GALLERY, Theme.PRIMARY_DEEP, 13));
        btnPhotosShortcut.setIconTextGap(5);
        btnPhotosShortcut.setFont(Theme.FONT_TINY);
        btnPhotosShortcut.setBorder(new EmptyBorder(3, 10, 3, 10));
        btnPhotosShortcut.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnPhotosShortcut.addActionListener(e -> {
            switchTab4Mode(true);
            switchPage("TXS");
        });
        chartLeftCol.add(Box.createVerticalStrut(4));
        chartLeftCol.add(btnPhotosShortcut);

        chartLegendList = new JPanel();
        chartLegendList.setOpaque(false);
        chartLegendList.setLayout(new BoxLayout(chartLegendList, BoxLayout.Y_AXIS));
        donutRow.add(chartLeftCol, BorderLayout.WEST);
        donutRow.add(chartLegendList, BorderLayout.CENTER);
        chartCard.add(donutRow, BorderLayout.CENTER);

        subCatSection.add(chartCard);
        subCatSection.add(Box.createVerticalStrut(10));

        // 6. Top Transactions Card (activity_analytics.xml lines 752-792)
        Theme.RoundPanel topTxCard = Theme.whiteCard(18, 14, 14);
        topTxCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        topTxCard.setLayout(new BorderLayout(0, 10));
        JPanel topTxHead = new JPanel(new BorderLayout());
        topTxHead.setOpaque(false);
        JLabel topTxTitle = new JLabel("Top giao dịch");
        topTxTitle.setFont(Theme.FONT_SECTION);
        topTxTitle.setForeground(Theme.TEXT_MAIN);
        JLabel topTxSub = new JLabel("Trong kỳ đang chọn");
        topTxSub.setFont(Theme.FONT_TINY);
        topTxSub.setForeground(Theme.TEXT_MUTED);
        topTxHead.add(topTxTitle, BorderLayout.WEST);
        topTxHead.add(topTxSub, BorderLayout.EAST);
        topTxCard.add(topTxHead, BorderLayout.NORTH);

        analyticsTopTxList = new JPanel();
        analyticsTopTxList.setOpaque(false);
        analyticsTopTxList.setLayout(new BoxLayout(analyticsTopTxList, BoxLayout.Y_AXIS));
        topTxCard.add(analyticsTopTxList, BorderLayout.CENTER);
        subCatSection.add(topTxCard);

        // 5B. Section: Bản đồ ("Chi tiêu ở đâu" - activity_analytics.xml lines 641-748)
        subMapSection = new JPanel();
        subMapSection.setOpaque(false);
        subMapSection.setLayout(new BoxLayout(subMapSection, BoxLayout.Y_AXIS));
        subMapSection.setAlignmentX(Component.LEFT_ALIGNMENT);
        subMapSection.setVisible(false);

        Theme.RoundPanel mapCard = Theme.whiteCard(18, 14, 14);
        mapCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        mapCard.setLayout(new BoxLayout(mapCard, BoxLayout.Y_AXIS));

        JPanel mHead = new JPanel(new BorderLayout(8, 0));
        mHead.setOpaque(false);
        mHead.setAlignmentX(Component.LEFT_ALIGNMENT);
        mHead.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        JPanel mTitles = new JPanel(); mTitles.setOpaque(false); mTitles.setLayout(new BoxLayout(mTitles, BoxLayout.Y_AXIS));
        JLabel mTitle = new JLabel("Chi tiêu ở đâu");
        mTitle.setFont(Theme.FONT_SECTION); mTitle.setForeground(Theme.TEXT_MAIN);
        lblMapWhereSub = new JLabel("0 địa điểm · 0/0 giao dịch có vị trí");
        lblMapWhereSub.setFont(Theme.FONT_TINY); lblMapWhereSub.setForeground(Theme.TEXT_MUTED);
        mTitles.add(mTitle); mTitles.add(lblMapWhereSub);

        Theme.RoundButton btnOpenMap = new Theme.RoundButton("Mở bản đồ", 16, Color.decode("#EFF6FF"), Color.decode("#2563EB"), Color.decode("#BFDBFE"));
        btnOpenMap.setIcon(Theme.vectorIcon(Theme.IconKind.ARROW_OUT, Color.decode("#2563EB"), 12));
        btnOpenMap.setHorizontalTextPosition(SwingConstants.LEFT);
        btnOpenMap.setIconTextGap(5);
        btnOpenMap.setFont(Theme.FONT_TINY);
        btnOpenMap.setBorder(new EmptyBorder(6, 12, 6, 12));
        btnOpenMap.addActionListener(e -> openFullMap(0));

        mHead.add(mTitles, BorderLayout.CENTER);
        mHead.add(btnOpenMap, BorderLayout.EAST);

        previewMapPanel = new SpendingMapPanel(false, 20);
        previewMapPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        previewMapPanel.setPreferredSize(new Dimension(350, 185));
        previewMapPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 185));
        previewMapPanel.setOnMapClicked(() -> openFullMap(0));

        JLabel spotsTitle = new JLabel("Địa điểm nổi bật");
        spotsTitle.setFont(Theme.FONT_SECTION);
        spotsTitle.setForeground(Theme.TEXT_MAIN);
        spotsTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        mapPlacesList = new JPanel();
        mapPlacesList.setOpaque(false);
        mapPlacesList.setLayout(new BoxLayout(mapPlacesList, BoxLayout.Y_AXIS));
        mapPlacesList.setAlignmentX(Component.LEFT_ALIGNMENT);

        mapCard.add(mHead);
        mapCard.add(Box.createVerticalStrut(12));
        mapCard.add(previewMapPanel);
        mapCard.add(Box.createVerticalStrut(14));
        mapCard.add(spotsTitle);
        mapCard.add(Box.createVerticalStrut(6));
        mapCard.add(mapPlacesList);
        subMapSection.add(mapCard);

        stack.add(subCatSection);
        stack.add(subMapSection);

        p.add(Theme.slimScroll(stack), BorderLayout.CENTER);
        return p;
    }

    // ==================== 2B. FULL MAP PAGE (activity_full_map.xml) ====================

    private JPanel buildFullMapPage() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Theme.BG_ROOT);

        JPanel topBar = new JPanel(new BorderLayout(8, 0));
        topBar.setOpaque(false);
        topBar.setBorder(new EmptyBorder(14, 14, 0, 14));

        fullMapPanel = new SpendingMapPanel(true, 0);
        fullMapPanel.setShowPriceBadges(true);

        // Floating Top Bar: X Close | Chi tiêu ở đâu | Recenter (exact activity_full_map.xml)
        Theme.RoundButton btnClose = iconCircleBtn(Theme.IconKind.CLOSE_X, Color.WHITE, Theme.TEXT_MAIN);
        btnClose.setPreferredSize(new Dimension(42, 42));
        btnClose.addActionListener(e -> switchPage("ANALYTICS"));

        Theme.RoundPanel centerPill = Theme.whiteCard(20, 7, 18);
        centerPill.setLayout(new BoxLayout(centerPill, BoxLayout.Y_AXIS));
        JLabel tTitle = new JLabel("Chi tiêu ở đâu");
        tTitle.setFont(Theme.FONT_SECTION);
        tTitle.setForeground(Theme.TEXT_MAIN);
        tTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        lblFullMapSub = new JLabel("0 địa điểm · 0đ");
        lblFullMapSub.setFont(Theme.FONT_TINY);
        lblFullMapSub.setForeground(Theme.TEXT_MUTED);
        lblFullMapSub.setAlignmentX(Component.CENTER_ALIGNMENT);
        centerPill.add(tTitle);
        centerPill.add(lblFullMapSub);

        Theme.RoundButton btnRecenter = iconCircleBtn(Theme.IconKind.UNDO, Color.WHITE, Theme.PRIMARY_DEEP);
        btnRecenter.setPreferredSize(new Dimension(42, 42));
        btnRecenter.setToolTipText("Về trung tâm");
        btnRecenter.addActionListener(e -> fullMapPanel.recenter());

        topBar.add(btnClose, BorderLayout.WEST);
        topBar.add(centerPill, BorderLayout.CENTER);
        topBar.add(btnRecenter, BorderLayout.EAST);

        // Floating Zoom Controls (+ / -) stacked cleanly on bottom-right above card
        JPanel zoomStack = new JPanel(new GridLayout(2, 1, 0, 6));
        zoomStack.setOpaque(false);
        Theme.RoundButton btnZIn = new Theme.RoundButton("+", 18, Color.WHITE, Theme.TEXT_MAIN, Theme.BORDER);
        btnZIn.setPreferredSize(new Dimension(38, 38));
        btnZIn.setBorder(new EmptyBorder(0, 0, 0, 0));
        btnZIn.addActionListener(e -> fullMapPanel.zoomIn());
        Theme.RoundButton btnZOut = new Theme.RoundButton("−", 18, Color.WHITE, Theme.TEXT_MAIN, Theme.BORDER);
        btnZOut.setPreferredSize(new Dimension(38, 38));
        btnZOut.setBorder(new EmptyBorder(0, 0, 0, 0));
        btnZOut.addActionListener(e -> fullMapPanel.zoomOut());
        zoomStack.add(btnZIn);
        zoomStack.add(btnZOut);

        // Floating Bottom Card: Selected Place Details
        fullMapBottomCard = Theme.whiteCard(20, 12, 14);
        fullMapBottomCard.setLayout(new BorderLayout(12, 0));
        lblFullMapSelBadge = new JLabel();
        JPanel bMid = new JPanel();
        bMid.setOpaque(false);
        bMid.setLayout(new BoxLayout(bMid, BoxLayout.Y_AXIS));
        lblFullMapSelName = new JLabel("Mua sắm");
        lblFullMapSelName.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblFullMapSelName.setForeground(Theme.TEXT_MAIN);
        lblFullMapSelSub = new JLabel("Đoàn Quý Phi, Khuê Trung · 1 lần");
        lblFullMapSelSub.setFont(Theme.FONT_TINY);
        lblFullMapSelSub.setForeground(Theme.TEXT_MUTED);
        bMid.add(lblFullMapSelName);
        bMid.add(Box.createVerticalStrut(2));
        bMid.add(lblFullMapSelSub);

        lblFullMapSelAmt = new JLabel("0đ");
        lblFullMapSelAmt.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblFullMapSelAmt.setForeground(Theme.EXPENSE_DARK);

        fullMapBottomCard.add(lblFullMapSelBadge, BorderLayout.WEST);
        fullMapBottomCard.add(bMid, BorderLayout.CENTER);
        fullMapBottomCard.add(lblFullMapSelAmt, BorderLayout.EAST);

        fullMapPanel.setOnPinSelected((idx, pin) -> bindFullMapSelectedCard(pin));

        JLayeredPane overlay = new JLayeredPane() {
            @Override public void doLayout() {
                int w = getWidth(), h = getHeight();
                fullMapPanel.setBounds(0, 0, w, h);
                topBar.setBounds(0, 0, w, 72);
                zoomStack.setBounds(Math.max(14, w - 54), Math.max(90, h - 180), 40, 82);
                fullMapBottomCard.setBounds(14, Math.max(90, h - 88), Math.max(220, w - 28), 72);
            }
        };
        overlay.add(fullMapPanel, JLayeredPane.DEFAULT_LAYER);
        overlay.add(topBar, JLayeredPane.PALETTE_LAYER);
        overlay.add(zoomStack, JLayeredPane.PALETTE_LAYER);
        overlay.add(fullMapBottomCard, JLayeredPane.PALETTE_LAYER);
        root.add(overlay, BorderLayout.CENTER);
        return root;
    }

    private void openFullMap(int focusIndex) {
        if (latestMapPins.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Chưa có giao dịch có vị trí GPS trong kỳ này.");
            return;
        }
        int safe = Math.max(0, Math.min(focusIndex, latestMapPins.size() - 1));
        fullMapPanel.setPins(latestMapPins, safe);
        long grand = latestMapPins.stream().mapToLong(p -> p.totalAmount).sum();
        lblFullMapSub.setText(latestMapPins.size() + " địa điểm · " + Theme.formatMoney(grand));
        bindFullMapSelectedCard(latestMapPins.get(safe));
        switchPage("FULL_MAP");
    }

    private void bindFullMapSelectedCard(SpendingMapPanel.MapPin pin) {
        if (pin == null) return;
        lblFullMapSelBadge.setIcon(Theme.circleBadgeIcon(pin.icon, pin.color, Color.WHITE, 42));
        lblFullMapSelName.setText(pin.label);
        lblFullMapSelSub.setText(pin.areaName + " · " + pin.txCount + " lần");
        lblFullMapSelAmt.setText(Theme.formatMoney(pin.totalAmount));
        fullMapBottomCard.setVisible(true);
    }

    private Theme.RoundButton granTab(String label, String key) {
        Theme.RoundButton b = new Theme.RoundButton(label, 16, Theme.PILL_CONTAINER, Theme.TEXT_SUB, null);
        b.setBorder(new EmptyBorder(6, 10, 6, 10));
        b.addActionListener(e -> {
            analyticsGranularity = key;
            refreshAnalyticsSection();
        });
        return b;
    }

    // ==================== 4. BUDGETS & TRANSACTIONS PAGE ====================

    private JPanel buildTransactionsPage() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(14, 16, 68, 16));

        JPanel topHeader = new JPanel();
        topHeader.setOpaque(false);
        topHeader.setLayout(new BoxLayout(topHeader, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Ngân sách", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 17));
        title.setForeground(Theme.TEXT_MAIN);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        title.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));

        // Apple UISegmentedControl: Quản lý ngân sách | Duyệt giao dịch
        Theme.RoundPanel seg = new Theme.RoundPanel(new GridLayout(1, 2, 3, 0), 14, Theme.PILL_CONTAINER, null);
        seg.setBorder(new EmptyBorder(3, 3, 3, 3));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        tabTab4Budgets = new Theme.RoundButton("Quản lý ngân sách", 11, Theme.SURFACE, Theme.TEXT_MAIN, null);
        tabTab4Txs = new Theme.RoundButton("Duyệt giao dịch", 11, Theme.PILL_CONTAINER, Theme.TEXT_SUB, null);
        tabTab4Budgets.setFont(Theme.FONT_TINY);
        tabTab4Txs.setFont(Theme.FONT_TINY);
        tabTab4Budgets.setBorder(new EmptyBorder(5, 8, 5, 8));
        tabTab4Txs.setBorder(new EmptyBorder(5, 8, 5, 8));
        tabTab4Budgets.addActionListener(e -> switchTab4Mode(false));
        tabTab4Txs.addActionListener(e -> switchTab4Mode(true));
        seg.add(tabTab4Budgets);
        seg.add(tabTab4Txs);

        topHeader.add(title);
        topHeader.add(Box.createVerticalStrut(10));
        topHeader.add(seg);
        p.add(topHeader, BorderLayout.NORTH);

        // --- Sub-view 1: Quản lý ngân sách (iOS Grouped Card) ---
        JPanel budgetsStack = new JPanel();
        budgetsStack.setOpaque(false);
        budgetsStack.setLayout(new BoxLayout(budgetsStack, BoxLayout.Y_AXIS));
        budgetsStack.setBorder(new EmptyBorder(4, 0, 12, 0));

        Theme.RoundPanel heroCard = Theme.whiteCard(20, 16, 16);
        heroCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 178));
        heroCard.setLayout(new BoxLayout(heroCard, BoxLayout.Y_AXIS));

        JPanel heroTop = new JPanel(new BorderLayout(8, 0));
        heroTop.setOpaque(false);
        heroTop.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroTop.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        JLabel lblHeroSub = new JLabel("Tổng hạn mức tháng " + YearMonth.now(VN_ZONE).getMonthValue() + "/" + YearMonth.now(VN_ZONE).getYear());
        lblHeroSub.setFont(Theme.FONT_SMALL);
        lblHeroSub.setForeground(Theme.TEXT_MUTED);
        lblBudgetStatusPill = new JLabel("Chưa đặt hạn mức", SwingConstants.RIGHT);
        lblBudgetStatusPill.setFont(Theme.FONT_TINY);
        lblBudgetStatusPill.setForeground(Theme.TEXT_MUTED);
        heroTop.add(lblHeroSub, BorderLayout.WEST);
        heroTop.add(lblBudgetStatusPill, BorderLayout.EAST);

        lblBudgetTotalLimit = new JLabel("0đ");
        lblBudgetTotalLimit.setFont(new Font("Segoe UI", Font.BOLD, 24));
        lblBudgetTotalLimit.setForeground(Theme.TEXT_MAIN);
        lblBudgetTotalLimit.setAlignmentX(Component.LEFT_ALIGNMENT);

        pbBudgetTotal = new JProgressBar(0, 100);
        pbBudgetTotal.setValue(0);
        pbBudgetTotal.setAlignmentX(Component.LEFT_ALIGNMENT);
        pbBudgetTotal.setPreferredSize(new Dimension(0, 8));
        pbBudgetTotal.setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));
        pbBudgetTotal.setForeground(Theme.PRIMARY);
        pbBudgetTotal.setBackground(Theme.PILL_CONTAINER);
        pbBudgetTotal.setBorderPainted(false);

        JPanel heroMetrics = new JPanel(new GridLayout(1, 2, 10, 0));
        heroMetrics.setOpaque(false);
        heroMetrics.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroMetrics.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        lblBudgetTotalSpent = new JLabel("0đ");
        lblBudgetTotalRemain = new JLabel("0đ");
        heroMetrics.add(dotMetricCol("Đã chi tháng này", lblBudgetTotalSpent, Theme.EXPENSE));
        heroMetrics.add(dotMetricCol("Còn lại khả dụng", lblBudgetTotalRemain, Theme.INCOME));

        heroCard.add(heroTop);
        heroCard.add(Box.createVerticalStrut(4));
        heroCard.add(lblBudgetTotalLimit);
        heroCard.add(Box.createVerticalStrut(10));
        heroCard.add(pbBudgetTotal);
        heroCard.add(Box.createVerticalStrut(12));
        heroCard.add(heroMetrics);

        Theme.RoundButton btnAddB = Theme.primaryBtn("+ Đặt hạn mức ngân sách");
        btnAddB.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnAddB.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        btnAddB.addActionListener(e -> openSetBudgetDialog());

        budgetsSectionList = new JPanel();
        budgetsSectionList.setOpaque(false);
        budgetsSectionList.setLayout(new BoxLayout(budgetsSectionList, BoxLayout.Y_AXIS));
        budgetsSectionList.setAlignmentX(Component.LEFT_ALIGNMENT);

        budgetsStack.add(heroCard);
        budgetsStack.add(Box.createVerticalStrut(12));
        budgetsStack.add(btnAddB);
        budgetsStack.add(Box.createVerticalStrut(12));
        budgetsStack.add(budgetsSectionList);

        // --- Sub-view 2: Duyệt giao dịch ---
        JPanel txBrowsePanel = new JPanel(new BorderLayout(0, 10));
        txBrowsePanel.setOpaque(false);

        JPanel txTop = new JPanel();
        txTop.setOpaque(false);
        txTop.setLayout(new BoxLayout(txTop, BoxLayout.Y_AXIS));

        txtTxSearch = new Theme.RoundTextField("", "Ghi chú, danh mục, tài khoản, số tiền...");
        txtTxSearch.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtTxSearch.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        txtTxSearch.getDocument().addDocumentListener((SimpleDocListener) this::refreshTransactionsSection);

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        chips.setAlignmentX(Component.LEFT_ALIGNMENT);
        chips.add(txFilterChip("ALL", "Tất cả"));
        chips.add(txFilterChip("EXPENSE", "Chi tiêu"));
        chips.add(txFilterChip("INCOME", "Thu nhập"));
        chips.add(txFilterChip("TRANSFER", "Chuyển ví"));
        Theme.RoundButton btnXlsx = new Theme.RoundButton("Xuất XLSX", 12, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, null);
        btnXlsx.setIcon(Theme.vectorIcon(Theme.IconKind.HOME_BILL, Theme.PRIMARY_DEEP, 12));
        btnXlsx.setIconTextGap(4);
        btnXlsx.setFont(Theme.FONT_TINY);
        btnXlsx.setBorder(new EmptyBorder(5, 10, 5, 10));
        btnXlsx.addActionListener(e -> exportFilteredTransactionsXlsx());
        chips.add(btnXlsx);

        txCatChipsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        txCatChipsRow.setOpaque(false);
        txCatChipsRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        txTop.add(txtTxSearch);
        txTop.add(Box.createVerticalStrut(8));
        txTop.add(chips);
        txTop.add(Box.createVerticalStrut(4));
        txTop.add(txCatChipsRow);
        txBrowsePanel.add(txTop, BorderLayout.NORTH);

        txCardsGrid = new JPanel(new GridLayout(0, 2, 10, 10));
        txCardsGrid.setOpaque(false);
        JPanel gridWrap = new JPanel(new BorderLayout());
        gridWrap.setOpaque(false);
        gridWrap.add(txCardsGrid, BorderLayout.NORTH);
        txBrowsePanel.add(Theme.slimScroll(gridWrap), BorderLayout.CENTER);

        tab4SubBody.setOpaque(false);
        tab4SubBody.add(Theme.slimScroll(budgetsStack), "BUDGETS");
        tab4SubBody.add(txBrowsePanel, "TXS");
        p.add(tab4SubBody, BorderLayout.CENTER);
        switchTab4Mode(false);
        return p;
    }

    private void switchTab4Mode(boolean toTx) {
        tab4SubCards.show(tab4SubBody, toTx ? "TXS" : "BUDGETS");
        Theme.styleIosSegment(tabTab4Budgets, !toTx);
        Theme.styleIosSegment(tabTab4Txs, toTx);
    }

    private Theme.RoundButton txFilterChip(String key, String label) {
        Theme.RoundButton b = Theme.softBtn(label);
        b.setFont(Theme.FONT_TINY);
        b.setBorder(new EmptyBorder(5, 11, 5, 11));
        b.addActionListener(e -> {
            txTypeFilter = key;
            refreshTransactionsSection();
        });
        txFilterChips.put(key, b);
        return b;
    }

    // ==================== 4. WALLETS & BUDGETS PAGE (activity_wallets.xml) ====================

    private JPanel buildWalletsPage() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(16, 16, 8, 16));

        JLabel title = new JLabel("Tài khoản & Ví tiền");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_MAIN);
        p.add(title, BorderLayout.NORTH);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Account Balance & Period Stats Card (Tháng này | Năm nay | Tất cả + < tháng MM năm YYYY > + Thu / Chi / Tiết kiệm)
        Theme.RoundPanel balCard = Theme.whiteCard(22, 14, 16);
        balCard.setLayout(new BoxLayout(balCard, BoxLayout.Y_AXIS));
        balCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        balCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 242));

        // 1. Period Segment: Tháng này | Năm nay | Tất cả
        Theme.RoundPanel periodSeg = new Theme.RoundPanel(new GridLayout(1, 3, 4, 0), 18, Theme.PILL_CONTAINER, Theme.BORDER);
        periodSeg.setBorder(new EmptyBorder(3, 3, 3, 3));
        periodSeg.setAlignmentX(Component.CENTER_ALIGNMENT);
        periodSeg.setMaximumSize(new Dimension(280, 36));
        for (String[] pm : new String[][]{{"MONTH", "Tháng này"}, {"YEAR", "Năm nay"}, {"ALL", "Tất cả"}}) {
            Theme.RoundButton b = new Theme.RoundButton(pm[1], 14, Theme.PILL_CONTAINER, Theme.TEXT_SUB, null);
            b.setFont(new Font("Segoe UI", Font.BOLD, 11));
            b.setBorder(new EmptyBorder(5, 8, 5, 8));
            b.addActionListener(e -> {
                walletPeriodMode = pm[0];
                refreshWalletsSection();
            });
            walletPeriodBtns.put(pm[0], b);
            periodSeg.add(b);
        }

        // 2. Prev / Label / Next navigation row (< tháng 12 năm 2026 >)
        JPanel navRow = new JPanel(new BorderLayout(8, 0));
        navRow.setOpaque(false);
        navRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        navRow.setMaximumSize(new Dimension(280, 30));

        btnWalletPrevPeriod = new Theme.RoundButton("", 12, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, Theme.BORDER);
        btnWalletPrevPeriod.setIcon(Theme.vectorIcon(Theme.IconKind.CHEVRON_L, Theme.PRIMARY_DEEP, 14));
        btnWalletPrevPeriod.setBorder(new EmptyBorder(4, 9, 4, 9));
        btnWalletPrevPeriod.addActionListener(e -> {
            if ("MONTH".equals(walletPeriodMode)) walletViewYm = walletViewYm.minusMonths(1);
            else if ("YEAR".equals(walletPeriodMode)) walletViewYm = walletViewYm.minusYears(1);
            refreshWalletsSection();
        });

        lblWalletPeriodTitle = new JLabel("tháng " + walletViewYm.getMonthValue() + " năm " + walletViewYm.getYear(), SwingConstants.CENTER);
        lblWalletPeriodTitle.setFont(Theme.FONT_BOLD);
        lblWalletPeriodTitle.setForeground(Theme.TEXT_MAIN);

        btnWalletNextPeriod = new Theme.RoundButton("", 12, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, Theme.BORDER);
        btnWalletNextPeriod.setIcon(Theme.vectorIcon(Theme.IconKind.CHEVRON_R, Theme.PRIMARY_DEEP, 14));
        btnWalletNextPeriod.setBorder(new EmptyBorder(4, 9, 4, 9));
        btnWalletNextPeriod.addActionListener(e -> {
            if ("MONTH".equals(walletPeriodMode)) walletViewYm = walletViewYm.plusMonths(1);
            else if ("YEAR".equals(walletPeriodMode)) walletViewYm = walletViewYm.plusYears(1);
            refreshWalletsSection();
        });

        navRow.add(btnWalletPrevPeriod, BorderLayout.WEST);
        navRow.add(lblWalletPeriodTitle, BorderLayout.CENTER);
        navRow.add(btnWalletNextPeriod, BorderLayout.EAST);

        // 3. Center Total Balance + Hide/Show toggle
        JPanel subBalRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        subBalRow.setOpaque(false);
        subBalRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel subBal = new JLabel("Tổng số dư (Wallet & Bank)");
        subBal.setFont(Theme.FONT_SMALL);
        subBal.setForeground(Theme.TEXT_MUTED);
        JLabel eyeBal = new JLabel(Theme.vectorIcon(Theme.IconKind.EYE, Theme.TEXT_MUTED, 15));
        eyeBal.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        eyeBal.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                hideAmounts = !hideAmounts;
                refreshHomeSection();
                refreshWalletsSection();
            }
        });
        subBalRow.add(subBal);
        subBalRow.add(eyeBal);

        lblWalletTotalBalance = new JLabel("0đ", SwingConstants.CENTER);
        lblWalletTotalBalance.setFont(new Font("Segoe UI", Font.BOLD, 28));
        lblWalletTotalBalance.setForeground(Theme.TEXT_MAIN);
        lblWalletTotalBalance.setAlignmentX(Component.CENTER_ALIGNMENT);

        // 4. 3-column metrics: Thu nhập | Chi tiêu | Tỷ lệ tiết kiệm
        JPanel metricsRow = new JPanel(new GridLayout(1, 3, 6, 0));
        metricsRow.setOpaque(false);
        metricsRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        metricsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));

        lblWalletTotalIncome = new JLabel("0đ", SwingConstants.CENTER);
        lblWalletTotalExpense = new JLabel("0đ", SwingConstants.CENTER);
        lblWalletSavingsRate = new JLabel("0%", SwingConstants.CENTER);
        metricsRow.add(dotMetricCol("Thu nhập", lblWalletTotalIncome, Theme.INCOME));
        metricsRow.add(dotMetricCol("Chi tiêu", lblWalletTotalExpense, Theme.EXPENSE));
        metricsRow.add(dotMetricCol("Tỷ lệ tiết kiệm", lblWalletSavingsRate, Theme.PRIMARY_DEEP));

        balCard.add(periodSeg);
        balCard.add(Box.createVerticalStrut(10));
        balCard.add(navRow);
        balCard.add(Box.createVerticalStrut(10));
        balCard.add(subBalRow);
        balCard.add(Box.createVerticalStrut(2));
        balCard.add(lblWalletTotalBalance);
        balCard.add(Box.createVerticalStrut(10));
        balCard.add(metricsRow);
        stack.add(balCard);
        stack.add(Box.createVerticalStrut(14));

        // Section: Tài khoản (Wallet & Bank)
        JPanel secW = new JPanel();
        secW.setOpaque(false);
        secW.setLayout(new BoxLayout(secW, BoxLayout.Y_AXIS));
        secW.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel accHeader = new JPanel(new BorderLayout(8, 0));
        accHeader.setOpaque(false);
        accHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        accHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        lblWalletCountHeader = new JLabel("Tài khoản (0)");
        lblWalletCountHeader.setFont(Theme.FONT_SECTION);
        lblWalletCountHeader.setForeground(Theme.TEXT_MAIN);

        JPanel wBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        wBtns.setOpaque(false);
        Theme.RoundButton btnTr = Theme.softBtn("Chuyển tiền");
        btnTr.setIcon(Theme.vectorIcon(Theme.IconKind.TRANSFER, Theme.PRIMARY_DEEP, 14));
        btnTr.setIconTextGap(5);
        btnTr.setForeground(Theme.PRIMARY_DEEP);
        btnTr.setBorder(new EmptyBorder(6, 10, 6, 10));
        btnTr.addActionListener(e -> openTransferDialog());
        Theme.RoundButton btnAddW = Theme.solidBlueBtn("+ Thêm");
        btnAddW.setBorder(new EmptyBorder(6, 12, 6, 12));
        btnAddW.addActionListener(e -> openCreateWalletDialog());
        wBtns.add(btnTr);
        wBtns.add(btnAddW);
        accHeader.add(lblWalletCountHeader, BorderLayout.WEST);
        accHeader.add(wBtns, BorderLayout.EAST);

        secW.add(accHeader);
        secW.add(Box.createVerticalStrut(8));

        walletsSectionList = new JPanel();
        walletsSectionList.setOpaque(false);
        walletsSectionList.setLayout(new BoxLayout(walletsSectionList, BoxLayout.Y_AXIS));
        walletsSectionList.setAlignmentX(Component.LEFT_ALIGNMENT);
        secW.add(walletsSectionList);

        stack.add(secW);

        p.add(Theme.slimScroll(stack), BorderLayout.CENTER);
        return p;
    }

    private JPanel dotMetricCol(String title, JLabel valLbl, Color dotColor) {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

        JPanel head = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        head.setOpaque(false);
        JPanel dot = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(dotColor);
                g2.fillOval(0, 2, 7, 7);
                g2.dispose();
            }
        };
        dot.setOpaque(false);
        dot.setPreferredSize(new Dimension(8, 11));
        JLabel t = new JLabel(title);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        t.setForeground(Theme.TEXT_MUTED);
        head.add(dot);
        head.add(t);

        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        valLbl.setForeground(Theme.TEXT_MAIN);
        valLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        col.add(head);
        col.add(Box.createVerticalStrut(2));
        col.add(valLbl);
        return col;
    }

    private Theme.RoundPanel miniFlowCard(String lbl, JLabel val, Color bg, Color fg) {
        Theme.RoundPanel c = new Theme.RoundPanel(14, bg, null);
        c.setBorder(new EmptyBorder(10, 12, 10, 12));
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(lbl);
        t.setFont(Theme.FONT_TINY);
        t.setForeground(fg);
        val.setFont(Theme.FONT_BOLD);
        val.setForeground(Theme.TEXT_MAIN);
        c.add(t);
        c.add(Box.createVerticalStrut(2));
        c.add(val);
        return c;
    }

    // ==================== 5. PROFILE PAGE (activity_profile.xml) ====================

    private JPanel buildProfilePage() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(16, 16, 14, 16));

        JPanel tWrap = new JPanel(new BorderLayout());
        tWrap.setOpaque(false);
        tWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        tWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        JLabel title = new JLabel("Hồ sơ cá nhân");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_MAIN);
        tWrap.add(title, BorderLayout.WEST);
        p.add(tWrap);
        p.add(Box.createVerticalStrut(12));

        // Hero Card matching activity_profile.xml lines 31-145
        Theme.RoundPanel heroCard = Theme.whiteCard(18, 16, 16);
        heroCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        heroCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 265));
        heroCard.setLayout(new BoxLayout(heroCard, BoxLayout.Y_AXIS));

        // Avatar with camera overlay badge
        JLayeredPane avaWrap = new JLayeredPane();
        avaWrap.setPreferredSize(new Dimension(86, 86));
        avaWrap.setMaximumSize(new Dimension(86, 86));
        avaWrap.setAlignmentX(Component.CENTER_ALIGNMENT);
        avaWrap.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        lblProfileAvatar = new JLabel(Theme.circularAvatar(null, "U", 82));
        lblProfileAvatar.setBounds(2, 2, 82, 82);
        JLabel camBadge = new JLabel(Theme.circleBadgeIcon(Theme.IconKind.CAMERA, Theme.PRIMARY_DEEP, Color.WHITE, 26));
        camBadge.setBounds(58, 58, 26, 26);

        avaWrap.add(lblProfileAvatar, JLayeredPane.DEFAULT_LAYER);
        avaWrap.add(camBadge, JLayeredPane.PALETTE_LAYER);
        avaWrap.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { chooseAndUploadAvatar(); }
        });

        JLabel hintAva = new JLabel("Chạm ảnh để tải hoặc đổi ảnh đại diện");
        hintAva.setFont(Theme.FONT_TINY);
        hintAva.setForeground(Theme.PRIMARY_DEEP);
        hintAva.setAlignmentX(Component.CENTER_ALIGNMENT);
        hintAva.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        hintAva.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { chooseAndUploadAvatar(); }
        });

        lblProfileName = new JLabel("tuan");
        lblProfileName.setFont(new Font("Segoe UI", Font.BOLD, 19));
        lblProfileName.setForeground(Theme.TEXT_MAIN);
        lblProfileName.setAlignmentX(Component.CENTER_ALIGNMENT);

        lblProfileEmail = new JLabel("@tuan");
        lblProfileEmail.setFont(Theme.FONT_SMALL);
        lblProfileEmail.setForeground(Theme.TEXT_MUTED);
        lblProfileEmail.setAlignmentX(Component.CENTER_ALIGNMENT);

        // 3 Compact Stats pill inside Hero Card
        Theme.RoundPanel statsPill = new Theme.RoundPanel(new GridLayout(1, 3, 0, 0), 16, Theme.PILL_CONTAINER, null);
        statsPill.setBorder(new EmptyBorder(10, 6, 10, 6));
        statsPill.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        lblStatTxCount = new JLabel("0", SwingConstants.CENTER);
        lblStatWalletCount = new JLabel("0", SwingConstants.CENTER);
        lblStatBudgetCount = new JLabel("0", SwingConstants.CENTER);
        statsPill.add(statCol(lblStatTxCount, "Giao dịch", () -> {
            switchTab4Mode(true);
            switchPage("TXS");
        }));
        statsPill.add(statCol(lblStatWalletCount, "Ví tiền", () -> switchPage("WALLETS")));
        statsPill.add(statCol(lblStatBudgetCount, "Ngân sách", () -> {
            switchTab4Mode(false);
            switchPage("TXS");
        }));

        heroCard.add(avaWrap);
        heroCard.add(Box.createVerticalStrut(6));
        heroCard.add(hintAva);
        heroCard.add(Box.createVerticalStrut(8));
        heroCard.add(lblProfileName);
        heroCard.add(Box.createVerticalStrut(2));
        heroCard.add(lblProfileEmail);
        heroCard.add(Box.createVerticalStrut(12));
        heroCard.add(statsPill);

        p.add(heroCard);
        p.add(Box.createVerticalStrut(12));

        // Chỉ hiển thị cho tài khoản có role = ADMIN
        adminEntryWrap = new JPanel();
        adminEntryWrap.setOpaque(false);
        adminEntryWrap.setLayout(new BoxLayout(adminEntryWrap, BoxLayout.Y_AXIS));
        adminEntryWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        Theme.RoundPanel adminCard = new Theme.RoundPanel(new BorderLayout(), 18, Color.decode("#EEF2FF"), Color.decode("#C7D2FE"));
        adminCard.setBorder(new EmptyBorder(4, 12, 4, 12));
        adminCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        adminCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        JLabel admPill = new JLabel("ADMIN");
        admPill.setFont(new Font("Segoe UI", Font.BOLD, 10));
        admPill.setForeground(Color.decode("#4F46E5"));
        admPill.setOpaque(true);
        admPill.setBackground(Color.decode("#E0E7FF"));
        admPill.setBorder(new EmptyBorder(2, 7, 2, 7));
        adminCard.add(settingRow("Vào trang Quản trị hệ thống", Theme.IconKind.LOCK, Color.decode("#4F46E5"), admPill, () -> switchPage("ADMIN")), BorderLayout.CENTER);
        adminEntryWrap.add(adminCard);
        adminEntryWrap.add(Box.createVerticalStrut(12));
        adminEntryWrap.setVisible(isCurrentUserAdmin());
        p.add(adminEntryWrap);

        lblUnreadNotif = new JLabel("0 mới");
        lblUnreadNotif.setFont(Theme.FONT_TINY);
        lblUnreadNotif.setForeground(Theme.PRIMARY_DEEP);

        Theme.RoundPanel menuCard = Theme.whiteCard(18, 6, 12);
        menuCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        menuCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 386));
        menuCard.setLayout(new BoxLayout(menuCard, BoxLayout.Y_AXIS));

        menuCard.add(settingRow("Chỉnh sửa hồ sơ", Theme.IconKind.PROFILE, Theme.PRIMARY_DEEP, null, this::openEditProfileDialog));
        menuCard.add(divider());
        menuCard.add(settingRow("Đổi mật khẩu", Theme.IconKind.LOCK, Theme.PRIMARY_DEEP, null, this::openChangePasswordDialog));
        menuCard.add(divider());
        menuCard.add(settingRow("Thông báo hệ thống", Theme.IconKind.BELL, Theme.WARN, lblUnreadNotif, this::openNotificationsSheet));
        menuCard.add(divider());
        menuCard.add(settingRow("Đồng bộ dữ liệu ngay", Theme.IconKind.UNDO, Theme.INCOME, null, this::loadDashboard));
        menuCard.add(divider());
        menuCard.add(settingRow("Quản lý danh mục Thu / Chi", Theme.IconKind.TAG, Color.decode("#0EA5E9"), null, this::openCategoriesSheet));
        menuCard.add(divider());
        menuCard.add(settingRow("Xuất sao kê Excel (.xlsx)", Theme.IconKind.HOME_BILL, Theme.PRIMARY_DEEP, null, this::exportFilteredTransactionsXlsx));
        menuCard.add(divider());
        menuCard.add(settingRow("Đánh giá ứng dụng", Theme.IconKind.STAR, Color.decode("#8B5CF6"), null, this::openSendReviewDialog));
        menuCard.add(divider());
        menuCard.add(settingRow("Kết nối TCP Client – Server (Port 9090)", Theme.IconKind.TRANSFER, Theme.PRIMARY_DEEP, null, tcpDialog::showDialog));

        p.add(menuCard);
        p.add(Box.createVerticalStrut(12));

        Theme.RoundButton btnLogout = new Theme.RoundButton("Đăng xuất tài khoản", 18, Theme.EXPENSE_SOFT, Theme.EXPENSE_DARK, null);
        btnLogout.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btnLogout.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnLogout.addActionListener(e -> {
            stopSessionHeartbeat();
            new Thread(transport::logoutQuickSync, "mywallet-logout").start();
            onLogout.run();
        });
        p.add(btnLogout);

        JPanel outer = new JPanel(new BorderLayout());
        outer.setOpaque(false);
        outer.add(Theme.slimScroll(p), BorderLayout.CENTER);
        return outer;
    }

    private JPanel statCol(JLabel val, String cap, Runnable onClick) {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        val.setFont(new Font("Segoe UI", Font.BOLD, 16));
        val.setForeground(Theme.PRIMARY_DEEP);
        val.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel c = new JLabel(cap);
        c.setFont(Theme.FONT_TINY);
        c.setForeground(Theme.TEXT_MUTED);
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        col.add(val);
        col.add(c);
        if (onClick != null) {
            col.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            col.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
        }
        return col;
    }

    private JPanel settingRow(String title, Theme.IconKind kind, Color fg, JComponent rightBadge, Runnable action) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(8, 6, 8, 6));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        JLabel ic = new JLabel(Theme.circleBadgeIcon(kind, Theme.SURFACE_SOFT, fg, 30));
        JLabel txt = new JLabel(title);
        txt.setFont(Theme.FONT_BOLD);
        txt.setForeground(Theme.TEXT_MAIN);

        JPanel rPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        rPanel.setOpaque(false);
        if (rightBadge != null) rPanel.add(rightBadge);
        JLabel arrow = new JLabel(Theme.vectorIcon(Theme.IconKind.CHEVRON_R, Theme.TEXT_MUTED, 14));
        rPanel.add(arrow);

        row.add(ic, BorderLayout.WEST);
        row.add(txt, BorderLayout.CENTER);
        row.add(rPanel, BorderLayout.EAST);
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { action.run(); }
        });
        return row;
    }

    private JSeparator divider() {
        JSeparator s = new JSeparator();
        s.setForeground(Theme.BORDER);
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return s;
    }

    // ==================== REFRESH DATA INTO SECTIONS ====================

    private void refreshAllViews() {
        String full = Theme.str(user.get("fullName"));
        String uname = Theme.str(user.get("username"));
        String display = full.isBlank() ? uname : full;
        String avatar = Theme.str(user.get("avatarUrl"));
        String role = Theme.str(user.get("role"));

        lblGreeting.setText(Theme.vietnamGreeting());
        lblGreeting.setIcon(Theme.vectorIcon(Theme.isDaytimeVn() ? Theme.IconKind.SUN : Theme.IconKind.MOON, Color.decode("#F59E0B"), 16));
        lblDisplayName.setText(display);
        lblHomeAvatar.setIcon(Theme.circularAvatar(avatar, display, 48));

        lblProfileAvatar.setIcon(Theme.circularAvatar(avatar, display, 82));
        lblProfileName.setText(display);
        lblProfileEmail.setText("@" + uname + " · " + role + " · " + Theme.str(user.get("email")));
        lblStatTxCount.setText(String.valueOf(transactions.size()));
        lblStatWalletCount.setText(String.valueOf(wallets.size()));
        lblStatBudgetCount.setText(String.valueOf(budgets.size()));

        long unread = notifications.stream().filter(n -> !Boolean.TRUE.equals(n.get("read"))).count();
        lblUnreadNotif.setText(unread + " mới");
        syncAdminEntryVisibility();

        refreshHomeSection();
        refreshAnalyticsSection();
        refreshTransactionsSection();
        refreshWalletsSection();
        refreshBudgetsSection();
    }

    private void refreshHomeSection() {
        Theme.styleIosSegment(btnModeDay, !homeMonthMode);
        Theme.styleIosSegment(btnModeMonth, homeMonthMode);
        btnModeMonth.setIcon(Theme.vectorIcon(Theme.IconKind.GRID_4, Theme.TEXT_MAIN, 12));

        homeWalletChips.removeAll();
        homeWalletChips.add(walletChipBtn("ALL", "Tất cả", Theme.IconKind.WALLETS, homeWalletFilter, k -> {
            homeWalletFilter = k;
            refreshHomeSection();
        }));
        for (Map<String, Object> w : wallets) {
            String n = Theme.str(w.get("name"));
            Theme.IconKind ik = "BANK".equalsIgnoreCase(Theme.str(w.get("walletType"))) ? Theme.IconKind.BANK : Theme.IconKind.CASH;
            homeWalletChips.add(walletChipBtn(n, n, ik, homeWalletFilter, k -> {
                homeWalletFilter = k;
                refreshHomeSection();
            }));
        }
        homeWalletChips.revalidate();
        homeWalletChips.repaint();

        calendarWidget.setTransactions(transactions, homeWalletFilter);

        LocalDate today = LocalDate.now(VN_ZONE);
        String todayStr = today.toString();
        String selectedDayStr = calendarWidget.getSelectedDate().toString();
        String monthPrefix = calendarWidget.getVisibleMonth().toString();

        long todayExp = 0L;
        long periodInc = 0L;
        long periodExp = 0L;
        List<Map<String, Object>> filtered = new ArrayList<>();

        for (Map<String, Object> tx : transactions) {
            String wn = Theme.str(tx.get("wallet"));
            if (!"ALL".equals(homeWalletFilter) && !homeWalletFilter.equalsIgnoreCase(wn)) continue;
            String d = Theme.str(tx.get("date"));
            long amt = Theme.num(tx.get("amount"));
            String cat = Theme.str(tx.get("category"));

            if (d.equals(todayStr) && amt < 0 && !"Chuyển tiền".equalsIgnoreCase(cat)) {
                todayExp += Math.abs(amt);
            }

            boolean matchSummary = homeMonthMode ? d.startsWith(monthPrefix) : d.equals(selectedDayStr);
            if (matchSummary && !"Chuyển tiền".equalsIgnoreCase(cat)) {
                if (amt >= 0) periodInc += amt;
                else periodExp += Math.abs(amt);
            }
            if (d.equals(selectedDayStr)) {
                filtered.add(tx);
            }
        }

        if (todayExp == 0) {
            pillTodayBadge.setText("Hôm nay chưa chi tiêu");
            pillTodayBadge.setStyle(Theme.INCOME_BG, Color.decode("#16A34A"), null);
        } else {
            pillTodayBadge.setText("Hôm nay chi: -" + Theme.formatMoney(todayExp));
            pillTodayBadge.setStyle(Theme.EXPENSE_BG, Theme.EXPENSE_DARK, null);
        }
        pillCountBadge.setText(filtered.size() + "/" + transactions.size());

        lblHomeExpense.setText(hideAmounts ? "••••••" : Theme.formatMoney(periodExp));
        lblHomeIncome.setText(hideAmounts ? "••••••" : Theme.formatMoney(periodInc));

        homeTxList.removeAll();
        if (filtered.isEmpty()) {
            homeTxList.add(apkEmptyState());
        } else {
            for (Map<String, Object> tx : filtered) {
                homeTxList.add(buildTxCard(tx));
                homeTxList.add(Box.createVerticalStrut(8));
            }
        }
        homeTxList.revalidate();
        homeTxList.repaint();
    }

    private JPanel apkEmptyState() {
        JPanel empty = new JPanel();
        empty.setOpaque(false);
        empty.setAlignmentX(Component.LEFT_ALIGNMENT);
        empty.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
        empty.setBorder(new EmptyBorder(24, 10, 20, 10));

        JLabel ic = new JLabel(Theme.vectorIcon(Theme.IconKind.INBOX, Color.decode("#A5CDF1"), 58));
        ic.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel lbl = new JLabel("Không có giao dịch");
        lbl.setFont(Theme.FONT_SECTION);
        lbl.setForeground(Theme.TEXT_MAIN);
        lbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        empty.add(ic);
        empty.add(Box.createVerticalStrut(10));
        empty.add(lbl);
        return empty;
    }

    private Theme.RoundButton walletChipBtn(String key, String label, Theme.IconKind kind, String activeKey, java.util.function.Consumer<String> onClick) {
        boolean active = key.equalsIgnoreCase(activeKey);
        Theme.RoundButton b = active ? Theme.activeChipBtn(label) : Theme.softBtn(label);
        b.setIcon(Theme.vectorIcon(kind, active ? Color.WHITE : Theme.TEXT_MUTED, 14));
        b.setIconTextGap(6);
        b.setFont(Theme.FONT_SMALL);
        b.setBorder(new EmptyBorder(6, 12, 6, 12));
        b.addActionListener(e -> onClick.accept(key));
        return b;
    }

    private void refreshAnalyticsSection() {
        Theme.styleIosSegment(btnGranWeek, "WEEK".equals(analyticsGranularity));
        Theme.styleIosSegment(btnGranMonth, "MONTH".equals(analyticsGranularity));
        Theme.styleIosSegment(btnGranYear, "YEAR".equals(analyticsGranularity));

        Theme.styleIosSegment(btnChartExp, !chartIncomeMode);
        Theme.styleIosSegment(btnChartInc, chartIncomeMode);

        chartWalletChips.removeAll();
        chartWalletChips.add(walletChipBtn("ALL", "Tất cả", Theme.IconKind.WALLETS, chartWalletFilter, k -> {
            chartWalletFilter = k;
            refreshAnalyticsSection();
        }));
        for (Map<String, Object> w : wallets) {
            String n = Theme.str(w.get("name"));
            Theme.IconKind ik = "BANK".equalsIgnoreCase(Theme.str(w.get("walletType"))) ? Theme.IconKind.BANK : Theme.IconKind.CASH;
            chartWalletChips.add(walletChipBtn(n, n, ik, chartWalletFilter, k -> {
                chartWalletFilter = k;
                refreshAnalyticsSection();
            }));
        }
        chartWalletChips.revalidate();
        chartWalletChips.repaint();

        Theme.styleIosSegment(btnModePercent, !chartShowAmount);
        Theme.styleIosSegment(btnModeAmount, chartShowAmount);

        LocalDate today = LocalDate.now(VN_ZONE);
        LocalDate weekMon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekSun = weekMon.plusDays(6);
        String monthPrefix = YearMonth.from(today).toString();
        String yearPrefix = String.valueOf(today.getYear());

        long incSum = 0L;
        long expSum = 0L;
        Map<String, Long> totals = new LinkedHashMap<>();
        for (Map<String, Object> tx : transactions) {
            if (!"ALL".equals(chartWalletFilter) && !chartWalletFilter.equalsIgnoreCase(Theme.str(tx.get("wallet")))) continue;
            String cat = Theme.str(tx.get("category"));
            if ("Chuyển tiền".equalsIgnoreCase(cat)) continue;

            String dStr = Theme.str(tx.get("date"));
            boolean inRange = switch (analyticsGranularity) {
                case "WEEK" -> {
                    try {
                        LocalDate d = LocalDate.parse(dStr);
                        yield !d.isBefore(weekMon) && !d.isAfter(weekSun);
                    } catch (Exception e) { yield false; }
                }
                case "YEAR" -> dStr.startsWith(yearPrefix);
                default -> dStr.startsWith(monthPrefix);
            };
            if (!inRange) continue;

            long amt = Theme.num(tx.get("amount"));
            if (amt >= 0) incSum += amt;
            else expSum += Math.abs(amt);
            if (chartIncomeMode && amt > 0) totals.merge(cat, amt, Long::sum);
            if (!chartIncomeMode && amt < 0) totals.merge(cat, Math.abs(amt), Long::sum);
        }

        lblAnalyticsIncome.setText(Theme.formatMoney(incSum));
        lblAnalyticsExpense.setText(Theme.formatMoney(expSum));
        long bal = incSum - expSum;
        lblAnalyticsBalance.setText((bal < 0 ? "-" : "") + Theme.formatMoney(Math.abs(bal)));
        lblAnalyticsBalance.setForeground(bal >= 0 ? Theme.INCOME : Theme.EXPENSE_DARK);
        int rate = incSum > 0 ? (int) Math.max(0, Math.min(100, Math.round((incSum - expSum) * 100.0 / incSum))) : 0;
        lblSavingsRate.setText(incSum > 0 ? (rate + "%") : "—");
        pbSavingsRate.setValue(rate);

        Map<String, Color> catColorMap = new LinkedHashMap<>();
        for (String cname : totals.keySet()) {
            catColorMap.put(cname, categoryColor(cname, chartIncomeMode ? 1 : -1, chartIncomeMode ? "INCOME" : "EXPENSE"));
        }
        List<AnalyticsChartPanel.Slice> slices = chartPanel.setData(chartIncomeMode ? "Tổng thu" : "Tổng chi", totals, catColorMap);
        long grand = Math.max(1L, chartPanel.getTotalAmount());

        lblCategorySummaryTitle.setText(chartIncomeMode ? "Thu nhập theo danh mục" : "Chi tiêu theo danh mục");
        lblCategorySummarySub.setText("Tổng " + Theme.formatMoney(chartPanel.getTotalAmount()) + " · " + slices.size() + " danh mục");

        chartLegendList.removeAll();
        if (slices.isEmpty()) {
            JLabel emp = new JLabel("Chưa có dữ liệu");
            emp.setFont(Theme.FONT_SMALL); emp.setForeground(Theme.TEXT_MUTED);
            chartLegendList.add(emp);
        } else {
            for (AnalyticsChartPanel.Slice s : slices) {
                double pct = s.value * 100.0 / grand;
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setOpaque(false);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
                row.setBorder(new EmptyBorder(3, 0, 3, 0));

                JLabel dot = new JLabel(Theme.circleBadgeIcon(
                        categoryIconForTx(s.label, chartIncomeMode ? 1 : -1, chartIncomeMode ? "INCOME" : "EXPENSE"),
                        s.color, Color.WHITE, 26));
                JLabel name = new JLabel(s.label);
                name.setFont(Theme.FONT_BOLD);
                name.setForeground(Theme.TEXT_MAIN);

                String rightTxt = chartShowAmount ? Theme.formatMoney(s.value) : String.format("%.0f%%", pct);
                JLabel val = new JLabel(rightTxt);
                val.setFont(Theme.FONT_TINY);
                val.setForeground(chartIncomeMode ? Theme.INCOME : Theme.EXPENSE_DARK);

                row.add(dot, BorderLayout.WEST);
                row.add(name, BorderLayout.CENTER);
                row.add(val, BorderLayout.EAST);
                chartLegendList.add(row);
            }
        }
        chartLegendList.revalidate();
        chartLegendList.repaint();

        // Populate Top Transactions Card (matching item_analytics_top_tx.xml)
        analyticsTopTxList.removeAll();
        List<Map<String, Object>> topList = new ArrayList<>();
        for (Map<String, Object> tx : transactions) {
            if (!"ALL".equals(chartWalletFilter) && !chartWalletFilter.equalsIgnoreCase(Theme.str(tx.get("wallet")))) continue;
            if ("Chuyển tiền".equalsIgnoreCase(Theme.str(tx.get("category")))) continue;
            String dStr = Theme.str(tx.get("date"));
            boolean inRange = switch (analyticsGranularity) {
                case "WEEK" -> {
                    try {
                        LocalDate d = LocalDate.parse(dStr);
                        yield !d.isBefore(weekMon) && !d.isAfter(weekSun);
                    } catch (Exception e) { yield false; }
                }
                case "YEAR" -> dStr.startsWith(yearPrefix);
                default -> dStr.startsWith(monthPrefix);
            };
            if (!inRange) continue;
            long a = Theme.num(tx.get("amount"));
            if ((chartIncomeMode && a > 0) || (!chartIncomeMode && a < 0)) {
                topList.add(tx);
            }
        }
        topList.sort((a, b) -> Long.compare(Math.abs(Theme.num(b.get("amount"))), Math.abs(Theme.num(a.get("amount")))));
        if (topList.isEmpty()) {
            JLabel noTx = new JLabel("Chưa có giao dịch trong kỳ");
            noTx.setFont(Theme.FONT_SMALL);
            noTx.setForeground(Theme.TEXT_MUTED);
            analyticsTopTxList.add(noTx);
        } else {
            int limitTop = Math.min(5, topList.size());
            for (int i = 0; i < limitTop; i++) {
                Map<String, Object> tx = topList.get(i);
                long amt = Theme.num(tx.get("amount"));
                String cat = Theme.str(tx.get("category"));
                String typeStr = Theme.str(tx.get("type"));
                Theme.IconKind ik = categoryIconForTx(cat, amt, typeStr);
                Color badgeBg = categoryColor(cat, amt, typeStr);
                JPanel row = new JPanel(new BorderLayout(10, 0));
                row.setOpaque(false);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
                row.setBorder(new EmptyBorder(6, 0, 6, 0));
                row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                row.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) { openTransactionDetail(tx); }
                });

                JLabel ic = new JLabel(Theme.circleBadgeIcon(ik, badgeBg, Color.WHITE, 38));
                JPanel mid = new JPanel();
                mid.setOpaque(false);
                mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
                JLabel t = new JLabel(Theme.str(tx.get("title")));
                t.setFont(Theme.FONT_BOLD);
                t.setForeground(Theme.TEXT_MAIN);
                JLabel sub = new JLabel(cat + " · " + Theme.str(tx.get("wallet")) + " · " + Theme.str(tx.get("date")));
                sub.setFont(Theme.FONT_TINY);
                sub.setForeground(Theme.TEXT_MUTED);
                mid.add(t);
                mid.add(sub);

                JLabel money = new JLabel(hideAmounts ? "••••" : Theme.formatSignedMoney(amt));
                money.setFont(Theme.FONT_BOLD);
                money.setForeground(amt >= 0 ? Theme.INCOME : Theme.EXPENSE_DARK);

                row.add(ic, BorderLayout.WEST);
                row.add(mid, BorderLayout.CENTER);
                row.add(money, BorderLayout.EAST);
                analyticsTopTxList.add(row);
                if (i < limitTop - 1) analyticsTopTxList.add(divider());
            }
        }
        analyticsTopTxList.revalidate();
        analyticsTopTxList.repaint();

        // Update Danh mục | Bản đồ segmented pill + visibility + Where-spent Map Card!
        Theme.styleIosSegment(tabSubCat, !analyticsMapSubTab);
        Theme.styleIosSegment(tabSubMap, analyticsMapSubTab);
        subCatSection.setVisible(!analyticsMapSubTab);
        subMapSection.setVisible(analyticsMapSubTab);

        refreshMapSection(weekMon, weekSun, monthPrefix, yearPrefix, expSum);
    }

    private void refreshMapSection(LocalDate weekMon, LocalDate weekSun, String monthPrefix, String yearPrefix, long periodExp) {
        int expCount = 0;
        int locatedCount = 0;
        Map<String, List<Map<String, Object>>> bySpot = new LinkedHashMap<>();
        List<Map<String, Object>> periodExpenses = new ArrayList<>();

        for (Map<String, Object> tx : transactions) {
            if (!"ALL".equals(chartWalletFilter) && !chartWalletFilter.equalsIgnoreCase(Theme.str(tx.get("wallet")))) continue;
            if ("Chuyển tiền".equalsIgnoreCase(Theme.str(tx.get("category")))) continue;
            String dStr = Theme.str(tx.get("date"));
            boolean inRange = switch (analyticsGranularity) {
                case "WEEK" -> {
                    try {
                        LocalDate d = LocalDate.parse(dStr);
                        yield !d.isBefore(weekMon) && !d.isAfter(weekSun);
                    } catch (Exception e) { yield false; }
                }
                case "YEAR" -> dStr.startsWith(yearPrefix);
                default -> dStr.startsWith(monthPrefix);
            };
            if (!inRange) continue;
            long a = Theme.num(tx.get("amount"));
            if (a >= 0) continue;
            expCount++;
            periodExpenses.add(tx);
            double lat = Theme.dbl(tx.get("latitude"));
            double lng = Theme.dbl(tx.get("longitude"));
            String area = Theme.str(tx.get("locationName"));
            if (lat == 0 && lng == 0 && area.isBlank()) continue;
            locatedCount++;
            if (lat == 0) lat = SpendingMapPanel.DEFAULT_LAT;
            if (lng == 0) lng = SpendingMapPanel.DEFAULT_LNG;
            if (area.isBlank()) area = SpendingMapPanel.DEFAULT_AREA;
            String key = area + "|" + Math.round(lat * 10000) + "," + Math.round(lng * 10000);
            bySpot.computeIfAbsent(key, k -> new ArrayList<>()).add(tx);
        }

        // Nếu giao dịch cũ chưa lưu tọa độ GPS, ghim xung quanh vị trí thực tế đang bật của thiết bị
        DesktopLocationHelper.GeoPoint curLoc = DesktopLocationHelper.getCurrentLocation();
        if (bySpot.isEmpty() && !periodExpenses.isEmpty()) {
            double[][] offsets = {
                    {0.0, 0.0},
                    {0.0022, -0.0014},
                    {-0.0018, -0.0024},
                    {0.0014, 0.0025}
            };
            for (Map<String, Object> tx : periodExpenses) {
                String cat = Theme.str(tx.get("category"));
                int slot = Math.abs(cat.hashCode()) % offsets.length;
                double pLat = curLoc.lat + offsets[slot][0];
                double pLng = curLoc.lng + offsets[slot][1];
                String pName = curLoc.areaName;
                Map<String, Object> copy = new LinkedHashMap<>(tx);
                copy.put("latitude", pLat);
                copy.put("longitude", pLng);
                copy.put("locationName", pName);
                String key = pName + "|" + slot;
                bySpot.computeIfAbsent(key, k -> new ArrayList<>()).add(copy);
            }
        }

        List<SpendingMapPanel.MapPin> pins = new ArrayList<>();
        for (var e : bySpot.entrySet()) {
            List<Map<String, Object>> grp = e.getValue();
            long spotSum = 0;
            long bestAmt = 0;
            String mainCat = Theme.str(grp.get(0).get("category"));
            String area = Theme.str(grp.get(0).get("locationName"));
            if (area.isBlank()) area = SpendingMapPanel.DEFAULT_AREA;
            double lat = Theme.dbl(grp.get(0).get("latitude"));
            double lng = Theme.dbl(grp.get(0).get("longitude"));
            if (lat == 0) lat = SpendingMapPanel.DEFAULT_LAT;
            if (lng == 0) lng = SpendingMapPanel.DEFAULT_LNG;
            String latest = Theme.str(grp.get(0).get("date"));

            for (Map<String, Object> tx : grp) {
                long abs = Math.abs(Theme.num(tx.get("amount")));
                spotSum += abs;
                if (abs >= bestAmt) { bestAmt = abs; mainCat = Theme.str(tx.get("category")); }
                String ds = Theme.str(tx.get("date"));
                if (ds.compareTo(latest) > 0) latest = ds;
            }
            Color col = categoryColor(mainCat, -1, "EXPENSE");
            Theme.IconKind ik = categoryIconForTx(mainCat, -1, "EXPENSE");
            pins.add(new SpendingMapPanel.MapPin(e.getKey(), mainCat, area, lat, lng, spotSum, grp.size(), ik, col, latest));
        }
        pins.sort((a, b) -> Long.compare(b.totalAmount, a.totalAmount));
        latestMapPins = pins;

        previewMapPanel.setPins(pins, 0);
        lblMapWhereSub.setText(pins.size() + " địa điểm · " + locatedCount + "/" + expCount + " giao dịch có vị trí");

        mapPlacesList.removeAll();
        if (pins.isEmpty()) {
            JLabel emp = new JLabel("Chưa có vị trí chi tiêu (hãy ghi chi tiêu mới từ Desktop hoặc Mobile)");
            emp.setFont(Theme.FONT_SMALL);
            emp.setForeground(Theme.TEXT_MUTED);
            emp.setAlignmentX(Component.LEFT_ALIGNMENT);
            emp.setBorder(new EmptyBorder(10, 0, 6, 0));
            mapPlacesList.add(emp);
        } else {
            long denom = Math.max(1L, periodExp);
            for (int i = 0; i < pins.size(); i++) {
                final int idx = i;
                SpendingMapPanel.MapPin pin = pins.get(i);
                JPanel row = new JPanel(new BorderLayout(10, 0));
                row.setOpaque(false);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
                row.setBorder(new EmptyBorder(7, 0, 7, 0));
                row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                row.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) { openFullMap(idx); }
                });

                JLabel ic = new JLabel(Theme.circleBadgeIcon(pin.icon, pin.color, Color.WHITE, 38));
                JPanel mid = new JPanel();
                mid.setOpaque(false);
                mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
                JLabel t = new JLabel(pin.label + " · " + pin.areaName);
                t.setFont(Theme.FONT_BOLD);
                t.setForeground(Theme.TEXT_MAIN);
                JLabel sub = new JLabel(pin.txCount + " lần · Gần nhất " + pin.latestDate);
                sub.setFont(Theme.FONT_TINY);
                sub.setForeground(Theme.TEXT_MUTED);
                mid.add(t);
                mid.add(sub);

                int pct = (int) Math.min(100, Math.round(pin.totalAmount * 100.0 / denom));
                JPanel rightCol = new JPanel();
                rightCol.setOpaque(false);
                rightCol.setLayout(new BoxLayout(rightCol, BoxLayout.Y_AXIS));
                JLabel amtLbl = new JLabel("-" + Theme.formatMoney(pin.totalAmount), SwingConstants.RIGHT);
                amtLbl.setFont(Theme.FONT_BOLD);
                amtLbl.setForeground(Theme.EXPENSE_DARK);
                amtLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
                JLabel pctLbl = new JLabel(pct + "%", SwingConstants.RIGHT);
                pctLbl.setFont(Theme.FONT_TINY);
                pctLbl.setForeground(Theme.TEXT_MUTED);
                pctLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
                rightCol.add(amtLbl);
                rightCol.add(pctLbl);

                row.add(ic, BorderLayout.WEST);
                row.add(mid, BorderLayout.CENTER);
                row.add(rightCol, BorderLayout.EAST);
                mapPlacesList.add(row);
                if (i < pins.size() - 1) mapPlacesList.add(divider());
            }
        }
        mapPlacesList.revalidate();
        mapPlacesList.repaint();
    }

    private Color mapPinColor(String cat) {
        String c = cat != null ? cat.toLowerCase(Locale.ROOT) : "";
        if (c.contains("mua") || c.contains("sắm")) return Color.decode("#EC0068");
        if (c.contains("ăn") || c.contains("uống")) return Color.decode("#22C55E");
        if (c.contains("cà phê")) return Color.decode("#F59E0B");
        if (c.contains("xe") || c.contains("di chuyển")) return Color.decode("#38BDF8");
        if (c.contains("hóa đơn")) return Color.decode("#A855F7");
        return Theme.PRIMARY_DEEP;
    }

    private void refreshTransactionsSection() {
        for (Map.Entry<String, Theme.RoundButton> e : txFilterChips.entrySet()) {
            boolean active = e.getKey().equals(txTypeFilter);
            e.getValue().setStyle(active ? Theme.CHIP_ACTIVE : Theme.SURFACE,
                    active ? Color.WHITE : Theme.TEXT_MAIN, active ? null : Theme.BORDER);
        }

        txCatChipsRow.removeAll();
        Set<String> seenCats = new LinkedHashSet<>();
        for (Map<String, Object> tx : transactions) {
            String c = Theme.str(tx.get("category"));
            if (!c.isEmpty()) seenCats.add(c);
        }
        for (String cName : seenCats) {
            boolean active = cName.equalsIgnoreCase(txCatFilter);
            Theme.RoundButton cb = active ? Theme.activeChipBtn(cName) : Theme.softBtn(cName);
            cb.setFont(Theme.FONT_TINY);
            cb.setBorder(new EmptyBorder(4, 10, 4, 10));
            cb.addActionListener(e -> {
                txCatFilter = cName.equalsIgnoreCase(txCatFilter) ? "" : cName;
                refreshTransactionsSection();
            });
            txCatChipsRow.add(cb);
        }
        txCatChipsRow.revalidate();
        txCatChipsRow.repaint();

        List<Map<String, Object>> filtered = getFilteredBrowseTransactions();
        txCardsGrid.removeAll();
        for (Map<String, Object> tx : filtered) {
            txCardsGrid.add(buildBrowseGridCard(tx));
        }
        if (filtered.isEmpty()) {
            txCardsGrid.setLayout(new BorderLayout());
            txCardsGrid.add(apkEmptyState(), BorderLayout.CENTER);
        } else {
            txCardsGrid.setLayout(new GridLayout(0, 2, 10, 10));
        }
        txCardsGrid.revalidate();
        txCardsGrid.repaint();
    }

    private List<Map<String, Object>> getFilteredBrowseTransactions() {
        String q = txtTxSearch != null ? txtTxSearch.getText().trim().toLowerCase(Locale.ROOT) : "";
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> tx : transactions) {
            String title = Theme.str(tx.get("title"));
            String cat = Theme.str(tx.get("category"));
            String wn = Theme.str(tx.get("wallet"));
            String type = Theme.str(tx.get("type"));
            long amt = Theme.num(tx.get("amount"));
            if (!q.isEmpty() && !(title + " " + cat + " " + wn + " " + Theme.str(tx.get("note")) + " " + Math.abs(amt)).toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            if ("EXPENSE".equals(txTypeFilter) && (amt >= 0 || "TRANSFER".equalsIgnoreCase(type))) continue;
            if ("INCOME".equals(txTypeFilter) && amt <= 0) continue;
            if ("TRANSFER".equals(txTypeFilter) && !"TRANSFER".equalsIgnoreCase(type)) continue;
            if (!txCatFilter.isEmpty() && !txCatFilter.equalsIgnoreCase(cat)) continue;
            out.add(tx);
        }
        return out;
    }

    private void exportFilteredTransactionsXlsx() {
        List<Map<String, Object>> list = getFilteredBrowseTransactions();
        if (list.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Không có giao dịch nào để xuất Excel.");
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("sao_ke_mywallet_" + LocalDate.now(VN_ZONE) + ".xlsx"));
        fc.setFileFilter(new FileNameExtensionFilter("Excel Workbook (*.xlsx)", "xlsx"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            f = new File(f.getAbsolutePath() + ".xlsx");
        }
        try {
            XlsxExporter.exportStatement(f, Theme.str(user.get("username")), list, wallets, budgets);
            JOptionPane.showMessageDialog(this, "Đã xuất " + list.size() + " giao dịch (2 sheet Excel) ra:\n" + f.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Lỗi xuất Excel (.xlsx): " + ex.getMessage());
        }
    }

    private Theme.RoundPanel buildBrowseGridCard(Map<String, Object> tx) {
        long amt = Theme.num(tx.get("amount"));
        String cat = Theme.str(tx.get("category"));
        String type = Theme.str(tx.get("type"));
        Theme.IconKind ik = categoryIconForTx(cat, amt, type);

        Color cardBg = categoryColor(cat, amt, type);

        Theme.RoundPanel card = new Theme.RoundPanel(new BorderLayout(), 22, cardBg, Theme.BORDER);
        card.setPreferredSize(new Dimension(176, 174));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel bigIcon = new JLabel(Theme.vectorIcon(ik, Color.WHITE, 54), SwingConstants.CENTER);
        card.add(bigIcon, BorderLayout.CENTER);

        // Frosted glass bottom footer matching bg_glass_card_bottom in item_browse_transaction_card.xml
        Theme.RoundPanel footer = new Theme.RoundPanel(new BorderLayout(4, 0), 16, new Color(255, 255, 255, 228), null);
        footer.setBorder(new EmptyBorder(7, 10, 7, 10));
        JLabel money = new JLabel(hideAmounts ? "••••" : Theme.formatSignedMoney(amt));
        money.setFont(new Font("Segoe UI", Font.BOLD, 12));
        money.setForeground(Theme.TEXT_MAIN);

        JPanel rightCol = new JPanel();
        rightCol.setOpaque(false);
        rightCol.setLayout(new BoxLayout(rightCol, BoxLayout.Y_AXIS));
        String iso = Theme.str(tx.get("date"));
        String shortD = iso.length() >= 10 ? (Integer.parseInt(iso.substring(8, 10)) + " thg " + Integer.parseInt(iso.substring(5, 7))) : iso;
        JLabel dLbl = new JLabel(shortD);
        dLbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
        dLbl.setForeground(Theme.TEXT_SUB);
        dLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
        JLabel cLbl = new JLabel("• " + cat);
        cLbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
        cLbl.setForeground(Theme.TEXT_MAIN);
        cLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
        rightCol.add(dLbl);
        rightCol.add(cLbl);

        footer.add(money, BorderLayout.WEST);
        footer.add(rightCol, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);

        card.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { openTransactionDetail(tx); }
        });
        return card;
    }

    private void refreshWalletsSection() {
        for (var en : walletPeriodBtns.entrySet()) {
            Theme.styleIosSegment(en.getValue(), en.getKey().equals(walletPeriodMode));
        }
        if ("MONTH".equals(walletPeriodMode)) {
            lblWalletPeriodTitle.setText("tháng " + walletViewYm.getMonthValue() + " năm " + walletViewYm.getYear());
            btnWalletPrevPeriod.setVisible(true);
            btnWalletNextPeriod.setVisible(true);
        } else if ("YEAR".equals(walletPeriodMode)) {
            lblWalletPeriodTitle.setText("năm " + walletViewYm.getYear());
            btnWalletPrevPeriod.setVisible(true);
            btnWalletNextPeriod.setVisible(true);
        } else {
            lblWalletPeriodTitle.setText("Tất cả thời gian");
            btnWalletPrevPeriod.setVisible(false);
            btnWalletNextPeriod.setVisible(false);
        }

        long totBal = 0L;
        for (Map<String, Object> w : wallets) totBal += Theme.num(w.get("balance"));
        String ymPrefix = walletViewYm.toString();
        String yrPrefix = String.valueOf(walletViewYm.getYear());
        long totInc = 0L, totExp = 0L;
        for (Map<String, Object> tx : transactions) {
            if ("Chuyển tiền".equalsIgnoreCase(Theme.str(tx.get("category")))) continue;
            String dStr = Theme.str(tx.get("date"));
            boolean inPeriod = switch (walletPeriodMode) {
                case "MONTH" -> dStr.startsWith(ymPrefix);
                case "YEAR" -> dStr.startsWith(yrPrefix);
                default -> true;
            };
            if (!inPeriod) continue;
            long amt = Theme.num(tx.get("amount"));
            if (amt >= 0) totInc += amt;
            else totExp += Math.abs(amt);
        }
        int savRate = totInc > 0 ? (int) Math.max(0, Math.min(100, Math.round((totInc - totExp) * 100.0 / totInc))) : 0;

        lblWalletTotalBalance.setText(hideAmounts ? "••••••••" : Theme.formatMoney(totBal));
        lblWalletTotalIncome.setText(hideAmounts ? "••••••" : Theme.formatMoney(totInc));
        lblWalletTotalExpense.setText(hideAmounts ? "••••••" : Theme.formatMoney(totExp));
        lblWalletSavingsRate.setText(hideAmounts ? "••%" : (savRate + "%"));
        lblWalletCountHeader.setText("Tài khoản (" + wallets.size() + ")");

        walletsSectionList.removeAll();
        for (int idx = 0; idx < wallets.size(); idx++) {
            Map<String, Object> w = wallets.get(idx);
            Theme.RoundPanel wc = Theme.whiteCard(18, 12, 14);
            wc.setAlignmentX(Component.LEFT_ALIGNMENT);
            wc.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
            wc.setLayout(new BorderLayout(12, 0));
            String wType = Theme.str(w.get("walletType"));
            boolean isBank = "BANK".equalsIgnoreCase(wType);
            boolean isEwallet = "EWALLET".equalsIgnoreCase(wType);
            Color badgeColor = isBank ? Theme.PRIMARY_DEEP : (isEwallet ? Color.decode("#8B5CF6") : Theme.INCOME);
            String typeLabel = isBank ? "Ngân hàng" : (isEwallet ? "Ví điện tử" : "Ví tiền mặt");

            JLabel ic = new JLabel(Theme.circleBadgeIcon(isBank ? Theme.IconKind.BANK : Theme.IconKind.CASH,
                    badgeColor, Color.WHITE, 44));
            JPanel mid = new JPanel();
            mid.setOpaque(false);
            mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
            JLabel n = new JLabel(Theme.str(w.get("name")));
            n.setFont(Theme.FONT_BOLD); n.setForeground(Theme.TEXT_MAIN);
            if (idx == 0) {
                n.setIcon(Theme.vectorIcon(Theme.IconKind.STAR, Color.decode("#F59E0B"), 13));
                n.setHorizontalTextPosition(SwingConstants.LEFT);
                n.setIconTextGap(5);
            }
            JLabel tp = new JLabel(typeLabel + " · " + Theme.str(w.get("currencyCode")));
            tp.setFont(Theme.FONT_TINY); tp.setForeground(Theme.TEXT_MUTED);
            mid.add(n); mid.add(Box.createVerticalStrut(2)); mid.add(tp);

            long wBal = Theme.num(w.get("balance"));
            JLabel bal = new JLabel(hideAmounts ? "••••••" : Theme.formatMoney(wBal));
            bal.setFont(new Font("Segoe UI", Font.BOLD, 15));
            bal.setForeground(wBal < 0 ? Theme.EXPENSE_DARK : Theme.TEXT_MAIN);

            wc.add(ic, BorderLayout.WEST);
            wc.add(mid, BorderLayout.CENTER);
            wc.add(bal, BorderLayout.EAST);
            wc.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            wc.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { openWalletOptions(w); }
            });

            walletsSectionList.add(wc);
            walletsSectionList.add(Box.createVerticalStrut(8));
        }
        walletsSectionList.revalidate();
        walletsSectionList.repaint();
    }

    private void refreshBudgetsSection() {
        long totalLimit = 0;
        long totalSpent = 0;
        int overCount = 0;
        int warnCount = 0;
        for (Map<String, Object> b : budgets) {
            long lim = Math.max(0L, Theme.num(b.get("limitAmount")));
            long sp = Math.max(0L, Theme.num(b.get("spentAmount")));
            totalLimit += lim;
            totalSpent += sp;
            if (lim > 0 && sp > lim) overCount++;
            else if (lim > 0 && sp * 100 >= lim * 80) warnCount++;
        }
        long remain = totalLimit - totalSpent;
        int pct = totalLimit > 0 ? (int) Math.min(100, Math.round(totalSpent * 100.0 / totalLimit)) : 0;
        lblBudgetTotalLimit.setText(Theme.formatMoney(totalLimit));
        lblBudgetTotalSpent.setText(Theme.formatMoney(totalSpent));
        lblBudgetTotalRemain.setText(remain >= 0 ? Theme.formatMoney(remain) : "Vượt " + Theme.formatMoney(-remain));
        lblBudgetTotalRemain.setForeground(remain < 0 ? Theme.EXPENSE : Theme.TEXT_MAIN);
        pbBudgetTotal.setValue(pct);
        if (overCount > 0 || remain < 0) {
            pbBudgetTotal.setForeground(Theme.EXPENSE);
            lblBudgetStatusPill.setText("Vượt " + overCount + " danh mục");
            lblBudgetStatusPill.setForeground(Theme.EXPENSE);
        } else if (warnCount > 0) {
            pbBudgetTotal.setForeground(Theme.WARN);
            lblBudgetStatusPill.setText("Sắp chạm " + warnCount + " danh mục");
            lblBudgetStatusPill.setForeground(Theme.WARN);
        } else if (!budgets.isEmpty()) {
            pbBudgetTotal.setForeground(Theme.INCOME);
            lblBudgetStatusPill.setText("Trong hạn mức (" + pct + "%)");
            lblBudgetStatusPill.setForeground(Theme.INCOME);
        } else {
            pbBudgetTotal.setForeground(Theme.PRIMARY);
            lblBudgetStatusPill.setText("Chưa đặt hạn mức");
            lblBudgetStatusPill.setForeground(Theme.TEXT_MUTED);
        }

        budgetsSectionList.removeAll();
        if (budgets.isEmpty()) {
            budgetsSectionList.add(emptyCard("Chưa đặt hạn mức ngân sách cho tháng này."));
        } else {
            for (Map<String, Object> b : budgets) {
                budgetsSectionList.add(buildBudgetCard(b));
                budgetsSectionList.add(Box.createVerticalStrut(8));
            }
        }
        budgetsSectionList.revalidate();
        budgetsSectionList.repaint();
    }

    private Theme.RoundPanel buildTxCard(Map<String, Object> tx) {
        Theme.RoundPanel card = Theme.whiteCard(18, 11, 14);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
        card.setLayout(new BorderLayout(12, 0));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        long amt = Theme.num(tx.get("amount"));
        String cat = Theme.str(tx.get("category"));
        String type = Theme.str(tx.get("type"));
        boolean isTransfer = "TRANSFER".equalsIgnoreCase(type);

        Theme.IconKind ik = categoryIconForTx(cat, amt, type);
        Color fg = isTransfer ? Theme.PRIMARY_DEEP : (amt >= 0 ? Theme.INCOME : Theme.EXPENSE);
        Color catCol = categoryColor(cat, amt, type);
        Color bg = isTransfer ? Theme.PRIMARY_TINT
                : new Color(catCol.getRed(), catCol.getGreen(), catCol.getBlue(), 34);
        Color icFg = isTransfer ? Theme.PRIMARY_DEEP : catCol;

        JLabel icon = new JLabel(Theme.circleBadgeIcon(ik, bg, icFg, 44));
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(Theme.str(tx.get("title")));
        t.setFont(Theme.FONT_BOLD);
        t.setForeground(Theme.TEXT_MAIN);
        JLabel sub = new JLabel(cat + "  •  " + Theme.str(tx.get("wallet")) + "  •  " + Theme.str(tx.get("time")));
        sub.setFont(Theme.FONT_TINY);
        sub.setForeground(fg);
        mid.add(t);
        mid.add(Box.createVerticalStrut(2));
        mid.add(sub);

        JLabel money = new JLabel(hideAmounts ? "••••" : Theme.formatSignedMoney(amt));
        money.setFont(Theme.FONT_BOLD);
        money.setForeground(fg);

        card.add(icon, BorderLayout.WEST);
        card.add(mid, BorderLayout.CENTER);
        card.add(money, BorderLayout.EAST);
        card.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { openTransactionDetail(tx); }
        });
        return card;
    }

    private Theme.RoundPanel buildBudgetCard(Map<String, Object> b) {
        long spent = Math.max(0L, Theme.num(b.get("spentAmount")));
        long limit = Math.max(1L, Theme.num(b.get("limitAmount")));
        long baseLimit = Math.max(0L, Theme.num(b.get("baseLimit")));
        if (baseLimit == 0L) baseLimit = limit;
        long carryOver = Theme.num(b.get("carryOverAmount"));
        boolean rollover = Boolean.TRUE.equals(b.get("rolloverEnabled"));
        long remain = limit - spent;
        int pct = (int) Math.min(100, Math.round(spent * 100.0 / limit));
        int rawPct = (int) Math.round(spent * 100.0 / limit);
        boolean over = spent > limit;
        boolean near = !over && rawPct >= 80;

        Theme.RoundPanel card = Theme.whiteCard(18, 12, 14);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, rollover ? 124 : 108));
        card.setLayout(new BorderLayout(0, 8));

        String catName = Theme.str(b.get("categoryName"));
        Theme.IconKind ik = categoryIconForTx(catName, -1, "EXPENSE");
        Color catColor = categoryColor(catName, -1, "EXPENSE");
        Color stateColor = over ? Theme.EXPENSE : (near ? Theme.WARN : Theme.PRIMARY);

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        JLabel ic = new JLabel(Theme.circleBadgeIcon(ik, over ? Theme.EXPENSE : catColor, Color.WHITE, 36));
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));

        JPanel nameRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        nameRow.setOpaque(false);
        nameRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel name = new JLabel(catName);
        name.setFont(Theme.FONT_BOLD);
        name.setForeground(Theme.TEXT_MAIN);
        nameRow.add(name);
        if (rollover) {
            nameRow.add(Box.createHorizontalStrut(6));
            JLabel rollTag = new JLabel("Lũy kế");
            rollTag.setFont(Theme.FONT_TINY);
            rollTag.setForeground(carryOver < 0 ? Theme.EXPENSE_DARK : Theme.PRIMARY_DEEP);
            rollTag.setOpaque(true);
            rollTag.setBackground(carryOver < 0 ? Theme.EXPENSE_SOFT : Theme.SURFACE_SOFT);
            rollTag.setBorder(new EmptyBorder(1, 6, 1, 6));
            nameRow.add(rollTag);
        }

        JLabel nums = new JLabel("Đã chi " + Theme.formatMoney(spent) + " / " + Theme.formatMoney(limit));
        nums.setFont(Theme.FONT_TINY);
        nums.setForeground(over ? Theme.EXPENSE_DARK : Theme.TEXT_MUTED);
        nums.setAlignmentX(Component.LEFT_ALIGNMENT);
        mid.add(nameRow);
        mid.add(nums);

        if (rollover) {
            String carryDesc;
            if (carryOver > 0) carryDesc = "Gốc " + Theme.formatMoney(baseLimit) + " + dư trước " + Theme.formatMoney(carryOver);
            else if (carryOver < 0) carryDesc = "Gốc " + Theme.formatMoney(baseLimit) + " - lố trước " + Theme.formatMoney(-carryOver);
            else carryDesc = "Gốc " + Theme.formatMoney(baseLimit) + " (chưa phát sinh dư/lố kỳ trước)";
            JLabel carryLbl = new JLabel(carryDesc);
            carryLbl.setFont(Theme.FONT_SMALL);
            carryLbl.setForeground(carryOver > 0 ? Theme.INCOME : (carryOver < 0 ? Theme.EXPENSE_DARK : Theme.TEXT_MUTED));
            carryLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            mid.add(carryLbl);
        }

        JLabel pctLbl = new JLabel(rawPct + "%", SwingConstants.RIGHT);
        pctLbl.setFont(Theme.FONT_BOLD);
        pctLbl.setForeground(over ? Theme.EXPENSE_DARK : (near ? Theme.WARN : Theme.PRIMARY_DEEP));

        top.add(ic, BorderLayout.WEST);
        top.add(mid, BorderLayout.CENTER);
        top.add(pctLbl, BorderLayout.EAST);

        JProgressBar bar = new JProgressBar(0, 100);
        bar.setValue(pct);
        bar.setPreferredSize(new Dimension(0, 7));
        bar.setForeground(stateColor);
        bar.setBackground(Theme.PILL_CONTAINER);
        bar.setBorderPainted(false);

        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setOpaque(false);
        JLabel remainLbl = new JLabel(over
                ? "Vượt hạn mức " + Theme.formatMoney(-remain)
                : "Còn lại " + Theme.formatMoney(remain));
        remainLbl.setFont(Theme.FONT_TINY);
        remainLbl.setForeground(over ? Theme.EXPENSE : (near ? Theme.WARN : Theme.INCOME));

        JPanel actRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actRow.setOpaque(false);
        Theme.RoundButton btnEdit = new Theme.RoundButton("Sửa", 10, Theme.SURFACE_SOFT, Theme.PRIMARY_DEEP, null);
        btnEdit.setFont(Theme.FONT_TINY);
        btnEdit.setBorder(new EmptyBorder(3, 9, 3, 9));
        btnEdit.addActionListener(e -> openSetBudgetDialog(b));

        Theme.RoundButton btnDel = new Theme.RoundButton("Xóa", 10, Theme.EXPENSE_SOFT, Theme.EXPENSE_DARK, null);
        btnDel.setFont(Theme.FONT_TINY);
        btnDel.setBorder(new EmptyBorder(3, 9, 3, 9));
        btnDel.addActionListener(e -> {
            if (RootSheetDialog.showConfirmSheet(MainWorkspacePanel.this,
                    "Xóa hạn mức ngân sách",
                    "Xóa hạn mức tháng này cho danh mục '" + catName + "'?",
                    "Xóa hạn mức", Theme.EXPENSE)) {
                runTcpMutation("DELETE_BUDGET", Map.of("budgetId", Theme.num(b.get("id"))), null);
            }
        });
        actRow.add(btnEdit);
        actRow.add(btnDel);

        bottom.add(remainLbl, BorderLayout.WEST);
        bottom.add(actRow, BorderLayout.EAST);

        card.add(top, BorderLayout.NORTH);
        card.add(bar, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);
        return card;
    }

    // ==================== DIALOGS & SHEETS ====================

    private void openTransactionDetail(Map<String, Object> tx) {
        long sid = Theme.num(tx.get("serverId"));
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel m = new JLabel(Theme.formatSignedMoney(Theme.num(tx.get("amount"))));
        m.setFont(Theme.FONT_MONEY_LG);
        m.setForeground(Theme.num(tx.get("amount")) >= 0 ? Theme.INCOME : Theme.EXPENSE);
        p.add(m);
        p.add(Box.createVerticalStrut(10));
        p.add(RootSheetDialog.fieldLabel("Tiêu đề: " + tx.get("title")));
        p.add(Box.createVerticalStrut(4));
        p.add(RootSheetDialog.fieldLabel("Danh mục: " + tx.get("category") + " · Ví: " + tx.get("wallet")));
        p.add(Box.createVerticalStrut(4));
        p.add(RootSheetDialog.fieldLabel("Thời gian: " + tx.get("date") + " " + tx.get("time")));
        if (!Theme.str(tx.get("note")).isBlank()) {
            p.add(Box.createVerticalStrut(4));
            p.add(RootSheetDialog.fieldLabel("Ghi chú: " + tx.get("note")));
        }
        p.add(Box.createVerticalStrut(12));
        Theme.RoundButton btnEdit = Theme.softBtn("Chỉnh sửa giao dịch này");
        btnEdit.setForeground(Theme.PRIMARY_DEEP);
        btnEdit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnEdit.addActionListener(e -> {
            Window w = SwingUtilities.getWindowAncestor(btnEdit);
            if (w != null) w.dispose();
            openEditTransactionDialog(tx);
        });
        p.add(btnEdit);
        if (RootSheetDialog.showFormSheet(this, "Chi tiết giao dịch #" + sid,
                "Đồng bộ trực tiếp với MySQL qua TCP", p, "Xóa giao dịch", Theme.EXPENSE)) {
            runTcpMutation("DELETE_TRANSACTION", Map.of("serverId", sid), "Đã xóa & hoàn số dư ví");
        }
    }

    private void openEditTransactionDialog(Map<String, Object> tx) {
        long sid = Theme.num(tx.get("serverId"));
        String origType = Theme.str(tx.get("type")).toUpperCase(Locale.ROOT);
        boolean isTransfer = "TRANSFER".equalsIgnoreCase(origType);

        String[] kindRef = { "INCOME".equals(origType) ? "INCOME" : "EXPENSE" };
        Theme.RoundTextField txtAmt = new Theme.RoundTextField(String.format("%,d", Math.abs(Theme.num(tx.get("amount")))), "Số tiền");
        Theme.installDecimalMoneyFormatter(txtAmt);

        JComboBox<String> cbType = RootSheetDialog.styledCombo("Chi tiêu", "Thu nhập");
        if ("INCOME".equals(kindRef[0])) cbType.setSelectedIndex(1);

        JComboBox<String> cbCat = RootSheetDialog.styledCombo();
        Runnable fillCats = () -> {
            cbCat.removeAllItems();
            for (Map<String, Object> c : categories) {
                if (kindRef[0].equalsIgnoreCase(Theme.str(c.get("type")))) cbCat.addItem(Theme.str(c.get("name")));
            }
        };
        fillCats.run();
        cbCat.setSelectedItem(Theme.str(tx.get("category")));
        cbType.addActionListener(e -> {
            kindRef[0] = cbType.getSelectedIndex() == 1 ? "INCOME" : "EXPENSE";
            fillCats.run();
        });

        JComboBox<String> cbWallet = RootSheetDialog.styledCombo();
        for (Map<String, Object> w : wallets) cbWallet.addItem(Theme.str(w.get("name")));
        cbWallet.setSelectedItem(Theme.str(tx.get("wallet")));

        LocalDate[] pickedDate = { LocalDate.now(VN_ZONE) };
        try { pickedDate[0] = LocalDate.parse(Theme.str(tx.get("date")).substring(0, 10)); } catch (Exception ignored) {}
        Theme.RoundButton btnPickDate = Theme.softBtn(pickedDate[0].toString());
        btnPickDate.setForeground(Theme.PRIMARY_DEEP);
        btnPickDate.addActionListener(e -> {
            LocalDate d = RootSheetDialog.showDatePickerSheet(btnPickDate, pickedDate[0]);
            if (d != null) { pickedDate[0] = d; btnPickDate.setText(d.toString()); }
        });

        Theme.RoundTextField txtTitle = new Theme.RoundTextField(Theme.str(tx.get("title")), "Tiêu đề giao dịch");
        Theme.RoundTextField txtNote = new Theme.RoundTextField(Theme.str(tx.get("note")), "Ghi chú thêm");

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        if (!isTransfer) {
            addSheetRow(p, "Loại giao dịch", cbType);
            addSheetRow(p, "Số tiền (VNĐ)", txtAmt);
            addSheetRow(p, "Danh mục", cbCat);
            addSheetRow(p, "Ví / Tài khoản", cbWallet);
            addSheetRow(p, "Tiêu đề", txtTitle);
        }
        addSheetRow(p, "Ngày giao dịch", btnPickDate);
        addSheetRow(p, "Ghi chú", txtNote);

        String sub = isTransfer ? "Giao dịch chuyển ví chỉ hỗ trợ đổi ngày & ghi chú" : "Tự động hoàn số dư ví cũ và trừ/cộng vào ví mới";
        if (RootSheetDialog.showFormSheet(this, "Sửa giao dịch #" + sid, sub, p, "Lưu thay đổi", Theme.PRIMARY_DEEP)) {
            long amt = Theme.num(txtAmt.getText());
            if (!isTransfer && amt <= 0L) {
                JOptionPane.showMessageDialog(this, "Số tiền phải lớn hơn 0đ.");
                return;
            }
            Map<String, Object> req = new LinkedHashMap<>();
            req.put("serverId", sid);
            req.put("date", pickedDate[0].toString());
            req.put("note", txtNote.getText().trim());
            if (!isTransfer) {
                req.put("type", kindRef[0]);
                req.put("amount", amt);
                req.put("category", cbCat.getSelectedItem());
                req.put("wallet", cbWallet.getSelectedItem());
                req.put("title", txtTitle.getText().trim());
            }
            runTcpMutation("UPDATE_TRANSACTION", req, "Đã cập nhật giao dịch & đồng bộ ví!");
        }
    }

    private void openWalletOptions(Map<String, Object> w) {
        long wid = Theme.num(w.get("id"));
        String oldName = Theme.str(w.get("name"));
        String oldType = Theme.str(w.get("walletType")).toUpperCase(Locale.ROOT);
        long oldBal = Theme.num(w.get("balance"));

        Theme.RoundTextField txtName = new Theme.RoundTextField(oldName, "Tên tài khoản / ví");
        JComboBox<String> cbType = RootSheetDialog.styledCombo("CASH", "BANK", "EWALLET");
        if ("BANK".equals(oldType) || "EWALLET".equals(oldType)) cbType.setSelectedItem(oldType);
        Theme.RoundTextField txtBal = new Theme.RoundTextField(String.format("%,d", oldBal), "Số dư hiện tại");
        Theme.installDecimalMoneyFormatter(txtBal);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetRow(p, "Tên ví / ngân hàng", txtName);
        addSheetRow(p, "Loại nguồn tiền", cbType);
        addSheetRow(p, "Điều chỉnh số dư (VNĐ)", txtBal);

        JPanel quickActs = new JPanel(new GridLayout(1, 2, 8, 0));
        quickActs.setOpaque(false);
        quickActs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        Theme.RoundButton btnTr = Theme.softBtn("Chuyển tiền");
        btnTr.setForeground(Theme.PRIMARY_DEEP);
        btnTr.addActionListener(e -> {
            Window win = SwingUtilities.getWindowAncestor(btnTr);
            if (win != null) win.dispose();
            openTransferDialog();
        });
        Theme.RoundButton btnDel = new Theme.RoundButton("Xóa ví", 14, Theme.EXPENSE_SOFT, Theme.EXPENSE_DARK, null);
        btnDel.setFont(Theme.FONT_BOLD);
        btnDel.addActionListener(e -> {
            Window win = SwingUtilities.getWindowAncestor(btnDel);
            if (win != null) win.dispose();
            if (RootSheetDialog.showConfirmSheet(MainWorkspacePanel.this,
                    "Xóa ví tiền", "Xóa tài khoản '" + oldName + "'? (Chỉ xóa được khi chưa có giao dịch)",
                    "Xóa ví", Theme.EXPENSE)) {
                runTcpMutation("DELETE_WALLET", Map.of("walletId", wid), "Đã xóa ví");
            }
        });
        quickActs.add(btnTr);
        quickActs.add(btnDel);
        p.add(Box.createVerticalStrut(6));
        p.add(quickActs);

        if (RootSheetDialog.showFormSheet(this, "Chỉnh sửa tài khoản",
                oldName + " · Số dư hiện tại: " + Theme.formatMoney(oldBal), p, "Lưu thay đổi", Theme.PRIMARY_DEEP)) {
            String newName = txtName.getText().trim();
            if (newName.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Tên ví không được để trống.");
                return;
            }
            String rawBal = txtBal.getText().trim();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("walletId", wid);
            body.put("name", newName);
            body.put("walletType", cbType.getSelectedItem());
            if (!rawBal.isEmpty()) {
                body.put("balance", parseSignedMoney(rawBal));
            }
            runTcpMutation("UPDATE_WALLET", body, "Đã cập nhật tài khoản!");
        }
    }

    private long parseSignedMoney(String raw) {
        boolean neg = raw.trim().startsWith("-");
        long abs = Theme.num(raw);
        return neg ? -abs : abs;
    }

    private Theme.IconKind categoryIconForTx(String name, long amt, String type) {
        if ("TRANSFER".equalsIgnoreCase(type)) return Theme.IconKind.TRANSFER;
        Map<String, Object> c = findCategoryByName(name);
        if (c != null) {
            String k = Theme.str(c.get("iconKey"));
            if (!k.isBlank()) return Theme.iconFromKey(k);
        }
        return Theme.categoryIconKind(name, amt, type);
    }

    private Color categoryColor(String name, long amt, String type) {
        if ("TRANSFER".equalsIgnoreCase(type)) return Theme.PRIMARY_DEEP;
        Map<String, Object> c = findCategoryByName(name);
        if (c != null) {
            String hex = Theme.str(c.get("colorHex"));
            if (!hex.isBlank()) return Theme.safeColor(hex, Theme.PRIMARY_DEEP);
        }
        Theme.IconKind ik = Theme.categoryIconKind(name, amt, type);
        return switch (ik) {
            case FOOD -> Color.decode("#22C55E");
            case SHOPPING -> Color.decode("#EC4899");
            case COFFEE -> Color.decode("#D97706");
            case TRANSPORT -> Color.decode("#0284C7");
            case ENTERTAINMENT -> Color.decode("#8B5CF6");
            case HEALTH -> Color.decode("#EF4444");
            case EDUCATION -> Color.decode("#3B82F6");
            case HOME_BILL -> Color.decode("#8B5CF6");
            case GIFT -> Color.decode("#EC4899");
            case BONUS -> Color.decode("#F59E0B");
            case SALARY -> Color.decode("#10B981");
            case OTHER -> Color.decode("#64748B");
            default -> amt >= 0 ? Theme.INCOME : Theme.EXPENSE;
        };
    }

    private Map<String, Object> findCategoryByName(String name) {
        if (name == null) return null;
        for (Map<String, Object> c : categories) {
            if (name.equalsIgnoreCase(Theme.str(c.get("name")))) return c;
        }
        return null;
    }

    private void openAddTransactionDialog() {
        JComboBox<String> cbType = RootSheetDialog.styledCombo("Chi tiêu (-)", "Thu nhập (+)");
        Theme.RoundTextField txtTitle = new Theme.RoundTextField("", "Nội dung chi tiêu / thu nhập");
        Theme.RoundTextField txtAmount = new Theme.RoundTextField("", "Số tiền (VD: 50,000.5)");
        Theme.installDecimalMoneyFormatter(txtAmount);
        JComboBox<String> cbCat = RootSheetDialog.styledCombo();
        cbCat.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setBorder(new EmptyBorder(4, 8, 4, 8));
                row.setBackground(isSelected ? Theme.SURFACE_SOFT : Color.WHITE);
                String name = value != null ? String.valueOf(value) : "";
                Map<String, Object> catMap = findCategoryByName(name);
                String catType = catMap != null ? Theme.str(catMap.get("type")) : (cbType.getSelectedIndex() == 0 ? "EXPENSE" : "INCOME");
                String iconKey = catMap != null ? Theme.str(catMap.get("iconKey")) : "";
                Color col = Theme.safeColor(catMap != null ? Theme.str(catMap.get("colorHex")) : "",
                        "INCOME".equalsIgnoreCase(catType) ? Theme.INCOME : Theme.PRIMARY_DEEP);
                Theme.IconKind ik = !iconKey.isBlank() ? Theme.iconFromKey(iconKey)
                        : Theme.categoryIconKind(name, "INCOME".equalsIgnoreCase(catType) ? 1 : -1, catType);
                JLabel ic = new JLabel(Theme.circleBadgeIcon(ik, Theme.SURFACE_SOFT, col, 22));
                JLabel lbl = new JLabel(name);
                lbl.setFont(Theme.FONT_BODY);
                lbl.setForeground(Theme.TEXT_MAIN);
                row.add(ic, BorderLayout.WEST);
                row.add(lbl, BorderLayout.CENTER);
                return row;
            }
        });
        Runnable reloadCatsByType = () -> {
            String want = cbType.getSelectedIndex() == 0 ? "EXPENSE" : "INCOME";
            cbCat.removeAllItems();
            for (Map<String, Object> c : categories) {
                String t = Theme.str(c.get("type"));
                if (t.isBlank() || want.equalsIgnoreCase(t)) {
                    cbCat.addItem(Theme.str(c.get("name")));
                }
            }
            if (cbCat.getItemCount() == 0) {
                for (String fb : "EXPENSE".equals(want)
                        ? List.of("Ăn uống", "Mua sắm", "Di chuyển", "Cà phê", "Giải trí", "Sức khỏe", "Giáo dục", "Khác")
                        : List.of("Lương", "Quà tặng", "Thưởng")) {
                    cbCat.addItem(fb);
                }
            }
        };
        reloadCatsByType.run();
        cbType.addActionListener(e -> reloadCatsByType.run());

        JComboBox<String> cbWallet = RootSheetDialog.styledCombo();
        for (Map<String, Object> w : wallets) cbWallet.addItem(Theme.str(w.get("name")));
        if (cbWallet.getItemCount() == 0) cbWallet.addItem("Wallet");

        Theme.RoundTextField txtNote = new Theme.RoundTextField("", "Ghi chú (tùy chọn)");
        final LocalDate[] pickedDate = {calendarWidget != null ? calendarWidget.getSelectedDate() : LocalDate.now(VN_ZONE)};
        Theme.RoundButton btnPickDate = RootSheetDialog.proDateBtn(pickedDate[0]);
        btnPickDate.addActionListener(e -> {
            LocalDate d = RootSheetDialog.showDatePickerSheet(btnPickDate, pickedDate[0]);
            if (d != null) {
                pickedDate[0] = d;
                btnPickDate.setText(d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            }
        });

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetRow(p, "Loại giao dịch", cbType);
        addSheetRow(p, "Tiêu đề", txtTitle);
        addSheetRow(p, "Số tiền (VNĐ)", txtAmount);
        addSheetRow(p, "Danh mục", cbCat);
        addSheetRow(p, "Ví nguồn", cbWallet);
        addSheetRow(p, "Ngày giao dịch", btnPickDate);
        DesktopLocationHelper.refreshAsync(null);
        addSheetRow(p, "Ghi chú", txtNote);

        if (!RootSheetDialog.showFormSheet(this, "Thêm giao dịch mới",
                "Ghi vào MySQL thông qua TCP Socket :9090", p, "Lưu giao dịch", Theme.PRIMARY_DEEP)) return;
        long rawAmt = Theme.num(txtAmount.getText());
        if (rawAmt <= 0) { JOptionPane.showMessageDialog(this, "Số tiền phải > 0"); return; }
        boolean exp = cbType.getSelectedIndex() == 0;
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("id", "desk_" + UUID.randomUUID());
        req.put("title", txtTitle.getText().trim().isEmpty() ? cbCat.getSelectedItem() : txtTitle.getText().trim());
        req.put("category", cbCat.getSelectedItem());
        req.put("wallet", cbWallet.getSelectedItem());
        req.put("type", exp ? "EXPENSE" : "INCOME");
        req.put("amount", exp ? -Math.abs(rawAmt) : Math.abs(rawAmt));
        DesktopLocationHelper.GeoPoint geo = DesktopLocationHelper.getCurrentLocation();
        req.put("date", pickedDate[0].toString());
        req.put("time", LocalTime.now(VN_ZONE).format(DateTimeFormatter.ofPattern("HH:mm")));
        req.put("latitude", geo.lat);
        req.put("longitude", geo.lng);
        req.put("locationName", geo.areaName);
        req.put("note", txtNote.getText().trim());
        runTcpMutation("ADD_TRANSACTION", req, null);
    }

    private Map<String, Object> findWalletByName(String name) {
        if (name == null) return null;
        for (Map<String, Object> w : wallets) {
            if (name.equalsIgnoreCase(Theme.str(w.get("name")))) return w;
        }
        return null;
    }

    private void openTransferDialog() {
        if (wallets.size() < 2) {
            JOptionPane.showMessageDialog(this, "Cần ít nhất 2 tài khoản (VD: Wallet & Bank) để chuyển tiền.");
            return;
        }
        String[] walletNames = wallets.stream().map(w -> Theme.str(w.get("name"))).toArray(String[]::new);
        JComboBox<String> cbFrom = RootSheetDialog.styledCombo(walletNames);
        JComboBox<String> cbTo = RootSheetDialog.styledCombo(walletNames);
        cbTo.setSelectedIndex(1);

        // 1. Amount Hero Card
        Theme.RoundPanel amtCard = Theme.whiteCard(18, 12, 14);
        amtCard.setBackground(Theme.SURFACE_SOFT);
        amtCard.setFill(Theme.SURFACE_SOFT);
        amtCard.setLayout(new BoxLayout(amtCard, BoxLayout.Y_AXIS));
        amtCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JPanel amtRow = new JPanel(new BorderLayout(6, 0));
        amtRow.setOpaque(false);
        Theme.RoundTextField txtAmt = new Theme.RoundTextField("", "0");
        txtAmt.setFont(new Font("Segoe UI", Font.BOLD, 24));
        txtAmt.setHorizontalAlignment(SwingConstants.CENTER);
        Theme.installDecimalMoneyFormatter(txtAmt);
        JLabel lblUnit = new JLabel("đ");
        lblUnit.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblUnit.setForeground(Theme.TEXT_SUB);
        amtRow.add(txtAmt, BorderLayout.CENTER);
        amtRow.add(lblUnit, BorderLayout.EAST);

        JLabel lblAvail = new JLabel("● Khả dụng: 0đ", SwingConstants.CENTER);
        lblAvail.setFont(Theme.FONT_SMALL);
        lblAvail.setForeground(Theme.INCOME_DARK);
        lblAvail.setAlignmentX(Component.CENTER_ALIGNMENT);
        amtCard.add(amtRow);
        amtCard.add(Box.createVerticalStrut(6));
        amtCard.add(lblAvail);

        // 2. From / Swap / To Card
        Theme.RoundPanel routeCard = Theme.whiteCard(18, 10, 12);
        routeCard.setFill(Theme.SURFACE_SOFT);
        routeCard.setLayout(new BoxLayout(routeCard, BoxLayout.Y_AXIS));
        routeCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 178));

        JLabel icFrom = new JLabel();
        JLabel balFrom = new JLabel();
        balFrom.setFont(Theme.FONT_BOLD);
        JLabel icTo = new JLabel();
        JLabel balTo = new JLabel();
        balTo.setFont(Theme.FONT_BOLD);

        Runnable syncTransferMeta = () -> {
            Map<String, Object> wf = findWalletByName(String.valueOf(cbFrom.getSelectedItem()));
            Map<String, Object> wt = findWalletByName(String.valueOf(cbTo.getSelectedItem()));
            long bFrom = wf != null ? Theme.num(wf.get("balance")) : 0L;
            long bTo = wt != null ? Theme.num(wt.get("balance")) : 0L;
            String tfType = wf != null ? Theme.str(wf.get("walletType")) : "CASH";
            String ttType = wt != null ? Theme.str(wt.get("walletType")) : "BANK";
            boolean fromBank = "BANK".equalsIgnoreCase(tfType);
            boolean toBank = "BANK".equalsIgnoreCase(ttType);
            icFrom.setIcon(Theme.circleBadgeIcon(fromBank ? Theme.IconKind.BANK : Theme.IconKind.CASH,
                    fromBank ? Theme.PRIMARY_DEEP : Theme.INCOME, Color.WHITE, 34));
            icTo.setIcon(Theme.circleBadgeIcon(toBank ? Theme.IconKind.BANK : Theme.IconKind.CASH,
                    toBank ? Theme.PRIMARY_DEEP : Theme.INCOME, Color.WHITE, 34));
            balFrom.setText(hideAmounts ? "••••" : Theme.formatMoney(bFrom));
            balFrom.setForeground(bFrom < 0 ? Theme.EXPENSE_DARK : Theme.INCOME_DARK);
            balTo.setText(hideAmounts ? "••••" : Theme.formatMoney(bTo));
            balTo.setForeground(bTo < 0 ? Theme.EXPENSE_DARK : Theme.TEXT_MAIN);
            lblAvail.setText("● Khả dụng (" + Theme.str(cbFrom.getSelectedItem()) + "): "
                    + (hideAmounts ? "••••" : Theme.formatMoney(bFrom)));
        };

        cbFrom.addActionListener(e -> syncTransferMeta.run());
        cbTo.addActionListener(e -> syncTransferMeta.run());

        JPanel fromRow = buildTransferAccountRow("Từ tài khoản", icFrom, cbFrom, balFrom);
        JPanel toRow = buildTransferAccountRow("Đến tài khoản", icTo, cbTo, balTo);

        JPanel swapBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        swapBar.setOpaque(false);
        swapBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        Theme.RoundButton btnSwap = new Theme.RoundButton("Đảo chiều", 16, Color.WHITE, Theme.PRIMARY_DEEP, Theme.BORDER);
        btnSwap.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnSwap.setIcon(Theme.vectorIcon(Theme.IconKind.TRANSFER, Theme.PRIMARY_DEEP, 14));
        btnSwap.setIconTextGap(6);
        btnSwap.setBorder(new EmptyBorder(5, 12, 5, 12));
        btnSwap.setToolTipText("Đảo chiều Từ <-> Đến");
        btnSwap.addActionListener(e -> {
            int iFrom = cbFrom.getSelectedIndex();
            int iTo = cbTo.getSelectedIndex();
            cbFrom.setSelectedIndex(iTo);
            cbTo.setSelectedIndex(iFrom);
            syncTransferMeta.run();
        });
        swapBar.add(btnSwap);

        routeCard.add(fromRow);
        routeCard.add(Box.createVerticalStrut(4));
        routeCard.add(swapBar);
        routeCard.add(Box.createVerticalStrut(4));
        routeCard.add(toRow);

        // 3. Note & Date Cards
        Theme.RoundTextField txtNote = new Theme.RoundTextField("", "Thêm chi tiết (không bắt buộc)");
        final LocalDate[] pickedDate = {LocalDate.now(VN_ZONE)};
        Theme.RoundButton btnDate = new Theme.RoundButton(
                "Ngày " + pickedDate[0].getDayOfMonth() + " thg " + pickedDate[0].getMonthValue() + ", " + pickedDate[0].getYear(),
                14, Theme.SURFACE_SOFT, Theme.TEXT_MAIN, Theme.BORDER);
        btnDate.setIcon(Theme.vectorIcon(Theme.IconKind.CALENDAR, Theme.PRIMARY_DEEP, 15));
        btnDate.setIconTextGap(8);
        btnDate.setHorizontalAlignment(SwingConstants.LEFT);
        btnDate.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnDate.addActionListener(e -> {
            LocalDate d = RootSheetDialog.showDatePickerSheet(btnDate, pickedDate[0]);
            if (d != null) {
                pickedDate[0] = d;
                btnDate.setText("Ngày " + d.getDayOfMonth() + " thg " + d.getMonthValue() + ", " + d.getYear());
            }
        });

        syncTransferMeta.run();

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(amtCard);
        p.add(Box.createVerticalStrut(8));
        p.add(routeCard);
        p.add(Box.createVerticalStrut(8));
        addSheetRow(p, "Ghi chú", txtNote);
        addSheetRow(p, "Ngày chuyển", btnDate);

        if (RootSheetDialog.showFormSheet(this, "Chuyển tiền giữa tài khoản",
                "Thực hiện qua TCP Socket & cập nhật đồng bộ MySQL", p, "Chuyển tiền", Theme.PRIMARY_DEEP)) {
            String fName = String.valueOf(cbFrom.getSelectedItem());
            String tName = String.valueOf(cbTo.getSelectedItem());
            long amt = Theme.num(txtAmt.getText());
            if (fName.equalsIgnoreCase(tName) || amt <= 0) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn 2 tài khoản khác nhau và nhập số tiền > 0.");
                return;
            }
            runTcpMutation("TRANSFER", Map.of(
                    "fromWallet", fName,
                    "toWallet", tName,
                    "amount", amt,
                    "date", pickedDate[0].toString(),
                    "note", txtNote.getText().trim()
            ), "Chuyển tiền thành công!");
        }
    }

    private JPanel buildTransferAccountRow(String caption, JLabel iconLbl, JComboBox<String> combo, JLabel balLbl) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel cap = new JLabel(caption);
        cap.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        cap.setForeground(Theme.TEXT_MUTED);
        cap.setAlignmentX(Component.LEFT_ALIGNMENT);
        combo.setAlignmentX(Component.LEFT_ALIGNMENT);
        combo.setMaximumSize(new Dimension(140, 30));
        combo.setPreferredSize(new Dimension(132, 28));
        mid.add(cap);
        mid.add(Box.createVerticalStrut(2));
        mid.add(combo);

        row.add(iconLbl, BorderLayout.WEST);
        row.add(mid, BorderLayout.CENTER);
        row.add(balLbl, BorderLayout.EAST);
        return row;
    }

    private void openCreateWalletDialog() {
        Theme.RoundTextField txtName = new Theme.RoundTextField("", "Tên ví mới (VD: MoMo)");
        JComboBox<String> cbType = RootSheetDialog.styledCombo("CASH", "BANK", "EWALLET");
        Theme.RoundTextField txtBal = new Theme.RoundTextField("0", "Số dư ban đầu (VD: 500,000.5)");
        Theme.installDecimalMoneyFormatter(txtBal);
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetRow(p, "Tên ví", txtName);
        addSheetRow(p, "Loại ví", cbType);
        addSheetRow(p, "Số dư ban đầu (VNĐ)", txtBal);
        if (RootSheetDialog.showFormSheet(this, "Tạo ví tiền mới",
                "Lưu vào bảng ViTien trên MySQL", p, "Tạo ví", Theme.PRIMARY_DEEP)) {
            runTcpMutation("CREATE_WALLET", Map.of("name", txtName.getText().trim(), "walletType", cbType.getSelectedItem(), "balance", Theme.num(txtBal.getText())), null);
        }
    }

    private void openSetBudgetDialog() {
        openSetBudgetDialog(null);
    }

    private void openSetBudgetDialog(Map<String, Object> existing) {
        String preselectCat = existing != null ? Theme.str(existing.get("categoryName")) : null;
        long rawBase = existing != null ? Theme.num(existing.get("baseLimit")) : 0L;
        long currentBase = rawBase > 0L ? rawBase : (existing != null ? Theme.num(existing.get("limitAmount")) : 0L);
        boolean currentRoll = existing != null && Boolean.TRUE.equals(existing.get("rolloverEnabled"));
        String currentMode = existing != null ? Theme.str(existing.get("carryOverMode")) : "POSITIVE_ONLY";
        String existingStart = existing != null ? Theme.str(existing.get("startDate")) : "";

        JComboBox<String> cbCat = RootSheetDialog.styledCombo();
        for (Map<String, Object> c : categories) {
            if ("EXPENSE".equalsIgnoreCase(Theme.str(c.get("type")))) cbCat.addItem(Theme.str(c.get("name")));
        }
        if (preselectCat != null && !preselectCat.isBlank()) {
            cbCat.setSelectedItem(preselectCat);
        }

        Theme.RoundTextField txtLim = new Theme.RoundTextField("", "Hạn mức gốc/tháng (VD: 2,000,000)");
        Theme.installDecimalMoneyFormatter(txtLim);
        if (currentBase > 0L) {
            txtLim.setText(String.format("%,d", currentBase));
        }

        JCheckBox chkRollover = new JCheckBox("Bật lũy kế sang tháng sau (chuyển số dư)");
        chkRollover.setFont(Theme.FONT_BOLD);
        chkRollover.setForeground(Theme.TEXT_MAIN);
        chkRollover.setOpaque(false);
        chkRollover.setSelected(currentRoll);

        JComboBox<String> cbMode = RootSheetDialog.styledCombo();
        cbMode.addItem("Chỉ cộng phần dư tháng trước (dư -> cộng)");
        cbMode.addItem("Cộng dư & trừ phần vượt hạn mức (+/-)");
        if ("BOTH".equalsIgnoreCase(currentMode)) cbMode.setSelectedIndex(1);

        YearMonth nowYm = YearMonth.now(VN_ZONE);
        YearMonth prevYm = nowYm.minusMonths(1);
        List<String> startMonthVals = new ArrayList<>();
        JComboBox<String> cbStartMonth = RootSheetDialog.styledCombo();
        cbStartMonth.addItem("Từ tháng này (" + nowYm.getMonthValue() + "/" + nowYm.getYear() + ")");
        startMonthVals.add(nowYm.toString());
        cbStartMonth.addItem("Kế thừa từ tháng trước (" + prevYm.getMonthValue() + "/" + prevYm.getYear() + ")");
        startMonthVals.add(prevYm.toString());
        if (existingStart.length() >= 7) {
            String existYm = existingStart.substring(0, 7);
            int idx = startMonthVals.indexOf(existYm);
            if (idx >= 0) {
                cbStartMonth.setSelectedIndex(idx);
            } else {
                cbStartMonth.addItem("Từ kỳ đã đặt (" + existYm + ")");
                startMonthVals.add(existYm);
                cbStartMonth.setSelectedIndex(startMonthVals.size() - 1);
            }
        }

        Runnable syncRollUi = () -> {
            boolean on = chkRollover.isSelected();
            cbMode.setEnabled(on);
            cbStartMonth.setEnabled(on);
        };
        chkRollover.addActionListener(e -> syncRollUi.run());
        syncRollUi.run();

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetRow(p, "Danh mục chi tiêu", cbCat);
        addSheetRow(p, "Hạn mức gốc hàng tháng (VNĐ)", txtLim);
        addSheetRow(p, "Tích lũy ngân sách", chkRollover);
        addSheetRow(p, "Quy tắc cộng dồn", cbMode);
        addSheetRow(p, "Bắt đầu tính lũy kế", cbStartMonth);

        String sheetTitle = currentBase > 0L ? "Cập nhật hạn mức ngân sách" : "Đặt hạn mức ngân sách";
        if (RootSheetDialog.showFormSheet(this, sheetTitle,
                "Hỗ trợ cộng dồn phần dư (hoặc trừ phần vượt) qua các tháng", p, "Lưu hạn mức", Theme.PRIMARY_DEEP)) {
            long limVal = Theme.num(txtLim.getText());
            if (limVal <= 0L) {
                JOptionPane.showMessageDialog(this, "Hạn mức ngân sách phải lớn hơn 0đ.");
                return;
            }
            String modeVal = cbMode.getSelectedIndex() == 1 ? "BOTH" : "POSITIVE_ONLY";
            int smIdx = Math.max(0, cbStartMonth.getSelectedIndex());
            String startMonthVal = startMonthVals.get(smIdx);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("categoryName", cbCat.getSelectedItem());
            body.put("limitAmount", limVal);
            body.put("rolloverEnabled", chkRollover.isSelected());
            body.put("carryOverMode", modeVal);
            body.put("startMonth", chkRollover.isSelected() ? startMonthVal : nowYm.toString());
            runTcpMutation("SET_BUDGET", body, null);
        }
    }

    private void chooseAndUploadAvatar() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Hình ảnh (PNG, JPG, JPEG)", "png", "jpg", "jpeg"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        try {
            String dataUrl = Theme.encodeFileToAvatarDataUrl(file);
            runTcpMutation("UPDATE_PROFILE", Map.of("avatarUrl", dataUrl), "Đã cập nhật ảnh đại diện!");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Không đọc được ảnh: " + ex.getMessage());
        }
    }

    private void openEditProfileDialog() {
        Theme.RoundTextField txtN = new Theme.RoundTextField(Theme.str(user.get("fullName")), "Họ và tên");
        String curDef = Theme.str(user.get("defaultCurrency")).isBlank() ? "VND" : Theme.str(user.get("defaultCurrency"));
        List<String> codes = new ArrayList<>();
        try {
            TcpClientTransport.TcpResponse r = transport.send("GET_CURRENCIES", null);
            if (r.success && r.data instanceof List<?> list) {
                for (Object it : list) {
                    if (it instanceof Map<?, ?> m) {
                        String code = Theme.str(m.get("code"));
                        if (!code.isBlank()) codes.add(code);
                    }
                }
            }
        } catch (Exception ignored) {}
        if (codes.isEmpty()) codes.addAll(List.of("VND", "USD", "EUR", "JPY"));
        if (!codes.contains(curDef)) codes.add(0, curDef);
        JComboBox<String> cbCur = RootSheetDialog.styledCombo(codes.toArray(new String[0]));
        cbCur.setSelectedItem(curDef);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetRow(p, "Họ và tên", txtN);
        addSheetRow(p, "Tiền tệ mặc định", cbCur);
        if (RootSheetDialog.showFormSheet(this, "Cập nhật hồ sơ",
                "Đồng bộ thông tin cá nhân qua TCP Socket", p, "Lưu", Theme.PRIMARY_DEEP)) {
            runTcpMutation("UPDATE_PROFILE", Map.of("fullName", txtN.getText().trim(), "defaultCurrency", String.valueOf(cbCur.getSelectedItem())), "Đã lưu hồ sơ!");
        }
    }

    private void openCategoriesSheet() {
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        for (String[] grp : new String[][]{{"EXPENSE", "CHI TIÊU"}, {"INCOME", "THU NHẬP"}}) {
            JLabel hdr = new JLabel("● " + grp[1]);
            hdr.setFont(Theme.FONT_TINY);
            hdr.setForeground("INCOME".equals(grp[0]) ? Theme.INCOME_DARK : Theme.EXPENSE_DARK);
            hdr.setAlignmentX(Component.LEFT_ALIGNMENT);
            hdr.setBorder(new EmptyBorder(4, 2, 4, 2));
            list.add(hdr);
            for (Map<String, Object> c : categories) {
                if (!grp[0].equalsIgnoreCase(Theme.str(c.get("type")))) continue;
                String cname = Theme.str(c.get("name"));
                String iconKey = Theme.str(c.get("iconKey"));
                boolean sys = Boolean.TRUE.equals(c.get("system"));
                long cid = Theme.num(c.get("id"));
                Color col = Theme.safeColor(Theme.str(c.get("colorHex")), Theme.PRIMARY_DEEP);
                Theme.IconKind ik = !iconKey.isBlank() ? Theme.iconFromKey(iconKey) : Theme.categoryIconKind(cname, "INCOME".equals(grp[0]) ? 1 : -1, grp[0]);
                Theme.RoundPanel row = Theme.whiteCard(12, 6, 10);
                row.setLayout(new BorderLayout(8, 0));
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
                row.add(new JLabel(Theme.circleBadgeIcon(ik, Theme.SURFACE_SOFT, col, 26)), BorderLayout.WEST);
                JLabel nm = new JLabel(cname + (sys ? " · Hệ thống" : " · Cá nhân"));
                nm.setFont(Theme.FONT_SMALL);
                nm.setForeground(Theme.TEXT_MAIN);
                row.add(nm, BorderLayout.CENTER);
                if (!sys && cid > 0) {
                    Theme.RoundButton btnDel = new Theme.RoundButton("Xóa", 10, Theme.EXPENSE_SOFT, Theme.EXPENSE_DARK, null);
                    btnDel.setFont(Theme.FONT_TINY);
                    btnDel.setBorder(new EmptyBorder(3, 8, 3, 8));
                    btnDel.addActionListener(ev -> {
                        Window win = SwingUtilities.getWindowAncestor(btnDel);
                        if (win != null) win.dispose();
                        if (RootSheetDialog.showConfirmSheet(MainWorkspacePanel.this,
                                "Xóa danh mục cá nhân", "Xóa danh mục '" + cname + "'?", "Xóa", Theme.EXPENSE)) {
                            runTcpMutation("DELETE_CATEGORY", Map.of("categoryId", cid), "Đã xóa danh mục '" + cname + "'!");
                        }
                    });
                    row.add(btnDel, BorderLayout.EAST);
                }
                list.add(row);
                list.add(Box.createVerticalStrut(4));
            }
        }
        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setOpaque(false);
        wrap.add(Theme.slimScroll(list), BorderLayout.CENTER);
        wrap.setPreferredSize(new Dimension(330, 260));

        if (RootSheetDialog.showFormSheet(this, "Danh mục Thu / Chi",
                "Bấm '+ Thêm mới' để tạo danh mục riêng hoặc xóa mục cá nhân", wrap, "+ Thêm mới", Theme.PRIMARY_DEEP)) {
            Theme.RoundTextField txtN = new Theme.RoundTextField("", "Tên danh mục mới");
            JComboBox<String> cbT = RootSheetDialog.styledCombo("EXPENSE", "INCOME");
            String[][] palette = {
                    {"Xanh dương (#007AFF)", "#007AFF"},
                    {"Xanh lá (#34C759)", "#34C759"},
                    {"Cam (#FF9500)", "#FF9500"},
                    {"Đỏ hồng (#FF3B30)", "#FF3B30"},
                    {"Tím (#AF52DE)", "#AF52DE"},
                    {"Hồng (#FF2D55)", "#FF2D55"},
                    {"Nâu cà phê (#A2845E)", "#A2845E"},
                    {"Xanh ngọc (#0EA5E9)", "#0EA5E9"}
            };
            String[][] icons = {
                    {"Thẻ / Chung", "tag"},
                    {"Ăn uống", "food"},
                    {"Mua sắm", "shopping"},
                    {"Di chuyển", "transport"},
                    {"Cà phê", "coffee"},
                    {"Giải trí", "entertainment"},
                    {"Sức khỏe", "health"},
                    {"Giáo dục", "education"},
                    {"Lương / Thu nhập", "salary"},
                    {"Quà tặng", "gift"}
            };
            JComboBox<String> cbCol = RootSheetDialog.styledCombo();
            for (String[] it : palette) cbCol.addItem(it[0]);
            JComboBox<String> cbIcon = RootSheetDialog.styledCombo();
            for (String[] it : icons) cbIcon.addItem(it[0]);

            JPanel p = new JPanel();
            p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
            addSheetRow(p, "Tên danh mục", txtN);
            addSheetRow(p, "Loại", cbT);
            addSheetRow(p, "Màu hiển thị", cbCol);
            addSheetRow(p, "Biểu tượng", cbIcon);
            if (RootSheetDialog.showFormSheet(this, "Thêm danh mục cá nhân",
                    "Lưu danh mục vào MySQL với màu & icon riêng", p, "Thêm", Theme.PRIMARY_DEEP)) {
                String nm = txtN.getText().trim();
                if (nm.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Tên danh mục không được để trống.");
                    return;
                }
                String hex = palette[Math.max(0, cbCol.getSelectedIndex())][1];
                String ikey = icons[Math.max(0, cbIcon.getSelectedIndex())][1];
                runTcpMutation("CREATE_CATEGORY", Map.of("name", nm, "type", cbT.getSelectedItem(), "colorHex", hex, "iconKey", ikey), "Đã thêm danh mục '" + nm + "'!");
            }
        }
    }

    private void openNotificationsSheet() {
        if (notifications.isEmpty()) { JOptionPane.showMessageDialog(this, "Chưa có thông báo nào."); return; }
        StringBuilder sb = new StringBuilder();
        for (Map<String, Object> n : notifications) {
            sb.append(Boolean.TRUE.equals(n.get("read")) ? "[Đã đọc] " : "[MỚI] ")
              .append(n.get("title")).append("\n  ").append(n.get("content")).append("\n\n");
        }
        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Theme.FONT_SMALL);
        area.setBackground(Theme.SURFACE_SOFT);
        area.setBorder(new EmptyBorder(10, 12, 10, 12));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(Theme.slimScroll(area), BorderLayout.CENTER);
        wrap.setPreferredSize(new Dimension(320, 210));
        if (RootSheetDialog.showFormSheet(this, "Thông báo từ Server",
                "Tin nhắn hệ thống & quản trị viên", wrap, "Đánh dấu đã đọc", Theme.PRIMARY_DEEP)) {
            for (Map<String, Object> n : notifications) {
                if (!Boolean.TRUE.equals(n.get("read"))) {
                    runTcpMutation("MARK_NOTIFICATION_READ", Map.of("notificationId", Theme.num(n.get("id"))), null);
                }
            }
        }
    }

    private void openChangePasswordDialog() {
        Theme.RoundPasswordField pfOld = new Theme.RoundPasswordField("Mật khẩu hiện tại");
        Theme.RoundPasswordField pfNew = new Theme.RoundPasswordField("Mật khẩu mới (>= 6 ký tự)");
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetRow(p, "Mật khẩu hiện tại", pfOld);
        addSheetRow(p, "Mật khẩu mới", pfNew);
        if (RootSheetDialog.showFormSheet(this, "Đổi mật khẩu",
                "Mã hóa an toàn bằng BCrypt trên Server", p, "Cập nhật", Theme.PRIMARY_DEEP)) {
            runTcpMutation("CHANGE_PASSWORD", Map.of("oldPassword", new String(pfOld.getPassword()), "newPassword", new String(pfNew.getPassword())), "Đã đổi mật khẩu!");
        }
    }

    @SuppressWarnings("unchecked")
    private void openSendReviewDialog() {
        JComboBox<String> cbCat = RootSheetDialog.styledCombo("FEEDBACK", "BUG", "SUPPORT");
        JComboBox<String> cbS = RootSheetDialog.styledCombo("5", "4", "3", "2", "1");
        Theme.RoundTextField txtC = new Theme.RoundTextField("", "Mô tả góp ý, báo lỗi hoặc hỗ trợ...");
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        addSheetRow(p, "Loại phản hồi (FEEDBACK / BUG / SUPPORT)", cbCat);
        addSheetRow(p, "Đánh giá (1 - 5 sao)", cbS);
        addSheetRow(p, "Nội dung gửi Admin", txtC);

        try {
            TcpClientTransport.TcpResponse r = transport.send("GET_REVIEWS", null);
            if (r.success && r.data instanceof List<?> list && !list.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                int count = 0;
                for (Object it : list) {
                    if (it instanceof Map<?, ?> raw && count < 4) {
                        Map<String, Object> rv = (Map<String, Object>) raw;
                        sb.append("[").append(Theme.str(rv.get("status"))).append("] ")
                          .append(Theme.str(rv.get("category"))).append(": ")
                          .append(Theme.str(rv.get("comment"))).append("\n");
                        String rep = Theme.str(rv.get("adminReply"));
                        if (!rep.isBlank()) sb.append("  -> Admin trả lời: ").append(rep).append("\n");
                        count++;
                    }
                }
                JTextArea hist = new JTextArea(sb.toString().trim());
                hist.setEditable(false);
                hist.setLineWrap(true);
                hist.setWrapStyleWord(true);
                hist.setFont(Theme.FONT_SMALL);
                hist.setBackground(Theme.SURFACE_SOFT);
                hist.setBorder(new EmptyBorder(8, 10, 8, 10));
                JScrollPane sp = Theme.slimScroll(hist);
                sp.setPreferredSize(new Dimension(280, 95));
                sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
                p.add(RootSheetDialog.fieldLabel("Lịch sử phản hồi & Trả lời từ Admin"));
                p.add(Box.createVerticalStrut(4));
                p.add(sp);
            }
        } catch (Exception ignored) {}

        if (RootSheetDialog.showFormSheet(this, "Phản hồi & Báo lỗi tới Admin",
                "Gửi trực tiếp cho Admin quản lý qua TCP Socket", p, "Gửi phản hồi", Theme.PRIMARY_DEEP)) {
            runTcpMutation("SEND_REVIEW", Map.of(
                    "category", String.valueOf(cbCat.getSelectedItem()),
                    "rating", Theme.num(cbS.getSelectedItem()),
                    "comment", txtC.getText().trim()), "Đã gửi phản hồi tới Admin!");
        }
    }

    private void addSheetRow(JPanel parent, String label, JComponent field) {
        parent.add(RootSheetDialog.fieldLabel(label));
        parent.add(Box.createVerticalStrut(3));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        parent.add(field);
        parent.add(Box.createVerticalStrut(8));
    }

    private void runTcpMutation(String cmd, Map<String, Object> body, String okMsg) {
        runTcpMutation(cmd, body, okMsg, null);
    }

    private void runTcpMutation(String cmd, Map<String, Object> body, String okMsg, Runnable onSuccess) {
        new SwingWorker<TcpClientTransport.TcpResponse, Void>() {
            @Override protected TcpClientTransport.TcpResponse doInBackground() throws Exception {
                if ("ADD_TRANSACTION".equals(cmd) && body != null
                        && (!DesktopLocationHelper.getCurrentLocation().realDevice
                        || DesktopLocationHelper.FALLBACK_AREA.equals(body.get("locationName")))) {
                    DesktopLocationHelper.GeoPoint g = DesktopLocationHelper.getOrResolveLocationSync();
                    if (g != null && g.realDevice) {
                        body.put("latitude", g.lat);
                        body.put("longitude", g.lng);
                        body.put("locationName", g.areaName);
                    }
                }
                return transport.send(cmd, body);
            }
            @Override protected void done() {
                try {
                    TcpClientTransport.TcpResponse r = get();
                    if (!r.success) {
                        if ("SESSION_REVOKED".equals(r.errorCode) || "IP_BLOCKED".equals(r.errorCode)) {
                            handleSessionRevoked(r.message);
                            return;
                        }
                        JOptionPane.showMessageDialog(MainWorkspacePanel.this, r.message);
                        return;
                    }
                    if (onSuccess != null) onSuccess.run();
                    if (okMsg != null) JOptionPane.showMessageDialog(MainWorkspacePanel.this, okMsg);
                    loadDashboard();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainWorkspacePanel.this, "Lỗi TCP Socket: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void saveBatchOverTcp(List<Map<String, Object>> batch) {
        new SwingWorker<Integer, Void>() {
            @Override protected Integer doInBackground() throws Exception {
                DesktopLocationHelper.GeoPoint g = DesktopLocationHelper.getOrResolveLocationSync();
                int saved = 0;
                for (Map<String, Object> req : batch) {
                    if (g != null && g.realDevice && DesktopLocationHelper.FALLBACK_AREA.equals(req.get("locationName"))) {
                        req.put("latitude", g.lat);
                        req.put("longitude", g.lng);
                        req.put("locationName", g.areaName);
                    }
                    TcpClientTransport.TcpResponse r = transport.send("ADD_TRANSACTION", req);
                    if (r.success) saved++;
                }
                return saved;
            }
            @Override protected void done() {
                try {
                    int n = get();
                    switchPage(lastContentPage);
                    loadDashboard();
                    JOptionPane.showMessageDialog(MainWorkspacePanel.this, "Đã lưu " + n + " giao dịch qua TCP Socket!");
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainWorkspacePanel.this, "Lỗi lưu hàng loạt: " + ex.getMessage());
                }
            }
        }.execute();
    }

    @Override
    public void onTrace(TcpClientTransport.TcpTrace t) {
        SwingUtilities.invokeLater(() -> {
            if (btnTcpDot == null) return;
            if (t.success) {
                btnTcpDot.setStyle(Theme.INCOME, Color.WHITE, Theme.SURFACE);
                btnTcpDot.setToolTipText("TCP Socket 9090: Đã kết nối (" + t.latencyMs + "ms)");
            } else {
                btnTcpDot.setStyle(Theme.EXPENSE, Color.WHITE, Theme.SURFACE);
                btnTcpDot.setToolTipText("TCP Socket 9090: Lỗi kết nối");
            }
        });
    }

    // ==================== HELPERS ====================

    private Theme.RoundButton iconCircleBtn(Theme.IconKind kind, Color bg, Color fg) {
        Theme.RoundButton b = new Theme.RoundButton("", 18, bg, fg, bg == Theme.SURFACE ? Theme.BORDER : null);
        b.setIcon(Theme.vectorIcon(kind, fg, 16));
        b.setPreferredSize(new Dimension(36, 36));
        b.setBorder(new EmptyBorder(0, 0, 0, 0));
        return b;
    }

    private Theme.RoundPanel emptyCard(String msg) {
        Theme.RoundPanel c = Theme.whiteCard(18, 16, 14);
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        JLabel l = new JLabel(msg, SwingConstants.CENTER);
        l.setFont(Theme.FONT_SMALL);
        l.setForeground(Theme.TEXT_MUTED);
        c.add(l, BorderLayout.CENTER);
        return c;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listOfMaps(Object obj) {
        if (!(obj instanceof List<?> list)) return new ArrayList<>();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) out.add((Map<String, Object>) m);
        }
        return out;
    }

    @FunctionalInterface
    private interface SimpleDocListener extends javax.swing.event.DocumentListener {
        void onChange();
        @Override default void insertUpdate(javax.swing.event.DocumentEvent e) { onChange(); }
        @Override default void removeUpdate(javax.swing.event.DocumentEvent e) { onChange(); }
        @Override default void changedUpdate(javax.swing.event.DocumentEvent e) { onChange(); }
    }
}
