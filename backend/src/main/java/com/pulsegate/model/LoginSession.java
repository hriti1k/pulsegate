package com.pulsegate.model;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Data @NoArgsConstructor @AllArgsConstructor @Builder
public class LoginSession {
 @Id private UUID id;
 @Column(nullable=false) private String email;
 @Column(unique=true,nullable=false) private String refreshHash;
 @Column(nullable=false) private Instant expiresAt;
}
