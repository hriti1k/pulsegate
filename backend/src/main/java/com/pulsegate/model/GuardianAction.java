package com.pulsegate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "guardian_actions")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GuardianAction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    @JsonIgnore
    private Project project;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String filePath;

    @Column(nullable = false)
    private String sourceModule; // PULSEGATE_DOCTOR, PULSEGATE_POLISH, AI_AGENT

    @Column(columnDefinition = "TEXT", nullable = false)
    private String beforeContent;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String afterContent;

    @Column(columnDefinition = "TEXT")
    private String secretWarning;

    @Builder.Default
    private String status = "PENDING"; // PENDING, APPROVED, REJECTED, ROLLED_BACK

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime reviewedAt;
}
