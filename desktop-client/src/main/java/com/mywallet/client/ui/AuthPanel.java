package com.mywallet.client.ui;

import com.mywallet.client.net.TcpClientTransport;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Màn hình Đăng nhập / Đăng ký sao chép chuẩn bố cục, icon và tỷ lệ từ activity_auth.xml trong APK.
 */
public class AuthPanel extends JPanel implements TcpClientTransport.TraceListener {

    public interface AuthSuccessCallback {
        void onAuthenticated(Map<String, Object> authPayload);
    }

    private final TcpClientTransport transport;
    private final TcpConfigDialog tcpDialog;
    private final AuthSuccessCallback callback;

    private final Theme.RoundButton btnTcpChip;
    private final Theme.RoundButton tabSignIn;
    private final Theme.RoundButton tabSignUp;
    private final JLabel lblStatus = new JLabel(" ", SwingConstants.CENTER);

    private boolean isRegisterMode = false;
    private boolean passwordVisible = false;

    private JPanel groupUsername;
    private JLabel lblIdentifierTitle;
    private JPanel groupConfirmPw;

    private IconInputRow rowUsername;
    private IconInputRow rowIdentifier;
    private IconPasswordRow rowPassword;
    private IconPasswordRow rowConfirmPw;
    private Theme.GradientPrimaryBtn btnSubmit;

