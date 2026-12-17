package com.pulsegate.model;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Data @NoArgsConstructor @AllArgsConstructor @Builder
@Table(uniqueConstraints=@UniqueConstraint(columnNames={"project_id","alert_id"}))
public class HealingJob {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="project_id",nullable=false) private UUID projectId;
 @Column(name="alert_id",nullable=false) private Long alertId;
 private String alertType;
 private String endpoint;
 @Column(columnDefinition="TEXT") private String context;
 private String repository;
 @Builder.Default private String status="QUEUED";
 private String filePath;
 @Column(columnDefinition="TEXT") private String beforeContent;
 @Column(columnDefinition="TEXT") private String afterContent;
 private String baseCommit;
 private String branch;
 @Column(columnDefinition="TEXT") private String detail;
 @Builder.Default private Instant createdAt=Instant.now();
 private Instant updatedAt;
}
