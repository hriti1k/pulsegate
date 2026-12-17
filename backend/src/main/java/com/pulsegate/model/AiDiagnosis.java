package com.pulsegate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_diagnoses")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiDiagnosis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    @JsonIgnore
    private Project project;

    private Long alertId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String inputContext;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String rootCause;

    @Column(nullable = false)
    private String probableLayer;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String recommendedFix;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String preventionTip;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