    public AuthPanel(TcpClientTransport transport, TcpConfigDialog tcpDialog, AuthSuccessCallback callback) {
        this.transport = transport;
        this.tcpDialog = tcpDialog;
        this.callback = callback;

        setLayout(new BorderLayout(0, 0));
        setBackground(Theme.BG_ROOT);
        setBorder(new EmptyBorder(10, 20, 14, 20));

        // Top subtle TCP chip (top-right, non-intrusive)
        JPanel topRightBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        topRightBar.setOpaque(false);
        btnTcpChip = new Theme.RoundButton("● TCP 9090", 14, Theme.SURFACE, Theme.TEXT_SUB, Theme.BORDER);
        btnTcpChip.setFont(new Font("Segoe UI", Font.BOLD, 10));
        btnTcpChip.setBorder(new EmptyBorder(4, 10, 4, 10));
        btnTcpChip.addActionListener(e -> tcpDialog.showDialog());
        topRightBar.add(btnTcpChip);
        add(topRightBar, BorderLayout.NORTH);

        // Main Scrollable Stack matching activity_auth.xml
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        JLabel logo = new JLabel(Theme.appLogo3d(86));
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = new JLabel("My Wallet");
        title.setFont(new Font("Segoe UI", Font.BOLD, 25));
        title.setForeground(Theme.TEXT_MAIN);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Sliding Segmented Toggle: Đăng nhập | Đăng ký OUTSIDE white card (lines 36-77)
        Theme.RoundPanel seg = new Theme.RoundPanel(new GridLayout(1, 2, 4, 0), 18, Theme.PILL_CONTAINER, Theme.BOTTOM_NAV_BORDER);
        seg.setBorder(new EmptyBorder(4, 4, 4, 4));
        seg.setMaximumSize(new Dimension(390, 46));
        seg.setPreferredSize(new Dimension(380, 46));
        seg.setAlignmentX(Component.CENTER_ALIGNMENT);

        tabSignIn = new Theme.RoundButton("Đăng nhập", 14, Theme.CHIP_ACTIVE, Color.WHITE, null);
        tabSignUp = new Theme.RoundButton("Đăng ký", 14, Theme.PILL_CONTAINER, Theme.TEXT_SUB, null);
        tabSignIn.addActionListener(e -> switchMode(false));
        tabSignUp.addActionListener(e -> switchMode(true));
        seg.add(tabSignIn);
        seg.add(tabSignUp);

        // Auth Form White Card (lines 80-310)
        Theme.RoundPanel card = Theme.whiteCard(24, 18, 20);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setMaximumSize(new Dimension(390, 640));
        card.setAlignmentX(Component.CENTER_ALIGNMENT);

        // 1. Username (Register only)
        groupUsername = new JPanel();
        groupUsername.setOpaque(false);
        groupUsername.setLayout(new BoxLayout(groupUsername, BoxLayout.Y_AXIS));
        groupUsername.setAlignmentX(Component.LEFT_ALIGNMENT);
        rowUsername = new IconInputRow(Theme.IconKind.PROFILE, "Ví dụ: linhnguyen");
        groupUsername.add(upperLabel("TÊN ĐĂNG NHẬP"));
        groupUsername.add(Box.createVerticalStrut(6));
        groupUsername.add(rowUsername);
        groupUsername.add(Box.createVerticalStrut(12));
        groupUsername.setVisible(false);

        // 2. Identifier / Email
        lblIdentifierTitle = upperLabel("EMAIL HOẶC TÊN ĐĂNG NHẬP");
        rowIdentifier = new IconInputRow(Theme.IconKind.MAIL, "Email or username");

        // 3. Password
        rowPassword = new IconPasswordRow("••••••••", true);
        rowPassword.field.addActionListener(e -> submit());

        // 4. Confirm Password (Register only)
        groupConfirmPw = new JPanel();
        groupConfirmPw.setOpaque(false);
        groupConfirmPw.setLayout(new BoxLayout(groupConfirmPw, BoxLayout.Y_AXIS));
        groupConfirmPw.setAlignmentX(Component.LEFT_ALIGNMENT);
        rowConfirmPw = new IconPasswordRow("••••••••", false);
        groupConfirmPw.add(Box.createVerticalStrut(12));
        groupConfirmPw.add(upperLabel("XÁC NHẬN MẬT KHẨU"));
        groupConfirmPw.add(Box.createVerticalStrut(6));
        groupConfirmPw.add(rowConfirmPw);
        groupConfirmPw.setVisible(false);

        // 5. Submit Button (Gradient Pill matching bg_auth_primary_btn.xml)
        btnSubmit = new Theme.GradientPrimaryBtn("Đăng nhập", 26);
        btnSubmit.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnSubmit.setMinimumSize(new Dimension(280, 48));
        btnSubmit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        btnSubmit.setPreferredSize(new Dimension(330, 48));
        btnSubmit.addActionListener(e -> submit());

        card.add(groupUsername);
        card.add(lblIdentifierTitle);
        card.add(Box.createVerticalStrut(6));
        card.add(rowIdentifier);
        card.add(Box.createVerticalStrut(12));
        card.add(upperLabel("MẬT KHẨU"));
        card.add(Box.createVerticalStrut(6));
        card.add(rowPassword);
        card.add(groupConfirmPw);
        card.add(Box.createVerticalStrut(18));
        card.add(btnSubmit);

        lblStatus.setFont(Theme.FONT_SMALL);
        lblStatus.setForeground(Theme.EXPENSE);
        lblStatus.setAlignmentX(Component.CENTER_ALIGNMENT);

        stack.add(Box.createVerticalStrut(14));
        stack.add(logo);
        stack.add(Box.createVerticalStrut(14));
        stack.add(title);
        stack.add(Box.createVerticalStrut(20));
        stack.add(seg);
        stack.add(Box.createVerticalStrut(16));
        stack.add(card);
        stack.add(Box.createVerticalStrut(10));
        stack.add(lblStatus);
        stack.add(Box.createVerticalGlue());

        add(Theme.slimScroll(stack), BorderLayout.CENTER);

        // Subtle footer quick-fill pills (for fast testing without cluttering the APK card)
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        foot.setOpaque(false);
        foot.add(tinyQuickLink("Dùng nhanh: tuan", () -> {
            switchMode(false);
            rowIdentifier.field.setText("tuan");
            rowPassword.field.setText("123456");
        }));
        foot.add(tinyQuickLink("Quản trị: admin", () -> {
            switchMode(false);
            rowIdentifier.field.setText("admin");
            rowPassword.field.setText("Admin@123");
        }));
        add(foot, BorderLayout.SOUTH);

        transport.addTraceListener(this);
        switchMode(false);
    }

    private void switchMode(boolean register) {
        this.isRegisterMode = register;
        tabSignIn.setStyle(!register ? Theme.CHIP_ACTIVE : Theme.PILL_CONTAINER, !register ? Color.WHITE : Theme.TEXT_SUB, null);
        tabSignUp.setStyle(register ? Theme.CHIP_ACTIVE : Theme.PILL_CONTAINER, register ? Color.WHITE : Theme.TEXT_SUB, null);

        groupUsername.setVisible(register);
        groupConfirmPw.setVisible(register);
        lblIdentifierTitle.setText(register ? "EMAIL ĐĂNG KÝ" : "EMAIL HOẶC TÊN ĐĂNG NHẬP");
        rowIdentifier.placeholder = register ? "Email" : "Email or username";
        rowIdentifier.repaint();
        btnSubmit.setText(register ? "Tạo tài khoản & Thiết lập ví" : "Đăng nhập");
        lblStatus.setText(" ");
        invalidate();
        Container p = getParent();
        if (p != null) p.validate();
        else validate();
        repaint();
    }

