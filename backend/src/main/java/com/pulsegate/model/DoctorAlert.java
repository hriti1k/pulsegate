package com.pulsegate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "doctor_alerts")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorAlert {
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
    private String alertType;

    @Column(nullable = false)
    private String severity;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;

    @Builder.Default
    private String status = "ACTIVE";

    // Old rows default to untrusted/demo; only explicitly real traffic can queue repository fixes.
    @Builder.Default private Boolean realTraffic = false;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
