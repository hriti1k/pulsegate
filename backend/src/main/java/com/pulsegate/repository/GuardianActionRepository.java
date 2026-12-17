package com.pulsegate.repository;

import com.pulsegate.model.GuardianAction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface GuardianActionRepository extends JpaRepository<GuardianAction, Long> {
    List<GuardianAction> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
