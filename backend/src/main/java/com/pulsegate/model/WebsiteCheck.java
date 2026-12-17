package com.pulsegate.model;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="website_checks", indexes=@Index(name="idx_website_check_project_time",columnList="project_id,checked_at"))
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class WebsiteCheck {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="project_id",nullable=false) private UUID projectId;
 @Column(name="checked_at",nullable=false) private Instant checkedAt;
 @Column(nullable=false) private String status;
 private Integer httpStatus;
 private Long latencyMs;
 private Instant sslExpiresAt;
 private String detail;
}
