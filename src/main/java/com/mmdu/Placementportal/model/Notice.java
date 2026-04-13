package com.mmdu.Placementportal.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notices")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    @Column(length = 2000)
    private String content;

    private String targetAudience; // ALL / STUDENT / ADMIN

    private LocalDateTime createdAt;

    @ManyToOne
    @JoinColumn(name = "posted_by_user_id")
    private User postedBy;
}