package com.mywallet.modules.budgets;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<BudgetEntity, Long> {
    List<BudgetEntity> findByUserIdOrderByIdAsc(Long userId);
    Optional<BudgetEntity> findFirstByUserIdAndCategoryId(Long userId, Long categoryId);
}
