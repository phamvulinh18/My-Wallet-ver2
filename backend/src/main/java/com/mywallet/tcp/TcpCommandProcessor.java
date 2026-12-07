package com.mywallet.tcp;

import com.mywallet.admin.service.ServerMonitorService;
import com.mywallet.modules.budgets.BudgetEntity;
import com.mywallet.modules.budgets.BudgetRepository;
import com.mywallet.modules.categories.CategoryEntity;
import com.mywallet.modules.categories.CategoryRepository;
import com.mywallet.modules.currencies.CurrencyEntity;
import com.mywallet.modules.currencies.CurrencyRepository;
import com.mywallet.modules.notifications.NotificationEntity;
import com.mywallet.modules.notifications.NotificationRepository;
import com.mywallet.modules.reviews.ReviewEntity;
import com.mywallet.modules.reviews.ReviewRepository;
import com.mywallet.modules.system.AdminAuditEntity;
import com.mywallet.modules.system.AdminAuditRepository;
import com.mywallet.modules.system.AppSettingEntity;
import com.mywallet.modules.system.AppSettingRepository;
import com.mywallet.modules.system.UserActivityEntity;
import com.mywallet.modules.system.UserActivityRepository;
import com.mywallet.modules.transactionimages.TransactionImageEntity;
import com.mywallet.modules.transactionimages.TransactionImageRepository;
import com.mywallet.modules.transactions.TransactionEntity;
import com.mywallet.modules.transactions.TransactionRepository;
import com.mywallet.modules.users.UserEntity;
import com.mywallet.modules.users.UserRepository;
import com.mywallet.modules.wallets.WalletEntity;
import com.mywallet.modules.wallets.WalletRepository;
import com.mywallet.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Xử lý nghiệp vụ MySQL cho toàn bộ gói tin TCP Socket từ Desktop Client.
 */
@Service
public class TcpCommandProcessor {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionImageRepository imageRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;
    private final BudgetRepository budgetRepository;
    private final NotificationRepository notificationRepository;
    private final ReviewRepository reviewRepository;
    private final AdminAuditRepository auditRepository;
    private final UserActivityRepository userActivityRepository;
    private final AppSettingRepository settingRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ServerMonitorService monitorService;

    public TcpCommandProcessor(UserRepository userRepository,
                               WalletRepository walletRepository,
                               TransactionRepository transactionRepository,
                               TransactionImageRepository imageRepository,
                               CategoryRepository categoryRepository,
                               CurrencyRepository currencyRepository,
                               BudgetRepository budgetRepository,
                               NotificationRepository notificationRepository,
                               ReviewRepository reviewRepository,
                               AdminAuditRepository auditRepository,
                               UserActivityRepository userActivityRepository,
                               AppSettingRepository settingRepository,
                               PasswordEncoder passwordEncoder,
                               JwtService jwtService,
                               ServerMonitorService monitorService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.imageRepository = imageRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRepository = currencyRepository;
        this.budgetRepository = budgetRepository;
        this.notificationRepository = notificationRepository;
        this.reviewRepository = reviewRepository;
        this.auditRepository = auditRepository;
        this.userActivityRepository = userActivityRepository;
        this.settingRepository = settingRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.monitorService = monitorService;
    }

    private static final long SESSION_IDLE_MS = 10_000L;
    private static final int LOGIN_MAX_FAILS = 5;
    private static final long LOGIN_LOCK_WINDOW_MS = 60_000L;

    private static final class LoginFailState {
        int count;
        long lockedUntilMs;
    }

    private final java.util.concurrent.ConcurrentHashMap<String, LoginFailState> loginFailMap =
            new java.util.concurrent.ConcurrentHashMap<>();

    public int getActiveLoginLockCount() {
        long now = System.currentTimeMillis();
        loginFailMap.entrySet().removeIf(e -> e.getValue().lockedUntilMs > 0 && now >= e.getValue().lockedUntilMs && e.getValue().count == 0);
        int c = 0;
        for (LoginFailState s : loginFailMap.values()) {
            if (now < s.lockedUntilMs) c++;
        }
        return c;
    }

    private String loginLockKey(String identifier, String clientAddr) {
        String ip = TcpWalletServer.normalizeIp(clientAddr);
        return identifier.toLowerCase(Locale.ROOT) + "|" + (ip.isEmpty() ? "local" : ip);
    }

    private void recordFailedLogin(String lockKey) {
        long now = System.currentTimeMillis();
        LoginFailState st = loginFailMap.computeIfAbsent(lockKey, k -> new LoginFailState());
        synchronized (st) {
            if (st.lockedUntilMs > 0 && now >= st.lockedUntilMs) {
                st.count = 0;
                st.lockedUntilMs = 0;
            }
            st.count++;
            if (st.count >= LOGIN_MAX_FAILS) {
                st.lockedUntilMs = now + LOGIN_LOCK_WINDOW_MS;
                st.count = 0;
            }
        }
    }

    private static final class ActiveSession {
        final String token;
        final String username;
        final String role;
        volatile String clientAddr;
        final String clientId;
        final String loggedInAt;
        volatile long lastSeenMs;
        ActiveSession(String token, String username, String role, String clientAddr, String clientId, String loggedInAt, long lastSeenMs) {
            this.token = token;
            this.username = username;
            this.role = role;
            this.clientAddr = clientAddr;
            this.clientId = clientId != null ? clientId : "";
            this.loggedInAt = loggedInAt;
            this.lastSeenMs = lastSeenMs;
        }
    }

    private final java.util.concurrent.ConcurrentHashMap<Long, ActiveSession> activeSessions =
            new java.util.concurrent.ConcurrentHashMap<>();
    private final Set<String> revokedTokens = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public List<Map<String, Object>> getActiveSessionsSnapshot() {
        long now = System.currentTimeMillis();
        List<Map<String, Object>> list = new ArrayList<>();
        for (var e : activeSessions.entrySet()) {
            ActiveSession s = e.getValue();
            long idleMs = Math.max(0L, now - s.lastSeenMs);
            if (idleMs >= SESSION_IDLE_MS * 3) {
                activeSessions.remove(e.getKey(), s);
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("userId", e.getKey());
            m.put("username", s.username);
            m.put("role", s.role);
            m.put("clientAddr", s.clientAddr);
            m.put("clientId", s.clientId);
            m.put("loggedInAt", s.loggedInAt);
            m.put("idleSec", idleMs / 1000L);
            m.put("online", idleMs < SESSION_IDLE_MS);
            list.add(m);
        }
        list.sort(Comparator.comparing(a -> str(a.get("username"))));
        return list;
    }

    public int getOnlineSessionCount() {
        long now = System.currentTimeMillis();
        int c = 0;
        for (ActiveSession s : activeSessions.values()) {
            if ((now - s.lastSeenMs) < SESSION_IDLE_MS) c++;
        }
        return c;
    }

    public void updateSessionAddr(Long userId, String clientAddr) {
        if (userId == null || clientAddr == null || clientAddr.isBlank()) return;
        ActiveSession s = activeSessions.get(userId);
        if (s != null) {
            s.clientAddr = clientAddr;
            s.lastSeenMs = System.currentTimeMillis();
        }
    }

    public boolean isUserOnline(Long userId) {
        if (userId == null) return false;
        ActiveSession s = activeSessions.get(userId);
        return s != null && (System.currentTimeMillis() - s.lastSeenMs) < SESSION_IDLE_MS;
    }

    public String peekRoleByToken(String token) {
        if (token == null || token.isBlank()) return null;
        String trimmed = token.trim();
        for (ActiveSession s : activeSessions.values()) {
            if (trimmed.equals(s.token)) return s.role;
        }
        return null;
    }

    public int kickSessionsByClientId(String clientId) {
        if (clientId == null || clientId.isBlank()) return 0;
        String clean = clientId.trim();
        int kicked = 0;
        for (var e : activeSessions.entrySet()) {
            ActiveSession s = e.getValue();
            if (clean.equalsIgnoreCase(s.clientId)) {
                if (activeSessions.remove(e.getKey(), s)) {
                    rememberRevoked(s.token);
                    kicked++;
                }
            }
        }
        return kicked;
    }

    public int kickSessionsByIp(String normalizedIp) {
        if (normalizedIp == null || normalizedIp.isBlank()) return 0;
        int kicked = 0;
        for (var e : activeSessions.entrySet()) {
            ActiveSession s = e.getValue();
            if (normalizedIp.equals(TcpWalletServer.normalizeIp(s.clientAddr))) {
                if (activeSessions.remove(e.getKey(), s)) {
                    rememberRevoked(s.token);
                    kicked++;
                }
            }
        }
        return kicked;
    }

    public String kickUserSession(Long userId) {
        if (userId == null) return null;
        ActiveSession old = activeSessions.remove(userId);
        if (old != null) {
            rememberRevoked(old.token);
            return old.username;
        }
        return null;
    }

    private void rememberRevoked(String token) {
        if (token == null || token.isBlank()) return;
        if (revokedTokens.size() > 500) revokedTokens.clear();
        revokedTokens.add(token);
    }

    public Map<String, Object> dbSummary() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("users", userRepository.count());
        m.put("wallets", walletRepository.count());
        m.put("transactions", transactionRepository.count());
        m.put("categories", categoryRepository.count());
        m.put("budgets", budgetRepository.count());
        return m;
    }

    @Transactional
    public Map<String, Object> processRegister(Map<String, Object> req) {
        return processRegister(req, "127.0.0.1");
    }

