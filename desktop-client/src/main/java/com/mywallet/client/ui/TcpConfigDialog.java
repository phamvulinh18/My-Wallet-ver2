package com.mywallet.client.ui;

import com.mywallet.client.net.TcpClientTransport;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Hộp thoại cấu hình địa chỉ IP:Port của Máy chủ TCP Socket & nhật ký gói tin tiếng Việt có màu.
 * Chỉ lưu địa chỉ mới khi kiểm tra PING TCP thành công để tránh ngắt phiên đang chạy.
 */
public class TcpConfigDialog extends JDialog implements TcpClientTransport.TraceListener {

    private static final Color TERM_BG = Color.decode("#1C1C1E");
    private static final Color COL_MUTED = Color.decode("#8E8E93");
    private static final Color COL_OK = Color.decode("#30D158");
    private static final Color COL_ERR = Color.decode("#FF453A");
    private static final Color COL_BLUE = Color.decode("#64D2FF");
    private static final Color COL_TXT = Color.decode("#F2F2F7");

    private final TcpClientTransport transport;
    private final JTextField txtHost;
    private final JTextField txtPort;
    private final JLabel lblPingResult;
    private final JButton btnPing;
    private final JTextPane txtLog;
    private final StyledDocument logDoc;
    private final List<TcpClientTransport.TcpTrace> traceHistory = new ArrayList<>();

    public TcpConfigDialog(Window owner, TcpClientTransport transport) {
        super(owner, "Cấu hình Kết nối TCP Socket", ModalityType.APPLICATION_MODAL);
        this.transport = transport;
        setSize(450, 560);
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.BG_ROOT);
        root.setBorder(new EmptyBorder(14, 14, 14, 14));

        Theme.RoundPanel formCard = Theme.whiteCard(20, 14, 16);
        formCard.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.gridx = 0;

        txtHost = new Theme.RoundTextField(transport.getHost(), "127.0.0.1");
        txtPort = new Theme.RoundTextField(String.valueOf(transport.getPort()), "9090");
        lblPingResult = new JLabel("<html>Đang dùng máy chủ: <b>" + transport.getHost() + ":" + transport.getPort() + "</b></html>");
        lblPingResult.setFont(Theme.FONT_SMALL);
        lblPingResult.setForeground(Theme.TEXT_SUB);

        JPanel btnRow = new JPanel(new BorderLayout(8, 0));
        btnRow.setOpaque(false);
        btnPing = Theme.primaryBtn("Kiểm tra & Lưu kết nối TCP");
        btnPing.addActionListener(e -> saveAndPing());
        JButton btnDef = Theme.softBtn("Mặc định");
        btnDef.setBorder(new EmptyBorder(8, 12, 8, 12));
        btnDef.setToolTipText("Điền nhanh 127.0.0.1 : 9090");
        btnDef.addActionListener(e -> {
            txtHost.setText("127.0.0.1");
            txtPort.setText("9090");
        });
        btnRow.add(btnPing, BorderLayout.CENTER);
        btnRow.add(btnDef, BorderLayout.EAST);

        g.gridy = 0; g.insets = new Insets(0, 0, 4, 0);
        JLabel hLbl = new JLabel("Địa chỉ IP Máy chủ TCP (cùng máy: 127.0.0.1, khác máy: IP LAN)");
        hLbl.setFont(Theme.FONT_SMALL); hLbl.setForeground(Theme.TEXT_SUB);
        formCard.add(hLbl, g);
        g.gridy = 1; g.insets = new Insets(0, 0, 10, 0);
        formCard.add(txtHost, g);

        g.gridy = 2; g.insets = new Insets(0, 0, 4, 0);
        JLabel pLbl = new JLabel("Cổng TCP Server (mặc định 9090)");
        pLbl.setFont(Theme.FONT_SMALL); pLbl.setForeground(Theme.TEXT_SUB);
        formCard.add(pLbl, g);
        g.gridy = 3; g.insets = new Insets(0, 0, 12, 0);
        formCard.add(txtPort, g);

        g.gridy = 4; g.insets = new Insets(0, 0, 8, 0);
        formCard.add(btnRow, g);
        g.gridy = 5; g.insets = new Insets(0, 0, 0, 0);
        formCard.add(lblPingResult, g);

        root.add(formCard, BorderLayout.NORTH);

        Theme.RoundPanel logCard = Theme.whiteCard(20, 12, 14);
        logCard.setLayout(new BorderLayout(0, 8));
        JPanel logHead = new JPanel(new BorderLayout());
        logHead.setOpaque(false);
        JLabel lTitle = new JLabel("Nhật ký gói tin Client TCP Socket");
        lTitle.setFont(Theme.FONT_BOLD);
        lTitle.setForeground(Theme.TEXT_MAIN);

