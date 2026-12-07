package com.mywallet.tcp;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.mywallet.admin.service.ServerMonitorService;
import com.mywallet.modules.users.UserEntity;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Chương trình Server TCP có nối kết thuần túy (java.net.ServerSocket):
 * Chu trình chuẩn: socket() -> bind() -> listen() -> accept() -> read() -> write() -> close().
 */
@Service
public class TcpWalletServer {

    private static final Logger log = LoggerFactory.getLogger(TcpWalletServer.class);
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    public interface TcpMonitorListener {
        void onTcpStage(String stage, String clientAddr, String summary);
        void onTcpSessionCompleted(TcpSessionRecord record);
    }

    public static class TcpSessionRecord {
        public long seq;
        public String timestamp;
        public String clientAddress;
        public String clientLabel;
        public String username;
        public String role;        // ADMIN | USER | GUEST
        public String lane;        // ADMIN | USER | SYSTEM
        public String threadName;  // tcp-admin-N | tcp-user-N
        public String packetType;  // STRING | FILE | SESSION | SYSTEM
        public String command;
        public String logCategory; // AUTH | DATA | ADMIN | SYSTEM
        public String message;
        public String requestPreview;
        public String responsePreview;
        public String requestFull;
        public String responseFull;
        public int bytesIn;
        public int bytesOut;
        public boolean success;
        public long durationMs;
        public String stepsTrace;
    }

    @Value("${app.tcp.port:9090}")
    private int tcpPort;

    public static final int MAX_PACKET_BYTES = 10 * 1024 * 1024; // 10 MB anti-OOM DoS guard

    private final TcpCommandProcessor processor;
    private final ServerMonitorService monitorService;
    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final AtomicLong dispatchThreadSeq = new AtomicLong(1);
    private final AtomicLong adminThreadSeq = new AtomicLong(1);
    private final AtomicLong userThreadSeq = new AtomicLong(1);
    private final ExecutorService dispatchPool = new ThreadPoolExecutor(
            8, 64, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(256),
            r -> {
                Thread t = new Thread(r, "tcp-dispatch-" + dispatchThreadSeq.getAndIncrement());
                t.setDaemon(true);
                return t;
            });
    private final ThreadPoolExecutor adminWorkerPool = new ThreadPoolExecutor(
            4, 32, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(128),
            r -> {
                Thread t = new Thread(r, "tcp-admin-" + adminThreadSeq.getAndIncrement());
                t.setDaemon(true);
                return t;
            });
    private final ThreadPoolExecutor userWorkerPool = new ThreadPoolExecutor(
            8, 64, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(256),
            r -> {
                Thread t = new Thread(r, "tcp-user-" + userThreadSeq.getAndIncrement());
                t.setDaemon(true);
                return t;
            });
    private final AtomicLong rejectedRequests = new AtomicLong(0);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong totalTcpConnections = new AtomicLong(0);
    private final AtomicLong adminRequestCount = new AtomicLong(0);
    private final AtomicLong userRequestCount = new AtomicLong(0);
    private final AtomicLong totalBytesIn = new AtomicLong(0);
    private final AtomicLong totalBytesOut = new AtomicLong(0);
    private final AtomicLong successCount = new AtomicLong(0);
    private final AtomicLong failCount = new AtomicLong(0);
    private final AtomicLong totalLatencyMs = new AtomicLong(0);
    private final java.util.concurrent.atomic.AtomicInteger activeWorkers = new java.util.concurrent.atomic.AtomicInteger(0);
    private final java.util.concurrent.atomic.AtomicInteger adminActiveWorkers = new java.util.concurrent.atomic.AtomicInteger(0);
    private final java.util.concurrent.atomic.AtomicInteger userActiveWorkers = new java.util.concurrent.atomic.AtomicInteger(0);
    private final java.util.concurrent.atomic.AtomicInteger peakWorkers = new java.util.concurrent.atomic.AtomicInteger(0);
    private final AtomicLong sessionSeq = new AtomicLong(1);
    private final Deque<TcpSessionRecord> recentSessions = new ConcurrentLinkedDeque<>();
    private final List<TcpMonitorListener> listeners = new CopyOnWriteArrayList<>();

    // Bảo mật mạng: IP Blacklist + Per-Client Blacklist + Sliding-window Rate Limiter
    private final Set<String> blockedIps = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<String, String> blockedClients = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> rateWindows = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile int rateLimitPerMin = 0; // 0 = tắt giới hạn
    private volatile boolean remoteAdminEnabled = true;

    private volatile ServerSocket serverSocket;
    private Thread acceptThread;

    public TcpWalletServer(TcpCommandProcessor processor, ServerMonitorService monitorService) {
        this.processor = processor;
        this.monitorService = monitorService;
    }

    @PostConstruct
    public void start() {
        if (!running.compareAndSet(false, true)) return;
        acceptThread = new Thread(this::runServerLoop, "mywallet-tcp-server");
        acceptThread.setDaemon(false);
        acceptThread.start();
    }

    public void stopListening() {
        if (!running.compareAndSet(true, false)) return;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (Exception ignored) {}
        notifyStage("SERVER_STOP", "0.0.0.0:" + tcpPort,
                "Đã đóng ServerSocket cổng " + tcpPort + " — tạm dừng tiếp nhận kết nối TCP");
        log.info("[TCP-SERVER] Da tam dung ServerSocket cong {}", tcpPort);
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (Exception ignored) {}
        dispatchPool.shutdownNow();
        adminWorkerPool.shutdownNow();
        userWorkerPool.shutdownNow();
    }

