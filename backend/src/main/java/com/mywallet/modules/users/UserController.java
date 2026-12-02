package com.mywallet.modules.users;

import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserRepository userRepository;

    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public static class OnboardingRequest {
        public String fullName;
        public String avatarUrl;
        public String defaultCurrency;
        public String appLanguage;
        public String voiceLanguage;
        public Boolean onboardingCompleted;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<Map<String, Object>>> me(@AuthenticationPrincipal UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        return ResponseEntity.ok(ApiResponse.ok("Lấy hồ sơ thành công", toDto(user)));
    }

    @PutMapping("/me/onboarding")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateOnboarding(
            @AuthenticationPrincipal UserEntity principal,
            @RequestBody OnboardingRequest req) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        UserEntity user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy người dùng"));

        if (req.fullName != null && !req.fullName.isBlank()) {
            user.setFullName(req.fullName.trim());
        }
        if (req.avatarUrl != null && !req.avatarUrl.isBlank()) {
            user.setAvatarUrl(req.avatarUrl);
        }
        if (req.defaultCurrency != null && !req.defaultCurrency.isBlank()) {
            user.setDefaultCurrency(req.defaultCurrency.trim().toUpperCase());
        }
        if (req.appLanguage != null && !req.appLanguage.isBlank()) {
            user.setAppLanguage(req.appLanguage.trim());
        }
        if (req.voiceLanguage != null && !req.voiceLanguage.isBlank()) {
            user.setVoiceLanguage(req.voiceLanguage.trim());
        }
        if (req.onboardingCompleted != null) {
            user.setOnboardingCompleted(req.onboardingCompleted);
        } else {
            user.setOnboardingCompleted(true);
        }

        user = userRepository.save(user);
        return ResponseEntity.ok(ApiResponse.ok("Cập nhật hồ sơ thành công", toDto(user)));
    }

    private Map<String, Object> toDto(UserEntity user) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", user.getId());
        dto.put("username", user.getUsername());
        dto.put("email", user.getEmail());
        dto.put("fullName", user.getFullName());
        dto.put("avatarUrl", user.getAvatarUrl());
        dto.put("defaultCurrency", user.getDefaultCurrency());
        dto.put("appLanguage", user.getAppLanguage());
        dto.put("voiceLanguage", user.getVoiceLanguage());
        dto.put("onboardingCompleted", user.isOnboardingCompleted());
        return dto;
    }
}
