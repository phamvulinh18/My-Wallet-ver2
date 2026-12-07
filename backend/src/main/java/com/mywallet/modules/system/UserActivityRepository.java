package com.mywallet.modules.system;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface UserActivityRepository extends JpaRepository<UserActivityEntity, Long> {
    List<UserActivityEntity> findTop120ByOrderByIdDesc();
    List<UserActivityEntity> findTop60ByUserIdOrderByIdDesc(Long userId);
    void deleteByUserId(Long userId);
}
