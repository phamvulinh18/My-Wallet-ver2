package com.mywallet.modules.wallets;

import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import com.mywallet.modules.users.UserEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletRepository walletRepository;

    public WalletController(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listMyWallets(@AuthenticationPrincipal UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        List<Map<String, Object>> items = walletRepository.findByUserIdOrderByIdAsc(user.getId())
                .stream()
                .map(w -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", w.getId());
                    m.put("name", w.getName());
                    m.put("walletType", w.getWalletType());
                    m.put("balance", w.getBalance());
                    m.put("currencyCode", w.getCurrency().getCode());
                    return m;
                }).toList();
        return ResponseEntity.ok(ApiResponse.ok("Danh sách ví tiền", items));
    }
}
