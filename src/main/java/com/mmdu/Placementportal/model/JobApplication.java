package com.mmdu.Placementportal.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_applications",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"job_id", "student_id"}  // one student, one application per job
        ))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Which job
    @ManyToOne
    @JoinColumn(name = "job_id", nullable = false)
    private JobPosting job;

    // Which student
    @ManyToOne
    @JoinColumn(name = "student_id", nullable = false)
    private StudentDetails student;

    // Application status
    // APPLIED → SHORTLISTED → INTERVIEW_SCHEDULED → SELECTED / REJECTED
    @Column(nullable = false)
    private String status = "APPLIED";

    // Interview details (filled when status = INTERVIEW_SCHEDULED)
    private LocalDateTime interviewDateTime;
    private String interviewVenue;   // or meeting link for online

    // When did student apply
    private LocalDateTime appliedAt;

    // Admin remarks (optional)
    private String remarks;
}