package com.mywallet.modules.auth;

import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import com.mywallet.modules.currencies.CurrencyEntity;
import com.mywallet.modules.currencies.CurrencyRepository;
import com.mywallet.modules.users.UserEntity;
import com.mywallet.modules.users.UserRepository;
import com.mywallet.modules.wallets.WalletEntity;
import com.mywallet.modules.wallets.WalletRepository;
import com.mywallet.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final CurrencyRepository currencyRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(UserRepository userRepository,
                          CurrencyRepository currencyRepository,
                          WalletRepository walletRepository,
                          PasswordEncoder passwordEncoder,
                          JwtService jwtService) {
        this.userRepository = userRepository;
        this.currencyRepository = currencyRepository;
        this.walletRepository = walletRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public static class RegisterRequest {
        @NotBlank(message = "Vui lòng nhập tên đăng nhập")
        @Size(min = 3, max = 80, message = "Tên đăng nhập từ 3-80 ký tự")
        public String username;

        @NotBlank(message = "Vui lòng nhập email")
        @Email(message = "Email không hợp lệ")
        public String email;

        @NotBlank(message = "Vui lòng nhập mật khẩu")
        @Size(min = 6, max = 100, message = "Mật khẩu tối thiểu 6 ký tự")
        public String password;

        public String fullName;
    }

    public static class LoginRequest {
        @NotBlank(message = "Vui lòng nhập email hoặc tên đăng nhập")
        public String identifier;

        @NotBlank(message = "Vui lòng nhập mật khẩu")
        public String password;
    }

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "UP");
        m.put("database", "my_wallet_db");
        return ResponseEntity.ok(ApiResponse.ok("Backend sẵn sàng", m));
    }

    @PostMapping("/register")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> register(@Valid @RequestBody RegisterRequest req) {
        String cleanUser = req.username.trim();
        String cleanEmail = req.email.trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(cleanUser)) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_EXISTS", "Tên đăng nhập đã tồn tại");
        }
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email đã được đăng ký");
        }

        UserEntity user = new UserEntity();
        user.setUsername(cleanUser);
        user.setEmail(cleanEmail);
        user.setPasswordHash(passwordEncoder.encode(req.password));
        user.setFullName((req.fullName != null && !req.fullName.isBlank()) ? req.fullName.trim() : cleanUser);
        user.setOnboardingCompleted(false);
        user = userRepository.save(user);

        CurrencyEntity vnd = currencyRepository.findByCodeIgnoreCase("VND")
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "MISSING_CURRENCY", "Thiếu tiền tệ VND"));

        WalletEntity cash = new WalletEntity();
        cash.setUser(user);
        cash.setCurrency(vnd);
        cash.setName("Wallet");
        cash.setWalletType("CASH");
        cash.setBalance(0L);
        walletRepository.save(cash);

        WalletEntity bank = new WalletEntity();
        bank.setUser(user);
        bank.setCurrency(vnd);
        bank.setName("Bank");
        bank.setWalletType("BANK");
        bank.setBalance(0L);
        walletRepository.save(bank);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đăng ký tài khoản thành công", buildAuthPayload(user)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, Object>>> login(@Valid @RequestBody LoginRequest req) {
        String id = req.identifier.trim();
        UserEntity user = userRepository.findByEmailIgnoreCase(id)
                .or(() -> userRepository.findByUsernameIgnoreCase(id))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Tài khoản hoặc mật khẩu không đúng"));

        if (!passwordEncoder.matches(req.password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Tài khoản hoặc mật khẩu không đúng");
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_LOCKED", "Tài khoản đang bị khóa");
        }

        return ResponseEntity.ok(ApiResponse.ok("Đăng nhập thành công", buildAuthPayload(user)));
    }

    private Map<String, Object> buildAuthPayload(UserEntity user) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getUsername(), user.getRole());
        String refreshToken = jwtService.generateRefreshToken(user.getId());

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

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", accessToken);
        data.put("refreshToken", refreshToken);
        data.put("expiresIn", jwtService.getExpirationMs());
        data.put("user", userDto);
        return data;
    }
}
