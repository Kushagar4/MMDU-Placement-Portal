package com.mmdu.Placementportal.controller.api;

import com.mmdu.Placementportal.dto.CreateAdminDto;
import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import com.mmdu.Placementportal.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/superadmin")
@RequiredArgsConstructor
public class ApiSuperAdminController {

    private final UserRepository           userRepository;
    private final StudentDetailsRepository studentDetailsRepository;
    private final JobService               jobService;
    private final AdminManagementService   adminManagementService;
    private final NoticeService            noticeService;
    private final AuditLogService          auditLogService;

    // ── DASHBOARD ─────────────────────────────────────────────────
    @GetMapping("/dashboard")
    public ResponseEntity<?> dashboard() {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", Map.of(
                        "totalStudents",  userRepository.countByRole(Role.ROLE_STUDENT),
                        "totalAdmins",    userRepository.countByRole(Role.ROLE_ADMIN),
                        "totalJobs",      jobService.getAllJobs().size(),
                        "openJobs",       jobService.getOpenJobs().size(),
                        "placedStudents", studentDetailsRepository.countByPlacedTrue()
                )
        ));
    }

    // ── GET ALL ADMINS ────────────────────────────────────────────
    @GetMapping("/admins")
    public ResponseEntity<?> admins() {
        var admins = adminManagementService.getAllAdmins()
                .stream().map(a -> {
                    HashMap<String, Object> map = new HashMap<>();
                    map.put("id",            a.getId());
                    map.put("username",      a.getUser().getUsername());
                    map.put("email",         a.getUser().getEmail() != null
                            ? a.getUser().getEmail() : "");
                    map.put("fullName",      a.getFullName()   != null
                            ? a.getFullName()   : "");
                    map.put("department",    a.getDepartment() != null
                            ? a.getDepartment() : "");
                    map.put("phone",         a.getPhone()      != null
                            ? a.getPhone()      : "");
                    map.put("enabled",       a.getUser().isEnabled());
                    map.put("creationLimit", a.getManualCreationLimit());
                    map.put("creationUsed",  a.getManualCreationUsed());
                    return map;
                }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", admins));
    }

    // ── CREATE ADMIN ──────────────────────────────────────────────
    @PostMapping("/admins/create")
    public ResponseEntity<?> createAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody Map<String, String> body) {
        try {
            CreateAdminDto dto = new CreateAdminDto();
            dto.setFullName(body.get("fullName"));
            dto.setEmail(body.get("email"));
            dto.setDepartment(body.get("department"));
            dto.setPhone(body.get("phone"));
            dto.setManualCreationLimit(
                    body.containsKey("creationLimit")
                            && !body.get("creationLimit").isBlank()
                            ? Integer.parseInt(body.get("creationLimit")) : 30);

            adminManagementService.createAdmin(dto);
            auditLogService.log("CREATE_ADMIN", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Created admin: " + dto.getEmail());

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Admin created! Credentials sent to " + dto.getEmail()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── EDIT ADMIN ────────────────────────────────────────────────
    @PostMapping("/admins/{id}/edit")
    public ResponseEntity<?> editAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            adminManagementService.updateAdmin(
                    id,
                    body.get("fullName"),
                    body.get("department"),
                    body.get("phone")
            );
            auditLogService.log("EDIT_ADMIN", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Edited admin ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Admin updated!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── TOGGLE ADMIN ─────────────────────────────────────────────
    @PostMapping("/admins/{id}/toggle")
    public ResponseEntity<?> toggleAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            adminManagementService.toggleAdminStatus(id);
            auditLogService.log("TOGGLE_ADMIN", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Toggled admin ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Admin status updated!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── DELETE ADMIN ──────────────────────────────────────────────
    @DeleteMapping("/admins/{id}")
    public ResponseEntity<?> deleteAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            adminManagementService.deleteAdmin(id);
            auditLogService.log("DELETE_ADMIN", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Deleted admin ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Admin deleted!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── RESET ADMIN PASSWORD ──────────────────────────────────────
    @PostMapping("/admins/{id}/reset-password")
    public ResponseEntity<?> resetAdminPassword(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            adminManagementService.resetAdminPassword(id);
            auditLogService.log("RESET_PASSWORD", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Reset password admin ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Password reset! Credentials sent to admin's email."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── UPDATE CREATION LIMIT ─────────────────────────────────────
    @PostMapping("/admins/{id}/limit")
    public ResponseEntity<?> updateLimit(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @RequestBody Map<String, Integer> body) {
        try {
            int limit = body.get("limit");
            adminManagementService.updateCreationLimit(id, limit);
            auditLogService.log("UPDATE_LIMIT", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Updated limit " + limit
                            + " for admin ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Creation limit updated to " + limit));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── GET ALL STUDENTS ──────────────────────────────────────────
    @GetMapping("/students")
    public ResponseEntity<?> students(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String branch) {
        var list = (search != null && !search.isBlank())
                ? studentDetailsRepository
                .findByRollNoContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                        search, search)
                : (branch != null && !branch.isBlank())
                ? studentDetailsRepository.findByBranch(branch)
                : studentDetailsRepository.findAllByOrderByRollNoAsc();

        var students = list.stream().map(s -> {
            HashMap<String, Object> map = new HashMap<>();
            map.put("id",            s.getId());
            map.put("rollNo",        s.getRollNo());
            map.put("fullName",      s.getFullName() != null ? s.getFullName() : "");
            map.put("branch",        s.getBranch()   != null ? s.getBranch()   : "");
            map.put("batch",         s.getBatch()    != null ? s.getBatch()    : "");
            map.put("section",       s.getSection()  != null ? s.getSection()  : "");
            map.put("cgpa",          s.getCgpa()     != null ? s.getCgpa()     : 0);
            map.put("email",         s.getEmail()    != null ? s.getEmail()    : "");
            map.put("phone",         s.getPhone()    != null ? s.getPhone()    : "");
            map.put("placed",        s.isPlaced());
            map.put("enabled",       s.getUser().isEnabled());
            map.put("activeBacklog", s.isActiveBacklog());
            return map;
        }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", students));
    }

    // ── GET STUDENT DETAIL ────────────────────────────────────────
    @GetMapping("/students/{id}")
    public ResponseEntity<?> studentDetail(@PathVariable Long id) {
        try {
            StudentDetails s = studentDetailsRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Student not found"));

            HashMap<String, Object> data = new HashMap<>();
            data.put("id",           s.getId());
            data.put("rollNo",       s.getRollNo());
            data.put("fullName",     s.getFullName()     != null ? s.getFullName()     : "");
            data.put("branch",       s.getBranch()       != null ? s.getBranch()       : "");
            data.put("batch",        s.getBatch()        != null ? s.getBatch()        : "");
            data.put("section",      s.getSection()      != null ? s.getSection()      : "");
            data.put("cgpa",         s.getCgpa()         != null ? s.getCgpa()         : 0);
            data.put("email",        s.getEmail()        != null ? s.getEmail()        : "");
            data.put("phone",        s.getPhone()        != null ? s.getPhone()        : "");
            data.put("placed",       s.isPlaced());
            data.put("enabled",      s.getUser().isEnabled());
            data.put("activeBacklog",s.isActiveBacklog());
            data.put("resumeLink",   s.getResumeLink()   != null ? s.getResumeLink()   : "");
            data.put("linkedinLink", s.getLinkedinLink() != null ? s.getLinkedinLink() : "");
            data.put("githubLink",   s.getGithubLink()   != null ? s.getGithubLink()   : "");
            data.put("percentage10", s.getPercentage10() != null ? s.getPercentage10() : 0);
            data.put("percentage12", s.getPercentage12() != null ? s.getPercentage12() : 0);

            return ResponseEntity.ok(Map.of("success", true, "data", data));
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
            StudentDetails student = studentDetailsRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Student not found"));
            User user = student.getUser();
            user.setEnabled(!user.isEnabled());
            userRepository.save(user);
            auditLogService.log("TOGGLE_STUDENT", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Toggled student ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", user.isEnabled() ? "Student unblocked!" : "Student blocked!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── EDIT STUDENT ──────────────────────────────────────────────
    @PostMapping("/students/{id}/edit")
    public ResponseEntity<?> editStudent(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            StudentDetails s = studentDetailsRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Student not found"));

            if (body.containsKey("fullName")  && !body.get("fullName").isBlank())
                s.setFullName(body.get("fullName"));
            if (body.containsKey("branch")    && !body.get("branch").isBlank())
                s.setBranch(body.get("branch"));
            if (body.containsKey("batch")     && !body.get("batch").isBlank())
                s.setBatch(body.get("batch"));
            if (body.containsKey("section")   && !body.get("section").isBlank())
                s.setSection(body.get("section"));
            if (body.containsKey("cgpa")      && !body.get("cgpa").isBlank())
                s.setCgpa(Float.parseFloat(body.get("cgpa")));
            if (body.containsKey("phone")     && !body.get("phone").isBlank())
                s.setPhone(body.get("phone"));
            if (body.containsKey("email")     && !body.get("email").isBlank())
                s.setEmail(body.get("email"));

            studentDetailsRepository.save(s);
            auditLogService.log("EDIT_STUDENT", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Edited student ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Student updated!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── GET ALL JOBS ──────────────────────────────────────────────
    @GetMapping("/jobs")
    public ResponseEntity<?> jobs() {
        var jobs = jobService.getAllJobs().stream().map(j -> {
            HashMap<String, Object> map = new HashMap<>();
            map.put("id",              j.getId());
            map.put("companyName",     j.getCompanyName());
            map.put("jobRole",         j.getJobRole());
            map.put("ctc",             j.getCtc()     != null ? j.getCtc()     : 0);
            map.put("minCgpa",         j.getMinCgpa() != null ? j.getMinCgpa() : 0);
            map.put("status",          j.getStatus()  != null ? j.getStatus()  : "");
            map.put("driveMode",       j.getDriveMode()       != null ? j.getDriveMode()       : "");
            map.put("lastDate",        j.getLastDateToApply() != null
                    ? j.getLastDateToApply().toString() : "");
            map.put("eligibleBranches",j.getEligibleBranches() != null
                    ? j.getEligibleBranches() : "ALL");
            map.put("backlogAllowed",  j.isBacklogAllowed());
            map.put("postedBy",        j.getPostedBy().getUsername());
            return map;
        }).toList();

        return ResponseEntity.ok(Map.of("success", true, "data", jobs));
    }

    // ── CREATE JOB ────────────────────────────────────────────────
    @PostMapping("/jobs/create")
    public ResponseEntity<?> createJob(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody Map<String, String> body) {
        try {
            User user = userRepository.findByUsername(ud.getUsername()).orElseThrow();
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
            auditLogService.log("CREATE_JOB", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Posted: " + body.get("companyName"));
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Job posted!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }

    // ── CLOSE JOB ─────────────────────────────────────────────────
    @PostMapping("/jobs/{id}/close")
    public ResponseEntity<?> closeJob(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        try {
            User user = userRepository.findByUsername(ud.getUsername()).orElseThrow();
            jobService.closeJob(id, user);
            auditLogService.log("CLOSE_JOB", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Closed job ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Job closed!"));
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
            User user = userRepository.findByUsername(ud.getUsername()).orElseThrow();
            jobService.deleteJob(id, user);
            auditLogService.log("DELETE_JOB", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Deleted job ID: " + id);
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Job deleted!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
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
            auditLogService.log("CHANGE_PASSWORD", ud.getUsername(),
                    "ROLE_SUPERADMIN", "Changed own password");
            return ResponseEntity.ok(Map.of(
                    "success", true, "message", "Password changed successfully!"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false, "message", e.getMessage()));
        }
    }
}