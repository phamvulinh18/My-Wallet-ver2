package com.mywallet.client;

import com.mywallet.client.net.TcpClientTransport;
import com.mywallet.client.ui.AuthPanel;
import com.mywallet.client.ui.MainWorkspacePanel;
import com.mywallet.client.ui.TcpConfigDialog;
import com.mywallet.client.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.Map;

/**
 * Ứng dụng Desktop Client nhỏ gọn (430x840) giao diện Root Pastel giống APK,
 * kết nối Server TCP Socket :9090 theo chu trình socket -> connect -> write -> read -> close.
 */
public class MyWalletClientApp {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(MyWalletClientApp::launch);
    }

    private static void launch() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}

        TcpClientTransport transport = new TcpClientTransport();

        String shortCid = transport.getClientId().replace("Client-", "");
        JFrame frame = new JFrame("My Wallet " + shortCid + " · " + transport.getHost() + ":" + transport.getPort());
        transport.addEndpointListener(ep -> SwingUtilities.invokeLater(() -> {
            String srv = "127.0.0.1".equals(transport.getHost()) ? (":" + transport.getPort()) : (transport.getHost() + ":" + transport.getPort());
            frame.setTitle("My Wallet " + shortCid + " · " + ep + " → " + srv);
        }));
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                transport.logoutQuickSync();
            }
        });
        frame.setSize(436, 840);
        frame.setMinimumSize(new Dimension(390, 700));
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(Theme.BG_ROOT);

        TcpConfigDialog tcpDialog = new TcpConfigDialog(frame, transport);

        CardLayout rootCards = new CardLayout();
        JPanel body = new JPanel(rootCards);
        body.setBackground(Theme.BG_ROOT);

        final MainWorkspacePanel[] workspaceHolder = new MainWorkspacePanel[1];
        AuthPanel authPanel = new AuthPanel(transport, tcpDialog, payload -> {
            String token = Theme.str(payload.get("accessToken"));
            @SuppressWarnings("unchecked")
            Map<String, Object> user = (Map<String, Object>) payload.get("user");
            transport.setSession(token, user);
            workspaceHolder[0].loadSessionData(payload);
            rootCards.show(body, "WORKSPACE");
        });

        workspaceHolder[0] = new MainWorkspacePanel(transport, tcpDialog, () -> rootCards.show(body, "AUTH"));

        body.add(authPanel, "AUTH");
        body.add(workspaceHolder[0], "WORKSPACE");
        rootCards.show(body, "AUTH");

        frame.setContentPane(body);
        frame.setVisible(true);

        // Kiểm tra PING ban đầu âm thầm để chấm TCP sáng xanh ngay
        tcpDialog.saveAndPing();
    }
}
