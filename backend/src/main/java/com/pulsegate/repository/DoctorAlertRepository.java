package com.pulsegate.repository;

import com.pulsegate.model.DoctorAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DoctorAlertRepository extends JpaRepository<DoctorAlert, Long> {
    List<DoctorAlert> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
    boolean existsByProjectIdAndEndpointAndAlertTypeAndStatusAndRealTraffic(UUID projectId,String endpoint,String alertType,String status,Boolean realTraffic);
    boolean existsByProjectIdAndEndpointAndAlertTypeAndStatus(UUID projectId, String endpoint, String alertType, String status);
}
