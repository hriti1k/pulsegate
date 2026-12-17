package com.pulsegate.service;

import com.pulsegate.model.DoctorAlert;
import com.pulsegate.model.Project;
import com.pulsegate.model.RequestLog;
import com.pulsegate.repository.DoctorAlertRepository;
import com.pulsegate.repository.ProjectRepository;
import com.pulsegate.repository.RequestLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnomalyDetectionService {

    private final ProjectRepository projectRepo;
    private final RequestLogRepository logRepo;
    private final DoctorAlertRepository alertRepo;

    @Scheduled(fixedRate = 30000)
    public void scanAllProjects() {
        for (Project project : projectRepo.findAll()) {
            analyzeProjectLogs(project);
        }
    }

    public void analyzeProjectLogs(Project project) {
        UUID projectId = project.getId();
        List<RequestLog> recentLogs = logRepo.findByProjectIdAndCreatedAtAfter(
                projectId, LocalDateTime.now().minusMinutes(15));

        if (recentLogs.isEmpty()) return;

        for(boolean realTraffic : new boolean[]{false,true}) {
        Map<String, List<RequestLog>> byEndpoint = recentLogs.stream()
                .filter(l -> Boolean.TRUE.equals(l.getRealTraffic()) == realTraffic)
                .filter(l -> !"FALLBACK_SERVED".equals(l.getActionTaken()) && !"RATE_LIMITED".equals(l.getActionTaken()))
                .collect(Collectors.groupingBy(RequestLog::getEndpoint));

        for (Map.Entry<String, List<RequestLog>> entry : byEndpoint.entrySet()) {
            String endpoint = entry.getKey();
            List<RequestLog> logs = entry.getValue();

            long highLatencyCount = logs.stream().filter(l -> l.getLatencyMs() > 1200).count();
            double avgLatency = logs.stream().mapToLong(RequestLog::getLatencyMs).average().orElse(0);

            if (highLatencyCount >= 2 || avgLatency > 1200) {
                if (!alertRepo.existsByProjectIdAndEndpointAndAlertTypeAndStatusAndRealTraffic(
                        projectId, endpoint, "LATENCY_SPIKE", "ACTIVE", realTraffic)) {
                    DoctorAlert alert = DoctorAlert.builder()
                            .project(project)
                            .realTraffic(realTraffic)
                            .endpoint(endpoint)
                            .alertType("LATENCY_SPIKE")
                            .severity("WARNING")
                            .title("Predictive Warning: Latency Degradation on " + endpoint)
                            .description(String.format(
                                    "Endpoint %s average response time surged to %.0f ms (%d slow requests detected). Potential DB lock, N+1 query, or thread exhaustion before full crash.",
                                    endpoint, avgLatency, highLatencyCount))
                            .status("ACTIVE")
                            .build();
                    alertRepo.save(alert);
                }
            }

            long serverErrors = logs.stream().filter(l -> l.getStatusCode() >= 500).count();
            if (serverErrors >= 3) {
                if (!alertRepo.existsByProjectIdAndEndpointAndAlertTypeAndStatusAndRealTraffic(
                        projectId, endpoint, "ERROR_BURST", "ACTIVE", realTraffic)) {
                    String sampleError = logs.stream()
                            .filter(l -> l.getErrorDetail() != null)
                            .map(RequestLog::getErrorDetail)
                            .findFirst()
                            .orElse("Upstream HTTP 5xx Server Failure");

                    DoctorAlert alert = DoctorAlert.builder()
                            .project(project)
                            .realTraffic(realTraffic)
                            .endpoint(endpoint)
                            .alertType("ERROR_BURST")
                            .severity("CRITICAL")
                            .title("Critical Error Burst Detected on " + endpoint)
                            .description(String.format(
                                    "%d server failures recorded in the last 15 minutes. Sample error: %s",
                                    serverErrors, sampleError))
                            .status("ACTIVE")
                            .build();
                    alertRepo.save(alert);
                }
            }
        }
    }
    }
}