    @Transactional
    public Map<String, Object> processRegister(Map<String, Object> req, String clientAddr) {
        if ("false".equalsIgnoreCase(getSettingVal("allow_registration", "true"))) {
            throw new IllegalArgumentException("Chức năng đăng ký tài khoản mới đang tạm khóa bởi Quản trị viên");
        }
        String username = str(req.get("username")).trim().toLowerCase(Locale.ROOT);
        String email = str(req.get("email")).trim().toLowerCase(Locale.ROOT);
        String password = str(req.get("password"));
        String fullName = str(req.get("fullName")).trim();

        if (username.length() < 3) {
            throw new IllegalArgumentException("Tên đăng nhập phải từ 3 ký tự trở lên");
        }
        if (email.isEmpty() || !email.contains("@")) {
            throw new IllegalArgumentException("Email không hợp lệ");
        }
        if (password.length() < 6) {
            throw new IllegalArgumentException("Mật khẩu phải từ 6 ký tự trở lên");
        }
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new IllegalArgumentException("Tên đăng nhập đã tồn tại");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email đã được đăng ký");
        }

        CurrencyEntity defCur = getDefaultCurrencyEntity();
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName(fullName.isEmpty() ? username : fullName);
        user.setDefaultCurrency(defCur.getCode());
        user.setAppLanguage("vi");
        user.setVoiceLanguage("vi");
        user.setOnboardingCompleted(true);
        user.setRole("USER");
        user.setStatus("ACTIVE");
        user = userRepository.save(user);

        createWalletEntity(user, defCur, "Wallet", "CASH", 0L);
        createWalletEntity(user, defCur, "Bank", "BANK", 0L);

        NotificationEntity welcome = new NotificationEntity();
        welcome.setUser(user);
        welcome.setTitle("Chào mừng tới My Wallet Client-Server");
        welcome.setContent("Tài khoản đã kết nối thành công tới Máy chủ TCP & lưu trữ MySQL.");
        notificationRepository.save(welcome);

