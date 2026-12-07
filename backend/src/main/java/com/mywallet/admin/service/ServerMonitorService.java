package com.mywallet.admin.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import jakarta.annotation.PostConstruct;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thu thập nhật ký Server theo thời gian thực (Logback + kết nối TCP Socket)
 * và theo dõi trạng thái các phiên Client–Server đang hoạt động.
 */
@Service
public class ServerMonitorService {

    private static final int MAX_LOG_LINES = 400;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final Instant serverStartedAt = Instant.now();
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong logSeq = new AtomicLong(1);
    private final Deque<LogEntry> logBuffer = new ConcurrentLinkedDeque<>();
    private final Map<String, ClientConnection> connections = new ConcurrentHashMap<>();
    private final Map<String, String> avatarByUsername = new ConcurrentHashMap<>();

    public static class LogEntry {
        public long seq;
        public String timestamp;
        public String level;
        public String source;
        public String message;
        public String kind;          // TCP or SYS
        public String method;        // TCP
        public String path;
        public Integer tcpStatus;
        public Long latencyMs;
        public String username;
        public String avatarUrl;
        public String clientIp;
        public String clientType;
        public String clientGroup;   // APP, WEB, SYSTEM
        public String logCategory;   // ACCESS, ACTION, SYSTEM
        public String actionLabel;   // Human-friendly Vietnamese label
    }

    public static class ClientConnection {
        public String connectionId;
        public Long userId;
        public String username;
        public String avatarUrl;
        public String role;
        public String clientIp;
        public String clientType;
        public String userAgent;
        public String lastEndpoint;
        public int lastStatus;
        public long lastLatencyMs;
        public long requestCount;
        public String connectedAt;
        public String lastSeenAt;
        public long lastSeenEpochMs;
        public String state;
        public long idleSeconds;
    }

    @PostConstruct
    public void attachLogbackAppender() {
        try {
            if (LoggerFactory.getILoggerFactory() instanceof LoggerContext context) {
                Logger rootLogger = context.getLogger(Logger.ROOT_LOGGER_NAME);
                AppenderBase<ILoggingEvent> appender = new AppenderBase<>() {
                    @Override
                    protected void append(ILoggingEvent event) {
                        LogEntry entry = new LogEntry();
                        entry.seq = logSeq.getAndIncrement();
                        entry.timestamp = TIME_FMT.format(Instant.ofEpochMilli(event.getTimeStamp()));
                        entry.level = event.getLevel().toString();
                        entry.kind = "SYS";
                        entry.clientGroup = "SYSTEM";
                        entry.logCategory = "SYSTEM";
                        String loggerName = event.getLoggerName();
                        int lastDot = loggerName.lastIndexOf('.');
                        entry.source = lastDot > 0 ? loggerName.substring(lastDot + 1) : loggerName;
                        entry.message = sanitizeSystemMessage(event.getFormattedMessage());
                        entry.actionLabel = entry.message;
                        addLog(entry);
                    }
                };
                appender.setName("ADMIN_RING_BUFFER");
                appender.setContext(context);
                appender.start();
                rootLogger.addAppender(appender);
            }
        } catch (Exception ignored) {
        }
    }

    private void addLog(LogEntry entry) {
        logBuffer.addFirst(entry);
        while (logBuffer.size() > MAX_LOG_LINES) {
            logBuffer.pollLast();
        }
    }

    public void registerUserAvatar(String username, String avatarUrl) {
        if (username == null || username.isBlank()) return;
        String key = username.trim().toLowerCase(Locale.ROOT);
        if (avatarUrl != null && !avatarUrl.isBlank()) {
            avatarByUsername.put(key, avatarUrl);
            for (ClientConnection c : connections.values()) {
                if (username.equalsIgnoreCase(c.username)) {
                    c.avatarUrl = avatarUrl;
                }
            }
            for (LogEntry e : logBuffer) {
                if (username.equalsIgnoreCase(e.username)) {
                    e.avatarUrl = avatarUrl;
                }
            }
        }
    }

    public String getCachedAvatar(String username) {
        if (username == null || username.isBlank()) return null;
        return avatarByUsername.get(username.trim().toLowerCase(Locale.ROOT));
    }

