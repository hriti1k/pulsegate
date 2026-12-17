package com.pulsegate.repository;

import com.pulsegate.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    List<Project> findByUserId(Long userId);
    boolean existsByIdAndUserEmail(UUID id, String email);
}
