package com.pulsegate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "projects")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Project {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @JsonIgnore
    private User user;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String targetUrl;

    @Column(unique = true, nullable = false)
    private String apiKey;

    @Builder.Default
    private String environment = "PRODUCTION";

    @Builder.Default private String fixMode = "SUGGEST";
    @Builder.Default private Boolean healingPaused = false;
    private String healingRepository;
    @Builder.Default private LocalDateTime createdAt = LocalDateTime.now();
}