    public void addListener(TcpMonitorListener l) {
        if (l != null) listeners.add(l);
    }

    public int getTcpPort() { return tcpPort; }

    public boolean isListening() {
        return running.get() && serverSocket != null && !serverSocket.isClosed();
    }

    public long getTotalTcpConnections() { return totalTcpConnections.get(); }
    public long getAdminRequestCount() { return adminRequestCount.get(); }
    public long getUserRequestCount() { return userRequestCount.get(); }
    public long getTotalBytesIn() { return totalBytesIn.get(); }
    public long getTotalBytesOut() { return totalBytesOut.get(); }
    public long getSuccessCount() { return successCount.get(); }
    public long getFailCount() { return failCount.get(); }
    public int getActiveWorkers() { return activeWorkers.get(); }
    public int getAdminActiveWorkers() { return adminActiveWorkers.get(); }
    public int getUserActiveWorkers() { return userActiveWorkers.get(); }
    public int getPeakWorkers() { return peakWorkers.get(); }
    public long getAvgLatencyMs() {
        long tot = successCount.get() + failCount.get();
        return tot == 0 ? 0L : Math.round(totalLatencyMs.get() * 1.0 / tot);
    }
    public long getRejectedRequests() { return rejectedRequests.get(); }
    public String getPoolCapacitySummary() {
        return "Admin " + adminWorkerPool.getActiveCount() + "/" + adminWorkerPool.getMaximumPoolSize()
                + " · User " + userWorkerPool.getActiveCount() + "/" + userWorkerPool.getMaximumPoolSize();
    }
    public String exportDbBackupJson() {
        if (processor == null) return "{}";
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(processor.exportFullDbBackup());
        } catch (Exception e) {
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }
    public int getBlockedLoginCount() {
        return processor != null ? processor.getActiveLoginLockCount() : 0;
    }

    private final Map<String, Long> lastDropLogMs = new java.util.concurrent.ConcurrentHashMap<>();

    public static String normalizeIp(String raw) {
        if (raw == null) return "";
        String s = raw.trim().replaceFirst("^/", "");
        if (s.startsWith("[")) {
            int end = s.indexOf(']');
            if (end > 1) s = s.substring(1, end);
        } else {
            long colons = s.chars().filter(ch -> ch == ':').count();
            if (colons == 1) s = s.substring(0, s.indexOf(':'));
        }
        if ("localhost".equalsIgnoreCase(s) || "local".equalsIgnoreCase(s)
                || "::1".equals(s) || "0:0:0:0:0:0:0:1".equals(s)) {
            return "127.0.0.1";
        }
        return s;
    }

    public Set<String> getBlockedIps() { return new TreeSet<>(blockedIps); }
    public boolean isIpBlocked(String ip) {
        String clean = normalizeIp(ip);
        return !clean.isEmpty() && blockedIps.contains(clean);
    }
    public boolean blockIp(String ip) {
        String clean = normalizeIp(ip);
        if (clean.isEmpty() || "unknown".equalsIgnoreCase(clean)) return false;
        if (!blockedIps.add(clean)) return false; // Đã chặn rồi -> không spam log
        int kicked = processor != null ? processor.kickSessionsByIp(clean) : 0;
        String extra = kicked > 0 ? " (đã ngắt " + kicked + " kết nối)" : "";
        notifyStage("SECURITY", clean, "Firewall đã chặn IP " + clean + extra);
        return true;
    }
    public boolean unblockIp(String ip) {
        String clean = normalizeIp(ip);
        if (!clean.isEmpty() && blockedIps.remove(clean)) {
            lastDropLogMs.remove(clean);
            notifyStage("SECURITY", clean, "Firewall đã gỡ chặn IP " + clean);
            return true;
        }
        return false;
    }

    public Map<String, String> getBlockedClients() { return new TreeMap<>(blockedClients); }

    public boolean isClientBlocked(String clientId) {
        if (clientId == null || clientId.isBlank()) return false;
        return blockedClients.containsKey(clientId.trim());
    }

    public boolean blockClient(String clientId, String note) {
        if (clientId == null || clientId.isBlank()) return false;
        String clean = clientId.trim();
        String label = (note != null && !note.isBlank()) ? note.trim() : "";
        if (blockedClients.putIfAbsent(clean, label) != null) return false;
        int kicked = processor != null ? processor.kickSessionsByClientId(clean) : 0;
        String who = label.isEmpty() ? clean : (clean + " (" + label + ")");
        String extra = kicked > 0 ? " · đã ngắt " + kicked + " phiên" : "";
        notifyStage("SECURITY", clean, "Firewall đã chặn riêng Client " + who + extra);
        return true;
    }

    public boolean unblockClient(String clientId) {
        if (clientId == null || clientId.isBlank()) return false;
        String clean = clientId.trim();
        String removed = blockedClients.remove(clean);
        if (removed != null) {
            lastDropLogMs.remove("CID:" + clean);
            notifyStage("SECURITY", clean, "Firewall đã gỡ chặn Client " + clean);
            return true;
        }
        return false;
    }
    public int getRateLimitPerMin() { return rateLimitPerMin; }
    public void setRateLimitPerMin(int limit) {
        int next = Math.max(0, limit);
        if (this.rateLimitPerMin == next) return; // Không đổi -> không spam log
        this.rateLimitPerMin = next;
        notifyStage("SECURITY", "0.0.0.0:" + tcpPort,
                next == 0 ? "Đã tắt giới hạn tốc độ (Rate Limit)" : "Đã bật Rate Limit: " + next + " req/phút/IP");
    }

