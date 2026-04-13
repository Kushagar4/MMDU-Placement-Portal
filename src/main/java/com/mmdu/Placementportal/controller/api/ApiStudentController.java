package com.mmdu.Placementportal.controller.api;

import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import com.mmdu.Placementportal.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
@RequiredArgsConstructor
public class ApiStudentController {

    private final StudentDetailsRepository studentDetailsRepository;
    private final UserRepository           userRepository;
    private final JobService               jobService;
    private final JobApplicationService    applicationService;
    private final NoticeService            noticeService;

    private StudentDetails getCurrentStudent(UserDetails ud) {
        User user = userRepository.findByUsername(ud.getUsername()).orElseThrow();
        return studentDetailsRepository.findByUser(user).orElseThrow();
    }

    private boolean isEligible(StudentDetails s, JobPosting job) {
        if (job.getMinCgpa() != null && s.getCgpa() != null
                && s.getCgpa() < job.getMinCgpa()) return false;
        if (!job.isBacklogAllowed() && s.isActiveBacklog()) return false;
        if (job.getEligibleBranches() != null && !job.getEligibleBranches().isBlank()) {
            boolean match = false;
            for (String b : job.getEligibleBranches().split(","))
                if (b.trim().equalsIgnoreCase(s.getBranch())) { match = true; break; }
            if (!match) return false;
        }
        return true;
    }

    // ── DASHBOARD ─────────────────────────────────────────────────
    @GetMapping("/dashboard")
    public ResponseEntity<?> dashboard(@AuthenticationPrincipal UserDetails ud) {
        StudentDetails student = getCurrentStudent(ud);
        var myApps       = applicationService.getStudentHistory(student.getId());
        var eligibleJobs = jobService.getOpenJobs().stream()
                .filter(j -> isEligible(student, j)).toList();

        HashMap<String, Object> data = new HashMap<>();
        data.put("studentName",      student.getFullName() != null
                ? student.getFullName() : student.getRollNo());
        data.put("rollNo",           student.getRollNo());
        data.put("branch",           student.getBranch()  != null ? student.getBranch()  : "");
        data.put("cgpa",             student.getCgpa()    != null ? student.getCgpa()    : 0);
        data.put("placed",           student.isPlaced());
        data.put("totalJobs",        eligibleJobs.size());
        data.put("appliedCount",     myApps.size());
        data.put("shortlistedCount", myApps.stream()
                .filter(a -> "SHORTLISTED".equals(a.getStatus())).count());
        data.put("notices", noticeService.getNoticesForAudience("STUDENT")
                .stream().limit(5).map(n -> Map.of(
                        "title",   n.getTitle(),
                        "content", n.getContent()
                )).toList());
        data.put("recentApps", myApps.stream().limit(3).map(a -> {
            HashMap<String, Object> app = new HashMap<>();
            app.put("companyName", a.getJob().getCompanyName());
            app.put("jobRole",     a.getJob().getJobRole());
            app.put("status",      a.getStatus());
            return app;
        }).toList());

        return ResponseEntity.ok(Map.of("success", true, "data", data));
    }

