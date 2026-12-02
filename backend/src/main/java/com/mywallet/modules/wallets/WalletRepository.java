package com.mywallet.modules.wallets;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WalletRepository extends JpaRepository<WalletEntity, Long> {
    List<WalletEntity> findByUserIdOrderByIdAsc(Long userId);
    Optional<WalletEntity> findFirstByUserIdAndNameIgnoreCase(Long userId, String name);
}
