package com.mmdu.Placementportal.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_postings")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String companyName;
    private String jobRole;
    private String jobDescription;
    private Double ctc;              // in LPA

    // Eligibility
    private Float minCgpa;
    private boolean backlogAllowed = false;
    private String eligibleBranches; // comma separated: "CSE,ECE,IT"
    private String eligibleBatches;  // comma separated: "2023-2027"

    private LocalDate lastDateToApply;
    private String driveMode;        // ONLINE / OFFLINE / HYBRID
    private String status;           // OPEN / CLOSED

    private LocalDateTime createdAt;

    // Who posted this job
    @ManyToOne
    @JoinColumn(name = "posted_by_user_id")
    private User postedBy;
}