package com.mmdu.Placementportal.controller.api;

import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import com.mmdu.Placementportal.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class ApiAdminController {

    private final JobService               jobService;
    private final JobApplicationService    applicationService;
    private final UserRepository           userRepository;
    private final AdminDetailsRepository   adminDetailsRepository;
    private final NoticeService            noticeService;
    private final StudentDetailsRepository studentDetailsRepository;
    private final AdminManagementService   adminManagementService;
    private final AuditLogService          auditLogService;

    private User getCurrentUser(UserDetails ud) {
        return userRepository.findByUsername(ud.getUsername()).orElseThrow();
    }

    // ── DASHBOARD ─────────────────────────────────────────────────
    @GetMapping("/dashboard")
    public ResponseEntity<?> dashboard(@AuthenticationPrincipal UserDetails ud) {
        User user    = getCurrentUser(ud);
        var myJobs   = jobService.getJobsByAdmin(user);
        long openCount = myJobs.stream()
                .filter(j -> "OPEN".equals(j.getStatus())).count();
        var details  = adminDetailsRepository.findByUser(user);

        HashMap<String, Object> data = new HashMap<>();
        data.put("adminName",    user.getUsername());
        data.put("totalJobs",    myJobs.size());
        data.put("openJobs",     openCount);
        data.put("creationLimit",details.map(AdminDetails::getManualCreationLimit).orElse(0));
        data.put("creationUsed", details.map(AdminDetails::getManualCreationUsed).orElse(0));
        data.put("notices",      noticeService.getNoticesForAudience("ADMIN")
                .stream().limit(5).map(n -> Map.of(
                        "title",   n.getTitle(),
                        "content", n.getContent()
                )).toList());

        return ResponseEntity.ok(Map.of("success", true, "data", data));
    }

    // ── JOBS LIST ─────────────────────────────────────────────────
    @GetMapping("/jobs")
    public ResponseEntity<?> jobs(@AuthenticationPrincipal UserDetails ud) {
        User user = getCurrentUser(ud);
        var jobs = jobService.getJobsByAdmin(user).stream().map(j -> {
            HashMap<String, Object> job = new HashMap<>();
            job.put("id",              j.getId());
            job.put("companyName",     j.getCompanyName());
            job.put("jobRole",         j.getJobRole());
            job.put("ctc",             j.getCtc()     != null ? j.getCtc()     : 0);
            job.put("minCgpa",         j.getMinCgpa() != null ? j.getMinCgpa() : 0);
            job.put("status",          j.getStatus()  != null ? j.getStatus()  : "");
            job.put("driveMode",       j.getDriveMode()       != null ? j.getDriveMode()       : "");
            job.put("lastDate",        j.getLastDateToApply() != null
                    ? j.getLastDateToApply().toString() : "");
            job.put("eligibleBranches",j.getEligibleBranches() != null
                    ? j.getEligibleBranches() : "ALL");
            job.put("backlogAllowed",  j.isBacklogAllowed());
            return job;
        }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", jobs));
    }

    // ── CREATE JOB ────────────────────────────────────────────────
    @PostMapping("/jobs/create")
    public ResponseEntity<?> createJob(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody Map<String, String> body) {
        try {
            User user = getCurrentUser(ud);
            JobPosting job = JobPosting.builder()
                    .companyName(body.get("companyName"))
                    .jobRole(body.get("jobRole"))
                    .jobDescription(body.get("jobDescription"))
                    .ctc(body.containsKey("ctc") && !body.get("ctc").isBlank()
                            ? Double.parseDouble(body.get("ctc")) : null)
                    .minCgpa(body.containsKey("minCgpa") && !body.get("minCgpa").isBlank()
                            ? Float.parseFloat(body.get("minCgpa")) : null)
                    .backlogAllowed("true".equals(body.get("backlogAllowed")))
                    .eligibleBranches(body.get("eligibleBranches"))
                    .eligibleBatches(body.get("eligibleBatches"))
                    .lastDateToApply(body.containsKey("lastDateToApply")
                            && !body.get("lastDateToApply").isBlank()
                            ? LocalDate.parse(body.get("lastDateToApply")) : null)
                    .driveMode(body.getOrDefault("driveMode", "OFFLINE"))
                    .build();

            jobService.createJob(job, user);
            auditLogService.log("CREATE_JOB", user.getEmail(),
                    user.getRole().name(), "Job: " + body.get("companyName"));

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Job posted successfully!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", e.getMessage()));
        }
    }

    // ── CLOSE JOB ─────────────────────────────────────────────────
    @PostMapping("/jobs/{id}/close")
    public ResponseEntity<?> closeJob(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            User user = getCurrentUser(ud);
            jobService.closeJob(id, user);
            auditLogService.log("CLOSE_JOB", user.getEmail(),
                    user.getRole().name(), "Job ID: " + id);
            return ResponseEntity.ok(Map.of("success", true, "message", "Job closed!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── DELETE JOB ────────────────────────────────────────────────
    @PostMapping("/jobs/{id}/delete")
    public ResponseEntity<?> deleteJob(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            User user = getCurrentUser(ud);
            jobService.deleteJob(id, user);
            auditLogService.log("DELETE_JOB", user.getEmail(),
                    user.getRole().name(), "Job ID: " + id);
            return ResponseEntity.ok(Map.of("success", true, "message", "Job deleted!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── GET APPLICANTS ────────────────────────────────────────────
    @GetMapping("/jobs/{jobId}/applicants")
    public ResponseEntity<?> applicants(@PathVariable Long jobId) {
        var applicants = applicationService.getApplicantsForJob(jobId)
                .stream().map(a -> {
                    HashMap<String, Object> app = new HashMap<>();
                    app.put("id",               a.getId());
                    app.put("name",             a.getStudent().getFullName() != null
                            ? a.getStudent().getFullName() : "");
                    app.put("rollNo",           a.getStudent().getRollNo());
                    app.put("cgpa",             a.getStudent().getCgpa() != null
                            ? a.getStudent().getCgpa() : 0);
                    app.put("branch",           a.getStudent().getBranch() != null
                            ? a.getStudent().getBranch() : "");
                    app.put("phone",            a.getStudent().getPhone() != null
                            ? a.getStudent().getPhone() : "");
                    app.put("email",            a.getStudent().getEmail() != null
                            ? a.getStudent().getEmail() : "");
                    app.put("resumeLink",       a.getStudent().getResumeLink() != null
                            ? a.getStudent().getResumeLink() : "");
                    app.put("status",           a.getStatus());
                    app.put("appliedAt",        a.getAppliedAt() != null
                            ? a.getAppliedAt().toString() : "");
                    app.put("interviewDateTime",a.getInterviewDateTime() != null
                            ? a.getInterviewDateTime().toString() : "");
                    app.put("interviewVenue",   a.getInterviewVenue() != null
                            ? a.getInterviewVenue() : "");
                    app.put("activeBacklog",    a.getStudent().isActiveBacklog());
                    return app;
                }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", applicants));
    }

    // ── SHORTLIST ─────────────────────────────────────────────────
    @PostMapping("/applications/{id}/shortlist")
    public ResponseEntity<?> shortlist(@PathVariable Long id) {
        try {
            applicationService.shortlistStudent(id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Student shortlisted!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── SCHEDULE INTERVIEW ────────────────────────────────────────
    @PostMapping("/applications/{id}/interview")
    public ResponseEntity<?> interview(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            LocalDateTime dt = LocalDateTime.parse(
                    body.get("interviewDateTime"),
                    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
            applicationService.scheduleInterview(id, dt, body.get("venue"));
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Interview scheduled!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── SELECT ────────────────────────────────────────────────────
    @PostMapping("/applications/{id}/select")
    public ResponseEntity<?> select(@PathVariable Long id) {
        try {
            applicationService.markSelected(id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Student selected!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── REJECT ────────────────────────────────────────────────────
    @PostMapping("/applications/{id}/reject")
    public ResponseEntity<?> reject(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            applicationService.rejectApplication(id,
                    body.getOrDefault("remarks", ""));
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Application rejected."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── STUDENTS LIST ─────────────────────────────────────────────
    @GetMapping("/students")
    public ResponseEntity<?> students(
            @RequestParam(required = false) String search) {
        var list = (search != null && !search.isBlank())
                ? studentDetailsRepository
                .findByRollNoContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                        search, search)
                : studentDetailsRepository.findAllByOrderByRollNoAsc();

        var students = list.stream().map(s -> {
            HashMap<String, Object> map = new HashMap<>();
            map.put("id",       s.getId());
            map.put("rollNo",   s.getRollNo());
            map.put("fullName", s.getFullName() != null ? s.getFullName() : "");
            map.put("branch",   s.getBranch()   != null ? s.getBranch()   : "");
            map.put("cgpa",     s.getCgpa()     != null ? s.getCgpa()     : 0);
            map.put("email",    s.getEmail()    != null ? s.getEmail()    : "");
            map.put("phone",    s.getPhone()    != null ? s.getPhone()    : "");
            map.put("placed",   s.isPlaced());
            map.put("enabled",  s.getUser().isEnabled());
            map.put("activeBacklog", s.isActiveBacklog());
            return map;
        }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", students));
    }

    // ── CREATE STUDENT ────────────────────────────────────────────
    @PostMapping("/students/create")
    public ResponseEntity<?> createStudent(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody Map<String, String> body) {
        try {
            User admin = getCurrentUser(ud);
            adminManagementService.createStudentManually(
                    body.get("rollNo"),
                    body.get("fullName"),
                    body.get("email"),
                    body.get("phone"),
                    body.get("branch"),
                    body.get("batch"),
                    body.get("section"),
                    body.containsKey("cgpa") && !body.get("cgpa").isBlank()
                            ? Float.parseFloat(body.get("cgpa")) : null,
                    body.get("dob"),
                    admin);
            auditLogService.log("CREATE_STUDENT", admin.getEmail(),
                    admin.getRole().name(), "Created: " + body.get("rollNo"));
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Student created! Credentials sent."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── TOGGLE STUDENT ────────────────────────────────────────────
    @PostMapping("/students/{id}/toggle")
    public ResponseEntity<?> toggleStudent(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            StudentDetails s = studentDetailsRepository.findById(id).orElseThrow();
            User user = s.getUser();
            user.setEnabled(!user.isEnabled());
            userRepository.save(user);
            auditLogService.log("TOGGLE_STUDENT", getCurrentUser(ud).getEmail(),
                    "ROLE_ADMIN", "Toggled student ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", user.isEnabled() ? "Student unblocked!" : "Student blocked!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── RESET STUDENT PASSWORD ────────────────────────────────────
    @PostMapping("/students/{id}/reset-password")
    public ResponseEntity<?> resetStudentPassword(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            StudentDetails s = studentDetailsRepository.findById(id).orElseThrow();
            String newPassword = (s.getDateOfBirth() != null
                    && !s.getDateOfBirth().isBlank())
                    ? s.getDateOfBirth() : s.getRollNo();
            User studentUser = s.getUser();
            studentUser.setPassword(
                    new org.springframework.security.crypto.bcrypt
                            .BCryptPasswordEncoder(4).encode(newPassword));
            studentUser.setFirstLogin(true);
            userRepository.save(studentUser);

            if (s.getEmail() != null && s.getEmail().contains("@")
                    && !s.getEmail().endsWith("@mmdu.student")) {
                adminManagementService.sendPasswordResetEmail(s, newPassword);
            }
            auditLogService.log("RESET_STUDENT_PASSWORD",
                    getCurrentUser(ud).getEmail(), "ROLE_ADMIN",
                    "Reset password student ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Password reset!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── STUDENT HISTORY ───────────────────────────────────────────
    @GetMapping("/students/{id}/history")
    public ResponseEntity<?> studentHistory(@PathVariable Long id) {
        var apps = applicationService.getStudentHistory(id)
                .stream().map(a -> {
                    HashMap<String, Object> app = new HashMap<>();
                    app.put("companyName", a.getJob().getCompanyName());
                    app.put("jobRole",     a.getJob().getJobRole());
                    app.put("status",      a.getStatus());
                    app.put("appliedAt",   a.getAppliedAt() != null
                            ? a.getAppliedAt().toString() : "");
                    return app;
                }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", apps));
    }

    // ── CHANGE PASSWORD ───────────────────────────────────────────
    @PostMapping("/settings/change-password")
    public ResponseEntity<?> changePassword(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody Map<String, String> body) {
        try {
            adminManagementService.changePassword(
                    ud.getUsername(),
                    body.get("oldPassword"),
                    body.get("newPassword"));
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Password changed!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }
}