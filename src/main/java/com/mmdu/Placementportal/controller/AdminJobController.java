package com.mmdu.Placementportal.controller;

import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import com.mmdu.Placementportal.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.mmdu.Placementportal.model.AdminDetails;
import com.mmdu.Placementportal.model.StudentDetails;
import com.mmdu.Placementportal.repository.StudentDetailsRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;


@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminJobController {

    private final JobService               jobService;
    private final JobApplicationService    applicationService;
    private final UserRepository           userRepository;
    private final AdminDetailsRepository   adminDetailsRepository;
    private final NoticeService            noticeService;
    private final AdminManagementService   adminManagementService;
    private final AuditLogService          auditLogService;
    private final StudentDetailsRepository studentDetailsRepository;

    // ── HELPER ────────────────────────────────────────────────────
    private User getCurrentUser(UserDetails ud) {
        return userRepository.findByUsername(ud.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    // ══════════════════════════════════════════════════════════════
    //  DASHBOARD
    // ══════════════════════════════════════════════════════════════
    @GetMapping("/dashboard")
    public String adminDashboard(@AuthenticationPrincipal UserDetails ud,
                                 Model model) {
        User currentUser = getCurrentUser(ud);
        var myJobs = jobService.getJobsByAdmin(currentUser);

        long openCount = myJobs.stream()
                .filter(j -> "OPEN".equals(j.getStatus()))
                .count();

        // Quota info
        adminDetailsRepository.findByUser(currentUser).ifPresent(details -> {
            model.addAttribute("creationLimit", details.getManualCreationLimit());
            model.addAttribute("creationUsed",  details.getManualCreationUsed());
        });

        model.addAttribute("adminName", currentUser.getUsername());
        model.addAttribute("myJobs",    myJobs);
        model.addAttribute("totalJobs", myJobs.size());
        model.addAttribute("openJobs",  openCount);
        model.addAttribute("notices",   noticeService.getNoticesForAudience("ADMIN"));
        return "admin/dashboard";
    }

    // ══════════════════════════════════════════════════════════════
    //  JOB MANAGEMENT
    // ══════════════════════════════════════════════════════════════
    @GetMapping("/jobs")
    public String jobList(@AuthenticationPrincipal UserDetails ud, Model model) {
        User currentUser = getCurrentUser(ud);
        model.addAttribute("jobs",      jobService.getJobsByAdmin(currentUser));
        model.addAttribute("adminName", currentUser.getUsername());
        model.addAttribute("newJob",    new JobPosting());
        return "admin/jobs";
    }

    @PostMapping("/jobs/create")
    public String createJob(@AuthenticationPrincipal UserDetails ud,
                            @RequestParam String companyName,
                            @RequestParam String jobRole,
                            @RequestParam(required = false) String jobDescription,
                            @RequestParam(required = false) Double ctc,
                            @RequestParam(required = false) Float minCgpa,
                            @RequestParam(defaultValue = "false") boolean backlogAllowed,
                            @RequestParam(required = false) String eligibleBranches,
                            @RequestParam(required = false) String eligibleBatches,
                            @RequestParam(required = false) String lastDateToApply,
                            @RequestParam(defaultValue = "OFFLINE") String driveMode,
                            RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        JobPosting job = JobPosting.builder()
                .companyName(companyName)
                .jobRole(jobRole)
                .jobDescription(jobDescription)
                .ctc(ctc)
                .minCgpa(minCgpa)
                .backlogAllowed(backlogAllowed)
                .eligibleBranches(eligibleBranches)
                .eligibleBatches(eligibleBatches)
                .lastDateToApply(lastDateToApply != null && !lastDateToApply.isBlank()
                        ? LocalDate.parse(lastDateToApply) : null)
                .driveMode(driveMode)
                .build();
        try {
            jobService.createJob(job, currentUser);
            auditLogService.log("POSTED_JOB", currentUser.getEmail(),
                    currentUser.getRole().name(),
                    "Job: " + companyName + " - " + jobRole);
            ra.addFlashAttribute("success", "Job posted! Eligible students notified.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/jobs";
    }

    @PostMapping("/jobs/{id}/close")
    public String closeJob(@AuthenticationPrincipal UserDetails ud,
                           @PathVariable Long id,
                           RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        try {
            jobService.closeJob(id, currentUser);
            auditLogService.log("CLOSED_JOB", currentUser.getEmail(),
                    currentUser.getRole().name(), "Job ID: " + id);
            ra.addFlashAttribute("success", "Job closed successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/jobs";
    }

    @PostMapping("/jobs/{id}/delete")
    public String deleteJob(@AuthenticationPrincipal UserDetails ud,
                            @PathVariable Long id,
                            RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        try {
            jobService.deleteJob(id, currentUser);
            auditLogService.log("DELETED_JOB", currentUser.getEmail(),
                    currentUser.getRole().name(), "Job ID: " + id);
            ra.addFlashAttribute("success", "Job deleted!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/jobs";
    }

    // ══════════════════════════════════════════════════════════════
    //  APPLICATION MANAGEMENT (UC-AD-03)
    // ══════════════════════════════════════════════════════════════

    // View all applicants for a specific job
    @GetMapping("/jobs/{jobId}/applicants")
    public String viewApplicants(@PathVariable Long jobId,
                                 @AuthenticationPrincipal UserDetails ud,
                                 Model model, RedirectAttributes ra) {
        try {
            model.addAttribute("applicants",
                    applicationService.getApplicantsForJob(jobId));
            model.addAttribute("jobId", jobId);
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/jobs";
        }
        return "admin/applicants";
    }

    // Shortlist a student
    @PostMapping("/applications/{id}/shortlist")
    public String shortlist(@PathVariable Long id, RedirectAttributes ra) {
        try {
            JobApplication app = applicationService.getApplicationById(id);
            Long jobId = app.getJob().getId();
            applicationService.shortlistStudent(id);
            ra.addFlashAttribute("success", "Student shortlisted and notified.");
            return "redirect:/admin/jobs/" + jobId + "/applicants";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/jobs";
        }
    }

    // Schedule interview
    @PostMapping("/applications/{id}/interview")
    public String scheduleInterview(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
            LocalDateTime interviewDateTime,
            @RequestParam String venue,
            RedirectAttributes ra) {
        try {
            JobApplication app = applicationService.getApplicationById(id);
            Long jobId = app.getJob().getId();
            applicationService.scheduleInterview(id, interviewDateTime, venue);
            ra.addFlashAttribute("success", "Interview scheduled and student notified.");
            return "redirect:/admin/jobs/" + jobId + "/applicants";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/jobs";
        }
    }

    // Mark selected
    @PostMapping("/applications/{id}/select")
    public String markSelected(@PathVariable Long id, RedirectAttributes ra) {
        try {
            JobApplication app = applicationService.getApplicationById(id);
            Long jobId = app.getJob().getId();
            applicationService.markSelected(id);
            ra.addFlashAttribute("success", "Student marked as selected!");
            return "redirect:/admin/jobs/" + jobId + "/applicants";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/jobs";
        }
    }

    // Reject application
    @PostMapping("/applications/{id}/reject")
    public String reject(@PathVariable Long id,
                         @RequestParam(required = false) String remarks,
                         RedirectAttributes ra) {
        try {
            JobApplication app = applicationService.getApplicationById(id);
            Long jobId = app.getJob().getId();
            applicationService.rejectApplication(id, remarks);
            ra.addFlashAttribute("success", "Application rejected.");
            return "redirect:/admin/jobs/" + jobId + "/applicants";
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/jobs";
        }
    }

    @GetMapping("/settings")
    public String settings(@AuthenticationPrincipal UserDetails ud, Model model) {
        model.addAttribute("username", ud.getUsername());
        // firstLogin status pass karo banner ke liye
        userRepository.findByUsername(ud.getUsername()).ifPresent(user ->
                model.addAttribute("firstLogin", user.isFirstLogin()));
        return "admin/settings";
    }

    // ══════════════════════════════════════════════════════════════
    //  SETTINGS
    // ══════════════════════════════════════════════════════════════
//    @GetMapping("/settings")
//    public String settings(@AuthenticationPrincipal UserDetails ud, Model model) {
//        model.addAttribute("username", ud.getUsername());
//        return "admin/settings";
//    }

    @PostMapping("/settings/change-password")
    public String changePassword(@AuthenticationPrincipal UserDetails ud,
                                 @RequestParam String oldPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 RedirectAttributes ra) {
        if (!newPassword.equals(confirmPassword)) {
            ra.addFlashAttribute("error", "Passwords do not match.");
            return "redirect:/admin/settings";
        }
        try {
            adminManagementService.changePassword(
                    ud.getUsername(), oldPassword, newPassword);
            ra.addFlashAttribute("success", "Password changed successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/settings";
    }
    // ── EXPORT APPLICANTS EXCEL ───────────────────────────────
    @GetMapping("/jobs/{jobId}/applicants/export")
    public void exportApplicants(
            @PathVariable Long jobId,
            jakarta.servlet.http.HttpServletResponse response) throws Exception {

        var applicants = applicationService.getApplicantsForJob(jobId);

        response.setContentType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=applicants_job_" + jobId + ".xlsx");

        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb =
                     new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {

            org.apache.poi.ss.usermodel.Sheet sheet =
                    wb.createSheet("Applicants");

            // Header style
            org.apache.poi.ss.usermodel.CellStyle headerStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font font = wb.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(
                    org.apache.poi.ss.usermodel.IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(
                    org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);

            // Headers
            String[] headers = {
                    "Roll No", "Name", "Branch", "CGPA",
                    "Active Backlog", "Phone", "Email",
                    "Status", "Applied At", "Interview DateTime",
                    "Venue", "Remarks"
            };
            org.apache.poi.ss.usermodel.Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                org.apache.poi.ss.usermodel.Cell c = headerRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(headerStyle);
            }

            // Data rows
            for (int i = 0; i < applicants.size(); i++) {
                var app = applicants.get(i);
                var s = app.getStudent();
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(i + 1);
                row.createCell(0).setCellValue(s.getRollNo() != null ? s.getRollNo() : "");
                row.createCell(1).setCellValue(s.getFullName() != null ? s.getFullName() : "");
                row.createCell(2).setCellValue(s.getBranch() != null ? s.getBranch() : "");
                row.createCell(3).setCellValue(s.getCgpa() != null ? s.getCgpa() : 0);
                row.createCell(4).setCellValue(s.isActiveBacklog() ? "Yes" : "No");
                row.createCell(5).setCellValue(s.getPhone() != null ? s.getPhone() : "");
                row.createCell(6).setCellValue(s.getEmail() != null ? s.getEmail() : "");
                row.createCell(7).setCellValue(app.getStatus() != null ? app.getStatus() : "");
                row.createCell(8).setCellValue(
                        app.getAppliedAt() != null ? app.getAppliedAt().toString() : "");
                row.createCell(9).setCellValue(
                        app.getInterviewDateTime() != null
                                ? app.getInterviewDateTime().toString() : "");
                row.createCell(10).setCellValue(
                        app.getInterviewVenue() != null ? app.getInterviewVenue() : "");
                row.createCell(11).setCellValue(
                        app.getRemarks() != null ? app.getRemarks() : "");
            }

            for (int i = 0; i < headers.length; i++)
                sheet.autoSizeColumn(i);

            wb.write(response.getOutputStream());
        }
    }
    @PostMapping("/jobs/{id}/edit")
    public String editJob(@AuthenticationPrincipal UserDetails ud,
                          @PathVariable Long id,
                          @RequestParam String companyName,
                          @RequestParam String jobRole,
                          @RequestParam(required = false) Double ctc,
                          @RequestParam(required = false) Float minCgpa,
                          @RequestParam(required = false) String eligibleBranches,
                          @RequestParam(required = false) String eligibleBatches,
                          @RequestParam(required = false) String lastDateToApply,
                          @RequestParam(defaultValue = "OFFLINE") String driveMode,
                          @RequestParam(defaultValue = "false") boolean backlogAllowed,
                          RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        JobPosting updated = JobPosting.builder()
                .companyName(companyName)
                .jobRole(jobRole)
                .ctc(ctc)
                .minCgpa(minCgpa)
                .eligibleBranches(eligibleBranches)
                .eligibleBatches(eligibleBatches)
                .lastDateToApply(lastDateToApply != null && !lastDateToApply.isBlank()
                        ? LocalDate.parse(lastDateToApply) : null)
                .driveMode(driveMode)
                .backlogAllowed(backlogAllowed)
                .build();
        try {
            jobService.updateJob(id, updated, currentUser);
            auditLogService.log("EDITED_JOB", currentUser.getEmail(),
                    currentUser.getRole().name(), "Job ID: " + id);
            ra.addFlashAttribute("success", "Job updated successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/jobs";
    }

    // ── STUDENT MANAGEMENT (UC-AD-01) ─────────────────────────────
    @GetMapping("/students")
    public String students(@AuthenticationPrincipal UserDetails ud,
                           @RequestParam(required = false) String search,
                           Model model) {
        User currentUser = getCurrentUser(ud);
        AdminDetails details = adminManagementService.getAdminDetails(currentUser);

        List<StudentDetails> students;
        if (search != null && !search.isBlank()) {
            students = studentDetailsRepository
                    .findByRollNoContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                            search, search);
        } else {
            students = studentDetailsRepository.findAllByOrderByRollNoAsc();
        }

        model.addAttribute("students",    students);
        model.addAttribute("search",      search);
        model.addAttribute("quotaUsed",   details.getManualCreationUsed());
        model.addAttribute("quotaLimit",  details.getManualCreationLimit());
        model.addAttribute("adminName",   currentUser.getUsername());
        return "admin/students";
    }

    @PostMapping("/students/create")
    public String createStudent(@AuthenticationPrincipal UserDetails ud,
                                @RequestParam String rollNo,
                                @RequestParam(required = false) String fullName,
                                @RequestParam(required = false) String email,
                                @RequestParam(required = false) String phone,
                                @RequestParam(required = false) String branch,
                                @RequestParam(required = false) String batch,
                                @RequestParam(required = false) String section,
                                @RequestParam(required = false) Float cgpa,
                                @RequestParam(required = false) String dob,
                                RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        try {
            adminManagementService.createStudentManually(
                    rollNo, fullName, email, phone,
                    branch, batch, section, cgpa, dob, currentUser);
            auditLogService.log("CREATE_STUDENT", currentUser.getEmail(),
                    currentUser.getRole().name(), "Created student: " + rollNo);
            ra.addFlashAttribute("success",
                    "✅ Student account created! Credentials sent via Email & SMS.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/students";
    }
    // ── EDIT STUDENT ──────────────────────────────────────────────
    @PostMapping("/students/{id}/edit")
    public String editStudent(@AuthenticationPrincipal UserDetails ud,
                              @PathVariable Long id,
                              @RequestParam(required = false) String fullName,
                              @RequestParam(required = false) String email,
                              @RequestParam(required = false) String phone,
                              @RequestParam(required = false) Float cgpa,
                              @RequestParam(required = false) String branch,
                              @RequestParam(required = false) String batch,
                              @RequestParam(required = false) String section,
                              @RequestParam(defaultValue = "false") boolean activeBacklog,
                              @RequestParam(defaultValue = "0") int noofBacklog,
                              RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        StudentDetails s = studentDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        if (fullName  != null) s.setFullName(fullName);
        if (email     != null) s.setEmail(email);
        if (phone     != null) s.setPhone(phone);
        if (cgpa      != null) s.setCgpa(cgpa);
        if (branch    != null) s.setBranch(branch);
        if (batch     != null) s.setBatch(batch);
        if (section   != null) s.setSection(section);
        s.setActiveBacklog(activeBacklog);
        s.setNoofBacklog(noofBacklog);
        studentDetailsRepository.save(s);
        auditLogService.log("EDIT_STUDENT", currentUser.getEmail(),
                currentUser.getRole().name(), "Edited student ID: " + id);
        ra.addFlashAttribute("success", "Student profile updated!");
        return "redirect:/admin/students";
    }

    // ── BLOCK / UNBLOCK STUDENT ───────────────────────────────────
    @PostMapping("/students/{id}/toggle")
    public String toggleStudent(@AuthenticationPrincipal UserDetails ud,
                                @PathVariable Long id,
                                RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        StudentDetails s = studentDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        User studentUser = s.getUser();
        studentUser.setEnabled(!studentUser.isEnabled());
        userRepository.save(studentUser);
        auditLogService.log("TOGGLE_STUDENT", currentUser.getEmail(),
                currentUser.getRole().name(), "Toggled student ID: " + id);
        ra.addFlashAttribute("success",
                studentUser.isEnabled() ? "Student unblocked!" : "Student blocked!");
        return "redirect:/admin/students";
    }

    // ── RESET STUDENT PASSWORD ────────────────────────────────────
    @PostMapping("/students/{id}/reset-password")
    public String resetStudentPassword(@AuthenticationPrincipal UserDetails ud,
                                       @PathVariable Long id,
                                       RedirectAttributes ra) {
        User currentUser = getCurrentUser(ud);
        StudentDetails s = studentDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        // New password = DOB if available, else rollNo
        String newPassword = (s.getDateOfBirth() != null && !s.getDateOfBirth().isBlank())
                ? s.getDateOfBirth() : s.getRollNo();
        User studentUser = s.getUser();
        studentUser.setPassword(
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4)
                        .encode(newPassword));
        studentUser.setFirstLogin(true);
        userRepository.save(studentUser);
        // Email
        if (s.getEmail() != null && s.getEmail().contains("@")
                && !s.getEmail().endsWith("@mmdu.student")) {
            adminManagementService.sendPasswordResetEmail(s, newPassword);
        }
        // SMS
        if (s.getPhone() != null && !s.getPhone().isBlank()) {
            adminManagementService.sendPasswordResetSms(s, newPassword);
        }
        auditLogService.log("RESET_STUDENT_PASSWORD", currentUser.getEmail(),
                currentUser.getRole().name(), "Reset password for student ID: " + id);
        ra.addFlashAttribute("success",
                "Password reset! New credentials sent via Email & SMS.");
        return "redirect:/admin/students";
    }

    // ── VIEW STUDENT HISTORY ──────────────────────────────────────
    @GetMapping("/students/{id}/history")
    public String studentHistory(@AuthenticationPrincipal UserDetails ud,
                                 @PathVariable Long id,
                                 Model model) {
        User currentUser = getCurrentUser(ud);
        StudentDetails student = studentDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        model.addAttribute("student",      student);
        model.addAttribute("applications", applicationService.getStudentHistory(id));
        model.addAttribute("adminName",    currentUser.getUsername());
        return "admin/student-history";
    }

}