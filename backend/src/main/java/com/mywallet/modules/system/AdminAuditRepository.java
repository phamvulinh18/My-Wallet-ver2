package com.mywallet.modules.system;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AdminAuditRepository extends JpaRepository<AdminAuditEntity, Long> {
    List<AdminAuditEntity> findTop120ByOrderByIdDesc();
}
