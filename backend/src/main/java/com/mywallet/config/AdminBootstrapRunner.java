package com.mywallet.config;

import com.mywallet.modules.currencies.CurrencyEntity;
import com.mywallet.modules.currencies.CurrencyRepository;
import com.mywallet.modules.notifications.NotificationEntity;
import com.mywallet.modules.notifications.NotificationRepository;
import com.mywallet.modules.users.UserEntity;
import com.mywallet.modules.users.UserRepository;
import com.mywallet.modules.wallets.WalletEntity;
import com.mywallet.modules.wallets.WalletRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Khởi tạo tài khoản quản trị hệ thống mặc định (admin / Admin@123) trong MySQL nếu chưa tồn tại.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final CurrencyRepository currencyRepository;
    private final WalletRepository walletRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapRunner(UserRepository userRepository,
                                CurrencyRepository currencyRepository,
                                WalletRepository walletRepository,
                                NotificationRepository notificationRepository,
                                PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.currencyRepository = currencyRepository;
        this.walletRepository = walletRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        UserEntity admin = userRepository.findByUsernameIgnoreCase("admin").orElse(null);
        if (admin == null) {
            admin = new UserEntity();
            admin.setUsername("admin");
            admin.setEmail("admin@mywallet.vn");
            admin.setPasswordHash(passwordEncoder.encode("Admin@123"));
            admin.setFullName("Quản trị viên Hệ thống");
            admin.setDefaultCurrency("VND");
            admin.setAppLanguage("vi");
            admin.setVoiceLanguage("vi");
            admin.setOnboardingCompleted(true);
            admin.setRole("ADMIN");
            admin.setStatus("ACTIVE");
            admin = userRepository.save(admin);

            CurrencyEntity vnd = currencyRepository.findByCodeIgnoreCase("VND").orElse(null);
            if (vnd != null) {
                createDefaultWallet(admin, vnd, "Wallet", "CASH");
                createDefaultWallet(admin, vnd, "Bank", "BANK");
            }

            NotificationEntity welcome = new NotificationEntity();
            welcome.setUser(admin);
            welcome.setTitle("Hệ thống Admin sẵn sàng");
            welcome.setContent("Tài khoản quản trị client-to-server đã kích hoạt thành công.");
            welcome.setRead(false);
            notificationRepository.save(welcome);

            log.info("Created default ADMIN account: username=admin, email=admin@mywallet.vn");
        } else if (!"ADMIN".equalsIgnoreCase(admin.getRole())) {
            admin.setRole("ADMIN");
            userRepository.save(admin);
            log.info("Promoted existing 'admin' user to ROLE_ADMIN");
        }
    }

    private void createDefaultWallet(UserEntity user, CurrencyEntity vnd, String name, String type) {
        if (walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), name).isEmpty()) {
            WalletEntity w = new WalletEntity();
            w.setUser(user);
            w.setCurrency(vnd);
            w.setName(name);
            w.setWalletType(type);
            w.setBalance(0L);
            walletRepository.save(w);
        }
    }
}
