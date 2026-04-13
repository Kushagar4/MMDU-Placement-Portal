package com.mmdu.Placementportal.repository;

import com.mmdu.Placementportal.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository
        extends JpaRepository<JobApplication, Long> {

    // All applications for a specific job
    List<JobApplication> findByJob(JobPosting job);

    // All applications by a specific student
    List<JobApplication> findByStudent(StudentDetails student);

    // Check if student already applied
    Optional<JobApplication> findByJobAndStudent(
            JobPosting job, StudentDetails student);

    // Applications by job and status
    List<JobApplication> findByJobAndStatus(JobPosting job, String status);

    // Count applications per job
    long countByJob(JobPosting job);

    // All applications for jobs posted by a specific admin
    List<JobApplication> findByJob_PostedBy(User postedBy);
}