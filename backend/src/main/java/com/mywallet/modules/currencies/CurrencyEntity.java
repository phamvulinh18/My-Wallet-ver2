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

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getSymbol() { return symbol; }
    public BigDecimal getExchangeRateToVnd() { return exchangeRateToVnd; }
}
