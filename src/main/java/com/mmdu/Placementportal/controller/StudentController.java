package com.mmdu.Placementportal.controller;

import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import com.mmdu.Placementportal.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/student")
@RequiredArgsConstructor
public class StudentController {

    private final StudentDetailsRepository studentDetailsRepository;
    private final UserRepository           userRepository;
    private final JobService               jobService;
    private final NoticeService            noticeService;
    private final JobApplicationService    applicationService;
    private final EmailService             emailService;
    private final SmsService               smsService;

    // ── HELPER ────────────────────────────────────────────────────
    private StudentDetails getCurrentStudent(UserDetails ud) {
        User user = userRepository.findByUsername(ud.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return studentDetailsRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Student profile not found"));
    }

    // ══════════════════════════════════════════════════════════════
    //  DASHBOARD
    // ══════════════════════════════════════════════════════════════
    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal UserDetails ud, Model model) {
        StudentDetails student  = getCurrentStudent(ud);
        var allOpenJobs         = jobService.getOpenJobs();
        var eligibleJobs        = allOpenJobs.stream()
                .filter(job -> isEligible(student, job)).toList();
        var notices             = noticeService.getNoticesForAudience("STUDENT");
        var myApplications      = applicationService.getStudentHistory(student.getId());

        long appliedCount       = myApplications.size();
        long shortlistedCount   = myApplications.stream()
                .filter(a -> "SHORTLISTED".equals(a.getStatus())).count();

        model.addAttribute("student",          student);
        model.addAttribute("eligibleJobs",     eligibleJobs);
        model.addAttribute("notices",          notices);
        model.addAttribute("totalJobs",        eligibleJobs.size());
        model.addAttribute("placed",           student.isPlaced());
        model.addAttribute("appliedCount",     appliedCount);
        model.addAttribute("shortlistedCount", shortlistedCount);
        model.addAttribute("recentApps",       myApplications.stream().limit(3).toList());
        return "student/dashboard";
    }

    // ══════════════════════════════════════════════════════════════
    //  JOBS
    // ══════════════════════════════════════════════════════════════
    @GetMapping("/jobs")
    public String jobs(@AuthenticationPrincipal UserDetails ud, Model model) {
        StudentDetails student  = getCurrentStudent(ud);
        var eligibleJobs        = jobService.getOpenJobs().stream()
                .filter(job -> isEligible(student, job)).toList();
        List<Long> appliedJobIds = applicationService
                .getStudentHistory(student.getId())
                .stream().map(a -> a.getJob().getId()).toList();

        model.addAttribute("student",       student);
        model.addAttribute("eligibleJobs",  eligibleJobs);
        model.addAttribute("appliedJobIds", appliedJobIds);
        return "student/jobs";
    }