    public boolean isRemoteAdminEnabled() { return remoteAdminEnabled; }
    public void setRemoteAdminEnabled(boolean enabled) {
        if (this.remoteAdminEnabled == enabled) return;
        this.remoteAdminEnabled = enabled;
        notifyStage("SECURITY", "0.0.0.0:" + tcpPort,
                enabled ? "Đã BẬT Remote Admin TCP (cho phép @admin quản trị từ xa)"
                        : "Đã TẮT Remote Admin TCP (chỉ quản trị trực tiếp trên Server)");
    }

    public List<Map<String, Object>> getServerCategories() {
        return processor != null ? processor.adminGetAllCategories() : List.of();
    }

    public Map<String, Object> createSystemCategoryFromServer(String name, String type, String colorHex) {
        if (processor == null) return Map.of();
        Map<String, Object> created = processor.serverCreateSystemCategory(name, type, colorHex);
        notifyStage("BROADCAST", "CATEGORY", "Admin thêm danh mục hệ thống \"" + created.get("name") + "\" (" + created.get("type") + ")");
        return created;
    }

    public void deleteCategoryFromServer(long categoryId) {
        if (processor == null) return;
        String nm = processor.serverDeleteCategory(categoryId);
        notifyStage("BROADCAST", "CATEGORY", "Admin đã xóa danh mục \"" + nm + "\"");
    }

    public boolean isUserOnline(Long userId) {
        return processor != null && processor.isUserOnline(userId);
    }

    public List<Map<String, Object>> getActiveSessions() {
        return processor != null ? processor.getActiveSessionsSnapshot() : List.of();
    }
    public int getOnlineSessionCount() {
        return processor != null ? processor.getOnlineSessionCount() : 0;
    }
    public String kickUserSession(Long userId) {
        if (processor == null) return null;
        String kicked = processor.kickUserSession(userId);
        if (kicked != null) {
            notifyStage("SECURITY", "@" + kicked, "Đã ngắt kết nối phiên của @" + kicked);
        }
        return kicked;
    }
    public List<Map<String, Object>> getAdminUsers() {
        return processor != null ? processor.adminGetUsers() : List.of();
    }
    public void updateUserFromServer(long userId, String status, String role) {
        if (processor != null) processor.serverUpdateUser(userId, status, role);
    }
    public Map<String, Object> broadcastFromServer(long targetUserId, String title, String content) {
        if (processor == null) return Map.of("sent", 0);
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("userId", targetUserId);
        req.put("title", title);
        req.put("content", content);
        Map<String, Object> res = processor.adminSendNotification(null, req, "127.0.0.1");
        notifyStage("BROADCAST", targetUserId > 0 ? "user#" + targetUserId : "ALL",
                "Đã gửi thông báo \"" + title + "\" tới " + (targetUserId > 0 ? "User #" + targetUserId : "tất cả người dùng"));
        return res;
    }

    public List<TcpSessionRecord> getRecentSessions() {
        return new ArrayList<>(recentSessions);
    }

    public Map<String, Object> getDbSummary() {
        return processor != null ? processor.dbSummary() : Map.of();
    }

