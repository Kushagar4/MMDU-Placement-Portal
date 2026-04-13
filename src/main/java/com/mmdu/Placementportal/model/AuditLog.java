package com.mmdu.Placementportal.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String action;       // e.g. "CREATE_JOB", "DELETE_ADMIN"
    private String performedBy;  // username
    private String details;      // extra info
    private String role;         // ROLE_ADMIN, ROLE_SUPERADMIN

    private LocalDateTime createdAt;
}