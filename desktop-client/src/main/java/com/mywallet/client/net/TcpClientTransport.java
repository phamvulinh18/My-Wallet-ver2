package com.mywallet.client.net;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Tầng giao tiếp TCP Socket có nối kết thuần túy phía Client:
 * socket() -> connect() -> write() -> read() -> close().
 * Không nhúng Web browser hay kết nối trực tiếp MySQL từ máy Client.
 */
public class TcpClientTransport {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    public interface TraceListener {
        void onTrace(TcpTrace trace);
    }

    public static class TcpTrace {
        public String timestamp;
        public String target;
        public String cmd;
        public boolean success;
        public long latencyMs;
        public int bytesOut;
        public int bytesIn;
        public String stageFlow;
        public String message;
    }

    public static class TcpResponse {
        public boolean success;
        public String cmd;
        public String errorCode;
        public String message;
        public String transport;
        public String clientAddr;
        public String serverTime;
        public Object data;
        public long latencyMs;
    }

    private final ObjectMapper mapper = new ObjectMapper();
    private final List<TraceListener> listeners = new CopyOnWriteArrayList<>();
    private final List<java.util.function.Consumer<String>> endpointListeners = new CopyOnWriteArrayList<>();

    private final String clientId = initClientId();
    private volatile String lastClientEndpoint = "";
    private volatile String host = "127.0.0.1";
    private volatile int port = 9090;
    private volatile String accessToken = "";
    private volatile Map<String, Object> currentUser = new LinkedHashMap<>();

    private static String initClientId() {
        String prop = System.getProperty("client.id", "").trim();
        if (!prop.isEmpty()) return prop;
        return "Client-" + ProcessHandle.current().pid();
    }

    public String getClientId() { return clientId; }
    public String getLastClientEndpoint() { return lastClientEndpoint; }
    public void addEndpointListener(java.util.function.Consumer<String> l) {
        if (l != null) endpointListeners.add(l);
    }
    private void notifyEndpoint(String ep) {
        if (ep == null || ep.isBlank() || ep.equals(this.lastClientEndpoint)) return;
        this.lastClientEndpoint = ep;
        for (var l : endpointListeners) {
            try { l.accept(ep); } catch (Exception ignored) {}
        }
    }

    public void addTraceListener(TraceListener listener) {
        if (listener != null) listeners.add(listener);
    }

    public String getHost() { return host; }
    public int getPort() { return port; }
    public void setServerEndpoint(String host, int port) {
        if (host != null && !host.isBlank()) this.host = host.trim();
        if (port > 0 && port <= 65535) this.port = port;
    }

    public String getAccessToken() { return accessToken; }
    public void setSession(String token, Map<String, Object> user) {
        this.accessToken = token != null ? token : "";
        this.currentUser = user != null ? new LinkedHashMap<>(user) : new LinkedHashMap<>();
    }
    public void clearSession() {
        this.accessToken = "";
        this.currentUser = new LinkedHashMap<>();
    }