    public void recordRequest(Long userId,
                              String username,
                              String role,
                              String avatarUrl,
                              String clientIp,
                              String userAgent,
                              String method,
                              String path,
                              int status,
                              long latencyMs,
                              boolean logTcpLine) {
        totalRequests.incrementAndGet();
        long nowMs = System.currentTimeMillis();
        Instant now = Instant.ofEpochMilli(nowMs);
        String cleanUser = (username != null && !username.isBlank()) ? username : "guest";
        String cleanRole = (role != null && !role.isBlank()) ? role : "GUEST";
        String cleanIp = (clientIp != null && !clientIp.isBlank()) ? clientIp : "unknown";
        String resolvedAvatar = (avatarUrl != null && !avatarUrl.isBlank())
                ? avatarUrl
                : getCachedAvatar(cleanUser);
        if (resolvedAvatar != null && !resolvedAvatar.isBlank() && !"guest".equalsIgnoreCase(cleanUser)) {
            avatarByUsername.put(cleanUser.toLowerCase(Locale.ROOT), resolvedAvatar);
        }
        String clientType = classifyClientType(userAgent, path);
        String connKey = cleanUser + "|" + cleanIp + "|" + clientType;

        final String finalAvatar = resolvedAvatar;
        connections.compute(connKey, (k, existing) -> {
            ClientConnection c = existing != null ? existing : new ClientConnection();
            if (existing == null) {
                c.connectionId = shortId(connKey);
                c.connectedAt = TIME_FMT.format(now);
                c.requestCount = 0;
            }
            c.userId = userId;
            c.username = cleanUser;
            c.avatarUrl = finalAvatar;
            c.role = cleanRole;
            c.clientIp = cleanIp;
            c.clientType = clientType;
            c.userAgent = shortenAgent(userAgent);
            c.lastEndpoint = method + " " + path;
            c.lastStatus = status;
            c.lastLatencyMs = latencyMs;
            c.requestCount += 1;
            c.lastSeenAt = TIME_FMT.format(now);
            c.lastSeenEpochMs = nowMs;
            c.state = "ONLINE";
            c.idleSeconds = 0;
            return c;
        });

        if (logTcpLine) {
            LogEntry entry = new LogEntry();
            entry.seq = logSeq.getAndIncrement();
            entry.timestamp = TIME_FMT.format(now);
            entry.level = status >= 500 ? "ERROR" : (status >= 400 ? "WARN" : "TCP");
            entry.kind = "TCP";
            entry.method = method;
            entry.path = path;
            entry.tcpStatus = status;
            entry.latencyMs = latencyMs;
            entry.username = cleanUser;
            entry.avatarUrl = finalAvatar;
            entry.clientIp = cleanIp;
            entry.clientType = clientType;
            entry.clientGroup = resolveClientGroup(clientType);
            entry.logCategory = resolveLogCategory(method, path, status);
            entry.actionLabel = resolveActionLabel(method, path, status);
            entry.source = "@" + cleanUser + " (" + clientType + ")";
            entry.message = entry.actionLabel + " · " + (status < 400 ? "Thành công" : "Bị từ chối") + " (" + latencyMs + "ms)";
            addLog(entry);
        }
    }

    public List<ClientConnection> getConnectionsSnapshot() {
        long nowMs = System.currentTimeMillis();
        List<ClientConnection> out = new ArrayList<>();
        for (ClientConnection c : connections.values()) {
            ClientConnection copy = new ClientConnection();
            copy.connectionId = c.connectionId;
            copy.userId = c.userId;
            copy.username = c.username;
            copy.avatarUrl = (c.avatarUrl != null && !c.avatarUrl.isBlank()) ? c.avatarUrl : getCachedAvatar(c.username);
            copy.role = c.role;
            copy.clientIp = c.clientIp;
            copy.clientType = c.clientType;
            copy.userAgent = c.userAgent;
            copy.lastEndpoint = c.lastEndpoint;
            copy.lastStatus = c.lastStatus;
            copy.lastLatencyMs = c.lastLatencyMs;
            copy.requestCount = c.requestCount;
            copy.connectedAt = c.connectedAt;
            copy.lastSeenAt = c.lastSeenAt;
            copy.lastSeenEpochMs = c.lastSeenEpochMs;
            long idleSec = Math.max(0, (nowMs - c.lastSeenEpochMs) / 1000L);
            copy.idleSeconds = idleSec;
            copy.state = idleSec <= 120 ? "ONLINE" : (idleSec <= 900 ? "IDLE" : "OFFLINE");
            out.add(copy);
        }
        out.sort((a, b) -> Long.compare(b.lastSeenEpochMs, a.lastSeenEpochMs));
        return out;
    }

    public boolean removeConnectionById(String connectionId) {
        if (connectionId == null) return false;
        return connections.entrySet().removeIf(e -> connectionId.equals(e.getValue().connectionId));
    }

    public void removeConnectionsByUserId(Long userId) {
        if (userId == null) return;
        connections.entrySet().removeIf(e -> userId.equals(e.getValue().userId));
    }

    public Optional<ClientConnection> findByConnectionId(String connectionId) {
        if (connectionId == null) return Optional.empty();
        return connections.values().stream()
                .filter(c -> connectionId.equals(c.connectionId))
                .findFirst();
    }

