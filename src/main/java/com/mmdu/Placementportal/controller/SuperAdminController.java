package com.mmdu.Placementportal.controller;

import com.mmdu.Placementportal.dto.BulkCreateRangeDto;
import com.mmdu.Placementportal.dto.CreateAdminDto;
import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.StudentDetailsRepository;
import com.mmdu.Placementportal.repository.UserRepository;
import com.mmdu.Placementportal.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/superadmin")
@RequiredArgsConstructor
public class SuperAdminController {

    private final AdminManagementService   adminManagementService;
    private final BulkStudentService       bulkStudentService;
    private final StudentDetailsRepository studentDetailsRepository;
    private final UserRepository           userRepository;
    private final JobService               jobService;
    private final NoticeService            noticeService;
    private final AuditLogService          auditLogService;

    // ── MANAGE ADMINS ─────────────────────────────────────────────
    @GetMapping("/admins")
    public String manageAdmins(Model model) {
        model.addAttribute("admins", adminManagementService.getAllAdmins());
        model.addAttribute("createAdminDto", new CreateAdminDto());
        return "superadmin/manage-admins";
    }

    @PostMapping("/admins/create")
    public String createAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @ModelAttribute CreateAdminDto dto,
            RedirectAttributes ra) {
        try {
            adminManagementService.createAdmin(dto);
            auditLogService.log("CREATE_ADMIN",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Created admin: " + dto.getEmail());
            ra.addFlashAttribute("success",
                    "Admin created! Credentials sent to " + dto.getEmail());
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/admins";
    }

    // ── EDIT ADMIN ────────────────────────────────────────────────
    @GetMapping("/admins/{id}/edit")
    public String editAdminForm(@PathVariable Long id, Model model) {
        model.addAttribute("admin", adminManagementService.getAdminById(id));
        return "superadmin/edit-admin";
    }

    @PostMapping("/admins/{id}/edit")
    public String editAdminSubmit(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @RequestParam String fullName,
            @RequestParam String department,
            @RequestParam String phone,
            RedirectAttributes ra) {
        try {
            adminManagementService.updateAdmin(id, fullName, department, phone);
            auditLogService.log("EDIT_ADMIN",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Edited admin ID: " + id);
            ra.addFlashAttribute("success", "Admin updated successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/admins";
    }

    @PostMapping("/admins/{id}/toggle")
    public String toggleAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            RedirectAttributes ra) {
        adminManagementService.toggleAdminStatus(id);
        auditLogService.log("TOGGLE_ADMIN",
                ud.getUsername(), "ROLE_SUPERADMIN",
                "Toggled status of admin ID: " + id);
        ra.addFlashAttribute("success", "Admin status updated!");
        return "redirect:/superadmin/admins";
    }

    @PostMapping("/admins/{id}/delete")
    public String deleteAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            RedirectAttributes ra) {
        try {
            adminManagementService.deleteAdmin(id);
            auditLogService.log("DELETE_ADMIN",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Deleted admin ID: " + id);
            ra.addFlashAttribute("success", "Admin deleted successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/admins";
    }

    @PostMapping("/admins/{id}/limit")
    public String updateLimit(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @RequestParam int limit,
            RedirectAttributes ra) {
        adminManagementService.updateCreationLimit(id, limit);
        auditLogService.log("UPDATE_LIMIT",
                ud.getUsername(), "ROLE_SUPERADMIN",
                "Updated creation limit to " + limit + " for admin ID: " + id);
        ra.addFlashAttribute("success", "Creation limit updated!");
        return "redirect:/superadmin/admins";
    }

    // ── RESET ADMIN PASSWORD ──────────────────────────────────────
    @PostMapping("/admins/{id}/reset-password")
    public String resetAdminPassword(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            RedirectAttributes ra) {
        try {
            adminManagementService.resetAdminPassword(id);
            auditLogService.log("RESET_PASSWORD",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Reset password for admin ID: " + id);
            ra.addFlashAttribute("success",
                    "Password reset! New credentials sent to admin's email.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/admins";
    }

    // ── BULK CREATE ───────────────────────────────────────────────
    @GetMapping("/bulk-create")
    public String bulkCreatePage(Model model) {
        model.addAttribute("rangeDto", new BulkCreateRangeDto());
        return "superadmin/bulk-create";
    }

    @PostMapping("/bulk-create/range")
    public String bulkCreateRange(
            @AuthenticationPrincipal UserDetails ud,
            @ModelAttribute BulkCreateRangeDto dto,
            RedirectAttributes ra) {
        try {
            var result = bulkStudentService.createByRange(dto);
            auditLogService.log("BULK_CREATE_RANGE",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Created: " + result.created() +
                            " | Skipped: " + result.skipped());
            ra.addFlashAttribute("success",
                    "✅ Created: " + result.created() +
                            " | Skipped: " + result.skipped());
            if (!result.skippedRolls().isEmpty())
                ra.addFlashAttribute("skipped",
                        "Skipped Roll Nos: " + result.skippedRolls());
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/bulk-create";
    }

    @PostMapping("/bulk-create/excel")
    public String bulkCreateExcel(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam("file") MultipartFile file,
            RedirectAttributes ra) {
        try {
            var result = bulkStudentService.createFromExcel(file);
            auditLogService.log("BULK_CREATE_EXCEL",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Created: " + result.created() +
                            " | Skipped: " + result.skipped());
            ra.addFlashAttribute("success",
                    "✅ Created: " + result.created() +
                            " | Skipped: " + result.skipped());
            if (!result.skippedRolls().isEmpty())
                ra.addFlashAttribute("skipped",
                        "Skipped: " + result.skippedRolls());
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Excel error: " + e.getMessage());
        }
        return "redirect:/superadmin/bulk-create";
    }

    @PostMapping("/bulk-create/download-skipped")
    public void downloadSkippedReport(
            @RequestParam String skippedRolls,
            jakarta.servlet.http.HttpServletResponse response) throws Exception {

        response.setContentType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=skipped_rolls.xlsx");

        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb =
                     new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {

            org.apache.poi.ss.usermodel.Sheet sheet =
                    wb.createSheet("Skipped Roll Numbers");

            org.apache.poi.ss.usermodel.Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Roll Number");
            header.createCell(1).setCellValue("Reason");

            String[] rolls = skippedRolls.split(",");
            for (int i = 0; i < rolls.length; i++) {
                String roll = rolls[i].trim();
                if (roll.isBlank()) continue;
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(i + 1);
                if (roll.contains("(dup email)")) {
                    row.createCell(0).setCellValue(
                            roll.replace("(dup email)", "").trim());
                    row.createCell(1).setCellValue("Duplicate Email");
                } else {
                    row.createCell(0).setCellValue(roll);
                    row.createCell(1).setCellValue("Already Exists");
                }
            }
            sheet.setColumnWidth(0, 5000);
            sheet.setColumnWidth(1, 6000);
            wb.write(response.getOutputStream());
        }
    }

    // ── MANAGE STUDENTS ───────────────────────────────────────────
    @GetMapping("/students")
    public String manageStudents(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String branch,
            Model model) {

        List<StudentDetails> students;
        if (search != null && !search.isBlank()) {
            students = studentDetailsRepository
                    .findByRollNoContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                            search, search);
        } else if (branch != null && !branch.isBlank()) {
            students = studentDetailsRepository.findByBranch(branch);
        } else {
            students = studentDetailsRepository.findAllByOrderByRollNoAsc();
        }

        model.addAttribute("students", students);
        model.addAttribute("search", search);
        model.addAttribute("selectedBranch", branch);
        return "superadmin/manage-students";
    }

    @GetMapping("/students/{id}")
    public String studentDetail(@PathVariable Long id, Model model) {
        StudentDetails student = studentDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        model.addAttribute("student", student);
        return "superadmin/student-detail";
    }

    @PostMapping("/students/{id}/toggle")
    public String toggleStudent(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            RedirectAttributes ra) {
        StudentDetails student = studentDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        User user = student.getUser();
        user.setEnabled(!user.isEnabled());
        userRepository.save(user);
        auditLogService.log("TOGGLE_STUDENT",
                ud.getUsername(), "ROLE_SUPERADMIN",
                "Toggled student ID: " + id);
        ra.addFlashAttribute("success", "Student status updated!");
        return "redirect:/superadmin/students";
    }

    @PostMapping("/students/{id}/edit")
    public String editStudent(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @RequestParam String fullName,
            @RequestParam String branch,
            @RequestParam String batch,
            @RequestParam String section,
            @RequestParam(required = false) Float cgpa,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String email,
            RedirectAttributes ra) {
        StudentDetails student = studentDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Student not found"));
        student.setFullName(fullName);
        student.setBranch(branch);
        student.setBatch(batch);
        student.setSection(section);
        if (cgpa  != null) student.setCgpa(cgpa);
        if (phone != null) student.setPhone(phone);
        if (email != null) student.setEmail(email);
        studentDetailsRepository.save(student);
        auditLogService.log("EDIT_STUDENT",
                ud.getUsername(), "ROLE_SUPERADMIN",
                "Edited student ID: " + id);
        ra.addFlashAttribute("success", "Student updated successfully!");
        return "redirect:/superadmin/students/" + id;
    }

    // ── JOB DRIVES ────────────────────────────────────────────────
    @GetMapping("/jobs")
    public String allJobs(Model model) {
        model.addAttribute("jobs", jobService.getAllJobs());
        model.addAttribute("newJob", new JobPosting());
        return "superadmin/jobs";
    }

    @PostMapping("/jobs/create")
    public String createJobBySuperAdmin(
            @AuthenticationPrincipal UserDetails ud,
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

        User currentUser = userRepository
                .findByUsername(ud.getUsername()).orElseThrow();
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
            auditLogService.log("CREATE_JOB",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Posted job: " + companyName + " - " + jobRole);
            ra.addFlashAttribute("success",
                    "Job posted! Eligible students notified.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/jobs";
    }

    @PostMapping("/jobs/{id}/close")
    public String closeJobSuperAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            RedirectAttributes ra) {
        try {
            jobService.closeJob(id, userRepository
                    .findByUsername(ud.getUsername()).orElseThrow());
            auditLogService.log("CLOSE_JOB",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Closed job ID: " + id);
            ra.addFlashAttribute("success", "Job closed!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/jobs";
    }

    @PostMapping("/jobs/{id}/delete")
    public String deleteJobSuperAdmin(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            RedirectAttributes ra) {
        try {
            jobService.deleteJob(id, userRepository
                    .findByUsername(ud.getUsername()).orElseThrow());
            auditLogService.log("DELETE_JOB",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Deleted job ID: " + id);
            ra.addFlashAttribute("success", "Job deleted!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/jobs";
    }

    // ── NOTICES ───────────────────────────────────────────────────
    @GetMapping("/notices")
    public String notices(Model model) {
        model.addAttribute("notices", noticeService.getAllNotices());
        return "superadmin/notices";
    }

    @PostMapping("/notices/create")
    public String createNotice(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam String title,
            @RequestParam String content,
            @RequestParam String targetAudience,
            RedirectAttributes ra) {
        User currentUser = userRepository
                .findByUsername(ud.getUsername()).orElseThrow();
        noticeService.createNotice(title, content, targetAudience, currentUser);
        auditLogService.log("CREATE_NOTICE",
                ud.getUsername(), "ROLE_SUPERADMIN",
                "Posted notice: " + title);
        ra.addFlashAttribute("success", "Notice posted successfully!");
        return "redirect:/superadmin/notices";
    }

    @PostMapping("/notices/{id}/delete")
    public String deleteNotice(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            RedirectAttributes ra) {
        noticeService.deleteNotice(id);
        auditLogService.log("DELETE_NOTICE",
                ud.getUsername(), "ROLE_SUPERADMIN",
                "Deleted notice ID: " + id);
        ra.addFlashAttribute("success", "Notice deleted!");
        return "redirect:/superadmin/notices";
    }

    // ── REPORTS ───────────────────────────────────────────────────
    @GetMapping("/reports")
    public String reports(Model model) {
        model.addAttribute("totalStudents",
                userRepository.countByRole(Role.ROLE_STUDENT));
        model.addAttribute("totalAdmins",
                userRepository.countByRole(Role.ROLE_ADMIN));
        model.addAttribute("totalJobs",
                jobService.getAllJobs().size());
        model.addAttribute("openJobs",
                jobService.getOpenJobs().size());
        model.addAttribute("allJobs",
                jobService.getAllJobs());
        model.addAttribute("placedStudents",
                studentDetailsRepository.countByPlacedTrue());

        String[] branches = {"CSE", "ECE", "ME", "CE", "EE", "IT", "MBA"};
        long[] branchPlaced = new long[branches.length];
        long[] branchTotal  = new long[branches.length];
        for (int i = 0; i < branches.length; i++) {
            branchPlaced[i] = studentDetailsRepository
                    .countByBranchAndPlacedTrue(branches[i]);
            branchTotal[i]  = studentDetailsRepository
                    .countByBranch(branches[i]);
        }
        model.addAttribute("branches",     branches);
        model.addAttribute("branchPlaced", branchPlaced);
        model.addAttribute("branchTotal",  branchTotal);

        return "superadmin/reports";
    }

    @GetMapping("/reports/export-excel")
    public void exportReportExcel(
            jakarta.servlet.http.HttpServletResponse response) throws Exception {

        response.setContentType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=placement_report.xlsx");

        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb =
                     new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {

            org.apache.poi.ss.usermodel.CellStyle headerStyle =
                    wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(
                    org.apache.poi.ss.usermodel.IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(
                    org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);

            // Sheet 1 — Students
            org.apache.poi.ss.usermodel.Sheet studentSheet =
                    wb.createSheet("Students");
            String[] studentHeaders = {
                    "Roll No", "Full Name", "Branch", "Batch", "Section",
                    "CGPA", "Email", "Phone", "Active Backlog", "Placed", "Resume Link"
            };
            org.apache.poi.ss.usermodel.Row sHeader =
                    studentSheet.createRow(0);
            for (int i = 0; i < studentHeaders.length; i++) {
                org.apache.poi.ss.usermodel.Cell c = sHeader.createCell(i);
                c.setCellValue(studentHeaders[i]);
                c.setCellStyle(headerStyle);
            }
            var students = studentDetailsRepository.findAllByOrderByRollNoAsc();
            for (int i = 0; i < students.size(); i++) {
                var s = students.get(i);
                org.apache.poi.ss.usermodel.Row row =
                        studentSheet.createRow(i + 1);
                row.createCell(0).setCellValue(s.getRollNo());
                row.createCell(1).setCellValue(s.getFullName()   != null ? s.getFullName()   : "");
                row.createCell(2).setCellValue(s.getBranch()     != null ? s.getBranch()     : "");
                row.createCell(3).setCellValue(s.getBatch()      != null ? s.getBatch()      : "");
                row.createCell(4).setCellValue(s.getSection()    != null ? s.getSection()    : "");
                row.createCell(5).setCellValue(s.getCgpa()       != null ? s.getCgpa()       : 0);
                row.createCell(6).setCellValue(s.getEmail()      != null ? s.getEmail()      : "");
                row.createCell(7).setCellValue(s.getPhone()      != null ? s.getPhone()      : "");
                row.createCell(8).setCellValue(s.isActiveBacklog() ? "Yes" : "No");
                row.createCell(9).setCellValue(s.isPlaced()        ? "Yes" : "No");
                row.createCell(10).setCellValue(s.getResumeLink() != null ? s.getResumeLink() : "");
            }
            for (int i = 0; i < studentHeaders.length; i++)
                studentSheet.autoSizeColumn(i);

            // Sheet 2 — Job Drives
            org.apache.poi.ss.usermodel.Sheet jobSheet =
                    wb.createSheet("Job Drives");
            String[] jobHeaders = {
                    "Company", "Role", "CTC (LPA)", "Min CGPA",
                    "Eligible Branches", "Drive Mode", "Last Date", "Status", "Posted By"
            };
            org.apache.poi.ss.usermodel.Row jHeader = jobSheet.createRow(0);
            for (int i = 0; i < jobHeaders.length; i++) {
                org.apache.poi.ss.usermodel.Cell c = jHeader.createCell(i);
                c.setCellValue(jobHeaders[i]);
                c.setCellStyle(headerStyle);
            }
            var jobs = jobService.getAllJobs();
            for (int i = 0; i < jobs.size(); i++) {
                var j = jobs.get(i);
                org.apache.poi.ss.usermodel.Row row = jobSheet.createRow(i + 1);
                row.createCell(0).setCellValue(j.getCompanyName());
                row.createCell(1).setCellValue(j.getJobRole());
                row.createCell(2).setCellValue(j.getCtc()      != null ? j.getCtc()      : 0);
                row.createCell(3).setCellValue(j.getMinCgpa()  != null ? j.getMinCgpa()  : 0);
                row.createCell(4).setCellValue(j.getEligibleBranches() != null
                        ? j.getEligibleBranches() : "ALL");
                row.createCell(5).setCellValue(j.getDriveMode() != null ? j.getDriveMode() : "");
                row.createCell(6).setCellValue(j.getLastDateToApply() != null
                        ? j.getLastDateToApply().toString() : "");
                row.createCell(7).setCellValue(j.getStatus());
                row.createCell(8).setCellValue(j.getPostedBy().getUsername());
            }
            for (int i = 0; i < jobHeaders.length; i++)
                jobSheet.autoSizeColumn(i);

            // Sheet 3 — Summary
            org.apache.poi.ss.usermodel.Sheet summarySheet =
                    wb.createSheet("Summary");
            String[][] summaryData = {
                    {"Total Students", String.valueOf(
                            userRepository.countByRole(Role.ROLE_STUDENT))},
                    {"Total Admins", String.valueOf(
                            userRepository.countByRole(Role.ROLE_ADMIN))},
                    {"Total Job Drives", String.valueOf(jobService.getAllJobs().size())},
                    {"Open Drives",     String.valueOf(jobService.getOpenJobs().size())},
                    {"Students Placed", String.valueOf(
                            studentDetailsRepository.countByPlacedTrue())}
            };
            org.apache.poi.ss.usermodel.Row sumHeader = summarySheet.createRow(0);
            org.apache.poi.ss.usermodel.Cell sh0 = sumHeader.createCell(0);
            org.apache.poi.ss.usermodel.Cell sh1 = sumHeader.createCell(1);
            sh0.setCellValue("Metric");  sh0.setCellStyle(headerStyle);
            sh1.setCellValue("Value");   sh1.setCellStyle(headerStyle);
            for (int i = 0; i < summaryData.length; i++) {
                org.apache.poi.ss.usermodel.Row row = summarySheet.createRow(i + 1);
                row.createCell(0).setCellValue(summaryData[i][0]);
                row.createCell(1).setCellValue(summaryData[i][1]);
            }
            summarySheet.autoSizeColumn(0);
            summarySheet.autoSizeColumn(1);

            wb.write(response.getOutputStream());
        }
    }

    // ── AUDIT LOGS ────────────────────────────────────────────────
    @GetMapping("/audit-logs")
    public String auditLogs(Model model) {
        model.addAttribute("logs", auditLogService.getAllLogs());
        return "superadmin/audit-logs";
    }

    // ── SETTINGS ──────────────────────────────────────────────────
    @GetMapping("/settings")
    public String settings(
            @AuthenticationPrincipal UserDetails ud,
            Model model) {
        model.addAttribute("username", ud.getUsername());
        return "superadmin/settings";
    }

    @PostMapping("/settings/change-password")
    public String changePassword(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam String oldPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            RedirectAttributes ra) {

        if (!newPassword.equals(confirmPassword)) {
            ra.addFlashAttribute("error",
                    "New password and confirm password do not match.");
            return "redirect:/superadmin/settings";
        }
        try {
            adminManagementService.changePassword(
                    ud.getUsername(), oldPassword, newPassword);
            auditLogService.log("CHANGE_PASSWORD",
                    ud.getUsername(), "ROLE_SUPERADMIN",
                    "Changed own password");
            ra.addFlashAttribute("success", "✅ Password changed successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/superadmin/settings";
    }
}