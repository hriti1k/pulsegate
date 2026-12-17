package com.pulsegate.repository;

import com.pulsegate.model.UiAuditReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface UiAuditReportRepository extends JpaRepository<UiAuditReport, Long> {
    List<UiAuditReport> findTop10ByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
