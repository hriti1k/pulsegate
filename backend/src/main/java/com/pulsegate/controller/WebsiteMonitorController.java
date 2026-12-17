package com.pulsegate.controller;
import com.pulsegate.repository.ProjectRepository;
import com.pulsegate.security.ProjectAccess;
import com.pulsegate.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/projects/{id}/website-health") @RequiredArgsConstructor
public class WebsiteMonitorController {
 private final ProjectAccess access;
 private final ProjectRepository projects;
 private final WebsiteMonitoringService monitoring;
 private final OutboundClient outbound;
 @GetMapping public Map<String,Object> overview(@PathVariable UUID id){access.require(id);var out=monitoring.overview(id);out.put("gatewayApproved",outbound.isApprovedHost(projects.findById(id).orElseThrow().getTargetUrl()));return out;}
}
