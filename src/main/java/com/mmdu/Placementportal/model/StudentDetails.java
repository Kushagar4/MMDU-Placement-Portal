package com.mmdu.Placementportal.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "student_details")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String rollNo;

    private String fullName;
    private String branch;
    private String batch;        // e.g. "2023-2027"
    private String section;
    private String dateOfBirth;  // ddMMyyyy — default password

    // Academic
    private String email;
    private String phone;
    private Float cgpa;
    private boolean activeBacklog = false;
    private int noofBacklog = 0;
    private Float percentage10;
    private Float percentage12;

    // Placement
    private String resumeLink;
    private String githubLink;
    private String linkedinLink;
    private boolean placed = false;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
}