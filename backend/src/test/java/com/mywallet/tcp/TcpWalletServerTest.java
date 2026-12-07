package com.mywallet.tcp;

import com.mywallet.admin.service.ServerMonitorService;
import com.mywallet.security.JwtService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Field;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TcpWalletServerTest {

    @Test
    void testIpNormalizationAndLaneRouting() {
        assertEquals("127.0.0.1", TcpWalletServer.normalizeIp("/127.0.0.1:50123"));
        assertEquals("127.0.0.1", TcpWalletServer.normalizeIp("0:0:0:0:0:0:0:1"));
        assertEquals("192.168.1.50", TcpWalletServer.normalizeIp("192.168.1.50:9001"));

        assertEquals("ADMIN", TcpWalletServer.classifyLane("ADMIN_USERS", "USER"));
        assertEquals("ADMIN", TcpWalletServer.classifyLane("GET_DASHBOARD", "ADMIN"));
        assertEquals("SYSTEM", TcpWalletServer.classifyLane("PING", "GUEST"));
        assertEquals("USER", TcpWalletServer.classifyLane("GET_DASHBOARD", "USER"));

        assertEquals("SESSION", TcpWalletServer.detectPacketType("LOGIN", "{}"));
        assertEquals("FILE", TcpWalletServer.detectPacketType("ADD_TRANSACTION", "{\"photoUri\":\"data:image/png;base64,AAA\"}"));
        assertEquals("STRING", TcpWalletServer.detectPacketType("GET_WALLETS", "{\"cmd\":\"GET_WALLETS\"}"));
    }

    @Test
    void testReadLineBoundedRejectsOversizedPayload() throws Exception {
        byte[] okData = "{\"cmd\":\"PING\"}\n".getBytes(StandardCharsets.UTF_8);
        assertEquals("{\"cmd\":\"PING\"}", TcpWalletServer.readLineBounded(new ByteArrayInputStream(okData), 1024));

        byte[] tooBig = ("x".repeat(200) + "\n").getBytes(StandardCharsets.UTF_8);
        assertThrows(TcpWalletServer.PayloadTooLargeException.class,
                () -> TcpWalletServer.readLineBounded(new ByteArrayInputStream(tooBig), 100));
    }

    @Test
    void testJwtServiceSignAndRejectTampered() {
        JwtService jwt = new JwtService("TestJwtSecretKeyForHS256Auth2026WithAtLeast32Bytes!!", 60_000L, 120_000L);
        String token = jwt.generateAccessToken(42L, "tuan", "USER");
        assertEquals(42L, jwt.extractUserId(token));

        String tampered = token.substring(0, token.length() - 3) + "XYZ";
        assertThrows(Exception.class, () -> jwt.extractUserId(tampered));
    }

    @Test
    void testPacketsXlsxWriterProducesValidWorkbook() throws Exception {
        TcpWalletServer.TcpSessionRecord rec = new TcpWalletServer.TcpSessionRecord();
        rec.seq = 1;
        rec.timestamp = "13:30:00.000";
        rec.clientAddress = "127.0.0.1:50001";
        rec.username = "tuan";
        rec.lane = "USER";
        rec.threadName = "tcp-user-1";
        rec.command = "PING";
        rec.bytesIn = 14;
        rec.bytesOut = 92;
        rec.success = true;
        rec.durationMs = 3;

        File tmp = Files.createTempFile("pkt_test_", ".xlsx").toFile();
        try {
            TcpServerDesktopFrame.writePacketsXlsx(tmp, List.of(rec));
            assertTrue(tmp.length() > 500);
            try (ZipFile zf = new ZipFile(tmp)) {
                assertNotNull(zf.getEntry("xl/worksheets/sheet1.xml"));
                assertNotNull(zf.getEntry("xl/workbook.xml"));
            }
        } finally {
            tmp.delete();
        }
    }

    @Test
    void testLiveTcpSocketPingAndFirewallAndPayloadGuard() throws Exception {
        int port;
        try (ServerSocket ss = new ServerSocket(0)) {
            port = ss.getLocalPort();
        }
        TcpCommandProcessor mockProc = mock(TcpCommandProcessor.class);
        when(mockProc.dbSummary()).thenReturn(Map.of("users", 3, "wallets", 6));
        ServerMonitorService mockMon = mock(ServerMonitorService.class);

        TcpWalletServer server = new TcpWalletServer(mockProc, mockMon);
        Field pf = TcpWalletServer.class.getDeclaredField("tcpPort");
        pf.setAccessible(true);
        pf.setInt(server, port);
        server.start();

        // Wait until ServerSocket binds
        for (int i = 0; i < 20 && !server.isListening(); i++) {
            Thread.sleep(50);
        }
        assertTrue(server.isListening());

        try {
            // 1. Valid PING round-trip
            try (Socket s = new Socket("127.0.0.1", port);
                 BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                 BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                w.write("{\"cmd\":\"PING\"}\n");
                w.flush();
                String resp = r.readLine();
                assertNotNull(resp);
                assertTrue(resp.contains("\"success\":true"));
                assertTrue(resp.contains("\"cmd\":\"PING\""));
            }

            // 2. Block IP -> immediate IP_BLOCKED response
            assertTrue(server.blockIp("127.0.0.1"));
            try (Socket s = new Socket("127.0.0.1", port);
                 BufferedWriter w = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
                 BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                w.write("{\"cmd\":\"PING\"}\n");
                w.flush();
                String resp = r.readLine();
                assertNotNull(resp);
                assertTrue(resp.contains("IP_BLOCKED"));
            }
            assertTrue(server.unblockIp("127.0.0.1"));
        } finally {
            server.stop();
        }
    }
}
