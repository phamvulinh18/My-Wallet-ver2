package com.mywallet.modules.currencies;

import com.mywallet.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/currencies")
public class CurrencyController {

    private final CurrencyRepository currencyRepository;

    public CurrencyController(CurrencyRepository currencyRepository) {
        this.currencyRepository = currencyRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CurrencyEntity>>> listAll() {
        return ResponseEntity.ok(ApiResponse.ok("Danh sách tiền tệ", currencyRepository.findAll()));
    }
}