    // ── JOBS ──────────────────────────────────────────────────────
    @GetMapping("/jobs")
    public ResponseEntity<?> jobs(@AuthenticationPrincipal UserDetails ud) {
        StudentDetails student = getCurrentStudent(ud);
        var appliedIds = applicationService.getStudentHistory(student.getId())
                .stream().map(a -> a.getJob().getId()).toList();

        var jobs = jobService.getOpenJobs().stream()
                .filter(j -> isEligible(student, j))
                .map(j -> {
                    HashMap<String, Object> job = new HashMap<>();
                    job.put("id",              j.getId());
                    job.put("companyName",     j.getCompanyName());
                    job.put("jobRole",         j.getJobRole());
                    job.put("ctc",             j.getCtc()     != null ? j.getCtc()     : 0);
                    job.put("minCgpa",         j.getMinCgpa() != null ? j.getMinCgpa() : 0);
                    job.put("driveMode",       j.getDriveMode()       != null ? j.getDriveMode()       : "");
                    job.put("lastDateToApply", j.getLastDateToApply() != null
                            ? j.getLastDateToApply().toString() : "");
                    job.put("eligibleBranches",j.getEligibleBranches() != null
                            ? j.getEligibleBranches() : "ALL");
                    job.put("jobDescription",  j.getJobDescription() != null
                            ? j.getJobDescription() : "");
                    job.put("backlogAllowed",  j.isBacklogAllowed());
                    job.put("applied",         appliedIds.contains(j.getId()));
                    return job;
                }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", jobs));
    }

    // ── APPLY ─────────────────────────────────────────────────────
    @PostMapping("/jobs/{jobId}/apply")
    public ResponseEntity<?> apply(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long jobId) {
        try {
            StudentDetails student = getCurrentStudent(ud);
            applicationService.applyForJob(jobId, student.getRollNo());
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Applied successfully!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage()));
        }
    }

    // ── MY APPLICATIONS ───────────────────────────────────────────
    @GetMapping("/my-applications")
    public ResponseEntity<?> myApplications(@AuthenticationPrincipal UserDetails ud) {
        StudentDetails student = getCurrentStudent(ud);
        var apps = applicationService.getStudentHistory(student.getId())
                .stream().map(a -> {
                    HashMap<String, Object> app = new HashMap<>();
                    app.put("id",               a.getId());
                    app.put("companyName",      a.getJob().getCompanyName());
                    app.put("jobRole",          a.getJob().getJobRole());
                    app.put("ctc",              a.getJob().getCtc() != null
                            ? a.getJob().getCtc() : 0);
                    app.put("status",           a.getStatus());
                    app.put("appliedAt",        a.getAppliedAt() != null
                            ? a.getAppliedAt().toString() : "");
                    app.put("interviewDateTime",a.getInterviewDateTime() != null
                            ? a.getInterviewDateTime().toString() : "");
                    app.put("interviewVenue",   a.getInterviewVenue() != null
                            ? a.getInterviewVenue() : "");
                    app.put("remarks",          a.getRemarks() != null
                            ? a.getRemarks() : "");
                    return app;
                }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", apps));
    }

    // ── PROFILE VIEW ──────────────────────────────────────────────
    @GetMapping("/profile")
    public ResponseEntity<?> profile(@AuthenticationPrincipal UserDetails ud) {
        StudentDetails s = getCurrentStudent(ud);

        HashMap<String, Object> data = new HashMap<>();
        data.put("rollNo",       s.getRollNo());
        data.put("fullName",     s.getFullName()     != null ? s.getFullName()     : "");
        data.put("branch",       s.getBranch()       != null ? s.getBranch()       : "");
        data.put("batch",        s.getBatch()        != null ? s.getBatch()        : "");
        data.put("section",      s.getSection()      != null ? s.getSection()      : "");
        data.put("cgpa",         s.getCgpa()         != null ? s.getCgpa()         : 0);
        data.put("email",        s.getEmail()        != null ? s.getEmail()        : "");
        data.put("phone",        s.getPhone()        != null ? s.getPhone()        : "");
        data.put("placed",       s.isPlaced());
        data.put("activeBacklog",s.isActiveBacklog());
        data.put("resumeLink",   s.getResumeLink()   != null ? s.getResumeLink()   : "");
        data.put("linkedinLink", s.getLinkedinLink() != null ? s.getLinkedinLink() : "");
        data.put("githubLink",   s.getGithubLink()   != null ? s.getGithubLink()   : "");
        data.put("percentage10", s.getPercentage10() != null ? s.getPercentage10() : 0);
        data.put("percentage12", s.getPercentage12() != null ? s.getPercentage12() : 0);

        return ResponseEntity.ok(Map.of("success", true, "data", data));
    }

    // ── PROFILE UPDATE ────────────────────────────────────────────
    @PostMapping("/profile/update")
    public ResponseEntity<?> updateProfile(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody Map<String, String> body) {
        try {
            StudentDetails s = getCurrentStudent(ud);

            if (body.containsKey("fullName")  && !body.get("fullName").isBlank())
                s.setFullName(body.get("fullName"));
            if (body.containsKey("phone")     && !body.get("phone").isBlank())
                s.setPhone(body.get("phone"));
            if (body.containsKey("email")     && !body.get("email").isBlank())
                s.setEmail(body.get("email"));
            if (body.containsKey("resumeLink"))
                s.setResumeLink(body.get("resumeLink"));
            if (body.containsKey("githubLink"))
                s.setGithubLink(body.get("githubLink"));
            if (body.containsKey("linkedinLink"))
                s.setLinkedinLink(body.get("linkedinLink"));
            if (body.containsKey("percentage10") && !body.get("percentage10").isBlank())
                s.setPercentage10(Float.parseFloat(body.get("percentage10")));
            if (body.containsKey("percentage12") && !body.get("percentage12").isBlank())
                s.setPercentage12(Float.parseFloat(body.get("percentage12")));

            studentDetailsRepository.save(s);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Profile updated successfully!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage()));
        }
    }

    // ── CHANGE PASSWORD ───────────────────────────────────────────
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody Map<String, String> body) {
        try {
            User user = userRepository.findByUsername(ud.getUsername()).orElseThrow();
            var encoder = new org.springframework.security.crypto.bcrypt
                    .BCryptPasswordEncoder(4);

            String oldPassword = body.get("oldPassword");
            String newPassword = body.get("newPassword");

            if (!encoder.matches(oldPassword, user.getPassword()))
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "Current password is incorrect."));

            if (newPassword == null || newPassword.length() < 6)
                return ResponseEntity.badRequest().body(Map.of(
                        "success", false,
                        "message", "Password must be at least 6 characters."));

            user.setPassword(encoder.encode(newPassword));
            user.setFirstLogin(false);
            userRepository.save(user);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Password changed successfully!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage()));
        }
    }
}