    public void logoutQuickSync() {
        String tok = this.accessToken;
        if (tok == null || tok.isBlank()) return;
        this.accessToken = "";
        this.currentUser = new LinkedHashMap<>();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 700);
            socket.setSoTimeout(700);
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("cmd", "LOGOUT");
            payload.put("clientId", clientId);
            payload.put("token", tok);
            out.write(mapper.writeValueAsString(payload));
            out.write('\n');
            out.flush();
            in.readLine();
        } catch (Exception ignored) {}
    }
    public Map<String, Object> getCurrentUser() {
        return currentUser;
    }
    public void updateCurrentUser(Map<String, Object> user) {
        if (user != null) this.currentUser = new LinkedHashMap<>(user);
    }

    public TcpResponse probePing(String testHost, int testPort) throws Exception {
        String h = (testHost == null || testHost.isBlank()) ? "127.0.0.1" : testHost.trim();
        if (testPort <= 0 || testPort > 65535) {
            throw new IllegalArgumentException("Cổng TCP phải nằm trong khoảng 1 – 65535");
        }
        return sendTo(h, testPort, "PING", Map.of(), false);
    }

    public TcpResponse send(String cmd, Map<String, Object> params) throws Exception {
        return sendTo(this.host, this.port, cmd, params, true);
    }

    private TcpResponse sendTo(String targetHost, int targetPort, String cmd, Map<String, Object> params, boolean updateTitleEndpoint) throws Exception {
        long startNs = System.nanoTime();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cmd", cmd);
        payload.put("client", "Desktop-TCP-Client/" + targetPort + " (" + clientId + ")");
        payload.put("clientId", clientId);
        if (accessToken != null && !accessToken.isBlank()) {
            payload.put("token", accessToken);
        }
        if (params != null) {
            payload.putAll(params);
        }

        String requestJson = mapper.writeValueAsString(payload);
        String target = targetHost + ":" + targetPort;
        TcpTrace trace = new TcpTrace();
        trace.timestamp = TS_FMT.format(Instant.now());
        trace.target = target;
        trace.cmd = cmd;
        trace.bytesOut = requestJson.getBytes(StandardCharsets.UTF_8).length;

        // Chu trình TCP Socket có nối kết chuẩn Client:
        // 1. socket() -> 2. connect() -> 3. write() -> 4. read() -> 5. close()
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(targetHost, targetPort), 3500);
            socket.setSoTimeout(12000);
            String localIp = socket.getLocalAddress() != null ? socket.getLocalAddress().getHostAddress() : "127.0.0.1";
            if ("0:0:0:0:0:0:0:1".equals(localIp) || "::1".equals(localIp)) localIp = "127.0.0.1";
            String localEp = localIp + ":" + socket.getLocalPort();

            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            out.write(requestJson);
            out.write('\n');
            out.flush();

            String responseLine = in.readLine();
            if (responseLine == null || responseLine.isBlank()) {
                throw new IllegalStateException("Server đóng kết nối mà không trả dữ liệu");
            }
            trace.bytesIn = responseLine.getBytes(StandardCharsets.UTF_8).length;

            Map<String, Object> map = mapper.readValue(responseLine, new TypeReference<>() {});
            TcpResponse res = new TcpResponse();
            res.success = Boolean.TRUE.equals(map.get("success"));
            res.cmd = map.get("cmd") != null ? String.valueOf(map.get("cmd")) : cmd;
            res.errorCode = map.get("errorCode") != null ? String.valueOf(map.get("errorCode")) : "";
            res.message = map.get("message") != null ? String.valueOf(map.get("message")) : "";
            res.transport = map.get("transport") != null ? String.valueOf(map.get("transport")) : ("TCP_" + targetPort);
            res.clientAddr = map.get("clientAddr") != null ? String.valueOf(map.get("clientAddr")) : localEp;
            res.serverTime = map.get("serverTime") != null ? String.valueOf(map.get("serverTime")) : "";
            res.data = map.get("data");
            res.latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);

            if (!"HEARTBEAT".equals(cmd)) {
                if (updateTitleEndpoint) notifyEndpoint(res.clientAddr);
                trace.success = res.success;
                trace.latencyMs = res.latencyMs;
                trace.message = res.message;
                trace.stageFlow = "Socket(" + res.clientAddr + ") → Kết nối(" + target + ") → Gửi("
                        + trace.bytesOut + " B) → Nhận(" + trace.bytesIn + " B) → Đóng";
                notifyTrace(trace);
            }
            return res;
        } catch (Exception ex) {
            if (!"HEARTBEAT".equals(cmd)) {
                trace.success = false;
                trace.latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
                trace.message = friendlySocketError(ex);
                trace.stageFlow = "Socket() → Kết nối(" + target + ") [LỖI: " + trace.message + "]";
                notifyTrace(trace);
            }
            throw ex;
        }
    }

    public static String friendlySocketError(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null) root = root.getCause();
        String m = root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
        String low = m.toLowerCase(Locale.ROOT);
        if (low.contains("connection refused")) return "Không có Server mở cổng này (từ chối kết nối)";
        if (low.contains("timed out") || low.contains("timeout")) return "Hết thời gian chờ phản hồi (sai IP hoặc bị tường lửa)";
        if (low.contains("unreachable")) return "Không thể truy cập địa chỉ IP này";
        if (root instanceof java.net.UnknownHostException) return "Địa chỉ IP / máy chủ không hợp lệ";
        return m;
    }

    public static String packetLabelVi(TcpTrace t) {
        if (t == null || t.cmd == null) return "Gói chuỗi TCP";
        return switch (t.cmd) {
            case "PING", "GET_OVERVIEW" -> "Kiểm tra kết nối";
            case "LOGIN", "REGISTER" -> "Mở phiên kết nối";
            case "LOGOUT" -> "Đóng phiên kết nối";
            default -> t.bytesOut > 4096 ? "Gửi gói file ảnh" : "Gửi gói chuỗi";
        };
    }

    private void notifyTrace(TcpTrace t) {
        for (TraceListener l : listeners) {
            try { l.onTrace(t); } catch (Exception ignored) {}
        }
    }
}
