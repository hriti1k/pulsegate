package com.pulsegate.repository;
import com.pulsegate.model.HealingJob;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface HealingJobRepository extends JpaRepository<HealingJob,UUID>{
 List<HealingJob> findTop100ByProjectIdOrderByCreatedAtDesc(UUID projectId);
 boolean existsByProjectIdAndAlertId(UUID projectId,Long alertId);
}
