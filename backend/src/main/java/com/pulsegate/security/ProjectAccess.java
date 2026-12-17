package com.pulsegate.security;

import com.pulsegate.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ProjectAccess {
    private final ProjectRepository projects;
    public void require(UUID id) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !projects.existsByIdAndUserEmail(id, auth.getName())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found");
        }
    }
}