    private void submit() {
        if (isRegisterMode) submitRegister();
        else submitLogin();
    }

    private void submitLogin() {
        String id = rowIdentifier.field.getText().trim();
        String pw = new String(rowPassword.field.getPassword());
        if (id.isEmpty() || pw.isEmpty()) {
            lblStatus.setForeground(Theme.EXPENSE);
            lblStatus.setText("Vui lòng nhập đầy đủ tài khoản và mật khẩu.");
            return;
        }
        btnSubmit.setEnabled(false);
        sendLoginRequest(id, pw, false);
    }

    private void sendLoginRequest(String id, String pw, boolean force) {
        btnSubmit.setEnabled(false);
        lblStatus.setForeground(Theme.TEXT_SUB);
        lblStatus.setText("Đang kết nối TCP tới " + transport.getHost() + ":" + transport.getPort() + "...");

        Map<String, Object> req = new LinkedHashMap<>();
        req.put("identifier", id);
        req.put("password", pw);
        if (force) req.put("force", true);

        new SwingWorker<TcpClientTransport.TcpResponse, Void>() {
            @Override protected TcpClientTransport.TcpResponse doInBackground() throws Exception {
                return transport.send("LOGIN", req);
            }
            @Override protected void done() {
                btnSubmit.setEnabled(true);
                try {
                    TcpClientTransport.TcpResponse res = get();
                    if (!res.success) {
                        lblStatus.setForeground(Theme.EXPENSE);
                        lblStatus.setText(res.message);
                        if ("ACCOUNT_IN_USE".equals(res.errorCode) && !force) {
                            Object[] opts = {"Đăng nhập & đăng xuất máy kia", "Hủy"};
                            int choice = JOptionPane.showOptionDialog(
                                    AuthPanel.this,
                                    res.message + "\n\nMỗi tài khoản chỉ được hoạt động trên 1 Client tại cùng thời điểm.\nBạn có muốn thu hồi phiên cũ để đăng nhập tại đây không?",
                                    "Tài khoản đang đăng nhập nơi khác",
                                    JOptionPane.YES_NO_OPTION,
                                    JOptionPane.WARNING_MESSAGE,
                                    null, opts, opts[1]);
                            if (choice == 0) {
                                sendLoginRequest(id, pw, true);
                            }
                        }
                        return;
                    }
                    lblStatus.setText(" ");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> payload = (Map<String, Object>) res.data;
                    callback.onAuthenticated(payload);
                } catch (Exception ex) {
                    lblStatus.setForeground(Theme.EXPENSE);
                    lblStatus.setText("Chưa kết nối được TCP Server");
                }
            }
        }.execute();
    }

    private void submitRegister() {
        String uname = rowUsername.field.getText().trim();
        String email = rowIdentifier.field.getText().trim();
        String pw = new String(rowPassword.field.getPassword());
        String confirm = new String(rowConfirmPw.field.getPassword());
        if (!pw.equals(confirm)) {
            lblStatus.setForeground(Theme.EXPENSE);
            lblStatus.setText("Mật khẩu xác nhận không khớp.");
            return;
        }
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("username", uname);
        req.put("email", email);
        req.put("fullName", uname);
        req.put("password", pw);

        btnSubmit.setEnabled(false);
        lblStatus.setForeground(Theme.TEXT_SUB);
        lblStatus.setText("Đang đăng ký qua TCP Socket...");

        new SwingWorker<TcpClientTransport.TcpResponse, Void>() {
            @Override protected TcpClientTransport.TcpResponse doInBackground() throws Exception {
                return transport.send("REGISTER", req);
            }
            @Override protected void done() {
                btnSubmit.setEnabled(true);
                try {
                    TcpClientTransport.TcpResponse res = get();
                    if (!res.success) {
                        lblStatus.setForeground(Theme.EXPENSE);
                        lblStatus.setText(res.message);
                        return;
                    }
                    lblStatus.setText(" ");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> payload = (Map<String, Object>) res.data;
                    callback.onAuthenticated(payload);
                } catch (Exception ex) {
                    lblStatus.setForeground(Theme.EXPENSE);
                    lblStatus.setText("Chưa kết nối được TCP Server");
                }
            }
        }.execute();
    }

