package com.pulsegate.repository;

import com.pulsegate.model.ShieldRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ShieldRuleRepository extends JpaRepository<ShieldRule, Long> {
    Optional<ShieldRule> findByProjectId(UUID projectId);
}