    public List<LogEntry> getLogs(String levelFilter, String query) {
        String lvl = (levelFilter != null && !levelFilter.isBlank()) ? levelFilter.trim().toUpperCase(Locale.ROOT) : "ALL";
        String q = (query != null) ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<LogEntry> out = new ArrayList<>();
        for (LogEntry e : logBuffer) {
            if ((e.avatarUrl == null || e.avatarUrl.isBlank()) && e.username != null && !"guest".equalsIgnoreCase(e.username)) {
                e.avatarUrl = getCachedAvatar(e.username);
            }
            if (!"ALL".equals(lvl) && !lvl.equalsIgnoreCase(e.level)) {
                continue;
            }
            if (!q.isEmpty()) {
                String hay = (e.source + " " + e.actionLabel + " " + e.username + " " + e.message + " " + e.level).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            out.add(e);
            if (out.size() >= 250) break;
        }
        return out;
    }

    public void clearLogs() {
        logBuffer.clear();
    }

    public Instant getServerStartedAt() {
        return serverStartedAt;
    }

    public long getTotalRequests() {
        return totalRequests.get();
    }

    private String classifyClientType(String ua, String path) {
        if (ua == null) return "Ứng dụng khác";
        String lower = ua.toLowerCase(Locale.ROOT);
        if (lower.contains("desktop-tcp")) {
            return "Desktop Client (TCP)";
        }
        return "Ứng dụng TCP Client";
    }

    private String resolveClientGroup(String clientType) {
        return "APP";
    }

    private String resolveLogCategory(String method, String path, int status) {
        String p = path != null ? path.toUpperCase(Locale.ROOT) : "";
        if (p.contains("TRANSFER") || p.contains("ADD_TRANSACTION") || p.contains("SYNC_TRANSACTIONS")) {
            return "ACTION";
        }
        return "ACCESS";
    }

    private String resolveActionLabel(String method, String path, int status) {
        String p = path != null ? path : "";
        if (p.startsWith("CMD:")) {
            String tcpCmd = p.substring(4).toUpperCase(Locale.ROOT);
            return switch (tcpCmd) {
                case "PING" -> "[TCP Socket] Kiểm tra kết nối (PING/PONG)";
                case "LOGIN" -> "[TCP Socket] Đăng nhập mở phiên kết nối";
                case "REGISTER" -> "[TCP Socket] Tạo tài khoản & mở phiên";
                case "LOGOUT" -> "[TCP Socket] Đóng phiên kết nối";
                case "GET_DASHBOARD" -> "[TCP Socket] Tải dữ liệu tổng quan tài chính";
                case "GET_WALLETS" -> "[TCP Socket] Đọc danh sách ví từ MySQL";
                case "CREATE_WALLET" -> "[TCP Socket] Tạo ví / tài khoản ngân hàng mới";
                case "DELETE_WALLET" -> "[TCP Socket] Xóa ví tiền cá nhân";
                case "TRANSFER" -> "[TCP Socket] Chuyển tiền giữa các ví";
                case "GET_TRANSACTIONS" -> "[TCP Socket] Đồng bộ danh sách giao dịch";
                case "ADD_TRANSACTION", "SYNC_TRANSACTIONS" -> "[TCP Socket] Lưu giao dịch mới vào MySQL";
                case "DELETE_TRANSACTION" -> "[TCP Socket] Xóa giao dịch";
                case "CREATE_CATEGORY" -> "[TCP Socket] Tạo danh mục cá nhân";
                case "DELETE_CATEGORY" -> "[TCP Socket] Xóa danh mục";
                case "SET_BUDGET" -> "[TCP Socket] Cập nhật hạn mức ngân sách";
                case "DELETE_BUDGET" -> "[TCP Socket] Xóa hạn mức ngân sách";
                case "UPDATE_PROFILE" -> "[TCP Socket] Cập nhật hồ sơ & ảnh đại diện";
                case "CHANGE_PASSWORD" -> "[TCP Socket] Đổi mật khẩu tài khoản";
                case "SEND_REVIEW" -> "[TCP Socket] Gửi phản hồi / báo lỗi tới Admin";
                default -> "[TCP Socket] Thực thi gói " + tcpCmd;
            };
        }
        return "[TCP Socket] Gói tin " + (status >= 400 ? "từ chối" : "thành công");
    }

    private String sanitizeSystemMessage(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replaceAll("jdbc:mysql://[^\\s\\]]+", "[Kho dữ liệu bảo mật]")
                .replaceAll(":3307", "")
                .replaceAll(":8888", "")
                .replaceAll("my_wallet_db", "Kho dữ liệu");
        return cleaned;
    }

    private String shortenAgent(String ua) {
        if (ua == null || ua.isBlank()) return "Unknown";
        return ua.length() > 64 ? ua.substring(0, 61) + "..." : ua;
    }

    private String shortId(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                sb.append(String.format("%02x", digest[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(raw.hashCode());
        }
    }
}
