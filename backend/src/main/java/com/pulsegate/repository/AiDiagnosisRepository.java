package com.pulsegate.repository;

import com.pulsegate.model.AiDiagnosis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AiDiagnosisRepository extends JpaRepository<AiDiagnosis, Long> {
    boolean existsByProjectIdAndAlertId(UUID projectId,Long alertId);
    List<AiDiagnosis> findTop10ByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
