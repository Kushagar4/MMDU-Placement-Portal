package com.mmdu.Placementportal.service;

import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class JobService {

    private final JobPostingRepository     jobPostingRepository;
    private final StudentDetailsRepository studentDetailsRepository;
    private final EmailService             emailService;
    // Ye fields inject karo class mein
    private final SmsService smsService;
//    private final StudentDetailsRepository studentDetailsRepository;
    private final AdminDetailsRepository adminDetailsRepository;

    // ── CREATE JOB ────────────────────────────────────────────────
    public JobPosting createJob(JobPosting job, User postedBy) {
        job.setPostedBy(postedBy);
        job.setStatus("OPEN");
        job.setCreatedAt(LocalDateTime.now());
        JobPosting saved = jobPostingRepository.save(job);

        // Notify eligible students
        notifyEligibleStudents(saved);
        return saved;
    }

    // ── UPDATE JOB ────────────────────────────────────────────────
    public JobPosting updateJob(Long jobId, JobPosting updated, User requestedBy) {
        JobPosting existing = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found"));

        // Only owner or superadmin can edit
        if (!existing.getPostedBy().getId().equals(requestedBy.getId())
                && !requestedBy.getRole().equals(Role.ROLE_SUPERADMIN)) {
            throw new RuntimeException("Access denied: You can only edit your own jobs");
        }

        existing.setCompanyName(updated.getCompanyName());
        existing.setJobRole(updated.getJobRole());
        existing.setJobDescription(updated.getJobDescription());
        existing.setCtc(updated.getCtc());
        existing.setMinCgpa(updated.getMinCgpa());
        existing.setBacklogAllowed(updated.isBacklogAllowed());
        existing.setEligibleBranches(updated.getEligibleBranches());
        existing.setEligibleBatches(updated.getEligibleBatches());
        existing.setLastDateToApply(updated.getLastDateToApply());
        existing.setDriveMode(updated.getDriveMode());

        return jobPostingRepository.save(existing);
    }

    // ── DELETE JOB ────────────────────────────────────────────────
    public void deleteJob(Long jobId, User requestedBy) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found"));

        if (!job.getPostedBy().getId().equals(requestedBy.getId())
                && !requestedBy.getRole().equals(Role.ROLE_SUPERADMIN)) {
            throw new RuntimeException("Access denied: You can only delete your own jobs");
        }

        jobPostingRepository.delete(job);
    }

    // ── CLOSE JOB ────────────────────────────────────────────────
    public void closeJob(Long jobId, User requestedBy) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found"));

        if (!job.getPostedBy().getId().equals(requestedBy.getId())
                && !requestedBy.getRole().equals(Role.ROLE_SUPERADMIN)) {
            throw new RuntimeException("Access denied");
        }

        job.setStatus("CLOSED");
        jobPostingRepository.save(job);
    }

    // ── GET ALL JOBS (SuperAdmin) ─────────────────────────────────
    public List<JobPosting> getAllJobs() {
        return jobPostingRepository.findAllByOrderByCreatedAtDesc();
    }

    // ── GET MY JOBS (Admin) ───────────────────────────────────────
    public List<JobPosting> getJobsByAdmin(User admin) {
        return jobPostingRepository.findByPostedByOrderByCreatedAtDesc(admin);
    }

    // ── GET OPEN JOBS (Student) ───────────────────────────────────
    public List<JobPosting> getOpenJobs() {
        return jobPostingRepository.findByStatusOrderByCreatedAtDesc("OPEN");
    }

    // ── NOTIFY ELIGIBLE STUDENTS ──────────────────────────────────
    private void notifyEligibleStudents(JobPosting job) {
        List<StudentDetails> allStudents =
                studentDetailsRepository.findAllByOrderByRollNoAsc();

        String[] eligibleBranches = job.getEligibleBranches() != null
                ? job.getEligibleBranches().split(",") : new String[]{};

        for (StudentDetails student : allStudents) {

            // Check CGPA
            if (student.getCgpa() != null
                    && job.getMinCgpa() != null
                    && student.getCgpa() < job.getMinCgpa()) continue;

            // Check backlog
            if (!job.isBacklogAllowed() && student.isActiveBacklog()) continue;

            // Check branch
            if (eligibleBranches.length > 0) {
                boolean branchMatch = false;
                for (String b : eligibleBranches) {
                    if (b.trim().equalsIgnoreCase(student.getBranch())) {
                        branchMatch = true;
                        break;
                    }
                }
                if (!branchMatch) continue;
            }

            // Send email if student has real email
            String email = student.getEmail();
            if (email != null && email.contains("@")
                    && !email.endsWith("@mmdu.student")) {
                emailService.sendSimpleEmail(
                        email,
                        "New Job Alert: " + job.getCompanyName() + " — " + job.getJobRole(),
                        "Dear Student,\n\n" +
                                "A new job drive has been posted on MMDU Placement Portal.\n\n" +
                                "Company  : " + job.getCompanyName() + "\n" +
                                "Role     : " + job.getJobRole() + "\n" +
                                "CTC      : " + job.getCtc() + " LPA\n" +
                                "Min CGPA : " + job.getMinCgpa() + "\n" +
                                "Last Date: " + job.getLastDateToApply() + "\n\n" +
                                "Login to apply: http://localhost:8081/login\n\n" +
                                "Regards,\nMMDU Placement Department"
                );
            }
        }
    }
    private void sendNoticeSmsToAll(Notice notice, String targetAudience) {
        String message = String.format(
                "📢 New Notice: %s. %s Login to MMDU Placement Portal for details.",
                notice.getTitle(),
                notice.getContent().length() > 60
                        ? notice.getContent().substring(0, 60) + "..."
                        : notice.getContent()
        );

        boolean toStudents = targetAudience.equalsIgnoreCase("ALL")
                || targetAudience.equalsIgnoreCase("STUDENTS");
        boolean toAdmins   = targetAudience.equalsIgnoreCase("ALL")
                || targetAudience.equalsIgnoreCase("ADMINS");

        if (toStudents) {
            studentDetailsRepository.findAll().forEach(student -> {
                if (student.getPhone() != null && !student.getPhone().isBlank()) {
                    smsService.sendSms(student.getPhone(), message);
                }
            });
        }

        if (toAdmins) {
            adminDetailsRepository.findAll().forEach(admin -> {
                if (admin.getPhone() != null && !admin.getPhone().isBlank()) {
                    smsService.sendSms(admin.getPhone(), message);
                }
            });
        }
    }

    public List<JobPosting> getEligibleJobs(User user) {
        // return all active jobs, or filter by user's eligibility criteria
        return jobPostingRepository.findAll(); // adjust as needed
    }
}