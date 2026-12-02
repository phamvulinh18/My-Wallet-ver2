package com.mywallet.modules.transactions;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<TransactionEntity, Long> {
    List<TransactionEntity> findByUserIdOrderByTxDateDescTxTimeDescIdDesc(Long userId);
    Optional<TransactionEntity> findByClientUuidAndUserId(String clientUuid, Long userId);
    Optional<TransactionEntity> findByClientUuid(String clientUuid);
}
