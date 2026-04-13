package com.mmdu.Placementportal.repository;

import com.mmdu.Placementportal.model.StudentDetails;
import com.mmdu.Placementportal.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentDetailsRepository extends JpaRepository<StudentDetails, Long> {

    Optional<StudentDetails> findByRollNo(String rollNo);
    boolean existsByRollNo(String rollNo);
    List<StudentDetails> findAllByOrderByRollNoAsc();
    List<StudentDetails> findByBranch(String branch);
    long countByPlacedTrue();
    long countByBranch(String branch);
    long countByBranchAndPlacedTrue(String branch);
    List<StudentDetails> findByRollNoContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            String rollNo, String fullName);
    Optional<StudentDetails> findByUser(User user);
}