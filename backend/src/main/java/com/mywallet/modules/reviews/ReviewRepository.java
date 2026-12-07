package com.mywallet.modules.reviews;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ReviewRepository extends JpaRepository<ReviewEntity, Long> {
    List<ReviewEntity> findByUserIdOrderByIdDesc(Long userId);
    List<ReviewEntity> findAllByOrderByIdDesc();
}
