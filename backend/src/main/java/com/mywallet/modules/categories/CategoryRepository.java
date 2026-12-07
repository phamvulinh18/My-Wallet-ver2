package com.mywallet.modules.categories;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {
    Optional<CategoryEntity> findFirstByNameIgnoreCase(String name);
    List<CategoryEntity> findByIsSystemTrueOrUserIdOrderByIdAsc(Long userId);
    List<CategoryEntity> findAllByOrderByIdAsc();
}