        txtLog = new JTextPane();
        txtLog.setEditable(false);
        txtLog.setBackground(TERM_BG);
        txtLog.setForeground(COL_TXT);
        txtLog.setBorder(new EmptyBorder(10, 10, 10, 10));
        logDoc = txtLog.getStyledDocument();

        JButton btnClear = Theme.softBtn("Xóa");
        btnClear.setBorder(new EmptyBorder(4, 10, 4, 10));
        btnClear.addActionListener(e -> {
            traceHistory.clear();
            txtLog.setText("");
        });
        logHead.add(lTitle, BorderLayout.WEST);
        logHead.add(btnClear, BorderLayout.EAST);

        JScrollPane sp = Theme.slimScroll(txtLog);
        sp.getViewport().setBackground(TERM_BG);
        logCard.add(logHead, BorderLayout.NORTH);
        logCard.add(sp, BorderLayout.CENTER);
        root.add(logCard, BorderLayout.CENTER);

        setContentPane(root);
        transport.addTraceListener(this);
    }

    public void showDialog() {
        txtHost.setText(transport.getHost());
        txtPort.setText(String.valueOf(transport.getPort()));
        refreshLogArea();
        setVisible(true);
    }

    public void saveAndPing() {
        String candHost = txtHost.getText().trim();
        if (candHost.isEmpty()) candHost = "127.0.0.1";
        int candPort;
        try {
            candPort = Integer.parseInt(txtPort.getText().trim());
            if (candPort <= 0 || candPort > 65535) throw new NumberFormatException();
        } catch (NumberFormatException nfe) {
            lblPingResult.setForeground(Theme.EXPENSE);
            lblPingResult.setText("<html>Cổng TCP không hợp lệ (1–65535). Đang giữ <b>"
                    + transport.getHost() + ":" + transport.getPort() + "</b>.</html>");
            return;
        }

        final String testHost = candHost;
        final int testPort = candPort;
        final String prevHost = transport.getHost();
        final int prevPort = transport.getPort();

        btnPing.setEnabled(false);
        lblPingResult.setForeground(Theme.WARN);
        lblPingResult.setText("<html>Đang kiểm tra kết nối TCP tới <b>" + testHost + ":" + testPort + "</b>...</html>");

        new SwingWorker<TcpClientTransport.TcpResponse, Void>() {
            @Override
            protected TcpClientTransport.TcpResponse doInBackground() throws Exception {
                return transport.probePing(testHost, testPort);
            }

            @Override
            protected void done() {
                btnPing.setEnabled(true);
                try {
                    TcpClientTransport.TcpResponse r = get();
                    if (r.success) {
                        transport.setServerEndpoint(testHost, testPort);
                        lblPingResult.setForeground(Theme.INCOME);
                        lblPingResult.setText("<html><b>● Kết nối OK (" + r.latencyMs + " ms)</b> · Đã lưu máy chủ <b>"
                                + testHost + ":" + testPort + "</b></html>");
                    } else {
                        lblPingResult.setForeground(Theme.EXPENSE);
                        lblPingResult.setText("<html><b>● Từ chối:</b> " + r.message
                                + "<br/>Giữ nguyên: <b>" + prevHost + ":" + prevPort + "</b></html>");
                    }
                } catch (Exception ex) {
                    String reason = TcpClientTransport.friendlySocketError(ex);
                    lblPingResult.setForeground(Theme.EXPENSE);
                    lblPingResult.setText("<html><b>● Không kết nối được " + testHost + ":" + testPort + "</b> ("
                            + reason + "). Đã giữ nguyên <b>" + prevHost + ":" + prevPort + "</b>.</html>");
                }
            }
        }.execute();
    }

    @Override
    public void onTrace(TcpClientTransport.TcpTrace t) {
        SwingUtilities.invokeLater(() -> {
            traceHistory.add(t);
            if (traceHistory.size() > 60) traceHistory.remove(0);
            if (isVisible()) refreshLogArea();
        });
    }

    private void refreshLogArea() {
        try {
            txtLog.setText("");
            for (TcpClientTransport.TcpTrace t : traceHistory) {
                ins("[" + t.timestamp + "] ", COL_MUTED, false);
                ins(t.success ? "THÀNH CÔNG " : "LỖI        ", t.success ? COL_OK : COL_ERR, true);
                ins(TcpClientTransport.packetLabelVi(t) + " (" + t.latencyMs + " ms)\n", COL_BLUE, true);
                ins(t.stageFlow + "\n\n", t.success ? COL_TXT : Color.decode("#FFD1CC"), false);
            }
            txtLog.setCaretPosition(logDoc.getLength());
        } catch (Exception ignored) {}
    }

    private void ins(String s, Color c, boolean bold) throws Exception {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setBold(a, bold);
        StyleConstants.setFontFamily(a, "Consolas");
        StyleConstants.setFontSize(a, 11);
        logDoc.insertString(logDoc.getLength(), s, a);
    }
}
