package com.mmdu.Placementportal.service;

import com.mmdu.Placementportal.model.Notice;
import com.mmdu.Placementportal.model.User;
import com.mmdu.Placementportal.repository.NoticeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NoticeService {

    private final NoticeRepository noticeRepository;

    public void createNotice(String title, String content,
                             String targetAudience, User postedBy) {
        Notice notice = Notice.builder()
                .title(title)
                .content(content)
                .targetAudience(targetAudience)
                .createdAt(LocalDateTime.now())
                .postedBy(postedBy)
                .build();
        noticeRepository.save(notice);
    }

    public List<Notice> getAllNotices() {
        return noticeRepository.findAllByOrderByCreatedAtDesc();
    }

    public void deleteNotice(Long id) {
        noticeRepository.deleteById(id);
    }

    public List<Notice> getNoticesForAudience(String audience) {
        return noticeRepository
                .findByTargetAudienceInOrderByCreatedAtDesc(
                        List.of(audience, "ALL"));
    }
}