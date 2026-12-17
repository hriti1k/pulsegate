package com.pulsegate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ui_audit_reports")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UiAuditReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    @JsonIgnore
    private Project project;

    @Column(nullable = false)
    private String screenName;

    @Column(nullable = false)
    private String sourceType; // CODE, URL

    @Column(nullable = false)
    private Integer craftScore; // 0 - 100

    @Column(columnDefinition = "TEXT", nullable = false)
    private String slopFindings;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String designDirection;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String originalCode;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String polishedCode;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
