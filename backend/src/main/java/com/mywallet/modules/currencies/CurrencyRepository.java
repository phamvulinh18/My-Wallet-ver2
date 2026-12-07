package com.mywallet.modules.currencies;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CurrencyRepository extends JpaRepository<CurrencyEntity, Long> {
    Optional<CurrencyEntity> findByCodeIgnoreCase(String code);
    List<CurrencyEntity> findAllByOrderByIdAsc();
}
