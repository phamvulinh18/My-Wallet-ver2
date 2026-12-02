package com.mywallet.modules.transactionimages;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TransactionImageRepository extends JpaRepository<TransactionImageEntity, Long> {
    List<TransactionImageEntity> findByTransactionIdIn(List<Long> transactionIds);
}
