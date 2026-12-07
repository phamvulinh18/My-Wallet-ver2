package com.mywallet.modules.system;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AppSettingRepository extends JpaRepository<AppSettingEntity, String> {
    List<AppSettingEntity> findAllByOrderBySettingKeyAsc();
}
