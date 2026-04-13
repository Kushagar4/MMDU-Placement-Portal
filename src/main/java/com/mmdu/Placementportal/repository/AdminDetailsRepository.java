package com.mmdu.Placementportal.repository;

import com.mmdu.Placementportal.model.AdminDetails;
import com.mmdu.Placementportal.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AdminDetailsRepository
        extends JpaRepository<AdminDetails, Long> {

    Optional<AdminDetails> findByUser(User user);
    List<AdminDetails> findAllByOrderByIdDesc();
}