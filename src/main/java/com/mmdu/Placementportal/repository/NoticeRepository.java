package com.mmdu.Placementportal.repository;

import com.mmdu.Placementportal.model.Notice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NoticeRepository
        extends JpaRepository<Notice, Long> {

    List<Notice> findAllByOrderByCreatedAtDesc();
    List<Notice> findByTargetAudienceInOrderByCreatedAtDesc(
            List<String> audiences);
}