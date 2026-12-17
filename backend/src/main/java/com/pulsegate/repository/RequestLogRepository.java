package com.pulsegate.repository;

import com.pulsegate.model.RequestLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface RequestLogRepository extends JpaRepository<RequestLog, Long> {
    List<RequestLog> findTop40ByProjectIdOrderByCreatedAtDesc(UUID projectId);
    List<RequestLog> findByProjectIdAndCreatedAtAfter(UUID projectId, LocalDateTime after);
}