    private JLabel upperLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Segoe UI", Font.BOLD, 11));
        l.setForeground(Theme.TEXT_MUTED);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JLabel tinyQuickLink(String text, Runnable onClick) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_TINY);
        l.setForeground(Theme.TEXT_MUTED);
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
        });
        return l;
    }

    @Override
    public void onTrace(TcpClientTransport.TcpTrace t) {
        SwingUtilities.invokeLater(() -> {
            if (t.success) {
                btnTcpChip.setText("● TCP " + transport.getPort() + " · " + t.latencyMs + "ms");
                btnTcpChip.setStyle(Theme.INCOME_BG, Theme.INCOME_DARK, Theme.BORDER);
            } else {
                btnTcpChip.setText("● TCP Lỗi");
                btnTcpChip.setStyle(Theme.EXPENSE_BG, Theme.EXPENSE_DARK, Theme.BORDER);
            }
        });
    }

    /** #F4F8FD rounded input box matching bg_auth_input.xml with leading vector icon + placeholder */
    private static class IconInputRow extends Theme.RoundPanel {
        final JTextField field;
        String placeholder;

        IconInputRow(Theme.IconKind iconKind, String placeholder) {
            super(new BorderLayout(10, 0), 14, Color.decode("#F4F8FD"), Color.decode("#D4E5F7"));
            this.placeholder = placeholder;
            setBorder(new EmptyBorder(0, 14, 0, 14));
            setMinimumSize(new Dimension(280, 44));
            setPreferredSize(new Dimension(320, 44));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel ic = new JLabel(Theme.vectorIcon(iconKind, Theme.TEXT_MUTED, 18));
            field = new JTextField() {
                @Override protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    if (getText().isEmpty() && !IconInputRow.this.placeholder.isEmpty() && !isFocusOwner()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                        g2.setColor(Color.decode("#94A3B8"));
                        g2.setFont(getFont());
                        FontMetrics fm = g2.getFontMetrics();
                        g2.drawString(IconInputRow.this.placeholder, 0, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                        g2.dispose();
                    }
                }
            };
            field.setOpaque(false);
            field.setBorder(null);
            field.setFont(Theme.FONT_BODY);
            field.setForeground(Theme.TEXT_MAIN);
            field.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { setStroke(Theme.PRIMARY_DEEP); repaint(); }
                @Override public void focusLost(FocusEvent e) { setStroke(Color.decode("#D4E5F7")); repaint(); }
            });
            add(ic, BorderLayout.WEST);
            add(field, BorderLayout.CENTER);
        }
    }

    /** #F4F8FD password box with leading lock icon + optional trailing eye toggle */
    private class IconPasswordRow extends Theme.RoundPanel {
        final JPasswordField field;
        private boolean shown = false;

        IconPasswordRow(String placeholder, boolean withEye) {
            super(new BorderLayout(10, 0), 14, Color.decode("#F4F8FD"), Color.decode("#D4E5F7"));
            setBorder(new EmptyBorder(0, 14, 0, 12));
            setMinimumSize(new Dimension(280, 44));
            setPreferredSize(new Dimension(320, 44));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel ic = new JLabel(Theme.vectorIcon(Theme.IconKind.LOCK, Theme.TEXT_MUTED, 18));
            field = new JPasswordField() {
                @Override protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    if (getPassword().length == 0 && !isFocusOwner()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                        g2.setColor(Color.decode("#94A3B8"));
                        g2.setFont(getFont());
                        FontMetrics fm = g2.getFontMetrics();
                        g2.drawString(placeholder, 0, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                        g2.dispose();
                    }
                }
            };
            field.setOpaque(false);
            field.setBorder(null);
            field.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            field.setForeground(Theme.TEXT_MAIN);
            field.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { setStroke(Theme.PRIMARY_DEEP); repaint(); }
                @Override public void focusLost(FocusEvent e) { setStroke(Color.decode("#D4E5F7")); repaint(); }
            });

            add(ic, BorderLayout.WEST);
            add(field, BorderLayout.CENTER);
            if (withEye) {
                JLabel eye = new JLabel(Theme.vectorIcon(Theme.IconKind.EYE, Theme.TEXT_MUTED, 18));
                eye.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                eye.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        shown = !shown;
                        field.setEchoChar(shown ? (char) 0 : '•');
                        eye.setIcon(Theme.vectorIcon(Theme.IconKind.EYE, shown ? Theme.PRIMARY_DEEP : Theme.TEXT_MUTED, 18));
                    }
                });
                add(eye, BorderLayout.EAST);
            }
        }
    }
}
