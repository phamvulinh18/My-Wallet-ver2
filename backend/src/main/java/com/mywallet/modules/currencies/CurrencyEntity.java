package com.mywallet.modules.currencies;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "TienTe")
public class CurrencyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 12)
    private String symbol;

    @Column(name = "exchange_rate_to_vnd", nullable = false, precision = 18, scale = 4)
    private BigDecimal exchangeRateToVnd = BigDecimal.ONE;

    @Column(name = "is_default", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean isDefault = false;

    @Column(name = "is_enabled", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean isEnabled = true;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public BigDecimal getExchangeRateToVnd() { return exchangeRateToVnd; }
    public void setExchangeRateToVnd(BigDecimal exchangeRateToVnd) { this.exchangeRateToVnd = exchangeRateToVnd; }
    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }
    public boolean isEnabled() { return isEnabled; }
    public void setEnabled(boolean enabled) { isEnabled = enabled; }
}
