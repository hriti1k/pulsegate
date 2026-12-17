package com.pulsegate.repository;

import com.pulsegate.model.IncidentMemory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface IncidentMemoryRepository extends JpaRepository<IncidentMemory, Long> {
    List<IncidentMemory> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