        String cid = str(req.get("clientId")).trim();
        return buildAuthPayload(user, (clientAddr != null && !clientAddr.isBlank()) ? clientAddr : "127.0.0.1", cid);
    }

    @Transactional
    public Map<String, Object> processLogin(Map<String, Object> req) {
        return processLogin(req, "unknown");
    }

    @Transactional
    public Map<String, Object> processLogin(Map<String, Object> req, String clientAddr) {
        String identifier = str(req.get("identifier")).trim();
        String password = str(req.get("password"));
        boolean force = Boolean.TRUE.equals(req.get("force"));
        if (identifier.isEmpty() || password.isEmpty()) {
            throw new IllegalArgumentException("Thiếu tên đăng nhập hoặc mật khẩu");
        }
        String lockKey = loginLockKey(identifier, clientAddr);
        LoginFailState failState = loginFailMap.get(lockKey);
        if (failState != null) {
            long waitSec = (failState.lockedUntilMs - System.currentTimeMillis()) / 1000L;
            if (waitSec > 0) {
                throw new IllegalArgumentException("LOGIN_LOCKED|Đăng nhập sai quá " + LOGIN_MAX_FAILS + " lần, vui lòng thử lại sau " + (waitSec + 1) + " giây");
            }
        }
        UserEntity user = userRepository.findByEmailIgnoreCase(identifier)
                .or(() -> userRepository.findByUsernameIgnoreCase(identifier))
                .orElse(null);
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            recordFailedLogin(lockKey);
            throw new IllegalArgumentException("Tài khoản hoặc mật khẩu không đúng");
        }
        loginFailMap.remove(lockKey);
        if ("LOCKED".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException("Tài khoản đang bị khóa bởi quản trị viên");
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException("Tài khoản đã bị vô hiệu hóa bởi quản trị viên");
        }
        if ("true".equalsIgnoreCase(getSettingVal("maintenance_mode", "false"))
                && !"ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("Hệ thống đang trong chế độ bảo trì. Chỉ Quản trị viên được đăng nhập!");
        }
        long now = System.currentTimeMillis();
        ActiveSession existing = activeSessions.get(user.getId());
        if ("true".equalsIgnoreCase(getSettingVal("single_session", "true"))
                && !force && existing != null && (now - existing.lastSeenMs) < SESSION_IDLE_MS) {
            throw new IllegalArgumentException("ACCOUNT_IN_USE|Tài khoản @" + user.getUsername()
                    + " đang đăng nhập ở Client khác (" + existing.clientAddr + ")!");
        }
        String cid = str(req.get("clientId")).trim();
        if ("ADMIN".equalsIgnoreCase(user.getRole())) {
            recordAdminAudit(user.getUsername(), "LOGIN", "@" + user.getUsername(),
                    "Đăng nhập quyền Quản trị từ " + (clientAddr != null ? clientAddr : "Client")
                            + (cid.isEmpty() ? "" : " (" + cid + ")"),
                    clientAddr);
        }
        return buildAuthPayload(user, clientAddr != null ? clientAddr : "unknown", cid);
    }

    public String processLogout(String token) {
        if (token == null || token.isBlank()) return "guest";
        try {
            Long uid = jwtService.extractUserId(token.trim());
            ActiveSession cur = activeSessions.get(uid);
            if (cur != null && cur.token.equals(token.trim())) {
                activeSessions.remove(uid, cur);
            }
            rememberRevoked(token.trim());
            return userRepository.findById(uid).map(UserEntity::getUsername).orElse("guest");
        } catch (Exception e) {
            return "guest";
        }
    }

    public UserEntity authenticateToken(String token) {
        return authenticateToken(token, null, null);
    }

    public UserEntity authenticateToken(String token, String clientAddr) {
        return authenticateToken(token, clientAddr, null);
    }

    public UserEntity authenticateToken(String token, String clientAddr, String clientId) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Thiếu token xác thực phiên TCP");
        }
        String trimmed = token.trim();
        if (revokedTokens.contains(trimmed)) {
            throw new IllegalArgumentException("SESSION_REVOKED|Phiên đăng nhập đã bị Quản trị viên thu hồi hoặc đăng nhập ở máy khác!");
        }
        Long uid = jwtService.extractUserId(trimmed);
        ActiveSession cur = activeSessions.get(uid);
        if (cur != null && !cur.token.equals(trimmed)) {
            throw new IllegalArgumentException("SESSION_REVOKED|Tài khoản vừa đăng nhập ở Client khác. Phiên này đã bị đăng xuất!");
        }
        UserEntity user = userRepository.findById(uid)
                .orElseThrow(() -> new IllegalArgumentException("Phiên người dùng không tồn tại"));
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalArgumentException("Tài khoản đang bị khóa");
        }
        long now = System.currentTimeMillis();
        if (cur != null) {
            cur.lastSeenMs = now;
        } else if (clientAddr != null && !clientAddr.isBlank()) {
            String ts = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            activeSessions.putIfAbsent(uid, new ActiveSession(trimmed, user.getUsername(), user.getRole(), clientAddr, clientId, ts, now));
        }
        return user;
    }

    public UserEntity requireAdmin(String token) {
        UserEntity user = authenticateToken(token);
        if (!"ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("Chức năng này chỉ dành cho tài khoản ADMIN");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboard(UserEntity user) {
        List<Map<String, Object>> wallets = getWallets(user);
        List<Map<String, Object>> transactions = getTransactions(user);
        List<Map<String, Object>> categories = getCategories(user);
        List<Map<String, Object>> budgets = getBudgets(user);
        List<Map<String, Object>> notifications = getNotifications(user);

        long totalBalance = 0L;
        for (Map<String, Object> w : wallets) {
            totalBalance += num(w.get("balance"));
        }
        long totalIncome = 0L;
        long totalExpense = 0L;
        for (Map<String, Object> tx : transactions) {
            long amt = num(tx.get("amount"));
            String cat = str(tx.get("category"));
            if ("Chuyển tiền".equalsIgnoreCase(cat)) continue;
            if (amt >= 0) totalIncome += amt;
            else totalExpense += Math.abs(amt);
        }

        long unread = notifications.stream().filter(n -> !Boolean.TRUE.equals(n.get("read"))).count();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user", userDto(user));
        res.put("wallets", wallets);
        res.put("transactions", transactions);
        res.put("categories", categories);
        res.put("budgets", budgets);
        res.put("notifications", notifications);
        res.put("unreadNotifications", unread);
        res.put("totalBalance", totalBalance);
        res.put("totalIncome", totalIncome);
        res.put("totalExpense", totalExpense);
        return res;
    }

    @Transactional
    public Map<String, Object> updateProfile(UserEntity user, Map<String, Object> req) {
        String fullName = str(req.get("fullName")).trim();
        String currency = str(req.get("defaultCurrency")).trim().toUpperCase(Locale.ROOT);
        String avatarUrl = req.containsKey("avatarUrl") ? str(req.get("avatarUrl")).trim() : null;

        if (!fullName.isEmpty()) user.setFullName(fullName);
        if (!currency.isEmpty()) user.setDefaultCurrency(currency);
        if (avatarUrl != null) {
            user.setAvatarUrl(avatarUrl.isEmpty() ? null : avatarUrl);
            monitorService.registerUserAvatar(user.getUsername(), user.getAvatarUrl());
        }
        user = userRepository.save(user);
        return userDto(user);
    }

    @Transactional
    public Map<String, Object> changePassword(UserEntity user, Map<String, Object> req) {
        String oldPw = str(req.get("oldPassword"));
        String newPw = str(req.get("newPassword"));
        if (!passwordEncoder.matches(oldPw, user.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
        }
        if (newPw.length() < 6) {
            throw new IllegalArgumentException("Mật khẩu mới phải từ 6 ký tự trở lên");
        }
        user.setPasswordHash(passwordEncoder.encode(newPw));
        userRepository.save(user);
        return Map.of("updated", true);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getWallets(UserEntity user) {
        return walletRepository.findByUserIdOrderByIdAsc(user.getId()).stream()
                .map(this::walletDto)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> createWallet(UserEntity user, Map<String, Object> req) {
        String name = str(req.get("name")).trim();
        String type = str(req.get("walletType")).trim().toUpperCase(Locale.ROOT);
        long initialBalance = num(req.get("balance"));
        if (name.isEmpty()) throw new IllegalArgumentException("Tên ví không được để trống");
        if (walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), name).isPresent()) {
            throw new IllegalArgumentException("Ví '" + name + "' đã tồn tại");
        }
        if (type.isEmpty()) type = "CASH";
        CurrencyEntity vnd = currencyRepository.findByCodeIgnoreCase("VND")
                .orElseThrow(() -> new IllegalStateException("Thiếu tiền tệ VND"));
        createWalletEntity(user, vnd, name, type, initialBalance);
        return getWallets(user);
    }

    @Transactional
    public Map<String, Object> updateWallet(UserEntity user, Map<String, Object> req) {
        long walletId = num(req.get("walletId"));
        WalletEntity w = walletRepository.findById(walletId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ví"));
        if (!w.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Không có quyền sửa ví này");
        }
        String newName = str(req.get("name")).trim();
        String newType = str(req.get("walletType")).trim().toUpperCase(Locale.ROOT);
        if (newName.isEmpty()) throw new IllegalArgumentException("Tên ví không được để trống");
        String oldName = w.getName();
        if (!newName.equalsIgnoreCase(oldName)
                && walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), newName).isPresent()) {
            throw new IllegalArgumentException("Ví '" + newName + "' đã tồn tại");
        }
        w.setName(newName);
        if ("CASH".equals(newType) || "BANK".equals(newType) || "EWALLET".equals(newType)) {
            w.setWalletType(newType);
        }
        if (req.containsKey("balance") && req.get("balance") != null && !str(req.get("balance")).isBlank()) {
            w.setBalance(num(req.get("balance")));
        }
        walletRepository.save(w);
        if (!newName.equals(oldName)) {
            List<TransactionEntity> txs = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(user.getId());
            for (TransactionEntity t : txs) {
                if (t.getWallet() != null && w.getId().equals(t.getWallet().getId())) {
                    t.setWalletName(newName);
                    transactionRepository.save(t);
                }
            }
        }
        return Map.of("updated", true, "wallets", getWallets(user), "transactions", getTransactions(user));
    }

    @Transactional
    public List<Map<String, Object>> deleteWallet(UserEntity user, Map<String, Object> req) {
        long walletId = num(req.get("walletId"));
        WalletEntity w = walletRepository.findById(walletId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ví"));
        if (!w.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Không có quyền xóa ví này");
        }
        boolean hasTx = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(user.getId()).stream()
                .anyMatch(t -> w.getId().equals(t.getWallet().getId())
                        || (t.getTargetWallet() != null && w.getId().equals(t.getTargetWallet().getId())));
        if (hasTx) {
            throw new IllegalArgumentException("Ví đã có lịch sử giao dịch, không thể xóa");
        }
        walletRepository.delete(w);
        return getWallets(user);
    }

    @Transactional
    public List<Map<String, Object>> transferWallets(UserEntity user, Map<String, Object> req) {
        String from = str(req.get("fromWallet")).trim();
        String to = str(req.get("toWallet")).trim();
        long amount = num(req.get("amount"));
        String note = str(req.get("note")).trim();

        if (from.isEmpty() || to.isEmpty() || from.equalsIgnoreCase(to) || amount <= 0) {
            throw new IllegalArgumentException("Chọn 2 ví khác nhau và số tiền > 0");
        }
        WalletEntity src = walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), from)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ví nguồn: " + from));
        WalletEntity dst = walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), to)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ví đích: " + to));

        src.setBalance(src.getBalance() - amount);
        dst.setBalance(dst.getBalance() + amount);
        walletRepository.save(src);
        walletRepository.save(dst);

        TransactionEntity tx = new TransactionEntity();
        tx.setClientUuid("u" + user.getId() + "_tcp_" + UUID.randomUUID());
        tx.setUser(user);
        tx.setWallet(src);
        tx.setTargetWallet(dst);
        tx.setTitle(note.isEmpty() ? ("Chuyển sang " + dst.getName()) : note);
        tx.setCategoryName("Chuyển tiền");
        tx.setWalletName(src.getName());
        tx.setType("TRANSFER");
        tx.setAmount(-amount);
        String txDateStr = str(req.get("date")).trim();
        tx.setTxDate(txDateStr.matches("\\d{4}-\\d{2}-\\d{2}") ? txDateStr : LocalDate.now(VN_ZONE).toString());
        tx.setTxTime(LocalTime.now(VN_ZONE).format(DateTimeFormatter.ofPattern("HH:mm")));
        tx.setNote("[TCP] Chuyển " + src.getName() + " -> " + dst.getName());
        transactionRepository.save(tx);

        return getWallets(user);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getTransactions(UserEntity user) {
        List<TransactionEntity> rows = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(user.getId());
        Map<Long, String> photoMap = new HashMap<>();
        if (!rows.isEmpty()) {
            List<Long> ids = rows.stream().map(TransactionEntity::getId).toList();
            for (TransactionImageEntity img : imageRepository.findByTransactionIdIn(ids)) {
                photoMap.putIfAbsent(img.getTransaction().getId(), img.getImageUrl());
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (TransactionEntity tx : rows) {
            out.add(txDto(tx, photoMap.get(tx.getId())));
        }
        return out;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> addOrSyncTransactions(UserEntity user, Map<String, Object> req) {
        Object txsObj = req.get("transactions");
        List<Map<String, Object>> items = new ArrayList<>();
        if (txsObj instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item instanceof Map<?, ?> m) {
                    items.add((Map<String, Object>) m);
                }
            }
        } else if (req.containsKey("title") || req.containsKey("amount")) {
            items.add(req);
        }

        int savedCount = 0;
        for (Map<String, Object> m : items) {
            String uuid = str(m.get("id")).trim();
            if (uuid.isEmpty()) uuid = UUID.randomUUID().toString();
            String scoped = uuid.startsWith("u" + user.getId() + "_") ? uuid : ("u" + user.getId() + "_" + uuid);
            if (transactionRepository.findByClientUuidAndUserId(scoped, user.getId()).isPresent()) {
                continue;
            }
            String walletName = str(m.get("wallet")).trim();
            if (walletName.isEmpty()) walletName = "Wallet";
            WalletEntity wallet = resolveOrCreateWallet(user, walletName);
            String catName = str(m.get("category")).trim();
            if (catName.isEmpty()) catName = "Khác";
            CategoryEntity cat = categoryRepository.findFirstByNameIgnoreCase(catName).orElse(null);

            long amount = num(m.get("amount"));
            String reqType = str(m.get("type")).trim().toUpperCase(Locale.ROOT);
            if ("EXPENSE".equals(reqType) && amount > 0) amount = -amount;
            if ("INCOME".equals(reqType) && amount < 0) amount = Math.abs(amount);

            TransactionEntity e = new TransactionEntity();
            e.setClientUuid(scoped);
            e.setUser(user);
            e.setWallet(wallet);
            e.setCategory(cat);
            String title = str(m.get("title")).trim();
            e.setTitle(title.isEmpty() ? catName : title);
            e.setCategoryName(catName);
            e.setWalletName(wallet.getName());
            e.setType(amount >= 0 ? "INCOME" : "EXPENSE");
            e.setAmount(amount);
            String d = str(m.get("date")).trim();
            String t = str(m.get("time")).trim();
            e.setTxDate(d.isEmpty() ? LocalDate.now(VN_ZONE).toString() : d);
            e.setTxTime(t.isEmpty() ? LocalTime.now(VN_ZONE).format(DateTimeFormatter.ofPattern("HH:mm")) : t);
            e.setLatitude(dbl(m.get("latitude")));
            e.setLongitude(dbl(m.get("longitude")));
            e.setLocationName(str(m.get("locationName")));
            String photoUri = str(m.get("photoUri")).trim();
            e.setHasReceiptPhoto(!photoUri.isEmpty() || Boolean.TRUE.equals(m.get("hasReceiptPhoto")));
            e.setNote(str(m.get("note")));
            e = transactionRepository.save(e);

            wallet.setBalance(wallet.getBalance() + amount);
            walletRepository.save(wallet);

            if (!photoUri.isEmpty()) {
                TransactionImageEntity img = new TransactionImageEntity();
                img.setTransaction(e);
                img.setImageUrl(photoUri);
                imageRepository.save(img);
            }
            savedCount++;
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("synced", savedCount);
        res.put("transactions", getTransactions(user));
        res.put("wallets", getWallets(user));
        return res;
    }

    @Transactional
    public Map<String, Object> updateTransaction(UserEntity user, Map<String, Object> req) {
        long serverId = num(req.get("serverId"));
        TransactionEntity tx = serverId > 0 ? transactionRepository.findById(serverId).orElse(null) : null;
        if (tx == null || !tx.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Không tìm thấy giao dịch để cập nhật");
        }
        String newDate = str(req.get("date")).trim();
        String newNote = str(req.get("note")).trim();
        if ("TRANSFER".equalsIgnoreCase(tx.getType())) {
            if (!newDate.isEmpty()) tx.setTxDate(newDate);
            tx.setNote(newNote);
            transactionRepository.save(tx);
            return Map.of("updated", true, "transactions", getTransactions(user), "wallets", getWallets(user));
        }

        long rawAbs = Math.abs(num(req.get("amount")));
        if (rawAbs <= 0) throw new IllegalArgumentException("Số tiền phải lớn hơn 0");
        String reqType = str(req.get("type")).trim().toUpperCase(Locale.ROOT);
        if (!"INCOME".equals(reqType) && !"EXPENSE".equals(reqType)) {
            reqType = tx.getAmount() >= 0 ? "INCOME" : "EXPENSE";
        }
        long signedAmt = "INCOME".equals(reqType) ? rawAbs : -rawAbs;

        WalletEntity oldWallet = tx.getWallet();
        oldWallet.setBalance(oldWallet.getBalance() - tx.getAmount());
        walletRepository.save(oldWallet);

        String reqWallet = str(req.get("wallet")).trim();
        WalletEntity newWallet = reqWallet.isEmpty() || reqWallet.equalsIgnoreCase(oldWallet.getName())
                ? oldWallet
                : resolveOrCreateWallet(user, reqWallet);
        String reqCat = str(req.get("category")).trim();
        if (reqCat.isEmpty()) reqCat = tx.getCategoryName();
        CategoryEntity newCat = categoryRepository.findFirstByNameIgnoreCase(reqCat).orElse(null);

        String newTitle = str(req.get("title")).trim();
        tx.setWallet(newWallet);
        tx.setWalletName(newWallet.getName());
        tx.setCategory(newCat);
        tx.setCategoryName(reqCat);
        tx.setTitle(newTitle.isEmpty() ? reqCat : newTitle);
        tx.setType(reqType);
        tx.setAmount(signedAmt);
        if (!newDate.isEmpty()) tx.setTxDate(newDate);
        tx.setNote(newNote);
        transactionRepository.save(tx);

        newWallet.setBalance(newWallet.getBalance() + signedAmt);
        walletRepository.save(newWallet);
        return Map.of("updated", true, "transactions", getTransactions(user), "wallets", getWallets(user));
    }

    @Transactional
    public Map<String, Object> deleteTransaction(UserEntity user, Map<String, Object> req) {
        long serverId = num(req.get("serverId"));
        String clientUuid = str(req.get("id")).trim();
        TransactionEntity tx = null;
        if (serverId > 0) {
            tx = transactionRepository.findById(serverId).orElse(null);
        } else if (!clientUuid.isEmpty()) {
            String scoped = clientUuid.startsWith("u" + user.getId() + "_") ? clientUuid : ("u" + user.getId() + "_" + clientUuid);
            tx = transactionRepository.findByClientUuidAndUserId(scoped, user.getId()).orElse(null);
        }
        if (tx == null || !tx.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Không tìm thấy giao dịch để xóa");
        }
        WalletEntity w = tx.getWallet();
        w.setBalance(w.getBalance() - tx.getAmount());
        walletRepository.save(w);
        if ("TRANSFER".equalsIgnoreCase(tx.getType()) && tx.getTargetWallet() != null) {
            WalletEntity dst = tx.getTargetWallet();
            dst.setBalance(dst.getBalance() + tx.getAmount());
            walletRepository.save(dst);
        }
        transactionRepository.delete(tx);
        return Map.of("deleted", true, "transactions", getTransactions(user), "wallets", getWallets(user));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getCategories(UserEntity user) {
        return categoryRepository.findByIsSystemTrueOrUserIdOrderByIdAsc(user.getId()).stream()
                .filter(CategoryEntity::isEnabled)
                .map(this::categoryDto)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> createCategory(UserEntity user, Map<String, Object> req, boolean systemCat) {
        String name = str(req.get("name")).trim();
        String type = str(req.get("type")).trim().toUpperCase(Locale.ROOT);
        String colorHex = str(req.get("colorHex")).trim();
        String iconKey = str(req.get("iconKey")).trim();
        if (name.isEmpty()) throw new IllegalArgumentException("Tên danh mục không được trống");
        if (!"INCOME".equals(type) && !"EXPENSE".equals(type)) type = "EXPENSE";
        if (colorHex.isEmpty()) colorHex = "#3B82F6";
        if (iconKey.isEmpty()) iconKey = "tag";

        CategoryEntity c = new CategoryEntity();
        c.setName(name);
        c.setType(type);
        c.setColorHex(colorHex);
        c.setIconKey(iconKey);
        c.setSystem(systemCat);
        c.setUser(systemCat ? null : user);
        categoryRepository.save(c);
        return systemCat ? categoryRepository.findAllByOrderByIdAsc().stream().map(this::categoryDto).toList() : getCategories(user);
    }

    @Transactional
    public List<Map<String, Object>> deleteCategory(UserEntity user, Map<String, Object> req) {
        long rawCid = num(req.get("categoryId"));
        final long cid = rawCid > 0 ? rawCid : num(req.get("id"));
        CategoryEntity c = categoryRepository.findById(cid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy danh mục"));
        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.getRole());
        if (c.isSystem() && !isAdmin) {
            throw new IllegalArgumentException("Không thể xóa danh mục mặc định của hệ thống");
        }
        if (!isAdmin && (c.getUser() == null || !c.getUser().getId().equals(user.getId()))) {
            throw new IllegalArgumentException("Không có quyền xóa danh mục này");
        }
        categoryRepository.delete(c);
        return isAdmin ? categoryRepository.findAllByOrderByIdAsc().stream().map(this::categoryDto).toList() : getCategories(user);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getBudgets(UserEntity user) {
        List<BudgetEntity> list = budgetRepository.findByUserIdOrderByIdAsc(user.getId());
        List<TransactionEntity> txs = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(user.getId());
        YearMonth currentYm = YearMonth.now(VN_ZONE);
        String monthPrefix = currentYm.toString();

        Map<String, Long> spentByCatMonth = new HashMap<>();
        for (TransactionEntity t : txs) {
            if (!"TRANSFER".equalsIgnoreCase(t.getType()) && t.getAmount() < 0
                    && t.getTxDate() != null && t.getTxDate().length() >= 7) {
                String catKey = t.getCategoryName().toLowerCase(Locale.ROOT) + "|" + t.getTxDate().substring(0, 7);
                spentByCatMonth.merge(catKey, Math.abs(t.getAmount()), Long::sum);
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (BudgetEntity b : list) {
            String catLower = b.getCategory().getName().toLowerCase(Locale.ROOT);
            long baseLimit = b.getLimitAmount();
            long carryOver = 0L;
            String mode = b.getCarryOverMode() != null ? b.getCarryOverMode() : "POSITIVE_ONLY";
            if (b.isRolloverEnabled()) {
                YearMonth startYm = parseYearMonthSafe(b.getStartDate(), currentYm);
                YearMonth floorYm = currentYm.minusMonths(24);
                if (startYm.isBefore(floorYm)) startYm = floorYm;
                YearMonth cursor = startYm;
                while (cursor.isBefore(currentYm)) {
                    long spentMonth = spentByCatMonth.getOrDefault(catLower + "|" + cursor.toString(), 0L);
                    long availableMonth = baseLimit + carryOver;
                    long diff = availableMonth - spentMonth;
                    carryOver = "BOTH".equalsIgnoreCase(mode) ? diff : Math.max(0L, diff);
                    cursor = cursor.plusMonths(1);
                }
            }
            long effectiveLimit = Math.max(0L, baseLimit + carryOver);
            long spentThisMonth = spentByCatMonth.getOrDefault(catLower + "|" + monthPrefix, 0L);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("categoryId", b.getCategory().getId());
            m.put("categoryName", b.getCategory().getName());
            m.put("colorHex", b.getCategory().getColorHex());
            m.put("baseLimit", baseLimit);
            m.put("carryOverAmount", carryOver);
            m.put("effectiveLimit", effectiveLimit);
            m.put("limitAmount", effectiveLimit);
            m.put("spentAmount", spentThisMonth);
            m.put("rolloverEnabled", b.isRolloverEnabled());
            m.put("carryOverMode", mode);
            m.put("periodType", b.getPeriodType());
            m.put("startDate", b.getStartDate());
            m.put("endDate", b.getEndDate());
            out.add(m);
        }
        return out;
    }

    private YearMonth parseYearMonthSafe(String dateStr, YearMonth fallback) {
        if (dateStr == null || dateStr.length() < 7) return fallback;
        try {
            return YearMonth.parse(dateStr.substring(0, 7));
        } catch (Exception ex) {
            return fallback;
        }
    }

    @Transactional
    public List<Map<String, Object>> setBudget(UserEntity user, Map<String, Object> req) {
        String catName = str(req.get("categoryName")).trim();
        long limit = num(req.get("limitAmount"));
        if (catName.isEmpty() || limit <= 0) {
            throw new IllegalArgumentException("Chọn danh mục và hạn mức > 0");
        }
        CategoryEntity cat = categoryRepository.findFirstByNameIgnoreCase(catName)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy danh mục: " + catName));
        YearMonth ym = YearMonth.now(VN_ZONE);
        Optional<BudgetEntity> existing = budgetRepository.findFirstByUserIdAndCategoryId(user.getId(), cat.getId());
        BudgetEntity b = existing.orElseGet(BudgetEntity::new);
        b.setUser(user);
        b.setCategory(cat);
        b.setLimitAmount(limit);
        b.setPeriodType("MONTH");
        if (req.containsKey("rolloverEnabled")) {
            b.setRolloverEnabled(Boolean.parseBoolean(String.valueOf(req.get("rolloverEnabled"))));
        }
        String reqMode = str(req.get("carryOverMode")).trim().toUpperCase(Locale.ROOT);
        if ("BOTH".equals(reqMode) || "POSITIVE_ONLY".equals(reqMode)) {
            b.setCarryOverMode(reqMode);
        }
        String reqStartMonth = str(req.get("startMonth")).trim();
        if (!reqStartMonth.isEmpty()) {
            YearMonth parsedStart = parseYearMonthSafe(reqStartMonth, ym);
            b.setStartDate(parsedStart.atDay(1).toString());
        } else if (existing.isEmpty() || b.getStartDate() == null || b.getStartDate().isBlank()) {
            b.setStartDate(ym.atDay(1).toString());
        }
        b.setEndDate(ym.atEndOfMonth().toString());
        budgetRepository.save(b);
        return getBudgets(user);
    }

    @Transactional
    public List<Map<String, Object>> deleteBudget(UserEntity user, Map<String, Object> req) {
        long bid = num(req.get("budgetId"));
        BudgetEntity b = budgetRepository.findById(bid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ngân sách"));
        if (!b.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Không có quyền xóa ngân sách này");
        }
        budgetRepository.delete(b);
        return getBudgets(user);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getNotifications(UserEntity user) {
        return notificationRepository.findByUserIdOrderByIdDesc(user.getId()).stream()
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("title", n.getTitle());
                    m.put("content", n.getContent());
                    m.put("read", n.isRead());
                    m.put("createdAt", n.getCreatedAt().toString());
                    return m;
                }).toList();
    }

    @Transactional
    public List<Map<String, Object>> markNotificationRead(UserEntity user, Map<String, Object> req) {
        long nid = num(req.get("notificationId"));
        NotificationEntity n = notificationRepository.findById(nid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông báo"));
        if (!n.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Không có quyền thao tác thông báo");
        }
        n.setRead(true);
        notificationRepository.save(n);
        return getNotifications(user);
    }

    @Transactional
    public List<Map<String, Object>> sendReview(UserEntity user, Map<String, Object> req) {
        int rating = (int) Math.max(1, Math.min(5, num(req.get("rating"))));
        String comment = str(req.get("comment")).trim();
        if (comment.isEmpty()) {
            throw new IllegalArgumentException("Nội dung phản hồi không được trống");
        }
        String cat = str(req.get("category")).trim().toUpperCase(Locale.ROOT);
        if (!"BUG".equals(cat) && !"SUPPORT".equals(cat) && !"FEEDBACK".equals(cat)) {
            cat = "FEEDBACK";
        }
        ReviewEntity r = new ReviewEntity();
        r.setUser(user);
        r.setRating(rating);
        r.setComment(comment);
        r.setCategory(cat);
        r.setStatus("OPEN");
        reviewRepository.save(r);
        return getReviews(user);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getReviews(UserEntity user) {
        return reviewRepository.findByUserIdOrderByIdDesc(user.getId()).stream()
                .map(this::feedbackDto).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getEnabledCurrencies() {
        return currencyRepository.findAllByOrderByIdAsc().stream()
                .filter(CurrencyEntity::isEnabled)
                .map(this::currencyDto).toList();
    }

    // ==================== ADMIN TCP COMMANDS (6 MODULES) ====================

    @Transactional(readOnly = true)
    public Map<String, Object> adminOverview(TcpWalletServer server) {
        List<UserEntity> regularUsers = userRepository.findAll().stream()
                .filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole()))
                .toList();
        long totalUsers = regularUsers.size();
        long activeUsers = regularUsers.stream().filter(u -> "ACTIVE".equalsIgnoreCase(u.getStatus())).count();
        long lockedUsers = regularUsers.stream().filter(u -> "LOCKED".equalsIgnoreCase(u.getStatus())).count();
        long disabledUsers = regularUsers.stream().filter(u -> "DISABLED".equalsIgnoreCase(u.getStatus())).count();
        long totalWallets = walletRepository.findAll().stream()
                .filter(w -> w.getUser() != null && !"ADMIN".equalsIgnoreCase(w.getUser().getRole()))
                .count();
        long totalTransactions = transactionRepository.findAll().stream()
                .filter(t -> t.getUser() != null && !"ADMIN".equalsIgnoreCase(t.getUser().getRole()))
                .count();
        long openFeedbacks = reviewRepository.findAllByOrderByIdDesc().stream()
                .filter(r -> r.getUser() != null && !"ADMIN".equalsIgnoreCase(r.getUser().getRole()))
                .filter(r -> !"RESOLVED".equalsIgnoreCase(r.getStatus())).count();

        // Thống kê người dùng (chỉ USER) đăng ký theo 6 tháng gần nhất
        YearMonth curYm = YearMonth.now(VN_ZONE);
        Map<YearMonth, Long> byMonth = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            byMonth.put(curYm.minusMonths(i), 0L);
        }
        for (UserEntity u : regularUsers) {
            YearMonth ym = YearMonth.from(u.getCreatedAt().atZone(VN_ZONE));
            if (byMonth.containsKey(ym)) {
                byMonth.compute(ym, (k, v) -> v == null ? 1L : v + 1L);
            }
        }
        DateTimeFormatter mf = DateTimeFormatter.ofPattern("MM/yy");
        List<Map<String, Object>> monthlyRegistrations = new ArrayList<>();
        for (var e : byMonth.entrySet()) {
            monthlyRegistrations.add(Map.of("month", e.getKey().format(mf), "count", e.getValue()));
        }

        Map<String, Object> monitorMap = new LinkedHashMap<>();
        monitorMap.put("totalRequests", monitorService.getTotalRequests());
        monitorMap.put("uptimeSeconds", Math.max(0L, java.time.Duration.between(
                monitorService.getServerStartedAt(), java.time.Instant.now()).toSeconds()));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalUsers", totalUsers);
        m.put("activeUsers", activeUsers);
        m.put("lockedUsers", lockedUsers);
        m.put("disabledUsers", disabledUsers);
        m.put("totalWallets", totalWallets);
        m.put("totalTransactions", totalTransactions);
        m.put("openFeedbacks", openFeedbacks);
        m.put("monthlyRegistrations", monthlyRegistrations);
        m.put("db", dbSummary());
        m.put("monitor", monitorMap);
        m.put("connections", monitorService.getConnectionsSnapshot());
        m.put("logs", monitorService.getLogs("ALL", ""));
        m.put("tcpPort", server.getTcpPort());
        m.put("totalTcpConnections", server.getTotalTcpConnections());
        m.put("recentSessions", server.getRecentSessions());
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> adminGetUsers() {
        return userRepository.findAll().stream()
                .filter(u -> !"ADMIN".equalsIgnoreCase(u.getRole()))
                .sorted(Comparator.comparing(UserEntity::getId))
                .map(u -> {
                    Map<String, Object> m = userDto(u);
                    m.put("status", u.getStatus());
                    m.put("walletCount", walletRepository.findByUserIdOrderByIdAsc(u.getId()).size());
                    m.put("txCount", transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(u.getId()).size());
                    m.put("online", isUserOnline(u.getId()));
                    m.put("createdAt", u.getCreatedAt().atZone(VN_ZONE).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
                    return m;
                }).toList();
    }

    @Transactional
    public List<Map<String, Object>> adminUpdateUser(UserEntity admin, Map<String, Object> req, String clientAddr) {
        long uid = num(req.get("userId"));
        UserEntity target = userRepository.findById(uid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng ID=" + uid));
        if ("ADMIN".equalsIgnoreCase(target.getRole())) {
            throw new IllegalArgumentException("Không thể chỉnh sửa tài khoản Quản trị viên (ADMIN)");
        }
        String newStatus = str(req.get("status")).trim().toUpperCase(Locale.ROOT);
        String newRole = str(req.get("role")).trim().toUpperCase(Locale.ROOT);
        if (!newStatus.isEmpty()) {
            if (!"ACTIVE".equals(newStatus) && !"LOCKED".equals(newStatus) && !"DISABLED".equals(newStatus)) {
                throw new IllegalArgumentException("Trạng thái không hợp lệ (ACTIVE / LOCKED / DISABLED)");
            }
            if (target.getId().equals(admin.getId()) && !"ACTIVE".equals(newStatus)) {
                throw new IllegalArgumentException("Không thể tự khóa hoặc vô hiệu hóa tài khoản Admin đang đăng nhập");
            }
            String oldSt = target.getStatus();
            target.setStatus(newStatus);
            if (!"ACTIVE".equals(newStatus)) kickUserSession(uid);
            String act = "LOCKED".equals(newStatus) ? "LOCK_USER" : ("DISABLED".equals(newStatus) ? "DISABLE_USER" : "UNLOCK_USER");
            recordAdminAudit(admin.getUsername(), act, "@" + target.getUsername(),
                    "Trạng thái: " + oldSt + " → " + newStatus, clientAddr);
        }
        if (!newRole.isEmpty()) {
            if (!"ADMIN".equals(newRole) && !"USER".equals(newRole)) {
                throw new IllegalArgumentException("Quyền không hợp lệ (ADMIN / USER)");
            }
            if (target.getId().equals(admin.getId()) && !"ADMIN".equals(newRole)) {
                throw new IllegalArgumentException("Không thể tự hạ quyền Admin của chính mình");
            }
            String oldRole = target.getRole();
            target.setRole(newRole);
            recordAdminAudit(admin.getUsername(), "ROLE_CHANGE", "@" + target.getUsername(),
                    "Phân quyền: " + oldRole + " → " + newRole, clientAddr);
        }
        userRepository.save(target);
        return adminGetUsers();
    }

    @Transactional
    public List<Map<String, Object>> adminDeleteUser(UserEntity admin, Map<String, Object> req, String clientAddr) {
        long uid = num(req.get("userId"));
        UserEntity target = userRepository.findById(uid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng ID=" + uid));
        if ("ADMIN".equalsIgnoreCase(target.getRole())) {
            throw new IllegalArgumentException("Không thể xóa tài khoản Quản trị viên (ADMIN)");
        }
        if (target.getId().equals(admin.getId())) {
            throw new IllegalArgumentException("Không thể tự xóa tài khoản Admin đang đăng nhập");
        }
        String uname = target.getUsername();
        kickUserSession(uid);
        List<TransactionEntity> txs = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(uid);
        if (!txs.isEmpty()) transactionRepository.deleteAll(txs);
        List<BudgetEntity> bgs = budgetRepository.findByUserIdOrderByIdAsc(uid);
        if (!bgs.isEmpty()) budgetRepository.deleteAll(bgs);
        List<NotificationEntity> nts = notificationRepository.findByUserIdOrderByIdDesc(uid);
        if (!nts.isEmpty()) notificationRepository.deleteAll(nts);
        List<ReviewEntity> rvs = reviewRepository.findByUserIdOrderByIdDesc(uid);
        if (!rvs.isEmpty()) reviewRepository.deleteAll(rvs);
        List<CategoryEntity> ownCats = categoryRepository.findAllByOrderByIdAsc().stream()
                .filter(c -> c.getUser() != null && uid == c.getUser().getId()).toList();
        if (!ownCats.isEmpty()) categoryRepository.deleteAll(ownCats);
        List<WalletEntity> wls = walletRepository.findByUserIdOrderByIdAsc(uid);
        if (!wls.isEmpty()) walletRepository.deleteAll(wls);
        userActivityRepository.deleteByUserId(uid);
        userRepository.delete(target);

        recordAdminAudit(admin.getUsername(), "DELETE_USER", "@" + uname,
                "Đã xóa tài khoản @" + uname + " cùng toàn bộ ví & giao dịch liên quan", clientAddr);
        return adminGetUsers();
    }

    @Transactional
    public void serverUpdateUser(long uid, String newStatus, String newRole) {
        UserEntity target = userRepository.findById(uid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng ID=" + uid));
        if (newStatus != null && !newStatus.isBlank()) {
            target.setStatus(newStatus.trim().toUpperCase(Locale.ROOT));
            if (!"ACTIVE".equalsIgnoreCase(target.getStatus())) {
                kickUserSession(uid);
            }
        }
        if (newRole != null && !newRole.isBlank()) {
            target.setRole(newRole.trim().toUpperCase(Locale.ROOT));
        }
        userRepository.save(target);
    }

    @Transactional
    public Map<String, Object> adminSendNotification(UserEntity admin, Map<String, Object> req, String clientAddr) {
        long targetUserId = num(req.get("userId"));
        String title = str(req.get("title")).trim();
        String content = str(req.get("content")).trim();
        if (title.isEmpty() || content.isEmpty()) {
            throw new IllegalArgumentException("Tiêu đề và nội dung thông báo không được trống");
        }
        int sent = 0;
        String targetLbl = "Tất cả người dùng";
        if (targetUserId > 0) {
            UserEntity u = userRepository.findById(targetUserId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy user ID=" + targetUserId));
            if ("ADMIN".equalsIgnoreCase(u.getRole())) {
                throw new IllegalArgumentException("Không gửi thông báo người dùng tới tài khoản Quản trị viên");
            }
            NotificationEntity n = new NotificationEntity();
            n.setUser(u);
            n.setTitle(title);
            n.setContent(content);
            notificationRepository.save(n);
            sent = 1;
            targetLbl = "@" + u.getUsername();
        } else {
            for (UserEntity u : userRepository.findAll()) {
                if (!"ADMIN".equalsIgnoreCase(u.getRole()) && "ACTIVE".equalsIgnoreCase(u.getStatus())) {
                    NotificationEntity n = new NotificationEntity();
                    n.setUser(u);
                    n.setTitle(title);
                    n.setContent(content);
                    notificationRepository.save(n);
                    sent++;
                }
            }
        }
        if (admin != null) {
            recordAdminAudit(admin.getUsername(), "NOTIFY", targetLbl,
                    "Gửi thông báo \"" + title + "\" (" + sent + " người nhận)", clientAddr);
        }
        return Map.of("sent", sent);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> adminGetAllCategories() {
        return categoryRepository.findAllByOrderByIdAsc().stream()
                .map(this::categoryDto)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> adminSaveCategory(UserEntity admin, Map<String, Object> req, String clientAddr) {
        long rawCid = num(req.get("categoryId"));
        final long cid = rawCid > 0 ? rawCid : num(req.get("id"));
        CategoryEntity c = cid > 0
                ? categoryRepository.findById(cid).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy danh mục ID=" + cid))
                : new CategoryEntity();
        String name = str(req.get("name")).trim();
        if (cid == 0 && name.isEmpty()) throw new IllegalArgumentException("Tên danh mục không được trống");
        if (!name.isEmpty()) c.setName(name);
        String type = str(req.get("type")).trim().toUpperCase(Locale.ROOT);
        if ("INCOME".equals(type) || "EXPENSE".equals(type)) c.setType(type);
        else if (cid == 0) c.setType("EXPENSE");
        String icon = str(req.get("iconKey")).trim();
        if (!icon.isEmpty()) c.setIconKey(icon);
        else if (cid == 0) c.setIconKey("more");
        String hex = str(req.get("colorHex")).trim();
        if (hex.matches("#[0-9a-fA-F]{6}")) c.setColorHex(hex);
        else if (cid == 0) c.setColorHex("INCOME".equals(c.getType()) ? "#10B981" : "#3B82F6");

        if (req.containsKey("system")) {
            boolean sys = Boolean.TRUE.equals(req.get("system"));
            c.setSystem(sys);
            if (sys) c.setUser(null);
        } else if (cid == 0) {
            c.setSystem(true);
            c.setUser(null);
        }
        if (req.containsKey("enabled")) {
            c.setEnabled(Boolean.TRUE.equals(req.get("enabled")));
        } else if (cid == 0) {
            c.setEnabled(true);
        }
        c = categoryRepository.save(c);
        recordAdminAudit(admin.getUsername(), "CATEGORY", c.getName(),
                (cid > 0 ? "Cập nhật" : "Thêm mới") + " · " + c.getType()
                        + " · mặc định=" + c.isSystem() + " · hiển thị=" + c.isEnabled(),
                clientAddr);
        return adminGetAllCategories();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> adminGetCurrencies() {
        return currencyRepository.findAllByOrderByIdAsc().stream()
                .map(this::currencyDto).toList();
    }

    @Transactional
    public List<Map<String, Object>> adminSaveCurrency(UserEntity admin, Map<String, Object> req, String clientAddr) {
        long rawCurId = num(req.get("currencyId"));
        final long curId = rawCurId > 0 ? rawCurId : num(req.get("id"));
        String code = str(req.get("code")).trim().toUpperCase(Locale.ROOT);
        String name = str(req.get("name")).trim();
        String symbol = str(req.get("symbol")).trim();

        CurrencyEntity cur = curId > 0
                ? currencyRepository.findById(curId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tiền tệ ID=" + curId))
                : (!code.isEmpty() ? currencyRepository.findByCodeIgnoreCase(code).orElseGet(CurrencyEntity::new) : new CurrencyEntity());
        if (cur.getId() == null) {
            if (code.length() < 2 || code.length() > 10) throw new IllegalArgumentException("Mã tiền tệ phải từ 2–10 ký tự (vd USD, EUR)");
            cur.setCode(code);
        } else if (!code.isEmpty() && !code.equalsIgnoreCase(cur.getCode())) {
            if (currencyRepository.findByCodeIgnoreCase(code).isPresent()) throw new IllegalArgumentException("Mã tiền tệ " + code + " đã tồn tại");
            cur.setCode(code);
        }
        if (!name.isEmpty()) cur.setName(name);
        else if (cur.getId() == null) throw new IllegalArgumentException("Tên tiền tệ không được trống");
        if (!symbol.isEmpty()) cur.setSymbol(symbol);
        else if (cur.getId() == null) cur.setSymbol(cur.getCode());

        Object rateRaw = req.get("exchangeRate") != null ? req.get("exchangeRate") : req.get("exchangeRateToVnd");
        if (rateRaw != null && !str(rateRaw).isBlank()) {
            try {
                BigDecimal rate = new BigDecimal(str(rateRaw).trim());
                if (rate.compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException("Tỷ giá quy đổi phải > 0");
                cur.setExchangeRateToVnd(rate);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Tỷ giá không hợp lệ");
            }
        }
        if (req.containsKey("enabled")) {
            boolean en = Boolean.TRUE.equals(req.get("enabled"));
            if (!en && cur.isDefault()) {
                throw new IllegalArgumentException("Không thể tắt loại tiền tệ đang đặt làm mặc định!");
            }
            cur.setEnabled(en);
        }
        if (Boolean.TRUE.equals(req.get("isDefault"))) {
            for (CurrencyEntity other : currencyRepository.findAll()) {
                if (other.isDefault()) {
                    other.setDefault(false);
                    currencyRepository.save(other);
                }
            }
            cur.setDefault(true);
            cur.setEnabled(true);
        }
        cur = currencyRepository.save(cur);
        recordAdminAudit(admin.getUsername(), "CURRENCY", cur.getCode(),
                "Tên: " + cur.getName() + " (" + cur.getSymbol() + ") · Tỷ giá=" + cur.getExchangeRateToVnd()
                        + " · mặc định=" + cur.isDefault() + " · bật=" + cur.isEnabled(),
                clientAddr);
        return adminGetCurrencies();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> adminGetFeedbacks() {
        return reviewRepository.findAllByOrderByIdDesc().stream()
                .filter(r -> r.getUser() != null && !"ADMIN".equalsIgnoreCase(r.getUser().getRole()))
                .map(this::feedbackDto).toList();
    }

    @Transactional
    public List<Map<String, Object>> adminUpdateFeedback(UserEntity admin, Map<String, Object> req, String clientAddr) {
        long fid = num(req.get("feedbackId"));
        ReviewEntity r = reviewRepository.findById(fid)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phản hồi ID=" + fid));
        String cat = str(req.get("category")).trim().toUpperCase(Locale.ROOT);
        if ("BUG".equals(cat) || "SUPPORT".equals(cat) || "FEEDBACK".equals(cat)) {
            r.setCategory(cat);
        }
        String st = str(req.get("status")).trim().toUpperCase(Locale.ROOT);
        if ("OPEN".equals(st) || "IN_PROGRESS".equals(st) || "RESOLVED".equals(st)) {
            r.setStatus(st);
        }
        String reply = str(req.get("adminReply")).trim();
        boolean replySent = false;
        if (req.containsKey("adminReply") && !reply.isEmpty()) {
            r.setAdminReply(reply);
            if ("OPEN".equals(r.getStatus())) r.setStatus("RESOLVED");
            NotificationEntity n = new NotificationEntity();
            n.setUser(r.getUser());
            n.setTitle("Phản hồi hỗ trợ từ Quản trị viên (@" + admin.getUsername() + ")");
            n.setContent("Về góp ý #" + r.getId() + ": " + reply);
            notificationRepository.save(n);
            replySent = true;
        }
        reviewRepository.save(r);
        recordAdminAudit(admin.getUsername(), "FEEDBACK", "@" + r.getUser().getUsername(),
                "Phản hồi #" + r.getId() + " · loại=" + r.getCategory() + " · trạng thái=" + r.getStatus()
                        + (replySent ? " · đã gửi trả lời tới người dùng" : ""),
                clientAddr);
        return adminGetFeedbacks();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> adminSystemOverview(TcpWalletServer server) {
        DateTimeFormatter tsFmt = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");
        List<AdminAuditEntity> allAudits = auditRepository.findTop120ByOrderByIdDesc();
        List<Map<String, Object>> auditLogs = allAudits.stream().map(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("adminUsername", a.getAdminUsername());
            m.put("actionType", a.getActionType());
            m.put("targetLabel", str(a.getTargetLabel()));
            m.put("detail", str(a.getDetail()));
            m.put("clientAddr", str(a.getClientAddr()));
            m.put("createdAt", a.getCreatedAt().atZone(VN_ZONE).format(tsFmt));
            return m;
        }).toList();

        List<Map<String, Object>> adminLogins = auditLogs.stream()
                .filter(a -> "LOGIN".equals(a.get("actionType"))).toList();

        List<Map<String, Object>> notifications = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && !"ADMIN".equalsIgnoreCase(n.getUser().getRole()))
                .sorted(Comparator.comparing(NotificationEntity::getId).reversed())
                .limit(50)
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("username", n.getUser() != null ? n.getUser().getUsername() : "");
                    m.put("title", n.getTitle());
                    m.put("content", n.getContent());
                    m.put("read", n.isRead());
                    m.put("createdAt", n.getCreatedAt().atZone(VN_ZONE).format(tsFmt));
                    return m;
                }).toList();

        List<Map<String, Object>> settings = settingRepository.findAllByOrderBySettingKeyAsc().stream()
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("key", s.getSettingKey());
                    m.put("value", s.getSettingValue());
                    m.put("description", str(s.getDescription()));
                    return m;
                }).toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("auditLogs", auditLogs);
        res.put("userActivities", adminGetUserActivities(Map.of()));
        res.put("adminLogins", adminLogins);
        res.put("notifications", notifications);
        res.put("settings", settings);
        res.put("tcpPort", server.getTcpPort());
        res.put("remoteAdminEnabled", server.isRemoteAdminEnabled());
        return res;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> adminGetUserActivities(Map<String, Object> req) {
        long targetUid = req != null ? num(req.get("userId")) : 0L;
        DateTimeFormatter tsFmt = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");
        List<UserActivityEntity> rows = targetUid > 0
                ? userActivityRepository.findTop60ByUserIdOrderByIdDesc(targetUid)
                : userActivityRepository.findTop120ByOrderByIdDesc();
        return rows.stream().map(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("userId", a.getUserId());
            m.put("username", a.getUsername());
            m.put("actionType", a.getActionType());
            m.put("actionLabel", a.getActionLabel());
            m.put("detail", str(a.getDetail()));
            m.put("packetType", str(a.getPacketType()));
            m.put("clientAddr", str(a.getClientAddr()));
            m.put("createdAt", a.getCreatedAt().atZone(VN_ZONE).format(tsFmt));
            return m;
        }).toList();
    }

    public void recordUserActivityAfterCommand(Long userId,
                                               String username,
                                               String role,
                                               String cmd,
                                               Map<String, Object> req,
                                               String packetType,
                                               String clientAddr) {
        if (username == null || username.isBlank() || "guest".equalsIgnoreCase(username)) return;
        if ("ADMIN".equalsIgnoreCase(role)) return;
        Long resolvedUid = userId != null ? userId
                : userRepository.findByUsernameIgnoreCase(username).map(UserEntity::getId).orElse(null);
        if (resolvedUid == null) return;
        String actionType;
        String actionLabel;
        String detail;
        switch (cmd) {
            case "REGISTER" -> {
                actionType = "REGISTER";
                actionLabel = "Đăng ký tài khoản mới";
                detail = "Khởi tạo ví Wallet & Bank mặc định";
            }
            case "LOGIN" -> {
                actionType = "LOGIN";
                actionLabel = "Đăng nhập hệ thống";
                String cid = req != null ? str(req.get("clientId")).trim() : "";
                detail = cid.isEmpty() ? "Mở phiên TCP Client" : ("Thiết bị: " + cid);
            }
            case "LOGOUT" -> {
                actionType = "LOGOUT";
                actionLabel = "Đăng xuất tài khoản";
                detail = "Đóng phiên làm việc trên Client";
            }
            case "UPDATE_PROFILE" -> {
                actionType = "PROFILE";
                boolean hasAva = req != null && !str(req.get("avatarUrl")).isBlank();
                actionLabel = hasAva ? "Cập nhật ảnh đại diện & hồ sơ" : "Cập nhật thông tin hồ sơ";
                String cur = req != null ? str(req.get("defaultCurrency")).trim() : "";
                detail = cur.isEmpty() ? (hasAva ? "Gửi gói FILE ảnh đại diện" : "Chỉnh sửa tên hiển thị")
                        : ("Tiền tệ mặc định: " + cur);
            }
            case "CHANGE_PASSWORD" -> {
                actionType = "PASSWORD";
                actionLabel = "Đổi mật khẩu đăng nhập";
                detail = "Mã hóa BCrypt mới trên Server";
            }
            case "CREATE_WALLET" -> {
                actionType = "WALLET";
                String wn = req != null ? str(req.get("name")).trim() : "";
                String wt = req != null ? str(req.get("walletType")).trim().toUpperCase(Locale.ROOT) : "CASH";
                String typeVi = "BANK".equals(wt) ? "Ngân hàng" : ("EWALLET".equals(wt) ? "Ví điện tử" : "Tiền mặt");
                actionLabel = "Tạo nguồn tiền mới: " + (wn.isEmpty() ? typeVi : wn);
                detail = "Loại: " + typeVi;
            }
            case "DELETE_WALLET" -> {
                actionType = "WALLET";
                actionLabel = "Xóa ví không còn giao dịch";
                detail = "Ví ID #" + (req != null ? num(req.get("walletId")) : 0);
            }
            case "UPDATE_WALLET" -> {
                actionType = "WALLET";
                String wn = req != null ? str(req.get("name")).trim() : "";
                actionLabel = "Cập nhật thông tin ví" + (wn.isEmpty() ? "" : (": " + wn));
                detail = "Ví ID #" + (req != null ? num(req.get("walletId")) : 0);
            }
            case "TRANSFER" -> {
                actionType = "TRANSFER";
                String fw = req != null ? str(req.get("fromWallet")).trim() : "";
                String tw = req != null ? str(req.get("toWallet")).trim() : "";
                actionLabel = "Chuyển tiền giữa các ví";
                detail = (fw.isEmpty() || tw.isEmpty()) ? "Giao dịch chuyển khoản nội bộ" : ("Từ " + fw + " → " + tw);
            }
            case "ADD_TRANSACTION", "SYNC_TRANSACTIONS" -> {
                actionType = "ADD_TX";
                String cat = req != null ? str(req.get("category")).trim() : "";
                String title = req != null ? str(req.get("title")).trim() : "";
                String tp = req != null ? str(req.get("type")).trim().toUpperCase(Locale.ROOT) : "";
                if (tp.isEmpty() && req != null && num(req.get("amount")) != 0) {
                    tp = num(req.get("amount")) > 0 ? "INCOME" : "EXPENSE";
                }
                boolean hasImg = req != null && (!str(req.get("photoUri")).isBlank() || Boolean.TRUE.equals(req.get("hasReceiptPhoto")));
                String kindVi = "INCOME".equals(tp) ? "Thu nhập" : "Chi tiêu";
                actionLabel = "Thêm giao dịch " + kindVi + (cat.isEmpty() ? "" : (" (" + cat + ")"));
                String wName = req != null ? str(req.get("wallet")).trim() : "";
                detail = (title.isEmpty() ? "" : ("\"" + title + "\""))
                        + (wName.isEmpty() ? "" : (" · Nguồn: " + wName))
                        + (hasImg ? " · Kèm ảnh hóa đơn" : "");
            }
            case "DELETE_TRANSACTION" -> {
                actionType = "DEL_TX";
                actionLabel = "Xóa giao dịch cá nhân";
                detail = "Hoàn tác số dư ví tương ứng";
            }
            case "UPDATE_TRANSACTION" -> {
                actionType = "EDIT_TX";
                String cat = req != null ? str(req.get("category")).trim() : "";
                actionLabel = "Chỉnh sửa giao dịch" + (cat.isEmpty() ? "" : (" (" + cat + ")"));
                detail = "Cập nhật lại giao dịch & cân đối số dư ví";
            }
            case "CREATE_CATEGORY" -> {
                actionType = "CATEGORY";
                String cn = req != null ? str(req.get("name")).trim() : "";
                actionLabel = "Tạo danh mục cá nhân: " + cn;
                detail = "INCOME".equalsIgnoreCase(req != null ? str(req.get("type")) : "") ? "Thu nhập" : "Chi tiêu";
            }
            case "DELETE_CATEGORY" -> {
                actionType = "CATEGORY";
                actionLabel = "Xóa danh mục cá nhân";
                detail = "Danh mục ID #" + (req != null ? num(req.get("categoryId")) : 0);
            }
            case "SET_BUDGET" -> {
                actionType = "BUDGET";
                String cn = req != null ? str(req.get("categoryName")).trim() : "";
                actionLabel = "Đặt hạn mức ngân sách";
                detail = cn.isEmpty() ? "Ngân sách chi tiêu tháng" : ("Danh mục: " + cn);
            }
            case "DELETE_BUDGET" -> {
                actionType = "BUDGET";
                actionLabel = "Xóa hạn mức ngân sách";
                detail = "Ngân sách ID #" + (req != null ? num(req.get("budgetId")) : 0);
            }
            case "SEND_REVIEW" -> {
                actionType = "FEEDBACK";
                String cat = req != null ? str(req.get("category")).trim().toUpperCase(Locale.ROOT) : "FEEDBACK";
                long rt = req != null ? num(req.get("rating")) : 5;
                actionLabel = "Gửi phản hồi / báo lỗi tới Admin";
                detail = "Loại: " + (cat.isEmpty() ? "FEEDBACK" : cat) + " · " + rt + " sao";
            }
            default -> {
                return;
            }
        }
        try {
            UserActivityEntity ua = new UserActivityEntity();
            ua.setUserId(resolvedUid);
            ua.setUsername(username);
            ua.setActionType(actionType);
            ua.setActionLabel(actionLabel);
            ua.setDetail(detail.trim());
            ua.setPacketType(packetType != null ? packetType : "STRING");
            ua.setClientAddr(clientAddr != null ? clientAddr : "");
            userActivityRepository.save(ua);
        } catch (Exception ignored) {}
    }

    @Transactional
    public Map<String, Object> adminUpdateSetting(UserEntity admin, Map<String, Object> req, TcpWalletServer server, String clientAddr) {
        String key = str(req.get("key")).trim();
        String val = str(req.get("value")).trim();
        if (key.isEmpty()) throw new IllegalArgumentException("Thiếu khóa cấu hình");
        AppSettingEntity s = settingRepository.findById(key).orElseGet(() -> {
            AppSettingEntity ns = new AppSettingEntity();
            ns.setSettingKey(key);
            ns.setDescription(str(req.get("description")));
            return ns;
        });
        String oldVal = str(s.getSettingValue());
        s.setSettingValue(val);
        settingRepository.save(s);
        recordAdminAudit(admin.getUsername(), "SETTING", key,
                "Cập nhật cấu hình " + key + ": \"" + oldVal + "\" → \"" + val + "\"", clientAddr);
        return adminSystemOverview(server);
    }

    private void recordAdminAudit(String adminUsername, String actionType, String targetLabel, String detail, String clientAddr) {
        try {
            AdminAuditEntity a = new AdminAuditEntity();
            a.setAdminUsername(adminUsername != null && !adminUsername.isBlank() ? adminUsername : "admin");
            a.setActionType(actionType);
            a.setTargetLabel(targetLabel);
            a.setDetail(detail);
            a.setClientAddr(clientAddr != null ? clientAddr : "");
            auditRepository.save(a);
        } catch (Exception ignored) {}
    }

    private String getSettingVal(String key, String fallback) {
        try {
            return settingRepository.findById(key).map(AppSettingEntity::getSettingValue).orElse(fallback);
        } catch (Exception e) {
            return fallback;
        }
    }

    private CurrencyEntity getDefaultCurrencyEntity() {
        return currencyRepository.findAllByOrderByIdAsc().stream()
                .filter(CurrencyEntity::isDefault)
                .findFirst()
                .or(() -> currencyRepository.findByCodeIgnoreCase("VND"))
                .orElseThrow(() -> new IllegalStateException("Chưa có tiền tệ mặc định"));
    }

    @Transactional
    public Map<String, Object> serverCreateSystemCategory(String name, String type, String colorHex) {
        String cleanName = name != null ? name.trim() : "";
        if (cleanName.isEmpty()) throw new IllegalArgumentException("Tên danh mục không được trống");
        String normType = "INCOME".equalsIgnoreCase(type) ? "INCOME" : "EXPENSE";
        String normColor = (colorHex != null && colorHex.trim().matches("#[0-9a-fA-F]{6}")) ? colorHex.trim() : ("INCOME".equals(normType) ? "#34C759" : "#007AFF");
        CategoryEntity c = new CategoryEntity();
        c.setName(cleanName);
        c.setType(normType);
        c.setColorHex(normColor);
        c.setIconKey("tag");
        c.setSystem(true);
        c.setUser(null);
        return categoryDto(categoryRepository.save(c));
    }

    @Transactional
    public String serverDeleteCategory(long categoryId) {
        CategoryEntity c = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy danh mục ID=" + categoryId));
        String nm = c.getName();
        categoryRepository.delete(c);
        return nm;
    }

    // ==================== HELPERS & DTOs ====================

    private Map<String, Object> buildAuthPayload(UserEntity user, String clientAddr, String clientId) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getUsername(), user.getRole());
        String refreshToken = jwtService.generateRefreshToken(user.getId());
        String nowTs = java.time.LocalTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
        ActiveSession prev = activeSessions.put(user.getId(),
                new ActiveSession(accessToken, user.getUsername(), user.getRole(), clientAddr, clientId, nowTs, System.currentTimeMillis()));
        if (prev != null && !prev.token.equals(accessToken)) {
            rememberRevoked(prev.token);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("accessToken", accessToken);
        payload.put("refreshToken", refreshToken);
        payload.put("expiresIn", jwtService.getExpirationMs());
        payload.put("user", userDto(user));
        monitorService.registerUserAvatar(user.getUsername(), user.getAvatarUrl());
        return payload;
    }

    private WalletEntity resolveOrCreateWallet(UserEntity user, String name) {
        return walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), name)
                .orElseGet(() -> {
                    CurrencyEntity vnd = currencyRepository.findByCodeIgnoreCase("VND").orElseThrow();
                    return createWalletEntity(user, vnd, name, "Bank".equalsIgnoreCase(name) ? "BANK" : "CASH", 0L);
                });
    }

    private WalletEntity createWalletEntity(UserEntity user, CurrencyEntity currency, String name, String type, long balance) {
        WalletEntity w = new WalletEntity();
        w.setUser(user);
        w.setCurrency(currency);
        w.setName(name);
        w.setWalletType(type);
        w.setBalance(balance);
        return walletRepository.save(w);
    }

    private Map<String, Object> userDto(UserEntity user) {
        Map<String, Object> userDto = new LinkedHashMap<>();
        userDto.put("id", user.getId());
        userDto.put("username", user.getUsername());
        userDto.put("email", user.getEmail());
        userDto.put("fullName", user.getFullName());
        userDto.put("avatarUrl", user.getAvatarUrl());
        userDto.put("defaultCurrency", user.getDefaultCurrency());
        userDto.put("appLanguage", user.getAppLanguage());
        userDto.put("voiceLanguage", user.getVoiceLanguage());
        userDto.put("onboardingCompleted", user.isOnboardingCompleted());
        userDto.put("role", user.getRole());
        userDto.put("status", user.getStatus());
        return userDto;
    }

    private Map<String, Object> walletDto(WalletEntity w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.getId());
        m.put("name", w.getName());
        m.put("walletType", w.getWalletType());
        m.put("balance", w.getBalance());
        m.put("currencyCode", w.getCurrency().getCode());
        return m;
    }

    private Map<String, Object> categoryDto(CategoryEntity c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("type", c.getType());
        m.put("iconKey", c.getIconKey());
        m.put("colorHex", c.getColorHex());
        m.put("system", c.isSystem());
        m.put("enabled", c.isEnabled());
        m.put("ownerUsername", c.getUser() != null ? c.getUser().getUsername() : "Hệ thống");
        return m;
    }

    private Map<String, Object> currencyDto(CurrencyEntity c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("code", c.getCode());
        m.put("name", c.getName());
        m.put("symbol", c.getSymbol());
        m.put("exchangeRate", c.getExchangeRateToVnd());
        m.put("isDefault", c.isDefault());
        m.put("enabled", c.isEnabled());
        return m;
    }

    private Map<String, Object> feedbackDto(ReviewEntity r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("userId", r.getUser().getId());
        m.put("username", r.getUser().getUsername());
        m.put("fullName", str(r.getUser().getFullName()));
        m.put("email", str(r.getUser().getEmail()));
        m.put("rating", r.getRating());
        m.put("category", str(r.getCategory()).isEmpty() ? "FEEDBACK" : r.getCategory());
        m.put("status", str(r.getStatus()).isEmpty() ? "OPEN" : r.getStatus());
        m.put("comment", str(r.getComment()));
        m.put("adminReply", str(r.getAdminReply()));
        m.put("createdAt", r.getCreatedAt().atZone(VN_ZONE).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        return m;
    }

    private Map<String, Object> txDto(TransactionEntity tx, String photoUri) {
        String prefix = "u" + tx.getUser().getId() + "_";
        String cleanId = tx.getClientUuid().startsWith(prefix)
                ? tx.getClientUuid().substring(prefix.length())
                : tx.getClientUuid();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", cleanId);
        m.put("serverId", tx.getId());
        m.put("title", tx.getTitle());
        m.put("category", tx.getCategoryName());
        m.put("wallet", tx.getWalletName());
        m.put("type", tx.getType());
        m.put("time", tx.getTxTime());
        m.put("date", tx.getTxDate());
        m.put("amount", tx.getAmount());
        m.put("hasReceiptPhoto", tx.isHasReceiptPhoto());
        m.put("latitude", tx.getLatitude());
        m.put("longitude", tx.getLongitude());
        m.put("locationName", tx.getLocationName());
        m.put("photoUri", photoUri);
        m.put("note", tx.getNote());
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> exportFullDbBackup() {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("exportedAt", Instant.now().atZone(VN_ZONE).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        snap.put("summary", dbSummary());
        snap.put("users", userRepository.findAll().stream().map(this::userDto).toList());
        snap.put("categories", categoryRepository.findAllByOrderByIdAsc().stream().map(this::categoryDto).toList());
        snap.put("wallets", walletRepository.findAll().stream().map(this::walletDto).toList());
        snap.put("budgets", budgetRepository.findAll().stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("userId", b.getUser().getId());
            m.put("category", b.getCategory().getName());
            m.put("limitAmount", b.getLimitAmount());
            m.put("rolloverEnabled", b.isRolloverEnabled());
            m.put("carryOverMode", b.getCarryOverMode());
            m.put("startDate", b.getStartDate());
            return m;
        }).toList());
        snap.put("transactions", transactionRepository.findAll().stream().map(t -> txDto(t, "")).toList());
        return snap;
    }

    private String str(Object o) { return o == null ? "" : String.valueOf(o); }

    private long num(Object o) {
        if (o instanceof Number n) return n.longValue();
        try { return o == null ? 0L : Long.parseLong(String.valueOf(o).trim()); } catch (Exception e) { return 0L; }
    }

    private double dbl(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        try { return o == null ? 0.0 : Double.parseDouble(String.valueOf(o).trim()); } catch (Exception e) { return 0.0; }
    }
}
