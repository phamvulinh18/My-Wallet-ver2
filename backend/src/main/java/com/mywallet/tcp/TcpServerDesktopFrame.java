package com.mywallet.tcp;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * My Wallet TCP Server Console — Apple iOS / macOS HIG Edition.
 * Tối giản chữ, giàu trực quan (sơ đồ Server <-> Clients <-> MySQL trực tiếp), bo góc mượt,
 * bóng đổ nhẹ, iOS Toggle Switch, Segmented Controls và đầy đủ công cụ Lập trình mạng.
 */
@Component
public class TcpServerDesktopFrame implements TcpWalletServer.TcpMonitorListener {

    // Apple iOS / macOS System Palette (Light Grouped)
    private static final Color BG_GROUPED = Color.decode("#F2F2F7");
    private static final Color SIDEBAR_BG = Color.decode("#EFEFF4");
    private static final Color CARD_BG = Color.WHITE;
    private static final Color FILL_SUBTLE = Color.decode("#F5F5F8");
    private static final Color FILL_TRACK = Color.decode("#E5E5EA");
    private static final Color SEPARATOR = Color.decode("#E5E5EA");
    private static final Color HAIRLINE = new Color(0, 0, 0, 16);

    private static final Color LABEL_1 = Color.decode("#1C1C1E");
    private static final Color LABEL_2 = Color.decode("#48484A");
    private static final Color LABEL_3 = Color.decode("#6C6C70"); // WCAG AA >=4.5:1 on white & grouped gray

    private static final Color IOS_BLUE = Color.decode("#007AFF");
    private static final Color IOS_BLUE_DARK = Color.decode("#005FCC");
    private static final Color IOS_BLUE_SOFT = new Color(0, 122, 255, 24);

    private static final Color IOS_GREEN = Color.decode("#34C759");
    private static final Color IOS_GREEN_TXT = Color.decode("#1E8E3E");
    private static final Color IOS_GREEN_SOFT = new Color(52, 199, 89, 28);

    private static final Color IOS_INDIGO = Color.decode("#5856D6");
    private static final Color IOS_INDIGO_SOFT = new Color(88, 86, 214, 24);

    private static final Color IOS_ORANGE = Color.decode("#FF9500");
    private static final Color IOS_ORANGE_TXT = Color.decode("#C96A00");
    private static final Color IOS_ORANGE_SOFT = new Color(255, 149, 0, 26);

    private static final Color IOS_RED = Color.decode("#FF3B30");
    private static final Color IOS_RED_TXT = Color.decode("#D70015");
    private static final Color IOS_RED_SOFT = new Color(255, 59, 48, 24);

    private static final Color IOS_TEAL = Color.decode("#30B0C7");
    private static final Color IOS_TEAL_SOFT = new Color(48, 176, 199, 26);

    // macOS Dark Terminal Palette
    private static final Color MAC_TERM_BG = Color.decode("#1C1C1E");
    private static final Color MAC_TERM_BAR = Color.decode("#262629");
    private static final Color MAC_TERM_LINE = Color.decode("#38383A");
    private static final Color MAC_TXT = Color.decode("#F2F2F7");
    private static final Color MAC_MUTED = Color.decode("#8E8E93");
    private static final Color MAC_GREEN = Color.decode("#30D158");
    private static final Color MAC_BLUE = Color.decode("#64D2FF");
    private static final Color MAC_PURPLE = Color.decode("#BF5AF2");
    private static final Color MAC_AMBER = Color.decode("#FFD60A");
    private static final Color MAC_RED = Color.decode("#FF6961");

    // Clean Sans & Mono Fonts (Windows Segoe UI matches SF Pro weight rhythm closely)
    private static final Font F_LARGE_TITLE = new Font("Segoe UI", Font.BOLD, 24);
    private static final Font F_BRAND = new Font("Segoe UI", Font.BOLD, 15);
    private static final Font F_CARD_TITLE = new Font("Segoe UI", Font.BOLD, 14);
    private static final Font F_KPI_NUM = new Font("Segoe UI", Font.BOLD, 27);
    private static final Font F_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font F_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    private static final Font F_SUB = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font F_SUB_BOLD = new Font("Segoe UI", Font.BOLD, 12);
    private static final Font F_CAP = new Font("Segoe UI", Font.PLAIN, 11);
    private static final Font F_CAP_BOLD = new Font("Segoe UI", Font.BOLD, 11);
    private static final Font F_MONO = new Font("Consolas", Font.PLAIN, 11);
    private static final Font F_MONO_BOLD = new Font("Consolas", Font.BOLD, 11);

    private static final DateTimeFormatter LOG_TS = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final TcpWalletServer tcpServer;
    private final Instant startedAt = Instant.now();
    private final List<TcpWalletServer.TcpSessionRecord> allSessions = new ArrayList<>();
    private final List<CategorizedLog> logHistory = new ArrayList<>();
    private final List<Process> spawnedClients = new ArrayList<>();
    private int clientSpawnSeq = 0;

    private final int[] reqPerSecSeries = new int[50];
    private final int[] latencySeries = new int[36];
    private int reqThisSecond = 0;
    private boolean chartsPaused = false;
    private String lastStage = "BIND_LISTEN";
    private String dbMiniText = "0 user · 0 ví · 0 GD";

    private static final class CategorizedLog {
        String ts;
        final String lane; // ADMIN | USER | SYSTEM
        final String category, tag, msg;
        long lastEpochMs;
        int repeat = 1;
        CategorizedLog(String ts, String lane, String category, String tag, String msg, long nowMs) {
            this.ts = ts; this.lane = lane; this.category = category; this.tag = tag; this.msg = msg; this.lastEpochMs = nowMs;
        }
    }

    // Core Shell refs
    private JFrame frame;
    private final CardLayout pageCards = new CardLayout();
    private final JPanel pageHost = new JPanel(pageCards);
    private final Map<String, IosNavRow> navRows = new LinkedHashMap<>();
    private String currentTab = "OVERVIEW";

    private JLabel lblPageTitle, lblSideState, lblSideUptime, lblSideLan;
    private IosSwitch swServer;
    private IosPillBtn btnSideAddClient;

    // Overview refs
    private JLabel lblKpiConn, lblKpiConnSub;
    private JLabel lblKpiOnline, lblKpiOnlineSub;
    private JLabel lblKpiData, lblKpiDataSub;
    private JLabel lblKpiLat, lblKpiLatSub;
    private JLabel lblBannerStatus;
    private JTextPane liveFeedPane;
    private StyledDocument liveFeedDoc;
    private TopologyCanvas topologyCanvas;
    private SparklinePanel chartTraffic, chartLatency;

    // Clients refs
    private JPanel clientCardsHost;
    private String clientLaneFilter = "ALL"; // ALL | ADMIN | USER
    private JLabel lblClientsBadge, lblSpawnCount, lblPoolSplit, lblLoginLocks;
    private DefaultListModel<String> blockedIpModel;
    private JList<String> blockedIpList;
    private JTextField txtBlockIp;
    private IosSegmented segRateLimit;

    // Logs & Packets refs
    private final CardLayout logSubCards = new CardLayout();
    private final JPanel logSubHost = new JPanel(logSubCards);
    private IosSegmented segLogView;
    private String logLaneFilter = "ALL"; // ALL | USER | ADMIN | SYSTEM
    private String logCatFilter = "ALL";
    private final Map<String, IosPillBtn> logCatBtns = new LinkedHashMap<>();
    private JTextField txtLogSearch;
    private boolean logAutoScroll = true;
    private JTextPane logPane;
    private StyledDocument logDoc;
    private JLabel lblLogCount;

    private DefaultTableModel pktModel;
    private JTable pktTable;
    private JTextField txtPktSearch;
    private String pktStatus = "ALL";
    private JLabel lblPktTrace;
    private JTextArea txtReqJson, txtResJson;

    // Tools / Server info refs (pure TCP Socket Server — business admin belongs to Remote @admin Client)
    private String serverLanIp = "127.0.0.1";
    private JLabel lblToolPoolSplit, lblToolState, lblChkSocket, lblChkPackets, lblChkPools;
    private long stringPacketCount = 0;
    private long filePacketCount = 0;
    private IosSwitch swRemoteAdmin;
    private int benchCount = 20;
    private JLabel lblBenchVal, lblBenchSub;
    private JProgressBar benchBar;
    private JTextField txtRawJson;
    private JTextArea txtRawOut;

    private Timer secTimer, animTimer;

    public TcpServerDesktopFrame(TcpWalletServer tcpServer) {
        this.tcpServer = tcpServer;
    }

    @PostConstruct
    public void initWindow() {
        tcpServer.addListener(this);
        if (GraphicsEnvironment.isHeadless()) return;
        SwingUtilities.invokeLater(this::buildAndShowGui);
    }

    void buildAndShowGui() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        int port = tcpServer.getTcpPort();
        String lanIp = resolveLanIp();
        this.serverLanIp = lanIp;

