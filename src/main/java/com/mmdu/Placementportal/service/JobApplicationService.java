package com.mmdu.Placementportal.service;

import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class JobApplicationService {

    private final JobApplicationRepository  applicationRepository;
    private final JobPostingRepository      jobPostingRepository;
    private final StudentDetailsRepository  studentDetailsRepository;
    private final EmailService              emailService;
    private final SmsService                smsService;

    // ── STUDENT APPLIES ───────────────────────────────────────────
    public void applyForJob(Long jobId, String rollNo) {

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found"));

        if ("CLOSED".equals(job.getStatus()))
            throw new RuntimeException("This drive is closed.");

        StudentDetails student = studentDetailsRepository.findByRollNo(rollNo)
                .orElseThrow(() -> new RuntimeException("Student not found"));

        if (applicationRepository.findByJobAndStudent(job, student).isPresent())
            throw new RuntimeException("You have already applied for this job.");

        if (job.getMinCgpa() != null && student.getCgpa() != null
                && student.getCgpa() < job.getMinCgpa())
            throw new RuntimeException(
                    "Your CGPA (" + student.getCgpa() +
                            ") is below the minimum required (" + job.getMinCgpa() + ").");

        if (!job.isBacklogAllowed() && student.isActiveBacklog())
            throw new RuntimeException(
                    "Students with active backlogs are not eligible for this drive.");

        if (job.getEligibleBranches() != null
                && !job.getEligibleBranches().isBlank()
                && !job.getEligibleBranches().equalsIgnoreCase("ALL")) {
            boolean branchEligible = List.of(job.getEligibleBranches().split(","))
                    .stream()
                    .map(String::trim)
                    .anyMatch(b -> b.equalsIgnoreCase(student.getBranch()));
            if (!branchEligible)
                throw new RuntimeException(
                        "Your branch (" + student.getBranch() +
                                ") is not eligible for this drive.");
        }

        JobApplication application = JobApplication.builder()
                .job(job)
                .student(student)
                .status("APPLIED")
                .appliedAt(LocalDateTime.now())
                .build();
        applicationRepository.save(application);
    }

    // ── APPLY VIA USER (called from StudentApiController) ─────────
    public void apply(User user, Long jobId) {
        StudentDetails student = studentDetailsRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Student profile not found"));
        applyForJob(jobId, student.getRollNo());
    }

    // ── GET APPLICATIONS BY USER (called from StudentApiController) ──
    public List<JobApplication> getByStudent(User user) {
        StudentDetails student = studentDetailsRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Student profile not found"));
        return applicationRepository.findByStudent(student);
    }

    // ── VIEW APPLICANTS FOR A JOB ─────────────────────────────────
    public List<JobApplication> getApplicantsForJob(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found"));
        return applicationRepository.findByJob(job);
    }

    // ── VIEW BY STATUS ────────────────────────────────────────────
    public List<JobApplication> getApplicantsByStatus(Long jobId, String status) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found"));
        return applicationRepository.findByJobAndStatus(job, status);
    }

    // ── SHORTLIST ─────────────────────────────────────────────────
    public void shortlistStudent(Long applicationId) {
        JobApplication app = getApplicationById(applicationId);
        app.setStatus("SHORTLISTED");
        applicationRepository.save(app);

        String email   = app.getStudent().getEmail();
        String phone   = app.getStudent().getPhone();
        String name    = app.getStudent().getFullName();
        String company = app.getJob().getCompanyName();

        if (email != null) {
            emailService.sendSimpleEmail(email,
                    "Shortlisted - " + company,
                    "Dear " + name + ",\n\n" +
                            "Congratulations! You have been SHORTLISTED for " +
                            company + " (" + app.getJob().getJobRole() + ").\n\n" +
                            "Please check the portal for further updates.\n\n" +
                            "Regards,\nMMDU Training & Placement Department");
        }
        if (phone != null) {
            smsService.sendSms(phone,
                    "Congratulations " + name + "! You are shortlisted for " +
                            company + ". Check portal for details. - MMDU TPD");
        }
    }

    // ── SCHEDULE INTERVIEW ────────────────────────────────────────
    public void scheduleInterview(Long applicationId,
                                  LocalDateTime interviewDateTime,
                                  String venue) {
        JobApplication app = getApplicationById(applicationId);
        app.setStatus("INTERVIEW_SCHEDULED");
        app.setInterviewDateTime(interviewDateTime);
        app.setInterviewVenue(venue);
        applicationRepository.save(app);

        String email   = app.getStudent().getEmail();
        String phone   = app.getStudent().getPhone();
        String name    = app.getStudent().getFullName();
        String company = app.getJob().getCompanyName();

        if (email != null) {
            emailService.sendSimpleEmail(email,
                    "Interview Scheduled - " + company,
                    "Dear " + name + ",\n\n" +
                            "Your interview for " + company + " has been scheduled.\n\n" +
                            "Date & Time : " + interviewDateTime + "\n" +
                            "Venue       : " + venue + "\n\n" +
                            "Please be on time and carry all required documents.\n\n" +
                            "Regards,\nMMDU Training & Placement Department");
        }
        if (phone != null) {
            smsService.sendSms(phone,
                    "Interview for " + company + " scheduled on " +
                            interviewDateTime + " at " + venue +
                            ". Best of luck! - MMDU TPD");
        }
    }

    // ── MARK SELECTED ─────────────────────────────────────────────
    public void markSelected(Long applicationId) {
        JobApplication app = getApplicationById(applicationId);
        app.setStatus("SELECTED");
        applicationRepository.save(app);

        StudentDetails student = app.getStudent();
        student.setPlaced(true);
        studentDetailsRepository.save(student);

        String email   = app.getStudent().getEmail();
        String phone   = app.getStudent().getPhone();
        String name    = app.getStudent().getFullName();
        String company = app.getJob().getCompanyName();
        Double ctc     = app.getJob().getCtc();

        if (email != null) {
            emailService.sendSimpleEmail(email,
                    "Selected - " + company,
                    "Dear " + name + ",\n\n" +
                            "Congratulations! You have been SELECTED by " + company + "!\n\n" +
                            "CTC : " + (ctc != null ? ctc + " LPA" : "As per company norms") +
                            "\n\nThe placement team will share further joining details soon.\n\n" +
                            "Regards,\nMMDU Training & Placement Department");
        }
        if (phone != null) {
            smsService.sendSms(phone,
                    "Congratulations " + name + "! You are SELECTED by " +
                            company + ". - MMDU TPD");
        }
    }

    // ── REJECT ────────────────────────────────────────────────────
    public void rejectApplication(Long applicationId, String remarks) {
        JobApplication app = getApplicationById(applicationId);
        app.setStatus("REJECTED");
        app.setRemarks(remarks);
        applicationRepository.save(app);

        String email   = app.getStudent().getEmail();
        String name    = app.getStudent().getFullName();
        String company = app.getJob().getCompanyName();

        if (email != null) {
            emailService.sendSimpleEmail(email,
                    "Application Update - " + company,
                    "Dear " + name + ",\n\n" +
                            "Thank you for appearing in the selection process for " +
                            company + ".\n\n" +
                            "We regret to inform you that you have not been selected " +
                            "this time. Please keep working hard and look out for " +
                            "upcoming opportunities.\n\n" +
                            "Regards,\nMMDU Training & Placement Department");
        }
    }

    // ── STUDENT APPLICATION HISTORY ───────────────────────────────
    public List<JobApplication> getStudentHistory(Long studentId) {
        StudentDetails student = studentDetailsRepository.findById(studentId)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        return applicationRepository.findByStudent(student);
    }

    // ── ALL APPLICATIONS FOR ADMIN'S JOBS ─────────────────────────
    public List<JobApplication> getApplicationsForAdmin(User admin) {
        return applicationRepository.findByJob_PostedBy(admin);
    }

    // ── HELPER ────────────────────────────────────────────────────
    public JobApplication getApplicationById(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Application not found"));
    }
}