package com.pulsegate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "request_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RequestLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    @JsonIgnore
    private Project project;

    @Column(nullable = false)
    private String endpoint;

    @Column(nullable = false)
    private String httpMethod;

    private String clientIp;

    @Column(nullable = false)
    private Integer statusCode;

    @Column(nullable = false)
    private Long latencyMs;

    @Column(nullable = false)
    private String actionTaken;

    @Column(columnDefinition = "TEXT")
    private String errorDetail;

    // Old rows default to untrusted/demo; only explicitly real traffic can queue repository fixes.
    @Builder.Default private Boolean realTraffic = false;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
