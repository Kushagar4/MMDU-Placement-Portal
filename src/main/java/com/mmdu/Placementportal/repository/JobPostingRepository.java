package com.mmdu.Placementportal.repository;

import com.mmdu.Placementportal.model.JobPosting;
import com.mmdu.Placementportal.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobPostingRepository
        extends JpaRepository<JobPosting, Long> {

    // All jobs ordered by latest
    List<JobPosting> findAllByOrderByCreatedAtDesc();

    // Jobs posted by specific admin
    List<JobPosting> findByPostedByOrderByCreatedAtDesc(User postedBy);

    // Open jobs only
    List<JobPosting> findByStatusOrderByCreatedAtDesc(String status);

    // Count open jobs
    long countByStatus(String status);
}