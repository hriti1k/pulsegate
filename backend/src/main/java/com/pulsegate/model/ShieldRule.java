package com.pulsegate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "shield_rules")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShieldRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", unique = true)
    @JsonIgnore
    private Project project;

    @Builder.Default
    private Integer maxRpm = 60;

    @Builder.Default
    private Integer failureThreshold = 5;

    @Builder.Default
    private Integer recoveryTimeoutSec = 15;

    @Column(columnDefinition = "TEXT")
    @Builder.Default
    private String fallbackMessage = "{\"status\":\"protected\",\"message\":\"Service temporarily unavailable. Protected by PulseGate Shield fallback.\"}";
}