    private void runServerLoop() {
        try {
            // 1. socket() + bind() + listen()
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(tcpPort), 50);

            notifyStage("BIND_LISTEN", "0.0.0.0:" + tcpPort,
                    "Mở ServerSocket tại 0.0.0.0:" + tcpPort + " (hàng đợi 50 kết nối) · Sẵn sàng tiếp nhận Client");
            log.info("[TCP-SERVER] socket() -> bind(0.0.0.0:{}) -> listen() SAN SANG!", tcpPort);

            while (running.get() && !serverSocket.isClosed()) {
                // 2. accept() - Cho ket noi TCP tu Client
                Socket clientSocket = serverSocket.accept();
                String remoteIp = normalizeIp(clientSocket.getInetAddress() != null ? clientSocket.getInetAddress().getHostAddress() : "");
                if (blockedIps.contains(remoteIp)) {
                    failCount.incrementAndGet();
                    long now = System.currentTimeMillis();
                    Long prevLog = lastDropLogMs.get(remoteIp);
                    if (prevLog == null || (now - prevLog) >= 5000L) {
                        lastDropLogMs.put(remoteIp, now);
                        notifyStage("SECURITY", remoteIp, "Từ chối kết nối TCP từ IP bị chặn " + remoteIp);
                    }
                    dispatchPool.submit(() -> {
                        try (Socket blockedSock = clientSocket;
                             BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(blockedSock.getOutputStream(), StandardCharsets.UTF_8))) {
                            blockedSock.setSoTimeout(500);
                            bw.write("{\"success\":false,\"errorCode\":\"IP_BLOCKED\",\"message\":\"IP " + remoteIp + " đã bị Server Firewall chặn!\"}\n");
                            bw.flush();
                        } catch (Exception ignored) {}
                    });
                    continue;
                }
                totalTcpConnections.incrementAndGet();
                dispatchPool.submit(() -> dispatchByLane(clientSocket));
            }
        } catch (Exception e) {
            if (running.get()) {
                log.error("[TCP-SERVER] Loi ServerSocket: {}", e.getMessage());
                notifyStage("ERR", "0.0.0.0:" + tcpPort, "Lỗi ServerSocket: " + e.getMessage());
            }
        }
    }

    private boolean isRateLimited(String ip) {
        int limit = rateLimitPerMin;
        if (limit <= 0 || ip == null || ip.isBlank()) return false;
        long now = System.currentTimeMillis();
        if (rateWindows.size() > 2000) {
            rateWindows.entrySet().removeIf(e -> {
                Deque<Long> d = e.getValue();
                while (!d.isEmpty() && (now - d.peekFirst()) > 60_000L) d.pollFirst();
                return d.isEmpty();
            });
        }
        Deque<Long> q = rateWindows.computeIfAbsent(ip, k -> new ConcurrentLinkedDeque<>());
        while (!q.isEmpty() && (now - q.peekFirst()) > 60_000L) {
            q.pollFirst();
        }
        if (q.size() >= limit) return true;
        q.addLast(now);
        return false;
    }

    static String readLineBounded(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream(256);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b == '\r') continue;
            buf.write(b);
            if (buf.size() > maxBytes) {
                throw new PayloadTooLargeException("Gói tin vượt quá giới hạn " + (maxBytes / (1024 * 1024)) + " MB");
            }
        }
        if (b == -1 && buf.size() == 0) return null;
        return buf.toString(StandardCharsets.UTF_8);
    }

    static final class PayloadTooLargeException extends IOException {
        PayloadTooLargeException(String msg) { super(msg); }
    }

    public static String classifyCommand(String cmd) {
        if (cmd == null) return "SYSTEM";
        if (cmd.startsWith("ADMIN_")) return "ADMIN";
        return switch (cmd) {
            case "LOGIN", "REGISTER", "LOGOUT", "CHANGE_PASSWORD" -> "AUTH";
            case "PING", "GET_OVERVIEW", "HEARTBEAT" -> "SYSTEM";
            default -> "DATA";
        };
    }

    public static String classifyLane(String cmd, String role) {
        if ("ADMIN".equalsIgnoreCase(role) || (cmd != null && cmd.startsWith("ADMIN_"))) {
            return "ADMIN";
        }
        if ("PING".equals(cmd) || "GET_OVERVIEW".equals(cmd) || "HEARTBEAT".equals(cmd)) {
            return "SYSTEM";
        }
        return "USER";
    }

    private void dispatchByLane(Socket clientSocket) {
        long startNs = System.nanoTime();
        String clientAddr = clientSocket.getRemoteSocketAddress() != null
                ? clientSocket.getRemoteSocketAddress().toString().replaceFirst("^/", "")
                : "unknown";
        try {
            clientSocket.setSoTimeout(15000);
            String rawLine = readLineBounded(clientSocket.getInputStream(), MAX_PACKET_BYTES);
            if (rawLine != null && !rawLine.isEmpty() && rawLine.charAt(0) == '\uFEFF') {
                rawLine = rawLine.substring(1);
            }
            if (rawLine == null || rawLine.isBlank()) {
                try { clientSocket.close(); } catch (Exception ignored) {}
                return;
            }
            String peekCmd = "UNKNOWN";
            String peekRole = null;
            String peekClientId = "";
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> peek = mapper.readValue(rawLine, Map.class);
                if (peek.get("cmd") != null) peekCmd = String.valueOf(peek.get("cmd")).trim().toUpperCase(Locale.ROOT);
                if (peek.get("clientId") != null) peekClientId = String.valueOf(peek.get("clientId")).trim();
                if (processor != null && peek.get("token") != null) {
                    peekRole = processor.peekRoleByToken(String.valueOf(peek.get("token")));
                }
            } catch (Exception ignored) {}

            if (!peekClientId.isEmpty() && blockedClients.containsKey(peekClientId)) {
                if ("HEARTBEAT".equals(peekCmd)) {
                    totalTcpConnections.decrementAndGet();
                } else {
                    failCount.incrementAndGet();
                }
                long now = System.currentTimeMillis();
                String dropKey = "CID:" + peekClientId;
                Long prevLog = lastDropLogMs.get(dropKey);
                if (prevLog == null || (now - prevLog) >= 5000L) {
                    lastDropLogMs.put(dropKey, now);
                    notifyStage("SECURITY", peekClientId, "Từ chối kết nối TCP từ Client bị chặn " + peekClientId + " (" + clientAddr + ")");
                }
                try (Socket blockedSock = clientSocket;
                     BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(blockedSock.getOutputStream(), StandardCharsets.UTF_8))) {
                    blockedSock.setSoTimeout(500);
                    bw.write("{\"success\":false,\"errorCode\":\"CLIENT_BLOCKED\",\"message\":\"" + peekClientId + " đã bị Server chặn kết nối!\"}\n");
                    bw.flush();
                } catch (Exception ignored) {}
                return;
            }

            boolean adminLane = "ADMIN".equals(classifyLane(peekCmd, peekRole));
            final String lineFinal = rawLine;
            final String initLane = adminLane ? "ADMIN" : ("PING".equals(peekCmd) || "GET_OVERVIEW".equals(peekCmd) ? "SYSTEM" : "USER");
            ExecutorService pool = adminLane ? adminWorkerPool : userWorkerPool;
            java.util.concurrent.atomic.AtomicInteger laneCounter = adminLane ? adminActiveWorkers : userActiveWorkers;
            try {
                pool.submit(() -> {
                    int nowActive = activeWorkers.incrementAndGet();
                    laneCounter.incrementAndGet();
                    peakWorkers.accumulateAndGet(nowActive, Math::max);
                    try {
                        handleTcpClient(clientSocket, lineFinal, startNs, clientAddr, initLane);
                    } finally {
                        laneCounter.decrementAndGet();
                        activeWorkers.decrementAndGet();
                    }
                });
            } catch (RejectedExecutionException rex) {
                rejectedRequests.incrementAndGet();
                failCount.incrementAndGet();
                notifyStage("SECURITY", clientAddr, "[" + initLane + "] Quá tải hàng đợi worker pool, từ chối " + clientAddr);
                try (Socket s = clientSocket;
                     BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
                    bw.write("{\"success\":false,\"errorCode\":\"SERVER_BUSY\",\"message\":\"Server đang quá tải luồng xử lý, vui lòng thử lại.\"}\n");
                    bw.flush();
                } catch (Exception ignored) {}
            }
        } catch (PayloadTooLargeException pex) {
            failCount.incrementAndGet();
            notifyStage("SECURITY", clientAddr, "Từ chối gói tin quá lớn (>10MB) từ " + clientAddr);
            try (Socket s = clientSocket;
                 BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
                bw.write("{\"success\":false,\"errorCode\":\"PAYLOAD_TOO_LARGE\",\"message\":\"" + pex.getMessage() + "\"}\n");
                bw.flush();
            } catch (Exception ignored) {}
        } catch (Exception ex) {
            try { clientSocket.close(); } catch (Exception ignored) {}
            long seq = sessionSeq.getAndIncrement();
            notifyStage("ERR", clientAddr, "[SYS] #" + seq + "  socket()  !! Lỗi đọc phiên " + clientAddr + ": " + ex.getMessage());
        }
    }

    public static String detectPacketType(String cmd, String rawLine) {
        if (cmd != null) {
            if ("LOGIN".equals(cmd) || "REGISTER".equals(cmd) || "LOGOUT".equals(cmd) || "CHANGE_PASSWORD".equals(cmd)) {
                return "SESSION";
            }
            if ("PING".equals(cmd) || "GET_OVERVIEW".equals(cmd) || "HEARTBEAT".equals(cmd)) {
                return "SYSTEM";
            }
        }
        if (rawLine != null && (rawLine.length() > 4096
                || rawLine.contains("\"photoUri\"") || rawLine.contains("\"avatarUrl\"")
                || rawLine.contains("\"imageBase64\"") || rawLine.contains("\"photoBase64\"")
                || rawLine.contains("\"avatarBase64\"") || rawLine.contains("data:image/"))) {
            return "FILE";
        }
        return "STRING";
    }

    private void handleTcpClient(Socket clientSocket, String rawLine, long startNs, String clientAddr, String initialLane) {
        String threadName = Thread.currentThread().getName();
        String username = "guest";
        String role = "GUEST";
        Long userId = null;
        String avatarUrl = null;
        String cmd = "UNKNOWN";
        String clientLabel = "Desktop-TCP-Client/" + tcpPort;
        String laneTag = "[" + initialLane + "] ";
        boolean ok = false;
        String respJson = "";
        String resultMsg = "";
        boolean silentHeartbeat = false;
        long currentSeq = 0;

        try (Socket sock = clientSocket;
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8))) {

            // 3. read() - Phan tich du lieu Client gui len tren dung luong (tcp-admin / tcp-user)
            @SuppressWarnings("unchecked")
            Map<String, Object> req = mapper.readValue(rawLine, Map.class);
            cmd = req.get("cmd") != null ? String.valueOf(req.get("cmd")).trim().toUpperCase(Locale.ROOT) : "PING";
            if (req.get("client") != null && !str(req.get("client")).isBlank()) {
                clientLabel = str(req.get("client")).trim();
            }
            silentHeartbeat = "HEARTBEAT".equals(cmd);
            String pktKind = detectPacketType(cmd, rawLine);
            String pktVi = switch (pktKind) {
                case "FILE" -> "gói file ảnh";
                case "SESSION" -> "gói xác thực phiên";
                case "SYSTEM" -> "gói kiểm tra kết nối";
                default -> "gói chuỗi";
            };
            if (silentHeartbeat) {
                totalTcpConnections.decrementAndGet();
            } else {
                int inBytes = rawLine.getBytes(StandardCharsets.UTF_8).length;
                currentSeq = sessionSeq.getAndIncrement();
                notifyStage("ACCEPT", clientAddr, laneTag + "#" + currentSeq + "  Chấp nhận kết nối từ " + clientAddr + " → :" + tcpPort + " (" + threadName + ")");
                notifyStage("READ", clientAddr, laneTag + "#" + currentSeq + "  Nhận " + pktVi + " (" + inBytes + " byte) từ " + clientAddr);
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("cmd", cmd);
            response.put("transport", "TCP_SOCKET_" + tcpPort);
            response.put("clientAddr", clientAddr);
            response.put("serverTime", TS_FMT.format(Instant.now()));

            try {
                Object data;
                String msg;
                String clientIpOnly = clientAddr.contains(":") ? clientAddr.substring(0, clientAddr.lastIndexOf(':')) : clientAddr;
                if (!silentHeartbeat && isRateLimited(clientIpOnly)) {
                    throw new IllegalArgumentException("RATE_LIMITED|Vượt quá giới hạn " + rateLimitPerMin + " request/phút từ IP " + clientIpOnly);
                }
                if (cmd.startsWith("ADMIN_") && !remoteAdminEnabled) {
                    throw new IllegalArgumentException("REMOTE_ADMIN_DISABLED|Quản trị từ xa qua TCP đã bị tắt trên máy chủ Server!");
                }
                switch (cmd) {
                    case "PING" -> {
                        data = processor.dbSummary();
                        msg = "PONG · Server TCP (port " + tcpPort + ") & MySQL hoat dong on dinh";
                    }
                    case "REGISTER" -> {
                        data = processor.processRegister(req, clientAddr);
                        if (data instanceof Map<?, ?> p && p.get("user") instanceof Map<?, ?> u) {
                            username = str(u.get("username"));
                            role = str(u.get("role"));
                            avatarUrl = u.get("avatarUrl") != null ? str(u.get("avatarUrl")) : null;
                            if (u.get("id") instanceof Number n) userId = n.longValue();
                        }
                        msg = "Dang ky tai khoan qua TCP Socket thanh cong";
                    }
                    case "HEARTBEAT" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")), clientAddr, str(req.get("clientId")));
                        userId = u.getId();
                        username = u.getUsername();
                        data = Map.of("active", true);
                        msg = "OK";
                    }
                    case "LOGOUT" -> {
                        String tok = str(req.get("token"));
                        String pr = processor.peekRoleByToken(tok);
                        if (pr != null) role = pr;
                        username = processor.processLogout(tok);
                        data = Map.of("loggedOut", true);
                        msg = "Đã đăng xuất tài khoản @" + username;
                    }
                    case "LOGIN" -> {
                        boolean forced = Boolean.TRUE.equals(req.get("force"));
                        data = processor.processLogin(req, clientAddr);
                        if (data instanceof Map<?, ?> p && p.get("user") instanceof Map<?, ?> u) {
                            Object un = u.get("username");
                            Object rl = u.get("role");
                            Object av = u.get("avatarUrl");
                            Object uidObj = u.get("id");
                            if (un != null) username = String.valueOf(un);
                            if (rl != null) role = String.valueOf(rl);
                            if (av != null) avatarUrl = String.valueOf(av);
                            if (uidObj instanceof Number n) userId = n.longValue();
                            monitorService.registerUserAvatar(username, avatarUrl);
                        }
                        msg = forced
                                ? "Đăng nhập thành công (đã thu hồi phiên thiết bị cũ)"
                                : "Đăng nhập qua TCP Socket thành công";
                    }
                    case "GET_OVERVIEW" -> {
                        data = processor.dbSummary();
                        msg = "Thong ke MySQL qua TCP Socket";
                    }
                    case "GET_DASHBOARD" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getDashboard(u);
                        msg = "Tai tong quan tai chinh tu MySQL qua TCP";
                    }
                    case "UPDATE_PROFILE" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole();
                        data = processor.updateProfile(u, req);
                        avatarUrl = u.getAvatarUrl();
                        msg = "Cap nhat ho so & anh dai dien qua TCP thanh cong";
                    }
                    case "CHANGE_PASSWORD" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.changePassword(u, req);
                        msg = "Doi mat khau qua TCP thanh cong";
                    }
                    case "GET_WALLETS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getWallets(u);
                        msg = "Tai danh sach vi tu MySQL qua TCP";
                    }
                    case "CREATE_WALLET" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.createWallet(u, req);
                        msg = "Tao vi moi qua TCP thanh cong";
                    }
                    case "UPDATE_WALLET" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.updateWallet(u, req);
                        msg = "Cap nhat vi qua TCP thanh cong";
                    }
                    case "DELETE_WALLET" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.deleteWallet(u, req);
                        msg = "Xoa vi qua TCP thanh cong";
                    }
                    case "TRANSFER" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.transferWallets(u, req);
                        msg = "Chuyen tien qua TCP Socket thanh cong";
                    }
                    case "GET_TRANSACTIONS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getTransactions(u);
                        msg = "Tai danh sach giao dich tu MySQL qua TCP";
                    }
                    case "ADD_TRANSACTION", "SYNC_TRANSACTIONS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.addOrSyncTransactions(u, req);
                        msg = "Luu giao dich vao MySQL qua TCP thanh cong";
                    }
                    case "UPDATE_TRANSACTION" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.updateTransaction(u, req);
                        msg = "Cap nhat giao dich qua TCP thanh cong";
                    }
                    case "DELETE_TRANSACTION" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.deleteTransaction(u, req);
                        msg = "Xoa giao dich qua TCP thanh cong";
                    }
                    case "GET_CATEGORIES" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getCategories(u);
                        msg = "Tai danh muc tu MySQL qua TCP";
                    }
                    case "CREATE_CATEGORY" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        boolean sys = Boolean.TRUE.equals(req.get("system")) && "ADMIN".equalsIgnoreCase(u.getRole());
                        data = processor.createCategory(u, req, sys);
                        msg = "Tao danh muc qua TCP thanh cong";
                    }
                    case "DELETE_CATEGORY" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.deleteCategory(u, req);
                        msg = "Xoa danh muc qua TCP thanh cong";
                    }
                    case "GET_BUDGETS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getBudgets(u);
                        msg = "Tai ngan sach tu MySQL qua TCP";
                    }
                    case "SET_BUDGET" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.setBudget(u, req);
                        msg = "Luu han muc ngan sach qua TCP thanh cong";
                    }
                    case "DELETE_BUDGET" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.deleteBudget(u, req);
                        msg = "Xoa ngan sach qua TCP thanh cong";
                    }
                    case "GET_NOTIFICATIONS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getNotifications(u);
                        msg = "Tai thong bao tu MySQL qua TCP";
                    }
                    case "MARK_NOTIFICATION_READ" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.markNotificationRead(u, req);
                        msg = "Da danh dau da doc thong bao";
                    }
                    case "SEND_REVIEW" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.sendReview(u, req);
                        msg = "Gui danh gia qua TCP thanh cong";
                    }
                    case "GET_CURRENCIES" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getEnabledCurrencies();
                        msg = "Tai danh sach tien te qua TCP";
                    }
                    case "GET_REVIEWS" -> {
                        UserEntity u = processor.authenticateToken(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.getReviews(u);
                        msg = "Tai danh gia qua TCP";
                    }
                    case "ADMIN_OVERVIEW" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminOverview(this);
                        msg = "Tai trang thai Server & Ket noi TCP";
                    }
                    case "ADMIN_USERS" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminGetUsers();
                        msg = "Tai danh sach nguoi dung tu MySQL";
                    }
                    case "ADMIN_UPDATE_USER" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminUpdateUser(u, req, clientAddr);
                        msg = "Cap nhat tai khoan nguoi dung thanh cong";
                    }
                    case "ADMIN_DELETE_USER" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminDeleteUser(u, req, clientAddr);
                        msg = "Xoa tai khoan nguoi dung thanh cong";
                    }
                    case "ADMIN_SEND_NOTIFY" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminSendNotification(u, req, clientAddr);
                        msg = "Da gui thong bao qua TCP thanh cong";
                    }
                    case "ADMIN_CATEGORIES" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminGetAllCategories();
                        msg = "Tai toan bo danh muc he thong";
                    }
                    case "ADMIN_SAVE_CATEGORY" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminSaveCategory(u, req, clientAddr);
                        msg = "Luu danh muc thanh cong qua TCP";
                    }
                    case "ADMIN_CURRENCIES" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminGetCurrencies();
                        msg = "Tai danh sach tien te qua TCP";
                    }
                    case "ADMIN_SAVE_CURRENCY" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminSaveCurrency(u, req, clientAddr);
                        msg = "Cap nhat tien te thanh cong qua TCP";
                    }
                    case "ADMIN_FEEDBACKS" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminGetFeedbacks();
                        msg = "Tai danh sach phan hoi qua TCP";
                    }
                    case "ADMIN_UPDATE_FEEDBACK" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminUpdateFeedback(u, req, clientAddr);
                        msg = "Cap nhat & tra loi phan hoi qua TCP";
                    }
                    case "ADMIN_SYSTEM_OVERVIEW" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminSystemOverview(this);
                        msg = "Tai nhat ky & cau hinh he thong qua TCP";
                    }
                    case "ADMIN_UPDATE_SETTING" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminUpdateSetting(u, req, this, clientAddr);
                        msg = "Cap nhat cau hinh he thong qua TCP";
                    }
                    case "ADMIN_USER_ACTIVITIES" -> {
                        UserEntity u = processor.requireAdmin(str(req.get("token")));
                        userId = u.getId(); username = u.getUsername(); role = u.getRole(); avatarUrl = u.getAvatarUrl();
                        data = processor.adminGetUserActivities(req);
                        msg = "Tai nhat ky hoat dong nguoi dung qua TCP";
                    }
                    default -> throw new IllegalArgumentException("Lenh TCP khong ho tro: " + cmd);
                }

                ok = true;
                resultMsg = msg;
                if (!silentHeartbeat && userId != null && processor != null) {
                    processor.updateSessionAddr(userId, clientAddr);
                }
                if (!silentHeartbeat && processor != null) {
                    processor.recordUserActivityAfterCommand(userId, username, role, cmd, req, pktKind, clientAddr);
                }
                response.put("success", true);
                response.put("message", msg);
                response.put("data", data);
            } catch (Exception bizEx) {
                ok = false;
                String rawErr = bizEx.getMessage() != null ? bizEx.getMessage() : "Lỗi xử lý TCP";
                int sep = rawErr.indexOf('|');
                if (sep > 0 && sep < 24 && rawErr.substring(0, sep).matches("[A-Z_]+")) {
                    response.put("errorCode", rawErr.substring(0, sep));
                    resultMsg = rawErr.substring(sep + 1);
                } else {
                    resultMsg = rawErr;
                }
                response.put("success", false);
                response.put("message", resultMsg);
                String resolvedLane = classifyLane(cmd, role);
                laneTag = "[" + resolvedLane + "] ";
                if (!silentHeartbeat) {
                    notifyStage("ERR", clientAddr, laneTag + "#" + currentSeq + "  Từ chối gói tin từ " + clientAddr + " — " + resultMsg);
                }
            }

            String finalLane = classifyLane(cmd, role);
            laneTag = "[" + finalLane + "] ";

            // 4. write() - Gui ket qua tu Server ve Client qua TCP OutputStream
            respJson = mapper.writeValueAsString(response);
            out.write(respJson);
            out.write('\n');
            out.flush();
            if (!silentHeartbeat) {
                int outBytes = respJson.getBytes(StandardCharsets.UTF_8).length;
                String userTag = "guest".equals(username) ? "Khách" : "@" + username;
                notifyStage("WRITE", clientAddr, laneTag + "#" + currentSeq + "  Trả kết quả " + (ok ? "THÀNH CÔNG" : "TỪ CHỐI") + " (" + outBytes + " byte) về " + clientAddr + " · " + userTag);
            }

        } catch (Exception ex) {
            resultMsg = ex.getMessage() != null ? ex.getMessage() : "Lỗi socket";
            if (!silentHeartbeat) {
                if (currentSeq == 0) currentSeq = sessionSeq.getAndIncrement();
                notifyStage("ERR", clientAddr, laneTag + "#" + currentSeq + "  Lỗi đường truyền socket " + clientAddr + " — " + resultMsg);
                log.warn("[TCP #{}][{}|{}] LOI | {} | {}", currentSeq, initialLane, threadName, clientAddr, resultMsg);
            }
        } finally {
            if (silentHeartbeat || currentSeq == 0) {
                return;
            }
            String recLane = classifyLane(cmd, role);
            if ("ADMIN".equals(recLane)) adminRequestCount.incrementAndGet();
            else if ("USER".equals(recLane)) userRequestCount.incrementAndGet();
            // 5. close() - Dong socket ket noi sau khi hoan tat
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            notifyStage("CLOSE", clientAddr, "[" + recLane + "] #" + currentSeq + "  Đóng kết nối socket " + clientAddr + " (tổng " + latencyMs + " ms)");

            int bIn = rawLine != null ? rawLine.getBytes(StandardCharsets.UTF_8).length : 0;
            int bOut = respJson != null ? respJson.getBytes(StandardCharsets.UTF_8).length : 0;
            totalBytesIn.addAndGet(bIn);
            totalBytesOut.addAndGet(bOut);
            totalLatencyMs.addAndGet(latencyMs);
            if (ok) successCount.incrementAndGet();
            else failCount.incrementAndGet();

            TcpSessionRecord rec = new TcpSessionRecord();
            rec.seq = currentSeq;
            rec.timestamp = TS_FMT.format(Instant.now());
            rec.clientAddress = clientAddr;
            rec.clientLabel = clientLabel;
            rec.username = username;
            rec.role = role;
            rec.lane = recLane;
            rec.threadName = threadName;
            rec.packetType = detectPacketType(cmd, rawLine);
            rec.command = cmd;
            rec.logCategory = classifyCommand(cmd);
            rec.message = resultMsg;
            rec.bytesIn = bIn;
            rec.bytesOut = bOut;
            rec.requestPreview = sanitizePreview(rawLine, 140);
            rec.responsePreview = sanitizePreview(respJson, 140);
            rec.requestFull = sanitizePreview(rawLine, 4000);
            rec.responseFull = sanitizePreview(respJson, 4000);
            rec.success = ok;
            rec.durationMs = latencyMs;
            rec.stepsTrace = "[" + recLane + " · " + threadName + "] Chấp nhận → Nhận gói (" + bIn + " B) → Xử lý → Trả kết quả (" + bOut + " B) → Đóng [" + latencyMs + " ms]";

            log.info("[TCP #{}][{}|{}] {} | {} | {} | {}B -> {}B | {}ms",
                    currentSeq, recLane, threadName, ok ? "THANH CONG" : "TU CHOI",
                    rec.packetType, clientAddr, bIn, bOut, latencyMs);

            recentSessions.addFirst(rec);
            while (recentSessions.size() > 150) {
                recentSessions.pollLast();
            }
            for (TcpMonitorListener l : listeners) {
                try { l.onTcpSessionCompleted(rec); } catch (Exception ignored) {}
            }

            monitorService.recordRequest(
                    userId,
                    username,
                    role,
                    avatarUrl,
                    clientAddr.split(":")[0],
                    clientLabel,
                    "TCP",
                    "CMD:" + cmd.toUpperCase(Locale.ROOT),
                    ok ? 200 : 400,
                    latencyMs,
                    true
            );
        }
    }

    private void notifyStage(String stage, String addr, String summary) {
        for (TcpMonitorListener l : listeners) {
            try { l.onTcpStage(stage, addr, summary); } catch (Exception ignored) {}
        }
    }

    private String sanitizePreview(String raw, int max) {
        if (raw == null || raw.isBlank()) return "";
        String cleaned = raw
                .replaceAll("\"(password|oldPassword|newPassword|token|accessToken|refreshToken)\"\\s*:\\s*\"[^\"]*\"", "\"$1\":\"***\"")
                .replaceAll("\"(avatarUrl|photoUri)\"\\s*:\\s*\"data:[^\"]*\"", "\"$1\":\"<image>\"");
        return shorten(cleaned, max);
    }

    private String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max - 3) + "..." : s;
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