        frame = new JFrame("My Wallet TCP Server · " + lanIp + ":" + port);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setSize(1240, 820);
        frame.setMinimumSize(new Dimension(1020, 700));
        frame.setLocationRelativeTo(null);
        frame.setIconImage(createAppIcon());

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG_GROUPED);

        root.add(buildSidebar(port, lanIp), BorderLayout.WEST);

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(BG_GROUPED);
        right.add(buildTopHeader(), BorderLayout.NORTH);

        pageHost.setOpaque(false);
        pageHost.setBorder(new EmptyBorder(6, 22, 18, 22));
        pageHost.add(buildOverviewPage(), "OVERVIEW");
        pageHost.add(buildClientsPage(), "CLIENTS");
        pageHost.add(buildLogsAndPacketsPage(), "LOGS");
        pageHost.add(buildAdminPage(), "ADMIN");
        right.add(pageHost, BorderLayout.CENTER);

        root.add(right, BorderLayout.CENTER);
        frame.setContentPane(root);
        registerGlobalShortcuts();
        switchTab("OVERVIEW");
        frame.setVisible(true);

        boolean up = tcpServer.isListening();
        updateServerToggleUI(up);
        if (up) {
            lastStage = "BIND_LISTEN";
            recordLog("SYSTEM", "SERVER", "TCP ServerSocket sẵn sàng tại 0.0.0.0:" + port);
        } else {
            recordLog("SYSTEM", "SERVER", "Đang khởi tạo cổng " + port + "...");
        }

        List<TcpWalletServer.TcpSessionRecord> prev = tcpServer.getRecentSessions();
        if (prev != null && !prev.isEmpty()) {
            allSessions.addAll(prev);
            rebuildPacketTable();
        }
        refreshMetrics(true);

        secTimer = new Timer(1000, e -> onSecondTick());
        secTimer.start();

        animTimer = new Timer(45, e -> {
            if (topologyCanvas != null && "OVERVIEW".equals(currentTab)) {
                topologyCanvas.stepAnimation();
            }
        });
        animTimer.start();
    }

    // ==================== MACOS / IPADOS SIDEBAR ====================

    private JPanel buildSidebar(int port, String lanIp) {
        JPanel sb = new JPanel(new BorderLayout());
        sb.setBackground(SIDEBAR_BG);
        sb.setPreferredSize(new Dimension(232, 0));
        sb.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, SEPARATOR));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBorder(new EmptyBorder(20, 14, 12, 14));

        // App icon + brand
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        brand.setBorder(new EmptyBorder(0, -2, 0, 0));
        brand.add(new JLabel(createAppBadge(38)));
        JPanel bCol = new JPanel();
        bCol.setOpaque(false);
        bCol.setLayout(new BoxLayout(bCol, BoxLayout.Y_AXIS));
        JLabel bn = new JLabel("My Wallet");
        bn.setFont(F_BRAND); bn.setForeground(LABEL_1);
        bn.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        JLabel bs = new JLabel("Server :" + port);
        bs.setFont(F_CAP); bs.setForeground(LABEL_3);
        bs.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        bCol.add(bn); bCol.add(bs);
        brand.add(bCol);
        top.add(brand);
        top.add(Box.createVerticalStrut(18));

        // iOS Server Toggle Card
        IosCard powerCard = new IosCard(16);
        powerCard.setLayout(new BoxLayout(powerCard, BoxLayout.Y_AXIS));
        powerCard.setInnerPadding(11, 13, 11, 13);
        powerCard.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        powerCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));

        JPanel pRow = new JPanel(new BorderLayout(8, 0));
        pRow.setOpaque(false);
        pRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        lblSideState = new JLabel("● Đang chạy");
        lblSideState.setFont(F_SUB_BOLD);
        lblSideState.setForeground(IOS_GREEN_TXT);
        swServer = new IosSwitch(true, on -> {
            if (on) {
                tcpServer.start();
            } else {
                int c = JOptionPane.showConfirmDialog(frame,
                        "Tạm dừng cổng TCP :" + tcpServer.getTcpPort() + "?",
                        "Server TCP", JOptionPane.YES_NO_OPTION);
                if (c == JOptionPane.YES_OPTION) tcpServer.stopListening();
                else swServer.setOn(true);
            }
        });
        pRow.add(lblSideState, BorderLayout.CENTER);
        pRow.add(swServer, BorderLayout.EAST);

        lblSideUptime = new JLabel("00:00:00");
        lblSideUptime.setFont(F_MONO);
        lblSideUptime.setForeground(LABEL_3);
        lblSideUptime.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        powerCard.add(pRow);
        powerCard.add(Box.createVerticalStrut(5));
        powerCard.add(lblSideUptime);
        top.add(powerCard);
        top.add(Box.createVerticalStrut(18));

        // 4 Clean Apple Settings-style nav rows
        addNav(top, "OVERVIEW", "Tổng quan", IOS_BLUE, Glyph.HOME);
        addNav(top, "CLIENTS", "Clients", IOS_GREEN, Glyph.CLIENTS);
        addNav(top, "LOGS", "Nhật ký", IOS_INDIGO, Glyph.LOG);
        addNav(top, "ADMIN", "Kiểm thử", IOS_ORANGE, Glyph.ADMIN);

        sb.add(top, BorderLayout.NORTH);

        // Footer: + Mở Client button + Click-to-copy LAN
        JPanel foot = new JPanel();
        foot.setOpaque(false);
        foot.setLayout(new BoxLayout(foot, BoxLayout.Y_AXIS));
        foot.setBorder(new EmptyBorder(10, 14, 18, 14));

        btnSideAddClient = new IosPillBtn("+ Mở Client", 12, IOS_BLUE, Color.WHITE, null);
        btnSideAddClient.setHoverColor(IOS_BLUE_DARK);
        btnSideAddClient.setFont(F_BODY_BOLD);
        btnSideAddClient.setBorder(new EmptyBorder(10, 14, 10, 14));
        btnSideAddClient.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        btnSideAddClient.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btnSideAddClient.addActionListener(e -> launchDesktopClient());

        lblSideLan = new JLabel("LAN " + lanIp + ":" + port + "  ·  Copy");
        lblSideLan.setFont(F_CAP);
        lblSideLan.setForeground(LABEL_3);
        lblSideLan.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lblSideLan.setBorder(new EmptyBorder(9, 4, 0, 0));
        lblSideLan.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        lblSideLan.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                copyText(lanIp + ":" + port);
                lblSideLan.setText("Đã copy " + lanIp + ":" + port);
                lblSideLan.setForeground(IOS_BLUE);
                Timer t = new Timer(1400, ev -> {
                    lblSideLan.setText("LAN " + lanIp + ":" + port + "  ·  Copy");
                    lblSideLan.setForeground(LABEL_3);
                });
                t.setRepeats(false); t.start();
            }
        });

        foot.add(btnSideAddClient);
        foot.add(lblSideLan);
        sb.add(foot, BorderLayout.SOUTH);
        return sb;
    }

    private void addNav(JPanel host, String key, String label, Color badgeColor, Glyph glyph) {
        IosNavRow row = new IosNavRow(label, badgeColor, glyph, () -> switchTab(key));
        row.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        navRows.put(key, row);
        host.add(row);
        host.add(Box.createVerticalStrut(4));
    }

    private JPanel buildTopHeader() {
        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(18, 24, 10, 24));

        lblPageTitle = new JLabel("Tổng quan");
        lblPageTitle.setFont(F_LARGE_TITLE);
        lblPageTitle.setForeground(LABEL_1);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        actions.setOpaque(false);

        IosPillBtn btnSync = new IosPillBtn("Làm mới", 11, CARD_BG, LABEL_1, HAIRLINE);
        btnSync.setFont(F_SUB_BOLD);
        btnSync.setBorder(new EmptyBorder(7, 14, 7, 14));
        btnSync.addActionListener(e -> {
            refreshMetrics(true);
            if ("CLIENTS".equals(currentTab)) { refreshClientCards(); refreshBlockedList(); }
            flashBtn(btnSync, "✓ Đã cập nhật", IOS_GREEN_SOFT, IOS_GREEN_TXT, "Làm mới", CARD_BG, LABEL_1);
        });

        IosPillBtn btnBackup = new IosPillBtn("Sao lưu DB", 11, CARD_BG, LABEL_1, HAIRLINE);
        btnBackup.setFont(F_SUB_BOLD);
        btnBackup.setBorder(new EmptyBorder(7, 14, 7, 14));
        btnBackup.setToolTipText("Xuất toàn bộ bản sao lưu MySQL (.json)");
        btnBackup.addActionListener(e -> exportDbBackup(btnBackup));

        IosPillBtn btnPing = new IosPillBtn("Ping TCP", 11, IOS_BLUE_SOFT, IOS_BLUE, null);
        btnPing.setFont(F_SUB_BOLD);
        btnPing.setBorder(new EmptyBorder(7, 14, 7, 14));
        btnPing.addActionListener(e -> runPing(btnPing));

        actions.add(btnBackup);
        actions.add(btnSync);
        actions.add(btnPing);

        head.add(lblPageTitle, BorderLayout.WEST);
        head.add(actions, BorderLayout.EAST);
        return head;
    }

    void switchTab(String key) {
        currentTab = key;
        pageCards.show(pageHost, key);
        for (var e : navRows.entrySet()) {
            e.getValue().setActive(e.getKey().equals(key));
        }
        lblPageTitle.setText(switch (key) {
            case "CLIENTS" -> "Clients";
            case "LOGS" -> "Nhật ký";
            case "ADMIN" -> "Kiểm thử Socket";
            default -> "Tổng quan";
        });
        if ("CLIENTS".equals(key)) {
            refreshClientCards();
            refreshBlockedList();
        }
    }

    void switchLogSub(boolean showPackets) {
        if (segLogView != null) segLogView.setSelectedIndex(showPackets ? 1 : 0);
        logSubCards.show(logSubHost, showPackets ? "PACKETS" : "LOGS");
    }

    // ==================== TAB 1: OVERVIEW (TOPOLOGY + KPI + CHARTS) ====================

    private JPanel buildOverviewPage() {
        JPanel page = new JPanel();
        page.setOpaque(false);
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));

        // 0. Server Identity Strip — shows exact IP & Socket Port at first glance (core Client-Server requirement)
        IosCard idBar = new IosCard(16);
        idBar.setLayout(new BorderLayout(12, 0));
        idBar.setInnerPadding(8, 16, 8, 14);
        idBar.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        idBar.setPreferredSize(new Dimension(0, 46));
        idBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));

        JPanel idLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        idLeft.setOpaque(false);
        idLeft.setBorder(new EmptyBorder(0, -10, 0, 0));
        lblBannerStatus = makePillTag(
                tcpServer.isListening() ? "● Đang lắng nghe" : "● Đã dừng",
                tcpServer.isListening() ? IOS_GREEN_SOFT : IOS_RED_SOFT,
                tcpServer.isListening() ? IOS_GREEN_TXT : IOS_RED_TXT);
        JLabel lIpCap = new JLabel("IP Máy chủ:");
        lIpCap.setFont(F_CAP_BOLD); lIpCap.setForeground(LABEL_3);
        JLabel lIpVal = new JLabel(serverLanIp + ":" + tcpServer.getTcpPort());
        lIpVal.setFont(new Font("Consolas", Font.BOLD, 13)); lIpVal.setForeground(IOS_BLUE);
        JLabel lSep = new JLabel("·");
        lSep.setForeground(LABEL_3);
        JLabel lBind = new JLabel("Bind 0.0.0.0:" + tcpServer.getTcpPort());
        lBind.setFont(F_MONO); lBind.setForeground(LABEL_2);
        idLeft.add(lblBannerStatus);
        idLeft.add(lIpCap);
        idLeft.add(lIpVal);
        idLeft.add(lSep);
        idLeft.add(lBind);

        JPanel idRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        idRight.setOpaque(false);
        idRight.setBorder(new EmptyBorder(0, 0, 0, -8));
        idRight.add(makePillTag("TCP thuần · Không HTTP/API", IOS_GREEN_SOFT, IOS_GREEN_TXT));
        IosPillBtn bCopyTop = new IosPillBtn("Copy IP", 8, IOS_BLUE_SOFT, IOS_BLUE, null);
        bCopyTop.setFont(F_CAP_BOLD); bCopyTop.setBorder(new EmptyBorder(4, 10, 4, 10));
        bCopyTop.addActionListener(e -> {
            copyText(serverLanIp + ":" + tcpServer.getTcpPort());
            flashBtn(bCopyTop, "✓ Đã copy", IOS_GREEN_SOFT, IOS_GREEN_TXT, "Copy IP", IOS_BLUE_SOFT, IOS_BLUE);
        });
        idRight.add(bCopyTop);
        idBar.add(idLeft, BorderLayout.WEST);
        idBar.add(idRight, BorderLayout.EAST);
        page.add(idBar);
        page.add(Box.createVerticalStrut(10));

        // 1. Live Server <-> Clients <-> MySQL Topology Hero Card
        IosCard topoCard = new IosCard(20);
        topoCard.setLayout(new BorderLayout(0, 6));
        topoCard.setInnerPadding(12, 18, 10, 18);
        topoCard.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        topoCard.setPreferredSize(new Dimension(0, 290));
        topoCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 305));

        JPanel tHead = new JPanel(new BorderLayout(12, 0));
        tHead.setOpaque(false);
        JPanel tLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tLeft.setOpaque(false);
        tLeft.setBorder(new EmptyBorder(0, -8, 0, 0));
        JLabel tTitle = new JLabel("Sơ đồ kết nối trực tiếp");
        tTitle.setFont(F_CARD_TITLE);
        tTitle.setForeground(LABEL_1);
        JLabel tSub = new JLabel("Client gửi gói chuỗi / file → Server xử lý → trả kết quả");
        tSub.setFont(F_CAP);
        tSub.setForeground(LABEL_3);
        tLeft.add(tTitle);
        tLeft.add(tSub);

        JPanel tLegend = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        tLegend.setOpaque(false);
        tLegend.setBorder(new EmptyBorder(0, 0, 0, -6));
        tLegend.add(makePillTag("● Luồng Admin", IOS_INDIGO_SOFT, IOS_INDIGO));
        tLegend.add(makePillTag("● Luồng User", IOS_BLUE_SOFT, IOS_BLUE));
        tLegend.add(makePillTag("● CSDL :3307", FILL_SUBTLE, LABEL_2));

        tHead.add(tLeft, BorderLayout.WEST);
        tHead.add(tLegend, BorderLayout.EAST);

        topologyCanvas = new TopologyCanvas(
                this::launchDesktopClient,
                () -> switchTab("CLIENTS"));

        topoCard.add(tHead, BorderLayout.NORTH);
        topoCard.add(topologyCanvas, BorderLayout.CENTER);
        page.add(topoCard);
        page.add(Box.createVerticalStrut(10));

        // 2. 4 Compact Apple Big-Number Metric Tiles
        JPanel kpiRow = new JPanel(new GridLayout(1, 4, 10, 0));
        kpiRow.setOpaque(false);
        kpiRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        kpiRow.setPreferredSize(new Dimension(0, 96));
        kpiRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        lblKpiConn = new JLabel("0");
        lblKpiConnSub = new JLabel("Admin 0 · User 0 gói");
        kpiRow.add(makeIosKpi("Kết nối TCP", lblKpiConn, lblKpiConnSub, IOS_BLUE, IOS_BLUE_SOFT, Glyph.FLOW));

        lblKpiOnline = new JLabel("0");
        lblKpiOnlineSub = new JLabel("0 Admin · 0 User");
        kpiRow.add(makeIosKpi("Client online", lblKpiOnline, lblKpiOnlineSub, IOS_GREEN_TXT, IOS_GREEN_SOFT, Glyph.CLIENTS));

        lblKpiData = new JLabel("0 B");
        lblKpiDataSub = new JLabel("0 B ↓ · 0 B ↑");
        kpiRow.add(makeIosKpi("Lưu lượng", lblKpiData, lblKpiDataSub, IOS_INDIGO, IOS_INDIGO_SOFT, Glyph.DATA));

        lblKpiLat = new JLabel("0 ms");
        lblKpiLatSub = new JLabel("100% thành công");
        kpiRow.add(makeIosKpi("Độ trễ TB", lblKpiLat, lblKpiLatSub, IOS_ORANGE_TXT, IOS_ORANGE_SOFT, Glyph.CLOCK));

        page.add(kpiRow);
        page.add(Box.createVerticalStrut(10));

        // 3. Bottom Split: Live Vietnamese Socket Feed (62%) + 2 Compact Sparklines (38%)
        JPanel bottom = new JPanel(new GridBagLayout());
        bottom.setOpaque(false);
        bottom.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        GridBagConstraints bg = new GridBagConstraints();
        bg.gridy = 0; bg.fill = GridBagConstraints.BOTH; bg.weighty = 1.0;

        IosDarkCard feedCard = new IosDarkCard(18);
        feedCard.setLayout(new BorderLayout());
        feedCard.setPreferredSize(new Dimension(0, 180));
        JPanel fBar = macTitleBar();
        JPanel fLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        fLeft.setOpaque(false);
        fLeft.add(new TrafficDots());
        JLabel fTitle = new JLabel("Gói tin trực tiếp  ·  Nhận → Xử lý → Trả KQ");
        fTitle.setFont(F_CAP_BOLD); fTitle.setForeground(Color.decode("#E5E5EA"));
        fLeft.add(fTitle);
        IosPillBtn bOpenLogs = darkGhostBtn("Xem chi tiết →");
        bOpenLogs.addActionListener(e -> switchTab("LOGS"));
        fBar.add(fLeft, BorderLayout.WEST);
        fBar.add(bOpenLogs, BorderLayout.EAST);

        liveFeedPane = new JTextPane();
        liveFeedPane.setEditable(false);
        liveFeedPane.setBackground(MAC_TERM_BG);
        liveFeedPane.setForeground(MAC_TXT);
        liveFeedPane.setBorder(new EmptyBorder(8, 12, 8, 12));
        liveFeedDoc = liveFeedPane.getStyledDocument();
        JScrollPane fsp = new JScrollPane(liveFeedPane,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        fsp.setBorder(new EmptyBorder(0, 2, 6, 2));
        fsp.setOpaque(false);
        fsp.getViewport().setBackground(MAC_TERM_BG);
        styleScrollBar(fsp.getVerticalScrollBar(), MAC_TERM_BG, Color.decode("#48484A"));
        feedCard.add(fBar, BorderLayout.NORTH);
        feedCard.add(fsp, BorderLayout.CENTER);

        // Single full-height sparkline container with smooth "Lưu lượng | Phản hồi" switcher
        JPanel chartWrap = new JPanel(new BorderLayout(0, 6));
        chartWrap.setOpaque(false);
        chartWrap.setPreferredSize(new Dimension(0, 195));
        CardLayout chartCards = new CardLayout();
        JPanel chartHost = new JPanel(chartCards);
        chartHost.setOpaque(false);
        chartTraffic = new SparklinePanel("Lưu lượng", "gói/s", IOS_BLUE, 0, true, () -> {
            chartsPaused = !chartsPaused;
            return chartsPaused;
        });
        chartLatency = new SparklinePanel("Phản hồi", "ms", IOS_GREEN, 120, false, null);
        chartHost.add(chartTraffic, "TRAFFIC");
        chartHost.add(chartLatency, "LATENCY");
        IosSegmented segChart = new IosSegmented(new String[]{"Lưu lượng (gói/s)", "Độ trễ (ms)"}, idx -> {
            chartCards.show(chartHost, idx == 0 ? "TRAFFIC" : "LATENCY");
        });
        segChart.setPreferredSize(new Dimension(0, 28));
        chartWrap.add(segChart, BorderLayout.NORTH);
        chartWrap.add(chartHost, BorderLayout.CENTER);

        bg.gridx = 0; bg.weightx = 0.64; bg.insets = new Insets(0, 0, 0, 10);
        bottom.add(feedCard, bg);
        bg.gridx = 1; bg.weightx = 0.36; bg.insets = new Insets(0, 0, 0, 0);
        bottom.add(chartWrap, bg);

        page.add(bottom);
        return page;
    }

    private JPanel makeIosKpi(String label, JLabel num, JLabel sub, Color tint, Color softBg, Glyph glyph) {
        IosCard c = new IosCard(18);
        c.setLayout(new BorderLayout(8, 0));
        c.setInnerPadding(10, 15, 10, 14);

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

        JLabel l = new JLabel(label);
        l.setFont(F_SUB_BOLD);
        l.setForeground(LABEL_3);
        l.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        num.setFont(new Font("Segoe UI", Font.BOLD, 24));
        num.setForeground(LABEL_1);
        num.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        sub.setFont(F_CAP);
        sub.setForeground(LABEL_2);
        sub.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        col.add(l);
        col.add(Box.createVerticalStrut(4));
        col.add(num);
        col.add(Box.createVerticalStrut(2));
        col.add(sub);

        JLabel ic = new JLabel(createSoftGlyphBadge(glyph, tint, softBg, 34));
        ic.setVerticalAlignment(SwingConstants.TOP);

        c.add(col, BorderLayout.CENTER);
        c.add(ic, BorderLayout.EAST);
        return c;
    }

    // ==================== TAB 2: CLIENTS & FIREWALL ====================

    private JPanel buildClientsPage() {
        JPanel page = new JPanel(new BorderLayout(0, 14));
        page.setOpaque(false);

        // Top: Active Online Clients (Apple Card Rows)
        IosCard onlineCard = new IosCard(20);
        onlineCard.setLayout(new BorderLayout(0, 10));
        onlineCard.setInnerPadding(16, 20, 14, 20);

        JPanel oHead = new JPanel(new BorderLayout(8, 0));
        oHead.setOpaque(false);
        JPanel oLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        oLeft.setOpaque(false);
        oLeft.setBorder(new EmptyBorder(0, -8, 0, 0));
        JLabel ot = new JLabel("Đang kết nối");
        ot.setFont(F_CARD_TITLE); ot.setForeground(LABEL_1);
        lblClientsBadge = makePillTag("0", IOS_GREEN_SOFT, IOS_GREEN_TXT);
        String[] cLanes = {"ALL", "USER", "ADMIN"};
        IosSegmented segClientLane = new IosSegmented(new String[]{"Tất cả", "User", "Admin"}, idx -> {
            clientLaneFilter = cLanes[idx];
            refreshClientCards();
        });
        segClientLane.setPreferredSize(new Dimension(210, 29));
        oLeft.add(ot); oLeft.add(lblClientsBadge); oLeft.add(Box.createHorizontalStrut(6)); oLeft.add(segClientLane);

        JPanel oRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        oRight.setOpaque(false);
        lblSpawnCount = new JLabel("0 cửa sổ");
        lblSpawnCount.setFont(F_CAP); lblSpawnCount.setForeground(LABEL_3);
        IosPillBtn bAdd = new IosPillBtn("+ Thêm Client", 10, IOS_BLUE, Color.WHITE, null);
        bAdd.setHoverColor(IOS_BLUE_DARK);
        bAdd.setFont(F_CAP_BOLD);
        bAdd.setBorder(new EmptyBorder(6, 12, 6, 12));
        bAdd.addActionListener(e -> launchDesktopClient());
        IosPillBtn bClose = new IosPillBtn("Đóng hết", 10, IOS_RED_SOFT, IOS_RED_TXT, null);
        bClose.setFont(F_CAP_BOLD);
        bClose.setBorder(new EmptyBorder(6, 11, 6, 11));
        bClose.addActionListener(e -> closeAllSpawnedClients());
        oRight.add(lblSpawnCount); oRight.add(bAdd); oRight.add(bClose);
        oHead.add(oLeft, BorderLayout.WEST);
        oHead.add(oRight, BorderLayout.EAST);

        clientCardsHost = new WidthTrackPanel();
        clientCardsHost.setOpaque(false);
        clientCardsHost.setLayout(new BoxLayout(clientCardsHost, BoxLayout.Y_AXIS));

        JScrollPane csp = new JScrollPane(clientCardsHost,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        csp.setBorder(null);
        csp.setOpaque(false);
        csp.getViewport().setOpaque(false);
        styleScrollBar(csp.getVerticalScrollBar(), CARD_BG, FILL_TRACK);

        onlineCard.add(oHead, BorderLayout.NORTH);
        onlineCard.add(csp, BorderLayout.CENTER);

        // Bottom: 2 Clean iOS Grouped Settings Cards
        JPanel bottom = new JPanel(new GridLayout(1, 2, 14, 0));
        bottom.setOpaque(false);
        bottom.setPreferredSize(new Dimension(0, 290));

        // Firewall IP card
        IosCard fwCard = new IosCard(20);
        fwCard.setLayout(new BorderLayout(0, 10));
        fwCard.setInnerPadding(16, 20, 14, 20);
        JLabel fwt = new JLabel("Firewall · Chặn Client / IP");
        fwt.setFont(F_CARD_TITLE); fwt.setForeground(LABEL_1);

        JPanel fwIn = new JPanel(new BorderLayout(8, 0));
        fwIn.setOpaque(false);
        txtBlockIp = makeIosField("Nhập IP (vd 192.168.1.50)...");
        IosPillBtn bBlock = new IosPillBtn("Chặn", 10, IOS_RED, Color.WHITE, null);
        bBlock.setFont(F_SUB_BOLD);
        bBlock.setBorder(new EmptyBorder(6, 14, 6, 14));
        bBlock.addActionListener(e -> {
            String ip = TcpWalletServer.normalizeIp(txtBlockIp.getText());
            if (ip.isEmpty()) return;
            if ("127.0.0.1".equals(ip) && !tcpServer.isIpBlocked(ip)
                    && JOptionPane.showConfirmDialog(frame, "Chặn 127.0.0.1 sẽ chặn tất cả Client chạy trên máy này. Tiếp tục?", "Firewall", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return;
            }
            boolean added = tcpServer.blockIp(ip);
            txtBlockIp.setText("");
            refreshBlockedList();
            refreshClientCards();
            refreshMetrics(false);
            if (added) {
                flashBtn(bBlock, "✓ Đã chặn", IOS_GREEN, Color.WHITE, "Chặn", IOS_RED, Color.WHITE);
            } else {
                flashBtn(bBlock, "Đã có", FILL_TRACK, LABEL_2, "Chặn", IOS_RED, Color.WHITE);
            }
        });
        fwIn.add(txtBlockIp, BorderLayout.CENTER);
        fwIn.add(bBlock, BorderLayout.EAST);

        JPanel fwTop = new JPanel();
        fwTop.setOpaque(false);
        fwTop.setLayout(new BoxLayout(fwTop, BoxLayout.Y_AXIS));
        fwt.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        fwIn.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        fwTop.add(fwt); fwTop.add(Box.createVerticalStrut(10)); fwTop.add(fwIn);

        blockedIpModel = new DefaultListModel<>();
        blockedIpList = new JList<>(blockedIpModel);
        blockedIpList.setFont(F_MONO);
        blockedIpList.setBackground(FILL_SUBTLE);
        blockedIpList.setForeground(LABEL_1);
        blockedIpList.setFixedCellHeight(28);
        blockedIpList.setBorder(new EmptyBorder(4, 10, 4, 10));
        JScrollPane fwSp = new JScrollPane(blockedIpList);
        fwSp.setBorder(BorderFactory.createLineBorder(SEPARATOR, 1, true));

        IosPillBtn bUnblock = new IosPillBtn("Gỡ chặn", 10, FILL_SUBTLE, LABEL_2, null);
        bUnblock.setFont(F_SUB_BOLD);
        bUnblock.setBorder(new EmptyBorder(7, 12, 7, 12));
        bUnblock.setEnabled(false);
        blockedIpList.addListSelectionListener(ev -> {
            boolean hasSel = blockedIpList.getSelectedValue() != null;
            bUnblock.setEnabled(hasSel);
            bUnblock.setColors(hasSel ? IOS_GREEN_SOFT : FILL_SUBTLE, hasSel ? IOS_GREEN_TXT : LABEL_2, null);
        });
        bUnblock.addActionListener(e -> {
            String sel = blockedIpList.getSelectedValue();
            if (sel == null) return;
            boolean ok;
            String shortLabel;
            if (sel.startsWith("[CLIENT] ")) {
                String rest = sel.substring(9);
                int dot = rest.indexOf(" · ");
                String cid = (dot > 0 ? rest.substring(0, dot) : rest).trim();
                ok = tcpServer.unblockClient(cid);
                shortLabel = cid;
            } else {
                String ip = sel.startsWith("[IP] ") ? sel.substring(5).trim() : sel.trim();
                ok = tcpServer.unblockIp(ip);
                shortLabel = ip;
            }
            if (ok) {
                refreshBlockedList();
                refreshClientCards();
                bUnblock.setEnabled(false);
                flashBtn(bUnblock, "✓ Đã gỡ " + shortLabel, IOS_GREEN_SOFT, IOS_GREEN_TXT, "Gỡ chặn", FILL_SUBTLE, LABEL_2);
            }
        });
        fwCard.add(fwTop, BorderLayout.NORTH);
        fwCard.add(fwSp, BorderLayout.CENTER);
        fwCard.add(bUnblock, BorderLayout.SOUTH);

        // Rate Limit & Single-Session Card
        IosCard secCard = new IosCard(20);
        secCard.setLayout(new BoxLayout(secCard, BoxLayout.Y_AXIS));
        secCard.setInnerPadding(16, 20, 16, 20);

        JLabel st = new JLabel("Bảo mật");
        st.setFont(F_CARD_TITLE); st.setForeground(LABEL_1);
        st.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        JLabel rll = new JLabel("Giới hạn tốc độ (req / phút / IP)");
        rll.setFont(F_CAP_BOLD); rll.setForeground(LABEL_3);
        rll.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        int[] rlVals = {0, 30, 60, 120, 300};
        segRateLimit = new IosSegmented(new String[]{"Tắt", "30", "60", "120", "300"}, idx -> {
            tcpServer.setRateLimitPerMin(rlVals[idx]);
        });
        segRateLimit.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        segRateLimit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        secCard.add(st);
        secCard.add(Box.createVerticalStrut(12));
        secCard.add(rll);
        secCard.add(Box.createVerticalStrut(6));
        secCard.add(segRateLimit);
        secCard.add(Box.createVerticalStrut(12));

        // Remote Admin TCP toggle switch
        JPanel raRow = new JPanel(new BorderLayout(8, 0));
        raRow.setOpaque(false);
        raRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        raRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        raRow.setBorder(new EmptyBorder(4, 0, 4, 0));
        JLabel rak = new JLabel("Remote Admin TCP");
        rak.setFont(F_SUB_BOLD); rak.setForeground(LABEL_1);
        rak.setToolTipText("Bật: cho phép @admin quản trị từ xa qua Client TCP (luồng tcp-admin). Tắt: chỉ quản trị trực tiếp trên máy Server.");
        JLabel raState = new JLabel(tcpServer.isRemoteAdminEnabled() ? "Cho phép" : "Chỉ tại Server");
        raState.setFont(F_CAP_BOLD);
        raState.setForeground(tcpServer.isRemoteAdminEnabled() ? IOS_GREEN_TXT : IOS_ORANGE_TXT);
        swRemoteAdmin = new IosSwitch(tcpServer.isRemoteAdminEnabled(), on -> {
            tcpServer.setRemoteAdminEnabled(on);
            raState.setText(on ? "Cho phép" : "Chỉ tại Server");
            raState.setForeground(on ? IOS_GREEN_TXT : IOS_ORANGE_TXT);
        });
        swRemoteAdmin.setToolTipText("Bật/tắt toàn bộ lệnh ADMIN_* từ xa qua TCP Socket");
        JPanel raRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        raRight.setOpaque(false);
        raRight.add(raState); raRight.add(swRemoteAdmin);
        raRow.add(rak, BorderLayout.WEST); raRow.add(raRight, BorderLayout.EAST);
        secCard.add(raRow);
        secCard.add(hairlineSep());

        secCard.add(makeIosSettingRow("Single-Session", "Bật", IOS_GREEN_TXT));
        secCard.add(hairlineSep());
        lblLoginLocks = new JLabel("0 IP đang khóa");
        lblLoginLocks.setFont(F_SUB_BOLD); lblLoginLocks.setForeground(LABEL_2);
        JPanel lockRow = new JPanel(new BorderLayout());
        lockRow.setOpaque(false);
        lockRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        lockRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        lockRow.setBorder(new EmptyBorder(3, 0, 3, 0));
        JLabel lkLbl = new JLabel("Chống Brute-force (5 lần/60s)"); lkLbl.setFont(F_SUB); lkLbl.setForeground(LABEL_1);
        lockRow.add(lkLbl, BorderLayout.WEST); lockRow.add(lblLoginLocks, BorderLayout.EAST);
        secCard.add(lockRow);
        secCard.add(hairlineSep());
        lblPoolSplit = new JLabel("Admin 0 · User 0 gói");
        lblPoolSplit.setFont(F_SUB_BOLD); lblPoolSplit.setForeground(IOS_INDIGO);
        JPanel poolRow = new JPanel(new BorderLayout());
        poolRow.setOpaque(false);
        poolRow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        poolRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        poolRow.setBorder(new EmptyBorder(3, 0, 3, 0));
        JLabel pk = new JLabel("Thread Pool riêng biệt"); pk.setFont(F_SUB); pk.setForeground(LABEL_1);
        poolRow.add(pk, BorderLayout.WEST); poolRow.add(lblPoolSplit, BorderLayout.EAST);
        secCard.add(poolRow);
        secCard.add(hairlineSep());
        secCard.add(makeIosSettingRow("Timeout & Max Payload", "15s · 10 MB", LABEL_2));

        bottom.add(fwCard);
        bottom.add(secCard);

        page.add(onlineCard, BorderLayout.CENTER);
        page.add(bottom, BorderLayout.SOUTH);
        return page;
    }

    private JPanel makeIosSettingRow(String k, String v, Color vColor) {
        JPanel r = new JPanel(new BorderLayout());
        r.setOpaque(false);
        r.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        r.setBorder(new EmptyBorder(6, 0, 6, 0));
        JLabel lk = new JLabel(k); lk.setFont(F_SUB); lk.setForeground(LABEL_1);
        JLabel lv = new JLabel(v); lv.setFont(F_SUB_BOLD); lv.setForeground(vColor);
        r.add(lk, BorderLayout.WEST);
        r.add(lv, BorderLayout.EAST);
        return r;
    }

    // ==================== TAB 3: LOGS & PACKETS (SEGMENTED) ====================

    private JPanel buildLogsAndPacketsPage() {
        JPanel page = new JPanel(new BorderLayout(0, 12));
        page.setOpaque(false);

        // Top Segmented switchers: View (left) + Role Lane (right)
        JPanel topRow = new JPanel(new BorderLayout(12, 0));
        topRow.setOpaque(false);
        segLogView = new IosSegmented(new String[]{"Nhật ký Socket", "Gói tin & Dữ liệu"}, idx -> {
            logSubCards.show(logSubHost, idx == 0 ? "LOGS" : "PACKETS");
        });
        segLogView.setPreferredSize(new Dimension(280, 34));

        String[] lanes = {"ALL", "USER", "ADMIN", "SYSTEM"};
        IosSegmented segLane = new IosSegmented(new String[]{"Tất cả", "User", "Admin", "Hệ thống"}, idx -> {
            logLaneFilter = lanes[idx];
            updateLogCounts();
            rerenderLogs();
            rebuildPacketTable();
        });
        segLane.setPreferredSize(new Dimension(330, 34));

        topRow.add(segLogView, BorderLayout.WEST);
        topRow.add(segLane, BorderLayout.EAST);
        page.add(topRow, BorderLayout.NORTH);

        logSubHost.setOpaque(false);
        logSubHost.add(buildCategorizedLogView(), "LOGS");
        logSubHost.add(buildPacketInspectorView(), "PACKETS");
        page.add(logSubHost, BorderLayout.CENTER);
        return page;
    }

    private JPanel buildCategorizedLogView() {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setOpaque(false);

        // Minimal category chip bar + search
        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        chips.setBorder(new EmptyBorder(0, -6, 0, 0));
        String[][] cats = {
                {"ALL", "Chính"}, {"AUTH", "Phiên"}, {"DATA", "Gói tin"},
                {"SOCKET", "Chi tiết"}, {"ERROR", "Cảnh báo"}, {"SYSTEM", "Hệ thống"}
        };
        for (String[] c : cats) {
            IosPillBtn b = new IosPillBtn(c[1] + " · 0", 14, CARD_BG, LABEL_2, HAIRLINE);
            b.setFont(F_CAP_BOLD);
            b.setBorder(new EmptyBorder(6, 12, 6, 12));
            b.addActionListener(e -> { logCatFilter = c[0]; syncLogCatChips(); rerenderLogs(); });
            logCatBtns.put(c[0], b);
            chips.add(b);
        }
        txtLogSearch = makeIosField("Tìm nhanh...");
        txtLogSearch.setPreferredSize(new Dimension(190, 30));
        onTextChange(txtLogSearch, this::rerenderLogs);
        filterBar.add(chips, BorderLayout.WEST);
        filterBar.add(txtLogSearch, BorderLayout.EAST);

        // macOS Dark Terminal Window
        IosDarkCard term = new IosDarkCard(18);
        term.setLayout(new BorderLayout());

        JPanel tBar = macTitleBar();
        JPanel tLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        tLeft.setOpaque(false);
        tLeft.add(new TrafficDots());
        lblLogCount = new JLabel("0 dòng");
        lblLogCount.setFont(F_CAP);
        lblLogCount.setForeground(MAC_MUTED);
        tLeft.add(lblLogCount);

        JPanel tRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        tRight.setOpaque(false);
        IosPillBtn bAuto = new IosPillBtn("Auto", 8, new Color(48, 209, 88, 36), MAC_GREEN, null);
        bAuto.setFont(F_CAP_BOLD); bAuto.setBorder(new EmptyBorder(4, 10, 4, 10));
        bAuto.addActionListener(e -> {
            logAutoScroll = !logAutoScroll;
            bAuto.setColors(logAutoScroll ? new Color(48, 209, 88, 36) : Color.decode("#38383A"),
                    logAutoScroll ? MAC_GREEN : MAC_MUTED, null);
        });
        IosPillBtn bExp = darkGhostBtn("Xuất .log");
        bExp.addActionListener(e -> exportLogsFile());
        IosPillBtn bCp = darkGhostBtn("Copy");
        bCp.addActionListener(e -> { copyText(logPane.getText()); bCp.setText("OK"); Timer t = new Timer(900, ev -> bCp.setText("Copy")); t.setRepeats(false); t.start(); });
        IosPillBtn bClr = darkGhostBtn("Xóa");
        bClr.addActionListener(e -> { logHistory.clear(); updateLogCounts(); rerenderLogs(); refreshMiniLiveFeed(); });
        tRight.add(bAuto); tRight.add(bExp); tRight.add(bCp); tRight.add(bClr);
        tBar.add(tLeft, BorderLayout.WEST);
        tBar.add(tRight, BorderLayout.EAST);

        logPane = new JTextPane();
        logPane.setEditable(false);
        logPane.setBackground(MAC_TERM_BG);
        logPane.setForeground(MAC_TXT);
        logPane.setFont(F_MONO);
        logPane.setBorder(new EmptyBorder(10, 16, 12, 16));
        logDoc = logPane.getStyledDocument();

        JScrollPane lsp = new JScrollPane(logPane);
        lsp.setBorder(new EmptyBorder(0, 2, 8, 2));
        lsp.setOpaque(false);
        lsp.getViewport().setBackground(MAC_TERM_BG);
        styleScrollBar(lsp.getVerticalScrollBar(), MAC_TERM_BG, Color.decode("#48484A"));

        term.add(tBar, BorderLayout.NORTH);
        term.add(lsp, BorderLayout.CENTER);

        syncLogCatChips();
        wrap.add(filterBar, BorderLayout.NORTH);
        wrap.add(term, BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildPacketInspectorView() {
        IosCard tblCard = new IosCard(18);
        tblCard.setLayout(new BorderLayout(0, 8));
        tblCard.setInnerPadding(12, 16, 12, 16);

        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.setOpaque(false);
        txtPktSearch = makeIosField("Tìm lệnh, @user, IP...");
        txtPktSearch.setPreferredSize(new Dimension(210, 30));
        onTextChange(txtPktSearch, this::rebuildPacketTable);

        JPanel rBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rBtns.setOpaque(false);
        IosSegmented segSt = new IosSegmented(new String[]{"Tất cả", "OK", "Lỗi"}, idx -> {
            pktStatus = idx == 0 ? "ALL" : (idx == 1 ? "OK" : "FAIL");
            rebuildPacketTable();
        });
        segSt.setPreferredSize(new Dimension(180, 30));
        IosPillBtn bCsv = new IosPillBtn("Xuất XLSX", 9, IOS_BLUE_SOFT, IOS_BLUE, null);
        bCsv.setFont(F_CAP_BOLD); bCsv.setBorder(new EmptyBorder(6, 11, 6, 11));
        bCsv.addActionListener(e -> exportPacketsXlsx());
        IosPillBtn bClr = new IosPillBtn("Xóa", 9, FILL_SUBTLE, LABEL_2, null);
        bClr.setFont(F_CAP_BOLD); bClr.setBorder(new EmptyBorder(6, 10, 6, 10));
        bClr.addActionListener(e -> { allSessions.clear(); rebuildPacketTable(); txtReqJson.setText(""); txtResJson.setText(""); });
        rBtns.add(segSt); rBtns.add(bCsv); rBtns.add(bClr);
        bar.add(txtPktSearch, BorderLayout.WEST);
        bar.add(rBtns, BorderLayout.EAST);

        pktModel = new DefaultTableModel(
                new Object[]{"#", "Giờ", "Địa chỉ Client", "Tài khoản", "Luồng", "Loại gói", "Nhận / Gửi", "Kết quả", "Trễ"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        pktTable = new JTable(pktModel) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getRowCount() == 0) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setFont(F_SUB); g2.setColor(LABEL_3);
                    String m = "Chưa có gói tin TCP";
                    g2.drawString(m, (getWidth() - g2.getFontMetrics().stringWidth(m)) / 2, getHeight() / 2);
                    g2.dispose();
                }
            }
        };
        pktTable.setRowHeight(34);
        pktTable.setShowVerticalLines(false);
        pktTable.setShowHorizontalLines(true);
        pktTable.setGridColor(Color.decode("#F2F2F7"));
        pktTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        pktTable.setSelectionBackground(IOS_BLUE_SOFT);
        pktTable.setSelectionForeground(LABEL_1);
        pktTable.setBackground(CARD_BG);
        pktTable.setFillsViewportHeight(true);

        JTableHeader th = pktTable.getTableHeader();
        th.setReorderingAllowed(false);
        th.setPreferredSize(new Dimension(0, 30));
        th.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public java.awt.Component getTableCellRendererComponent(JTable tb, Object val, boolean s, boolean f, int r, int c) {
                JLabel l = new JLabel(val == null ? "" : val.toString());
                l.setOpaque(true); l.setBackground(CARD_BG); l.setForeground(LABEL_3);
                l.setFont(F_CAP_BOLD);
                l.setHorizontalAlignment((c == 6 || c == 8) ? SwingConstants.RIGHT : ((c == 4 || c == 5 || c == 7) ? SwingConstants.CENTER : SwingConstants.LEFT));
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, SEPARATOR),
                        new EmptyBorder(0, 8, 0, 8)));
                return l;
            }
        });

        TableColumnModel cm = pktTable.getColumnModel();
        cm.getColumn(0).setPreferredWidth(46);  cm.getColumn(0).setMaxWidth(60);
        cm.getColumn(1).setMinWidth(98);        cm.getColumn(1).setPreferredWidth(104); cm.getColumn(1).setMaxWidth(118);
        cm.getColumn(2).setPreferredWidth(155);
        cm.getColumn(3).setPreferredWidth(92);
        cm.getColumn(4).setPreferredWidth(84);  cm.getColumn(4).setMaxWidth(96);
        cm.getColumn(5).setPreferredWidth(106); cm.getColumn(5).setMaxWidth(122);
        cm.getColumn(6).setPreferredWidth(112); cm.getColumn(6).setMaxWidth(130);
        cm.getColumn(7).setPreferredWidth(96);  cm.getColumn(7).setMaxWidth(112);
        cm.getColumn(8).setPreferredWidth(62);  cm.getColumn(8).setMaxWidth(76);

        DefaultTableCellRenderer txtCell = new DefaultTableCellRenderer() {
            @Override public java.awt.Component getTableCellRendererComponent(JTable tb, Object val, boolean s, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(tb, val, s, f, r, c);
                l.setBackground(s ? new Color(232, 243, 255) : CARD_BG);
                l.setBorder(new EmptyBorder(0, 8, 0, 8));
                l.setFont((c == 0 || c == 1 || c == 2 || c == 6 || c == 8) ? F_MONO : (c == 3 ? F_SUB_BOLD : F_SUB));
                l.setForeground(c == 0 ? LABEL_3 : LABEL_1);
                l.setHorizontalAlignment((c == 6 || c == 8) ? SwingConstants.RIGHT : SwingConstants.LEFT);
                return l;
            }
        };
        for (int c : new int[]{0, 1, 2, 3, 6, 8}) cm.getColumn(c).setCellRenderer(txtCell);
        cm.getColumn(4).setCellRenderer(new SoftBadgeRenderer(SoftBadgeRenderer.Kind.LANE));
        cm.getColumn(5).setCellRenderer(new SoftBadgeRenderer(SoftBadgeRenderer.Kind.CAT));
        cm.getColumn(7).setCellRenderer(new SoftBadgeRenderer(SoftBadgeRenderer.Kind.STATUS));

        pktTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int row = pktTable.getSelectedRow();
            List<TcpWalletServer.TcpSessionRecord> list = filteredPackets();
            if (row >= 0 && row < list.size()) {
                TcpWalletServer.TcpSessionRecord rec = list.get(row);
                String laneVi = laneLabelVi(resolveRecordLane(rec));
                String thStr = (rec.threadName != null && !rec.threadName.isBlank()) ? " · " + rec.threadName : "";
                lblPktTrace.setText("#" + rec.seq + "  [" + laneVi + thStr + "]  " + packetTypeVi(rec) + "  ·  "
                        + rec.clientAddress + " → :" + tcpServer.getTcpPort() + "  ·  " + rec.bytesIn + "B → " + rec.bytesOut + "B  ·  " + rec.durationMs + "ms");
                txtReqJson.setText(prettyJson(rec.requestFull != null ? rec.requestFull : rec.requestPreview));
                txtResJson.setText(prettyJson(rec.responseFull != null ? rec.responseFull : rec.responsePreview));
                txtReqJson.setCaretPosition(0);
                txtResJson.setCaretPosition(0);
            }
        });

        JScrollPane psp = new JScrollPane(pktTable);
        psp.setBorder(null);
        psp.getViewport().setBackground(CARD_BG);
        styleScrollBar(psp.getVerticalScrollBar(), CARD_BG, FILL_TRACK);

        tblCard.add(bar, BorderLayout.NORTH);
        tblCard.add(psp, BorderLayout.CENTER);

        // macOS Dark JSON Inspector
        IosDarkCard insp = new IosDarkCard(18);
        insp.setLayout(new BorderLayout());
        JPanel iBar = macTitleBar();
        JPanel iLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        iLeft.setOpaque(false);
        iLeft.add(new TrafficDots());
        lblPktTrace = new JLabel("Chọn 1 dòng gói tin để xem nội dung chuỗi gửi / trả");
        lblPktTrace.setFont(F_MONO); lblPktTrace.setForeground(MAC_BLUE);
        iLeft.add(lblPktTrace);
        iBar.add(iLeft, BorderLayout.WEST);

        JPanel dual = new JPanel(new GridLayout(1, 2, 1, 0));
        dual.setBackground(MAC_TERM_LINE);
        txtReqJson = makeDarkArea();
        txtResJson = makeDarkArea();
        dual.add(wrapJson("GÓI NHẬN (CLIENT → SERVER)", MAC_BLUE, txtReqJson));
        dual.add(wrapJson("GÓI TRẢ (SERVER → CLIENT)", MAC_GREEN, txtResJson));
        dual.setBorder(new EmptyBorder(0, 2, 8, 2));
        insp.add(iBar, BorderLayout.NORTH);
        insp.add(dual, BorderLayout.CENTER);

        JSplitPane sp = makeSplit(tblCard, insp, 0.56);
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private JPanel wrapJson(String label, Color col, JTextArea a) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(MAC_TERM_BG);
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.BOLD, 10));
        l.setForeground(col);
        l.setBorder(new EmptyBorder(7, 14, 2, 10));
        JScrollPane sp = new JScrollPane(a);
        sp.setBorder(null); sp.getViewport().setBackground(MAC_TERM_BG);
        styleScrollBar(sp.getVerticalScrollBar(), MAC_TERM_BG, Color.decode("#48484A"));
        p.add(l, BorderLayout.NORTH); p.add(sp, BorderLayout.CENTER);
        return p;
    }

    // ==================== TAB 4: ADMIN & BENCHMARK ====================

    private JPanel buildAdminPage() {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0; gc.fill = GridBagConstraints.BOTH; gc.weighty = 1.0;

        // Cột trái (50%): Địa chỉ Socket phục vụ + Checklist tiêu chí đồ án
        JPanel leftCol = new JPanel();
        leftCol.setOpaque(false);
        leftCol.setLayout(new BoxLayout(leftCol, BoxLayout.Y_AXIS));
        leftCol.setPreferredSize(new Dimension(0, 0));

        IosCard infoCard = new IosCard(20);
        infoCard.setLayout(new BoxLayout(infoCard, BoxLayout.Y_AXIS));
        infoCard.setInnerPadding(18, 20, 16, 20);
        infoCard.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        JLabel it = new JLabel("Địa chỉ Socket phục vụ");
        it.setFont(F_CARD_TITLE); it.setForeground(LABEL_1);
        it.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        JLabel isub = new JLabel("Nhập địa chỉ này vào ứng dụng Client (cùng mạng LAN) để kết nối TCP");
        isub.setFont(F_CAP); isub.setForeground(LABEL_3);
        isub.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        // Hộp nổi hiển thị to rõ IP:Port
        JPanel epBox = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.decode("#EEF5FF"));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.setColor(Color.decode("#BFDBFE"));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.dispose();
            }
        };
        epBox.setOpaque(false);
        epBox.setBorder(new EmptyBorder(12, 16, 12, 14));
        epBox.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        epBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));

        JPanel epTxt = new JPanel();
        epTxt.setOpaque(false);
        epTxt.setLayout(new BoxLayout(epTxt, BoxLayout.Y_AXIS));
        JLabel epBig = new JLabel(serverLanIp + " : " + tcpServer.getTcpPort());
        epBig.setFont(new Font("Consolas", Font.BOLD, 19));
        epBig.setForeground(IOS_BLUE);
        JLabel epSmall = new JLabel("Bind 0.0.0.0:" + tcpServer.getTcpPort() + "  ·  Localhost 127.0.0.1:" + tcpServer.getTcpPort());
        epSmall.setFont(F_CAP); epSmall.setForeground(Color.decode("#334155"));
        epTxt.add(epBig); epTxt.add(epSmall);

        IosPillBtn bCopyEp = new IosPillBtn("Copy IP:Port", 10, IOS_BLUE, Color.WHITE, null);
        bCopyEp.setFont(F_CAP_BOLD); bCopyEp.setBorder(new EmptyBorder(7, 13, 7, 13));
        bCopyEp.addActionListener(e -> {
            copyText(serverLanIp + ":" + tcpServer.getTcpPort());
            flashBtn(bCopyEp, "✓ Đã copy", IOS_GREEN, Color.WHITE, "Copy IP:Port", IOS_BLUE, Color.WHITE);
        });
        epBox.add(epTxt, BorderLayout.CENTER);
        epBox.add(bCopyEp, BorderLayout.EAST);

        infoCard.add(it);
        infoCard.add(Box.createVerticalStrut(3));
        infoCard.add(isub);
        infoCard.add(Box.createVerticalStrut(12));
        infoCard.add(epBox);
        infoCard.add(Box.createVerticalStrut(10));

        lblToolState = new JLabel(tcpServer.isListening() ? "● Đang lắng nghe :" + tcpServer.getTcpPort() : "● Đã đóng cổng");
        lblToolState.setFont(F_SUB_BOLD);
        lblToolState.setForeground(tcpServer.isListening() ? IOS_GREEN_TXT : IOS_RED_TXT);
        infoCard.add(makeSettingRowComp("Trạng thái ServerSocket", lblToolState));
        infoCard.add(hairlineSep());
        infoCard.add(makeIosSettingRow("Giao thức mạng", "TCP Socket thuần (java.net)", IOS_GREEN_TXT));
        infoCard.add(hairlineSep());
        infoCard.add(makeIosSettingRow("Loại dữ liệu truyền", "Chuỗi UTF-8 & File ảnh Base64", LABEL_2));
        infoCard.add(hairlineSep());
        infoCard.add(makeIosSettingRow("Hàng đợi accept()", "50 kết nối đồng thời", LABEL_2));
        infoCard.add(hairlineSep());
        lblToolPoolSplit = new JLabel("Admin " + tcpServer.getAdminRequestCount() + " · User " + tcpServer.getUserRequestCount() + " gói");
        lblToolPoolSplit.setFont(F_SUB_BOLD); lblToolPoolSplit.setForeground(IOS_INDIGO);
        infoCard.add(makeSettingRowComp("Worker Pool riêng biệt", lblToolPoolSplit));
        infoCard.add(hairlineSep());
        infoCard.add(makeIosSettingRow("Cơ sở dữ liệu lưu trữ", "MySQL 127.0.0.1:3307", IOS_INDIGO));

        // Card 2: Checklist 4 tiêu chí sống của thầy
        IosCard chkCard = new IosCard(20);
        chkCard.setLayout(new BoxLayout(chkCard, BoxLayout.Y_AXIS));
        chkCard.setInnerPadding(16, 20, 14, 20);
        chkCard.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        JLabel ct = new JLabel("Tiêu chí mô hình Client – Server");
        ct.setFont(F_CARD_TITLE); ct.setForeground(LABEL_1);
        ct.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        JLabel csub = new JLabel("Tự đối chiếu trạng thái thực tế của máy chủ Standalone");
        csub.setFont(F_CAP); csub.setForeground(LABEL_3);
        csub.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        chkCard.add(ct);
        chkCard.add(Box.createVerticalStrut(3));
        chkCard.add(csub);
        chkCard.add(Box.createVerticalStrut(10));

        chkCard.add(makeIosSettingRow("1. Không dùng HTTP / Web / API", "● Đạt · :8888 tắt", IOS_GREEN_TXT));
        chkCard.add(hairlineSep());
        lblChkSocket = new JLabel(tcpServer.isListening() ? "● " + serverLanIp + ":" + tcpServer.getTcpPort() : "● Đã dừng");
        lblChkSocket.setFont(F_SUB_BOLD);
        lblChkSocket.setForeground(tcpServer.isListening() ? IOS_GREEN_TXT : IOS_RED_TXT);
        chkCard.add(makeSettingRowComp("2. IP & ServerSocket phục vụ", lblChkSocket));
        chkCard.add(hairlineSep());
        lblChkPackets = new JLabel("● " + stringPacketCount + " chuỗi · " + filePacketCount + " file");
        lblChkPackets.setFont(F_SUB_BOLD); lblChkPackets.setForeground(IOS_BLUE);
        chkCard.add(makeSettingRowComp("3. Nhận gói tin & trả kết quả", lblChkPackets));
        chkCard.add(hairlineSep());
        lblChkPools = new JLabel("● Admin " + tcpServer.getAdminRequestCount() + " · User " + tcpServer.getUserRequestCount());
        lblChkPools.setFont(F_SUB_BOLD); lblChkPools.setForeground(IOS_INDIGO);
        chkCard.add(makeSettingRowComp("4. Xử lý đa luồng Client", lblChkPools));

        leftCol.add(infoCard);
        leftCol.add(Box.createVerticalStrut(12));
        leftCol.add(chkCard);
        leftCol.add(Box.createVerticalGlue());

        gc.gridx = 0; gc.weightx = 0.50; gc.insets = new Insets(0, 0, 0, 14);
        grid.add(leftCol, gc);

        // Cột phải (50%): Kiểm tra đa luồng + Giả lập Client gửi chuỗi TCP
        JPanel rightCol = new JPanel();
        rightCol.setOpaque(false);
        rightCol.setLayout(new BoxLayout(rightCol, BoxLayout.Y_AXIS));
        rightCol.setPreferredSize(new Dimension(0, 0));

        IosCard benchCard = new IosCard(20);
        benchCard.setLayout(new BoxLayout(benchCard, BoxLayout.Y_AXIS));
        benchCard.setInnerPadding(18, 20, 16, 20);
        benchCard.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        JPanel bh = new JPanel(new BorderLayout(8, 0));
        bh.setOpaque(false);
        bh.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        bh.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        JPanel bhTxt = new JPanel();
        bhTxt.setOpaque(false);
        bhTxt.setLayout(new BoxLayout(bhTxt, BoxLayout.Y_AXIS));
        JLabel bt = new JLabel("Kiểm tra chịu tải đa luồng");
        bt.setFont(F_CARD_TITLE); bt.setForeground(LABEL_1);
        JLabel bsub = new JLabel("Mở nhiều Socket song song kiểm chứng không nghẽn");
        bsub.setFont(F_CAP); bsub.setForeground(LABEL_3);
        bhTxt.add(bt); bhTxt.add(Box.createVerticalStrut(2)); bhTxt.add(bsub);

        IosPillBtn btnRunBench = new IosPillBtn("Chạy thử", 10, IOS_INDIGO, Color.WHITE, null);
        btnRunBench.setFont(F_CAP_BOLD);
        btnRunBench.setBorder(new EmptyBorder(6, 15, 6, 15));
        btnRunBench.addActionListener(e -> runBenchmark(btnRunBench));
        bh.add(bhTxt, BorderLayout.CENTER);
        bh.add(btnRunBench, BorderLayout.EAST);

        int[] threadOpts = {10, 20, 50, 80};
        JLabel lbOpt = new JLabel("Chọn số kết nối Socket gửi song song:");
        lbOpt.setFont(F_CAP_BOLD); lbOpt.setForeground(LABEL_2);
        lbOpt.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        IosSegmented segT = new IosSegmented(new String[]{"10", "20", "50", "80 luồng"}, idx -> benchCount = threadOpts[idx]);
        segT.setSelectedIndex(1);
        segT.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        segT.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        benchBar = new JProgressBar(0, 100);
        benchBar.setBorderPainted(false);
        benchBar.setForeground(IOS_INDIGO);
        benchBar.setBackground(FILL_TRACK);
        benchBar.setPreferredSize(new Dimension(0, 7));
        benchBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 7));
        benchBar.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        lblBenchVal = new JLabel("— gói/giây");
        lblBenchVal.setFont(new Font("Segoe UI", Font.BOLD, 22));
        lblBenchVal.setForeground(LABEL_1);
        lblBenchVal.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        lblBenchSub = new JLabel("Bấm \"Chạy thử\" để đo tốc độ phản hồi của Server :" + tcpServer.getTcpPort());
        lblBenchSub.setFont(F_CAP);
        lblBenchSub.setForeground(LABEL_3);
        lblBenchSub.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        benchCard.add(bh);
        benchCard.add(Box.createVerticalStrut(12));
        benchCard.add(lbOpt);
        benchCard.add(Box.createVerticalStrut(6));
        benchCard.add(segT);
        benchCard.add(Box.createVerticalStrut(10));
        benchCard.add(benchBar);
        benchCard.add(Box.createVerticalStrut(10));
        benchCard.add(lblBenchVal);
        benchCard.add(Box.createVerticalStrut(2));
        benchCard.add(lblBenchSub);

        // Card 2: Giả lập Client gửi chuỗi TCP thô (Bước 1 -> Bước 2 rõ ràng)
        IosCard rawCard = new IosCard(20);
        rawCard.setLayout(new BorderLayout(0, 8));
        rawCard.setInnerPadding(16, 20, 16, 20);
        rawCard.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        JLabel rt = new JLabel("Giả lập Client gửi chuỗi TCP");
        rt.setFont(F_CARD_TITLE); rt.setForeground(LABEL_1);
        rt.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        JLabel rsub = new JLabel("Chứng minh truyền chuỗi trực tiếp qua Socket (không có header HTTP)");
        rsub.setFont(F_CAP); rsub.setForeground(LABEL_3);
        rsub.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        JPanel s1Head = new JPanel(new BorderLayout(6, 0));
        s1Head.setOpaque(false);
        s1Head.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        JLabel s1Lbl = new JLabel("BƯỚC 1 · Chuỗi gửi lên Server :" + tcpServer.getTcpPort());
        s1Lbl.setFont(new Font("Segoe UI", Font.BOLD, 10)); s1Lbl.setForeground(IOS_BLUE);
        JPanel presets = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        presets.setOpaque(false);
        IosPillBtn pPing = new IosPillBtn("Mẫu PING", 8, IOS_BLUE_SOFT, IOS_BLUE, null);
        pPing.setFont(F_CAP_BOLD); pPing.setBorder(new EmptyBorder(3, 8, 3, 8));
        pPing.addActionListener(e -> txtRawJson.setText("{\"cmd\":\"PING\"}"));
        IosPillBtn pOv = new IosPillBtn("Mẫu Trạng thái", 8, FILL_SUBTLE, LABEL_2, null);
        pOv.setFont(F_CAP_BOLD); pOv.setBorder(new EmptyBorder(3, 8, 3, 8));
        pOv.addActionListener(e -> txtRawJson.setText("{\"cmd\":\"GET_OVERVIEW\"}"));
        presets.add(pPing); presets.add(pOv);
        s1Head.add(s1Lbl, BorderLayout.WEST); s1Head.add(presets, BorderLayout.EAST);

        JPanel rIn = new JPanel(new BorderLayout(6, 0));
        rIn.setOpaque(false);
        rIn.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        txtRawJson = makeIosField("{\"cmd\":\"PING\"}");
        txtRawJson.setText("{\"cmd\":\"PING\"}");
        txtRawJson.setFont(F_MONO);
        IosPillBtn bSendRaw = new IosPillBtn("Gửi ngay", 10, IOS_BLUE, Color.WHITE, null);
        bSendRaw.setFont(F_SUB_BOLD); bSendRaw.setBorder(new EmptyBorder(6, 14, 6, 14));
        bSendRaw.addActionListener(e -> sendRawJson());
        rIn.add(txtRawJson, BorderLayout.CENTER);
        rIn.add(bSendRaw, BorderLayout.EAST);

        JLabel s2Lbl = new JLabel("BƯỚC 2 · Kết quả Server trả về qua TCP OutputStream");
        s2Lbl.setFont(new Font("Segoe UI", Font.BOLD, 10)); s2Lbl.setForeground(IOS_GREEN_TXT);
        s2Lbl.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);

        txtRawOut = makeDarkArea();
        txtRawOut.setRows(8);
        txtRawOut.setText("// Bấm \"Gửi ngay\" để xem chuỗi phản hồi trực tiếp từ :" + tcpServer.getTcpPort());
        JScrollPane rsp = new JScrollPane(txtRawOut);
        rsp.setBorder(BorderFactory.createLineBorder(MAC_TERM_LINE, 1, true));

        JPanel rTop = new JPanel();
        rTop.setOpaque(false);
        rTop.setLayout(new BoxLayout(rTop, BoxLayout.Y_AXIS));
        rTop.add(rt);
        rTop.add(Box.createVerticalStrut(2));
        rTop.add(rsub);
        rTop.add(Box.createVerticalStrut(10));
        rTop.add(s1Head);
        rTop.add(Box.createVerticalStrut(5));
        rTop.add(rIn);
        rTop.add(Box.createVerticalStrut(10));
        rTop.add(s2Lbl);

        rawCard.add(rTop, BorderLayout.NORTH);
        rawCard.add(rsp, BorderLayout.CENTER);

        rightCol.add(benchCard);
        rightCol.add(Box.createVerticalStrut(12));
        rightCol.add(rawCard);

        gc.gridx = 1; gc.weightx = 0.50; gc.insets = new Insets(0, 0, 0, 0);
        grid.add(rightCol, gc);
        return grid;
    }

    private JPanel makeSettingRowComp(String k, JLabel valLbl) {
        JPanel r = new JPanel(new BorderLayout());
        r.setOpaque(false);
        r.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        r.setBorder(new EmptyBorder(6, 0, 6, 0));
        JLabel lk = new JLabel(k); lk.setFont(F_SUB); lk.setForeground(LABEL_1);
        r.add(lk, BorderLayout.WEST);
        r.add(valLbl, BorderLayout.EAST);
        return r;
    }

    // ==================== DYNAMIC LIST RENDERERS (IOS CARDS) ====================

    private JPanel makeLaneSectionHeader(String title, Color accent, Color bg, String countText) {
        JPanel h = new JPanel(new BorderLayout(8, 0));
        h.setOpaque(false);
        h.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        h.setBorder(new EmptyBorder(8, 0, 4, 2));
        h.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        left.setOpaque(false);
        left.setBorder(new EmptyBorder(0, -6, 0, 0));
        JLabel dot = new JLabel("●");
        dot.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        dot.setForeground(accent);
        JLabel lbl = new JLabel(title.toUpperCase(Locale.ROOT));
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(accent);
        left.add(dot); left.add(lbl);

        JLabel pill = makePillTag(countText, bg, accent);
        pill.setFont(new Font("Segoe UI", Font.BOLD, 10));
        h.add(left, BorderLayout.WEST);
        h.add(pill, BorderLayout.EAST);
        return h;
    }

    private void refreshClientCards() {
        if (clientCardsHost == null) return;
        List<Map<String, Object>> sessions = tcpServer.getActiveSessions();
        clientCardsHost.removeAll();
        int online = 0;
        List<Map<String, Object>> adminSess = new ArrayList<>();
        List<Map<String, Object>> userSess = new ArrayList<>();
        for (Map<String, Object> s : sessions) {
            if (Boolean.TRUE.equals(s.get("online"))) online++;
            if ("ADMIN".equalsIgnoreCase(String.valueOf(s.get("role")))) adminSess.add(s);
            else userSess.add(s);
        }

        boolean showAdmin = "ALL".equals(clientLaneFilter) || "ADMIN".equals(clientLaneFilter);
        boolean showUser = "ALL".equals(clientLaneFilter) || "USER".equals(clientLaneFilter);
        int visible = (showAdmin ? adminSess.size() : 0) + (showUser ? userSess.size() : 0);

        if (visible == 0) {
            JPanel empty = new JPanel(new GridBagLayout());
            empty.setOpaque(false);
            empty.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
            empty.setPreferredSize(new Dimension(0, 140));
            String msg = switch (clientLaneFilter) {
                case "ADMIN" -> "Chưa có phiên Admin nào đang kết nối";
                case "USER" -> "Chưa có phiên User nào đang kết nối";
                default -> "Chưa có Client đăng nhập";
            };
            JLabel l = new JLabel(msg);
            l.setFont(F_BODY); l.setForeground(LABEL_3);
            empty.add(l);
            clientCardsHost.add(empty);
        } else {
            if (showAdmin && !adminSess.isEmpty()) {
                clientCardsHost.add(makeLaneSectionHeader("Luồng Admin", IOS_INDIGO, IOS_INDIGO_SOFT, adminSess.size() + " phiên"));
                for (int i = 0; i < adminSess.size(); i++) {
                    clientCardsHost.add(buildClientSessionRow(adminSess.get(i)));
                    if (i < adminSess.size() - 1) clientCardsHost.add(hairlineSep());
                }
            }
            if (showAdmin && !adminSess.isEmpty() && showUser && !userSess.isEmpty()) {
                clientCardsHost.add(Box.createVerticalStrut(6));
            }
            if (showUser && !userSess.isEmpty()) {
                clientCardsHost.add(makeLaneSectionHeader("Luồng User", IOS_BLUE, IOS_BLUE_SOFT, userSess.size() + " phiên"));
                for (int i = 0; i < userSess.size(); i++) {
                    clientCardsHost.add(buildClientSessionRow(userSess.get(i)));
                    if (i < userSess.size() - 1) clientCardsHost.add(hairlineSep());
                }
            }
        }
        lblClientsBadge.setText(String.valueOf(online));
        clientCardsHost.revalidate();
        clientCardsHost.repaint();
    }

    private JPanel buildClientSessionRow(Map<String, Object> s) {
        boolean isOn = Boolean.TRUE.equals(s.get("online"));
        String uname = String.valueOf(s.get("username"));
        String role = String.valueOf(s.get("role"));
        boolean isAdm = "ADMIN".equalsIgnoreCase(role);
        String addr = String.valueOf(s.get("clientAddr"));
        String cid = s.get("clientId") != null ? String.valueOf(s.get("clientId")).trim() : "";
        String at = String.valueOf(s.get("loggedInAt"));
        Object idle = s.get("idleSec");
        Long uid = ((Number) s.get("userId")).longValue();

        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        row.setBorder(new EmptyBorder(9, 4, 9, 4));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);
        left.add(new JLabel(createAvatar(uname, isAdm ? IOS_INDIGO : IOS_BLUE, 38)));
        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel nm = new JLabel("@" + uname + "  ·  " + (isAdm ? "ADMIN · tcp-admin" : "USER · tcp-user"));
        nm.setFont(F_BODY_BOLD); nm.setForeground(LABEL_1);
        nm.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        String cidPrefix = cid.isEmpty() ? "" : (cid + " · ");
        JLabel meta = new JLabel(cidPrefix + addr + " → :" + tcpServer.getTcpPort() + " · vào lúc " + at + " · " + idle + "s");
        meta.setFont(F_MONO); meta.setForeground(LABEL_3);
        meta.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        info.add(nm); info.add(Box.createVerticalStrut(2)); info.add(meta);
        left.add(info);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
        right.setOpaque(false);
        String ipOnly = TcpWalletServer.normalizeIp(addr);
        boolean ipBlocked = tcpServer.isIpBlocked(ipOnly);
        boolean clientBlocked = !cid.isEmpty() && tcpServer.isClientBlocked(cid);
        boolean isBlocked = clientBlocked || ipBlocked;
        right.add(makePillTag(
                isBlocked ? "● Bị chặn" : (isOn ? "● Online" : "Chờ"),
                isBlocked ? IOS_RED_SOFT : (isOn ? IOS_GREEN_SOFT : IOS_ORANGE_SOFT),
                isBlocked ? IOS_RED_TXT : (isOn ? IOS_GREEN_TXT : IOS_ORANGE_TXT)));

        // Chặn riêng từng cửa sổ Client (không ảnh hưởng các Client khác cùng IP 127.0.0.1)
        if (!cid.isEmpty()) {
            IosPillBtn bBlkCid = new IosPillBtn(
                    clientBlocked ? "Gỡ chặn" : "Chặn Client",
                    9,
                    clientBlocked ? IOS_GREEN_SOFT : IOS_ORANGE_SOFT,
                    clientBlocked ? IOS_GREEN_TXT : IOS_ORANGE_TXT,
                    null);
            bBlkCid.setFont(F_CAP_BOLD); bBlkCid.setBorder(new EmptyBorder(5, 10, 5, 10));
            bBlkCid.setToolTipText("Chặn riêng cửa sổ " + cid + " (không ảnh hưởng các Client khác cùng IP). Gỡ lại ở khung Firewall bên dưới.");
            bBlkCid.addActionListener(e -> {
                if (tcpServer.isClientBlocked(cid)) {
                    tcpServer.unblockClient(cid);
                } else {
                    tcpServer.blockClient(cid, "@" + uname);
                }
                refreshBlockedList();
                refreshClientCards();
                refreshMetrics(false);
            });
            right.add(bBlkCid);
        }

        // Nếu là máy LAN khác (không phải 127.0.0.1) hoặc client cũ không có clientId -> cho thêm nút Chặn IP
        if (!"127.0.0.1".equals(ipOnly) || cid.isEmpty()) {
            IosPillBtn bBlkIp = new IosPillBtn(
                    ipBlocked ? "Gỡ IP" : "Chặn IP",
                    9,
                    ipBlocked ? IOS_GREEN_SOFT : FILL_SUBTLE,
                    ipBlocked ? IOS_GREEN_TXT : LABEL_2,
                    null);
            bBlkIp.setFont(F_CAP_BOLD); bBlkIp.setBorder(new EmptyBorder(5, 9, 5, 9));
            bBlkIp.addActionListener(e -> {
                if (tcpServer.isIpBlocked(ipOnly)) {
                    tcpServer.unblockIp(ipOnly);
                } else {
                    if ("127.0.0.1".equals(ipOnly)
                            && JOptionPane.showConfirmDialog(frame, "Client cũ chưa có ID riêng. Chặn 127.0.0.1 sẽ ngắt toàn bộ Client trên máy này. Tiếp tục?", "Firewall", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                        return;
                    }
                    tcpServer.blockIp(ipOnly);
                }
                refreshBlockedList();
                refreshClientCards();
                refreshMetrics(false);
            });
            right.add(bBlkIp);
        }

        IosPillBtn bKick = new IosPillBtn("Ngắt", 9, IOS_RED_SOFT, IOS_RED_TXT, null);
        bKick.setFont(F_CAP_BOLD); bKick.setBorder(new EmptyBorder(5, 11, 5, 11));
        bKick.setToolTipText("Ngắt phiên kết nối socket hiện tại của Client (không khóa tài khoản — muốn khóa TK hãy dùng tài khoản @admin trên Client).");
        bKick.addActionListener(e -> {
            bKick.setEnabled(false);
            bKick.setText("Đã ngắt");
            tcpServer.kickUserSession(uid);
            refreshClientCards();
            refreshMetrics(false);
        });

        right.add(bKick);
        row.add(left, BorderLayout.WEST);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    private void refreshBlockedList() {
        if (blockedIpModel == null) return;
        blockedIpModel.clear();
        for (var e : tcpServer.getBlockedClients().entrySet()) {
            String note = (e.getValue() != null && !e.getValue().isBlank()) ? " · " + e.getValue() : "";
            blockedIpModel.addElement("[CLIENT] " + e.getKey() + note);
        }
        for (String ip : tcpServer.getBlockedIps()) {
            blockedIpModel.addElement("[IP] " + ip);
        }
    }

    // ==================== TCP CALLBACKS ====================

    private static String extractStageLane(String summary, String fallback) {
        if (summary != null) {
            if (summary.startsWith("[ADMIN] ")) return "ADMIN";
            if (summary.startsWith("[USER] ")) return "USER";
            if (summary.startsWith("[SYSTEM] ") || summary.startsWith("[SYS] ")) return "SYSTEM";
        }
        return fallback;
    }

    private static String stripLanePrefix(String summary) {
        if (summary == null) return "";
        if (summary.startsWith("[ADMIN] ")) return summary.substring(8);
        if (summary.startsWith("[USER] ")) return summary.substring(7);
        if (summary.startsWith("[SYSTEM] ")) return summary.substring(9);
        if (summary.startsWith("[SYS] ")) return summary.substring(6);
        return summary;
    }

    private static String resolveRecordLane(TcpWalletServer.TcpSessionRecord r) {
        if (r == null) return "SYSTEM";
        if (r.lane != null && !r.lane.isBlank()) return r.lane;
        return TcpWalletServer.classifyLane(r.command, r.role);
    }

    private static String laneLabelVi(String lane) {
        if ("ADMIN".equals(lane)) return "Admin";
        if ("USER".equals(lane)) return "User";
        return "Hệ thống";
    }

    private static String packetTypeVi(TcpWalletServer.TcpSessionRecord r) {
        String pt = (r.packetType != null && !r.packetType.isBlank())
                ? r.packetType
                : TcpWalletServer.detectPacketType(r.command, r.requestFull);
        return switch (pt) {
            case "FILE" -> "File ảnh";
            case "SESSION" -> "Xác thực";
            case "SYSTEM" -> "Kiểm tra";
            default -> "Chuỗi";
        };
    }

    @Override
    public void onTcpStage(String stage, String clientAddr, String summary) {
        SwingUtilities.invokeLater(() -> {
            if (frame == null) return;
            String lane = extractStageLane(summary, "SYSTEM");
            String clean = stripLanePrefix(summary);
            switch (stage) {
                case "BIND_LISTEN" -> {
                    lastStage = "BIND_LISTEN";
                    updateServerToggleUI(true);
                    recordLog("SYSTEM", "SYSTEM", "OPEN", clean);
                }
                case "SERVER_STOP" -> {
                    lastStage = "STOP";
                    updateServerToggleUI(false);
                    recordLog("SYSTEM", "SYSTEM", "STOP", clean);
                }
                case "ACCEPT" -> {
                    lastStage = "ACCEPT";
                    if (topologyCanvas != null) topologyCanvas.spawnPulse(0, clientAddr, "ADMIN".equals(lane) ? IOS_INDIGO : IOS_BLUE);
                    recordLog(lane, "SOCKET", "ACCEPT", clean);
                }
                case "READ" -> {
                    lastStage = "READ";
                    if (topologyCanvas != null) topologyCanvas.spawnPulse(0, clientAddr, IOS_TEAL);
                    recordLog(lane, "SOCKET", "READ", clean);
                }
                case "WRITE" -> {
                    lastStage = "WRITE";
                    if (topologyCanvas != null) {
                        topologyCanvas.spawnPulse(1, clientAddr, IOS_INDIGO);
                        topologyCanvas.spawnPulse(2, clientAddr, IOS_GREEN);
                    }
                    recordLog(lane, "SOCKET", "WRITE", clean);
                }
                case "CLOSE" -> {
                    lastStage = "CLOSE";
                    recordLog(lane, "SOCKET", "CLOSE", clean);
                }
                case "SECURITY" -> recordLog("ADMIN", "ERROR", "SEC", clean);
                case "BROADCAST" -> recordLog("ADMIN", "SYSTEM", "NOTIFY", clean);
                case "ERR" -> recordLog(extractStageLane(summary, "USER"), "ERROR", "ERR", clean);
                default -> recordLog(lane, "SYSTEM", "TCP", clean);
            }
            if (topologyCanvas != null) topologyCanvas.setState(tcpServer.isListening(), lastStage, tcpServer.getActiveSessions(), dbMiniText);
        });
    }

    @Override
    public void onTcpSessionCompleted(TcpWalletServer.TcpSessionRecord r) {
        SwingUtilities.invokeLater(() -> {
            if (frame == null) return;
            allSessions.add(0, r);
            if (allSessions.size() > 250) allSessions.remove(allSessions.size() - 1);
            reqThisSecond++;
            if (!chartsPaused) {
                System.arraycopy(latencySeries, 1, latencySeries, 0, latencySeries.length - 1);
                latencySeries[latencySeries.length - 1] = (int) Math.min(9999, r.durationMs);
                chartLatency.setValues(latencySeries, r.durationMs + " ms");
            }

            String recLane = resolveRecordLane(r);
            String user = (r.username == null || "guest".equals(r.username)) ? "Khách" : "@" + r.username;
            String cat = !r.success ? "ERROR"
                    : ("AUTH".equals(r.logCategory) ? "AUTH"
                    : ("SYSTEM".equals(r.logCategory) ? "SYSTEM" : "DATA"));
            String pt = (r.packetType != null && !r.packetType.isBlank())
                    ? r.packetType
                    : TcpWalletServer.detectPacketType(r.command, r.requestFull);
            if ("FILE".equals(pt)) filePacketCount++;
            else stringPacketCount++;
            String actionVi = switch (pt) {
                case "FILE" -> "Gói file ảnh";
                case "SESSION" -> "LOGOUT".equals(r.command) ? "Đóng phiên kết nối" : "Mở phiên kết nối";
                case "SYSTEM" -> "Kiểm tra kết nối";
                default -> "Gói chuỗi dữ liệu";
            };
            String errReason = (!r.success && r.message != null && !r.message.isBlank()) ? " — " + r.message : "";
            String line = String.format("#%-3d %-18s · %s → :%d · %-8s · nhận %s → trả %s (%d ms)%s",
                    r.seq, actionVi, r.clientAddress, tcpServer.getTcpPort(), user,
                    fmtBytes(r.bytesIn), fmtBytes(r.bytesOut), r.durationMs, errReason);
            recordLog(recLane, cat, r.success ? "OK" : "FAIL", line);

            rebuildPacketTable();
            refreshMetrics(false);
        });
    }

    private void onSecondTick() {
        Duration d = Duration.between(startedAt, Instant.now());
        if (lblSideUptime != null) {
            lblSideUptime.setText(String.format("%02d:%02d:%02d", d.toHours(), d.toMinutesPart(), d.toSecondsPart()));
        }
        spawnedClients.removeIf(p -> !p.isAlive());
        int alive = spawnedClients.size();
        if (btnSideAddClient != null) btnSideAddClient.setText(alive > 0 ? "+ Mở Client (" + alive + ")" : "+ Mở Client");
        if (lblSpawnCount != null) lblSpawnCount.setText(alive + " cửa sổ");

        boolean up = tcpServer.isListening();
        updateServerToggleUI(up);

        if (!chartsPaused) {
            System.arraycopy(reqPerSecSeries, 1, reqPerSecSeries, 0, reqPerSecSeries.length - 1);
            reqPerSecSeries[reqPerSecSeries.length - 1] = reqThisSecond;
            chartTraffic.setValues(reqPerSecSeries, reqThisSecond + " gói/s");
        }
        reqThisSecond = 0;

        List<Map<String, Object>> active = tcpServer.getActiveSessions();
        if (topologyCanvas != null) topologyCanvas.setState(up, lastStage, active, dbMiniText);
        if ("CLIENTS".equals(currentTab)) refreshClientCards();

        int onCnt = 0, onAdm = 0, onUsr = 0;
        for (Map<String, Object> s : active) {
            if (Boolean.TRUE.equals(s.get("online"))) {
                onCnt++;
                if ("ADMIN".equalsIgnoreCase(String.valueOf(s.get("role")))) onAdm++;
                else onUsr++;
            }
        }
        if (lblKpiOnline != null) lblKpiOnline.setText(String.valueOf(onCnt));
        if (lblKpiOnlineSub != null) lblKpiOnlineSub.setText(onAdm + " Admin · " + onUsr + " User");
        String splitTxt = tcpServer.getPoolCapacitySummary() + " (" + tcpServer.getAdminRequestCount() + "/" + tcpServer.getUserRequestCount() + ")";
        if (lblPoolSplit != null) lblPoolSplit.setText(splitTxt);
        if (lblToolPoolSplit != null) lblToolPoolSplit.setText(splitTxt);
        if (lblLoginLocks != null) {
            int locks = tcpServer.getBlockedLoginCount();
            lblLoginLocks.setText(locks > 0 ? locks + " khóa tạm 60s" : "An toàn (0 khóa)");
            lblLoginLocks.setForeground(locks > 0 ? IOS_RED_TXT : IOS_GREEN_TXT);
        }
        if (lblChkPackets != null) lblChkPackets.setText("● " + stringPacketCount + " chuỗi · " + filePacketCount + " file");
        if (lblChkPools != null) lblChkPools.setText("● Admin " + tcpServer.getAdminRequestCount() + " · User " + tcpServer.getUserRequestCount());
        IosNavRow cn = navRows.get("CLIENTS");
        if (cn != null) cn.setBadge(onCnt > 0 ? String.valueOf(onCnt) : null, IOS_GREEN_SOFT, IOS_GREEN_TXT);
    }

    private void updateServerToggleUI(boolean up) {
        if (lblSideState == null) return;
        lblSideState.setText(up ? "● Đang chạy" : "● Đã dừng");
        lblSideState.setForeground(up ? IOS_GREEN_TXT : IOS_RED_TXT);
        swServer.setOnSilent(up);
        if (lblBannerStatus != null) {
            lblBannerStatus.setText(up ? "● Đang lắng nghe" : "● Đã dừng");
            lblBannerStatus.setBackground(up ? IOS_GREEN_SOFT : IOS_RED_SOFT);
            lblBannerStatus.setForeground(up ? IOS_GREEN_TXT : IOS_RED_TXT);
        }
        if (lblToolState != null) {
            lblToolState.setText(up ? "● Đang lắng nghe :" + tcpServer.getTcpPort() : "● Đã đóng cổng");
            lblToolState.setForeground(up ? IOS_GREEN_TXT : IOS_RED_TXT);
        }
        if (lblChkSocket != null) {
            lblChkSocket.setText(up ? "● " + serverLanIp + ":" + tcpServer.getTcpPort() : "● Đã dừng");
            lblChkSocket.setForeground(up ? IOS_GREEN_TXT : IOS_RED_TXT);
        }
    }

    private void refreshMetrics(boolean withDb) {
        if (lblKpiConn == null) return;
        lblKpiConn.setText(String.valueOf(tcpServer.getTotalTcpConnections()));
        lblKpiConnSub.setText("Admin " + tcpServer.getAdminRequestCount() + " · User " + tcpServer.getUserRequestCount() + " gói");

        List<Map<String, Object>> activeSnap = tcpServer.getActiveSessions();
        int on = 0, onAdm = 0, onUsr = 0;
        for (Map<String, Object> s : activeSnap) {
            if (Boolean.TRUE.equals(s.get("online"))) {
                on++;
                if ("ADMIN".equalsIgnoreCase(String.valueOf(s.get("role")))) onAdm++;
                else onUsr++;
            }
        }
        lblKpiOnline.setText(String.valueOf(on));
        if (lblKpiOnlineSub != null) lblKpiOnlineSub.setText(onAdm + " Admin · " + onUsr + " User");
        String splitTxt = tcpServer.getPoolCapacitySummary() + " (" + tcpServer.getAdminRequestCount() + "/" + tcpServer.getUserRequestCount() + ")";
        if (lblPoolSplit != null) lblPoolSplit.setText(splitTxt);
        if (lblToolPoolSplit != null) lblToolPoolSplit.setText(splitTxt);
        if (lblLoginLocks != null) {
            int locks = tcpServer.getBlockedLoginCount();
            lblLoginLocks.setText(locks > 0 ? locks + " khóa tạm 60s" : "An toàn (0 khóa)");
            lblLoginLocks.setForeground(locks > 0 ? IOS_RED_TXT : IOS_GREEN_TXT);
        }

        long bi = tcpServer.getTotalBytesIn(), bo = tcpServer.getTotalBytesOut();
        lblKpiData.setText(fmtBytes(bi + bo));
        lblKpiDataSub.setText(fmtBytes(bi) + " ↓ · " + fmtBytes(bo) + " ↑");

        long ok = tcpServer.getSuccessCount(), fail = tcpServer.getFailCount(), tot = ok + fail;
        int pct = tot == 0 ? 100 : (int) Math.round(ok * 100.0 / tot);
        lblKpiLat.setText(tcpServer.getAvgLatencyMs() + " ms");
        lblKpiLatSub.setText(pct + "% thành công");
        if (lblChkPackets != null) lblChkPackets.setText("● " + stringPacketCount + " chuỗi · " + filePacketCount + " file");
        if (lblChkPools != null) lblChkPools.setText("● Admin " + tcpServer.getAdminRequestCount() + " · User " + tcpServer.getUserRequestCount());

        if (topologyCanvas != null) {
            topologyCanvas.setState(tcpServer.isListening(), lastStage, tcpServer.getActiveSessions(), dbMiniText);
        }

        if (withDb) {
            new Thread(() -> {
                try {
                    Map<String, Object> db = tcpServer.getDbSummary();
                    if (db != null && !db.isEmpty()) {
                        String s = db.getOrDefault("users", 0) + " user · " + db.getOrDefault("wallets", 0) + " ví · " + db.getOrDefault("transactions", 0) + " GD";
                        SwingUtilities.invokeLater(() -> {
                            dbMiniText = s;
                            if (topologyCanvas != null) topologyCanvas.setState(tcpServer.isListening(), lastStage, tcpServer.getActiveSessions(), dbMiniText);
                        });
                    }
                } catch (Exception ignored) {}
            }, "ios-db").start();
        }
    }

    // ==================== ACTIONS ====================

    private void runPing(IosPillBtn btn) {
        btn.setEnabled(false);
        btn.setText("Đang ping...");
        new Thread(() -> {
            boolean ok = false;
            String errMsg = null;
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", tcpServer.getTcpPort()), 2000);
                BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                w.write("{\"cmd\":\"PING\"}\n"); w.flush();
                String line = r.readLine();
                ok = line != null && line.contains("\"success\":true");
                if (!ok && line != null && line.contains("IP_BLOCKED")) errMsg = "127.0.0.1 đang bị chặn";
            } catch (Exception ex) {
                errMsg = ex.getMessage();
                String em = errMsg;
                SwingUtilities.invokeLater(() -> recordLog("ERROR", "ERR", "Ping lỗi: " + em));
            }
            boolean fOk = ok;
            String fErr = errMsg;
            SwingUtilities.invokeLater(() -> {
                btn.setEnabled(true);
                if (fOk) flashBtn(btn, "✓ PONG", IOS_GREEN_SOFT, IOS_GREEN_TXT, "Ping TCP", IOS_BLUE_SOFT, IOS_BLUE);
                else flashBtn(btn, fErr != null ? "Bị chặn" : "Lỗi", IOS_RED_SOFT, IOS_RED_TXT, "Ping TCP", IOS_BLUE_SOFT, IOS_BLUE);
            });
        }).start();
    }

    private void flashBtn(IosPillBtn btn, String tempTxt, Color tBg, Color tFg, String origTxt, Color oBg, Color oFg) {
        btn.setText(tempTxt);
        btn.setColors(tBg, tFg, null);
        Timer t = new Timer(1300, ev -> {
            btn.setText(origTxt);
            btn.setColors(oBg, oFg, oBg == CARD_BG ? HAIRLINE : null);
        });
        t.setRepeats(false);
        t.start();
    }

    private void launchDesktopClient() {
        File jar = resolveClientJar();
        if (jar == null) {
            recordLog("ERROR", "CLIENT", "Thiếu my-wallet-client.jar");
            JOptionPane.showMessageDialog(frame, "Chưa tìm thấy my-wallet-client.jar");
            return;
        }
        try {
            String javaBin = new File(System.getProperty("java.home"), "bin/javaw.exe").exists()
                    ? new File(System.getProperty("java.home"), "bin/javaw.exe").getAbsolutePath() : "java";
            int n = ++clientSpawnSeq;
            String cid = "Client-#" + n;
            Process p = new ProcessBuilder(javaBin, "-Dclient.id=" + cid, "-jar", jar.getAbsolutePath())
                    .directory(jar.getParentFile().getParentFile()).start();
            spawnedClients.add(p);
            recordLog("SYSTEM", "SYSTEM", "CLIENT", "Mở " + cid + " (PID " + p.pid() + ")");
            btnSideAddClient.setText("+ Mở Client (" + spawnedClients.size() + ")");
            if (lblSpawnCount != null) lblSpawnCount.setText(spawnedClients.size() + " cửa sổ");
        } catch (Exception ex) {
            recordLog("ERROR", "CLIENT", ex.getMessage());
        }
    }

    private void closeAllSpawnedClients() {
        int c = 0;
        for (Process p : spawnedClients) { if (p.isAlive()) { p.destroy(); c++; } }
        spawnedClients.clear();
        btnSideAddClient.setText("+ Mở Client");
        if (lblSpawnCount != null) lblSpawnCount.setText("0 cửa sổ");
        if (c > 0) recordLog("SYSTEM", "CLIENT", "Đã đóng " + c + " Client");
    }

    private void runBenchmark(IosPillBtn btn) {
        int count = benchCount;
        btn.setEnabled(false);
        benchBar.setValue(0);
        lblBenchSub.setText("Đang chạy " + count + " socket...");
        new Thread(() -> {
            ExecutorService pool = Executors.newFixedThreadPool(Math.min(count, 40));
            CountDownLatch latch = new CountDownLatch(count);
            AtomicInteger ok = new AtomicInteger(), done = new AtomicInteger();
            AtomicLong sum = new AtomicLong(), min = new AtomicLong(Long.MAX_VALUE), max = new AtomicLong();
            long t0 = System.nanoTime();
            for (int i = 0; i < count; i++) {
                pool.submit(() -> {
                    long s0 = System.nanoTime();
                    try (Socket s = new Socket()) {
                        s.connect(new InetSocketAddress("127.0.0.1", tcpServer.getTcpPort()), 3000);
                        BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                        BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                        w.write("{\"cmd\":\"PING\"}\n"); w.flush();
                        String ln = r.readLine();
                        long ms = Math.max(1L, (System.nanoTime() - s0) / 1_000_000L);
                        sum.addAndGet(ms); min.accumulateAndGet(ms, Math::min); max.accumulateAndGet(ms, Math::max);
                        if (ln != null && ln.contains("\"success\":true")) ok.incrementAndGet();
                    } catch (Exception ignored) {
                    } finally {
                        int d = done.incrementAndGet();
                        SwingUtilities.invokeLater(() -> benchBar.setValue((int) (d * 100.0 / count)));
                        latch.countDown();
                    }
                });
            }
            try { latch.await(); } catch (InterruptedException ignored) {}
            pool.shutdownNow();
            long el = Math.max(1L, (System.nanoTime() - t0) / 1_000_000L);
            double rps = count * 1000.0 / el;
            long avg = Math.round(sum.get() * 1.0 / Math.max(1, ok.get()));
            long mn = min.get() == Long.MAX_VALUE ? 0 : min.get();
            SwingUtilities.invokeLater(() -> {
                lblBenchVal.setText(String.format(Locale.US, "%.1f gói/giây", rps));
                lblBenchSub.setText(String.format("Thành công %d/%d · Nhanh nhất %d ms · TB %d ms · Chậm nhất %d ms", ok.get(), count, mn, avg, max.get()));
                btn.setEnabled(true);
                recordLog("SYSTEM", "BENCH", String.format(Locale.US, "Đa luồng %d/%d thành công · %.1f gói/giây · TB %d ms", ok.get(), count, rps, avg));
            });
        }).start();
    }

    private void sendRawJson() {
        String raw = txtRawJson.getText().trim();
        if (raw.isEmpty()) return;
        new Thread(() -> {
            long s0 = System.nanoTime();
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", tcpServer.getTcpPort()), 2500);
                BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                w.write(raw + "\n"); w.flush();
                String resp = r.readLine();
                long ms = Math.max(1L, (System.nanoTime() - s0) / 1_000_000L);
                SwingUtilities.invokeLater(() -> { txtRawOut.setText("// " + ms + " ms\n" + prettyJson(resp)); txtRawOut.setCaretPosition(0); });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> txtRawOut.setText("// Lỗi: " + ex.getMessage()));
            }
        }).start();
    }

    // ==================== LOGS & PACKETS DATA ====================

    void recordLog(String cat, String tag, String msg) {
        recordLog("SYSTEM", cat, tag, msg);
    }

    void recordLog(String lane, String cat, String tag, String msg) {
        String normLane = (lane == null || lane.isBlank()) ? "SYSTEM" : lane;
        long nowMs = System.currentTimeMillis();
        String nowTs = LocalTime.now(VN_ZONE).format(LOG_TS);
        // Gộp log trùng lặp liên tiếp (trong 8 giây) thành badge xN để không spam màn hình
        if (!logHistory.isEmpty()) {
            CategorizedLog last = logHistory.get(logHistory.size() - 1);
            if (last.lane.equals(normLane) && last.category.equals(cat) && last.tag.equals(tag) && last.msg.equals(msg)
                    && (nowMs - last.lastEpochMs) < 8000L) {
                last.repeat++;
                last.ts = nowTs;
                last.lastEpochMs = nowMs;
                if (matchLog(last) && logDoc != null) rerenderLogs();
                refreshMiniLiveFeed();
                return;
            }
        }
        CategorizedLog e = new CategorizedLog(nowTs, normLane, cat, tag, msg, nowMs);
        logHistory.add(e);
        while (logHistory.size() > 800) logHistory.remove(0);
        updateLogCounts();
        if (matchLog(e) && logDoc != null) {
            appendDoc(e);
            if (lblLogCount != null) lblLogCount.setText(logHistory.stream().filter(this::matchLog).count() + " dòng");
            if (logAutoScroll) logPane.setCaretPosition(logDoc.getLength());
        }
        if (!"SOCKET".equals(cat)) refreshMiniLiveFeed();
    }

    private void refreshMiniLiveFeed() {
        if (liveFeedDoc == null || liveFeedPane == null) return;
        try {
            liveFeedPane.setText("");
            List<CategorizedLog> recent = new ArrayList<>();
            for (int i = logHistory.size() - 1; i >= 0 && recent.size() < 12; i--) {
                CategorizedLog c = logHistory.get(i);
                if (!"SOCKET".equals(c.category)) recent.add(c);
            }
            for (int i = recent.size() - 1; i >= 0; i--) {
                CategorizedLog e = recent.get(i);
                insTo(liveFeedDoc, e.ts + " ", Color.decode("#8E8E93"), false, 10);
                String lt = "ADMIN".equals(e.lane) ? "[ADM]" : ("USER".equals(e.lane) ? "[USR]" : "[SYS]");
                Color lc = "ADMIN".equals(e.lane) ? Color.decode("#BF5AF2") : ("USER".equals(e.lane) ? Color.decode("#0A84FF") : Color.decode("#64D2FF"));
                insTo(liveFeedDoc, lt + " ", lc, true, 10);
                String st = switch (e.tag) {
                    case "OK" -> "OK  ";
                    case "FAIL" -> "HỦY ";
                    case "OPEN", "SERVER" -> "MỞ  ";
                    case "STOP" -> "DỪNG";
                    case "SEC" -> "CHẶN";
                    case "ERR" -> "LỖI ";
                    case "BENCH" -> "TEST";
                    default -> "INFO";
                };
                Color sc = switch (e.tag) {
                    case "OK", "OPEN", "SERVER" -> Color.decode("#30D158");
                    case "FAIL", "SEC", "ERR", "STOP" -> Color.decode("#FF453A");
                    case "BENCH" -> Color.decode("#FFD60A");
                    default -> Color.decode("#98989D");
                };
                insTo(liveFeedDoc, st + " ", sc, true, 10);
                String compact = e.msg.replaceAll("\\s{2,}", " ").replace(" → :9090", "").replace("Gói chuỗi dữ liệu", "Chuỗi").replace("Mở phiên kết nối", "Mở phiên").replace("Đóng phiên kết nối", "Đóng phiên").replace("Kiểm tra kết nối", "Ping TCP").replace("Gói file ảnh", "File ảnh");
                int maxLen = e.repeat > 1 ? 66 : 72;
                String body = compact.length() > maxLen ? compact.substring(0, maxLen - 1) + "…" : compact;
                insTo(liveFeedDoc, body, "ERROR".equals(e.category) ? Color.decode("#FFD1CC") : Color.decode("#F2F2F7"), false, 10);
                if (e.repeat > 1) insTo(liveFeedDoc, " (×" + e.repeat + ")", Color.decode("#FFD60A"), true, 10);
                insTo(liveFeedDoc, "\n", MAC_TXT, false, 10);
            }
            liveFeedPane.setCaretPosition(liveFeedDoc.getLength());
        } catch (Exception ignored) {}
    }

    private void insTo(StyledDocument doc, String t, Color c, boolean b, int size) throws Exception {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setBold(a, b);
        StyleConstants.setFontFamily(a, "Consolas");
        StyleConstants.setFontSize(a, size);
        doc.insertString(doc.getLength(), t, a);
    }

    private boolean matchLogLane(CategorizedLog e) {
        return "ALL".equals(logLaneFilter) || logLaneFilter.equals(e.lane);
    }

    private boolean matchLog(CategorizedLog e) {
        if (!matchLogLane(e)) return false;
        // Mục "Chính" chỉ hiện log nghiệp vụ / lỗi / hệ thống (1 dòng/phiên, gọn sạch);
        // bấm chip "Socket" để xem đủ 4 bước accept/read/write/close chi tiết.
        if ("ALL".equals(logCatFilter) && "SOCKET".equals(e.category)) return false;
        if (!"ALL".equals(logCatFilter) && !logCatFilter.equals(e.category)) return false;
        String q = txtLogSearch != null ? txtLogSearch.getText().trim().toLowerCase(Locale.ROOT) : "";
        return q.isEmpty() || (e.lane + " " + e.tag + " " + e.category + " " + e.msg).toLowerCase(Locale.ROOT).contains(q);
    }

    private void updateLogCounts() {
        Map<String, Integer> c = new LinkedHashMap<>();
        for (String k : List.of("ALL", "AUTH", "DATA", "SOCKET", "ERROR", "SYSTEM")) c.put(k, 0);
        int totalErr = 0;
        for (CategorizedLog e : logHistory) {
            if ("ERROR".equals(e.category)) totalErr++;
            if (!matchLogLane(e)) continue;
            c.computeIfPresent(e.category, (k, v) -> v + 1);
            if (!"SOCKET".equals(e.category)) c.computeIfPresent("ALL", (k, v) -> v + 1);
        }
        Map<String, String> lbl = Map.of(
                "ALL", "Chính", "AUTH", "Phiên", "DATA", "Gói tin",
                "SOCKET", "Chi tiết", "ERROR", "Cảnh báo", "SYSTEM", "Hệ thống");
        for (var e : logCatBtns.entrySet()) e.getValue().setText(lbl.get(e.getKey()) + " · " + c.get(e.getKey()));
        IosNavRow ln = navRows.get("LOGS");
        if (ln != null) ln.setBadge(totalErr > 0 ? String.valueOf(totalErr) : null, IOS_RED_SOFT, IOS_RED_TXT);
    }

    private void syncLogCatChips() {
        for (var e : logCatBtns.entrySet()) {
            String k = e.getKey();
            if (!k.equals(logCatFilter)) { e.getValue().setColors(CARD_BG, LABEL_2, HAIRLINE); continue; }
            switch (k) {
                case "AUTH" -> e.getValue().setColors(IOS_ORANGE, Color.WHITE, null);
                case "DATA" -> e.getValue().setColors(IOS_GREEN, Color.WHITE, null);
                case "SOCKET" -> e.getValue().setColors(IOS_TEAL, Color.WHITE, null);
                case "ERROR" -> e.getValue().setColors(IOS_RED, Color.WHITE, null);
                case "SYSTEM" -> e.getValue().setColors(IOS_INDIGO, Color.WHITE, null);
                default -> e.getValue().setColors(IOS_BLUE, Color.WHITE, null);
            }
        }
    }

    private void rerenderLogs() {
        if (logDoc == null) return;
        logPane.setText("");
        int n = 0;
        for (CategorizedLog e : logHistory) {
            if (matchLog(e)) { appendDoc(e); n++; }
        }
        if (lblLogCount != null) lblLogCount.setText(n + " dòng");
        if (logAutoScroll) logPane.setCaretPosition(logDoc.getLength());
    }

    private void appendDoc(CategorizedLog e) {
        try {
            // 1. Thời gian (xám dịu)
            ins(e.ts + "  ", Color.decode("#8E8E93"), false);

            // 2. Luồng xử lý (màu riêng biệt rõ ràng)
            String laneTxt = switch (e.lane) {
                case "ADMIN" -> "[ADMIN]   ";
                case "USER" -> "[USER]    ";
                default -> "[HỆ THỐNG]";
            };
            Color lc = switch (e.lane) {
                case "ADMIN" -> Color.decode("#BF5AF2"); // Tím sáng
                case "USER" -> Color.decode("#0A84FF");  // Xanh dương iOS
                default -> Color.decode("#64D2FF");      // Xanh ngọc
            };
            ins(laneTxt + " ", lc, true);

            // 3. Nhóm sự kiện tiếng Việt
            String catVi = switch (e.category) {
                case "AUTH" -> "PHIÊN   ";
                case "DATA" -> "GÓI TIN ";
                case "SOCKET" -> "SOCKET  ";
                case "ERROR" -> "CẢNH BÁO";
                default -> "HỆ THỐNG";
            };
            Color cc = switch (e.category) {
                case "AUTH" -> Color.decode("#FFD60A");   // Vàng
                case "DATA" -> Color.decode("#30D158");   // Xanh lá
                case "SOCKET" -> Color.decode("#5AC8FA"); // Xanh da trời nhạt
                case "ERROR" -> Color.decode("#FF453A");  // Đỏ tươi
                default -> Color.decode("#AC8E68");       // Đồng ấm / trung tính
            };
            ins(catVi + " ", cc, true);

            // 4. Hành động / Kết quả tiếng Việt
            String tagVi = switch (e.tag) {
                case "OK" -> "THÀNH CÔNG";
                case "FAIL" -> "TỪ CHỐI   ";
                case "OPEN", "SERVER" -> "MỞ CỔNG   ";
                case "STOP" -> "DỪNG CỔNG ";
                case "ACCEPT" -> "CHẤP NHẬN ";
                case "READ" -> "NHẬN GÓI  ";
                case "WRITE" -> "TRẢ KQ    ";
                case "CLOSE" -> "ĐÓNG      ";
                case "SEC" -> "FIREWALL  ";
                case "ERR" -> "LỖI       ";
                case "BENCH" -> "ĐA LUỒNG  ";
                case "CLIENT" -> "CỬA SỔ    ";
                case "EXPORT" -> "XUẤT FILE ";
                default -> "THÔNG TIN ";
            };
            Color tc = switch (e.tag) {
                case "OK", "OPEN", "SERVER" -> Color.decode("#30D158");
                case "FAIL", "ERR", "SEC", "STOP" -> Color.decode("#FF453A");
                case "ACCEPT" -> Color.decode("#0A84FF");
                case "READ" -> Color.decode("#64D2FF");
                case "WRITE" -> Color.decode("#BF5AF2");
                case "BENCH", "EXPORT" -> Color.decode("#FFD60A");
                case "CLOSE" -> Color.decode("#8E8E93");
                default -> Color.decode("#98989D");
            };
            ins(tagVi + " ", tc, true);

            // 5. Nội dung tiếng Việt sắc nét
            Color msgCol = "ERROR".equals(e.category) ? Color.decode("#FFD1CC")
                    : ("CLOSE".equals(e.tag) ? Color.decode("#A1A1AA") : Color.decode("#F5F5F7"));
            ins(e.msg, msgCol, "OK".equals(e.tag) || "FAIL".equals(e.tag) || "OPEN".equals(e.tag));

            if (e.repeat > 1) {
                ins("  (×" + e.repeat + ")", Color.decode("#FFD60A"), true);
            }
            ins("\n", MAC_TXT, false);
        } catch (Exception ignored) {}
    }

    private void ins(String t, Color c, boolean b) throws Exception {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setBold(a, b);
        StyleConstants.setFontFamily(a, "Consolas");
        StyleConstants.setFontSize(a, 11);
        logDoc.insertString(logDoc.getLength(), t, a);
    }

    private List<TcpWalletServer.TcpSessionRecord> filteredPackets() {
        String q = txtPktSearch != null ? txtPktSearch.getText().trim().toLowerCase(Locale.ROOT) : "";
        List<TcpWalletServer.TcpSessionRecord> res = new ArrayList<>();
        for (TcpWalletServer.TcpSessionRecord r : allSessions) {
            String rl = resolveRecordLane(r);
            if (!"ALL".equals(logLaneFilter) && !logLaneFilter.equals(rl)) continue;
            if ("OK".equals(pktStatus) && !r.success) continue;
            if ("FAIL".equals(pktStatus) && r.success) continue;
            if (!q.isEmpty() && !(rl + " " + r.command + " " + r.username + " " + r.clientAddress).toLowerCase(Locale.ROOT).contains(q)) continue;
            res.add(r);
        }
        return res;
    }

    private void rebuildPacketTable() {
        if (pktModel == null) return;
        pktModel.setRowCount(0);
        for (TcpWalletServer.TcpSessionRecord r : filteredPackets()) {
            String u = (r.username == null || "guest".equals(r.username)) ? "Khách" : "@" + r.username;
            String rl = resolveRecordLane(r);
            pktModel.addRow(new Object[]{
                    "#" + r.seq, r.timestamp, r.clientAddress, u,
                    laneLabelVi(rl),
                    packetTypeVi(r),
                    fmtBytes(r.bytesIn) + " / " + fmtBytes(r.bytesOut),
                    r.success ? "Thành công" : "Từ chối",
                    r.durationMs + " ms"
            });
        }
    }

    private void registerGlobalShortcuts() {
        JRootPane rp = frame.getRootPane();
        rp.registerKeyboardAction(e -> refreshMetrics(true),
                KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        rp.registerKeyboardAction(e -> switchTab("OVERVIEW"),
                KeyStroke.getKeyStroke(KeyEvent.VK_1, KeyEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        rp.registerKeyboardAction(e -> switchTab("CLIENTS"),
                KeyStroke.getKeyStroke(KeyEvent.VK_2, KeyEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        rp.registerKeyboardAction(e -> switchTab("LOGS"),
                KeyStroke.getKeyStroke(KeyEvent.VK_3, KeyEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        rp.registerKeyboardAction(e -> switchTab("ADMIN"),
                KeyStroke.getKeyStroke(KeyEvent.VK_4, KeyEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private void exportDbBackup(IosPillBtn btn) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("mywallet_db_backup_" + java.time.LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")) + ".json"));
        if (fc.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase(Locale.ROOT).endsWith(".json")) {
            f = new File(f.getAbsolutePath() + ".json");
        }
        try {
            Files.writeString(f.toPath(), tcpServer.exportDbBackupJson(), StandardCharsets.UTF_8);
            recordLog("SYSTEM", "SYSTEM", "EXPORT", "Sao lưu toàn bộ CSDL MySQL: " + f.getName());
            flashBtn(btn, "✓ Đã sao lưu", IOS_GREEN_SOFT, IOS_GREEN_TXT, "Sao lưu DB", CARD_BG, LABEL_1);
        } catch (Exception ex) {
            recordLog("SYSTEM", "ERROR", "EXPORT", "Lỗi sao lưu DB: " + ex.getMessage());
        }
    }

    private void exportPacketsXlsx() {
        JFileChooser fc = new JFileChooser();
        String suffix = "ALL".equals(logLaneFilter) ? "all" : logLaneFilter.toLowerCase(Locale.ROOT);
        fc.setSelectedFile(new File("mywallet_tcp_" + suffix + ".xlsx"));
        if (fc.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        File out = fc.getSelectedFile();
        if (!out.getName().toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            out = new File(out.getAbsolutePath() + ".xlsx");
        }
        try {
            writePacketsXlsx(out, filteredPackets());
            recordLog("SYSTEM", "SYSTEM", "EXPORT", "Xuất Excel (.xlsx) (" + suffix + "): " + out.getName());
        } catch (Exception ex) {
            recordLog("SYSTEM", "ERROR", "EXPORT", "Lỗi xuất XLSX: " + ex.getMessage());
        }
    }

    static void writePacketsXlsx(File outFile, List<TcpWalletServer.TcpSessionRecord> records) throws Exception {
        StringBuilder sheet = new StringBuilder();
        sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sheet.append("<cols>")
             .append("<col min=\"1\" max=\"1\" width=\"8\" customWidth=\"1\"/>")
             .append("<col min=\"2\" max=\"2\" width=\"14\" customWidth=\"1\"/>")
             .append("<col min=\"3\" max=\"3\" width=\"20\" customWidth=\"1\"/>")
             .append("<col min=\"4\" max=\"4\" width=\"14\" customWidth=\"1\"/>")
             .append("<col min=\"5\" max=\"5\" width=\"10\" customWidth=\"1\"/>")
             .append("<col min=\"6\" max=\"6\" width=\"14\" customWidth=\"1\"/>")
             .append("<col min=\"7\" max=\"7\" width=\"20\" customWidth=\"1\"/>")
             .append("<col min=\"8\" max=\"8\" width=\"12\" customWidth=\"1\"/>")
             .append("<col min=\"9\" max=\"9\" width=\"12\" customWidth=\"1\"/>")
             .append("<col min=\"10\" max=\"10\" width=\"14\" customWidth=\"1\"/>")
             .append("<col min=\"11\" max=\"11\" width=\"12\" customWidth=\"1\"/>")
             .append("</cols><sheetData>");

        String[] hdrs = {"#", "Giờ", "Client", "User", "Luồng", "Thread", "Lệnh", "Bytes In", "Bytes Out", "Kết quả", "Trễ (ms)"};
        sheet.append("<row r=\"1\">");
        for (int c = 0; c < hdrs.length; c++) sheet.append(xlsxStr(c + 1, 1, hdrs[c], 1));
        sheet.append("</row>");

        int rIdx = 2;
        for (TcpWalletServer.TcpSessionRecord r : records) {
            sheet.append("<row r=\"").append(rIdx).append("\">")
                 .append(xlsxNum(1, rIdx, r.seq, 0))
                 .append(xlsxStr(2, rIdx, r.timestamp, 0))
                 .append(xlsxStr(3, rIdx, r.clientAddress, 0))
                 .append(xlsxStr(4, rIdx, r.username, 0))
                 .append(xlsxStr(5, rIdx, r.lane != null ? r.lane : "USER", 0))
                 .append(xlsxStr(6, rIdx, r.threadName, 0))
                 .append(xlsxStr(7, rIdx, r.command, 0))
                 .append(xlsxNum(8, rIdx, r.bytesIn, 2))
                 .append(xlsxNum(9, rIdx, r.bytesOut, 2))
                 .append(xlsxStr(10, rIdx, r.success ? "Thành công" : "Từ chối", 0))
                 .append(xlsxNum(11, rIdx, r.durationMs, 2))
                 .append("</row>");
            rIdx++;
        }
        sheet.append("</sheetData></worksheet>");

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outFile))) {
            zipStr(zos, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
            zipStr(zos, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            zipStr(zos, "xl/workbook.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Goi tin TCP\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            zipStr(zos, "xl/_rels/workbook.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>");
            zipStr(zos, "xl/styles.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0\"/></numFmts><fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font></fonts><fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill><fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF007AFF\"/></patternFill></fill></fills><borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"3\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/><xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/><xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/></cellXfs></styleSheet>");
            zipStr(zos, "xl/worksheets/sheet1.xml", sheet.toString());
        }
    }

    private static String xlsxRef(int c, int r) { return ((char) ('A' + c - 1)) + String.valueOf(r); }
    private static String xlsxNum(int c, int r, long v, int s) { return "<c r=\"" + xlsxRef(c, r) + "\" s=\"" + s + "\" t=\"n\"><v>" + v + "</v></c>"; }
    private static String xlsxStr(int c, int r, String v, int s) {
        String clean = v == null ? "" : v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
        return "<c r=\"" + xlsxRef(c, r) + "\" s=\"" + s + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" + clean + "</t></is></c>";
    }
    private static void zipStr(ZipOutputStream zos, String name, String xml) throws Exception {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(xml.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private void exportLogsFile() {
        JFileChooser fc = new JFileChooser();
        String suffix = "ALL".equals(logLaneFilter) ? "all" : logLaneFilter.toLowerCase(Locale.ROOT);
        fc.setSelectedFile(new File("mywallet_log_" + suffix + ".log"));
        if (fc.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try {
            Files.writeString(fc.getSelectedFile().toPath(), logPane.getText(), StandardCharsets.UTF_8);
            recordLog("SYSTEM", "SYSTEM", "EXPORT", "Xuất log (" + suffix + "): " + fc.getSelectedFile().getName());
        } catch (Exception ignored) {}
    }

    // ==================== LIVE SERVER <-> CLIENTS TOPOLOGY CANVAS ====================

    private static final class TopologyCanvas extends JPanel {
        private static final class Pulse {
            final int leg; // 0 = Client->Server, 1 = Server->DB, 2 = Server->Client
            final int clientIdx;
            final Color color;
            float t = 0f;
            Pulse(int leg, int clientIdx, Color color) { this.leg = leg; this.clientIdx = clientIdx; this.color = color; }
        }

        private final Runnable onAddClient;
        private final Runnable onOpenClients;
        private final List<Pulse> pulses = new ArrayList<>();
        private List<Map<String, Object>> clients = List.of();
        private boolean online = true;
        private String stage = "BIND_LISTEN";
        private String dbLabel = "0 user · 0 ví · 0 GD";
        private float breathe = 0f;
        private Rectangle addBtnRect = new Rectangle();
        private final List<Rectangle> clientRects = new ArrayList<>();
        private int hoveredClientIdx = -1;
        private boolean hoverAdd = false;

        TopologyCanvas(Runnable onAddClient, Runnable onOpenClients) {
            this.onAddClient = onAddClient;
            this.onOpenClients = onOpenClients;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (addBtnRect.contains(e.getPoint())) { onAddClient.run(); return; }
                    for (Rectangle r : clientRects) {
                        if (r.contains(e.getPoint())) { onOpenClients.run(); return; }
                    }
                }
                @Override public void mouseExited(MouseEvent e) {
                    if (hoveredClientIdx != -1 || hoverAdd) {
                        hoveredClientIdx = -1; hoverAdd = false; repaint();
                    }
                }
            });
            addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    boolean nAdd = addBtnRect.contains(e.getPoint());
                    int nIdx = -1;
                    if (!nAdd) {
                        for (int i = 0; i < clientRects.size(); i++) {
                            if (clientRects.get(i).contains(e.getPoint())) { nIdx = i; break; }
                        }
                    }
                    setCursor(Cursor.getPredefinedCursor((nAdd || nIdx >= 0) ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    if (nAdd != hoverAdd || nIdx != hoveredClientIdx) {
                        hoverAdd = nAdd; hoveredClientIdx = nIdx; repaint();
                    }
                }
            });
        }

        void setState(boolean online, String stage, List<Map<String, Object>> clients, String dbLabel) {
            this.online = online;
            this.stage = stage != null ? stage : "BIND_LISTEN";
            this.clients = clients != null ? clients : List.of();
            this.dbLabel = dbLabel != null ? dbLabel : "";
            repaint();
        }

        void spawnPulse(int leg, String addr, Color col) {
            int idx = 0;
            if (addr != null) {
                String ip = addr.contains(":") ? addr.substring(0, addr.lastIndexOf(':')) : addr;
                for (int i = 0; i < Math.min(3, clients.size()); i++) {
                    if (String.valueOf(clients.get(i).get("clientAddr")).startsWith(ip)) { idx = i; break; }
                }
            }
            if (pulses.size() < 18) pulses.add(new Pulse(leg, idx, col));
            repaint();
        }

        void stepAnimation() {
            breathe = (breathe + 0.08f) % ((float) (Math.PI * 2));
            Iterator<Pulse> it = pulses.iterator();
            while (it.hasNext()) {
                Pulse p = it.next();
                p.t += 0.065f;
                if (p.t >= 1f) it.remove();
            }
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int w = getWidth(), h = getHeight();
            if (w < 120 || h < 120) { g2.dispose(); return; }

            // Subtle Apple recessed canvas stage with hairline border + crisp dot matrix
            int stageX = 0, stageY = 2, stageW = w, stageH = h - 42;
            g2.setColor(Color.decode("#F8F9FB"));
            g2.fillRoundRect(stageX, stageY, stageW, stageH, 16, 16);
            g2.setColor(Color.decode("#E8EBF0"));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(stageX, stageY, stageW - 1, stageH - 1, 16, 16);

            g2.setColor(new Color(100, 116, 139, 26));
            for (int gx = 18; gx < stageW - 14; gx += 22) {
                for (int gy = stageY + 16; gy < stageY + stageH - 10; gy += 22) {
                    g2.fillOval(gx, gy, 2, 2);
                }
            }

            // Responsive 3-column geometry (zero clipping even on narrow windows)
            int padX = Math.max(18, Math.min(34, (int) (w * 0.032)));
            int cW = Math.max(210, Math.min(256, (int) (w * 0.275)));
            int srvW = Math.max(152, Math.min(186, (int) (w * 0.195)));
            int srvH = 124;
            int dbW = Math.max(198, Math.min(238, (int) (w * 0.245)));
            int dbH = 104;

            int leftX = padX;
            int dbX = w - padX - dbW;
            int srvX = (leftX + cW + dbX) / 2 - srvW / 2;
            int headerY = stageY + 20;
            int zoneTop = stageY + 28;
            int zoneH = stageH - 36;
            int cy = zoneTop + zoneH / 2;

            // Quiet architectural tier labels (aligned to each column)
            int adminOn = 0, userOn = 0;
            for (Map<String, Object> s : clients) {
                if ("ADMIN".equalsIgnoreCase(String.valueOf(s.get("role")))) adminOn++;
                else userOn++;
            }
            drawTierCaption(g2, leftX + 2, headerY, "CLIENTS · " + clients.size() + " ONLINE");
            drawTierCaptionCentered(g2, srvX + srvW / 2, headerY, "SERVER HUB");
            drawTierCaption(g2, dbX + 2, headerY, "DATABASE");

            // Client node stack (max 3 visible + overflow hint inside "+ Mở Client" slot)
            clientRects.clear();
            int shown = Math.min(3, clients.size());
            int gapY = shown >= 3 ? 6 : 10;
            int addH = shown >= 3 ? 28 : 34;
            int cH = shown == 0 ? 0 : (shown >= 3
                    ? Math.max(32, Math.min(43, (zoneH - addH - shown * gapY - 6) / shown))
                    : Math.min(50, Math.max(38, (zoneH - addH - shown * gapY - 8) / shown)));
            int totalH = shown * cH + addH + shown * gapY;
            int startY = zoneTop + Math.max(0, (zoneH - totalH) / 2);

            double srvLeftX = srvX;
            double srvRightX = srvX + srvW;
            double srvAdminY = cy - 12;
            double srvUserY = cy + 12;

            // Draw smooth color-coded Bézier connectors (ADMIN -> indigo upper port, USER -> blue lower port)
            List<Point2D> clientAnchors = new ArrayList<>();
            List<Double> clientTargetYs = new ArrayList<>();
            for (int i = 0; i < shown; i++) {
                Map<String, Object> s = clients.get(i);
                boolean isAdm = "ADMIN".equalsIgnoreCase(String.valueOf(s.get("role")));
                int ry = startY + i * (cH + gapY);
                double ay = ry + cH / 2.0;
                double ty = (shown == 1) ? cy : (isAdm ? srvAdminY : srvUserY);
                clientAnchors.add(new Point2D.Double(leftX + cW, ay));
                clientTargetYs.add(ty);
                Color lineCol = !online ? new Color(142, 142, 147, 70)
                        : (isAdm ? new Color(88, 86, 214, i == hoveredClientIdx ? 210 : 120)
                                 : new Color(0, 122, 255, i == hoveredClientIdx ? 210 : 115));
                drawCurve(g2, leftX + cW + 3, ay, srvLeftX - 4, ty, lineCol, false, i == hoveredClientIdx ? 2.4f : 1.75f);
                drawArrowTip(g2, srvLeftX - 5, ty, lineCol, true);
            }
            if (shown == 0) {
                double ay = startY + addH / 2.0;
                drawCurve(g2, leftX + cW + 3, ay, srvLeftX - 4, cy, new Color(148, 163, 184, 125), true, 1.4f);
                clientAnchors.add(new Point2D.Double(leftX + cW, ay));
                clientTargetYs.add((double) cy);
            }

            // Connector: Server -> MySQL (dual subtle directional rails)
            Color dbLineCol = online ? new Color(88, 86, 214, 130) : new Color(142, 142, 147, 70);
            drawCurve(g2, srvRightX + 4, cy, dbX - 4, cy, dbLineCol, false, 1.85f);
            drawArrowTip(g2, dbX - 5, cy, dbLineCol, true);

            // Animated moving TCP light packets
            for (Pulse p : pulses) {
                if (p.leg == 0 && !clientAnchors.isEmpty()) {
                    int idx = Math.min(p.clientIdx, clientAnchors.size() - 1);
                    Point2D a = clientAnchors.get(idx);
                    drawPulseOnCurve(g2, a.getX() + 3, a.getY(), srvLeftX - 4, clientTargetYs.get(idx), p.t, p.color);
                } else if (p.leg == 2 && !clientAnchors.isEmpty()) {
                    int idx = Math.min(p.clientIdx, clientAnchors.size() - 1);
                    Point2D a = clientAnchors.get(idx);
                    drawPulseOnCurve(g2, srvLeftX - 4, clientTargetYs.get(idx), a.getX() + 3, a.getY(), p.t, p.color);
                } else if (p.leg == 1) {
                    drawPulseOnCurve(g2, srvRightX + 4, cy, dbX - 4, cy, p.t, p.color);
                }
            }

            // Protocol pills placed cleanly below the vertical midpoint so they NEVER overlap single/multi curves
            int leftMidX = (leftX + cW + srvX) / 2;
            int rightMidX = (int) (srvRightX + dbX) / 2;
            int protoPillY = stageY + stageH - 16;
            drawMiniLabel(g2, leftMidX, protoPillY, "Chuỗi / File TCP");
            drawMiniLabel(g2, rightMidX, protoPillY, "MySQL :3307");

            // Draw Client Node Cards (with role accent bar, crisp high-contrast IP:port, hover lift & port socket dot)
            for (int i = 0; i < shown; i++) {
                Map<String, Object> s = clients.get(i);
                int ry = startY + i * (cH + gapY);
                Rectangle rect = new Rectangle(leftX, ry, cW, cH);
                clientRects.add(rect);
                boolean isAdm = "ADMIN".equalsIgnoreCase(String.valueOf(s.get("role")));
                boolean hov = (i == hoveredClientIdx);
                Color accent = isAdm ? IOS_INDIGO : IOS_BLUE;

                drawNodeShadow(g2, leftX, ry, cW, cH, 14);
                g2.setColor(hov ? Color.decode("#FFFFFF") : CARD_BG);
                g2.fillRoundRect(leftX, ry, cW, cH, 14, 14);
                g2.setColor(hov ? accent : Color.decode("#E2E8F0"));
                g2.setStroke(new BasicStroke(hov ? 1.4f : 1f));
                g2.drawRoundRect(leftX, ry, cW, cH, 14, 14);

                // Subtle vertical role stripe on left edge
                g2.setColor(accent);
                g2.fillRoundRect(leftX + 4, ry + 8, 3, cH - 16, 3, 3);

                String uname = String.valueOf(s.get("username"));
                String cid = s.get("clientId") != null ? String.valueOf(s.get("clientId")).replace("Client-", "").trim() : "";
                String addr = String.valueOf(s.get("clientAddr"));
                int avSz = Math.min(30, cH - 12);
                createAvatar(uname, accent, avSz).paintIcon(this, g2, leftX + 13, ry + (cH - avSz) / 2);

                int tx = leftX + 21 + avSz;
                g2.setFont(new Font("Segoe UI", Font.BOLD, cH >= 46 ? 12 : 11));
                g2.setColor(LABEL_1);
                String nameLbl = "@" + uname + (cid.isEmpty() ? "" : (" · " + cid));
                g2.drawString(nameLbl, tx, ry + (cH >= 46 ? 21 : 17));

                // Compact role tag next to username if fits
                int nameEnd = tx + g2.getFontMetrics().stringWidth(nameLbl) + 6;
                String rTxt = isAdm ? "ADMIN" : "USER";
                g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                int rW = g2.getFontMetrics().stringWidth(rTxt) + 8;
                if (nameEnd + rW < leftX + cW - 22) {
                    int rY = ry + (cH >= 46 ? 10 : 7);
                    g2.setColor(isAdm ? IOS_INDIGO_SOFT : IOS_BLUE_SOFT);
                    g2.fillRoundRect(nameEnd, rY, rW, 14, 6, 6);
                    g2.setColor(accent);
                    g2.drawString(rTxt, nameEnd + 4, rY + 10);
                }

                // High-contrast readable monospace IP:port -> :9090
                g2.setFont(new Font("Consolas", Font.PLAIN, 10));
                g2.setColor(Color.decode("#475569"));
                String epTxt = addr + " → :9090";
                FontMetrics efm = g2.getFontMetrics();
                int maxEpW = (leftX + cW - 22) - tx;
                if (efm.stringWidth(epTxt) > maxEpW) epTxt = addr;
                g2.drawString(epTxt, tx, ry + (cH >= 46 ? 37 : 31));

                // Live pulse status dot
                int dotX = leftX + cW - 17, dotY = ry + cH / 2 - 4;
                g2.setColor(new Color(52, 199, 89, 48));
                g2.fillOval(dotX - 3, dotY - 3, 14, 14);
                g2.setColor(IOS_GREEN);
                g2.fillOval(dotX, dotY, 8, 8);

                // Connection socket pin on right border
                drawPortPin(g2, leftX + cW, ry + cH / 2, accent);
            }

            // "+ Mở Client" subtle interactive card slot
            int addY = startY + shown * (cH + gapY);
            addBtnRect = new Rectangle(leftX, addY, cW, addH);
            Stroke oldS = g2.getStroke();
            g2.setColor(hoverAdd ? new Color(0, 122, 255, 22) : new Color(0, 122, 255, 8));
            g2.fillRoundRect(addBtnRect.x, addBtnRect.y, addBtnRect.width, addBtnRect.height, 12, 12);
            g2.setStroke(new BasicStroke(1.15f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 4f, new float[]{4f, 4f}, 0f));
            g2.setColor(hoverAdd ? IOS_BLUE : new Color(0, 122, 255, 115));
            g2.drawRoundRect(addBtnRect.x, addBtnRect.y, addBtnRect.width, addBtnRect.height, 12, 12);
            g2.setStroke(oldS);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
            g2.setColor(IOS_BLUE);
            int extra = Math.max(0, clients.size() - shown);
            String addTxt = shown == 0 ? "+ Mở Client đầu tiên"
                    : (extra > 0 ? "+ Mở Client  (+" + extra + " ẩn)" : "+ Mở thêm Client");
            FontMetrics afm = g2.getFontMetrics();
            g2.drawString(addTxt, addBtnRect.x + (addBtnRect.width - afm.stringWidth(addTxt)) / 2,
                    addBtnRect.y + (addBtnRect.height + afm.getAscent() - afm.getDescent()) / 2);

            // Center Hub Card: Apple elevated Server Card + Squircle glyph + live thread-pool badges
            int srvY = cy - srvH / 2;
            int halo = (int) (5 + Math.sin(breathe) * 3);
            Color hubCol = online ? IOS_BLUE : IOS_RED;
            g2.setColor(new Color(hubCol.getRed(), hubCol.getGreen(), hubCol.getBlue(), online ? 18 : 14));
            g2.fillRoundRect(srvX - halo, srvY - halo, srvW + halo * 2, srvH + halo * 2, 22 + halo, 22 + halo);

            drawNodeShadow(g2, srvX, srvY, srvW, srvH, 20);
            g2.setColor(CARD_BG);
            g2.fillRoundRect(srvX, srvY, srvW, srvH, 20, 20);
            g2.setColor(online ? new Color(0, 122, 255, 95) : new Color(255, 59, 48, 110));
            g2.setStroke(new BasicStroke(1.35f));
            g2.drawRoundRect(srvX, srvY, srvW, srvH, 20, 20);

            int iconSz = 44;
            int ix = srvX + (srvW - iconSz) / 2, iy = srvY + 13;
            g2.setPaint(new GradientPaint(ix, iy,
                    online ? Color.decode("#0A84FF") : IOS_RED,
                    ix + iconSz, iy + iconSz,
                    online ? IOS_INDIGO : Color.decode("#C02020")));
            g2.fillRoundRect(ix, iy, iconSz, iconSz, 13, 13);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.75f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int icx = ix + iconSz / 2, icy = iy + iconSz / 2;
            g2.drawRoundRect(icx - 11, icy - 10, 22, 8, 3, 3);
            g2.drawRoundRect(icx - 11, icy + 2, 22, 8, 3, 3);
            g2.fillOval(icx - 7, icy - 7, 2, 2);
            g2.fillOval(icx - 7, icy + 5, 2, 2);
            g2.drawLine(icx - 2, icy - 6, icx + 7, icy - 6);
            g2.drawLine(icx - 2, icy + 6, icx + 7, icy + 6);

            g2.setFont(new Font("Segoe UI", Font.BOLD, 13));
            g2.setColor(LABEL_1);
            String st = "TCP Server";
            g2.drawString(st, srvX + (srvW - g2.getFontMetrics().stringWidth(st)) / 2, srvY + 74);

            g2.setFont(new Font("Consolas", Font.BOLD, 10));
            g2.setColor(online ? IOS_GREEN_TXT : IOS_RED_TXT);
            String sp = online ? "● 0.0.0.0:9090" : "● Đã dừng";
            g2.drawString(sp, srvX + (srvW - g2.getFontMetrics().stringWidth(sp)) / 2, srvY + 89);

            // Live dual worker-pool micro-badges inside Server card
            int chipH = 17, chipY = srvY + srvH - 25, chipGap = 5;
            String aTxt = "ADM " + adminOn;
            String uTxt = "USR " + userOn;
            g2.setFont(new Font("Consolas", Font.BOLD, 9));
            FontMetrics cfm = g2.getFontMetrics();
            int aw = cfm.stringWidth(aTxt) + 12, uw = cfm.stringWidth(uTxt) + 12;
            int totCw = aw + chipGap + uw;
            int cx0 = srvX + (srvW - totCw) / 2;
            g2.setColor(IOS_INDIGO_SOFT); g2.fillRoundRect(cx0, chipY, aw, chipH, 8, 8);
            g2.setColor(IOS_INDIGO); g2.drawString(aTxt, cx0 + 6, chipY + 12);
            g2.setColor(IOS_BLUE_SOFT); g2.fillRoundRect(cx0 + aw + chipGap, chipY, uw, chipH, 8, 8);
            g2.setColor(IOS_BLUE); g2.drawString(uTxt, cx0 + aw + chipGap + 6, chipY + 12);

            // Socket pins on Server borders
            if (shown <= 1) {
                drawPortPin(g2, srvX, cy, online ? IOS_BLUE : LABEL_3);
            } else {
                drawPortPin(g2, srvX, (int) srvAdminY, IOS_INDIGO);
                drawPortPin(g2, srvX, (int) srvUserY, IOS_BLUE);
            }
            drawPortPin(g2, srvX + srvW, cy, IOS_INDIGO);

            // Right Node Card: MySQL Database :3307 (matched height language & clean metadata rows)
            int dbY = cy - dbH / 2;
            drawNodeShadow(g2, dbX, dbY, dbW, dbH, 18);
            g2.setColor(CARD_BG);
            g2.fillRoundRect(dbX, dbY, dbW, dbH, 18, 18);
            g2.setColor(Color.decode("#E2E8F0"));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(dbX, dbY, dbW, dbH, 18, 18);

            createSoftGlyphBadge(Glyph.DB, IOS_INDIGO, IOS_INDIGO_SOFT, 40).paintIcon(this, g2, dbX + 16, dbY + 18);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 13)); g2.setColor(LABEL_1);
            g2.drawString("MySQL", dbX + 66, dbY + 33);

            // Live green "READY" badge top-right of MySQL card
            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            String dbOk = "● OK";
            int okW = g2.getFontMetrics().stringWidth(dbOk) + 10;
            g2.setColor(IOS_GREEN_SOFT);
            g2.fillRoundRect(dbX + dbW - okW - 12, dbY + 20, okW, 16, 8, 8);
            g2.setColor(IOS_GREEN_TXT);
            g2.drawString(dbOk, dbX + dbW - okW - 7, dbY + 31);

            g2.setFont(new Font("Consolas", Font.BOLD, 10)); g2.setColor(IOS_INDIGO);
            g2.drawString(":3307 · my_wallet_db", dbX + 66, dbY + 49);

            // Recessed stats strip inside MySQL card
            g2.setColor(Color.decode("#F1F5F9"));
            g2.fillRoundRect(dbX + 14, dbY + dbH - 32, dbW - 28, 22, 8, 8);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 10)); g2.setColor(Color.decode("#334155"));
            FontMetrics dfm = g2.getFontMetrics();
            String dbl = dbLabel.isBlank() ? "Đang tải..." : dbLabel;
            g2.drawString(dbl, dbX + (dbW - dfm.stringWidth(dbl)) / 2, dbY + dbH - 17);
            drawPortPin(g2, dbX, cy, IOS_INDIGO);

            // Crisp 5-Step TCP State Machine Strip at bottom with completed trail & directional chevrons
            String[][] phases = {
                    {"BIND_LISTEN", "1. Lắng nghe"},
                    {"ACCEPT", "2. Chấp nhận"},
                    {"READ", "3. Nhận gói"},
                    {"WRITE", "4. Trả KQ"},
                    {"CLOSE", "5. Đóng"}
            };
            int activeIdx = 0;
            for (int i = 0; i < phases.length; i++) if (phases[i][0].equals(stage)) { activeIdx = i; break; }
            int pPillW = Math.min(98, Math.max(72, (w - 84) / phases.length));
            int pGap = 14;
            int stripW = phases.length * pPillW + (phases.length - 1) * pGap;
            int sx = (w - stripW) / 2, sy = h - 30;
            g2.setColor(Color.decode("#F1F5F9"));
            g2.fillRoundRect(sx - 8, sy - 4, stripW + 16, 28, 14, 14);
            g2.setColor(Color.decode("#E2E8F0"));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(sx - 8, sy - 4, stripW + 16, 28, 14, 14);

            for (int i = 0; i < phases.length; i++) {
                boolean act = (i == activeIdx) && online;
                boolean passed = (i < activeIdx) && online;
                int px = sx + i * (pPillW + pGap);
                if (act) {
                    Color ac = "BIND_LISTEN".equals(stage) ? IOS_GREEN : ("WRITE".equals(stage) ? IOS_INDIGO : IOS_BLUE);
                    g2.setColor(ac);
                    g2.fillRoundRect(px, sy, pPillW, 20, 10, 10);
                } else if (passed) {
                    g2.setColor(new Color(0, 122, 255, 22));
                    g2.fillRoundRect(px, sy, pPillW, 20, 10, 10);
                }
                g2.setFont(F_CAP_BOLD);
                g2.setColor(act ? Color.WHITE : (passed ? IOS_BLUE : Color.decode("#475569")));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(phases[i][1], px + (pPillW - fm.stringWidth(phases[i][1])) / 2, sy + 14);
                if (i < phases.length - 1) {
                    g2.setColor(passed ? IOS_BLUE : Color.decode("#94A3B8"));
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    g2.drawString("›", px + pPillW + 4, sy + 14);
                }
            }

            g2.dispose();
        }

        private void drawTierCaption(Graphics2D g2, int x, int y, String txt) {
            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            g2.setColor(Color.decode("#64748B"));
            g2.drawString(txt, x, y);
        }

        private void drawTierCaptionCentered(Graphics2D g2, int cx, int y, String txt) {
            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            g2.setColor(Color.decode("#64748B"));
            g2.drawString(txt, cx - g2.getFontMetrics().stringWidth(txt) / 2, y);
        }

        private void drawPortPin(Graphics2D g2, int cx, int cy, Color col) {
            g2.setColor(Color.WHITE);
            g2.fillOval(cx - 4, cy - 4, 8, 8);
            g2.setColor(col);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(cx - 4, cy - 4, 8, 8);
        }

        private void drawArrowTip(Graphics2D g2, double x, double y, Color col, boolean right) {
            g2.setColor(col);
            Path2D p = new Path2D.Double();
            double d = right ? -5 : 5;
            p.moveTo(x, y);
            p.lineTo(x + d, y - 3.5);
            p.lineTo(x + d, y + 3.5);
            p.closePath();
            g2.fill(p);
        }

        private void drawCurve(Graphics2D g2, double x1, double y1, double x2, double y2, Color col, boolean dashed, float width) {
            Stroke old = g2.getStroke();
            g2.setColor(col);
            if (dashed) {
                g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 4f, new float[]{4f, 5f}, 0f));
            } else {
                g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            }
            double mx = (x1 + x2) / 2.0;
            g2.draw(new CubicCurve2D.Double(x1, y1, mx, y1, mx, y2, x2, y2));
            g2.setStroke(old);
        }

        private void drawPulseOnCurve(Graphics2D g2, double x1, double y1, double x2, double y2, float t, Color col) {
            double mx = (x1 + x2) / 2.0;
            double u = 1.0 - t;
            double x = u*u*u*x1 + 3*u*u*t*mx + 3*u*t*t*mx + t*t*t*x2;
            double y = u*u*u*y1 + 3*u*u*t*y1 + 3*u*t*t*y2 + t*t*t*y2;
            g2.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 75));
            g2.fillOval((int) x - 8, (int) y - 8, 16, 16);
            g2.setColor(col);
            g2.fillOval((int) x - 4, (int) y - 4, 8, 8);
            g2.setColor(Color.WHITE);
            g2.fillOval((int) x - 1, (int) y - 1, 3, 3);
        }

        private void drawMiniLabel(Graphics2D g2, int cx, int cy, String txt) {
            g2.setFont(new Font("Consolas", Font.BOLD, 9));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(txt) + 14;
            g2.setColor(Color.WHITE);
            g2.fillRoundRect(cx - tw / 2, cy - 9, tw, 18, 9, 9);
            g2.setColor(Color.decode("#E2E8F0"));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(cx - tw / 2, cy - 9, tw, 18, 9, 9);
            g2.setColor(Color.decode("#475569"));
            g2.drawString(txt, cx - fm.stringWidth(txt) / 2, cy + 3);
        }

        private void drawNodeShadow(Graphics2D g2, int x, int y, int w, int h, int r) {
            g2.setColor(new Color(0, 0, 0, 10));
            g2.fillRoundRect(x, y + 3, w, h, r, r);
            g2.setColor(new Color(0, 0, 0, 6));
            g2.fillRoundRect(x - 1, y + 6, w + 2, h, r, r);
        }
    }

    // ==================== SMOOTH APPLE SPARKLINE CARD ====================

    private static final class SparklinePanel extends IosCard {
        private final Color color;
        private final int alertThreshold;
        private final JLabel valLbl;
        private int[] values = new int[36];

        SparklinePanel(String title, String unit, Color color, int alertThreshold, boolean showPause, java.util.function.BooleanSupplier onTogglePause) {
            super(20);
            this.color = color;
            this.alertThreshold = alertThreshold;
            setLayout(new BorderLayout(0, 6));
            setInnerPadding(14, 18, 12, 18);

            JPanel head = new JPanel(new BorderLayout());
            head.setOpaque(false);
            JLabel t = new JLabel(title);
            t.setFont(F_CARD_TITLE); t.setForeground(LABEL_1);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            right.setOpaque(false);
            valLbl = new JLabel("0 " + unit);
            valLbl.setFont(F_MONO_BOLD);
            valLbl.setForeground(color);
            right.add(valLbl);
            if (showPause && onTogglePause != null) {
                IosPillBtn bp = new IosPillBtn("Tạm dừng", 8, FILL_SUBTLE, LABEL_2, null);
                bp.setFont(new Font("Segoe UI", Font.BOLD, 10));
                bp.setBorder(new EmptyBorder(3, 9, 3, 9));
                bp.addActionListener(e -> {
                    boolean paused = onTogglePause.getAsBoolean();
                    bp.setText(paused ? "Tiếp tục" : "Tạm dừng");
                    bp.setColors(paused ? IOS_ORANGE_SOFT : FILL_SUBTLE, paused ? IOS_ORANGE_TXT : LABEL_2, null);
                });
                right.add(bp);
            }
            head.add(t, BorderLayout.WEST);
            head.add(right, BorderLayout.EAST);

            JComponent canvas = new JComponent() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int padL = 30, padR = 8, padT = 8, padB = 18;
                    int w = getWidth() - padL - padR, h = getHeight() - padT - padB;
                    if (w <= 20 || h <= 20) { g2.dispose(); return; }

                    int max = 4;
                    for (int v : values) max = Math.max(max, v);
                    int ceil = Math.max(4, (int) Math.ceil(max * 1.25));

                    g2.setFont(new Font("Consolas", Font.PLAIN, 10));
                    for (int i = 0; i <= 2; i++) {
                        int y = padT + h - h * i / 2;
                        g2.setColor(new Color(0, 0, 0, 12));
                        g2.drawLine(padL, y, padL + w, y);
                        g2.setColor(LABEL_3);
                        String s = String.valueOf(ceil * i / 2);
                        g2.drawString(s, padL - g2.getFontMetrics().stringWidth(s) - 6, y + 3);
                    }

                    if (alertThreshold > 0 && alertThreshold <= ceil) {
                        int ty = padT + h - (int) (alertThreshold * 1.0 / ceil * h);
                        Stroke old = g2.getStroke();
                        g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 4f, new float[]{4f, 4f}, 0f));
                        g2.setColor(new Color(255, 59, 48, 120));
                        g2.drawLine(padL, ty, padL + w, ty);
                        g2.setStroke(old);
                    }

                    int n = values.length;
                    double sx = n > 1 ? w * 1.0 / (n - 1) : w;
                    Path2D line = new Path2D.Double(), area = new Path2D.Double();
                    for (int i = 0; i < n; i++) {
                        double x = padL + i * sx;
                        double y = padT + h - (values[i] * 1.0 / ceil * h);
                        if (i == 0) {
                            line.moveTo(x, y);
                            area.moveTo(x, padT + h);
                            area.lineTo(x, y);
                        } else {
                            double px = padL + (i - 1) * sx;
                            double py = padT + h - (values[i - 1] * 1.0 / ceil * h);
                            double mx = (px + x) / 2.0;
                            line.curveTo(mx, py, mx, y, x, y);
                            area.curveTo(mx, py, mx, y, x, y);
                        }
                    }
                    area.lineTo(padL + (n - 1) * sx, padT + h);
                    area.closePath();

                    g2.setPaint(new GradientPaint(0, padT, new Color(color.getRed(), color.getGreen(), color.getBlue(), 48),
                            0, padT + h, new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)));
                    g2.fill(area);

                    g2.setColor(color);
                    g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(line);

                    for (int i = 0; i < n; i++) {
                        if (alertThreshold > 0 && values[i] > alertThreshold) {
                            int x = (int) Math.round(padL + i * sx);
                            int y = (int) Math.round(padT + h - (values[i] * 1.0 / ceil * h));
                            g2.setColor(IOS_RED); g2.fillOval(x - 4, y - 4, 8, 8);
                            g2.setColor(Color.WHITE); g2.drawOval(x - 4, y - 4, 8, 8);
                        }
                    }

                    int lx = (int) Math.round(padL + (n - 1) * sx);
                    int ly = (int) Math.round(padT + h - (values[n - 1] * 1.0 / ceil * h));
                    g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 55));
                    g2.fillOval(lx - 6, ly - 6, 12, 12);
                    g2.setColor(color); g2.fillOval(lx - 3, ly - 3, 6, 6);

                    g2.setFont(new Font("Segoe UI", Font.PLAIN, 10));
                    g2.setColor(LABEL_3);
                    g2.drawString(alertThreshold > 0 ? "Trước" : "-50s", padL, padT + h + 14);
                    String now = "Nay";
                    g2.drawString(now, padL + w - g2.getFontMetrics().stringWidth(now), padT + h + 14);
                    g2.dispose();
                }
            };
            add(head, BorderLayout.NORTH);
            add(canvas, BorderLayout.CENTER);
        }

        void setValues(int[] src, String text) {
            this.values = src.clone();
            valLbl.setText(text);
            repaint();
        }
    }

    // ==================== APPLE iOS PRIMITIVES ====================

    private static class IosCard extends JPanel {
        private final int radius;
        private static final int SH = 3;
        IosCard(int radius) {
            this.radius = radius;
            setOpaque(false);
            setInnerPadding(14, 16, 14, 16);
        }
        void setInnerPadding(int t, int l, int b, int r) {
            setBorder(new EmptyBorder(t + 1, l + SH, b + SH + 2, r + SH));
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int x = SH, y = 1, w = getWidth() - SH * 2, h = getHeight() - SH - 3;
            if (w > 4 && h > 4) {
                g2.setColor(new Color(0, 0, 0, 5));
                g2.fillRoundRect(x - 1, y + 3, w + 2, h, radius + 1, radius + 1);
                g2.setColor(new Color(0, 0, 0, 9));
                g2.fillRoundRect(x, y + 1, w, h, radius, radius);
                Shape rr = new RoundRectangle2D.Double(x, y, w, h, radius, radius);
                g2.setColor(CARD_BG);
                g2.fill(rr);
                g2.setColor(new Color(0, 0, 0, 12));
                g2.draw(rr);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class IosDarkCard extends JPanel {
        private final int radius;
        IosDarkCard(int radius) { this.radius = radius; setOpaque(false); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Shape rr = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.5, getHeight() - 1.5, radius, radius);
            g2.setColor(MAC_TERM_BG); g2.fill(rr);
            g2.setColor(MAC_TERM_LINE); g2.draw(rr);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class TrafficDots extends JComponent {
        TrafficDots() { setPreferredSize(new Dimension(48, 12)); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color[] cs = {Color.decode("#FF5F56"), Color.decode("#FFBD2E"), Color.decode("#27C93F")};
            for (int i = 0; i < 3; i++) { g2.setColor(cs[i]); g2.fillOval(i * 17, 1, 10, 10); }
            g2.dispose();
        }
    }

    private static final class IosSwitch extends JPanel {
        private boolean on;
        private final java.util.function.Consumer<Boolean> onChange;
        IosSwitch(boolean initial, java.util.function.Consumer<Boolean> onChange) {
            this.on = initial; this.onChange = onChange;
            setOpaque(false);
            setPreferredSize(new Dimension(42, 24));
            setFocusable(true);
            setToolTipText("Nhấn Space hoặc click để bật/tắt");
            getAccessibleContext().setAccessibleName("Công tắc bật tắt");
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    toggle();
                }
            });
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) toggle();
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }
        private void toggle() {
            on = !on; repaint();
            if (onChange != null) onChange.accept(on);
        }
        void setOn(boolean v) { this.on = v; repaint(); }
        void setOnSilent(boolean v) { if (this.on != v) { this.on = v; repaint(); } }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            if (hasFocus()) {
                g2.setColor(IOS_BLUE);
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(1, 1, w - 3, h - 3, h, h);
            }
            g2.setColor(on ? IOS_GREEN : Color.decode("#D1D1D6"));
            g2.fillRoundRect(2, 2, w - 4, h - 4, h - 4, h - 4);
            int d = h - 8;
            int tx = on ? (w - d - 4) : 4;
            g2.setColor(new Color(0, 0, 0, 28));
            g2.fillOval(tx, 5, d, d);
            g2.setColor(Color.WHITE);
            g2.fillOval(tx, 4, d, d);
            g2.dispose();
        }
    }

    private static final class IosSegmented extends JPanel {
        private final String[] labels;
        private int selected = 0;
        private final java.util.function.IntConsumer onSelect;
        IosSegmented(String[] labels, java.util.function.IntConsumer onSelect) {
            this.labels = labels; this.onSelect = onSelect;
            setOpaque(false);
            setFocusable(true);
            setLayout(new GridLayout(1, labels.length, 2, 0));
            setBorder(new EmptyBorder(3, 3, 3, 3));
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_RIGHT && selected < labels.length - 1) selectIdx(selected + 1);
                    else if (e.getKeyCode() == KeyEvent.VK_LEFT && selected > 0) selectIdx(selected - 1);
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                JLabel cell = new JLabel(labels[i], SwingConstants.CENTER) {
                    @Override protected void paintComponent(Graphics g) {
                        if (selected == idx) {
                            Graphics2D g2 = (Graphics2D) g.create();
                            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                            g2.setColor(new Color(0, 0, 0, 16));
                            g2.fillRoundRect(0, 1, getWidth(), getHeight() - 1, 8, 8);
                            g2.setColor(Color.WHITE);
                            g2.fillRoundRect(0, 0, getWidth(), getHeight() - 1, 8, 8);
                            g2.dispose();
                        }
                        super.paintComponent(g);
                    }
                };
                cell.setFont(F_CAP_BOLD);
                cell.setForeground(LABEL_1);
                cell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                cell.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        requestFocusInWindow();
                        selectIdx(idx);
                    }
                });
                add(cell);
            }
        }
        private void selectIdx(int idx) {
            selected = idx; repaint();
            if (onSelect != null) onSelect.accept(idx);
        }
        void setSelectedIndex(int idx) { this.selected = idx; repaint(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(FILL_TRACK);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            if (hasFocus()) {
                g2.setColor(IOS_BLUE);
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 10, 10);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class IosNavRow extends JPanel {
        private final JLabel lbl, badge;
        private boolean active = false, hovered = false;
        IosNavRow(String text, Color badgeCol, Glyph glyph, Runnable onClick) {
            super(new BorderLayout(10, 0));
            setOpaque(false);
            setFocusable(true);
            getAccessibleContext().setAccessibleName("Điều hướng: " + text);
            setBorder(new EmptyBorder(7, 10, 7, 10));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel ic = new JLabel(createSfSquareIcon(glyph, badgeCol, 26));
            lbl = new JLabel(text);
            lbl.setFont(F_BODY_BOLD);
            lbl.setForeground(LABEL_1);

            badge = new JLabel();
            badge.setFont(new Font("Segoe UI", Font.BOLD, 10));
            badge.setOpaque(true);
            badge.setBorder(new EmptyBorder(2, 7, 2, 7));
            badge.setVisible(false);

            add(ic, BorderLayout.WEST);
            add(lbl, BorderLayout.CENTER);
            add(badge, BorderLayout.EAST);

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
            addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_SPACE) onClick.run();
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }
        void setActive(boolean a) {
            this.active = a;
            lbl.setForeground(a ? IOS_BLUE : LABEL_1);
            repaint();
        }
        void setBadge(String t, Color bg, Color fg) {
            if (t == null) badge.setVisible(false);
            else { badge.setText(t); badge.setBackground(bg); badge.setForeground(fg); badge.setVisible(true); }
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (active) {
                g2.setColor(CARD_BG);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(new Color(0, 0, 0, 10));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            } else if (hovered) {
                g2.setColor(new Color(0, 0, 0, 10));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            }
            if (hasFocus()) {
                g2.setColor(IOS_BLUE);
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class IosPillBtn extends JButton {
        private final int r;
        private Color bg, hover, stroke;
        private boolean hov = false;
        IosPillBtn(String text, int r, Color bg, Color fg, Color stroke) {
            super(text);
            this.r = r; this.bg = bg; this.stroke = stroke;
            setForeground(fg); setFocusPainted(false); setBorderPainted(false); setContentAreaFilled(false); setOpaque(false);
            getAccessibleContext().setAccessibleName(text);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hov = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hov = false; repaint(); }
            });
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { repaint(); }
                @Override public void focusLost(FocusEvent e) { repaint(); }
            });
        }
        void setHoverColor(Color c) { this.hover = c; }
        void setColors(Color bg, Color fg, Color stroke) { this.bg = bg; this.stroke = stroke; setForeground(fg); repaint(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = bg;
            if (!isEnabled()) fill = new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), 120);
            else if (getModel().isPressed()) fill = bg.darker();
            else if (hov) fill = hover != null ? hover : new Color(Math.max(0, bg.getRed() - 10), Math.max(0, bg.getGreen() - 10), Math.max(0, bg.getBlue() - 10), Math.min(255, bg.getAlpha() + 18));
            Shape rr = new RoundRectangle2D.Double(1, 1, getWidth() - 2, getHeight() - 2, r, r);
            g2.setColor(fill); g2.fill(rr);
            if (hasFocus()) {
                g2.setColor(IOS_BLUE_DARK);
                g2.setStroke(new BasicStroke(2f));
                g2.draw(rr);
            } else if (stroke != null) {
                g2.setColor(stroke);
                g2.draw(rr);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class SoftBadgeRenderer extends DefaultTableCellRenderer {
        enum Kind { LANE, CAT, CMD, STATUS }
        private final Kind k;
        private String txt = "";
        private Color bg, fg;
        SoftBadgeRenderer(Kind k) { this.k = k; }
        @Override public java.awt.Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
            txt = v == null ? "" : v.toString();
            setBackground(s ? new Color(232, 243, 255) : CARD_BG);
            if (k == Kind.LANE) {
                switch (txt) {
                    case "Admin", "ADMIN" -> { bg = IOS_INDIGO_SOFT; fg = IOS_INDIGO; }
                    case "User", "USER" -> { bg = IOS_BLUE_SOFT; fg = IOS_BLUE; }
                    default -> { bg = FILL_SUBTLE; fg = LABEL_2; }
                }
            } else if (k == Kind.CMD) { bg = IOS_BLUE_SOFT; fg = IOS_BLUE; }
            else if (k == Kind.STATUS) {
                boolean ok = "Thành công".equals(txt) || "OK".equals(txt);
                bg = ok ? IOS_GREEN_SOFT : IOS_RED_SOFT;
                fg = ok ? IOS_GREEN_TXT : IOS_RED_TXT;
            } else {
                switch (txt) {
                    case "Xác thực", "AUTH" -> { bg = IOS_ORANGE_SOFT; fg = IOS_ORANGE_TXT; }
                    case "Chuỗi", "DATA" -> { bg = IOS_GREEN_SOFT; fg = IOS_GREEN_TXT; }
                    case "File ảnh" -> { bg = IOS_INDIGO_SOFT; fg = IOS_INDIGO; }
                    default -> { bg = IOS_TEAL_SOFT; fg = IOS_TEAL; }
                }
            }
            return this;
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(getBackground()); g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setFont(k == Kind.CMD ? F_MONO_BOLD : F_CAP_BOLD);
            FontMetrics fm = g2.getFontMetrics();
            int pw = Math.min(getWidth() - 8, fm.stringWidth(txt) + 14), ph = 21;
            int px = (getWidth() - pw) / 2, py = (getHeight() - ph) / 2;
            g2.setColor(bg); g2.fillRoundRect(px, py, pw, ph, 10, 10);
            g2.setColor(fg); g2.drawString(txt, px + (pw - fm.stringWidth(txt)) / 2, py + (ph + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    // ==================== SMALL HELPERS & SF-STYLE GLYPHS ====================

    private JPanel macTitleBar() {
        JPanel b = new JPanel(new BorderLayout(8, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(MAC_TERM_BAR);
                g2.fillRoundRect(1, 1, getWidth() - 2, getHeight() + 14, 17, 17);
                g2.setColor(MAC_TERM_LINE);
                g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
                g2.dispose();
            }
        };
        b.setOpaque(false);
        b.setBorder(new EmptyBorder(9, 14, 9, 12));
        return b;
    }

    private IosPillBtn darkGhostBtn(String text) {
        IosPillBtn b = new IosPillBtn(text, 8, Color.decode("#38383A"), MAC_TXT, null);
        b.setFont(F_CAP_BOLD);
        b.setBorder(new EmptyBorder(4, 10, 4, 10));
        return b;
    }

    private JLabel makePillTag(String text, Color bg, Color fg) {
        JLabel l = new JLabel(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg); g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose(); super.paintComponent(g);
            }
        };
        l.setOpaque(false); l.setFont(F_CAP_BOLD); l.setForeground(fg);
        l.setBorder(new EmptyBorder(3, 9, 3, 9));
        return l;
    }

    private JComponent hairlineSep() {
        JComponent s = new JComponent() {
            @Override protected void paintComponent(Graphics g) { g.setColor(SEPARATOR); g.fillRect(0, 0, getWidth(), 1); }
        };
        s.setPreferredSize(new Dimension(0, 1));
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        s.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        return s;
    }

    private JTextField makeIosField(String placeholder) {
        JTextField tf = new JTextField() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(FILL_SUBTLE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(isFocusOwner() ? IOS_BLUE : SEPARATOR);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
                if (getText().isEmpty() && !isFocusOwner()) {
                    Graphics2D gt = (Graphics2D) g.create();
                    gt.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    gt.setColor(LABEL_3); gt.setFont(getFont());
                    FontMetrics fm = gt.getFontMetrics();
                    gt.drawString(placeholder, 11, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                    gt.dispose();
                }
            }
        };
        tf.setOpaque(false); tf.setFont(F_SUB); tf.setForeground(LABEL_1);
        tf.setBorder(new EmptyBorder(5, 11, 5, 11));
        return tf;
    }

    private JTextArea makeDarkArea() {
        JTextArea a = new JTextArea();
        a.setEditable(false); a.setBackground(MAC_TERM_BG); a.setForeground(MAC_TXT);
        a.setFont(F_MONO); a.setLineWrap(true);
        a.setBorder(new EmptyBorder(6, 14, 10, 14));
        return a;
    }

    private JSplitPane makeSplit(JComponent t, JComponent b, double w) {
        JSplitPane sp = new JSplitPane(JSplitPane.VERTICAL_SPLIT, t, b);
        sp.setResizeWeight(w); sp.setDividerSize(10); sp.setContinuousLayout(true);
        sp.setUI(new BasicSplitPaneUI() {
            @Override public BasicSplitPaneDivider createDefaultDivider() {
                BasicSplitPaneDivider d = new BasicSplitPaneDivider(this) {
                    @Override public void paint(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(BG_GROUPED); g2.fillRect(0, 0, getWidth(), getHeight());
                        g2.setColor(Color.decode("#C7C7CC"));
                        g2.fillRoundRect(getWidth() / 2 - 20, getHeight() / 2 - 2, 40, 4, 4, 4);
                        g2.dispose();
                    }
                };
                d.setBorder(null); return d;
            }
        });
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        return sp;
    }

    private static void onTextChange(JTextField tf, Runnable r) {
        tf.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { r.run(); }
            @Override public void removeUpdate(DocumentEvent e) { r.run(); }
            @Override public void changedUpdate(DocumentEvent e) { r.run(); }
        });
    }

    private static String fmtBytes(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        return String.format(Locale.US, "%.2f MB", b / (1024.0 * 1024.0));
    }

    private static String prettyJson(String raw) {
        if (raw == null || raw.isBlank()) return "";
        StringBuilder out = new StringBuilder();
        int ind = 0; boolean inStr = false, esc = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (inStr) { out.append(c); if (esc) esc = false; else if (c == '\\') esc = true; else if (c == '"') inStr = false; continue; }
            switch (c) {
                case '"' -> { inStr = true; out.append(c); }
                case '{', '[' -> out.append(c).append('\n').append("  ".repeat(++ind));
                case '}', ']' -> { ind = Math.max(0, ind - 1); out.append('\n').append("  ".repeat(ind)).append(c); }
                case ',' -> out.append(",\n").append("  ".repeat(ind));
                case ':' -> out.append(": ");
                default -> { if (!Character.isWhitespace(c)) out.append(c); }
            }
        }
        return out.toString();
    }

    private static void copyText(String s) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(s == null ? "" : s), null);
    }

    private static File resolveClientJar() {
        for (String c : new String[]{"../desktop-client/target/my-wallet-client.jar", "desktop-client/target/my-wallet-client.jar", "f:/my-wallet/desktop-client/target/my-wallet-client.jar"}) {
            File f = new File(c); if (f.isFile()) return f.getAbsoluteFile();
        }
        return null;
    }

    private static String resolveLanIp() {
        String fb = null;
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                String nm = ni.getDisplayName() != null ? ni.getDisplayName().toLowerCase() : "";
                if (nm.contains("tailscale") || nm.contains("zerotier") || nm.contains("vmware") || nm.contains("virtualbox")) continue;
                Enumeration<InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress a = as.nextElement();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        if (a.isSiteLocalAddress()) return a.getHostAddress();
                        if (fb == null) fb = a.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return fb != null ? fb : "127.0.0.1";
    }

    private static void styleScrollBar(JScrollBar sb, Color tr, Color th) {
        sb.setPreferredSize(new Dimension(7, 7)); sb.setUnitIncrement(16);
        sb.setUI(new BasicScrollBarUI() {
            @Override protected JButton createDecreaseButton(int o) { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); return b; }
            @Override protected JButton createIncreaseButton(int o) { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); return b; }
            @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                if (r.isEmpty()) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(th); g2.fillRoundRect(r.x + 1, r.y + 2, r.width - 2, Math.max(20, r.height - 4), 6, 6);
                g2.dispose();
            }
            @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { g.setColor(tr); g.fillRect(r.x, r.y, r.width, r.height); }
        });
    }

    private enum Glyph { HOME, CLIENTS, LOG, ADMIN, FLOW, DATA, CLOCK, DB }

    private static Icon createAvatar(String name, Color bg, int size) {
        String ch = (name != null && !name.isEmpty()) ? name.substring(0, 1).toUpperCase(Locale.ROOT) : "?";
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(x, y, bg, x + size, y + size, bg.darker()));
                g2.fillOval(x, y, size, size);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Segoe UI", Font.BOLD, size / 2 - 2));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(ch, x + (size - fm.stringWidth(ch)) / 2, y + (size + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
    }

    private static Icon createAppBadge(int size) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(x, y, Color.decode("#0A84FF"), x + size, y + size, IOS_INDIGO));
                g2.fillRoundRect(x, y, size, size, size / 3, size / 3);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int m = size / 4;
                g2.drawRoundRect(x + m, y + m + 1, size - m * 2, 6, 3, 3);
                g2.drawRoundRect(x + m, y + size - m - 7, size - m * 2, 6, 3, 3);
                g2.fillOval(x + m + 3, y + m + 3, 2, 2);
                g2.fillOval(x + m + 3, y + size - m - 5, 2, 2);
                g2.dispose();
            }
        };
    }

    private static Image createAppIcon() {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(32, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        createAppBadge(32).paintIcon(null, g2, 0, 0);
        g2.dispose();
        return img;
    }

    private static Icon createSfSquareIcon(Glyph gType, Color bg, int size) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg);
                g2.fillRoundRect(x, y, size, size, 8, 8);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.55f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                paintGlyph(g2, gType, x + size / 2, y + size / 2);
                g2.dispose();
            }
        };
    }

    private static Icon createSoftGlyphBadge(Glyph gType, Color fg, Color bg, int size) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg);
                g2.fillRoundRect(x, y, size, size, 11, 11);
                g2.setColor(fg);
                g2.setStroke(new BasicStroke(1.65f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                paintGlyph(g2, gType, x + size / 2, y + size / 2);
                g2.dispose();
            }
        };
    }

    private static void paintGlyph(Graphics2D g2, Glyph t, int cx, int cy) {
        switch (t) {
            case HOME -> {
                g2.drawRoundRect(cx - 5, cy - 5, 4, 4, 1, 1);
                g2.drawRoundRect(cx + 1, cy - 5, 4, 4, 1, 1);
                g2.drawRoundRect(cx - 5, cy + 1, 4, 4, 1, 1);
                g2.drawRoundRect(cx + 1, cy + 1, 4, 4, 1, 1);
            }
            case CLIENTS -> {
                g2.drawOval(cx - 3, cy - 5, 6, 6);
                g2.drawArc(cx - 6, cy + 2, 12, 8, 0, 180);
            }
            case LOG -> {
                g2.drawLine(cx - 5, cy - 3, cx + 5, cy - 3);
                g2.drawLine(cx - 5, cy, cx + 5, cy);
                g2.drawLine(cx - 5, cy + 3, cx + 2, cy + 3);
            }
            case ADMIN -> {
                g2.drawOval(cx - 3, cy - 3, 6, 6);
                g2.drawLine(cx, cy - 6, cx, cy - 4); g2.drawLine(cx, cy + 4, cx, cy + 6);
                g2.drawLine(cx - 6, cy, cx - 4, cy); g2.drawLine(cx + 4, cy, cx + 6, cy);
            }
            case FLOW -> {
                g2.drawLine(cx - 6, cy - 3, cx + 5, cy - 3);
                g2.drawLine(cx + 2, cy - 6, cx + 5, cy - 3);
                g2.drawLine(cx + 2, cy, cx + 5, cy - 3);
                g2.drawLine(cx + 6, cy + 3, cx - 5, cy + 3);
                g2.drawLine(cx - 2, cy, cx - 5, cy + 3);
                g2.drawLine(cx - 2, cy + 6, cx - 5, cy + 3);
            }
            case DATA -> {
                g2.drawLine(cx - 5, cy + 5, cx - 5, cy + 1);
                g2.drawLine(cx - 1, cy + 5, cx - 1, cy - 3);
                g2.drawLine(cx + 3, cy + 5, cx + 3, cy - 5);
            }
            case CLOCK -> {
                g2.drawOval(cx - 6, cy - 6, 12, 12);
                g2.drawLine(cx, cy - 3, cx, cy); g2.drawLine(cx, cy, cx + 3, cy + 2);
            }
            case DB -> {
                g2.drawOval(cx - 6, cy - 7, 12, 4);
                g2.drawLine(cx - 6, cy - 5, cx - 6, cy + 5);
                g2.drawLine(cx + 6, cy - 5, cx + 6, cy + 5);
                g2.drawArc(cx - 6, cy - 2, 12, 4, 180, 180);
                g2.drawArc(cx - 6, cy + 3, 12, 4, 180, 180);
            }
        }
    }

    private static class WidthTrackPanel extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 72; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
