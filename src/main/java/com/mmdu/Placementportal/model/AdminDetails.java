package com.mmdu.Placementportal.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "admin_details")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String fullName;
    private String department;
    private String phone;

    // Max students this admin can manually create
    private int manualCreationLimit = 30;
    private int manualCreationUsed  = 0;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;
}