    // ══════════════════════════════════════════════════════════════
    //  APPLY — with saved/new data option
    // ══════════════════════════════════════════════════════════════
    @PostMapping("/jobs/{jobId}/apply")
    public String applyForJob(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long jobId,
            @RequestParam String applyMode,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String resumeLink,
            @RequestParam(required = false) String linkedinLink,
            @RequestParam(required = false) String githubLink,
            RedirectAttributes ra) {

        StudentDetails student = getCurrentStudent(ud);

        // If new data — update profile first
        if ("new".equals(applyMode)) {
            if (phone        != null && !phone.isBlank())        student.setPhone(phone);
            if (email        != null && !email.isBlank())        student.setEmail(email);
            if (resumeLink   != null)                            student.setResumeLink(resumeLink);
            if (linkedinLink != null)                            student.setLinkedinLink(linkedinLink);
            if (githubLink   != null)                            student.setGithubLink(githubLink);
            studentDetailsRepository.save(student);
        }

        try {
            applicationService.applyForJob(jobId, student.getRollNo());

            // Get job for notification
            String companyName = "the company";
            String jobRole     = "";
            try {
                var job = jobService.getOpenJobs().stream()
                        .filter(j -> j.getId().equals(jobId)).findFirst().orElse(null);
                if (job != null) {
                    companyName = job.getCompanyName();
                    jobRole     = job.getJobRole();
                }
            } catch (Exception ignored) {}

            String name = student.getFullName() != null ? student.getFullName() : student.getRollNo();

            // Email confirmation
            if (student.getEmail() != null && student.getEmail().contains("@")
                    && !student.getEmail().endsWith("@mmdu.student")) {
                emailService.sendSimpleEmail(student.getEmail(),
                        "Application Confirmed — " + companyName,
                        "Dear " + name + ",\n\n" +
                                "Your application for " + companyName + " (" + jobRole + ")" +
                                " has been received successfully.\n\n" +
                                "We will notify you of any updates.\n\n" +
                                "Regards,\nMMDU Training & Placement Department");
            }
            // SMS confirmation
            if (student.getPhone() != null && !student.getPhone().isBlank()) {
                smsService.sendSms(student.getPhone(),
                        "Application confirmed for " + companyName +
                                " - " + jobRole + ". Good luck! - MMDU TPD");
            }

            ra.addFlashAttribute("success", "✅ Applied successfully for " + companyName + "!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/student/jobs";
    }

    // ══════════════════════════════════════════════════════════════
    //  MY APPLICATIONS
    // ══════════════════════════════════════════════════════════════
    @GetMapping("/my-applications")
    public String myApplications(@AuthenticationPrincipal UserDetails ud, Model model) {
        StudentDetails student = getCurrentStudent(ud);
        model.addAttribute("student",      student);
        model.addAttribute("applications", applicationService.getStudentHistory(student.getId()));
        return "student/my-applications";
    }

    // ══════════════════════════════════════════════════════════════
    //  PROFILE — VIEW
    // ══════════════════════════════════════════════════════════════
    @GetMapping("/profile")
    public String profile(@AuthenticationPrincipal UserDetails ud, Model model) {
        model.addAttribute("student", getCurrentStudent(ud));
        return "student/profile";
    }

    // ══════════════════════════════════════════════════════════════
    //  PROFILE — UPDATE (rollNo NEVER changed)
    // ══════════════════════════════════════════════════════════════
    @PostMapping("/profile/update")
    public String updateProfile(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String resumeLink,
            @RequestParam(required = false) String githubLink,
            @RequestParam(required = false) String linkedinLink,
            @RequestParam(required = false) Float percentage10,
            @RequestParam(required = false) Float percentage12,
            RedirectAttributes ra) {

        StudentDetails student = getCurrentStudent(ud);
        // rollNo — intentionally NOT updated
        if (fullName     != null && !fullName.isBlank())    student.setFullName(fullName);
        if (phone        != null && !phone.isBlank())       student.setPhone(phone);
        if (email        != null && !email.isBlank())       student.setEmail(email);
        if (resumeLink   != null)                           student.setResumeLink(resumeLink);
        if (githubLink   != null)                           student.setGithubLink(githubLink);
        if (linkedinLink != null)                           student.setLinkedinLink(linkedinLink);
        if (percentage10 != null)                           student.setPercentage10(percentage10);
        if (percentage12 != null)                           student.setPercentage12(percentage12);
        studentDetailsRepository.save(student);
        ra.addFlashAttribute("success", "✅ Profile updated successfully!");
        return "redirect:/student/profile";
    }

    // ══════════════════════════════════════════════════════════════
    //  CHANGE PASSWORD
    // ══════════════════════════════════════════════════════════════
    @PostMapping("/change-password")
    public String changePassword(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam String oldPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            RedirectAttributes ra) {

        if (!newPassword.equals(confirmPassword)) {
            ra.addFlashAttribute("error", "Passwords do not match.");
            return "redirect:/student/profile";
        }
        try {
            User user = userRepository.findByUsername(ud.getUsername()).orElseThrow();
            var encoder = new org.springframework.security.crypto.bcrypt
                    .BCryptPasswordEncoder(4);
            if (!encoder.matches(oldPassword, user.getPassword())) {
                ra.addFlashAttribute("error", "Current password is incorrect.");
                return "redirect:/student/profile";
            }
            if (newPassword.length() < 6) {
                ra.addFlashAttribute("error", "Password must be at least 6 characters.");
                return "redirect:/student/profile";
            }
            user.setPassword(encoder.encode(newPassword));
            user.setFirstLogin(false);
            userRepository.save(user);
            ra.addFlashAttribute("success", "✅ Password changed successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/student/profile";
    }

    // ══════════════════════════════════════════════════════════════
    //  ELIGIBILITY CHECK
    // ══════════════════════════════════════════════════════════════
    private boolean isEligible(StudentDetails student, JobPosting job) {
        if (job.getMinCgpa() != null && student.getCgpa() != null
                && student.getCgpa() < job.getMinCgpa()) return false;
        if (!job.isBacklogAllowed() && student.isActiveBacklog()) return false;
        if (job.getEligibleBranches() != null && !job.getEligibleBranches().isBlank()) {
            boolean match = false;
            for (String b : job.getEligibleBranches().split(","))
                if (b.trim().equalsIgnoreCase(student.getBranch())) { match = true; break; }
            if (!match) return false;
        }
        if (job.getEligibleBatches() != null && !job.getEligibleBatches().isBlank()) {
            boolean match = false;
            for (String b : job.getEligibleBatches().split(","))
                if (b.trim().equalsIgnoreCase(student.getBatch())) { match = true; break; }
            if (!match) return false;
        }
        return true;
    }
    // ── FIRST LOGIN PAGE ──────────────────────────────────────────
    @GetMapping("/change-password-first")
    public String firstLoginPage(@AuthenticationPrincipal UserDetails ud,
                                 Model model) {
        model.addAttribute("student", getCurrentStudent(ud));
        return "student/change-password-first";
    }

    @PostMapping("/change-password-first")
    public String firstLoginSubmit(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            RedirectAttributes ra) {

        if (!newPassword.equals(confirmPassword)) {
            ra.addFlashAttribute("error", "Passwords do not match.");
            return "redirect:/student/change-password-first";
        }
        if (newPassword.length() < 6) {
            ra.addFlashAttribute("error", "Password must be at least 6 characters.");
            return "redirect:/student/change-password-first";
        }
        try {
            User user = userRepository.findByUsername(ud.getUsername()).orElseThrow();
            var encoder = new org.springframework.security.crypto.bcrypt
                    .BCryptPasswordEncoder(4);
            user.setPassword(encoder.encode(newPassword));
            user.setFirstLogin(false);
            userRepository.save(user);
            ra.addFlashAttribute("success", "✅ Password set! Welcome to MMDU Portal.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/student/dashboard";
    }
}